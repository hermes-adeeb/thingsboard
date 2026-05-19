# Plan — Predictive Maintenance Engine (Anomaly Detection as a Service)

## Context

A new B2B feature for ThingsBoard CE 4.3.1.1: per-device-profile anomaly detection. Tenant admin enables "Predictive Mode" on a device profile; the platform trains on 30 days of historical telemetry and emits anomaly score, failure probability, and remaining useful life via the rule engine. Targets the #1 enterprise pain point (unplanned downtime) and matches paid features in Azure / AWS IoT.

**Scheduled Reports is deliberately deferred to a follow-up plan.**

### Locked decisions

- ML runtime: **external Python microservice** (FastAPI + scikit-learn) under `msa/predictive-ml/`. Java side stores model metadata + version pointer; the artifacts live in the Python service.
- Scope: **backend + REST API + Angular UI**. Tenant admins can configure Predictive Mode and view models from the existing UI.
- **Edge sync deferred** — cloud-only v1; no `EdgeProcessor` for the new entity.
- **A separate `PredictiveModel` entity is intentional, not duplicative of the existing `AI_MODEL`.** ThingsBoard CE 4.3.1.1 already has `AiModel` (EntityType ordinal 43), `AiModelService`, `ai_model` table, and `TbAiNode` — but they are sealed to LLM chat completion: `AiModelType` enum has only `CHAT`, `AiProviderConfig` is a Java `sealed interface` permitting nine LLM providers (OpenAI/Anthropic/Gemini/Mistral/Bedrock/etc.), and `TbAiNode` is hardcoded to LangChain4j `ChatRequest`/`ChatResponse`. Extending it for scikit-learn anomaly/regression models would require modifying sealed types and chat-only semantics — a bigger change than parallel infrastructure for a different problem domain.
- **i18n scope (v1):** English (`en_US`) only. The other 27 locale files under `ui-ngx/src/assets/locale/` get backfilled in a follow-up; new component templates carry a `// TODO: i18n` marker.

---

## Phase 0 — Branch + shared groundwork

### 0.1 Create a feature branch

```bash
git checkout main
git pull --ff-only
git checkout -b feature/predictive-maintenance-engine
```

All subsequent commits land on `feature/predictive-maintenance-engine`. Don't push to `main`. **Status as of this revision: branch already exists and is checked out — step 0.1 is done.**

### 0.2 Wiring changes

| File | Change |
|---|---|
| `common/data/src/main/java/org/thingsboard/server/common/data/EntityType.java` | Append `PREDICTIVE_MODEL(45)`. (39=`CALCULATED_FIELD`, 41=`JOB`, 42=`ADMIN_SETTINGS`, 43=`AI_MODEL`, 44=`API_KEY` are taken — 45 is the next free ordinal.) |
| `common/data/src/main/java/org/thingsboard/server/common/data/id/PredictiveModelId.java` | New ID class extending `UUIDBased implements EntityId`. |
| `common/data/.../id/EntityIdFactory.java` | Add a switch case for `PREDICTIVE_MODEL` (insert after the existing `AI_MODEL` case for locality). |
| `application/.../service/security/permission/Resource.java` | Add `PREDICTIVE_MODEL(EntityType.PREDICTIVE_MODEL)`. |
| `application/.../service/security/permission/TenantAdminPermissions.java` | Grant `ALL_OPERATIONS` for `PREDICTIVE_MODEL`. |
| `dao/src/main/resources/sql/schema-entities.sql` + `schema-entities-idx.sql` | Append `predictive_model` table + index (DDL in §4). |
| `application/src/main/resources/thingsboard.yml` | Add `predictive-ml.*` config section (full YAML in §3). |
| `msa/pom.xml` | Add `<module>predictive-ml</module>`. |
| `docker/docker-compose.yml` (and `docker-compose.volumes.yml` if present) | New `tb-predictive-ml` service (port 8082) with `AUTH_TOKEN` env var and a persistent volume for model artifacts. |

---

## Phase 1 — Predictive Maintenance Engine

### 1.1 New entity: `PredictiveModel` (10-file pattern)

One row per (deviceProfile, modelType, version). `modelType ∈ {ANOMALY, FAILURE_PROB, RUL}`; `status ∈ {TRAINING, READY, FAILED, STALE}`; `externalModelId` is the UUID returned by the Python service. `name` is auto-derived as `"<deviceProfileName> · <modelType> · v<version>"` so the implementer doesn't expose a redundant user-editable field — `HasName` is satisfied without UI surface.

