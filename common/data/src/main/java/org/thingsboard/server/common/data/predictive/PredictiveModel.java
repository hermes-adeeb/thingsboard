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
package org.thingsboard.server.common.data.predictive;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.thingsboard.server.common.data.BaseData;
import org.thingsboard.server.common.data.HasName;
import org.thingsboard.server.common.data.HasTenantId;
import org.thingsboard.server.common.data.id.DeviceProfileId;
import org.thingsboard.server.common.data.id.PredictiveModelId;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.data.validation.Length;

@EqualsAndHashCode(callSuper = true)
@Data
@ToString
public class PredictiveModel extends BaseData<PredictiveModelId> implements HasTenantId, HasName {

    @Schema(description = "JSON object with Tenant Id")
    private TenantId tenantId;

    @Schema(description = "JSON object with Device Profile Id this model belongs to", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull
    private DeviceProfileId deviceProfileId;

    @Schema(description = "Auto-generated display name in the form '<deviceProfileName> · <modelType> · v<version>'")
    @Length(fieldName = "name", max = 255)
    private String name;

    @Schema(description = "Type of model: ANOMALY, FAILURE_PROB, or RUL", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull
    private PredictiveModelType modelType;

    @Schema(description = "Lifecycle status: TRAINING, READY, FAILED, STALE", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull
    private PredictiveModelStatus status;

    @Schema(description = "When training completed (epoch ms); null while training")
    private Long trainedAt;

    @Schema(description = "Identifier of the model artifact stored by the predictive-ml microservice")
    @Length(fieldName = "externalModelId", max = 64)
    private String externalModelId;

    @Schema(description = "Free-form metrics emitted by the trainer (sample count, RMSE, AUC, etc.)")
    private JsonNode trainingMetadata;

    public PredictiveModel() {
        super();
    }

    public PredictiveModel(PredictiveModelId id) {
        super(id);
    }

    public PredictiveModel(PredictiveModel other) {
        super(other);
        this.tenantId = other.tenantId;
        this.deviceProfileId = other.deviceProfileId;
        this.name = other.name;
        this.modelType = other.modelType;
        this.status = other.status;
        this.trainedAt = other.trainedAt;
        this.externalModelId = other.externalModelId;
        this.trainingMetadata = other.trainingMetadata;
    }

    @Override
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Schema(description = "Predictive model display name", accessMode = Schema.AccessMode.READ_ONLY)
    public String getName() {
        return name;
    }
}
