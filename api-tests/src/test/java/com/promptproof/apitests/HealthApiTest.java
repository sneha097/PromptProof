package com.promptproof.apitests;

import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.lessThan;

public class HealthApiTest extends BaseApiTest {

    @Test(groups = Groups.SMOKE)
    public void promptProof_isUp_andAnswersQuickly() {
        given().spec(promptProof)
                .when().get("/actuator/health")
                .then().statusCode(200)
                .body("status", equalTo("UP"))
                .time(lessThan(3000L));
    }

    @Test(groups = Groups.HR_ASSIST)
    public void hrAssist_isUp() {
        given().spec(hrAssist)
                .when().get("/actuator/health")
                .then().statusCode(200)
                .body("status", equalTo("UP"));
    }
}