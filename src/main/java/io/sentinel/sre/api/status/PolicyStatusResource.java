package io.sentinel.sre.api.status;

import io.sentinel.sre.application.policy.PolicyRegistry;
import io.sentinel.sre.domain.policy.Policy;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

@Path("/api/v1/policies")
@Produces(MediaType.APPLICATION_JSON)
public class PolicyStatusResource {

    private final PolicyRegistry policyRegistry;

    @Inject
    public PolicyStatusResource(PolicyRegistry policyRegistry) {
        this.policyRegistry = policyRegistry;
    }

    @GET
    public PoliciesResponse listPolicies() {
        List<PolicySummary> policies = policyRegistry.list().stream()
                .sorted(Comparator.comparing(Policy::id))
                .map(policy -> new PolicySummary(
                        policy.id(),
                        policy.version(),
                        policy.configHash(),
                        "ACTIVE",
                        policyRegistry.loadedAt(policy.id()).orElse(null)
                ))
                .toList();
        return new PoliciesResponse(policies);
    }

    public record PoliciesResponse(List<PolicySummary> policies) {
    }

    public record PolicySummary(
            String id,
            String version,
            String configHash,
            String status,
            Instant loadedAt
    ) {
    }
}
