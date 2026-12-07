package com.promptproof.hrassist.ai.gemini;

import com.promptproof.hrassist.ai.AiProperties;
import com.promptproof.hrassist.ai.ChatModelClient.ChatCompletion;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiStreamTest {

    private static final String URL = "https://gemini.test/v1beta/models/chat-model:streamGenerateContent?alt=sse";

    /** What Gemini's SSE endpoint really sends: one partial response per "data:" line. */
    private static final String SSE = """
            data: {"candidates":[{"content":{"role":"model","parts":[{"text":"You get "}]}}]}

            data: {"candidates":[{"content":{"role":"model","parts":[{"text":"24 days."}]},"finishReason":"STOP"}],"usageMetadata":{"promptTokenCount":800,"candidatesTokenCount":6,"totalTokenCount":806}}

            """;

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GeminiClient client = new GeminiClient(
            new AiProperties("test-key", "https://gemini.test/v1beta", "chat-model", "embed-model", 768,
                    Duration.ofSeconds(5), 2, Duration.ofMillis(1)),
            builder, duration -> { });

    @Test
    void stream_passesEachPieceOn_andReturnsTheWholeAnswerWithUsage() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andRespond(withSuccess(SSE, MediaType.TEXT_EVENT_STREAM));
        List<String> pieces = new ArrayList<>();

        ChatCompletion completion = client.stream("system", "user", pieces::add);

        assertThat(pieces).containsExactly("You get ", "24 days.");
        assertThat(completion.text()).isEqualTo("You get 24 days.");
        assertThat(completion.promptTokens()).isEqualTo(800);
        assertThat(completion.completionTokens()).isEqualTo(6);
        server.verify();
    }

    @Test
    void stream_retriesAServerErrorBeforeAnyTextWasSent() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(URL)).andRespond(withSuccess(SSE, MediaType.TEXT_EVENT_STREAM));
        List<String> pieces = new ArrayList<>();

        ChatCompletion completion = client.stream("system", "user", pieces::add);

        assertThat(pieces).containsExactly("You get ", "24 days."); // no duplicates from the failed attempt
        assertThat(completion.text()).isEqualTo("You get 24 days.");
        server.verify();
    }
}