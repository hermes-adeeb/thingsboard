# Copyright © 2016-2026 The Thingsboard Authors
# Licensed under the Apache License, Version 2.0 (the "License");
# See the License for the specific language governing permissions and
# limitations under the License.
from typing import Any, Dict, Iterable, List, Optional

import numpy as np


def derive_feature_keys(samples: List[Dict[str, Any]], explicit: Optional[List[str]]) -> List[str]:
    if explicit:
        return list(explicit)
    keys: List[str] = []
    seen: set = set()
    for sample in samples:
        for k in sample.keys():
            if k == "ts" or k in seen:
                continue
            seen.add(k)
            keys.append(k)
    return keys


def to_matrix(samples: Iterable[Dict[str, Any]], feature_keys: List[str]) -> np.ndarray:
    rows: List[List[float]] = []
    for s in samples:
        row: List[float] = []
        for key in feature_keys:
            value = s.get(key)
            try:
                row.append(float(value) if value is not None else 0.0)
            except (TypeError, ValueError):
                row.append(0.0)
        rows.append(row)
    return np.asarray(rows, dtype=float)


def features_to_vector(features: Dict[str, Any], feature_keys: List[str]) -> np.ndarray:
    row: List[float] = []
    for key in feature_keys:
        value = features.get(key)
        try:
            row.append(float(value) if value is not None else 0.0)
        except (TypeError, ValueError):
            row.append(0.0)
    return np.asarray([row], dtype=float)
