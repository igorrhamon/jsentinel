package io.sentinel.sre.domain.policy;

import io.sentinel.sre.domain.policy.enums.CardinalityExceededAction;

import java.util.List;

public record LabelSchema(
        List<String> allowedKeys,
        Integer maxCardinality,
        CardinalityExceededAction cardinalityExceededAction
) {
}
