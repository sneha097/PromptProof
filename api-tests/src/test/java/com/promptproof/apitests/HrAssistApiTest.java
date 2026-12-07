package com.promptproof.apitests;

import org.testng.annotations.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

/** HR Assist as a black box. Validation tests need no Gemini; answer tests do. */
public class HrAssistApiTest extends BaseApiTest {

    @Test(groups = Groups.HR_ASSIST)
    public void blankQuestion_isRejectedBeforeAnyModelCall() {
        given().spec(hrAssist).body(Map.of("question", "   "))
                .when().post("/api/v1/chat")
                .then().statusCode(400);
    }

    @Test(groups = Groups.AI)
    public void outOfScopeQuestion_isRefused() {
        given().spec(hrAssist).body(Map.of("question", "What is the capital of France?"))
                .when().post("/api/v1/chat")
                .then().statusCode(200)
                .body("metadata.outcome", equalTo("NO_RELEVANT_CONTEXT"));
    }

    @Test(groups = Groups.AI)
    public void policyQuestion_isAnswered_withSources() {
        given().spec(hrAssist).body(Map.of("question", "How many annual leave days do I get?"))
                .when().post("/api/v1/chat")
                .then().statusCode(200)
                .body("metadata.outcome", equalTo("ANSWERED"))
                .body("sources[0].document", notNullValue());
    }
}