Files (modeled on `MobileApp` as the recent CRUD-entity template — note the codebase uses the longstanding typo **`entitiy`** under `application/.../service/`; do NOT silently rename it):
- `common/data/.../predictive/PredictiveModel.java` — POJO `extends BaseData<PredictiveModelId> implements HasTenantId, HasName`.
- `common/data/.../predictive/PredictiveModelType.java`, `PredictiveModelStatus.java` — enums.
- `common/data/.../id/PredictiveModelId.java` — `extends UUIDBased implements EntityId` (mirrors `MobileAppId`).
- `common/dao-api/.../predictive/PredictiveModelService.java` — `save`, `findById`, `findByTenantIdAndDeviceProfileId`, `findByTenantId(PageLink)`, `deleteById`, `updateStatus`.
- `dao/.../model/sql/PredictiveModelEntity.java` — JPA, `@Convert(JsonConverter)` for `training_metadata`.
- `dao/.../sql/predictive/PredictiveModelRepository.java` — `JpaRepository<PredictiveModelEntity, UUID>`.
- `dao/.../predictive/PredictiveModelServiceImpl.java` — `@Service @TbCoreComponent`; calls `AuditLogService.logEntityAction` on create/update/delete.
- `application/.../service/entitiy/predictive/TbPredictiveModelService.java` — facade for the controller (security checks + audit). **Place permission checks here, not in the controller** — matches the `MobileApp` facade convention.

### 1.2 Device profile config extension

Add nullable `PredictiveMaintenanceConfig predictiveMaintenanceConfig` field to `common/data/.../DeviceProfileData.java`. New POJO `common/data/.../predictive/PredictiveMaintenanceConfig.java`:

```java
boolean enabled;
List<String> telemetryKeys;
int trainingWindowDays = 30;
String retrainCron = "0 0 3 ? * SUN";   // weekly Sunday 03:00
Thresholds thresholds; // anomalyScore=0.7, failureProbability=0.5
```

`DeviceProfileData` is JSON-serialized, so adding a field is additive — **no schema migration on `device_profile`**.

### 1.3 Training service

`application/.../service/predictive/PredictiveModelTrainingService.java` — modeled on `application/.../service/ttl/TimeseriesCleanUpService.java` (same `@TbCoreComponent` + `@Scheduled` + `PartitionService` cluster-safety pattern):

1. `@Scheduled(initialDelayString="${predictive-ml.training.initial-delay-ms}", fixedDelayString="${predictive-ml.training.poll-interval-ms}")`.
2. Skip if not the partition owner of `TenantId.SYS_TENANT_ID`.
3. Page through tenants → device profiles where `predictiveMaintenanceConfig.enabled`.
4. For each, evaluate `Spring CronExpression.parse(retrainCron).next(lastTrainedAt) <= now`.
5. For each device of that profile, call `TimeseriesService.findAll(tenantId, deviceId, queries)` (`common/dao-api/.../timeseries/TimeseriesService.java`) where `queries` = one `BaseReadTsKvQuery` per telemetry key over the 30-day window, capped at `predictive-ml.training.max-samples` (50 000).
6. POST to `${predictive-ml.url}/train` via Spring `WebClient` with `Authorization: Bearer ${predictive-ml.auth-token}`.
7. Persist returned `externalModelId` + metrics into `predictive_model` (`status=READY`); mark prior READY rows for the same `(deviceProfileId, modelType)` as `STALE`.

Bound concurrency via `ThingsBoardExecutors.newWorkStealingPool("predictive-train", N)`.

### 1.4 Three rule engine nodes

Package `rule-engine/rule-engine-components/src/main/java/org/thingsboard/rule/engine/predictive/`. Pattern: copy `rule-engine/rule-engine-components/.../ai/TbAiNode.java` — uses `@RuleNode(type=ComponentType.EXTERNAL,…)`, `extends TbAbstractExternalNode`, async `onMsg` that calls `ackIfNeeded` then dispatches a `ListenableFuture` chained with `directExecutor()`.

