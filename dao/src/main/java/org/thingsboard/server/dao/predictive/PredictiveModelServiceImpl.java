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
package org.thingsboard.server.dao.predictive;

import com.google.common.util.concurrent.FluentFuture;
import com.google.common.util.concurrent.Futures;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thingsboard.server.common.data.EntityType;
import org.thingsboard.server.common.data.id.DeviceProfileId;
import org.thingsboard.server.common.data.id.EntityId;
import org.thingsboard.server.common.data.id.HasId;
import org.thingsboard.server.common.data.id.PredictiveModelId;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.data.page.PageData;
import org.thingsboard.server.common.data.page.PageLink;
import org.thingsboard.server.common.data.predictive.PredictiveModel;
import org.thingsboard.server.common.data.predictive.PredictiveModelStatus;
import org.thingsboard.server.common.data.predictive.PredictiveModelType;
import org.thingsboard.server.dao.DaoUtil;
import org.thingsboard.server.dao.entity.AbstractEntityService;
import org.thingsboard.server.dao.eventsourcing.DeleteEntityEvent;
import org.thingsboard.server.dao.eventsourcing.SaveEntityEvent;
import org.thingsboard.server.dao.model.sql.PredictiveModelEntity;
import org.thingsboard.server.dao.sql.predictive.PredictiveModelRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PredictiveModelServiceImpl extends AbstractEntityService implements PredictiveModelService {

    private final PredictiveModelRepository repository;

    @Override
    public PredictiveModel save(TenantId tenantId, PredictiveModel model) {
        log.trace("Executing save predictive model [{}]", model);
        if (model.getStatus() == null) {
            model.setStatus(PredictiveModelStatus.TRAINING);
        }
        boolean created = model.getId() == null;
        PredictiveModelEntity saved = repository.save(new PredictiveModelEntity(model));
        PredictiveModel result = saved.toData();
        eventPublisher.publishEvent(SaveEntityEvent.builder().tenantId(tenantId).entityId(result.getId()).entity(result).created(created).build());
        return result;
    }

    @Override
    public PredictiveModel findById(TenantId tenantId, PredictiveModelId id) {
        return DaoUtil.getData(repository.findById(id.getId()));
    }

    @Override
    public PageData<PredictiveModel> findByTenantId(TenantId tenantId, PageLink pageLink) {
        return DaoUtil.toPageData(repository.findByTenantId(tenantId.getId(), pageLink.getTextSearch(), DaoUtil.toPageable(pageLink)));
    }

    @Override
    public PageData<PredictiveModel> findByTenantIdAndDeviceProfileId(TenantId tenantId, DeviceProfileId deviceProfileId, PageLink pageLink) {
        return DaoUtil.toPageData(repository.findByTenantIdAndDeviceProfileId(tenantId.getId(), deviceProfileId.getId(), pageLink.getTextSearch(), DaoUtil.toPageable(pageLink)));
    }

    @Override
    public List<PredictiveModel> findActiveByDeviceProfileAndType(TenantId tenantId, DeviceProfileId deviceProfileId, PredictiveModelType modelType) {
        return DaoUtil.convertDataList(repository.findByTenantIdAndDeviceProfileIdAndModelTypeAndStatus(
                tenantId.getId(), deviceProfileId.getId(), modelType, PredictiveModelStatus.READY));
    }

    @Override
    public void deleteById(TenantId tenantId, PredictiveModelId id) {
        repository.findById(id.getId()).ifPresent(entity -> {
            repository.deleteById(id.getId());
            eventPublisher.publishEvent(DeleteEntityEvent.builder().tenantId(tenantId).entityId(id).entity(entity.toData()).build());
        });
    }

    @Override
    public void deleteByDeviceProfileId(TenantId tenantId, DeviceProfileId deviceProfileId) {
        repository.deleteByDeviceProfileId(deviceProfileId.getId());
    }

    @Override
    @Transactional
    public PredictiveModel updateStatus(TenantId tenantId, PredictiveModelId id, PredictiveModelStatus status) {
        PredictiveModelEntity entity = repository.findById(id.getId()).orElseThrow(() ->
                new IllegalStateException("Predictive model not found: " + id));
        entity.setStatus(status);
        PredictiveModelEntity saved = repository.save(entity);
        return saved.toData();
    }

    @Override
    @Transactional
    public void markPriorReadyAsStale(TenantId tenantId, DeviceProfileId deviceProfileId, PredictiveModelType modelType, PredictiveModelId keepId) {
        UUID keepUuid = keepId == null ? null : keepId.getId();
        repository.findByTenantIdAndDeviceProfileIdAndModelTypeAndStatus(tenantId.getId(), deviceProfileId.getId(), modelType, PredictiveModelStatus.READY)
                .stream()
                .filter(entity -> keepUuid == null || !entity.getUuid().equals(keepUuid))
                .forEach(entity -> {
                    entity.setStatus(PredictiveModelStatus.STALE);
                    repository.save(entity);
                });
    }

    @Override
    public Optional<HasId<?>> findEntity(TenantId tenantId, EntityId entityId) {
        return Optional.ofNullable(findById(tenantId, new PredictiveModelId(entityId.getId())));
    }

    @Override
    public FluentFuture<Optional<HasId<?>>> findEntityAsync(TenantId tenantId, EntityId entityId) {
        return FluentFuture.from(Futures.immediateFuture(findEntity(tenantId, entityId)));
    }

    @Override
    @Transactional
    public void deleteEntity(TenantId tenantId, EntityId id, boolean force) {
        deleteById(tenantId, (PredictiveModelId) id);
    }

    @Override
    public void deleteByTenantId(TenantId tenantId) {
        repository.deleteByTenantId(tenantId.getId());
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.PREDICTIVE_MODEL;
    }

}
