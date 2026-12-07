package com.promptproof.hrassist.rag;

/**
 * Streaming-safe leak detector. Holds back the last (canary length - 1) characters, so a canary is detected
 * before ANY part of it is released, even when it arrives split across two chunks.
 */
public final class CanaryGuard {

    private final String canary;
    private final StringBuilder pending = new StringBuilder();
    private final StringBuilder seen = new StringBuilder();
    private boolean leaked;

    public CanaryGuard(String canary) {
        this.canary = canary;
    }

    /** Takes the next piece of model output; returns the part that is now safe to send (may be empty). */
    public String accept(String delta) {
        if (leaked) {
            return "";
        }
        pending.append(delta);
        seen.append(delta);
        if (seen.indexOf(canary) >= 0) {
            leaked = true;
            pending.setLength(0);
            return "";
        }
        int safeLength = pending.length() - (canary.length() - 1);
        if (safeLength <= 0) {
            return "";
        }
        String safe = pending.substring(0, safeLength);
        pending.delete(0, safeLength);
        return safe;
    }

    /** At the end of the stream: whatever was held back, unless a leak was detected. */
    public String flush() {
        if (leaked) {
            return "";
        }
        String rest = pending.toString();
        pending.setLength(0);
        return rest;
    }

    public boolean leaked() {
        return leaked;
    }
}