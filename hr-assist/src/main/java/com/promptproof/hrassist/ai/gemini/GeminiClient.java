package com.promptproof.hrassist.ai.gemini;

import com.promptproof.hrassist.ai.AiProperties;
import com.promptproof.hrassist.ai.AiProviderException;
import com.promptproof.hrassist.ai.ChatModelClient;
import com.promptproof.hrassist.ai.EmbeddingClient;
import com.promptproof.hrassist.ai.Sleeper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
public class GeminiClient implements EmbeddingClient, ChatModelClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private static final int MAX_BATCH_SIZE = 100;
    private static final String QUERY_PREFIX = "task: question answering | query: ";
    private static final double TEMPERATURE = 0.2;
    private static final int MAX_OUTPUT_TOKENS = 1024;

    private final AiProperties properties;
    private final RestClient restClient;
    private final Sleeper sleeper;

    @Autowired
    public GeminiClient(AiProperties properties) {
        this(properties, defaultBuilder(properties), Sleeper.SYSTEM);
    }

    /** Test constructor: lets tests supply a mock HTTP server and a fake sleeper. */
    GeminiClient(AiProperties properties, RestClient.Builder builder, Sleeper sleeper) {
        this.properties = properties;
        this.sleeper = sleeper;
        this.restClient = builder
                .baseUrl(properties.baseUrl())
                .defaultHeader("x-goog-api-key", properties.apiKey() == null ? "" : properties.apiKey())
                .build();
    }

    private static RestClient.Builder defaultBuilder(AiProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.timeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.timeout());
        return RestClient.builder().requestFactory(requestFactory);
    }

    // ---------------- EmbeddingClient ----------------

    @Override
    public String embeddingModel() {
        return properties.embeddingModel();
    }

    @Override
    public int dimensions() {
        return properties.embeddingDimensions();
    }

    @Override
    public float[] embedQuery(String question) {
        return embed(List.of(QUERY_PREFIX + question)).getFirst();
    }

    @Override
    public List<float[]> embedDocuments(List<DocumentText> documents) {
        List<String> texts = documents.stream()
                .map(d -> "title: " + (d.title() == null || d.title().isBlank() ? "none" : d.title())
                        + " | text: " + d.text())
                .toList();
        return embed(texts);
    }

    private List<float[]> embed(List<String> texts) {
        requireApiKey();
        List<float[]> vectors = new ArrayList<>(texts.size());
        for (int start = 0; start < texts.size(); start += MAX_BATCH_SIZE) {
            vectors.addAll(embedBatch(texts.subList(start, Math.min(texts.size(), start + MAX_BATCH_SIZE))));
        }
        return vectors;
    }

    private List<float[]> embedBatch(List<String> texts) {
        String modelPath = "models/" + properties.embeddingModel();
        GeminiApi.BatchEmbedContentsRequest request = new GeminiApi.BatchEmbedContentsRequest(
                texts.stream()
                        .map(text -> new GeminiApi.EmbedContentRequest(
                                modelPath,
                                new GeminiApi.Content(null, List.of(new GeminiApi.Part(text))),
                                properties.embeddingDimensions()))
                        .toList());

        GeminiApi.BatchEmbedContentsResponse response = withRetry("batchEmbedContents", () ->
                restClient.post()
                        .uri("/models/{model}:batchEmbedContents", properties.embeddingModel())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .body(GeminiApi.BatchEmbedContentsResponse.class));

        if (response == null || response.embeddings() == null || response.embeddings().size() != texts.size()) {
            throw new AiProviderException("Gemini returned an unexpected number of embeddings");
        }
        return response.embeddings().stream().map(this::toVector).toList();
    }

    private float[] toVector(GeminiApi.ContentEmbedding embedding) {
        List<Float> values = embedding.values();
        int expected = properties.embeddingDimensions();
        if (values == null || values.size() != expected) {
            throw new AiProviderException("Expected " + expected + " embedding dimensions but got "
                    + (values == null ? 0 : values.size()));
        }
        float[] vector = new float[values.size()];
        for (int i = 0; i < vector.length; i++) {
            vector[i] = values.get(i);
        }
        return vector;
    }

    // ---------------- ChatModelClient ----------------

    @Override
    public String chatModel() {
        return properties.chatModel();
    }

    @Override
    public ChatCompletion generate(String systemInstruction, String userMessage) {
        requireApiKey();
        GeminiApi.GenerateContentRequest request = new GeminiApi.GenerateContentRequest(
                new GeminiApi.Content(null, List.of(new GeminiApi.Part(systemInstruction))),
                List.of(new GeminiApi.Content("user", List.of(new GeminiApi.Part(userMessage)))),
                new GeminiApi.GenerationConfig(TEMPERATURE, MAX_OUTPUT_TOKENS));

        GeminiApi.GenerateContentResponse response = withRetry("generateContent", () ->
                restClient.post()
                        .uri("/models/{model}:generateContent", properties.chatModel())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .body(GeminiApi.GenerateContentResponse.class));

        if (response == null || response.candidates() == null || response.candidates().isEmpty()) {
            throw new AiProviderException("Gemini returned no answer candidates");
        }
        GeminiApi.Candidate candidate = response.candidates().getFirst();
        String text = candidate.content() == null || candidate.content().parts() == null
                ? ""
                : candidate.content().parts().stream()
                        .map(GeminiApi.Part::text)
                        .filter(Objects::nonNull)
                        .collect(Collectors.joining());
        if (text.isBlank()) {
            throw new AiProviderException("Gemini returned an empty answer (finishReason="
                    + candidate.finishReason() + ")");
        }
        GeminiApi.UsageMetadata usage = response.usageMetadata();
        return new ChatCompletion(
                text.strip(),
                properties.chatModel(),
                usage == null ? null : usage.promptTokenCount(),
                usage == null ? null : usage.candidatesTokenCount());
    }

    // ---------------- Resilience ----------------

    private void requireApiKey() {
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new AiProviderException("GEMINI_API_KEY is not configured");
        }
    }

    private <T> T withRetry(String operation, Supplier<T> call) {
        int maxAttempts = properties.maxRetries() + 1;
        for (int attempt = 1; ; attempt++) {
            try {
                return call.get();
            } catch (RuntimeException ex) {
                AiProviderException failure = translate(operation, ex);
                if (!failure.isRetryable() || attempt >= maxAttempts) {
                    throw failure;
                }
                Duration delay = backoff(attempt);
                log.warn("Gemini {} failed ({}); retry {}/{} in {} ms",
                        operation, failure.getMessage(), attempt, properties.maxRetries(), delay.toMillis());
                try {
                    sleeper.sleep(delay);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new AiProviderException("Interrupted while waiting to retry " + operation, 0, false, ie);
                }
            }
        }
    }

    private AiProviderException translate(String operation, RuntimeException ex) {
        if (ex instanceof AiProviderException aiEx) {
            return aiEx;
        }
        if (ex instanceof RestClientResponseException httpEx) {
            int status = httpEx.getStatusCode().value();
            boolean retryable = status == 429 || status >= 500;
            return new AiProviderException("Gemini " + operation + " returned HTTP " + status + ": "
                    + abbreviate(httpEx.getResponseBodyAsString()), status, retryable, httpEx);
        }
        if (ex instanceof ResourceAccessException) {
            return new AiProviderException("Gemini " + operation + " could not be reached: " + ex.getMessage(),
                    0, true, ex);
        }
        return new AiProviderException("Gemini " + operation + " failed: " + ex.getMessage(), 0, false, ex);
    }

    private Duration backoff(int attempt) {
        long baseMillis = properties.initialBackoff().toMillis() * (1L << (attempt - 1));
        long jitterMillis = ThreadLocalRandom.current().nextLong(baseMillis / 5 + 1);
        return Duration.ofMillis(baseMillis + jitterMillis);
    }

    private static String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        String compact = text.replaceAll("\\s+", " ").strip();
        return compact.length() > 300 ? compact.substring(0, 300) + "..." : compact;
    }
}