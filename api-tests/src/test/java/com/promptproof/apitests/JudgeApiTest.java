package com.promptproof.apitests;

import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

public class JudgeApiTest extends BaseApiTest {

    @Test(groups = Groups.CONTRACT)
    public void status_describesModelVersionAndMode() {
        given().spec(promptProof).when().get("/api/v1/judge/status")
                .then().statusCode(200)
                .body("model", notNullValue())
                .body("promptVersion", notNullValue())
                .body("decisive", anyOf(equalTo(true), equalTo(false)))
                .body("minAgreement", notNullValue());
    }

    /** Rejected by validation before any model is called, so it is safe for CI and costs no quota. */
    @Test(groups = Groups.NEGATIVE)
    public void calibration_withTooFewItems_returns400() {
        Map<String, Object> item = Map.of("key", "CAL-X", "question", "q", "referenceAnswer", "r",
                "assistantAnswer", "a", "humanLabel", "CORRECT");

        given().spec(promptProof).body(Map.of("items", List.of(item, item)))
                .when().post("/api/v1/judge/calibrations")
                .then().statusCode(400).body("errors.items", notNullValue());
    }
}