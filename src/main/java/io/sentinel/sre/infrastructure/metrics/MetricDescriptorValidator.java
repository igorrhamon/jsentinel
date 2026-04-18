package io.sentinel.sre.infrastructure.metrics;

import io.sentinel.sre.domain.evaluation.AnnotationType;
import io.sentinel.sre.domain.evaluation.EvaluationAnnotation;
import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.LabelSchema;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@ApplicationScoped
public class MetricDescriptorValidator {

    public List<EvaluationAnnotation> validate(MetricSourceRef source,
                                               MetricSnapshot snapshot,
                                               Instant windowStart,
                                               Instant windowEnd) {
        if (source == null || source.labelSchema() == null || snapshot == null || snapshot.points() == null) {
            return List.of();
        }

        LabelSchema labelSchema = source.labelSchema();
        if (labelSchema.maxCardinality() == null || labelSchema.maxCardinality() <= 0) {
            return List.of();
        }

        Set<Map<String, String>> uniqueLabels = snapshot.points().stream()
                .filter(Objects::nonNull)
                .map(MetricPoint::labels)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());

        if (uniqueLabels.size() <= labelSchema.maxCardinality()) {
            return List.of();
        }

        Map<String, String> detail = new LinkedHashMap<>();
        detail.put("maxCardinality", String.valueOf(labelSchema.maxCardinality()));
        detail.put("observedCardinality", String.valueOf(uniqueLabels.size()));

        List<EvaluationAnnotation> annotations = new ArrayList<>();
        annotations.add(new EvaluationAnnotation(
                AnnotationType.CARDINALITY_WARNING,
                "Metric labels cardinality exceeded declared threshold",
                windowStart,
                windowEnd,
                detail
        ));
        return List.copyOf(annotations);
    }
}
