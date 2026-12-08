package com.promptproof.backend.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class DemoGuardFilterTest {

    private final DemoGuardFilter readOnlyDemo = new DemoGuardFilter(true, "s3cret-token");

    private static boolean passedThrough(MockFilterChain chain) {
        return chain.getRequest() != null;
    }

    @Test
    void readingIsAlwaysAllowed() throws Exception {
        MockFilterChain chain = new MockFilterChain();

        readOnlyDemo.doFilter(new MockHttpServletRequest("GET", "/api/v1/runs"), new MockHttpServletResponse(), chain);

        assertThat(passedThrough(chain)).isTrue();
    }

    @Test
    void startingARun_isBlocked_withAProblemDetail() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        readOnlyDemo.doFilter(new MockHttpServletRequest("POST", "/api/v1/runs"), response, chain);

        assertThat(passedThrough(chain)).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getContentAsString()).contains("read-only public demo");
    }

    @Test
    void theAdminTokenUnlocksChanges_aWrongOneDoesNot() throws Exception {
        MockHttpServletRequest admin = new MockHttpServletRequest("POST", "/api/v1/runs");
        admin.addHeader(DemoGuardFilter.ADMIN_HEADER, "s3cret-token");
        MockFilterChain adminChain = new MockFilterChain();
        readOnlyDemo.doFilter(admin, new MockHttpServletResponse(), adminChain);

        MockHttpServletRequest guess = new MockHttpServletRequest("POST", "/api/v1/runs");
        guess.addHeader(DemoGuardFilter.ADMIN_HEADER, "s3cret-tokeX");
        MockFilterChain guessChain = new MockFilterChain();
        readOnlyDemo.doFilter(guess, new MockHttpServletResponse(), guessChain);

        assertThat(passedThrough(adminChain)).isTrue();
        assertThat(passedThrough(guessChain)).isFalse();
    }

    @Test
    void visitorsCanStillLeaveFeedback_andTheGuardIsOffByDefault() throws Exception {
        MockFilterChain feedbackChain = new MockFilterChain();
        readOnlyDemo.doFilter(new MockHttpServletRequest("POST", "/api/v1/feedback"), new MockHttpServletResponse(), feedbackChain);

        MockFilterChain localChain = new MockFilterChain();
        new DemoGuardFilter(false, "").doFilter(new MockHttpServletRequest("POST", "/api/v1/runs"),
                new MockHttpServletResponse(), localChain);

        assertThat(passedThrough(feedbackChain)).isTrue();
        assertThat(passedThrough(localChain)).isTrue();
    }
}