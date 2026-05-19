# Copyright © 2016-2026 The Thingsboard Authors
# Licensed under the Apache License, Version 2.0 (the "License");
# See the License for the specific language governing permissions and
# limitations under the License.
import logging
import time
import uuid
from typing import Any, Dict

from fastapi import Depends, FastAPI, HTTPException, status

from . import storage
from .auth import require_bearer
from .models import anomaly, failure_prob, rul
from .schemas import (
    AnomalyResponse,
    FailureProbabilityResponse,
    ModelMetadata,
    PredictRequest,
    RulResponse,
    TrainRequest,
    TrainResponse,
)
from .models._common import derive_feature_keys

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s - %(message)s")
log = logging.getLogger("predictive-ml")

app = FastAPI(title="ThingsBoard Predictive ML", version="1.0.0")


@app.get("/healthz")
def healthz() -> Dict[str, str]:
    return {"status": "ok"}


def _trainer_for(model_type: str):
    if model_type == "ANOMALY":
        return anomaly.train, anomaly.predict
    if model_type == "FAILURE_PROB":
        return failure_prob.train, failure_prob.predict
    if model_type == "RUL":
        return rul.train, rul.predict
    raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail=f"unknown modelType {model_type}")


@app.post("/train", response_model=TrainResponse, dependencies=[Depends(require_bearer)])
def train(req: TrainRequest) -> TrainResponse:
    if not req.samples:
        raise HTTPException(status_code=400, detail="samples must not be empty")
    feature_keys = derive_feature_keys(req.samples, req.featureKeys)
    if not feature_keys:
        raise HTTPException(status_code=400, detail="cannot derive any feature keys")
    trainer, _ = _trainer_for(req.modelType)
    estimator, metrics = trainer(req.samples, feature_keys)
    model_id = str(uuid.uuid4())
    metadata: Dict[str, Any] = {
        "externalModelId": model_id,
        "modelType": req.modelType,
        "featureKeys": feature_keys,
        "sampleCount": len(req.samples),
        "trainedAt": int(time.time() * 1000),
        "metrics": metrics,
    }
    storage.save(model_id, estimator, metadata)
    log.info("trained %s model %s on %d samples", req.modelType, model_id, len(req.samples))
    return TrainResponse(
        externalModelId=model_id,
        sampleCount=len(req.samples),
        trainedAt=metadata["trainedAt"],
        metrics=metrics,
    )


def _load(model_id: str):
    try:
        return storage.load(model_id)
    except FileNotFoundError as exc:
        raise HTTPException(status_code=404, detail=str(exc)) from exc


@app.post("/predict/anomaly", response_model=AnomalyResponse, dependencies=[Depends(require_bearer)])
def predict_anomaly(req: PredictRequest) -> AnomalyResponse:
    estimator, metadata = _load(req.externalModelId)
    if metadata.get("modelType") != "ANOMALY":
        raise HTTPException(status_code=400, detail="model is not an ANOMALY model")
    score = anomaly.predict(estimator, req.features, metadata["featureKeys"])
    return AnomalyResponse(anomalyScore=score)


@app.post("/predict/failure-probability", response_model=FailureProbabilityResponse, dependencies=[Depends(require_bearer)])
def predict_failure_probability(req: PredictRequest) -> FailureProbabilityResponse:
    estimator, metadata = _load(req.externalModelId)
    if metadata.get("modelType") != "FAILURE_PROB":
        raise HTTPException(status_code=400, detail="model is not a FAILURE_PROB model")
    proba = failure_prob.predict(estimator, req.features, metadata["featureKeys"])
    return FailureProbabilityResponse(failureProbability=proba)


@app.post("/predict/rul", response_model=RulResponse, dependencies=[Depends(require_bearer)])
def predict_rul(req: PredictRequest) -> RulResponse:
    estimator, metadata = _load(req.externalModelId)
    if metadata.get("modelType") != "RUL":
        raise HTTPException(status_code=400, detail="model is not a RUL model")
    hours = rul.predict(estimator, req.features, metadata["featureKeys"])
    return RulResponse(remainingUsefulLifeHours=hours)


@app.get("/model/{model_id}", response_model=ModelMetadata, dependencies=[Depends(require_bearer)])
def get_model(model_id: str) -> ModelMetadata:
    metadata = storage.get_metadata(model_id)
    if metadata is None:
        raise HTTPException(status_code=404, detail="model not found")
    return ModelMetadata(**metadata)


@app.delete("/model/{model_id}", dependencies=[Depends(require_bearer)])
def delete_model(model_id: str) -> Dict[str, bool]:
    removed = storage.delete(model_id)
    return {"deleted": removed}
