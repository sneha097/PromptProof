package com.promptproof.hrassist.ingestion;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "hrassist.chunking")
public record ChunkingProperties(int maxChars, int overlapChars) {}