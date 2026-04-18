package io.sentinel.sre.application.engine;

import io.micrometer.core.instrument.Timer;
import io.sentinel.sre.application.alert.AlertDecisionService;
import io.sentinel.sre.domain.evaluation.EvaluationAnnotation;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@ApplicationScoped
public class EvaluationCycleOrchestrator {

    private static final Logger LOG = Logger.getLogger(EvaluationCycleOrchestrator.class);

    private final EvaluationEngine evaluationEngine;
    private final AlertDecisionService alertDecisionService;
    private final SentinelMetrics sentinelMetrics;

    @Inject
    public EvaluationCycleOrchestrator(EvaluationEngine evaluationEngine,
                                       AlertDecisionService alertDecisionService,
                                       SentinelMetrics sentinelMetrics) {
        this.evaluationEngine = evaluationEngine;
        this.alertDecisionService = alertDecisionService;
        this.sentinelMetrics = sentinelMetrics;
    }

    public List<EvaluationResult> runCycle(Policy policy, Instant referenceTimestamp) {
        Timer.Sample sample = sentinelMetrics.startEvaluationSample();
        List<EvaluationResult> cycleResults = new ArrayList<>();
        try {
            LOG.infov("Starting evaluation cycle for policy {0} at {1}", policy.id(), referenceTimestamp);
            for (MonitoredServiceConfig service : policy.services()) {
                List<EvaluationResult> serviceResults = evaluationEngine.evaluateService(policy, service, referenceTimestamp);
                cycleResults.addAll(serviceResults);

                for (EvaluationResult result : serviceResults) {
                    sentinelMetrics.incrementEvaluation(policy.id(), service.name(), result.sliId(), result.status());
                    if (result.status() == EvaluationStatus.UNKNOWN) {
                        String reason = reasonFrom(result.annotations());
                        sentinelMetrics.incrementUnknownReason(policy.id(), service.name(), result.sliId(), reason);
                        LOG.warnv("UNKNOWN evaluation result policy={0} service={1} sli={2} reason={3}",
                                result.policyId(), service.name(), result.sliId(), reason);
                    }
                    LOG.infov("Evaluation result policy={0} service={1} sli={2} status={3} measured={4} target={5}",
                            result.policyId(), service.name(), result.sliId(), result.status(), result.measuredValue(), result.targetValue());
                }

                CompletableFuture.runAsync(() -> alertDecisionService.evaluateAndDispatch(policy, service, serviceResults));
            }
            return List.copyOf(cycleResults);
        } finally {
            sentinelMetrics.stopEvaluationSample(sample, policy.id(), "unknown", "cycle", EvaluationStatus.HEALTHY);
        }
    }

    private String reasonFrom(List<EvaluationAnnotation> annotations) {
        if (annotations == null || annotations.isEmpty()) {
            return "insufficient_coverage";
        }
        EvaluationAnnotation annotation = annotations.getFirst();
        if (annotation.detail() != null && annotation.detail().containsKey("reason")) {
            return annotation.detail().get("reason");
        }
        return "insufficient_coverage";
    }
}
