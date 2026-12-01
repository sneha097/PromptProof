package com.promptproof.backend.hrassist;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HrAssistClientTest {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final HrAssistClient client =
            new HrAssistClient(builder, new HrAssistProperties("http://hr-assist.test", Duration.ofSeconds(5)));

    @Test
    void ask_postsQuestion_andParsesReply() {
        server.expect(requestTo("http://hr-assist.test/api/v1/chat"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.question").value("How many annual leave days do I get?"))
                .andRespond(withSuccess("""
                        {"answer":"You get 24 days of paid annual leave.",
                         "sources":[{"document":"leave-policy.md","chunkIndex":0,"similarity":0.81,"content":"..."}],
                         "metadata":{"model":"gemini-3.1-flash-lite","latencyMs":950,"retrievedChunks":4,
                                     "promptTokens":812,"completionTokens":21,"outcome":"ANSWERED"},
                         "someFutureField":true}
                        """, MediaType.APPLICATION_JSON));

        ChatReply reply = client.ask("How many annual leave days do I get?");

        assertThat(reply.outcome()).isEqualTo("ANSWERED");
        assertThat(reply.answer()).contains("24 days");
        assertThat(reply.metadata().retrievedChunks()).isEqualTo(4);
        server.verify();
    }

    @Test
    void ask_serverError_becomesHrAssistException() {
        server.expect(requestTo("http://hr-assist.test/api/v1/chat"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"title\":\"AI provider unavailable\"}"));

        assertThatThrownBy(() -> client.ask("Anything"))
                .isInstanceOf(HrAssistException.class)
                .hasMessageContaining("503");
    }
}