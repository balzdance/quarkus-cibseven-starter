package com.example.workflow.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import jakarta.inject.Inject;
import org.cibseven.bpm.engine.HistoryService;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ProcessControllerTest {

    @Inject
    HistoryService historyService;

    @Test
    void rejectsRequestsWithoutToken() {
        given()
                .contentType("application/json")
                .body("""
                        {
                          "businessKey": "order-unauthorized",
                          "payload": {
                            "customerId": "c-123"
                          }
                        }
                        """)
                .when()
                .post("/api/process/start")
                .then()
                .statusCode(401);
    }

    @Test
    @TestSecurity(user = "portfolio-reviewer")
    void rejectsRequestsWithoutPayload() {
        given()
                .contentType("application/json")
                .body("""
                        {
                          "businessKey": "order-missing-payload"
                        }
                        """)
                .when()
                .post("/api/process/start")
                .then()
                .statusCode(400)
                .body("message", equalTo("Field 'payload' is required."));
    }

    @Test
    @TestSecurity(user = "portfolio-reviewer")
    void startsProcessInstanceForAuthenticatedRequest() {
        String businessKey = "order-api-test";
        String requestReference = "req-api-test";

        given()
                .contentType("application/json")
                .body("""
                        {
                          "businessKey": "%s",
                          "requestReference": "%s",
                          "payload": {
                            "customerId": "c-123",
                            "amount": 42.5,
                            "currency": "EUR"
                          }
                        }
                        """.formatted(businessKey, requestReference))
                .when()
                .post("/api/process/start")
                .then()
                .statusCode(202)
                .body("processInstanceId", not(blankOrNullString()))
                .body("processDefinitionKey", equalTo("demo-process"))
                .body("businessKey", equalTo(businessKey))
                .body("requestReference", equalTo(requestReference))
                .body("status", equalTo("ACCEPTED"));

        long startedInstances = historyService.createHistoricProcessInstanceQuery()
                .processInstanceBusinessKey(businessKey)
                .count();

        assertEquals(1, startedInstances);
    }
}
