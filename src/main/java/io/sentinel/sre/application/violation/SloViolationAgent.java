package io.sentinel.sre.application.violation;

import io.sentinel.sre.application.engine.GlobalHealthAggregationService;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.GlobalHealthSnapshot;
import io.sentinel.sre.domain.evaluation.ServiceHealthSummary;
import io.sentinel.sre.domain.violation.EvidenceType;
import io.sentinel.sre.domain.violation.ViolationEvidence;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import io.micrometer.core.instrument.Timer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class SloViolationAgent {

    private final GlobalHealthAggregationService aggregationService;
    private final SloViolationAnalyzer analyzer;
    private final SentinelMetrics sentinelMetrics;

    @Inject
    public SloViolationAgent(GlobalHealthAggregationService aggregationService,
                              SloViolationAnalyzer analyzer,
                              SentinelMetrics sentinelMetrics) {
        this.aggregationService = aggregationService;
        this.analyzer = analyzer;
        this.sentinelMetrics = sentinelMetrics;
    }

    public List<ViolationEvidence> analyzeAll(Instant evaluationTimestamp) {
        GlobalHealthSnapshot snapshot = aggregationService.currentSnapshot();
        List<ViolationEvidence> results = new ArrayList<>();

        for (ServiceHealthSummary service : snapshot.services()) {
            for (EvaluationResult sliResult : service.sliResults()) {
                Timer.Sample sample = sentinelMetrics.startViolationSample();
                ViolationEvidence evidence = analyzer.analyze(sliResult, service.serviceName(), evaluationTimestamp);
                sentinelMetrics.stopViolationSample(sample, sliResult.policyId());

                if (evidence.evidenceType() != EvidenceType.SLO_COMPLIANT) {
                    sentinelMetrics.recordViolation(evidence);
                }
                results.add(evidence);
            }
        }

        return results;
    }
}
