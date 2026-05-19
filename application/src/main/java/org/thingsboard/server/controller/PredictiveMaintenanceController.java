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
package org.thingsboard.server.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.thingsboard.server.common.data.DeviceProfile;
import org.thingsboard.server.common.data.exception.ThingsboardException;
import org.thingsboard.server.common.data.id.DeviceId;
import org.thingsboard.server.common.data.id.DeviceProfileId;
import org.thingsboard.server.common.data.kv.TsKvEntry;
import org.thingsboard.server.common.data.page.PageData;
import org.thingsboard.server.common.data.page.PageLink;
import org.thingsboard.server.common.data.predictive.PredictiveMaintenanceConfig;
import org.thingsboard.server.common.data.predictive.PredictiveModel;
import org.thingsboard.server.common.data.predictive.PredictiveModelType;
import org.thingsboard.server.config.annotations.ApiOperation;
import org.thingsboard.server.dao.timeseries.TimeseriesService;
import org.thingsboard.server.queue.util.TbCoreComponent;
import org.thingsboard.server.service.entitiy.predictive.TbPredictiveModelService;
import org.thingsboard.server.service.security.permission.Operation;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

@RestController
@TbCoreComponent
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
public class PredictiveMaintenanceController extends BaseController {

    private final TbPredictiveModelService tbPredictiveModelService;

    @Autowired
    private TimeseriesService tsService;

    @ApiOperation(value = "Enable Predictive Maintenance for a device profile")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN','TENANT_ADMIN')")
    @PostMapping(value = "/predictive/{deviceProfileId}/enable")
    public DeviceProfile enable(@Parameter(description = "Device profile UUID") @PathVariable("deviceProfileId") UUID deviceProfileIdStr,
                                @RequestBody @Valid PredictiveMaintenanceConfig config) throws Exception {
        DeviceProfileId deviceProfileId = new DeviceProfileId(deviceProfileIdStr);
        checkDeviceProfileId(deviceProfileId, Operation.WRITE);
        return tbPredictiveModelService.enable(getTenantId(), deviceProfileId, config, getCurrentUser());
    }

    @ApiOperation(value = "Disable Predictive Maintenance for a device profile")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN','TENANT_ADMIN')")
    @PostMapping(value = "/predictive/{deviceProfileId}/disable")
    public DeviceProfile disable(@PathVariable("deviceProfileId") UUID deviceProfileIdStr) throws Exception {
        DeviceProfileId deviceProfileId = new DeviceProfileId(deviceProfileIdStr);
        checkDeviceProfileId(deviceProfileId, Operation.WRITE);
        return tbPredictiveModelService.disable(getTenantId(), deviceProfileId, getCurrentUser());
    }

    @ApiOperation(value = "Trigger an immediate retrain for a device profile")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN','TENANT_ADMIN')")
    @PostMapping(value = "/predictive/{deviceProfileId}/retrain")
    public void retrain(@PathVariable("deviceProfileId") UUID deviceProfileIdStr) throws Exception {
        DeviceProfileId deviceProfileId = new DeviceProfileId(deviceProfileIdStr);
        checkDeviceProfileId(deviceProfileId, Operation.WRITE);
        tbPredictiveModelService.triggerRetrain(getTenantId(), deviceProfileId, getCurrentUser());
    }

    @ApiOperation(value = "List predictive models for the current tenant")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN','TENANT_ADMIN')")
    @GetMapping(value = "/predictive/models")
    public PageData<PredictiveModel> getModels(@RequestParam(required = false) UUID deviceProfileId,
                                               @RequestParam int pageSize,
                                               @RequestParam int page,
                                               @RequestParam(required = false) String textSearch,
                                               @RequestParam(required = false) String sortProperty,
                                               @RequestParam(required = false) String sortOrder) throws ThingsboardException {
        PageLink pageLink = createPageLink(pageSize, page, textSearch, sortProperty, sortOrder);
        DeviceProfileId profileId = deviceProfileId == null ? null : new DeviceProfileId(deviceProfileId);
        if (profileId != null) {
            checkDeviceProfileId(profileId, Operation.READ);
        }
        return tbPredictiveModelService.findModels(getTenantId(), profileId, pageLink);
    }

    @ApiOperation(value = "Latest predictive score for a device")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN','TENANT_ADMIN')")
    @GetMapping(value = "/predictive/scores/latest")
    public List<TsKvEntry> getLatestScore(@RequestParam UUID deviceId,
                                          @RequestParam PredictiveModelType modelType) throws ThingsboardException, ExecutionException, InterruptedException {
        DeviceId did = new DeviceId(deviceId);
        checkDeviceId(did, Operation.READ_TELEMETRY);
        String key = switch (modelType) {
            case ANOMALY -> "anomalyScore";
            case FAILURE_PROB -> "failureProbability";
            case RUL -> "remainingUsefulLifeHours";
        };
        return tsService.findLatest(getTenantId(), did, List.of(key)).get();
    }
}
