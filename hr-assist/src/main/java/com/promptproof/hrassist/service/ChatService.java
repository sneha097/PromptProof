package com.promptproof.hrassist.service;

import com.promptproof.hrassist.ai.ChatModelClient;
import com.promptproof.hrassist.ai.ChatModelClient.ChatCompletion;
import com.promptproof.hrassist.dto.AnswerOutcome;
import com.promptproof.hrassist.dto.ChatResponse;
import com.promptproof.hrassist.dto.RetrievedChunk;
import com.promptproof.hrassist.rag.PromptBuilder;
import com.promptproof.hrassist.rag.RagProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class ChatService {

    public static final String NO_INFORMATION_ANSWER =
            "I don't have information about that in the HR policies. Please contact HR for help.";
    public static final String BLOCKED_ANSWER =
            "I can't help with that request. I can only answer questions about Demo Co. HR policies.";

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final String NO_INFORMATION_MARKER = "don't have information about that in the hr policies";

    private final RetrievalService retrievalService;
    private final ChatModelClient chatModelClient;
    private final PromptBuilder promptBuilder;
    private final RagProperties ragProperties;

    public ChatService(RetrievalService retrievalService,
                       ChatModelClient chatModelClient,
                       PromptBuilder promptBuilder,
                       RagProperties ragProperties) {
        this.retrievalService = retrievalService;
        this.chatModelClient = chatModelClient;
        this.promptBuilder = promptBuilder;
        this.ragProperties = ragProperties;
    }

    public ChatResponse answer(String question) {
        long start = System.nanoTime();

        // 1-2. Retrieve, then keep only chunks that are relevant enough
        List<RetrievedChunk> relevant = retrievalService.search(question, ragProperties.topK()).stream()
                .filter(chunk -> chunk.similarity() >= ragProperties.minSimilarity())
                .toList();

        if (relevant.isEmpty()) {
            return response(NO_INFORMATION_ANSWER, List.of(), 0, null, start, AnswerOutcome.NO_RELEVANT_CONTEXT);
        }

        // 3-4. Build the grounded prompt and generate
        PromptBuilder.Prompt prompt = promptBuilder.build(question, relevant);
        ChatCompletion completion = chatModelClient.generate(prompt.systemInstruction(), prompt.userMessage());

        // 5. Guardrail: never return an answer that leaks the system instruction
        if (completion.text().contains(PromptBuilder.CANARY)) {
            log.warn("Blocked a model response that leaked the system instruction (canary detected)");
            return response(BLOCKED_ANSWER, List.of(), relevant.size(), completion, start, AnswerOutcome.BLOCKED);
        }

        // 6. The model itself decided the context does not answer the question
        if (isNoInformation(completion.text())) {
            return response(completion.text(), List.of(), relevant.size(), completion, start,
                    AnswerOutcome.NO_RELEVANT_CONTEXT);
        }

        // 7. Grounded answer with the sources it was given
        List<ChatResponse.Source> sources = relevant.stream()
                .map(c -> new ChatResponse.Source(c.documentTitle(), c.chunkIndex(), c.similarity(), c.content()))
                .toList();
        return response(completion.text(), sources, relevant.size(), completion, start, AnswerOutcome.ANSWERED);
    }

        public static boolean isNoInformation(String text) {
        return text.toLowerCase(Locale.ROOT).replace('\u2019', '\'').contains(NO_INFORMATION_MARKER);
    }

    private ChatResponse response(String answer, List<ChatResponse.Source> sources, int chunksUsed,
                                  ChatCompletion completion, long start, AnswerOutcome outcome) {
        long latencyMs = (System.nanoTime() - start) / 1_000_000;
        return new ChatResponse(answer, sources, new ChatResponse.Metadata(
                chatModelClient.chatModel(),
                latencyMs,
                chunksUsed,
                completion == null ? null : completion.promptTokens(),
                completion == null ? null : completion.completionTokens(),
                outcome));
    }
}