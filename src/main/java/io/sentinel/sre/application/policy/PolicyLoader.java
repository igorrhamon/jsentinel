package io.sentinel.sre.application.policy;

import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.infrastructure.config.PolicyYamlParser;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

@ApplicationScoped
public class PolicyLoader {

    private final PolicyYamlParser parser;
    private final PolicyValidator validator;
    private final PolicyRegistry registry;
    private final PolicyLifecycleLogger lifecycleLogger;
    private final SentinelMetrics sentinelMetrics;

    @Inject
    public PolicyLoader(PolicyYamlParser parser,
                        PolicyValidator validator,
                        PolicyRegistry registry,
                        PolicyLifecycleLogger lifecycleLogger,
                        SentinelMetrics sentinelMetrics) {
        this.parser = parser;
        this.validator = validator;
        this.registry = registry;
        this.lifecycleLogger = lifecycleLogger;
        this.sentinelMetrics = sentinelMetrics;
    }

    public List<Policy> loadAndActivate(Path directory) {
        List<Policy> policies = loadFromDirectory(directory);
        for (Policy policy : policies) {
            try {
                validator.validateOrThrow(policy);
                lifecycleLogger.loaded(policy);
                sentinelMetrics.incrementPolicyReload(policy.id(), "success");
            } catch (PolicyValidationException ex) {
                lifecycleLogger.rejected(policy.id(), ex.getMessage());
                sentinelMetrics.incrementPolicyReload(policy.id(), "rejected");
                throw ex;
            }
        }
        registry.replaceAll(policies);
        policies.forEach(policy -> sentinelMetrics.setPolicyActive(policy.id(), policy.version(), true));
        return policies;
    }

    public List<Policy> loadFromDirectory(Path directory) {
        if (directory == null || !Files.exists(directory)) {
            return List.of();
        }
        List<Policy> policies = new ArrayList<>();
        try (Stream<Path> stream = Files.list(directory)) {
            stream.filter(path -> path.getFileName().toString().endsWith(".yaml"))
                    .sorted(Comparator.comparing(Path::toString))
                    .forEach(path -> policies.add(parser.parseFile(path)));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load policies from directory " + directory, e);
        }
        return policies;
    }
}
