package io.sentinel.sre.domain.violation;

public enum FailureReason {
    NONE,
    MISSING_DATA,
    STALE_DATA,
    ZERO_TRAFFIC,
    QUERY_TIMEOUT,
    WINDOW_ALIGNMENT
}