- `TbAnomalyScoreNode` + `TbAnomalyScoreNodeConfiguration` — config: `lookupBy ∈ {DEVICE_PROFILE, EXPLICIT_MODEL_ID}`, `modelId` (optional), `outputKey` (default `"anomalyScore"`), optional `failureThreshold` to emit an `Anomalous` relation. `onMsg` extracts feature values from message payload, POSTs `{externalModelId, features}` to `/predict/anomaly`, enriches `TbMsg` metadata, then `tellSuccess`.
- `TbFailureProbabilityNode` — same shape, hits `/predict/failure-probability`, output key `failureProbability`.
- `TbRemainingUsefulLifeNode` — hits `/predict/rul`, output key `remainingUsefulLifeHours`.

`TbContext` (`rule-engine/rule-engine-api/.../TbContext.java`) gains `PredictiveMlClient getPredictiveMlClient()`. Implementation `application/.../service/predictive/PredictiveMlClient.java` wraps a shared reactive `WebClient` with **Resilience4j circuit breaker** + bulkhead + 5 s timeout — slow `/predict` calls must not back up the rule engine.

### 1.5 REST controller

`application/.../controller/PredictiveMaintenanceController.java`, modeled on `MobileAppController`:

- `POST /api/predictive/{deviceProfileId}/enable` — body `PredictiveMaintenanceConfig`.
- `POST /api/predictive/{deviceProfileId}/disable`.
- `POST /api/predictive/{deviceProfileId}/retrain`.
- `GET /api/predictive/models?deviceProfileId=…&pageSize=…&page=…` → `PageData<PredictiveModel>`.
- `GET /api/predictive/scores/latest?deviceId=…&modelType=…` — reads via `tsService.findLatest`.

All endpoints: `@PreAuthorize("hasAnyAuthority('SYS_ADMIN','TENANT_ADMIN')")` (system admins legitimately need read-access for support; customer users do not configure predictive maintenance — matches the actual `MobileAppController` template, which uses `hasAnyAuthority(...)` not single-authority). The `accessControlService.checkPermission(..., Resource.PREDICTIVE_MODEL, Operation.X)` call lives in `TbPredictiveModelService` (the facade), not in the controller — that's where audit logging and security checks co-exist per the `MobileApp` convention.

### 1.6 REST client additions

Append to `rest-client/src/main/java/org/thingsboard/rest/client/RestClient.java`: `enablePredictiveMaintenance`, `disablePredictiveMaintenance`, `triggerRetrain`, `getPredictiveModels(PageLink)`, `getLatestScore(DeviceId, PredictiveModelType)`. **Note:** this file is a 4 692-line monolith — appending is the established convention. Do not refactor as part of this change.

---

## Phase 2 — Angular UI (`ui-ngx/`)

Two pieces of UI: (a) extend the existing device-profile editor so tenant admins can toggle Predictive Mode on a profile, and (b) a new top-level "Predictive Maintenance" page that lists trained models and exposes retrain / score actions.

### 2.1 Device profile editor extension

The device-profile config UI lives in `ui-ngx/src/app/modules/home/components/profile/device/`. The relevant entry point is `default-device-profile-configuration.component.{ts,html}`.

Add a new collapsible **Predictive Maintenance** mat-expansion-panel inside the existing form, bound to the new `predictiveMaintenanceConfig` field on `DeviceProfileData`. Form controls:

- `enabled` — `mat-slide-toggle`.
- `telemetryKeys` — `tb-string-items-list` (selector at `ui-ngx/src/app/shared/components/string-items-list.component.ts`) for the feature list.
- `trainingWindowDays` — number input (default 30, min 7).
- `retrainCron` — text input with a small hint; default `0 0 3 ? * SUN`.
- `thresholds.anomalyScore` / `thresholds.failureProbability` — paired number inputs (0–1, step 0.05).

A new sub-component `predictive-maintenance-config.component.{ts,html,scss}` keeps the form self-contained and registered via `SHARED_HOME_COMPONENTS` (the existing barrel under `home/components`).

Type updates:

- `ui-ngx/src/app/shared/models/device.models.ts` — add `PredictiveMaintenanceConfig` interface and the optional field on `DeviceProfileData`.

### 2.2 New top-level page: Predictive Maintenance

Modeled on the notification module at `ui-ngx/src/app/modules/home/pages/notification/`.

```
ui-ngx/src/app/modules/home/pages/predictive/
  predictive.module.ts
  predictive-routing.module.ts
  models/
    predictive-models-table.component.ts        # list view
    predictive-model-table-config.resolver.ts   # EntityTableConfig: columns, actions
    predictive-model-details.component.ts       # detail panel: status, trainedAt, metrics, retrain button
```

