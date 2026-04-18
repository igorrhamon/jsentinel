package io.sentinel.sre.application.executor;

import io.sentinel.sre.domain.evaluation.EvaluationAnnotation;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class UnknownClassificationService {

    public String classify(List<EvaluationAnnotation> annotations) {
        if (annotations == null || annotations.isEmpty()) {
            return "insufficient_coverage";
        }

        EvaluationAnnotation first = annotations.getFirst();
        if (first.detail() != null && first.detail().containsKey("reason")) {
            return first.detail().get("reason");
        }

        return switch (first.type()) {
            case STALE_DATA_REJECTED -> "stale_data";
            case TIMEOUT -> "timeout";
            case WINDOW_MISALIGNMENT -> "misaligned_windows";
            case COVERAGE_INSUFFICIENT -> "insufficient_coverage";
            default -> "insufficient_coverage";
        };
    }
}
