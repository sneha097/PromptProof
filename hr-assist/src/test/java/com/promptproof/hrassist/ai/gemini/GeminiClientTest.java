package com.promptproof.hrassist.ai.gemini;

import com.promptproof.hrassist.ai.AiProperties;
import com.promptproof.hrassist.ai.AiProviderException;
import com.promptproof.hrassist.ai.ChatModelClient.ChatCompletion;
import com.promptproof.hrassist.ai.EmbeddingClient.DocumentText;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

class GeminiClientTest {

    private static final String BASE = "https://gemini.test/v1beta";
    private static final String EMBED_URL = BASE + "/models/embed-model:batchEmbedContents";
    private static final String CHAT_URL = BASE + "/models/chat-model:generateContent";
    private static final String ONE_VECTOR = """
            {"embeddings":[{"values":[0.1,0.2,0.3]}]}
            """;

    private final List<Duration> sleeps = new ArrayList<>();
    private MockRestServiceServer server;
    private GeminiClient client;

    private static AiProperties properties(String apiKey) {
        return new AiProperties(apiKey, BASE, "chat-model", "embed-model", 3,
                Duration.ofSeconds(5), 2, Duration.ofMillis(100));
    }

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiClient(properties("test-key"), builder, sleeps::add);
    }

    @Test
    void embedDocuments_sendsTitledTextWithKeyAndDimensions() {
        server.expect(requestTo(EMBED_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(jsonPath("$.requests[0].model").value("models/embed-model"))
                .andExpect(jsonPath("$.requests[0].outputDimensionality").value(3))
                .andExpect(jsonPath("$.requests[0].content.parts[0].text").value("title: Leave Policy | text: 24 days"))
                .andExpect(jsonPath("$.requests[0].content.role").doesNotExist())
                .andRespond(withSuccess(ONE_VECTOR, MediaType.APPLICATION_JSON));

        List<float[]> vectors = client.embedDocuments(List.of(new DocumentText("Leave Policy", "24 days")));

        assertThat(vectors).hasSize(1);
        assertThat(vectors.getFirst()).containsExactly(0.1f, 0.2f, 0.3f);
        server.verify();
    }

    @Test
    void embedQuery_usesQuestionAnsweringPrefix() {
        server.expect(requestTo(EMBED_URL))
                .andExpect(jsonPath("$.requests[0].content.parts[0].text")
                        .value("task: question answering | query: How many sick days?"))
                .andRespond(withSuccess(ONE_VECTOR, MediaType.APPLICATION_JSON));

        assertThat(client.embedQuery("How many sick days?")).hasSize(3);
        server.verify();
    }

    @Test
    void rateLimited_isRetriedWithBackoff_thenSucceeds() {
        server.expect(requestTo(EMBED_URL)).andRespond(withTooManyRequests());
        server.expect(requestTo(EMBED_URL)).andRespond(withSuccess(ONE_VECTOR, MediaType.APPLICATION_JSON));

        assertThat(client.embedQuery("question")).hasSize(3);
        assertThat(sleeps).hasSize(1);
        assertThat(sleeps.getFirst()).isGreaterThanOrEqualTo(Duration.ofMillis(100));
        server.verify();
    }

    @Test
    void persistentServerError_givesUpAfterMaxRetries() {
        server.expect(ExpectedCount.times(3), requestTo(EMBED_URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.embedQuery("question"))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> assertThat(((AiProviderException) ex).getStatusCode()).isEqualTo(500));
        assertThat(sleeps).hasSize(2);
        server.verify();
    }

    @Test
    void badRequest_isNotRetried() {
        server.expect(ExpectedCount.once(), requestTo(EMBED_URL)).andRespond(withBadRequest());

        assertThatThrownBy(() -> client.embedQuery("question"))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> assertThat(((AiProviderException) ex).isRetryable()).isFalse());
        assertThat(sleeps).isEmpty();
        server.verify();
    }

    @Test
    void wrongDimensionCount_isRejected() {
        server.expect(requestTo(EMBED_URL))
                .andRespond(withSuccess("{\"embeddings\":[{\"values\":[0.1,0.2]}]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.embedQuery("question"))
                .isInstanceOf(AiProviderException.class)
                .hasMessageContaining("Expected 3 embedding dimensions but got 2");
    }

    @Test
    void missingApiKey_failsWithoutCallingTheApi() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer noCallsServer = MockRestServiceServer.bindTo(builder).build();
        GeminiClient keyless = new GeminiClient(properties(""), builder, sleeps::add);

        assertThatThrownBy(() -> keyless.embedQuery("question"))
                .isInstanceOf(AiProviderException.class)
                .hasMessageContaining("GEMINI_API_KEY is not configured");
        noCallsServer.verify();
    }

    @Test
    void generate_returnsTextAndTokenCounts_ignoringUnknownFields() {
        server.expect(requestTo(CHAT_URL))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value("Be helpful"))
                .andExpect(jsonPath("$.systemInstruction.role").doesNotExist())
                .andExpect(jsonPath("$.contents[0].role").value("user"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("Question?"))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"role":"model","parts":[{"text":"  24 days.  "}]},
                                        "finishReason":"STOP","index":0}],
                         "usageMetadata":{"promptTokenCount":42,"candidatesTokenCount":5,
                                          "totalTokenCount":47,"thoughtsTokenCount":0},
                         "modelVersion":"chat-model-001"}
                        """, MediaType.APPLICATION_JSON));

        ChatCompletion completion = client.generate("Be helpful", "Question?");

        assertThat(completion.text()).isEqualTo("24 days.");
        assertThat(completion.model()).isEqualTo("chat-model");
        assertThat(completion.promptTokens()).isEqualTo(42);
        assertThat(completion.completionTokens()).isEqualTo(5);
        server.verify();
    }
}