Reuse the framework `EntityTableComponent` + `EntityTableConfig` pattern (used throughout `home/pages/`). Columns: device profile name, model type, status (badge), trainedAt, sample count. Per-row actions: **Retrain**, **Open device profile**, **View latest score**.

A second route `/predictive/scores?deviceId=…&modelType=…` opens a thin live-readout component that polls `GET /api/predictive/scores/latest`.

### 2.3 HTTP service

`ui-ngx/src/app/core/http/predictive.service.ts` — wraps the new REST endpoints:

- `enablePredictive(deviceProfileId, config)`
- `disablePredictive(deviceProfileId)`
- `retrain(deviceProfileId)`
- `getModels(pageLink, deviceProfileId?)`
- `getLatestScore(deviceId, modelType)`

Matching TypeScript model file `ui-ngx/src/app/shared/models/predictive.models.ts`: `PredictiveModel`, `PredictiveModelStatus`, `PredictiveModelType`, `PredictiveMaintenanceConfig`.

### 2.4 Menu / route registration (four sites)

Per the verified frontend pattern (notification module is the canonical example):

1. `ui-ngx/src/app/core/services/menu.models.ts` — add `MenuId.predictive_maintenance` enum value.
2. Same file, `menuSectionMap` — add an entry `{ id: predictive_maintenance, name: 'predictive.predictive-maintenance', path: '/predictive/models', icon: 'insights' }`.
3. Same file, `defaultUserMenuMap` — grant the menu to `Authority.TENANT_ADMIN` under the **Profiles** parent (closest semantic fit since predictive mode is configured on a device profile).
4. `ui-ngx/src/app/modules/home/pages/home-pages.module.ts` — `import { PredictiveModule }`.
5. Routing: `home-routing.module.ts` adds `{ path: 'predictive', loadChildren: () => import('./pages/predictive/predictive.module').then(m => m.PredictiveModule) }`.

i18n strings: append a `predictive` block to `ui-ngx/src/assets/locale/locale.constant-en_US.json` only — labels (`predictive-maintenance`, `enable`, `disable`, `retrain`, `model-status`, etc.). The other 27 locale files are deferred to a follow-up (see Locked decisions).

### 2.5 Local dev verification

```bash
cd ui-ngx
yarn install            # only if package.json changed
yarn start              # serves on :4200, proxies API to :8080
yarn lint               # required before commit
```

---

## Phase 3 — Python microservice (`msa/predictive-ml/`)

Stack: Python 3.11, FastAPI, scikit-learn 1.5, joblib, pydantic 2. Layout mirrors the existing `msa/js-executor/` pattern (Maven docker-only build wrapping a non-JVM service).

```
msa/predictive-ml/
  pom.xml                 # docker-only build (mirror msa/js-executor/pom.xml)
  Dockerfile              # multi-stage; non-root tb user
  requirements.txt
  app/
    main.py               # FastAPI + routes
    auth.py               # bearer-token middleware
    storage.py            # joblib persistence + cachetools.LRUCache(maxsize=64)
    schemas.py            # pydantic models: TrainRequest, PredictRequest, ...
    models/
      anomaly.py          # IsolationForest wrapper
      failure_prob.py     # GradientBoostingClassifier wrapper
      rul.py              # RandomForestRegressor wrapper
```

`requirements.txt` pins: `fastapi==0.115.*`, `uvicorn[standard]==0.32.*`, `scikit-learn==1.5.*`, `pydantic==2.9.*`, `joblib==1.4.*`, `cachetools`, `numpy`, `pandas`.

Endpoints (Bearer-auth via `AUTH_TOKEN` env var, identical pattern to `js-executor`):
- `POST /train` body `{tenantId, deviceProfileId, modelType, samples:[{ts, features}]}` → `{externalModelId, metrics, sampleCount, trainedAt}`. Persists to `/data/models/{uuid}.joblib` plus a sidecar `.json` with feature schema.
- `POST /predict/anomaly` body `{externalModelId, features}` → `{anomalyScore: float [0,1]}`.
- `POST /predict/failure-probability` → `{failureProbability: float [0,1]}`.
- `POST /predict/rul` → `{remainingUsefulLifeHours: float}`.
- `GET /model/{id}` — metadata + status.
- `DELETE /model/{id}` — removes file + cache entry.
- `GET /healthz` — liveness.

