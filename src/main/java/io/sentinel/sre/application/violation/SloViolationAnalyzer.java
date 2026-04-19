package io.sentinel.sre.application.violation;

import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.violation.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@ApplicationScoped
public class SloViolationAnalyzer {

    private static final Logger LOG = Logger.getLogger(SloViolationAnalyzer.class);
    private static final double HIGH_BURN_THRESHOLD = 2.0;

    private final ErrorBudgetCalculator budgetCalculator;
    private final SeverityClassifier severityClassifier;
    private final EvidenceFactory evidenceFactory;
    private final AnnotationClassifier annotationClassifier;

    @Inject
    public SloViolationAnalyzer(ErrorBudgetCalculator budgetCalculator,
                                 SeverityClassifier severityClassifier,
                                 EvidenceFactory evidenceFactory) {
        this.budgetCalculator = budgetCalculator;
        this.severityClassifier = severityClassifier;
        this.evidenceFactory = evidenceFactory;
        this.annotationClassifier = new AnnotationClassifier();
    }

    public ViolationEvidence analyze(EvaluationResult result, String serviceId, Instant evaluationTimestamp) {
        AnnotationClassifier.Classification annotation = annotationClassifier.classify(result.annotations());

        // Failure path: annotation-driven evidence
        if (annotation.evidenceType() != null) {
            EvidenceSeverity severity = EvidenceSeverity.NONE;
            Optional<ErrorBudget> budget = Optional.empty();
            if (annotation.confidence() == EvidenceConfidence.PARTIAL) {
                budget = computeBudget(result);
                severity = severityClassifier.classify(budget);
            }
            ViolationEvidence evidence = evidenceFactory.build(
                    result, serviceId,
                    annotation.evidenceType(), severity,
                    annotation.confidence(), annotation.failureReason(),
                    budget, evaluationTimestamp);
            logEvidence(evidence);
            return evidence;
        }

        // Happy path: compute budget and classify
        Optional<ErrorBudget> budget = computeBudget(result);
        EvidenceSeverity severity = severityClassifier.classify(budget);

        EvidenceType type;
        if (result.status() == EvaluationStatus.HEALTHY) {
            type = EvidenceType.SLO_COMPLIANT;
        } else if (budget.isPresent() && budget.get().burnRateMultiplier() > HIGH_BURN_THRESHOLD) {
            type = EvidenceType.ERROR_BUDGET_BURN;
        } else {
            type = EvidenceType.SLO_VIOLATION;
        }

        ViolationEvidence evidence = evidenceFactory.build(
                result, serviceId,
                type, severity,
                EvidenceConfidence.FULL, FailureReason.NONE,
                budget, evaluationTimestamp);
        logEvidence(evidence);
        return evidence;
    }

    private Optional<ErrorBudget> computeBudget(EvaluationResult result) {
        if (result.windowStart() == null || result.windowEnd() == null) {
            return Optional.empty();
        }
        Duration window = Duration.between(result.windowStart(), result.windowEnd());
        return budgetCalculator.calculate(result, window.isZero() ? Duration.ofHours(1) : window);
    }

    private void logEvidence(ViolationEvidence evidence) {
        if (evidence.evidenceType() == EvidenceType.SLO_COMPLIANT) {
            return;
        }
        LOG.infof("violation_evidence policyId=%s serviceId=%s sliId=%s evidenceType=%s severity=%s confidence=%s hash=%s",
                evidence.policyId(), evidence.serviceId(), evidence.sliId(),
                evidence.evidenceType(), evidence.severity(), evidence.confidence(),
                evidence.traceabilityHash());
    }
}
