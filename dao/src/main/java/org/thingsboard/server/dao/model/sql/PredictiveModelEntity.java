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
package org.thingsboard.server.dao.model.sql;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.thingsboard.server.common.data.id.DeviceProfileId;
import org.thingsboard.server.common.data.id.PredictiveModelId;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.data.predictive.PredictiveModel;
import org.thingsboard.server.common.data.predictive.PredictiveModelStatus;
import org.thingsboard.server.common.data.predictive.PredictiveModelType;
import org.thingsboard.server.dao.model.BaseSqlEntity;
import org.thingsboard.server.dao.model.ModelConstants;
import org.thingsboard.server.dao.util.mapping.JsonConverter;

import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = ModelConstants.PREDICTIVE_MODEL_TABLE_NAME)
public class PredictiveModelEntity extends BaseSqlEntity<PredictiveModel> {

    @Column(name = ModelConstants.PREDICTIVE_MODEL_TENANT_ID_COLUMN)
    private UUID tenantId;

    @Column(name = ModelConstants.PREDICTIVE_MODEL_DEVICE_PROFILE_ID_COLUMN)
    private UUID deviceProfileId;

    @Column(name = ModelConstants.PREDICTIVE_MODEL_NAME_COLUMN)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = ModelConstants.PREDICTIVE_MODEL_STATUS_COLUMN)
    private PredictiveModelStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = ModelConstants.PREDICTIVE_MODEL_TYPE_COLUMN)
    private PredictiveModelType modelType;

    @Column(name = ModelConstants.PREDICTIVE_MODEL_TRAINED_AT_COLUMN)
    private Long trainedAt;

    @Column(name = ModelConstants.PREDICTIVE_MODEL_EXTERNAL_ID_COLUMN)
    private String externalModelId;

    @Convert(converter = JsonConverter.class)
    @Column(name = ModelConstants.PREDICTIVE_MODEL_TRAINING_METADATA_COLUMN)
    private JsonNode trainingMetadata;

    public PredictiveModelEntity() {
        super();
    }

    public PredictiveModelEntity(PredictiveModel model) {
        super(model);
        if (model.getTenantId() != null) {
            this.tenantId = model.getTenantId().getId();
        }
        if (model.getDeviceProfileId() != null) {
            this.deviceProfileId = model.getDeviceProfileId().getId();
        }
        this.name = model.getName();
        this.status = model.getStatus();
        this.modelType = model.getModelType();
        this.trainedAt = model.getTrainedAt();
        this.externalModelId = model.getExternalModelId();
        this.trainingMetadata = model.getTrainingMetadata();
    }

    @Override
    public PredictiveModel toData() {
        PredictiveModel model = new PredictiveModel();
        model.setId(new PredictiveModelId(id));
        model.setCreatedTime(createdTime);
        if (tenantId != null) {
            model.setTenantId(TenantId.fromUUID(tenantId));
        }
        if (deviceProfileId != null) {
            model.setDeviceProfileId(new DeviceProfileId(deviceProfileId));
        }
        model.setName(name);
        model.setStatus(status);
        model.setModelType(modelType);
        model.setTrainedAt(trainedAt);
        model.setExternalModelId(externalModelId);
        model.setTrainingMetadata(trainingMetadata);
        return model;
    }
}
