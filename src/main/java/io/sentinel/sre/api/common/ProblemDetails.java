package io.sentinel.sre.api.common;

public record ProblemDetails(
        String type,
        String title,
        int status,
        String detail,
        String instance
) {
}
