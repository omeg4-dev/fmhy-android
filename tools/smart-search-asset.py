#!/usr/bin/env python3
"""Build the Smart search download (potion-base-8M, int8) and its Kotlin test fixture.

The app downloads `smart-search-v1.bin.gz` from the GitHub release `smart-search-v1`
(prerelease, never "latest"), checks its SHA-256, gunzips it and reads it with
`StaticModelFile` in :core:data. Nothing of it ships in the APK.

Input: a minishlab/potion-base-8M checkout (model.safetensors, tokenizer.json), pinned to
revision bf8b056651a2c21b8d2565580b8569da283cab23. Needs numpy, safetensors, tokenizers:
  uv run --with numpy --with safetensors --with tokenizers tools/smart-search-asset.py MODEL_DIR OUT_DIR

File format v1, little-endian:
  "FMSS" | u32 version=1 | u32 vocab_count | u32 dim | u16 model_id_len | model_id UTF-8
  vocab_count x (u16 len | token UTF-8), in id order
  vocab_count x f32 row scale
  vocab_count x dim int8 rows   (row value = int8 * scale)

Outputs in OUT_DIR:
  smart-search-v1.bin.gz      the release asset (prints size and SHA-256)
  mini.bin, mini-golden.json  test fixture: only the vocab rows the golden strings use, plus
                              the expected token strings and vectors (same int8 math as the phone)
"""

import gzip
import hashlib
import json
import struct
import sys
from pathlib import Path

import numpy as np
from safetensors.numpy import load_file
from tokenizers import Tokenizer

MODEL_ID = "potion-base-8M@bf8b0566-int8"
GOLDEN = [
    "watch anime free",
    "PDF Drive. Free ebook search engine. Educational",
    "Ünïcode tëst 123",
    "Temp-Mail: disposable e-mail, no sign-up!",
]


def quantize(m: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
    max_abs = np.max(np.abs(m), axis=1, keepdims=True)
    scales = np.where(max_abs > 0, max_abs / 127.0, 1.0).astype(np.float32)
    q = np.clip(np.rint(m / scales), -127, 127).astype(np.int8)
    return q, scales[:, 0]


def pack(vocab: list[str], q: np.ndarray, scales: np.ndarray) -> bytes:
    mid = MODEL_ID.encode()
    out = [b"FMSS", struct.pack("<III", 1, len(vocab), q.shape[1]), struct.pack("<H", len(mid)), mid]
    for tok in vocab:
        b = tok.encode()
        out += [struct.pack("<H", len(b)), b]
    out += [scales.astype("<f4").tobytes(), q.tobytes()]
    return b"".join(out)


def embed(ids: list[int], q: np.ndarray, scales: np.ndarray) -> np.ndarray:
    if not ids:
        return np.zeros(q.shape[1], np.float32)
    v = (q[ids].astype(np.float32) * scales[ids, None]).mean(axis=0)
    n = float(np.linalg.norm(v))
    return v / n if n > 0 else v


def main() -> None:
    model_dir, out_dir = Path(sys.argv[1]), Path(sys.argv[2])
    out_dir.mkdir(parents=True, exist_ok=True)
    tok = Tokenizer.from_file(str(model_dir / "tokenizer.json"))
    vocab_map = json.loads((model_dir / "tokenizer.json").read_text())["model"]["vocab"]
    vocab = [t for t, _ in sorted(vocab_map.items(), key=lambda kv: kv[1])]
    m = load_file(str(model_dir / "model.safetensors"))["embeddings"].astype(np.float32)
    assert m.shape[0] == len(vocab), (m.shape, len(vocab))
    q, scales = quantize(m)

    gz = gzip.compress(pack(vocab, q, scales), compresslevel=9, mtime=0)
    (out_dir / "smart-search-v1.bin.gz").write_bytes(gz)
    print(f"smart-search-v1.bin.gz {len(gz)} bytes sha256 {hashlib.sha256(gz).hexdigest()}")

    # Mini fixture: keep the special tokens and every row the golden strings touch, in id order.
    cases = [(s, tok.encode(s, add_special_tokens=False).ids) for s in GOLDEN]
    keep = sorted({0, 1, 2, 3, 4} | {i for _, ids in cases for i in ids})
    remap = {old: new for new, old in enumerate(keep)}
    (out_dir / "mini.bin").write_bytes(pack([vocab[i] for i in keep], q[keep], scales[keep]))
    golden = {
        "model_id": MODEL_ID,
        "dim": int(q.shape[1]),
        "cases": [
            {
                "text": s,
                "tokens": [vocab[i] for i in ids],
                "mini_ids": [remap[i] for i in ids],
                "vector": [round(float(x), 7) for x in embed(ids, q, scales)],
            }
            for s, ids in cases
        ],
    }
    (out_dir / "mini-golden.json").write_text(json.dumps(golden, ensure_ascii=False, indent=1))
    print(f"mini.bin {len(keep)} tokens; mini-golden.json {len(cases)} cases")


if __name__ == "__main__":
    main()
