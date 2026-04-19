package io.sentinel.sre.application.violation;

import io.sentinel.sre.domain.evaluation.AnnotationType;
import io.sentinel.sre.domain.evaluation.EvaluationAnnotation;
import io.sentinel.sre.domain.violation.EvidenceConfidence;
import io.sentinel.sre.domain.violation.EvidenceType;
import io.sentinel.sre.domain.violation.FailureReason;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AnnotationClassifierTest {

    private final AnnotationClassifier classifier = new AnnotationClassifier();

    @Test
    void emptyAnnotations_returnsNoFailure() {
        AnnotationClassifier.Classification result = classifier.classify(List.of());
        assertNull(result.evidenceType());
        assertEquals(FailureReason.NONE, result.failureReason());
        assertEquals(EvidenceConfidence.FULL, result.confidence());
    }

    @Test
    void timeout_returnsQueryTimeout() {
        AnnotationClassifier.Classification result = classifier.classify(
                List.of(ann(AnnotationType.TIMEOUT)));
        assertEquals(EvidenceType.QUERY_TIMEOUT, result.evidenceType());
        assertEquals(FailureReason.QUERY_TIMEOUT, result.failureReason());
        assertEquals(EvidenceConfidence.INCONCLUSIVE, result.confidence());
    }

    @Test
    void stale_returnsStaleData() {
        AnnotationClassifier.Classification result = classifier.classify(
                List.of(ann(AnnotationType.STALE_DATA_REJECTED)));
        assertEquals(EvidenceType.STALE_DATA, result.evidenceType());
        assertEquals(FailureReason.STALE_DATA, result.failureReason());
    }

    @Test
    void windowMisalignment_returnsWindowMiss() {
        AnnotationClassifier.Classification result = classifier.classify(
                List.of(ann(AnnotationType.WINDOW_MISALIGNMENT)));
        assertEquals(EvidenceType.WINDOW_MISS, result.evidenceType());
        assertEquals(FailureReason.WINDOW_ALIGNMENT, result.failureReason());
    }

    @Test
    void coverageInsufficient_returnsDataMissing() {
        AnnotationClassifier.Classification result = classifier.classify(
                List.of(ann(AnnotationType.COVERAGE_INSUFFICIENT)));
        assertEquals(EvidenceType.DATA_MISSING, result.evidenceType());
        assertEquals(FailureReason.MISSING_DATA, result.failureReason());
    }

    @Test
    void partialData_returnsPartialEvaluation() {
        AnnotationClassifier.Classification result = classifier.classify(
                List.of(ann(AnnotationType.PARTIAL_DATA)));
        assertEquals(EvidenceType.PARTIAL_EVALUATION, result.evidenceType());
        assertEquals(EvidenceConfidence.PARTIAL, result.confidence());
    }

    @Test
    void multipleAnnotations_timeoutWins() {
        AnnotationClassifier.Classification result = classifier.classify(List.of(
                ann(AnnotationType.TIMEOUT),
                ann(AnnotationType.COVERAGE_INSUFFICIENT)));
        assertEquals(EvidenceType.QUERY_TIMEOUT, result.evidenceType());
    }

    @Test
    void nullAnnotations_returnsNoFailure() {
        AnnotationClassifier.Classification result = classifier.classify(null);
        assertNull(result.evidenceType());
    }

    private EvaluationAnnotation ann(AnnotationType type) {
        return new EvaluationAnnotation(type, "msg", null, null, Map.of());
    }
}
