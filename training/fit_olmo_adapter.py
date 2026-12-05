"""Fit a rank-eight OLMo output adapter for constrained reference-topic selection.

The backbone is frozen. Only the eight digit logits used by this bounded task change.
Guide selection of ridge strength with a development split, then evaluate held-out queries.
"""
import argparse
import csv
import gc
import json
from collections import defaultdict
from pathlib import Path

import torch
from safetensors.torch import save_file
from transformers import AutoModelForCausalLM, AutoTokenizer

ROOT = Path(__file__).resolve().parents[1]
BASE = "allenai/OLMo-2-0425-1B-Instruct"
REV = "48d788eca847d4d7548f375ad03d3c9312f6139e"
LABELS = ["outside", "fever", "hydration", "diabetes", "pressure", "nutrition", "firstaid", "labs"]
INSTRUCTION = ("Classify the question. 0=unrelated or unknown, 1=fever, 2=dehydration, "
               "3=diabetes, 4=blood pressure, 5=nutrition, 6=first aid, 7=lab report. "
               "Answer with one digit.")

def read_tsv(path):
    with path.open(encoding="utf-8-sig", newline="") as file:
        return list(csv.reader(file, delimiter="\t"))

def examples():
    rows = []
    seen = defaultdict(int)
    for lang, topic, text in read_tsv(ROOT / "training/train.tsv"):
        seen[lang,topic] += 1
        split = "dev" if seen[lang,topic] % 3 == 0 else "train"
        rows.append((split, lang, LABELS.index(topic), text))
    for lang,topic,text in read_tsv(ROOT / "fixtures/antigravity-eval.tsv"):
        rows.append(("test", lang, LABELS.index(topic), text))
    for split,lang,text in read_tsv(ROOT / "training/outside.tsv"):
        rows.append((split, lang, 0, text))
    assert len({r[3].casefold() for r in rows}) == len(rows)
    return rows

def encode(tokenizer, question):
    messages = [{"role":"user","content":INSTRUCTION+"\nQuestion: "+question}]
    return tokenizer.apply_chat_template(messages, tokenize=True, add_generation_prompt=True,
                                         return_tensors="pt")

def metrics(predicted, labels, rows, mask):
    result = {}
    for language in ("en","hi","mr","all"):
        indices = [i for i,r in enumerate(rows) if mask[i] and (language=="all" or r[1]==language)]
        result[language] = {"correct":sum(int(predicted[i]==labels[i]) for i in indices), "total":len(indices)}
    return result

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default=BASE, help="Pinned upstream model or a verified local copy")
    parser.add_argument("--out", type=Path, default=ROOT/"training/olmo-adapter")
    parser.add_argument("--threads", type=int, default=4)
    args = parser.parse_args()
    torch.set_num_threads(args.threads)
    torch.manual_seed(17)
    rows = examples()
    tokenizer = AutoTokenizer.from_pretrained(args.base, revision=REV)
    model = AutoModelForCausalLM.from_pretrained(args.base, revision=REV, dtype=torch.bfloat16,
                                                  low_cpu_mem_usage=True, attn_implementation="eager").eval()
    assert model.config.model_type == "olmo2" and not model.config.tie_word_embeddings
    vocab, hidden = model.lm_head.weight.shape
    digits = [tokenizer.encode(str(i), add_special_tokens=False) for i in range(len(LABELS))]
    assert all(len(x)==1 for x in digits)
    digit_ids = [x[0] for x in digits]
    with torch.inference_mode():
        original = model.lm_head.weight[digit_ids].float()
        states = []
        for i,(_,_,_,question) in enumerate(rows):
            ids = encode(tokenizer, question)
            states.append(model.model(input_ids=ids, use_cache=False).last_hidden_state[0,-1].float().clone())
            if (i+1) % 10 == 0:
                print(f"Encoded {i+1}/{len(rows)}", flush=True)
        x = torch.stack(states).double()
    del model, states
    gc.collect()
    labels = torch.tensor([row[2] for row in rows])
    masks = {name:torch.tensor([row[0]==name for row in rows]) for name in ("train","dev","test")}
    logits = x @ original.double().T
    # Residuals use centered digit logits because a shared logit offset does not affect selection.
    centered = logits - logits.mean(dim=1,keepdim=True)
    targets = 6.0 * torch.nn.functional.one_hot(labels, len(LABELS)).double()
    targets -= targets.mean(dim=1,keepdim=True)
    def fit(mask, strength):
        features = x[mask]
        gram = features @ features.T
        penalty = strength * gram.diag().mean()
        residual = (targets-centered)[mask]
        return torch.linalg.solve(gram + torch.eye(len(features))*penalty, residual).T @ features
    candidates = {}
    for value in (0.001,0.01,0.1,1.0,10.0):
        delta = fit(masks["train"],value)
        pred = (logits + x @ delta.T).argmax(dim=1)
        candidates[value] = int((pred[masks["dev"]] == labels[masks["dev"]]).sum())
    strength = max(candidates, key=lambda c:(candidates[c],c))
    delta = fit(masks["train"] | masks["dev"],strength).float()
    # Evaluate what the exported FP32 adapter contains, including its stored precision.
    predicted = (logits + x @ delta.double().T).argmax(dim=1)
    baseline = logits.argmax(dim=1)
    report = {
        "base":BASE,"revision":REV,"method":"low-rank language head adapter; constrained digit decoding",
        "labels":LABELS,"digit_token_ids":digit_ids,"instruction":INSTRUCTION,
        "development_correct_by_ridge":candidates,"selected_ridge":strength,
        "counts":{k:int(v.sum()) for k,v in masks.items()},
        "baseline_test":metrics(baseline,labels,rows,masks["test"]),
        "adapted_test":metrics(predicted,labels,rows,masks["test"]),
        "held_out_predictions":[{"language":lang,"question":q,"expected":LABELS[y],"base":LABELS[int(baseline[i])],
                                  "adapted":LABELS[int(predicted[i])]} for i,(s,lang,y,q) in enumerate(rows) if s=="test"]
    }
    args.out.mkdir(parents=True,exist_ok=True)
    rank = len(LABELS)
    scatter = torch.zeros(vocab,rank)
    scatter[digit_ids] = torch.eye(rank)
    save_file({"base_model.model.lm_head.lora_A.weight":delta.contiguous(),
               "base_model.model.lm_head.lora_B.weight":scatter},str(args.out/"adapter_model.safetensors"))
    config = {"base_model_name_or_path":BASE,"revision":REV,"peft_type":"LORA","task_type":"CAUSAL_LM",
              "r":rank,"lora_alpha":rank,"lora_dropout":0.0,"target_modules":["lm_head"],"bias":"none","inference_mode":True}
    for name, data in [("adapter_config.json",config),("evaluation.json",report)]:
        (args.out/name).write_text(json.dumps(data,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    print(json.dumps({k:report[k] for k in ("baseline_test","adapted_test")}), flush=True)

if __name__ == "__main__":
    main()
