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

import org.junit.jupiter.api.Test;
import org.thingsboard.server.common.data.device.profile.DeviceProfileData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PredictiveMaintenanceConfigTest {

    @Test
    void defaultsAreApplied() {
        PredictiveMaintenanceConfig cfg = new PredictiveMaintenanceConfig();
        assertThat(cfg.getTrainingWindowDays()).isEqualTo(30);
        assertThat(cfg.getRetrainCron()).isEqualTo("0 0 3 ? * SUN");
        assertThat(cfg.getThresholds().getAnomalyScore()).isEqualTo(0.7);
        assertThat(cfg.getThresholds().getFailureProbability()).isEqualTo(0.5);
    }

    @Test
    void deviceProfileDataAcceptsTheConfigField() {
        PredictiveMaintenanceConfig cfg = new PredictiveMaintenanceConfig();
        cfg.setEnabled(true);
        cfg.setTelemetryKeys(List.of("temperature", "vibration"));

        DeviceProfileData data = new DeviceProfileData();
        data.setPredictiveMaintenanceConfig(cfg);

        assertThat(data.getPredictiveMaintenanceConfig()).isNotNull();
        assertThat(data.getPredictiveMaintenanceConfig().isEnabled()).isTrue();
        assertThat(data.getPredictiveMaintenanceConfig().getTelemetryKeys())
                .containsExactly("temperature", "vibration");
    }
}
