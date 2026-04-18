package io.sentinel.sre.application.executor;

import io.sentinel.sre.application.engine.TraceabilityHashService;
import io.sentinel.sre.application.window.WindowBoundary;
import io.sentinel.sre.application.window.WindowManager;
import io.sentinel.sre.domain.evaluation.AnnotationType;
import io.sentinel.sre.domain.evaluation.EvaluationAnnotation;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.evaluation.NormalizationRecord;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.enums.ComparisonOperator;
import io.sentinel.sre.domain.sli.AvailabilitySliEvaluator;
import io.sentinel.sre.domain.sli.SliEvaluator;
import io.sentinel.sre.infrastructure.metrics.MetricDescriptorValidator;
import io.sentinel.sre.infrastructure.metrics.MetricsFetchCoordinator;
import io.sentinel.sre.infrastructure.metrics.MetricNormalizer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

@ApplicationScoped
public class PolicyExecutor {

    private final WindowManager windowManager;
    private final TraceabilityHashService traceabilityHashService;
    private final SliEvaluatorRegistry sliEvaluatorRegistry;
    private final MetricNormalizer metricNormalizer;
    private final MetricDescriptorValidator metricDescriptorValidator;
    private final CoverageValidator coverageValidator;
    private final StalenessValidator stalenessValidator;
    private final WindowAlignmentResolver windowAlignmentResolver;
    private final MetricsFetchCoordinator metricsFetchCoordinator;

    @Inject
    public PolicyExecutor(WindowManager windowManager,
                          MetricsProvider metricsProvider,
                          TraceabilityHashService traceabilityHashService,
                          AvailabilitySliEvaluator availabilitySliEvaluator,
                          SliEvaluatorRegistry sliEvaluatorRegistry,
                          MetricNormalizer metricNormalizer,
                          MetricDescriptorValidator metricDescriptorValidator,
                          CoverageValidator coverageValidator,
                          StalenessValidator stalenessValidator,
                          WindowAlignmentResolver windowAlignmentResolver,
                          MetricsFetchCoordinator metricsFetchCoordinator) {
        this.windowManager = windowManager;
        this.traceabilityHashService = traceabilityHashService;
        this.sliEvaluatorRegistry = sliEvaluatorRegistry;
        this.metricNormalizer = metricNormalizer;
        this.metricDescriptorValidator = metricDescriptorValidator;
        this.coverageValidator = coverageValidator;
        this.stalenessValidator = stalenessValidator;
        this.windowAlignmentResolver = windowAlignmentResolver;
        this.metricsFetchCoordinator = metricsFetchCoordinator;
    }

    public PolicyExecutor(WindowManager windowManager,
                          MetricsProvider metricsProvider,
                          TraceabilityHashService traceabilityHashService,
                          AvailabilitySliEvaluator availabilitySliEvaluator) {
        this(
                windowManager,
                metricsProvider,
                traceabilityHashService,
                availabilitySliEvaluator,
                new SliEvaluatorRegistry(List.of(availabilitySliEvaluator)),
                new MetricNormalizer(),
                new MetricDescriptorValidator(),
                new CoverageValidator(),
                new StalenessValidator(),
                new WindowAlignmentResolver(),
                new MetricsFetchCoordinator(metricsProvider)
        );
    }