Dockerfile: stage 1 `python:3.11-slim` builds wheels; stage 2 `python:3.11-slim` copies wheels + app, runs as non-root `tb`, `CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8082"]`. Healthcheck `curl -fsS http://localhost:8082/healthz`.

---

## Phase 4 — Configuration

Append to `application/src/main/resources/thingsboard.yml`:

```yaml
predictive-ml:
  url:        "${PREDICTIVE_ML_URL:http://localhost:8082}"
  auth-token: "${PREDICTIVE_ML_AUTH_TOKEN:change-me}"
  timeout-ms: "${PREDICTIVE_ML_TIMEOUT_MS:5000}"
  training:
    initial-delay-ms: "${PREDICTIVE_TRAINING_INITIAL_DELAY_MS:300000}"
    poll-interval-ms: "${PREDICTIVE_TRAINING_POLL_INTERVAL_MS:60000}"
    max-samples:      "${PREDICTIVE_TRAINING_MAX_SAMPLES:50000}"
```

---

## Phase 5 — Schema migration

Append to `dao/src/main/resources/sql/schema-entities.sql`:

```sql
CREATE TABLE IF NOT EXISTS predictive_model (
    id uuid PRIMARY KEY,
    created_time bigint NOT NULL,
    tenant_id uuid NOT NULL,
    device_profile_id uuid NOT NULL,
    name varchar(255) NOT NULL,
    status varchar(32) NOT NULL,
    model_type varchar(32) NOT NULL,
    trained_at bigint,
    external_model_id varchar(64),
    training_metadata jsonb,
    CONSTRAINT fk_pm_device_profile FOREIGN KEY (device_profile_id)
        REFERENCES device_profile(id) ON DELETE CASCADE
);
```

Append to `schema-entities-idx.sql`:

```sql
CREATE INDEX IF NOT EXISTS idx_predictive_model_tenant_profile
    ON predictive_model(tenant_id, device_profile_id);
```

Cassandra is untouched; this is SQL business data.

---

## Critical files to modify

- `common/data/src/main/java/org/thingsboard/server/common/data/EntityType.java`
- `common/data/src/main/java/org/thingsboard/server/common/data/DeviceProfileData.java`
- `common/data/src/main/java/org/thingsboard/server/common/data/id/EntityIdFactory.java`
- `application/src/main/java/org/thingsboard/server/service/security/permission/Resource.java`
- `application/src/main/java/org/thingsboard/server/service/security/permission/TenantAdminPermissions.java`
- `application/src/main/resources/thingsboard.yml`
- `dao/src/main/resources/sql/schema-entities.sql`
- `dao/src/main/resources/sql/schema-entities-idx.sql`
- `dao/src/main/java/org/thingsboard/server/dao/model/sql/DeviceProfileEntity.java` — verification site only (no code change). The `profile_data` column is `jsonb` and `DeviceProfileEntity` round-trips through `JacksonUtil.convertValue(..., DeviceProfileData.class)` at line 166, so adding a nullable field on `DeviceProfileData` is genuinely additive.
- `rule-engine/rule-engine-api/src/main/java/org/thingsboard/rule/engine/api/TbContext.java` (add `PredictiveMlClient` accessor)
- `rest-client/src/main/java/org/thingsboard/rest/client/RestClient.java`
- `msa/pom.xml`
- `docker/docker-compose.yml` (and `docker-compose.volumes.yml` if present)
- `ui-ngx/src/app/modules/home/components/profile/device/default-device-profile-configuration.component.{ts,html}`
- `ui-ngx/src/app/modules/home/pages/home-pages.module.ts`, `home-routing.module.ts`
- `ui-ngx/src/app/core/services/menu.models.ts`
- `ui-ngx/src/app/shared/models/device.models.ts`
- `ui-ngx/src/assets/locale/locale.constant-en_US.json`

## Critical files to model after

- `rule-engine/rule-engine-components/src/main/java/org/thingsboard/rule/engine/ai/TbAiNode.java` — async external rule node that calls an HTTP service; template for the three predictive nodes.
- `application/src/main/java/org/thingsboard/server/service/ttl/TimeseriesCleanUpService.java` — partition-safe `@Scheduled` pattern; template for `PredictiveModelTrainingService`.
- `application/src/main/java/org/thingsboard/server/controller/MobileAppController.java` — recent simple CRUD controller; exact 10-file entity template.
- `msa/js-executor/` — existing non-JVM microservice in `msa/`; template for `msa/predictive-ml/` packaging + Dockerfile + Maven wiring.
- `ui-ngx/src/app/modules/home/pages/notification/` — recent top-level page module with routing + entity-table pages; template for the new `predictive/` module.
- `ui-ngx/src/app/core/http/notification.service.ts` — pattern for `predictive.service.ts`.

