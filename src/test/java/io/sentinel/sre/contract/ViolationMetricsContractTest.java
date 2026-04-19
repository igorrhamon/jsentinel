package io.sentinel.sre.contract;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;

@QuarkusTest
class ViolationMetricsContractTest {

    @Test
    void violationDurationHistogram_isPresentAfterEndpointCall() {
        given().when().get("/api/v1/violations").then().statusCode(200);

        given()
                .when().get("/q/metrics")
                .then()
                .statusCode(200)
                .body(containsString("slo_violation_analysis_duration_seconds"));
    }

    @Test
    void violationsCounter_isPresentAfterEndpointCall() {
        given().when().get("/api/v1/violations").then().statusCode(200);

        given()
                .when().get("/q/metrics")
                .then()
                .statusCode(200)
                .body(containsString("slo_violations_total"));
    }
}
