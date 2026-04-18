package io.sentinel.sre.application.policy;

import java.util.List;

public class PolicyValidationException extends RuntimeException {

    private final List<String> violations;

    public PolicyValidationException(List<String> violations) {
        super(String.join("; ", violations));
        this.violations = List.copyOf(violations);
    }

    public List<String> violations() {
        return violations;
    }
}
