package io.sentinel.sre.api.anomaly;

import io.sentinel.sre.application.anomaly.AnomalyDetectionAgent;
import io.sentinel.sre.domain.anomaly.AnomalyEvidence;
import io.sentinel.sre.domain.anomaly.AnomalySeverity;
import io.sentinel.sre.domain.time.Clock;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Path("/api/v1/anomalies")
@Produces(MediaType.APPLICATION_JSON)
public class AnomalyResource {

    private final AnomalyDetectionAgent agent;
    private final Clock clock;

    @Inject
    public AnomalyResource(AnomalyDetectionAgent agent, Clock clock) {
        this.agent = agent;
        this.clock = clock;
    }

    @GET
    public List<AnomalyEvidence> anomalies(
            @QueryParam("ruleId") String ruleId,
            @QueryParam("anomalyType") String anomalyType,
            @QueryParam("minSeverity") String minSeverity) {

        Instant now = clock.now();
        List<AnomalyEvidence> all = agent.detectAll(now);

        return all.stream()
                .filter(e -> ruleId == null || ruleId.equals(e.detectionRuleId()))
                .filter(e -> anomalyType == null || anomalyType.equalsIgnoreCase(e.anomalyType().name()))
                .filter(e -> minSeverity == null || meetsMinSeverity(e.severity(), minSeverity))
                .collect(Collectors.toList());
    }

    private boolean meetsMinSeverity(AnomalySeverity severity, String minSeverityStr) {
        try {
            AnomalySeverity min = AnomalySeverity.valueOf(minSeverityStr.toUpperCase());
            return severity.ordinal() <= min.ordinal();
        } catch (IllegalArgumentException e) {
            return true;
        }
    }
}
