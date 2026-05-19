# Copyright © 2016-2026 The Thingsboard Authors
# Licensed under the Apache License, Version 2.0 (the "License");
# See the License for the specific language governing permissions and
# limitations under the License.
from typing import Any, Dict, List

from sklearn.ensemble import IsolationForest

from ._common import features_to_vector, to_matrix


def train(samples: List[Dict[str, Any]], feature_keys: List[str]) -> tuple[IsolationForest, Dict[str, Any]]:
    matrix = to_matrix(samples, feature_keys)
    if matrix.size == 0:
        raise ValueError("no usable training samples")
    model = IsolationForest(n_estimators=100, contamination="auto", random_state=42)
    model.fit(matrix)
    return model, {"trainSize": int(matrix.shape[0]), "featureCount": int(matrix.shape[1])}


def predict(model: IsolationForest, features: Dict[str, Any], feature_keys: List[str]) -> float:
    vec = features_to_vector(features, feature_keys)
    raw = float(model.score_samples(vec)[0])
    # IsolationForest score_samples returns higher → more normal. Convert to [0,1] anomaly score.
    score = 1.0 / (1.0 + pow(2.71828182845904, raw))
    return max(0.0, min(1.0, score))
