package com.promptproof.apitests;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;

/** Every error, from every endpoint, has the same RFC 9457 shape, so clients can handle errors uniformly. */
public class ProblemDetailContractTest extends BaseApiTest {

    private static final String NO_SUCH_ID = "00000000-0000-0000-0000-000000000000";

    @DataProvider(name = "failingRequests")
    public Object[][] failingRequests() {
        return new Object[][]{
                {"GET", "/api/v1/suites/" + NO_SUCH_ID, null, 404},
                {"GET", "/api/v1/suites/not-a-uuid", null, 400},
                {"POST", "/api/v1/suites", Map.of("name", "  "), 400},
                {"POST", "/api/v1/runs", Map.of(), 400},
                {"GET", "/api/v1/runs/" + NO_SUCH_ID, null, 404},
                {"GET", "/api/v1/feedback/" + NO_SUCH_ID, null, 404},
                {"POST", "/api/v1/feedback", Map.of("question", "x"), 400},
        };
    }

    @Test(groups = Groups.CONTRACT, dataProvider = "failingRequests")
    public void errorResponses_areProblemDetails(String method, String path, Map<String, Object> body, int status) {
        var request = given().spec(promptProof);
        if (body != null) {
            request.body(body);
        }

        request.when().request(method, path)
                .then().statusCode(status)
                .contentType(containsString("json"))
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("status", equalTo(status));
    }
}