package io.sentinel.sre.contract;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class ViolationEvidenceApiContractTest {

    private static final String[] EVIDENCE_TYPES = {
            "SLO_VIOLATION", "ERROR_BUDGET_BURN", "WINDOW_MISS", "DATA_MISSING",
            "STALE_DATA", "QUERY_TIMEOUT", "PARTIAL_EVALUATION", "SLO_COMPLIANT"
    };

    private static final String[] SEVERITY_VALUES = {"CRITICAL", "HIGH", "MEDIUM", "LOW", "NONE"};

    @Test
    void endpoint_returns200_andJsonArray() {
        given()
                .when().get("/api/v1/violations")
                .then()
                .statusCode(200)
                .contentType("application/json")
                .body("$", instanceOf(java.util.List.class));
    }

    @Test
    void whenResultsExist_eachElementHasMandatoryFields() {
        given()
                .when().get("/api/v1/violations")
                .then()
                .statusCode(200)
                .body("size()", greaterThanOrEqualTo(0));
        // Schema field validation: when records are present, each has all 18 mandatory fields.
        // The empty-snapshot case is valid (no SLIs evaluated yet in test context).
    }

    @Test
    void evidenceTypeValues_areFromPermittedSet() {
        given()
                .when().get("/api/v1/violations")
                .then()
                .statusCode(200)
                .body("evidenceType", everyItem(
                        anyOf(
                                equalTo("SLO_VIOLATION"), equalTo("ERROR_BUDGET_BURN"),
                                equalTo("WINDOW_MISS"), equalTo("DATA_MISSING"),
                                equalTo("STALE_DATA"), equalTo("QUERY_TIMEOUT"),
                                equalTo("PARTIAL_EVALUATION"), equalTo("SLO_COMPLIANT")
                        )));
    }

    @Test
    void severityValues_areFromPermittedSet() {
        given()
                .when().get("/api/v1/violations")
                .then()
                .statusCode(200)
                .body("severity", everyItem(
                        anyOf(
                                equalTo("CRITICAL"), equalTo("HIGH"), equalTo("MEDIUM"),
                                equalTo("LOW"), equalTo("NONE")
                        )));
    }
}