    public EvaluationResult evaluateSingleSli(Policy policy,
                                              MonitoredServiceConfig service,
                                              SliDefinition sli,
                                              Instant referenceTimestamp) {
        WindowBoundary boundary = windowManager.computeBoundary(sli.slo().window(), referenceTimestamp);
        MetricsFetchCoordinator.MetricsFetchResult fetchResult = metricsFetchCoordinator.fetch(sli.metricSource(), boundary.start(), boundary.end());
        MetricSnapshot snapshot = fetchResult.snapshot();

        List<EvaluationAnnotation> annotations = new ArrayList<>();
        annotations.addAll(fetchResult.annotations());
        annotations.addAll(metricDescriptorValidator.validate(sli.metricSource(), snapshot, boundary.start(), boundary.end()));
        Double measuredValue = null;
        NormalizationRecord normalizationRecord = new NormalizationRecord(false, List.of());
        EvaluationStatus status;

        if (hasNoData(snapshot)) {
            status = EvaluationStatus.UNKNOWN;
            String reason = hasFetchError(annotations) ? "fetch_error" : "insufficient_coverage";
            annotations.add(buildUnknownAnnotation(boundary, AnnotationType.COVERAGE_INSUFFICIENT, reason, "No data points available in evaluation window"));
        } else if (!windowAlignmentResolver.isAligned(boundary, snapshot)) {
            status = EvaluationStatus.UNKNOWN;
            annotations.add(buildUnknownAnnotation(boundary, AnnotationType.WINDOW_MISALIGNMENT, "misaligned_windows", "Metric window does not overlap required evaluation window"));
        } else if (!stalenessValidator.isFresh(snapshot, referenceTimestamp, sli)) {
            status = EvaluationStatus.UNKNOWN;
            annotations.add(buildUnknownAnnotation(boundary, AnnotationType.STALE_DATA_REJECTED, "stale_data", "Newest data point is older than staleness threshold"));
        } else if (!coverageValidator.hasMinimumCoverage(snapshot, boundary, sli)) {
            status = EvaluationStatus.UNKNOWN;
            annotations.add(buildUnknownAnnotation(boundary, AnnotationType.COVERAGE_INSUFFICIENT, "insufficient_coverage", "Data coverage below policy threshold"));
        } else {
            Optional<SliEvaluator> evaluator = sliEvaluatorRegistry.find(sli);
            OptionalDouble value = evaluator
                    .map(sliEvaluator -> sliEvaluator.evaluate(sli, snapshot))
                    .orElseGet(OptionalDouble::empty);

            if (value.isPresent()) {
                MetricNormalizer.NormalizationOutcome normalized = metricNormalizer.normalize(sli.metricSource(), value.getAsDouble());
                measuredValue = normalized.value();
                normalizationRecord = normalized.record();
                if (normalized.record().performed()) {
                    annotations.add(new EvaluationAnnotation(
                            AnnotationType.UNIT_CONVERSION,
                            "Metric unit converted to canonical representation",
                            boundary.start(),
                            boundary.end(),
                            Map.of(
                                    "fromUnit", normalized.record().details().getFirst().fromUnit(),
                                    "toUnit", normalized.record().details().getFirst().toUnit(),
                                    "factor", String.valueOf(normalized.record().details().getFirst().factor())
                            )
                    ));
                }
                status = compare(measuredValue, sli.slo().targetValue(), sli.slo().comparison())
                        ? EvaluationStatus.HEALTHY
                        : EvaluationStatus.DEGRADED;
            } else {
                status = EvaluationStatus.UNKNOWN;
                String reason = evaluator.isPresent() ? "insufficient_coverage" : "unsupported_sli_type";
                String message = evaluator.isPresent()
                        ? "No valid finite data points available"
                        : "SLI evaluator not implemented for type/method";
                annotations.add(buildUnknownAnnotation(boundary, AnnotationType.COVERAGE_INSUFFICIENT, reason, message));
            }
        }

        String snapshotHash = snapshot == null ? "" : snapshot.snapshotHash();
        String traceabilityHash = traceabilityHashService.hash(policy.id(), policy.version(), referenceTimestamp, snapshotHash);

        return new EvaluationResult(
                policy.id(),
                policy.version(),
                sli.id(),
                sli.type(),
                referenceTimestamp,
                boundary.start(),
                boundary.end(),
                boundary.requiredStart(),
                boundary.requiredEnd(),
                measuredValue,
                sli.slo().targetValue(),
                status,
                traceabilityHash,
                List.copyOf(annotations),
                normalizationRecord
        );
    }

    private boolean hasNoData(MetricSnapshot snapshot) {
        return snapshot == null || snapshot.points() == null || snapshot.points().isEmpty();
    }

    private boolean compare(double measured, double target, ComparisonOperator operator) {
        if (operator == null) {
            return measured >= target;
        }

        return switch (operator) {
            case LESS_THAN -> measured < target;
            case GREATER_THAN -> measured > target;
            case LESS_THAN_OR_EQUAL -> measured <= target;
            case GREATER_THAN_OR_EQUAL -> measured >= target;
        };
    }

    private boolean hasFetchError(List<EvaluationAnnotation> annotations) {
        return annotations.stream()
                .anyMatch(annotation -> annotation.detail() != null && "fetch_error".equals(annotation.detail().get("reason")));
    }

    private EvaluationAnnotation buildUnknownAnnotation(WindowBoundary boundary,
                                                        AnnotationType annotationType,
                                                        String reason,
                                                        String message) {
        Map<String, String> detail = new LinkedHashMap<>();
        detail.put("reason", reason);
        detail.put("required_window_start", String.valueOf(boundary.requiredStart()));
        detail.put("required_window_end", String.valueOf(boundary.requiredEnd()));
        return new EvaluationAnnotation(
                annotationType,
                message,
                boundary.start(),
                boundary.end(),
                detail
        );
    }
}
