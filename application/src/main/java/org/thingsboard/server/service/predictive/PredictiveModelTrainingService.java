/**
 * Copyright © 2016-2026 The Thingsboard Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.thingsboard.server.service.predictive;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.thingsboard.common.util.JacksonUtil;
import org.thingsboard.common.util.ThingsBoardExecutors;
import org.thingsboard.rule.engine.api.PredictiveMlClient;
import org.thingsboard.server.common.data.DeviceProfile;
import org.thingsboard.server.common.data.Tenant;
import org.thingsboard.server.common.data.id.DeviceId;
import org.thingsboard.server.common.data.id.DeviceProfileId;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.data.kv.Aggregation;
import org.thingsboard.server.common.data.kv.BaseReadTsKvQuery;
import org.thingsboard.server.common.data.kv.ReadTsKvQuery;
import org.thingsboard.server.common.data.kv.TsKvEntry;
import org.thingsboard.server.common.data.page.PageData;
import org.thingsboard.server.common.data.page.PageLink;
import org.thingsboard.server.common.data.predictive.PredictiveMaintenanceConfig;
import org.thingsboard.server.common.data.predictive.PredictiveModel;
import org.thingsboard.server.common.data.predictive.PredictiveModelStatus;
import org.thingsboard.server.common.data.predictive.PredictiveModelType;
import org.thingsboard.server.common.msg.queue.ServiceType;
import org.thingsboard.server.dao.device.DeviceProfileService;
import org.thingsboard.server.dao.device.DeviceService;
import org.thingsboard.server.dao.predictive.PredictiveModelService;
import org.thingsboard.server.dao.tenant.TenantService;
import org.thingsboard.server.dao.timeseries.TimeseriesService;
import org.thingsboard.server.queue.discovery.PartitionService;
import org.thingsboard.server.queue.util.TbCoreComponent;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;

@Slf4j
@TbCoreComponent
@Service
@RequiredArgsConstructor
public class PredictiveModelTrainingService {

    private static final int PROFILE_PAGE_SIZE = 100;
    private static final int DEVICE_PAGE_SIZE = 100;
    private static final long TRAINING_DAY_MS = 24L * 60L * 60L * 1000L;

    @Value("${predictive-ml.training.max-samples:50000}")
    private int maxSamples;

    @Value("${predictive-ml.training.parallelism:2}")
    private int parallelism;

    private final TenantService tenantService;
    private final DeviceProfileService deviceProfileService;
    private final DeviceService deviceService;
    private final TimeseriesService timeseriesService;
    private final PredictiveModelService predictiveModelService;
    private final PredictiveMlClient predictiveMlClient;
    private final PartitionService partitionService;

    private ExecutorService executor;
    private final Set<DeviceProfileId> manualRetrainQueue = ConcurrentHashMap.newKeySet();

    @PostConstruct
    public void init() {
        this.executor = ThingsBoardExecutors.newWorkStealingPool(Math.max(1, parallelism), "predictive-train");
    }

    @PreDestroy
    public void destroy() {
        if (executor != null) {
            executor.shutdown();
        }
    }

    public void scheduleRetrain(TenantId tenantId, DeviceProfileId deviceProfileId) {
        manualRetrainQueue.add(deviceProfileId);
        executor.submit(() -> {
            try {
                trainProfile(tenantId, deviceProfileId, true);
            } catch (Exception e) {
                log.warn("[{}] Manual retrain failed for device profile {}: {}", tenantId, deviceProfileId, e.getMessage());
            } finally {
                manualRetrainQueue.remove(deviceProfileId);
            }
        });
    }

    @Scheduled(initialDelayString = "${predictive-ml.training.initial-delay-ms:300000}",
               fixedDelayString = "${predictive-ml.training.poll-interval-ms:60000}")
    public void scheduledTraining() {
        if (!partitionService.resolve(ServiceType.TB_CORE, TenantId.SYS_TENANT_ID, TenantId.SYS_TENANT_ID).isMyPartition()) {
            return;
        }
        try {
            PageLink tenantLink = new PageLink(PROFILE_PAGE_SIZE);
            PageData<? extends Tenant> tenantPage;
            do {
                tenantPage = tenantService.findTenants(tenantLink);
                for (Tenant tenant : tenantPage.getData()) {
                    processTenant(tenant.getId());
                }
                tenantLink = tenantLink.nextPageLink();
            } while (tenantPage.hasNext());
        } catch (Throwable t) {
            log.error("Predictive training scheduler failed", t);
        }
    }

    private void processTenant(TenantId tenantId) {
        PageLink profileLink = new PageLink(PROFILE_PAGE_SIZE);
        PageData<DeviceProfile> profilePage;
        do {
            profilePage = deviceProfileService.findDeviceProfiles(tenantId, profileLink);
            for (DeviceProfile profile : profilePage.getData()) {
                PredictiveMaintenanceConfig cfg = profile.getProfileData() == null ? null : profile.getProfileData().getPredictiveMaintenanceConfig();
                if (cfg == null || !cfg.isEnabled()) {
                    continue;
                }
                if (!shouldRetrainNow(tenantId, profile.getId(), cfg)) {
                    continue;
                }
                executor.submit(() -> {
                    try {
                        trainProfile(tenantId, profile.getId(), false);
                    } catch (Exception e) {
                        log.warn("[{}] Scheduled retrain failed for {}: {}", tenantId, profile.getId(), e.getMessage());
                    }
                });
            }
            profileLink = profileLink.nextPageLink();
        } while (profilePage.hasNext());
    }

    private boolean shouldRetrainNow(TenantId tenantId, DeviceProfileId profileId, PredictiveMaintenanceConfig cfg) {
        if (manualRetrainQueue.contains(profileId)) {
            return false;
        }
        Long lastTrained = latestTrainedAt(tenantId, profileId);
        if (lastTrained == null) {
            return true;
        }
        try {
            CronExpression expr = CronExpression.parse(cfg.getRetrainCron() == null ? "0 0 3 ? * SUN" : cfg.getRetrainCron());
            LocalDateTime base = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(lastTrained), ZoneId.systemDefault());
            LocalDateTime next = expr.next(base);
            return next != null && next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() <= System.currentTimeMillis();
        } catch (IllegalArgumentException e) {
            log.warn("Invalid retrain cron for profile {}: {}", profileId, e.getMessage());
            return false;
        }
    }

    private Long latestTrainedAt(TenantId tenantId, DeviceProfileId profileId) {
        Long latest = null;
        for (PredictiveModelType type : PredictiveModelType.values()) {
            for (PredictiveModel model : predictiveModelService.findActiveByDeviceProfileAndType(tenantId, profileId, type)) {
                if (model.getTrainedAt() != null && (latest == null || model.getTrainedAt() > latest)) {
                    latest = model.getTrainedAt();
                }
            }
        }
        return latest;
    }

    void trainProfile(TenantId tenantId, DeviceProfileId profileId, boolean manual) {
        DeviceProfile profile = deviceProfileService.findDeviceProfileById(tenantId, profileId);
        if (profile == null || profile.getProfileData() == null) {
            return;
        }
        PredictiveMaintenanceConfig cfg = profile.getProfileData().getPredictiveMaintenanceConfig();
        if (cfg == null || cfg.getTelemetryKeys() == null || cfg.getTelemetryKeys().isEmpty()) {
            log.info("[{}] Skipping profile {} — no telemetry keys configured", tenantId, profileId);
            return;
        }
        List<Map<String, Object>> samples = collectSamples(tenantId, profileId, cfg);
        if (samples.isEmpty()) {
            log.info("[{}] No telemetry samples for profile {}; skipping training", tenantId, profileId);
            return;
        }
        for (PredictiveModelType modelType : PredictiveModelType.values()) {
            trainSingle(tenantId, profile, modelType, cfg, samples);
        }
    }

    private void trainSingle(TenantId tenantId, DeviceProfile profile, PredictiveModelType modelType,
                             PredictiveMaintenanceConfig cfg, List<Map<String, Object>> samples) {
        PredictiveModel pending = new PredictiveModel();
        pending.setTenantId(tenantId);
        pending.setDeviceProfileId(profile.getId());
        pending.setModelType(modelType);
        pending.setStatus(PredictiveModelStatus.TRAINING);
        long version = System.currentTimeMillis();
        pending.setName(profile.getName() + " · " + modelType.name() + " · v" + version);
        PredictiveModel saved;
        try {
            saved = predictiveModelService.save(tenantId, pending);
        } catch (Exception e) {
            log.error("[{}] Failed to persist TRAINING row for profile {}", tenantId, profile.getId(), e);
            return;
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("tenantId", tenantId.getId().toString());
            body.put("deviceProfileId", profile.getId().getId().toString());
            body.put("modelType", modelType.name());
            body.put("featureKeys", cfg.getTelemetryKeys());
            body.put("samples", samples);
            JsonNode response = predictiveMlClient.train(body);
            String externalId = response != null && response.hasNonNull("externalModelId")
                    ? response.get("externalModelId").asText() : null;
            if (externalId == null) {
                throw new PredictiveMlClientException("predictive-ml /train did not return externalModelId");
            }
            saved.setExternalModelId(externalId);
            saved.setStatus(PredictiveModelStatus.READY);
            saved.setTrainedAt(System.currentTimeMillis());
            ObjectNode metadata = JacksonUtil.newObjectNode();
            metadata.put("sampleCount", samples.size());
            if (response.hasNonNull("metrics")) {
                metadata.set("metrics", response.get("metrics"));
            }
            saved.setTrainingMetadata(metadata);
            PredictiveModel persisted = predictiveModelService.save(tenantId, saved);
            predictiveModelService.markPriorReadyAsStale(tenantId, profile.getId(), modelType, persisted.getId());
        } catch (Exception e) {
            log.warn("[{}] Training failed for profile {} type {}: {}", tenantId, profile.getId(), modelType, e.getMessage());
            saved.setStatus(PredictiveModelStatus.FAILED);
            try {
                predictiveModelService.save(tenantId, saved);
            } catch (Exception inner) {
                log.error("[{}] Failed to mark predictive model FAILED: {}", tenantId, inner.getMessage());
            }
        }
    }

    private List<Map<String, Object>> collectSamples(TenantId tenantId, DeviceProfileId profileId, PredictiveMaintenanceConfig cfg) {
        long now = System.currentTimeMillis();
        long start = now - (long) cfg.getTrainingWindowDays() * TRAINING_DAY_MS;
        int perDeviceLimit = Math.max(1, maxSamples / DEVICE_PAGE_SIZE);
        List<Map<String, Object>> samples = new ArrayList<>();

        PageLink deviceLink = new PageLink(DEVICE_PAGE_SIZE);
        PageData<DeviceId> devicePage;
        do {
            devicePage = deviceService.findDeviceIdsByTenantIdAndDeviceProfileId(tenantId, profileId, deviceLink);
            for (DeviceId deviceId : devicePage.getData()) {
                if (samples.size() >= maxSamples) {
                    break;
                }
                List<ReadTsKvQuery> queries = new ArrayList<>();
                for (String key : cfg.getTelemetryKeys()) {
                    queries.add(new BaseReadTsKvQuery(key, start, now, 0L, perDeviceLimit, Aggregation.NONE, "ASC"));
                }
                try {
                    List<TsKvEntry> entries = timeseriesService.findAll(tenantId, deviceId, queries).get();
                    Map<Long, Map<String, Object>> byTs = new LinkedHashMap<>();
                    for (TsKvEntry e : entries) {
                        Map<String, Object> row = byTs.computeIfAbsent(e.getTs(), ts -> {
                            Map<String, Object> r = new LinkedHashMap<>();
                            r.put("ts", ts);
                            return r;
                        });
                        row.put(e.getKey(), valueOf(e));
                    }
                    for (Map<String, Object> row : byTs.values()) {
                        if (samples.size() >= maxSamples) {
                            break;
                        }
                        samples.add(row);
                    }
                } catch (Exception e) {
                    log.warn("[{}] Telemetry fetch failed for device {}: {}", tenantId, deviceId, e.getMessage());
                }
            }
            deviceLink = deviceLink.nextPageLink();
            if (samples.size() >= maxSamples) {
                break;
            }
        } while (devicePage.hasNext());
        return samples;
    }

    private Object valueOf(TsKvEntry e) {
        return switch (e.getDataType()) {
            case LONG -> e.getLongValue().orElse(null);
            case DOUBLE -> e.getDoubleValue().orElse(null);
            case BOOLEAN -> e.getBooleanValue().orElse(null);
            case JSON -> e.getJsonValue().orElse(null);
            default -> e.getStrValue().orElse(null);
        };
    }

    @SuppressWarnings("unused")
    private static List<Map<String, Object>> emptyIfNull(List<Map<String, Object>> list) {
        return list == null ? Collections.emptyList() : list;
    }
}
