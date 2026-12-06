package com.promptproof.backend.judge;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param decisive          request decisive mode; only effective when a calibration passes
 * @param minAgreement      minimum pass/fail agreement with human labels, e.g. 0.85
 * @param calibrationDelay  pause between judge calls during calibration (free-tier rate limits)
 */
@ConfigurationProperties(prefix = "promptproof.judge.trust")
public record JudgeTrustProperties(boolean decisive, double minAgreement, Duration calibrationDelay) {
}