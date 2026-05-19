# Copyright © 2016-2026 The Thingsboard Authors
# Licensed under the Apache License, Version 2.0 (the "License");
# See the License for the specific language governing permissions and
# limitations under the License.
from typing import Any, Dict, List, Tuple

import numpy as np
from sklearn.ensemble import RandomForestRegressor

from ._common import features_to_vector, to_matrix

TARGET_KEY = "_rul"


def _targets(samples: List[Dict[str, Any]]) -> np.ndarray:
    values = []
    for s in samples:
        if TARGET_KEY in s and s.get(TARGET_KEY) is not None:
            values.append(float(s[TARGET_KEY]))
            continue
        if "remainingUsefulLifeHours" in s and s.get("remainingUsefulLifeHours") is not None:
            values.append(float(s["remainingUsefulLifeHours"]))
            continue
        values.append(0.0)
    return np.asarray(values, dtype=float)


def train(samples: List[Dict[str, Any]], feature_keys: List[str]) -> Tuple[RandomForestRegressor, Dict[str, Any]]:
    matrix = to_matrix(samples, feature_keys)
    targets = _targets(samples)
    if matrix.size == 0:
        raise ValueError("no usable training samples")
    model = RandomForestRegressor(n_estimators=100, random_state=42)
    model.fit(matrix, targets)
    return model, {"trainSize": int(matrix.shape[0]), "targetMean": float(targets.mean()) if targets.size else 0.0}


def predict(model: RandomForestRegressor, features: Dict[str, Any], feature_keys: List[str]) -> float:
    vec = features_to_vector(features, feature_keys)
    return float(model.predict(vec)[0])
