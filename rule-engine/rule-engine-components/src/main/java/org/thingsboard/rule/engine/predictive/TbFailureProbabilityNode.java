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

import com.fasterxml.jackson.databind.JsonNode;
import org.thingsboard.rule.engine.api.PredictiveMlClient;
import org.thingsboard.rule.engine.api.RuleNode;
import org.thingsboard.rule.engine.api.TbNodeConfiguration;
import org.thingsboard.rule.engine.api.TbNodeException;
import org.thingsboard.rule.engine.api.util.TbNodeUtils;
import org.thingsboard.server.common.data.plugin.ComponentType;
import org.thingsboard.server.common.data.predictive.PredictiveModelType;

import java.util.Map;

@RuleNode(
        type = ComponentType.EXTERNAL,
        name = "predictive failure probability",
        configClazz = TbFailureProbabilityNodeConfiguration.class,
        nodeDescription = "Calls the predictive-ml microservice to compute the probability of imminent failure",
        nodeDetails = "POSTs feature values to /predict/failure-probability and writes the result under the configured metadata key. " +
                "Output: <code>Success</code>, <code>Failure</code>.",
        configDirective = "tbExternalNodePredictiveFailureProbabilityConfig"
)
public class TbFailureProbabilityNode extends TbAbstractPredictiveNode<TbFailureProbabilityNodeConfiguration> {

    @Override
    protected TbFailureProbabilityNodeConfiguration parseConfig(TbNodeConfiguration configuration) throws TbNodeException {
        return TbNodeUtils.convert(configuration, TbFailureProbabilityNodeConfiguration.class);
    }

    @Override
    protected PredictiveModelType modelType() {
        return PredictiveModelType.FAILURE_PROB;
    }

    @Override
    protected String defaultOutputKey() {
        return "failureProbability";
    }

    @Override
    protected JsonNode callPredict(PredictiveMlClient client, Map<String, Object> body) {
        return client.predictFailureProbability(body);
    }
}
