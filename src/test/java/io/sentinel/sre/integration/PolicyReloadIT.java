package io.sentinel.sre.integration;

import io.sentinel.sre.application.policy.PolicyLoader;
import io.sentinel.sre.application.policy.PolicyLifecycleLogger;
import io.sentinel.sre.application.policy.PolicyRegistry;
import io.sentinel.sre.application.policy.PolicyValidationException;
import io.sentinel.sre.application.policy.PolicyValidator;
import io.sentinel.sre.infrastructure.config.PolicyYamlParser;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PolicyReloadIT {

    @TempDir
    Path tempDir;

    @Test
    void shouldLoadValidPolicyAndRejectInvalidUpdate() throws Exception {
        Path validSource = Path.of("src/test/resources/contracts/policy-yaml/valid-policy.yaml");
        Path invalidSource = Path.of("src/test/resources/contracts/policy-yaml/invalid-latency-ratio-policy.yaml");
        Path target = tempDir.resolve("policy.yaml");

        Files.copy(validSource, target);

        PolicyYamlParser parser = new PolicyYamlParser();
        PolicyValidator validator = new PolicyValidator(Validation.buildDefaultValidatorFactory().getValidator());
        PolicyRegistry registry = new PolicyRegistry();
        SentinelMetrics metrics = new SentinelMetrics(new SimpleMeterRegistry());
        PolicyLoader loader = new PolicyLoader(parser, validator, registry, new PolicyLifecycleLogger(), metrics);

        loader.loadAndActivate(tempDir);
        assertEquals(1, registry.list().size());

        Files.copy(invalidSource, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        assertThrows(PolicyValidationException.class, () -> loader.loadAndActivate(tempDir));
        assertEquals(1, registry.list().size());
        assertEquals(List.of("checkout-api-policy"), registry.list().stream().map(p -> p.id()).toList());
    }
}
