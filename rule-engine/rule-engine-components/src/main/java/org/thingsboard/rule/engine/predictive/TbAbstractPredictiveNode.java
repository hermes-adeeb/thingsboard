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
import lombok.extern.slf4j.Slf4j;
import org.thingsboard.common.util.JacksonUtil;
import org.thingsboard.rule.engine.api.PredictiveMlClient;
import org.thingsboard.rule.engine.api.TbContext;
import org.thingsboard.rule.engine.api.TbNode;
import org.thingsboard.rule.engine.api.TbNodeConfiguration;
import org.thingsboard.rule.engine.api.TbNodeException;
import org.thingsboard.rule.engine.external.TbAbstractExternalNode;
import org.thingsboard.server.common.data.id.DeviceId;
import org.thingsboard.server.common.data.id.DeviceProfileId;
import org.thingsboard.server.common.data.id.PredictiveModelId;
import org.thingsboard.server.common.data.predictive.PredictiveModel;
import org.thingsboard.server.common.data.predictive.PredictiveModelType;
import org.thingsboard.server.common.msg.TbMsg;
import org.thingsboard.server.common.msg.TbMsgMetaData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
public abstract class TbAbstractPredictiveNode<C extends TbAbstractPredictiveNodeConfiguration<C>>
        extends TbAbstractExternalNode implements TbNode {

    protected C config;

    @Override
    public void init(TbContext ctx, TbNodeConfiguration configuration) throws TbNodeException {
        super.init(ctx);
        this.config = parseConfig(configuration);
        if (config.getLookupBy() == null) {
            config.setLookupBy(TbAbstractPredictiveNodeConfiguration.LookupBy.DEVICE_PROFILE);
        }
        if (config.getOutputKey() == null || config.getOutputKey().isBlank()) {
            config.setOutputKey(defaultOutputKey());
        }
    }

    protected abstract C parseConfig(TbNodeConfiguration configuration) throws TbNodeException;

    protected abstract PredictiveModelType modelType();

    protected abstract String defaultOutputKey();

    protected abstract JsonNode callPredict(PredictiveMlClient client, Map<String, Object> body);

    @Override
    public void onMsg(TbContext ctx, TbMsg msg) {
        try {
            String externalModelId = resolveExternalModelId(ctx, msg);
            if (externalModelId == null) {
                tellFailure(ctx, msg, new IllegalStateException("No READY predictive model for "
                        + modelType() + " on this originator"));
                return;
            }
            Map<String, Object> features = extractFeatures(msg);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("externalModelId", externalModelId);
            body.put("features", features);
            JsonNode response = callPredict(ctx.getPredictiveMlClient(), body);

            TbMsgMetaData metaData = msg.getMetaData().copy();
            String outputKey = config.getOutputKey();
            JsonNode value = response == null ? null : response.get(outputKey);
            if (value == null && response != null && response.size() == 1) {
                value = response.fields().next().getValue();
            }
            if (value != null) {
                metaData.putValue(outputKey, value.isValueNode() ? value.asText() : value.toString());
            }
            TbMsg out = msg.transform()
                    .metaData(metaData)
                    .build();
            tellSuccess(ctx, out);
        } catch (Exception e) {
            tellFailure(ctx, msg, e);
        }
    }

    private String resolveExternalModelId(TbContext ctx, TbMsg msg) {
        if (config.getLookupBy() == TbAbstractPredictiveNodeConfiguration.LookupBy.EXPLICIT_MODEL_ID
                && config.getModelId() != null) {
            PredictiveModel model = ctx.getPredictiveModelService().findById(ctx.getTenantId(),
                    new PredictiveModelId(config.getModelId()));
            return model == null ? null : model.getExternalModelId();
        }
        if (msg.getOriginator() == null || !(msg.getOriginator() instanceof DeviceId deviceId)) {
            return null;
        }
        DeviceProfileId profileId = ctx.getDeviceProfileCache()
                .get(ctx.getTenantId(), deviceId).getId();
        if (profileId == null) {
            return null;
        }
        List<PredictiveModel> models = ctx.getPredictiveModelService()
                .findActiveByDeviceProfileAndType(ctx.getTenantId(), profileId, modelType());
        if (models.isEmpty()) {
            return null;
        }
        return models.get(0).getExternalModelId();
    }

    private Map<String, Object> extractFeatures(TbMsg msg) {
        Map<String, Object> features = new LinkedHashMap<>();
        JsonNode payload = JacksonUtil.toJsonNode(msg.getData());
        TbMsgMetaData metaData = msg.getMetaData();
        if (config.getFeatureKeys() == null || config.getFeatureKeys().isEmpty()) {
            if (payload != null && payload.isObject()) {
                payload.fields().forEachRemaining(entry -> features.put(entry.getKey(), unwrap(entry.getValue())));
            }
            return features;
        }
        for (String key : config.getFeatureKeys()) {
            if (payload != null && payload.has(key)) {
                features.put(key, unwrap(payload.get(key)));
            } else if (metaData.getValue(key) != null) {
                features.put(key, metaData.getValue(key));
            }
        }
        return features;
    }

    private Object unwrap(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.numberValue();
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        if (node.isTextual()) {
            return node.asText();
        }
        return node.toString();
    }

    @Override
    public void destroy() {
        config = null;
    }
}
