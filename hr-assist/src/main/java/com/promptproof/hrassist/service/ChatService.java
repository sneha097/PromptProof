package com.promptproof.hrassist.service;

import com.promptproof.hrassist.dto.ChatResponse;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ChatService {

    private static final String MOCK_MODEL = "mock";

    public ChatResponse answer(String question) {
        long start = System.nanoTime();

        // MOCK: replaced by retrieval (pgvector) + generation (LLM) in Phase 3
        String answer = "Mock answer for: " + question;
        List<ChatResponse.Source> sources = List.of();
        int retrievedChunks = 0;

        long latencyMs = (System.nanoTime() - start) / 1_000_000;

        ChatResponse.Metadata metadata = new ChatResponse.Metadata(
                MOCK_MODEL,
                latencyMs,
                retrievedChunks,
                null,   // promptTokens: unknown, no LLM call yet
                null    // completionTokens: unknown, no LLM call yet
        );

        return new ChatResponse(answer, sources, metadata);
    }
}