package com.promptproof.hrassist.web;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTest {

    private final AtomicReference<Instant> clock = new AtomicReference<>(Instant.parse("2026-12-09T10:00:05Z"));

    @Test
    void eachClientGetsItsOwnPerMinuteAllowance() {
        RateLimiter limiter = new RateLimiter(2, 100, clock::get);

        assertThat(limiter.tryAcquire("1.1.1.1").allowed()).isTrue();
        assertThat(limiter.tryAcquire("1.1.1.1").allowed()).isTrue();
        RateLimiter.Decision third = limiter.tryAcquire("1.1.1.1");

        assertThat(third.allowed()).isFalse();
        assertThat(third.retryAfterSeconds()).isEqualTo(55);
        assertThat(limiter.tryAcquire("2.2.2.2").allowed()).isTrue();
    }

    @Test
    void anewMinuteResetsTheAllowance() {
        RateLimiter limiter = new RateLimiter(1, 100, clock::get);
        limiter.tryAcquire("1.1.1.1");
        assertThat(limiter.tryAcquire("1.1.1.1").allowed()).isFalse();

        clock.set(clock.get().plusSeconds(60));

        assertThat(limiter.tryAcquire("1.1.1.1").allowed()).isTrue();
    }

    @Test
    void theDailyCapProtectsTheQuotaForEveryone() {
        RateLimiter limiter = new RateLimiter(100, 2, clock::get);
        limiter.tryAcquire("1.1.1.1");
        limiter.tryAcquire("2.2.2.2");

        RateLimiter.Decision blocked = limiter.tryAcquire("3.3.3.3");

        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.reason()).contains("daily");
        clock.set(Instant.parse("2026-12-10T00:00:01Z"));
        assertThat(limiter.tryAcquire("3.3.3.3").allowed()).isTrue();
    }
}