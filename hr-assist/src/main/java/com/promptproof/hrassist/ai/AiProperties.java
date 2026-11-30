package com.promptproof.hrassist.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "hrassist.ai")
public record AiProperties(
        String apiKey,
        String baseUrl,
        String chatModel,
        String embeddingModel,
        int embeddingDimensions,
        Duration timeout,
        int maxRetries,
        Duration initialBackoff
) {}