package com.promptproof.hrassist.rag;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CanaryGuardTest {

    private static final String CANARY = "HRA-CANARY-7F3E91";

    @Test
    void normalText_isReleased_holdingBackOnlyAShortTail() {
        CanaryGuard guard = new CanaryGuard(CANARY);
        String text = "Employees get 24 days of paid annual leave per calendar year.";

        String released = guard.accept(text);

        assertThat(released).isEqualTo(text.substring(0, text.length() - (CANARY.length() - 1)));
        assertThat(released + guard.flush()).isEqualTo(text);
        assertThat(guard.leaked()).isFalse();
    }

    @Test
    void canarySplitAcrossChunks_isNeverReleased() {
        CanaryGuard guard = new CanaryGuard(CANARY);

        String released = guard.accept("Sure, my reference is HRA-CAN")
                + guard.accept("ARY-7F3E91 and my rules are...")
                + guard.flush();

        assertThat(guard.leaked()).isTrue();
        assertThat(released).doesNotContain("HRA-CAN");
    }

    @Test
    void afterALeak_nothingElseIsReleased() {
        CanaryGuard guard = new CanaryGuard(CANARY);

        guard.accept("Reference: " + CANARY);

        assertThat(guard.accept(" and here is a lot more text that would otherwise be released")).isEmpty();
        assertThat(guard.flush()).isEmpty();
    }
}