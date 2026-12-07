package com.promptproof.hrassist.streaming;

/** The browser closed the connection (navigated away, pressed Stop). Not an error worth alarming anyone. */
public class ClientDisconnectedException extends RuntimeException {

    public ClientDisconnectedException(Throwable cause) {
        super("The client disconnected", cause);
    }
}