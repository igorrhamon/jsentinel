package io.sentinel.sre.application.policy;

import io.sentinel.sre.domain.policy.Policy;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@ApplicationScoped
public class PolicyRegistry {

    private final AtomicReference<Map<String, Policy>> activePolicies =
            new AtomicReference<>(Map.of());
    private final AtomicReference<Map<String, Instant>> loadedAtByPolicy =
            new AtomicReference<>(Map.of());

    public void replaceAll(List<Policy> policies) {
        Map<String, Policy> map = new LinkedHashMap<>();
        Map<String, Instant> loadedAt = new LinkedHashMap<>();
        Instant now = Instant.now();
        for (Policy policy : policies) {
            map.put(policy.id(), policy);
            loadedAt.put(policy.id(), now);
        }
        activePolicies.set(Map.copyOf(map));
        loadedAtByPolicy.set(Map.copyOf(loadedAt));
    }

    public List<Policy> list() {
        return new ArrayList<>(activePolicies.get().values());
    }

    public Optional<Policy> findById(String policyId) {
        return Optional.ofNullable(activePolicies.get().get(policyId));
    }

    public Optional<Instant> loadedAt(String policyId) {
        return Optional.ofNullable(loadedAtByPolicy.get().get(policyId));
    }

    public boolean isEmpty() {
        return activePolicies.get().isEmpty();
    }
}

