package io.sentinel.sre.domain.violation;

public enum EvidenceType {
    SLO_VIOLATION,
    ERROR_BUDGET_BURN,
    WINDOW_MISS,
    DATA_MISSING,
    STALE_DATA,
    QUERY_TIMEOUT,
    PARTIAL_EVALUATION,
    SLO_COMPLIANT
}
