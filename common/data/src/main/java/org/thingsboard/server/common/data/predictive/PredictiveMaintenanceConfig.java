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

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Schema
@Data
@NoArgsConstructor
public class PredictiveMaintenanceConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Whether predictive maintenance is enabled for this device profile")
    private boolean enabled;

    @Schema(description = "Telemetry keys used as input features for the model")
    private List<String> telemetryKeys;

    @Schema(description = "Number of days of history used for training", example = "30")
    private int trainingWindowDays = 30;

    @Schema(description = "Spring cron expression for periodic retraining", example = "0 0 3 ? * SUN")
    private String retrainCron = "0 0 3 ? * SUN";

    @Schema(description = "Output thresholds for downstream rule routing")
    private Thresholds thresholds = new Thresholds();

    @Data
    @NoArgsConstructor
    public static class Thresholds implements Serializable {
        private static final long serialVersionUID = 1L;
        private double anomalyScore = 0.7;
        private double failureProbability = 0.5;
    }
}
