package com.promptproof.backend.judge;

import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Decides whether the judge's verdict may decide PASSED/FAILED.
 * Trust belongs to an exact (model, prompt version) pair: change either and the judge is advisory again.
 */
@Component
public class JudgeTrust {

    private final JudgeProperties judge;
    private final JudgeTrustProperties trust;
    private final JudgeCalibrationRepository repository;

    public JudgeTrust(JudgeProperties judge, JudgeTrustProperties trust, JudgeCalibrationRepository repository) {
        this.judge = judge;
        this.trust = trust;
        this.repository = repository;
    }

    public boolean isDecisive() {
        return trust.decisive()
                && judge.isConfigured()
                && latestForCurrentJudge().map(JudgeCalibration::isTrusted).orElse(false);
    }

    public Optional<JudgeCalibration> latestForCurrentJudge() {
        return repository.findFirstByJudgeModelAndPromptVersionOrderByCreatedAtDesc(judge.model(), JudgePrompt.VERSION);
    }
}