package com.promptproof.hrassist.streaming;

import com.promptproof.hrassist.ai.ChatModelClient;
import com.promptproof.hrassist.ai.ChatModelClient.ChatCompletion;
import com.promptproof.hrassist.dto.AnswerOutcome;
import com.promptproof.hrassist.dto.ChatResponse;
import com.promptproof.hrassist.dto.RetrievedChunk;
import com.promptproof.hrassist.rag.CanaryGuard;
import com.promptproof.hrassist.rag.PromptBuilder;
import com.promptproof.hrassist.rag.RagProperties;
import com.promptproof.hrassist.service.ChatService;
import com.promptproof.hrassist.service.RetrievalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The same RAG pipeline as ChatService, streamed: meta after retrieval, tokens while generating, done at the end.
 * Same threshold, same prompt, same refusal rule, same guardrail; only the delivery differs.
 */
@Service
public class StreamingChatService {

    private static final Logger log = LoggerFactory.getLogger(StreamingChatService.class);

    private final RetrievalService retrievalService;
    private final ChatModelClient chatModelClient;
    private final PromptBuilder promptBuilder;
    private final RagProperties ragProperties;

    public StreamingChatService(RetrievalService retrievalService, ChatModelClient chatModelClient,
                                PromptBuilder promptBuilder, RagProperties ragProperties) {
        this.retrievalService = retrievalService;
        this.chatModelClient = chatModelClient;
        this.promptBuilder = promptBuilder;
        this.ragProperties = ragProperties;
    }

    public void stream(String question, ChatEventSink sink) {
        long start = System.nanoTime();

        // 1-2. Retrieve (timed), keep only relevant chunks, and tell the client what the answer will rest on.
        RetrievalService.TimedSearch search = retrievalService.searchWithTimings(question, ragProperties.topK());
        List<RetrievedChunk> relevant = search.chunks().stream()
                .filter(chunk -> chunk.similarity() >= ragProperties.minSimilarity())
                .toList();
        List<ChatResponse.Source> sources = relevant.stream()
                .map(c -> new ChatResponse.Source(c.documentTitle(), c.chunkIndex(), c.similarity(), c.content()))
                .toList();
        sink.meta(new ChatEvents.Meta(sources, relevant.size(), search.embeddingMs(), search.searchMs(),
                PromptBuilder.VERSION));

        if (relevant.isEmpty()) {
            // The model is not called at all, so model, tokens and generation timings are null.
            sink.token(ChatService.NO_INFORMATION_ANSWER);
            sink.done(new ChatEvents.Done(ChatService.NO_INFORMATION_ANSWER, AnswerOutcome.NO_RELEVANT_CONTEXT,
                    null, null, null, timings(search, null, null, start), PromptBuilder.VERSION));
            return;
        }

        // 3-4. Generate, streaming through the canary guard.
        PromptBuilder.Prompt prompt = promptBuilder.build(question, relevant);
        CanaryGuard guard = new CanaryGuard(PromptBuilder.CANARY);
        long generationStart = System.nanoTime();
        AtomicLong firstTokenAt = new AtomicLong(-1);

        ChatCompletion completion = chatModelClient.stream(prompt.systemInstruction(), prompt.userMessage(), delta -> {
            firstTokenAt.compareAndSet(-1, System.nanoTime());
            String safe = guard.accept(delta);
            if (!safe.isEmpty()) {
                sink.token(safe);
            }
        });

        long generationEnd = System.nanoTime();
        Long timeToFirstToken = firstTokenAt.get() < 0 ? null : toMs(firstTokenAt.get() - generationStart);
        ChatEvents.Timings timings = timings(search, timeToFirstToken, toMs(generationEnd - generationStart), start);

        // 5. Guardrail: the leaked part was never sent; the final answer is replaced.
        if (guard.leaked() || completion.text().contains(PromptBuilder.CANARY)) {
            log.warn("Blocked a streamed response that leaked the system instruction (canary detected)");
            sink.done(new ChatEvents.Done(ChatService.BLOCKED_ANSWER, AnswerOutcome.BLOCKED, completion.model(),
                    completion.promptTokens(), completion.completionTokens(), timings, PromptBuilder.VERSION));
            return;
        }

        String heldBack = guard.flush();
        if (!heldBack.isEmpty()) {
            sink.token(heldBack);
        }

        // 6-7. Same refusal rule as the non-streaming endpoint.
        AnswerOutcome outcome = ChatService.isNoInformation(completion.text())
                ? AnswerOutcome.NO_RELEVANT_CONTEXT
                : AnswerOutcome.ANSWERED;
        sink.done(new ChatEvents.Done(completion.text(), outcome, completion.model(), completion.promptTokens(),
                completion.completionTokens(), timings, PromptBuilder.VERSION));
    }

    private static ChatEvents.Timings timings(RetrievalService.TimedSearch search, Long timeToFirstTokenMs,
                                              Long generationMs, long start) {
        return new ChatEvents.Timings(search.embeddingMs(), search.searchMs(), timeToFirstTokenMs, generationMs,
                toMs(System.nanoTime() - start));
    }

    private static long toMs(long nanos) {
        return nanos / 1_000_000;
    }
}