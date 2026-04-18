package io.sentinel.sre.contract;

import io.quarkus.test.junit.QuarkusTest;
import io.sentinel.sre.application.policy.PolicyRegistry;
import io.sentinel.sre.domain.policy.AggregationConfig;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.SloTarget;
import io.sentinel.sre.domain.policy.WindowSpec;
import io.sentinel.sre.domain.policy.enums.AggregationStrategy;
import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import io.sentinel.sre.domain.policy.enums.ComparisonOperator;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
class PoliciesApiContractTest {

    @Inject
    PolicyRegistry policyRegistry;

    @BeforeEach
    void setUpPolicy() {
        policyRegistry.replaceAll(List.of(samplePolicy()));
    }

    @Test
    void shouldReturnActivePoliciesContract() {
        given()
                .when()
                .get("/api/v1/policies")
                .then()
                .statusCode(200)
                .body("policies.size()", equalTo(1))
                .body("policies[0].id", equalTo("checkout-api-policy"))
                .body("policies[0].version", equalTo("1.0.0"))
                .body("policies[0].status", equalTo("ACTIVE"))
                .body("policies[0].loadedAt", notNullValue());
    }

    private Policy samplePolicy() {
        WindowSpec window = new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.9);
        SliDefinition sli = new SliDefinition(
                "availability",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                new MetricSourceRef("prometheus-local", "availability", MetricUnit.RATIO, 60, null),
                new SloTarget(0.999, null, ComparisonOperator.GREATER_THAN_OR_EQUAL, AlertSeverity.CRITICAL, window),
                List.of(),
                120,
                0.9,
                null
        );
        MonitoredServiceConfig service = new MonitoredServiceConfig(
                "checkout-api",
                List.of(sli),
                AggregationStrategy.WORST_CASE,
                new AggregationConfig(null, null, null),
                null
        );
        return new Policy("checkout-api-policy", "1.0.0", 1, Instant.parse("2026-04-18T00:00:00Z"), List.of(service), "hash");
    }
}
