package com.promptproof.hrassist.streaming;

import com.promptproof.hrassist.dto.AnswerOutcome;
import com.promptproof.hrassist.dto.ChatResponse;

import java.util.List;

/** The JSON payloads of the four SSE events: meta, token, done, failure. */
public final class ChatEvents {

    private ChatEvents() {
    }

    /** Sent first, right after retrieval: what the answer will be based on. */
    public record Meta(List<ChatResponse.Source> sources, int retrievedChunks, long embeddingMs, long searchMs,
                       String promptVersion) {}

    /** A piece of answer text. */
    public record Token(String text) {}

    /** Where the time went. timeToFirstTokenMs and generationMs are null when the model was not called. */
    public record Timings(long embeddingMs, long searchMs, Long timeToFirstTokenMs, Long generationMs, long totalMs) {}

    /** Sent last: the final answer (authoritative, e.g. after a guardrail replaced it) and its metadata. */
    public record Done(String answer, AnswerOutcome outcome, String model, Integer promptTokens,
                       Integer completionTokens, Timings timings, String promptVersion) {}

    /** Sent instead of Done when something failed after the stream had started. */
    public record Failure(int status, String message) {}
}