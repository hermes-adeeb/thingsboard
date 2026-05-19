# Copyright © 2016-2026 The Thingsboard Authors
# Licensed under the Apache License, Version 2.0 (the "License");
# See the License for the specific language governing permissions and
# limitations under the License.
from typing import Any, Dict, List, Optional

from pydantic import BaseModel, Field


class Sample(BaseModel):
    ts: Optional[int] = None
    model_config = {"extra": "allow"}


class TrainRequest(BaseModel):
    tenantId: Optional[str] = None
    deviceProfileId: Optional[str] = None
    modelType: str = Field(..., pattern="^(ANOMALY|FAILURE_PROB|RUL)$")
    featureKeys: Optional[List[str]] = None
    samples: List[Dict[str, Any]]


class TrainResponse(BaseModel):
    externalModelId: str
    sampleCount: int
    trainedAt: int
    metrics: Dict[str, Any] = Field(default_factory=dict)


class PredictRequest(BaseModel):
    externalModelId: str
    features: Dict[str, Any]


class AnomalyResponse(BaseModel):
    anomalyScore: float


class FailureProbabilityResponse(BaseModel):
    failureProbability: float


class RulResponse(BaseModel):
    remainingUsefulLifeHours: float


class ModelMetadata(BaseModel):
    externalModelId: str
    modelType: str
    featureKeys: List[str]
    sampleCount: int
    trainedAt: int
    metrics: Dict[str, Any] = Field(default_factory=dict)
