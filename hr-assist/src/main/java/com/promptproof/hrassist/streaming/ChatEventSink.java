package com.promptproof.hrassist.streaming;

/** Where streaming events go. SSE in production; a recording list in tests. */
public interface ChatEventSink {

    void meta(ChatEvents.Meta meta);

    void token(String text);

    void done(ChatEvents.Done done);

    void failure(ChatEvents.Failure failure);
}