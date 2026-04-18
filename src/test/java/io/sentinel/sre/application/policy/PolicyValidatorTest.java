package io.sentinel.sre.application.policy;

import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.infrastructure.config.PolicyYamlParser;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PolicyValidatorTest {

    private final PolicyYamlParser parser = new PolicyYamlParser();
    private final Validator beanValidator = Validation.buildDefaultValidatorFactory().getValidator();
    private final PolicyValidator validator = new PolicyValidator(beanValidator);

    @Test
    void shouldValidateValidPolicy() {
        Policy policy = parser.parseFile(Path.of("src/test/resources/contracts/policy-yaml/valid-policy.yaml"));

        List<String> violations = validator.validate(policy);

        assertTrue(violations.isEmpty());
    }

    @Test
    void shouldDetectLatencyRatioViolation() {
        Policy policy = parser.parseFile(Path.of("src/test/resources/contracts/policy-yaml/invalid-latency-ratio-policy.yaml"));

        List<String> violations = validator.validate(policy);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.contains("Latency SLI cannot use ratio")));
    }

    @Test
    void shouldThrowOnInvalidPolicy() {
        Policy policy = parser.parseFile(Path.of("src/test/resources/contracts/policy-yaml/invalid-latency-ratio-policy.yaml"));

        assertThrows(PolicyValidationException.class, () -> validator.validateOrThrow(policy));
    }
}
