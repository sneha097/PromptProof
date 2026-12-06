package com.promptproof.backend.judge;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Asks Gemini for a structured verdict: JSON constrained by a response schema, at temperature 0. */
@Component
public class GeminiJudgeClient {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** The model must answer in exactly this shape; "verdict" can only be one of three values. */
    private static final Map<String, Object> RESPONSE_SCHEMA = Map.of(
            "type", "OBJECT",
            "properties", Map.of(
                    "verdict", Map.of("type", "STRING", "enum", List.of("CORRECT", "PARTIALLY_CORRECT", "INCORRECT")),
                    "score", Map.of("type", "NUMBER"),
                    "reasoning", Map.of("type", "STRING")),
            "required", List.of("verdict", "score", "reasoning"));

    private final RestClient restClient;
    private final JudgeProperties properties;

    @Autowired
    public GeminiJudgeClient(JudgeProperties properties) {
        this(RestClient.builder().requestFactory(requestFactory(properties.timeout())), properties);
    }

    /** For tests: lets MockRestServiceServer bind to the builder first. */
    GeminiJudgeClient(RestClient.Builder builder, JudgeProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
    }

    public JudgeVerdict judge(String prompt) {
        if (!properties.isConfigured()) {
            throw new JudgeUnavailableException("The judge is not configured (no Gemini API key)");
        }
        try {
            GenerateResponse response = restClient.post()
                    .uri("/models/{model}:generateContent", properties.model())
                    .header("x-goog-api-key", properties.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody(prompt))
                    .retrieve()
                    .body(GenerateResponse.class);
            JudgeVerdict verdict = JSON.readValue(extractText(response), JudgeVerdict.class);
            if (verdict.verdict() == null) {
                throw new JudgeUnavailableException("The judge returned no verdict");
            }
            return verdict;
        } catch (JudgeUnavailableException e) {
            throw e;
        } catch (RestClientResponseException e) {
            throw new JudgeUnavailableException("Judge model returned HTTP " + e.getStatusCode().value(), e);
        } catch (ResourceAccessException e) {
            throw new JudgeUnavailableException("Judge model is unreachable or timed out", e);
        } catch (RuntimeException e) {
            throw new JudgeUnavailableException("Could not read the judge's verdict: " + e.getMessage(), e);
        }
    }

    private static Map<String, Object> requestBody(String prompt) {
        return Map.of(
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of(
                        "temperature", 0,
                        "responseMimeType", "application/json",
                        "responseSchema", RESPONSE_SCHEMA));
    }

    private static String extractText(GenerateResponse response) {
        if (response == null || response.candidates() == null || response.candidates().isEmpty()
                || response.candidates().get(0).content() == null) {
            throw new JudgeUnavailableException("The judge returned no candidates (possibly blocked by a safety filter)");
        }
        List<Part> parts = response.candidates().get(0).content().parts();
        String text = parts == null ? "" : parts.stream()
                .filter(part -> !Boolean.TRUE.equals(part.thought()))
                .map(Part::text)
                .filter(Objects::nonNull)
                .collect(Collectors.joining());
        if (text.isBlank()) {
            throw new JudgeUnavailableException("The judge returned an empty answer");
        }
        return text;
    }

    private static ClientHttpRequestFactory requestFactory(Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(readTimeout);
        return factory;
    }

    // Only the parts of Gemini's response that the judge reads.
    @JsonIgnoreProperties(ignoreUnknown = true)
    record GenerateResponse(List<Candidate> candidates) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Candidate(Content content) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(List<Part> parts) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Part(String text, Boolean thought) {
    }
}