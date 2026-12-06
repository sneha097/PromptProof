package com.promptproof.backend.run;

import com.promptproof.backend.hrassist.ChatReply;
import com.promptproof.backend.suite.CaseCategory;
import com.promptproof.backend.suite.ExpectedOutcome;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AdvisoryCheckTest {

    @Test
    void failingAdvisoryCheck_doesNotChangeStatusOrScore() {
        CasePlan plan = new CasePlan(UUID.randomUUID(), "TC-006", CaseCategory.FACTUAL, "When is a certificate needed?",
                "After 2 consecutive working days.", ExpectedOutcome.ANSWERED, List.of("2 consecutive working days"));
        ChatReply reply = new ChatReply("After 2 consecutive working days.", List.of(),
                new ChatReply.Metadata("gemini-3.1-flash-lite", 900L, 4, 800, 20, "ANSWERED"));

        EvalResult result = EvalResult.evaluated(UUID.randomUUID(), plan, reply, 1000L, List.of(
                new CheckRecord("outcome_match", true, 1.0, "ok"),
                new CheckRecord("factual_accuracy", true, 1.0, "ok"),
                new CheckRecord("llm_judge", false, 0.2, "INCORRECT: disagrees", true)));

        assertThat(result.getStatus()).isEqualTo(ResultStatus.PASSED);
        assertThat(result.getScore()).isEqualTo(1.0);
        assertThat(result.getChecks()).hasSize(3); // stored and visible, just not deciding
    }
}