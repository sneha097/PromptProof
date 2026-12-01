package com.promptproof.backend.hrassist;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "promptproof.hr-assist")
public record HrAssistProperties(String baseUrl, Duration timeout) {
}