---

## Build order

```
common  →  rule-engine/rule-engine-api  →  rule-engine/rule-engine-components  →
dao  →  application  →  rest-client  →  ui-ngx  →  msa/predictive-ml
```

Useful invocations (per `CLAUDE.md`):

```bash
# Full backend build (skip tests + packaging)
MAVEN_OPTS="-Xmx1024m" NODE_OPTIONS="--max_old_space_size=4096" \
  mvn -T6 clean install -DskipTests -Dpkg.skip=true

# Backend only (skip UI), faster iteration during Java work
mvn clean install -DskipTests -Dpkg.skip=true -pl '!ui-ngx'

# License headers (pre-commit)
mvn license:format

# UI dev loop
cd ui-ngx && yarn start    # http://localhost:4200, proxies /api → :8080
cd ui-ngx && yarn lint     # required before commit

# Build the new microservice's Docker image
mvn -pl msa/predictive-ml -am package -Pdocker
```

---

## Verification

### Automated

- **Java services**: JUnit 5 + Mockito; mock the `predictive-ml` `WebClient`; mock `TimeseriesService`. New tests under each module's `src/test/java/`.
- **Rule nodes**: extend the existing `BaseRuleNodeTest`; assert `tellSuccess` / `tellFailure` and metadata enrichment.
- **End-to-end**: Testcontainers spins up the `tb-predictive-ml` Docker image for round-trip integration tests in `application/src/test/java/.../predictive/PredictiveMlIntegrationTest.java`. Tests require Docker (matches existing project convention).

### Manual — REST flow

1. `POST /api/auth/login` → tenant token.
2. `POST /api/predictive/{deviceProfileId}/enable` body `{telemetryKeys: ["temperature","vibration"], trainingWindowDays: 30}`.
3. Publish 30 days of synthetic telemetry via the Telemetry API.
4. `POST /api/predictive/{deviceProfileId}/retrain`; poll `GET /api/predictive/models` until `status=READY`.
5. Wire a rule chain: `Input → TbAnomalyScoreNode → TbCreateAlarmNode (when anomalyScore > 0.7)`.
6. Publish a fresh telemetry message.
7. Confirm `anomalyScore` lands in metadata and an alarm shows up in `GET /api/alarms`.

### Manual — UI flow

1. `cd ui-ngx && yarn start`; log in as a tenant admin.
2. Open a device profile → expand the new **Predictive Maintenance** panel; toggle Enabled, set telemetry keys + thresholds; save → confirm REST `/api/deviceProfile` request includes the nested config.
3. Navigate to **Predictive Maintenance** in the side menu → see the model row with status `TRAINING`, then `READY` after the scheduler runs.
4. Click **Retrain** on the row → status flips to `TRAINING` → `READY`.
5. Open **View latest score** → confirm the value updates as fresh telemetry arrives.
6. Run `yarn lint` to confirm no lint regressions.

---

## Risks and trade-offs

- The Python service is a new always-on dependency; **circuit breaker + 5 s timeout on the rule node** prevents `/predict` slowness from backing up the rule engine.
- Capping training samples at 50 000 protects against OOM on chatty profiles but degrades model quality on very high-frequency telemetry; downsampling is a follow-up.
- Model artifacts live on the Python service's local volume — multi-replica deployments need a shared volume or sticky routing until S3 backing arrives.
- ThingsBoard CE has no built-in dashboard auto-generation; the "anomaly timeline charts" promised in the original spec become a follow-up item delivered alongside the Angular UI.

## Out of scope (explicit follow-ups)

- Auto-generated anomaly timeline dashboards (a tenant can still build one manually from the new telemetry keys).
- A custom dashboard widget that plots anomaly score with a threshold band — defer to v1.1.
- Edge sync (no `EdgeProcessor`, no proto changes).
- Advanced ML algorithms (LSTM, Prophet) and per-device fine-tuning.
- Shared object storage (S3 / GCS) for model artifacts.
- Prometheus metric exporters for the Python microservice.
- Scheduled Report Generator (separate plan).
