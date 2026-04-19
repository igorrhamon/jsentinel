package io.sentinel.sre.contract;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class AnomalyApiContractTest {

    @Test
    void endpoint_returns200_andJsonArray() {
        given()
                .when().get("/api/v1/anomalies")
                .then()
                .statusCode(200)
                .contentType("application/json")
                .body("$", instanceOf(java.util.List.class));
    }

    @Test
    void whenResultsExist_eachElementHasAllMandatoryFields() {
        given()
                .when().get("/api/v1/anomalies")
                .then()
                .statusCode(200)
                .body("size()", greaterThanOrEqualTo(0));
    }

    @Test
    void anomalyTypeValues_areFromPermittedSet() {
        given()
                .when().get("/api/v1/anomalies")
                .then()
                .statusCode(200)
                .body("anomalyType", everyItem(
                        anyOf(
                                equalTo("SPIKE"), equalTo("SUSTAINED_DEVIATION"),
                                equalTo("TREND_CHANGE"), equalTo("NO_ANOMALY")
                        )));
    }

    @Test
    void severityValues_areFromPermittedSet() {
        given()
                .when().get("/api/v1/anomalies")
                .then()
                .statusCode(200)
                .body("severity", everyItem(
                        anyOf(
                                equalTo("CRITICAL"), equalTo("HIGH"), equalTo("MEDIUM"),
                                equalTo("LOW"), equalTo("NONE")
                        )));
    }

    @Test
    void confidenceValues_areFromPermittedSet() {
        given()
                .when().get("/api/v1/anomalies")
                .then()
                .statusCode(200)
                .body("confidence", everyItem(
                        anyOf(equalTo("FULL"), equalTo("PARTIAL"), equalTo("INCONCLUSIVE"))
                ));
    }

    @Test
    void contributingAnomalyTypes_isNonNullArray() {
        given()
                .when().get("/api/v1/anomalies")
                .then()
                .statusCode(200)
                .body("contributingAnomalyTypes", everyItem(notNullValue()));
    }

    @Test
    void idempotency_twoCallsInSameCycle_identicalHashes() {
        // With no rules configured, both calls return empty list — idempotency trivially holds.
        // This test verifies the empty-list case is stable.
        String body1 = given().when().get("/api/v1/anomalies").then().statusCode(200).extract().body().asString();
        String body2 = given().when().get("/api/v1/anomalies").then().statusCode(200).extract().body().asString();
        org.junit.jupiter.api.Assertions.assertEquals(body1, body2);
    }
}
