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
package org.thingsboard.rule.engine.predictive;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class TbAnomalyScoreNodeConfiguration extends TbAbstractPredictiveNodeConfiguration<TbAnomalyScoreNodeConfiguration> {

    private Double anomalyThreshold;

    @Override
    public TbAnomalyScoreNodeConfiguration defaultConfiguration() {
        TbAnomalyScoreNodeConfiguration cfg = new TbAnomalyScoreNodeConfiguration();
        cfg.setLookupBy(LookupBy.DEVICE_PROFILE);
        cfg.setOutputKey("anomalyScore");
        cfg.setAnomalyThreshold(0.7);
        return cfg;
    }
}
