"""Requantize the eight changed LM-head rows in the pinned, portable INT4 OLMo file.

Use the LiteRT-LM schema to locate weights and scales. Export a small import-time
patch whose source and result are both content-addressed. All other bytes are copied.
"""
import argparse
import base64
import hashlib
import json
import mmap
import shutil
import struct
from pathlib import Path
import numpy as np
from litert_lm_builder import litertlm_header_schema_py_generated as header
from litert_lm_builder import tflite_schema_py_generated as tf

SOURCE = "aa3a27afd2ed3fe7d3870bf53dc6fa04a191f98d5d10028979524de9fb64b117"
BASE = "36d044c73655bb904f822915e6294ba3dae8e6e1af5e703e9d452f2d6a3a294f"

def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream,"sha256").hexdigest()

def header_and_offset(stream):
    length=struct.unpack("<Q",stream.read(8))[0]
    assert 0 < length < 10**7
    return json.loads(stream.read(length)), 8+length

def read_head_rows(base, adapter, ids):
    with base.open("rb") as stream:
        info,start=header_and_offset(stream)
        data=info["lm_head.weight"]
        assert data["dtype"]=="BF16" and data["shape"]==[100352,2048]
        rows=[]
        for token in ids:
            stream.seek(start+data["data_offsets"][0]+token*2048*2)
            bf16=np.frombuffer(stream.read(4096),dtype="<u2")
            rows.append((bf16.astype("<u4")<<16).view("<f4"))
    with adapter.open("rb") as stream:
        info,start=header_and_offset(stream)
        data=info["base_model.model.lm_head.lora_A.weight"]
        assert data["shape"]==[8,2048] and data["dtype"]=="F32"
        stream.seek(start+data["data_offsets"][0])
        delta=np.frombuffer(stream.read(8*2048*4),dtype="<f4").reshape(8,2048)
        b=info["base_model.model.lm_head.lora_B.weight"]
        assert b["shape"]==[100352,8] and b["dtype"]=="F32"
        stream.seek(start+b["data_offsets"][0])
        scatter=np.frombuffer(stream.read(100352*8*4),dtype="<f4").reshape(-1,8)
        assert np.count_nonzero(scatter)==8 and np.array_equal(scatter[ids],np.eye(8))
    return np.stack(rows),delta

def layout(data):
    assert data[:8]==b"LITERTLM"
    sections=header.LiteRTLMMetaData.GetRootAs(data,32).SectionMetadata()
    secs=[sections.Objects(i) for i in range(sections.ObjectsLength())]
    (model_sec,)=[s for s in secs if s.DataType()==header.AnySectionDataType.TFLiteModel]
    (weight_sec,)=[s for s in secs if s.DataType()==header.AnySectionDataType.TFLiteWeights]
    model=tf.Model.GetRootAs(data,model_sec.BeginOffset())
    (graph,)=[g for i in range(model.SubgraphsLength()) if (g:=model.Subgraphs(i)).Name()==b"decode"]
    (head,)=[t for i in range(graph.TensorsLength()) if (t:=graph.Tensors(i)).Type()==tf.TensorType.INT4
             and b"Linear_lm_head;" in t.Name() and list(t.ShapeAsNumpy())==[100352,2048]]
    (external,)=[e for i in range(model.ExternalBuffersLength()) if (e:=model.ExternalBuffers(i)).Id()==head.ExternalBuffer()]
    assert external.Length()==100352*1024 and external.Packing()==b"unpacked"
    assert model.ExternalBufferGroups(external.Group()).Name()==b"tflite_weights"
    q=head.Quantization()
    assert q.DetailsType()==tf.QuantizationDetails.BlockwiseQuantization
    block=tf.BlockwiseQuantization()
    table=q.Details()
    block.Init(table.Bytes,table.Pos)
    assert block.BlockSize()==32 and block.ZeroPoints()==-1
    scales=graph.Tensors(block.Scales())
    assert scales.Type()==tf.TensorType.FLOAT16 and list(scales.ShapeAsNumpy())==[100352,64]
    buffer=model.Buffers(scales.Buffer())
    assert buffer.DataLength()==100352*128
    weight_pos=weight_sec.BeginOffset()+external.Offset()
    scales_pos=buffer._tab.Vector(buffer._tab.Offset(4))
    assert weight_pos+external.Length()<=weight_sec.EndOffset()
    assert model_sec.BeginOffset()<=scales_pos and scales_pos+buffer.DataLength()<=model_sec.EndOffset()
    return weight_pos,scales_pos

def quantize(values):
    blocks=values.reshape(64,32)
    scales=(np.maximum(np.max(np.abs(blocks),axis=1),1e-7)/7).astype("<f2")
    quant=np.clip(np.rint(blocks/scales.astype(np.float32)[:,None]),-7,7).astype(np.int8).reshape(-1)
    packed=(quant[0::2].astype(np.uint8)&15) | ((quant[1::2].astype(np.uint8)&15)<<4)
    return packed.tobytes(),scales.tobytes()

def main():
    p=argparse.ArgumentParser()
    for name in ("source","base","adapter","evaluation","output","patch"):
        p.add_argument("--"+name, type=Path, required=True)
    args=p.parse_args()
    assert args.source.resolve()!=args.output.resolve()
    assert digest(args.source)==SOURCE and digest(args.base)==BASE
    report=json.loads(args.evaluation.read_text(encoding="utf-8"))
    ids=report["digit_token_ids"]
    assert len(set(ids))==8
    rows,delta=read_head_rows(args.base,args.adapter,ids)
    shutil.copyfile(args.source,args.output)
    edits=[]
    with args.output.open("r+b") as stream, mmap.mmap(stream.fileno(),0) as blob:
        weights,scales=layout(blob)
        for j,token in enumerate(ids):
            w=weights+token*1024
            s=scales+token*128
            packed=np.frombuffer(blob[w:w+1024],dtype=np.uint8)
            signed=np.stack((packed&15, packed>>4),axis=1).astype(np.int8).reshape(64,32)
            signed[signed>=8]-=16
            original=signed*np.frombuffer(blob[s:s+128],dtype="<f2").astype(np.float32)[:,None]
            # Confirm layout and nibble order against the original unquantized output row.
            rel=np.linalg.norm(original.ravel()-rows[j])/np.linalg.norm(rows[j])
            assert rel<0.20, f"source row {token} does not match baseline ({rel})"
            for offset,data in zip((w,s),quantize(rows[j]+delta[j])):
                edits.append({"offset":offset,"bytes":base64.b64encode(data).decode("ascii")})
                blob[offset:offset+len(data)]=data
        blob.flush()
    manifest={"source_sha256":SOURCE,"deployed_sha256":digest(args.output),"instruction":report["instruction"],
              "labels":report["labels"],"digit_ids":ids,"vocabulary_size":100352,"edits":edits}
    args.patch.write_text(json.dumps(manifest,indent=2)+"\n",encoding="utf-8")
    print(manifest["deployed_sha256"])

if __name__=="__main__":
    main()
