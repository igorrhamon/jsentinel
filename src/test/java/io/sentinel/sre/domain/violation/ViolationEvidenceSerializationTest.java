package io.sentinel.sre.domain.violation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ViolationEvidenceSerializationTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @Test
    void fullyPopulated_serializesAllMandatoryFields() throws Exception {
        ViolationEvidence evidence = new ViolationEvidence(
                EvidenceType.SLO_VIOLATION,
                "checkout-api-policy",
                "1.0.0",
                "checkout-api",
                "availability",
                Instant.parse("2026-04-19T11:00:00Z"),
                Instant.parse("2026-04-19T12:00:00Z"),
                Instant.parse("2026-04-19T12:00:01Z"),
                "abc123hash",
                EvidenceSeverity.HIGH,
                EvidenceConfidence.FULL,
                0.985,
                0.99,
                150.0,
                0.015,
                null,
                null,
                FailureReason.NONE);

        String json = mapper.writeValueAsString(evidence);
        JsonNode node = mapper.readTree(json);

        assertNotNull(node.get("evidenceType"), "evidenceType must be present");
        assertNotNull(node.get("policyId"), "policyId must be present");
        assertNotNull(node.get("policyVersion"), "policyVersion must be present");
        assertNotNull(node.get("serviceId"), "serviceId must be present");
        assertNotNull(node.get("sliId"), "sliId must be present");
        assertNotNull(node.get("evaluationWindowStart"), "evaluationWindowStart must be present");
        assertNotNull(node.get("evaluationWindowEnd"), "evaluationWindowEnd must be present");
        assertNotNull(node.get("evaluationTimestamp"), "evaluationTimestamp must be present");
        assertNotNull(node.get("traceabilityHash"), "traceabilityHash must be present");
        assertNotNull(node.get("severity"), "severity must be present");
        assertNotNull(node.get("confidence"), "confidence must be present");
        assertNotNull(node.get("metricValue"), "metricValue must be present");
        assertNotNull(node.get("sloTarget"), "sloTarget must be present");
        assertNotNull(node.get("errorBudgetConsumedPercent"), "errorBudgetConsumedPercent must be present");
        assertNotNull(node.get("burnRate"), "burnRate must be present");
        assertNotNull(node.get("failureReason"), "failureReason must be present");

        assertEquals("SLO_VIOLATION", node.get("evidenceType").asText());
        assertEquals("HIGH", node.get("severity").asText());
        assertEquals("FULL", node.get("confidence").asText());
    }

    @Test
    void nullableFields_serializeCorrectly() throws Exception {
        ViolationEvidence evidence = new ViolationEvidence(
                EvidenceType.DATA_MISSING,
                "pol1", "1.0.0", "svc1", "sli1",
                null, null,
                Instant.parse("2026-04-19T12:00:00Z"),
                "hash456",
                EvidenceSeverity.NONE,
                EvidenceConfidence.INCONCLUSIVE,
                null, 0.99, null, null, null, null,
                FailureReason.MISSING_DATA);

        String json = mapper.writeValueAsString(evidence);
        JsonNode node = mapper.readTree(json);

        assertEquals("DATA_MISSING", node.get("evidenceType").asText());
        assertEquals("NONE", node.get("severity").asText());
        assertEquals("MISSING_DATA", node.get("failureReason").asText());
    }
}
