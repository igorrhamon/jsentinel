package io.sentinel.sre.application.violation;

import io.sentinel.sre.domain.evaluation.AnnotationType;
import io.sentinel.sre.domain.evaluation.EvaluationAnnotation;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.violation.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SloViolationAnalyzerTest {

    private static final Instant NOW = Instant.parse("2026-04-19T12:00:00Z");
    private static final Instant WINDOW_START = NOW.minus(Duration.ofHours(1));

    private SloViolationAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        analyzer = new SloViolationAnalyzer(
                new ErrorBudgetCalculator(),
                new SeverityClassifier(),
                new EvidenceFactory());
    }

    @Test
    void degraded_noAnnotations_returnsSloViolation() {
        // measured=0.985 vs target=0.99 → consumed=150%, multiplier=1.5x < 2x → SLO_VIOLATION
        EvaluationResult result = result(0.985, 0.99, EvaluationStatus.DEGRADED, List.of());
        ViolationEvidence evidence = analyzer.analyze(result, "checkout", NOW);

        assertEquals(EvidenceType.SLO_VIOLATION, evidence.evidenceType());
        assertEquals(EvidenceConfidence.FULL, evidence.confidence());
        assertEquals(FailureReason.NONE, evidence.failureReason());
        assertNotNull(evidence.traceabilityHash());
    }

    @Test
    void degradedHighBurn_returnsErrorBudgetBurn() {
        // measured=0.93 vs target=0.99 → multiplier=7x → ERROR_BUDGET_BURN
        EvaluationResult result = result(0.93, 0.99, EvaluationStatus.DEGRADED, List.of());
        ViolationEvidence evidence = analyzer.analyze(result, "checkout", NOW);

        assertEquals(EvidenceType.ERROR_BUDGET_BURN, evidence.evidenceType());
        assertEquals(EvidenceSeverity.CRITICAL, evidence.severity());
    }

    @Test
    void coverageInsufficient_returnsDataMissing() {
        EvaluationAnnotation ann = new EvaluationAnnotation(
                AnnotationType.COVERAGE_INSUFFICIENT, "no data", null, null, Map.of());
        EvaluationResult result = result(null, 0.99, EvaluationStatus.UNKNOWN, List.of(ann));

        ViolationEvidence evidence = analyzer.analyze(result, "checkout", NOW);

        assertEquals(EvidenceType.DATA_MISSING, evidence.evidenceType());
        assertEquals(EvidenceConfidence.INCONCLUSIVE, evidence.confidence());
        assertEquals(EvidenceSeverity.NONE, evidence.severity());
        assertEquals(FailureReason.MISSING_DATA, evidence.failureReason());
    }

    @Test
    void staleData_returnsStaleEvidence() {
        EvaluationAnnotation ann = new EvaluationAnnotation(
                AnnotationType.STALE_DATA_REJECTED, "stale", null, null, Map.of());
        EvaluationResult result = result(null, 0.99, EvaluationStatus.UNKNOWN, List.of(ann));

        ViolationEvidence evidence = analyzer.analyze(result, "checkout", NOW);

        assertEquals(EvidenceType.STALE_DATA, evidence.evidenceType());
        assertEquals(FailureReason.STALE_DATA, evidence.failureReason());
    }

    @Test
    void timeout_returnsQueryTimeout() {
        EvaluationAnnotation ann = new EvaluationAnnotation(
                AnnotationType.TIMEOUT, "timeout", null, null, Map.of());
        EvaluationResult result = result(null, 0.99, EvaluationStatus.UNKNOWN, List.of(ann));

        ViolationEvidence evidence = analyzer.analyze(result, "checkout", NOW);

        assertEquals(EvidenceType.QUERY_TIMEOUT, evidence.evidenceType());
        assertEquals(FailureReason.QUERY_TIMEOUT, evidence.failureReason());
    }

    @Test
    void windowMisalignment_returnsWindowMiss() {
        EvaluationAnnotation ann = new EvaluationAnnotation(
                AnnotationType.WINDOW_MISALIGNMENT, "misaligned", null, null, Map.of());
        EvaluationResult result = result(null, 0.99, EvaluationStatus.UNKNOWN, List.of(ann));

        ViolationEvidence evidence = analyzer.analyze(result, "checkout", NOW);

        assertEquals(EvidenceType.WINDOW_MISS, evidence.evidenceType());
        assertEquals(FailureReason.WINDOW_ALIGNMENT, evidence.failureReason());
    }

    @Test
    void partialData_returnsPartialEvaluation() {
        EvaluationAnnotation ann = new EvaluationAnnotation(
                AnnotationType.PARTIAL_DATA, "partial", null, null, Map.of());
        EvaluationResult result = result(0.98, 0.99, EvaluationStatus.DEGRADED, List.of(ann));

        ViolationEvidence evidence = analyzer.analyze(result, "checkout", NOW);

        assertEquals(EvidenceType.PARTIAL_EVALUATION, evidence.evidenceType());
        assertEquals(EvidenceConfidence.PARTIAL, evidence.confidence());
    }

    @Test
    void healthy_fullData_returnsSloCompliant() {
        EvaluationResult result = result(0.999, 0.99, EvaluationStatus.HEALTHY, List.of());
        ViolationEvidence evidence = analyzer.analyze(result, "checkout", NOW);

        assertEquals(EvidenceType.SLO_COMPLIANT, evidence.evidenceType());
        assertEquals(EvidenceSeverity.LOW, evidence.severity());
    }

    @Test
    void idempotency_sameInputProducesSameEvidence() {
        EvaluationResult result = result(0.985, 0.99, EvaluationStatus.DEGRADED, List.of());

        ViolationEvidence first = analyzer.analyze(result, "checkout", NOW);
        ViolationEvidence second = analyzer.analyze(result, "checkout", NOW);

        assertEquals(first.traceabilityHash(), second.traceabilityHash());
        assertEquals(first.evidenceType(), second.evidenceType());
        assertEquals(first.severity(), second.severity());
        assertEquals(first.errorBudgetConsumedPercent(), second.errorBudgetConsumedPercent());
    }

    private EvaluationResult result(Double measured, double target, EvaluationStatus status,
                                    List<EvaluationAnnotation> annotations) {
        return new EvaluationResult(
                "pol1", "1.0.0", "sli1", SliType.AVAILABILITY,
                NOW, WINDOW_START, NOW, WINDOW_START, NOW,
                measured, target, status, "original-hash", annotations, null);
    }
}
