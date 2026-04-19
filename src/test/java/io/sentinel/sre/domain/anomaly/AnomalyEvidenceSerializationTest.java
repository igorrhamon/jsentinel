package io.sentinel.sre.domain.anomaly;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnomalyEvidenceSerializationTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void fullyPopulated_serializesAll16MandatoryFields() throws Exception {
        AnomalyEvidence evidence = new AnomalyEvidence(
                AnomalyType.SPIKE,
                "http_requests_total{job=\"api\"}",
                "api-spike-rule",
                Instant.parse("2026-04-19T14:00:00Z"),
                Instant.parse("2026-04-19T14:05:00Z"),
                Instant.parse("2026-04-18T14:00:00Z"),
                Instant.parse("2026-04-19T14:00:00Z"),
                Instant.parse("2026-04-19T14:05:01Z"),
                "sha256:abc123",
                2.47,
                0.12,
                2.35,
                1958.3,
                AnomalySeverity.CRITICAL,
                AnomalyConfidence.FULL,
                List.of(AnomalyType.SUSTAINED_DEVIATION));

        String json = mapper.writeValueAsString(evidence);
        JsonNode node = mapper.readTree(json);

        assertNotNull(node.get("anomalyType"), "anomalyType");
        assertNotNull(node.get("metricName"), "metricName");
        assertNotNull(node.get("detectionRuleId"), "detectionRuleId");
        assertNotNull(node.get("detectionWindowStart"), "detectionWindowStart");
        assertNotNull(node.get("detectionWindowEnd"), "detectionWindowEnd");
        assertNotNull(node.get("baselineWindowStart"), "baselineWindowStart");
        assertNotNull(node.get("baselineWindowEnd"), "baselineWindowEnd");
        assertNotNull(node.get("evaluationTimestamp"), "evaluationTimestamp");
        assertNotNull(node.get("traceabilityHash"), "traceabilityHash");
        assertNotNull(node.get("observedValue"), "observedValue");
        assertNotNull(node.get("baselineValue"), "baselineValue");
        assertNotNull(node.get("deviationMagnitude"), "deviationMagnitude");
        assertNotNull(node.get("deviationPercent"), "deviationPercent");
        assertNotNull(node.get("severity"), "severity");
        assertNotNull(node.get("confidence"), "confidence");
        assertNotNull(node.get("contributingAnomalyTypes"), "contributingAnomalyTypes");

        assertEquals("SPIKE", node.get("anomalyType").asText());
        assertEquals("CRITICAL", node.get("severity").asText());
        assertEquals("FULL", node.get("confidence").asText());
        assertTrue(node.get("contributingAnomalyTypes").isArray());
        assertEquals(1, node.get("contributingAnomalyTypes").size());
    }

    @Test
    void nullableFields_serializeCorrectly() throws Exception {
        AnomalyEvidence evidence = new AnomalyEvidence(
                AnomalyType.NO_ANOMALY,
                "metric", "rule1",
                null, null,
                Instant.parse("2026-04-18T00:00:00Z"),
                Instant.parse("2026-04-19T00:00:00Z"),
                Instant.parse("2026-04-19T00:00:01Z"),
                "sha256:xyz",
                null, null, null, null,
                AnomalySeverity.NONE,
                AnomalyConfidence.INCONCLUSIVE,
                List.of());

        String json = mapper.writeValueAsString(evidence);
        JsonNode node = mapper.readTree(json);

        assertEquals("NO_ANOMALY", node.get("anomalyType").asText());
        assertEquals("NONE", node.get("severity").asText());
        assertEquals("INCONCLUSIVE", node.get("confidence").asText());
        assertTrue(node.get("contributingAnomalyTypes").isArray());
        assertEquals(0, node.get("contributingAnomalyTypes").size());
    }
}
