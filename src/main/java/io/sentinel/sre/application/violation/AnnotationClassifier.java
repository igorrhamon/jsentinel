package io.sentinel.sre.application.violation;

import io.sentinel.sre.domain.evaluation.AnnotationType;
import io.sentinel.sre.domain.evaluation.EvaluationAnnotation;
import io.sentinel.sre.domain.violation.EvidenceConfidence;
import io.sentinel.sre.domain.violation.EvidenceType;
import io.sentinel.sre.domain.violation.FailureReason;

import java.util.List;

class AnnotationClassifier {

    record Classification(EvidenceType evidenceType, FailureReason failureReason, EvidenceConfidence confidence) {
    }

    static final Classification NO_FAILURE = new Classification(null, FailureReason.NONE, EvidenceConfidence.FULL);

    Classification classify(List<EvaluationAnnotation> annotations) {
        if (annotations == null || annotations.isEmpty()) {
            return NO_FAILURE;
        }

        // Priority order: TIMEOUT > STALE > ALIGNMENT > COVERAGE > PARTIAL
        for (EvaluationAnnotation ann : annotations) {
            switch (ann.type()) {
                case TIMEOUT:
                    return new Classification(EvidenceType.QUERY_TIMEOUT, FailureReason.QUERY_TIMEOUT, EvidenceConfidence.INCONCLUSIVE);
                case STALE_DATA_REJECTED:
                    return new Classification(EvidenceType.STALE_DATA, FailureReason.STALE_DATA, EvidenceConfidence.INCONCLUSIVE);
                case WINDOW_MISALIGNMENT:
                    return new Classification(EvidenceType.WINDOW_MISS, FailureReason.WINDOW_ALIGNMENT, EvidenceConfidence.INCONCLUSIVE);
                case COVERAGE_INSUFFICIENT:
                    return new Classification(EvidenceType.DATA_MISSING, FailureReason.MISSING_DATA, EvidenceConfidence.INCONCLUSIVE);
                case PARTIAL_DATA:
                    return new Classification(EvidenceType.PARTIAL_EVALUATION, FailureReason.NONE, EvidenceConfidence.PARTIAL);
                default:
                    break;
            }
        }
        return NO_FAILURE;
    }
}
