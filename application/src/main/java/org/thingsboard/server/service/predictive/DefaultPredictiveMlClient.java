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
package org.thingsboard.server.service.predictive;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import org.thingsboard.common.util.JacksonUtil;
import org.thingsboard.rule.engine.api.PredictiveMlClient;
import org.thingsboard.server.queue.util.TbCoreComponent;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@TbCoreComponent
@Component
public class DefaultPredictiveMlClient implements PredictiveMlClient {

    private static final int FAILURE_THRESHOLD = 5;
    private static final long OPEN_COOLDOWN_MS = 30_000L;
    private static final int BULKHEAD_PERMITS = 16;

    @Value("${predictive-ml.url:http://localhost:8082}")
    private String baseUrl;

    @Value("${predictive-ml.auth-token:change-me}")
    private String authToken;

    @Value("${predictive-ml.timeout-ms:5000}")
    private long timeoutMs;

    private RestTemplate restTemplate;
    private final Semaphore bulkhead = new Semaphore(BULKHEAD_PERMITS);
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicLong openUntil = new AtomicLong(0L);

    @PostConstruct
    public void init() {
        this.restTemplate = new RestTemplateBuilder()
                .connectTimeout(Duration.ofMillis(timeoutMs))
                .readTimeout(Duration.ofMillis(timeoutMs))
                .build();
    }

    @PreDestroy
    public void destroy() {
        // RestTemplate has no resource cleanup hook — included for symmetry.
    }

    @Override
    public JsonNode train(Map<String, Object> body) {
        return call(HttpMethod.POST, "/train", body);
    }

    @Override
    public JsonNode predictAnomaly(Map<String, Object> body) {
        return call(HttpMethod.POST, "/predict/anomaly", body);
    }

    @Override
    public JsonNode predictFailureProbability(Map<String, Object> body) {
        return call(HttpMethod.POST, "/predict/failure-probability", body);
    }

    @Override
    public JsonNode predictRul(Map<String, Object> body) {
        return call(HttpMethod.POST, "/predict/rul", body);
    }

    @Override
    public JsonNode getModel(String externalModelId) {
        return call(HttpMethod.GET, "/model/" + externalModelId, null);
    }

    @Override
    public void deleteModel(String externalModelId) {
        call(HttpMethod.DELETE, "/model/" + externalModelId, null);
    }

    private JsonNode call(HttpMethod method, String path, Object body) {
        if (isCircuitOpen()) {
            throw new PredictiveMlClientException("predictive-ml circuit breaker is OPEN");
        }
        if (!bulkhead.tryAcquire()) {
            throw new PredictiveMlClientException("predictive-ml bulkhead exhausted");
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(authToken);
            HttpEntity<?> entity = new HttpEntity<>(body, headers);
            String url = UriComponentsBuilder.fromHttpUrl(baseUrl).path(path).toUriString();
            ResponseEntity<String> resp = restTemplate.exchange(url, method, entity, String.class);
            recordSuccess();
            String text = resp.getBody();
            if (text == null || text.isBlank()) {
                return JacksonUtil.newObjectNode();
            }
            return JacksonUtil.toJsonNode(text);
        } catch (HttpStatusCodeException e) {
            recordFailure();
            log.warn("predictive-ml {} {} returned {}: {}", method, path, e.getStatusCode(), e.getResponseBodyAsString());
            throw new PredictiveMlClientException("predictive-ml HTTP " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            recordFailure();
            log.warn("predictive-ml {} {} failed: {}", method, path, e.getMessage());
            throw new PredictiveMlClientException("predictive-ml call failed", e);
        } finally {
            bulkhead.release();
        }
    }

    private boolean isCircuitOpen() {
        long until = openUntil.get();
        if (until == 0L) {
            return false;
        }
        if (System.currentTimeMillis() >= until) {
            openUntil.compareAndSet(until, 0L);
            consecutiveFailures.set(0);
            return false;
        }
        return true;
    }

    private void recordSuccess() {
        consecutiveFailures.set(0);
        openUntil.set(0L);
    }

    private void recordFailure() {
        if (consecutiveFailures.incrementAndGet() >= FAILURE_THRESHOLD) {
            openUntil.set(System.currentTimeMillis() + OPEN_COOLDOWN_MS);
            log.warn("predictive-ml circuit breaker tripped — cooling down for {} ms", OPEN_COOLDOWN_MS);
        }
    }

    public long getTimeoutMs() {
        return timeoutMs;
    }

    public long getReadTimeoutSeconds() {
        return TimeUnit.MILLISECONDS.toSeconds(timeoutMs);
    }
}
