package com.promptproof.hrassist.ai;

public class AiProviderException extends RuntimeException {

    private final int statusCode;      // 0 when there was no HTTP response (timeout, network)
    private final boolean retryable;

    public AiProviderException(String message, int statusCode, boolean retryable, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
        this.retryable = retryable;
    }

    public AiProviderException(String message) {
        this(message, 0, false, null);
    }

    public int getStatusCode() {
        return statusCode;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public boolean isRateLimited() {
        return statusCode == 429;
    }
}