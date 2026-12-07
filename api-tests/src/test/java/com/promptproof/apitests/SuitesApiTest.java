package com.promptproof.apitests;

import io.restassured.response.Response;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;

public class SuitesApiTest extends BaseApiTest {

    private String sharedSuiteId;

    @BeforeClass(alwaysRun = true)
    public void createSharedSuite() {
        sharedSuiteId = createSuite(uniqueName("validation suite"));
    }

    @Test(groups = {Groups.SMOKE, Groups.CONTRACT})
    public void createSuite_returns201_withLocation_matchingTheSchema() {
        String name = uniqueName("suite");

        Response response = given().spec(promptProof)
                .body(Map.of("name", name))
                .when().post("/api/v1/suites");

        response.then().statusCode(201)
                .header("Location", containsString("/api/v1/suites/"))
                .body(matchesJsonSchemaInClasspath("schemas/suite.json"))
                .body("name", equalTo(name))
                .body("datasetVersion", equalTo(1))
                .body("caseCount", equalTo(0));
        trackSuite(response.path("id"));

        // The Location header must point at the resource just created.
        given().spec(promptProof).when().get(response.header("Location"))
                .then().statusCode(200).body("name", equalTo(name));
    }

    @Test(groups = Groups.WORKFLOW)
    public void everyCaseChange_bumpsTheDatasetVersion() {
        String suiteId = createSuite(uniqueName("versioning"));

        String caseId = given().spec(promptProof).body(factualCase("TC-001"))
                .when().post("/api/v1/suites/{id}/cases", suiteId)
                .then().statusCode(201).body("id", notNullValue())
                .extract().path("id");
        assertSuite(suiteId, 2, 1);

        Map<String, Object> edited = factualCase("TC-001");
        edited.put("question", "How many days of paid annual leave do I get?");
        given().spec(promptProof).body(edited)
                .when().put("/api/v1/suites/{suite}/cases/{case}", suiteId, caseId)
                .then().statusCode(200).body("question", equalTo(edited.get("question")));
        assertSuite(suiteId, 3, 1);

        given().spec(promptProof).when().delete("/api/v1/suites/{suite}/cases/{case}", suiteId, caseId)
                .then().statusCode(204);
        assertSuite(suiteId, 4, 0);
    }

    private void assertSuite(String suiteId, int datasetVersion, int caseCount) {
        given().spec(promptProof).when().get("/api/v1/suites/{id}", suiteId)
                .then().statusCode(200)
                .body("datasetVersion", equalTo(datasetVersion))
                .body("caseCount", equalTo(caseCount));
    }

    @Test(groups = Groups.NEGATIVE)
    public void duplicateSuiteName_returns409() {
        String name = uniqueName("duplicate");
        createSuite(name);

        given().spec(promptProof).body(Map.of("name", name))
                .when().post("/api/v1/suites")
                .then().statusCode(409).body("title", equalTo("Conflict"));
    }

    /** One rule per row: what is broken, how to break it, the status expected, the field expected in "errors". */
    @DataProvider(name = "invalidCases")
    public Object[][] invalidCases() {
        return new Object[][]{
                {"case key in the wrong format", change(body -> body.put("caseKey", "tc1")), 400, "caseKey"},
                {"question missing", change(body -> body.remove("question")), 400, "question"},
                {"expected outcome missing", change(body -> body.remove("expectedOutcome")), 400, "expectedOutcome"},
                {"unknown category value", change(body -> body.put("category", "MAGIC")), 400, null},
                {"ANSWERED but no facts to check", change(body -> body.put("expectedFacts", List.of())), 422, null},
        };
    }

    private static Map<String, Object> change(Consumer<Map<String, Object>> mutation) {
        Map<String, Object> body = new HashMap<>(factualCase("TC-900"));
        mutation.accept(body);
        return body;
    }

    @Test(groups = Groups.NEGATIVE, dataProvider = "invalidCases")
    public void invalidCase_isRejected(String rule, Map<String, Object> body, int status, String errorField) {
        Response response = given().spec(promptProof).body(body)
                .when().post("/api/v1/suites/{id}/cases", sharedSuiteId);

        response.then().statusCode(status);
        if (errorField != null) {
            response.then().body("errors." + errorField, notNullValue());
        }
    }

    @Test(groups = Groups.NEGATIVE)
    public void unknownSuite_returns404_andMalformedId_returns400() {
        given().spec(promptProof).when().get("/api/v1/suites/{id}", "00000000-0000-0000-0000-000000000000")
                .then().statusCode(404);
        given().spec(promptProof).when().get("/api/v1/suites/not-a-uuid")
                .then().statusCode(400).body("title", equalTo("Invalid parameter"));
    }

    @Test(groups = Groups.WORKFLOW)
    public void deletedSuite_isGone_andNotListed() {
        String name = uniqueName("to delete");
        String suiteId = createSuite(name);

        given().spec(promptProof).when().delete("/api/v1/suites/{id}", suiteId).then().statusCode(204);
        given().spec(promptProof).when().get("/api/v1/suites/{id}", suiteId).then().statusCode(404);

        List<String> names = given().spec(promptProof).when().get("/api/v1/suites")
                .then().statusCode(200).extract().path("name");
        org.assertj.core.api.Assertions.assertThat(names).doesNotContain(name);
    }

    @Test(groups = Groups.CONTRACT)
    public void listSuites_containsCreatedSuite() {
        given().spec(promptProof).when().get("/api/v1/suites")
                .then().statusCode(200)
                .body("id", hasItem(sharedSuiteId));
    }
}