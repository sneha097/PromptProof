package com.promptproof.backend.judge;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiJudgeClientTest {

    private static final String URL = "https://judge.test/v1beta/models/judge-model:generateContent";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GeminiJudgeClient client = new GeminiJudgeClient(builder,
            new JudgeProperties(true, "test-key", "https://judge.test/v1beta", "judge-model", Duration.ofSeconds(5)));

    @Test
    void judge_sendsStructuredRequest_andParsesVerdict() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.generationConfig.temperature").value(0))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"role":"model","parts":[
                          {"text":"{\\"verdict\\":\\"CORRECT\\",\\"score\\":0.95,\\"reasoning\\":\\"Two equals 2.\\"}"}
                        ]}}]}
                        """, MediaType.APPLICATION_JSON));

        JudgeVerdict verdict = client.judge("prompt");

        assertThat(verdict.verdict()).isEqualTo(JudgeVerdict.Label.CORRECT);
        assertThat(verdict.score()).isEqualTo(0.95);
        server.verify();
    }

    @Test
    void judge_quotaError_becomesJudgeUnavailable() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> client.judge("prompt"))
                .isInstanceOf(JudgeUnavailableException.class)
                .hasMessageContaining("429");
    }
}