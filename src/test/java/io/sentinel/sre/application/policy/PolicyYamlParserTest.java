package io.sentinel.sre.application.policy;

import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.infrastructure.config.PolicyYamlParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PolicyYamlParserTest {

    private final PolicyYamlParser parser = new PolicyYamlParser();

    @Test
    void shouldParseValidPolicyYaml() {
        Path path = Path.of("src/test/resources/contracts/policy-yaml/valid-policy.yaml");

        Policy policy = parser.parseFile(path);

        assertEquals("checkout-api-policy", policy.id());
        assertEquals("1.0.0", policy.version());
        assertEquals(1, policy.services().size());
        assertEquals("checkout-api", policy.services().getFirst().name());
        assertFalse(policy.services().getFirst().slis().isEmpty());
        assertNotNull(policy.configHash());
    }
}
