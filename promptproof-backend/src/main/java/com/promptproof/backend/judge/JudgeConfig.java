package com.promptproof.backend.judge;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({JudgeProperties.class, JudgeTrustProperties.class})
public class JudgeConfig {
}