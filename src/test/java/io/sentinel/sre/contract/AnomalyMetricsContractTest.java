package io.sentinel.sre.contract;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;

@QuarkusTest
class AnomalyMetricsContractTest {

    @Test
    void anomalyDurationHistogram_isPresentAfterEndpointCall() {
        given().when().get("/api/v1/anomalies").then().statusCode(200);

        given()
                .when().get("/q/metrics")
                .then()
                .statusCode(200)
                .body(containsString("anomaly_detection_duration_seconds"));
    }

    @Test
    void anomaliesCounter_isPresentAfterEndpointCall() {
        given().when().get("/api/v1/anomalies").then().statusCode(200);

        given()
                .when().get("/q/metrics")
                .then()
                .statusCode(200)
                .body(containsString("anomalies_detected_total"));
    }
}
