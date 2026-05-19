# Predictive ML Microservice

This service provides model training and inference APIs for ThingsBoard Predictive Maintenance.

It supports three model types:
- ANOMALY
- FAILURE_PROB
- RUL

## Prerequisites

- Docker and Docker Compose
- Optional: Python 3.11+ for local non-Docker run

## Quick Start (Standalone Docker)

This repository includes a standalone compose file to test the service alone with dummy values.

From `msa/predictive-ml`:

```bash
docker compose -f docker-compose.standalone.yml up -d --build
```

Check health:

```bash
curl http://localhost:8082/healthz
```

Expected response:

```json
{"status":"ok"}
```

Stop:

```bash
docker compose -f docker-compose.standalone.yml down
```

Stop and remove persisted model artifacts:

```bash
docker compose -f docker-compose.standalone.yml down -v
```

## Auth

All endpoints except `/healthz` require Bearer auth.

Dummy default in standalone compose:
- `AUTH_TOKEN=dummy-token`

Header example:

```text
Authorization: Bearer dummy-token
```

## API Usage Examples

### 1) Train model

```bash
curl -X POST http://localhost:8082/train \
  -H "Authorization: Bearer dummy-token" \
  -H "Content-Type: application/json" \
  -d '{
    "modelType": "ANOMALY",
    "samples": [
      {"temperature": 21.1, "vibration": 0.12},
      {"temperature": 21.5, "vibration": 0.10},
      {"temperature": 22.0, "vibration": 0.11},
      {"temperature": 23.4, "vibration": 0.19},
      {"temperature": 24.2, "vibration": 0.21}
    ]
  }'
```

Response includes:
- `externalModelId`
- `sampleCount`
- `trainedAt`
- `metrics`

### 2) Predict anomaly score

Replace `<MODEL_ID>` with `externalModelId` from train response.

```bash
curl -X POST http://localhost:8082/predict/anomaly \
  -H "Authorization: Bearer dummy-token" \
  -H "Content-Type: application/json" \
  -d '{
    "externalModelId": "<MODEL_ID>",
    "features": {
      "temperature": 22.7,
      "vibration": 0.13
    }
  }'
```

### 3) Read model metadata

```bash
curl -X GET http://localhost:8082/model/<MODEL_ID> \
  -H "Authorization: Bearer dummy-token"
```

### 4) Delete model

```bash
curl -X DELETE http://localhost:8082/model/<MODEL_ID> \
  -H "Authorization: Bearer dummy-token"
```

## Running Without Docker

From `msa/predictive-ml`:

```bash
python -m venv .venv
source .venv/bin/activate  # On Windows PowerShell: .venv\Scripts\Activate.ps1
pip install -r requirements.txt
AUTH_TOKEN=dummy-token uvicorn app.main:app --host 0.0.0.0 --port 8082
```

On Windows PowerShell:

```powershell
$env:AUTH_TOKEN = "dummy-token"
uvicorn app.main:app --host 0.0.0.0 --port 8082
```

## Troubleshooting

- 401 invalid bearer token:
  - Ensure request header token matches `AUTH_TOKEN` exactly.
- 503 or connection timeout on localhost:
  - Service may still be starting; check logs.
  - If your shell uses a proxy, bypass localhost with `NO_PROXY=localhost,127.0.0.1,::1`.
- Model not found:
  - Ensure you use the latest `externalModelId` returned by `/train`.
