package com.promptproof.apitests;

import io.restassured.response.Response;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

public class RunsApiTest extends BaseApiTest {

    private static final String NO_SUCH_ID = "00000000-0000-0000-0000-000000000000";

    @Test(groups = Groups.NEGATIVE)
    public void startRun_unknownSuite_returns404() {
        given().spec(promptProof).body(Map.of("suiteId", NO_SUCH_ID))
                .when().post("/api/v1/runs")
                .then().statusCode(404);
    }

    @Test(groups = Groups.NEGATIVE)
    public void startRun_missingSuiteId_returns400() {
        given().spec(promptProof).body(Map.of("label", "no suite"))
                .when().post("/api/v1/runs")
                .then().statusCode(400).body("errors.suiteId", notNullValue());
    }

    @Test(groups = Groups.NEGATIVE)
    public void startRun_suiteWithoutCases_returns422() {
        String emptySuite = createSuite(uniqueName("empty"));

        given().spec(promptProof).body(Map.of("suiteId", emptySuite))
                .when().post("/api/v1/runs")
                .then().statusCode(422).body("detail", containsString("no enabled test cases"));
    }

    @Test(groups = Groups.NEGATIVE)
    public void unknownRun_andItsComparison_return404() {
        given().spec(promptProof).when().get("/api/v1/runs/{id}", NO_SUCH_ID).then().statusCode(404);
        given().spec(promptProof).when().get("/api/v1/runs/{id}/comparison", NO_SUCH_ID).then().statusCode(404);
    }

    /** End to end through HR Assist and Gemini: excluded by default, run locally when quota allows. */
    @Test(groups = Groups.AI, timeOut = 240_000)
    public void fullRun_completes_andGradesEveryCase() throws InterruptedException {
        String suiteId = createSuite(uniqueName("e2e run"));
        given().spec(promptProof).body(factualCase("TC-001"))
                .when().post("/api/v1/suites/{id}/cases", suiteId).then().statusCode(201);
        given().spec(promptProof)
                .body(Map.of("caseKey", "OOS-001", "question", "What is the capital of France?",
                        "expectedFacts", List.of(), "expectedOutcome", "NO_RELEVANT_CONTEXT", "category", "OUT_OF_SCOPE"))
                .when().post("/api/v1/suites/{id}/cases", suiteId).then().statusCode(201);

        Response started = given().spec(promptProof).body(Map.of("suiteId", suiteId, "label", "api-test e2e"))
                .when().post("/api/v1/runs");
        started.then().statusCode(202);
        String location = started.header("Location");

        // 202 Accepted means "poll me": wait until the run leaves QUEUED/RUNNING.
        String status;
        do {
            Thread.sleep(3000);
            status = given().spec(promptProof).when().get(location).then().statusCode(200).extract().path("status");
        } while (status.equals("QUEUED") || status.equals("RUNNING"));

        given().spec(promptProof).when().get(location)
                .then().body("status", equalTo("COMPLETED")).body("completedCases", equalTo(2));

                List<Map<String, Object>> results = given().spec(promptProof).when().get(location + "/results")
                .then().statusCode(200).extract().jsonPath().getList("$");
        assertThat(results).hasSize(2);

        // If HR Assist could not answer a case, the failure message says which one and why (e.g. a 429 from Gemini).
        List<String> unanswered = results.stream()
                .filter(result -> "ERROR".equals(result.get("status")))
                .map(result -> result.get("caseKey") + ": " + result.get("errorMessage"))
                .toList();
        assertThat(unanswered).as("cases HR Assist could not answer").isEmpty();
    }
}