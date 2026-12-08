package com.promptproof.hrassist.web;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Fixed-window rate limiting: N requests per client per minute, plus a global cap per UTC day.
 * In memory and synchronized: right for one instance of a demo; several instances would need a shared store (Redis).
 */
public final class RateLimiter {

    private final int perClientPerMinute;
    private final int globalPerDay;
    private final Supplier<Instant> now;
    private final Map<String, Window> windows = new HashMap<>();
    private long currentDay = -1;
    private int usedToday;

    public RateLimiter(int perClientPerMinute, int globalPerDay, Supplier<Instant> now) {
        this.perClientPerMinute = perClientPerMinute;
        this.globalPerDay = globalPerDay;
        this.now = now;
    }

    public record Decision(boolean allowed, long retryAfterSeconds, String reason) {

        static Decision allow() {
            return new Decision(true, 0, null);
        }
    }

    private record Window(long minute, int count) {}

    public synchronized Decision tryAcquire(String client) {
        long epochSecond = now.get().getEpochSecond();
        long minute = epochSecond / 60;
        long day = epochSecond / 86_400;

        if (day != currentDay) {
            currentDay = day;
            usedToday = 0;
        }
        if (usedToday >= globalPerDay) {
            return new Decision(false, 86_400 - epochSecond % 86_400,
                    "The public demo has reached its daily question limit. Please try again tomorrow.");
        }

        Window window = windows.get(client);
        int used = window == null || window.minute() != minute ? 0 : window.count();
        if (used >= perClientPerMinute) {
            return new Decision(false, 60 - epochSecond % 60,
                    "Too many questions in a short time. Please wait a moment and try again.");
        }

        windows.put(client, new Window(minute, used + 1));
        usedToday++;
        if (windows.size() > 10_000) {
            windows.values().removeIf(w -> w.minute() != minute); // keep memory bounded
        }
        return Decision.allow();
    }
}