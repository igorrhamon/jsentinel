package io.sentinel.sre.domain.evaluation;

public enum AnnotationType {
    PARTIAL_DATA,
    STALE_DATA_REJECTED,
    TIMEOUT,
    WINDOW_MISALIGNMENT,
    CARDINALITY_WARNING,
    UNIT_CONVERSION,
    COVERAGE_INSUFFICIENT
}
