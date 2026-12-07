package com.promptproof.hrassist.streaming;

import com.promptproof.hrassist.ai.AiProviderException;
import com.promptproof.hrassist.dto.ChatRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** POST /api/v1/chat/stream: the same question, answered as a stream of Server-Sent Events. */
@RestController
@RequestMapping("/api/v1/chat")
public class ChatStreamController {

    private static final Logger log = LoggerFactory.getLogger(ChatStreamController.class);
    private static final long STREAM_TIMEOUT_MS = 120_000;

    private final StreamingChatService streamingChatService;
    private final TaskExecutor executor;

    public ChatStreamController(StreamingChatService streamingChatService,
                                @Qualifier("chatStreamExecutor") TaskExecutor executor) {
        this.streamingChatService = streamingChatService;
        this.executor = executor;
    }

    /** Validation errors still come back as a normal 400 ProblemDetail, before any streaming starts. */
    @PostMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        emitter.onTimeout(emitter::complete);
        SseChatEventSink sink = new SseChatEventSink(emitter);
        try {
            executor.execute(() -> run(request.question(), sink, emitter));
        } catch (TaskRejectedException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Too many answers are being generated right now. Please try again shortly.");
        }
        return emitter;
    }

    private void run(String question, SseChatEventSink sink, SseEmitter emitter) {
        try {
            streamingChatService.stream(question, sink);
            emitter.complete();
        } catch (ClientDisconnectedException e) {
            log.debug("Client disconnected while streaming");
        } catch (AiProviderException e) {
            log.warn("AI provider failure while streaming: {}", e.getMessage());
            fail(sink, emitter, e.isRateLimited()
                    ? new ChatEvents.Failure(503, "The AI provider is rate limiting requests. Please try again shortly.")
                    : new ChatEvents.Failure(502, "The AI provider failed to process the request"));
        } catch (RuntimeException e) {
            log.error("Unexpected error while streaming", e);
            fail(sink, emitter, new ChatEvents.Failure(500, "An unexpected error occurred"));
        }
    }

    /** Once the stream has started, HTTP status codes can no longer change, so failures become an event. */
    private static void fail(SseChatEventSink sink, SseEmitter emitter, ChatEvents.Failure failure) {
        try {
            sink.failure(failure);
            emitter.complete();
        } catch (ClientDisconnectedException ignored) {
            // nobody left to tell
        }
    }
}