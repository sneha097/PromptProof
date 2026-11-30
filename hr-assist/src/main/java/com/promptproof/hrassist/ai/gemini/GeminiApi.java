package com.promptproof.hrassist.ai.gemini;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/** Request/response shapes of the Gemini REST API (only the fields we use). */
public final class GeminiApi {

    private GeminiApi() {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Part(String text) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Content(String role, List<Part> parts) {}

    public record GenerationConfig(double temperature, int maxOutputTokens) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record GenerateContentRequest(Content systemInstruction,
                                         List<Content> contents,
                                         GenerationConfig generationConfig) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GenerateContentResponse(List<Candidate> candidates, UsageMetadata usageMetadata) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Candidate(Content content, String finishReason) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UsageMetadata(Integer promptTokenCount, Integer candidatesTokenCount, Integer totalTokenCount) {}

    public record EmbedContentRequest(String model, Content content, int outputDimensionality) {}

    public record BatchEmbedContentsRequest(List<EmbedContentRequest> requests) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BatchEmbedContentsResponse(List<ContentEmbedding> embeddings) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ContentEmbedding(List<Float> values) {}
}