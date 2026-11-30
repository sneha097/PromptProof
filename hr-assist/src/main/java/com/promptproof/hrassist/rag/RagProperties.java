package com.promptproof.hrassist.rag;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "hrassist.rag")
public record RagProperties(int topK, double minSimilarity) {}