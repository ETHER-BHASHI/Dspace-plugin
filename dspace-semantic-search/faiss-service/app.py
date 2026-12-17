# Licensed under the Apache License, Version 2.0
# http://www.dspace.org/license/

import json
import os
import threading
from pathlib import Path
from typing import List, Optional

import faiss
import numpy as np
from fastapi import FastAPI
from pydantic import BaseModel
from sentence_transformers import SentenceTransformer

MODEL_NAME = os.getenv("FAISS_MODEL", "sentence-transformers/all-MiniLM-L6-v2")
INDEX_TYPE = os.getenv("FAISS_INDEX_TYPE", "IndexFlatIP")
DATA_DIR = Path(os.getenv("FAISS_DATA_DIR", "./faiss_data"))
DATA_DIR.mkdir(parents=True, exist_ok=True)
INDEX_PATH = DATA_DIR / "dspace.index"
ID_MAP_PATH = DATA_DIR / "id_map.json"

app = FastAPI(title="DSpace Local FAISS Semantic Search Service")
model = SentenceTransformer(MODEL_NAME)
dimensions = model.get_sentence_embedding_dimension()
lock = threading.Lock()

str_to_int: dict[str, int] = {}
int_to_meta: dict[int, dict[str, str]] = {}
next_id = 1


def create_index() -> faiss.IndexIDMap2:
    if INDEX_TYPE == "IndexHNSWFlat":
        base = faiss.IndexHNSWFlat(dimensions, 32, faiss.METRIC_INNER_PRODUCT)
    else:
        base = faiss.IndexFlatIP(dimensions)
    return faiss.IndexIDMap2(base)


if INDEX_PATH.exists() and ID_MAP_PATH.exists():
    index = faiss.read_index(str(INDEX_PATH))
    saved = json.loads(ID_MAP_PATH.read_text(encoding="utf-8"))
    str_to_int = {k: int(v) for k, v in saved["str_to_int"].items()}
    int_to_meta = {int(k): v for k, v in saved["int_to_meta"].items()}
    next_id = int(saved["next_id"])
else:
    index = create_index()


def persist_index() -> None:
    faiss.write_index(index, str(INDEX_PATH))
    ID_MAP_PATH.write_text(
        json.dumps({
            "str_to_int": str_to_int,
            "int_to_meta": {str(k): v for k, v in int_to_meta.items()},
            "next_id": next_id,
        }),
        encoding="utf-8",
    )


class IndexItemRequest(BaseModel):
    unique_id: str
    handle: Optional[str] = ""
    title: Optional[str] = ""
    text: str


class SearchRequest(BaseModel):
    query: str
    top_k: int = 40
    min_score: float = 0.25


@app.get("/health")
def health():
    return {
        "status": "ok",
        "model": MODEL_NAME,
        "index_type": INDEX_TYPE,
        "dimensions": dimensions,
        "total_vectors": index.ntotal,
    }


@app.post("/index")
def upsert_item(req: IndexItemRequest):
    global next_id
    vec = model.encode([req.text], normalize_embeddings=True).astype("float32")
    with lock:
        if req.unique_id in str_to_int:
            fid = str_to_int[req.unique_id]
            index.remove_ids(np.array([fid], dtype="int64"))
        else:
            fid = next_id
            next_id += 1
            str_to_int[req.unique_id] = fid

        int_to_meta[fid] = {
            "unique_id": req.unique_id,
            "handle": req.handle or "",
            "title": req.title or "",
        }
        index.add_with_ids(vec, np.array([fid], dtype="int64"))
        persist_index()
    return {"indexed": req.unique_id, "total_vectors": index.ntotal}


@app.delete("/index/{unique_id}")
def delete_item(unique_id: str):
    with lock:
        fid = str_to_int.pop(unique_id, None)
        if fid is not None:
            index.remove_ids(np.array([fid], dtype="int64"))
            int_to_meta.pop(fid, None)
            persist_index()
            return {"deleted": unique_id, "total_vectors": index.ntotal}
    return {"deleted": None, "total_vectors": index.ntotal}


@app.post("/search")
def search_items(req: SearchRequest):
    if index.ntotal == 0:
        return {"results": []}
    qvec = model.encode([req.query], normalize_embeddings=True).astype("float32")
    k = min(req.top_k, index.ntotal)
    with lock:
        scores, ids = index.search(qvec, k)
    hits: List[dict] = []
    for score, fid in zip(scores[0], ids[0]):
        if fid == -1:
            continue
        sim = float(score)
        if sim < req.min_score:
            continue
        meta = int_to_meta.get(int(fid))
        if meta:
            hits.append({
                "unique_id": meta["unique_id"],
                "handle": meta["handle"],
                "title": meta["title"],
                "score": sim,
            })
    return {"results": hits}
