package com.promptproof.apitests;

import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;

/** The production-failure-to-regression-test loop, driven entirely through the API. */
public class FeedbackWorkflowTest extends BaseApiTest {

    private String suiteId;
    private final List<String> feedbackIds = new ArrayList<>();

    @BeforeClass(alwaysRun = true)
    public void createTargetSuite() {
        suiteId = createSuite(uniqueName("feedback target"));
    }

    private String thumbsDown() {
        String id = given().spec(promptProof)
                .body(Map.of(
                        "question", "[api-test] When do I need a medical certificate for sick leave?",
                        "answer", "You need a medical certificate for any sick leave.",
                        "outcome", "ANSWERED",
                        "rating", "DOWN",
                        "comment", "Wrong rule: only after 2 consecutive working days",
                        "sources", List.of("leave-policy.md#2")))
                .when().post("/api/v1/feedback")
                .then().statusCode(201)
                .body(matchesJsonSchemaInClasspath("schemas/feedback.json"))
                .body("status", equalTo("NEW"))
                .extract().path("id");
        feedbackIds.add(id);
        return id;
    }

    private static Map<String, Object> conversion(String suiteId, String caseKey, List<String> facts) {
        Map<String, Object> testCase = new HashMap<>();
        testCase.put("caseKey", caseKey);
        testCase.put("question", "When do I need a medical certificate for sick leave?");
        testCase.put("expectedAnswer", "For sick leave longer than 2 consecutive working days.");
        testCase.put("expectedFacts", facts);
        testCase.put("expectedOutcome", "ANSWERED");
        testCase.put("category", "FACTUAL");
        return Map.of("suiteId", suiteId, "testCase", testCase);
    }

    @Test(groups = Groups.WORKFLOW)
    public void convert_createsARegressionCase_andCanOnlyHappenOnce() {
        String feedbackId = thumbsDown();

        given().spec(promptProof).body(conversion(suiteId, "FB-001", List.of("2 consecutive working days")))
                .when().post("/api/v1/feedback/{id}/convert", feedbackId)
                .then().statusCode(200)
                .body("status", equalTo("CONVERTED"))
                .body("convertedCaseId", notNullValue())
                .body("reviewedAt", notNullValue());

        given().spec(promptProof).when().get("/api/v1/suites/{id}/cases", suiteId)
                .then().statusCode(200).body("caseKey", hasItem("FB-001"));

        given().spec(promptProof).body(conversion(suiteId, "FB-002", List.of("2 consecutive working days")))
                .when().post("/api/v1/feedback/{id}/convert", feedbackId)
                .then().statusCode(409);
    }

    @Test(groups = Groups.WORKFLOW)
    public void rejectedConversion_leavesFeedbackNew() {
        String feedbackId = thumbsDown();

        // ANSWERED with no facts breaks a business rule: the case is rejected...
        given().spec(promptProof).body(conversion(suiteId, "FB-003", List.of()))
                .when().post("/api/v1/feedback/{id}/convert", feedbackId)
                .then().statusCode(422);

        // ...and the transaction rolled back, so the feedback is still waiting for review.
        given().spec(promptProof).when().get("/api/v1/feedback/{id}", feedbackId)
                .then().statusCode(200).body("status", equalTo("NEW"));
    }

    @Test(groups = Groups.WORKFLOW)
    public void dismiss_isFinal() {
        String feedbackId = thumbsDown();

        given().spec(promptProof).when().post("/api/v1/feedback/{id}/dismiss", feedbackId)
                .then().statusCode(200).body("status", equalTo("DISMISSED"));
        given().spec(promptProof).when().post("/api/v1/feedback/{id}/dismiss", feedbackId)
                .then().statusCode(409);
    }

    /** Test feedback never stays in the real review queue. */
    @AfterClass(alwaysRun = true)
    public void dismissLeftoverFeedback() {
        feedbackIds.forEach(id -> given().spec(promptProof).post("/api/v1/feedback/{id}/dismiss", id));
    }
}