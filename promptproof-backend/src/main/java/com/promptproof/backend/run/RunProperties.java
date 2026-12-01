package com.promptproof.backend.run;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "promptproof.runs")
public record RunProperties(Duration delayBetweenCases, int queueCapacity) {
}