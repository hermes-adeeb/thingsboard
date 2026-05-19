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
package org.thingsboard.server.service.entitiy.predictive;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.thingsboard.server.common.data.DeviceProfile;
import org.thingsboard.server.common.data.EntityType;
import org.thingsboard.server.common.data.User;
import org.thingsboard.server.common.data.audit.ActionType;
import org.thingsboard.server.common.data.device.profile.DeviceProfileData;
import org.thingsboard.server.common.data.id.DeviceProfileId;
import org.thingsboard.server.common.data.id.PredictiveModelId;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.data.page.PageData;
import org.thingsboard.server.common.data.page.PageLink;
import org.thingsboard.server.common.data.predictive.PredictiveMaintenanceConfig;
import org.thingsboard.server.common.data.predictive.PredictiveModel;
import org.thingsboard.server.dao.device.DeviceProfileService;
import org.thingsboard.server.dao.predictive.PredictiveModelService;
import org.thingsboard.server.service.entitiy.AbstractTbEntityService;
import org.thingsboard.server.service.predictive.PredictiveModelTrainingService;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultTbPredictiveModelService extends AbstractTbEntityService implements TbPredictiveModelService {

    private final DeviceProfileService deviceProfileService;
    private final PredictiveModelService predictiveModelService;
    @Lazy
    private final PredictiveModelTrainingService trainingService;

    @Override
    public DeviceProfile enable(TenantId tenantId, DeviceProfileId deviceProfileId, PredictiveMaintenanceConfig config, User user) throws Exception {
        DeviceProfile profile = checkNotNull(deviceProfileService.findDeviceProfileById(tenantId, deviceProfileId));
        DeviceProfileData data = profile.getProfileData();
        if (data == null) {
            data = new DeviceProfileData();
            profile.setProfileData(data);
        }
        config.setEnabled(true);
        data.setPredictiveMaintenanceConfig(config);
        DeviceProfile saved = deviceProfileService.saveDeviceProfile(profile);
        logEntityActionService.logEntityAction(tenantId, saved.getId(), saved, ActionType.UPDATED, user);
        return saved;
    }

    @Override
    public DeviceProfile disable(TenantId tenantId, DeviceProfileId deviceProfileId, User user) throws Exception {
        DeviceProfile profile = checkNotNull(deviceProfileService.findDeviceProfileById(tenantId, deviceProfileId));
        DeviceProfileData data = profile.getProfileData();
        if (data != null && data.getPredictiveMaintenanceConfig() != null) {
            data.getPredictiveMaintenanceConfig().setEnabled(false);
        }
        DeviceProfile saved = deviceProfileService.saveDeviceProfile(profile);
        logEntityActionService.logEntityAction(tenantId, saved.getId(), saved, ActionType.UPDATED, user);
        return saved;
    }

    @Override
    public void triggerRetrain(TenantId tenantId, DeviceProfileId deviceProfileId, User user) throws Exception {
        DeviceProfile profile = checkNotNull(deviceProfileService.findDeviceProfileById(tenantId, deviceProfileId));
        if (profile.getProfileData() == null || profile.getProfileData().getPredictiveMaintenanceConfig() == null
                || !profile.getProfileData().getPredictiveMaintenanceConfig().isEnabled()) {
            throw new IllegalStateException("Predictive maintenance is not enabled for this device profile");
        }
        trainingService.scheduleRetrain(tenantId, deviceProfileId);
        logEntityActionService.logEntityAction(tenantId, deviceProfileId, profile, ActionType.UPDATED, user);
    }

    @Override
    public PageData<PredictiveModel> findModels(TenantId tenantId, DeviceProfileId deviceProfileId, PageLink pageLink) {
        if (deviceProfileId == null) {
            return predictiveModelService.findByTenantId(tenantId, pageLink);
        }
        return predictiveModelService.findByTenantIdAndDeviceProfileId(tenantId, deviceProfileId, pageLink);
    }

    @Override
    public PredictiveModel save(PredictiveModel model, User user) throws Exception {
        ActionType actionType = model.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        TenantId tenantId = model.getTenantId();
        try {
            PredictiveModel saved = checkNotNull(predictiveModelService.save(tenantId, model));
            logEntityActionService.logEntityAction(tenantId, saved.getId(), saved, actionType, user);
            return saved;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.PREDICTIVE_MODEL), model, actionType, user, e);
            throw e;
        }
    }

    @Override
    public PredictiveModel findById(TenantId tenantId, PredictiveModelId modelId) {
        return predictiveModelService.findById(tenantId, modelId);
    }

    @Override
    public void delete(PredictiveModel model, User user) {
        ActionType actionType = ActionType.DELETED;
        TenantId tenantId = model.getTenantId();
        PredictiveModelId id = model.getId();
        try {
            predictiveModelService.deleteById(tenantId, id);
            logEntityActionService.logEntityAction(tenantId, id, model, actionType, user);
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, id, model, actionType, user, e);
            throw e;
        }
    }
}
