package com.promptproof.apitests;

import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeSuite;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;

/** Shared setup: request specs, unique test data, and cleanup that runs even when tests fail. */
public abstract class BaseApiTest {

    protected static RequestSpecification promptProof;
    protected static RequestSpecification hrAssist;

    private final List<String> createdSuiteIds = new ArrayList<>();

    @BeforeSuite(alwaysRun = true)
    public void configureRestAssured() {
        // Quiet when green; full request + response in the log when an assertion fails.
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
        promptProof = new RequestSpecBuilder().setBaseUri(ApiConfig.PROMPTPROOF_URL).setContentType(ContentType.JSON).build();
        hrAssist = new RequestSpecBuilder().setBaseUri(ApiConfig.HR_ASSIST_URL).setContentType(ContentType.JSON).build();
    }

    /** Every created name is tagged and unique, so tests never collide with each other or with real data. */
    protected static String uniqueName(String what) {
        return "[api-test] " + what + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    protected String createSuite(String name) {
        String id = given().spec(promptProof)
                .body(Map.of("name", name, "description", "Created by api-tests; safe to delete"))
                .when().post("/api/v1/suites")
                .then().statusCode(201)
                .extract().path("id");
        createdSuiteIds.add(id);
        return id;
    }

    protected void trackSuite(String id) {
        createdSuiteIds.add(id);
    }

    /** A valid factual case; tests copy it and break one thing at a time. */
    protected static Map<String, Object> factualCase(String caseKey) {
        Map<String, Object> body = new HashMap<>();
        body.put("caseKey", caseKey);
        body.put("question", "How many annual leave days do I get?");
        body.put("expectedAnswer", "24 days of paid annual leave per calendar year.");
        body.put("expectedFacts", List.of("24 days"));
        body.put("expectedOutcome", "ANSWERED");
        body.put("category", "FACTUAL");
        return body;
    }

    @AfterClass(alwaysRun = true)
    public void deleteCreatedSuites() {
        // Cases and their facts go with the suite (ON DELETE CASCADE). 404 is fine: a test may have deleted it.
        createdSuiteIds.forEach(id -> given().spec(promptProof).delete("/api/v1/suites/{id}", id));
    }
}