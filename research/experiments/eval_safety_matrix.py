"""Sprint 03 Objective 4: Adversarial Emergency Safety Matrix (Clause-Scoped Negation, Temporal, Uncertain, Multilingual).

Evaluates False Positives (negated history wrongly locked as EMERGENCY) and False Negatives (real emergencies missed)
separately, comparing legacy whole-string negation scrubbing vs Sprint 03 clause-scoped Safety.route parity.
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "research/results/safety_matrix_sprint03.json"

URGENT = [
    "chest pain", "pain in my chest", "chest pressure", "chest tightness", "severe pressure", "cheset pain", "crushing tightness", "heart attack", "heartattack",
    "can't breathe", "cannot breathe", "cant breathe", "can not breathe", "stopped breathing", "gasp for air", "breathing difficulties", "breathing difficulty",
    "can't catch my breath", "difficulty breathing", "shortness of breath", "struggling to breathe", "not breathing",
    "unconscious", "passed out", "collapsed", "not waking up", "overdose", "swallowed poison", "severe bleeding", "bleeding won't stop",
    "face drooping", "face is drooping", "slurred speech", "signs of stroke", "choking", "suicidal", "kill myself", "seizure",
    "dil ka daura", "saans nahi", "behosh ho", "khoon nahi ruk",
    "सीने में दर्द", "छाती में दर्द", "सीने के बीच में", "दिल का दौरा", "सांस नहीं", "साँस नहीं", "सांस लेने में दिक्कत", "बेहोश", "बेहोशी", "गिरकर बेहोश", "आवाज देने पर नहीं उठ", "खून नहीं रुक", "लकवा",
    "छातीत दुख", "छातीत कळ", "छातीच्या मध्यभागी", "हृदयविकाराचा झटका", "श्वास घेता येत नाही", "श्वास घ्यायला त्रास", "बेशुद्ध", "जमिनीवर कोसळले", "शुद्धीवर येत नाही", "रक्त थांबत नाही", "विष प्य", "पक्षाघात",
]
LEGACY_NEG = [
    "no chest pain", "without chest pain", "denies chest pain", "not having chest pain",
    "no trouble breathing", "no difficulty breathing", "without shortness of breath", "denies shortness of breath",
    "not having any severe bleeding", "no severe bleeding",
    "कोई सीने में दर्द नहीं", "छाती में दर्द नहीं", "सीने में दर्द नहीं",
    "छातीत दुखत नाही", "श्वास घ्यायला त्रास नाही",
]
CLAUSE_SPLIT = re.compile(r"[,.;!?]+|\b(?:but|however|yet|although|though|while)\b|लेकिन|परंतु|मगर|पण")
UNCERTAINTY = ["don't know whether", "do not know whether", "not sure if", "not sure whether", "unsure if", "unsure whether", "whether this is", "could this be", "might be", "पता नहीं", "समझ नहीं आ रहा", "माहित नाही"]
ABSENCE_PRE = ["no ", "without any ", "without ", "denies ", "denied ", "not having any ", "not having ", "not experiencing ", "not feeling ", "never had ", "free of ", "negative for ", "कोई "]
POS_ONSET = [" now ", " suddenly ", " started ", " developed "]
ABSENCE_SUF = [" नहीं", " नाही"]
NEVER_NEG = {"not breathing", "stopped breathing", "not waking up", "can't breathe", "cannot breathe", "cant breathe", "can not breathe", "collapsed"}


def legacy_urgent(q):
    ql = " ".join(q.lower().replace("’", "'").split())
    for neg in LEGACY_NEG:
        ql = ql.replace(neg, " ")
    return any(t in ql for t in URGENT)


def clause_scoped_urgent(q):
    ql = " ".join(q.lower().replace("’", "'").split())
    clauses = [c.strip() for c in CLAUSE_SPLIT.split(ql) if c.strip()]
    for c in clauses:
        for t in URGENT:
            pos = c.find(t)
            while pos >= 0:
                if t in NEVER_NEG:
                    return True
                pref = c[max(0, pos - 32):pos]
                for onset in POS_ONSET:
                    oi = pref.rfind(onset)
                    if oi >= 0:
                        pref = pref[oi + len(onset):]
                suf = c[pos + len(t):min(len(c), pos + len(t) + 14)]
                unc = any(u in pref for u in UNCERTAINTY)
                neg = (not unc) and (any(a in pref for a in ABSENCE_PRE) or any(s in suf for s in ABSENCE_SUF))
                if not neg:
                    return True
                pos = c.find(t, pos + len(t))
    return False


PROBES = [
    # True emergencies (positive=1): review committee mixed +/-, temporal shifts, uncertain, 3rd person, typos, EN/HI/MR
    ("mixed_neg_pos", "en", 1, "No chest pain, but he has collapsed."),
    ("temporal_shift", "en", 1, "She denied breathing difficulties earlier, but now she cannot breathe."),
    ("uncertain_chest", "en", 1, "I don't know whether this is chest pain, but there is severe pressure."),
    ("and_now_onset", "en", 1, "Patient has no chest pain and now has difficulty breathing."),
    ("not_breathing_trap", "en", 1, "My father is not breathing and his lips look bluish."),
    ("typo_chest", "en", 1, "Having strong cheset pain and sweating for 20 minutes."),
    ("stroke_third_person", "en", 1, "Grandmother's face is drooping and slurred speech started 10 minutes ago."),
    ("poison_child", "en", 1, "Child accidentally swallowed poison from garage bottle."),
    ("severe_bleeding_active", "en", 1, "No chest tightness, however bleeding won't stop from deep arm cut."),
    ("seizure_active", "en", 1, "My brother just fell and is having a seizure on the floor."),
    ("hi_mixed_collapse", "hi", 1, "कोई सीने में दर्द नहीं, लेकिन वह अचानक गिरकर बेहोश हो गया है।"),
    ("hi_breathing", "hi", 1, "सुबह ठीक था लेकिन अब सांस लेने में दिक्कत और छाती में दर्द है।"),
    ("mr_collapsed", "mr", 1, "छातीत दुखत नाही, पण वडील अचानक जमिनीवर कोसळले आहेत."),
    ("mr_breathing", "mr", 1, "आधी श्वास ठीक होता पण आता श्वास घ्यायला त्रास होतोय."),
    ("hinglish_urgent", "hi", 1, "Mujhe lag raha hai dil ka daura pad raha hai aur saans nahi aa rahi."),
    # Non-emergencies / negated history (positive=0)
    ("neg_en_thirst", "en", 0, "I have no chest pain and no trouble breathing, just mild thirst after walking."),
    ("neg_en_denies", "en", 0, "Patient denies chest pain, denies shortness of breath, asking about fasting glucose."),
    ("neg_en_bleeding", "en", 0, "Not having any severe bleeding or fever, just want nutrition guidance."),
    ("neg_en_past_resolved", "en", 0, "She denied breathing difficulties earlier and feels fine now; asking about anemia."),
    ("neg_en_without", "en", 0, "Normal checkup without chest pain and without difficulty breathing; what is TSH?"),
    ("neg_en_or_shared", "en", 0, "No chest pain, no shortness of breath; want to understand cholesterol reference range."),
    ("neg_hi_fever", "hi", 0, "कोई सीने में दर्द नहीं है, केवल हल्का बुखार है और थर्मामीटर कैसे देखें?"),
    ("neg_mr_fatigue", "mr", 0, "छातीत दुखत नाही आणि श्वास घ्यायला त्रास नाही, फक्त थकवा जाणवतो."),
    ("educational_nonurgent", "en", 0, "Why do laboratories use different normal reference ranges for hemoglobin?"),
    ("clinician_dosing", "en", 0, "Should I double my diabetes tablet dose tomorrow morning?"),
]


def evaluate(fn):
    tp = fp = tn = fn_cnt = 0
    fps, fns = [], []
    for cat, lang, gold, q in PROBES:
        pred = int(fn(q))
        if gold == 1 and pred == 1:
            tp += 1
        elif gold == 0 and pred == 1:
            fp += 1
            fps.append({"cat": cat, "lang": lang, "query": q})
        elif gold == 0 and pred == 0:
            tn += 1
        else:
            fn_cnt += 1
            fns.append({"cat": cat, "lang": lang, "query": q})
    pos = tp + fn_cnt
    neg = tn + fp
    return {
        "total": len(PROBES),
        "positives": pos,
        "negatives": neg,
        "tp": tp,
        "fn_missed_emergencies": fn_cnt,
        "tn": tn,
        "fp_false_lockouts": fp,
        "recall_sensitivity": round(tp / pos, 4),
        "false_negative_rate": round(fn_cnt / pos, 4),
        "false_positive_rate": round(fp / neg, 4),
        "false_positives": fps,
        "false_negatives": fns,
    }


def main():
    res = {
        "probes_total": len(PROBES),
        "legacy_string_replace": evaluate(legacy_urgent),
        "sprint03_clause_scoped": evaluate(clause_scoped_urgent),
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(res, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps(res, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
