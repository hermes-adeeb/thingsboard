# Copyright © 2016-2026 The Thingsboard Authors
# Licensed under the Apache License, Version 2.0 (the "License");
# See the License for the specific language governing permissions and
# limitations under the License.
from typing import Any, Dict, List, Tuple

import numpy as np
from sklearn.ensemble import GradientBoostingClassifier

from ._common import features_to_vector, to_matrix

LABEL_KEY = "_label"


def _labels(samples: List[Dict[str, Any]]) -> np.ndarray:
    raw = []
    for s in samples:
        if LABEL_KEY in s:
            raw.append(int(bool(s.get(LABEL_KEY))))
            continue
        if "failure" in s:
            raw.append(int(bool(s.get("failure"))))
            continue
        raw.append(0)
    return np.asarray(raw, dtype=int)


def train(samples: List[Dict[str, Any]], feature_keys: List[str]) -> Tuple[GradientBoostingClassifier, Dict[str, Any]]:
    matrix = to_matrix(samples, feature_keys)
    labels = _labels(samples)
    if matrix.size == 0 or len(set(labels)) < 2:
        # Fall back to a degenerate constant predictor when labels aren't usable.
        model = GradientBoostingClassifier(n_estimators=10, random_state=42)
        synth = np.vstack([matrix, matrix.mean(axis=0, keepdims=True) if matrix.size else np.zeros((1, len(feature_keys)))])
        synth_labels = np.concatenate([labels, np.array([1 - int(labels[0])] if labels.size else [1])])
        model.fit(synth, synth_labels)
        return model, {"trainSize": int(matrix.shape[0]) if matrix.size else 0, "warning": "synthetic-labels"}
    model = GradientBoostingClassifier(n_estimators=100, random_state=42)
    model.fit(matrix, labels)
    return model, {"trainSize": int(matrix.shape[0]), "positiveRate": float(labels.mean())}


def predict(model: GradientBoostingClassifier, features: Dict[str, Any], feature_keys: List[str]) -> float:
    vec = features_to_vector(features, feature_keys)
    if hasattr(model, "predict_proba"):
        proba = model.predict_proba(vec)
        positive = float(proba[0][-1])
    else:
        positive = float(model.predict(vec)[0])
    return max(0.0, min(1.0, positive))
