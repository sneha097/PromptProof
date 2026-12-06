package com.promptproof.backend.judge;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "promptproof.judge")
public record JudgeProperties(boolean enabled, String apiKey, String baseUrl, String model, Duration timeout) {

    /** Switched on and has a key. In CI there is no key, so the judge is simply off. */
    public boolean isConfigured() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }
}