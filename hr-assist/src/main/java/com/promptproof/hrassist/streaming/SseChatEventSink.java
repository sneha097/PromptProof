package com.promptproof.hrassist.streaming;

import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/** Writes events to the HTTP response as Server-Sent Events. */
final class SseChatEventSink implements ChatEventSink {

    private final SseEmitter emitter;

    SseChatEventSink(SseEmitter emitter) {
        this.emitter = emitter;
    }

    @Override
    public void meta(ChatEvents.Meta meta) {
        send("meta", meta);
    }

    @Override
    public void token(String text) {
        send("token", new ChatEvents.Token(text));
    }

    @Override
    public void done(ChatEvents.Done done) {
        send("done", done);
    }

    @Override
    public void failure(ChatEvents.Failure failure) {
        send("failure", failure);
    }

    private void send(String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            // Writing failed: the browser is gone. Stop generating instead of talking to nobody.
            throw new ClientDisconnectedException(e);
        }
    }
}