# Copyright © 2016-2026 The Thingsboard Authors
# Licensed under the Apache License, Version 2.0 (the "License");
# See the License for the specific language governing permissions and
# limitations under the License.
import json
import os
import threading
from pathlib import Path
from typing import Any, Dict, Optional, Tuple

import joblib
from cachetools import LRUCache

MODELS_DIR = Path(os.environ.get("MODELS_DIR", "/data/models"))
MODELS_DIR.mkdir(parents=True, exist_ok=True)

_cache: "LRUCache[str, Tuple[Any, Dict[str, Any]]]" = LRUCache(maxsize=64)
_lock = threading.Lock()


def _model_path(model_id: str) -> Path:
    return MODELS_DIR / f"{model_id}.joblib"


def _meta_path(model_id: str) -> Path:
    return MODELS_DIR / f"{model_id}.json"


def save(model_id: str, estimator: Any, metadata: Dict[str, Any]) -> None:
    joblib.dump(estimator, _model_path(model_id))
    with open(_meta_path(model_id), "w", encoding="utf-8") as fh:
        json.dump(metadata, fh)
    with _lock:
        _cache[model_id] = (estimator, metadata)


def load(model_id: str) -> Tuple[Any, Dict[str, Any]]:
    with _lock:
        cached = _cache.get(model_id)
    if cached is not None:
        return cached
    if not _model_path(model_id).exists():
        raise FileNotFoundError(f"model {model_id} not found")
    estimator = joblib.load(_model_path(model_id))
    if _meta_path(model_id).exists():
        with open(_meta_path(model_id), "r", encoding="utf-8") as fh:
            metadata = json.load(fh)
    else:
        metadata = {}
    with _lock:
        _cache[model_id] = (estimator, metadata)
    return estimator, metadata


def get_metadata(model_id: str) -> Optional[Dict[str, Any]]:
    if not _meta_path(model_id).exists():
        return None
    with open(_meta_path(model_id), "r", encoding="utf-8") as fh:
        return json.load(fh)


def delete(model_id: str) -> bool:
    removed = False
    if _model_path(model_id).exists():
        _model_path(model_id).unlink()
        removed = True
    if _meta_path(model_id).exists():
        _meta_path(model_id).unlink()
        removed = True
    with _lock:
        _cache.pop(model_id, None)
    return removed
