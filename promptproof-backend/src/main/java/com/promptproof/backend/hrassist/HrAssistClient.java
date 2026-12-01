package com.promptproof.backend.hrassist;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

/** Calls HR Assist's chat API exactly like any other client would: over HTTP, black-box. */
@Component
public class HrAssistClient {

    private final RestClient restClient;

    @Autowired
    public HrAssistClient(HrAssistProperties properties) {
        this(RestClient.builder().requestFactory(requestFactory(properties.timeout())), properties);
    }

    /** For tests: lets MockRestServiceServer bind to the builder first. */
    HrAssistClient(RestClient.Builder builder, HrAssistProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public ChatReply ask(String question) {
        try {
            ChatReply reply = restClient.post()
                    .uri("/api/v1/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("question", question))
                    .retrieve()
                    .body(ChatReply.class);
            if (reply == null || reply.metadata() == null) {
                throw new HrAssistException("HR Assist returned an empty or incomplete response");
            }
            return reply;
        } catch (RestClientResponseException e) {
            throw new HrAssistException("HR Assist returned HTTP " + e.getStatusCode().value() + ": "
                    + truncate(e.getResponseBodyAsString()), e);
        } catch (ResourceAccessException e) {
            throw new HrAssistException("HR Assist is unreachable or timed out: " + e.getMessage(), e);
        } catch (RestClientException e) {
            throw new HrAssistException("Could not read HR Assist's response: " + e.getMessage(), e);
        }
    }

    private static ClientHttpRequestFactory requestFactory(Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(readTimeout);
        return factory;
    }

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 300 ? text : text.substring(0, 300) + "...";
    }
}