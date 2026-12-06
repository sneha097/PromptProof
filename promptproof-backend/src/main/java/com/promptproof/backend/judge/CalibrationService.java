package com.promptproof.backend.judge;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.judge.CalibrationDtos.CalibrationItemRequest;
import com.promptproof.backend.judge.CalibrationDtos.CalibrationRequest;
import com.promptproof.backend.judge.CalibrationDtos.CalibrationResponse;
import com.promptproof.backend.judge.CalibrationDtos.CalibrationSummary;
import com.promptproof.backend.judge.CalibrationDtos.JudgeStatusResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Grades a labelled set with the judge and stores agreement statistics.
 * Runs synchronously (about 2 minutes for 20 items): fine for an occasional admin action.
 * No transaction is held while the judge is called; the result is saved once at the end.
 */
@Service
public class CalibrationService {

    private static final Logger log = LoggerFactory.getLogger(CalibrationService.class);

    /** Same rule as runs: stop wasting quota once the judge has clearly stopped answering. */
    static final int MAX_CONSECUTIVE_ERRORS = 3;

    private final GeminiJudgeClient client;
    private final JudgeProperties judge;
    private final JudgeTrustProperties trust;
    private final JudgeCalibrationRepository repository;
    private final JudgeTrust judgeTrust;

    public CalibrationService(GeminiJudgeClient client, JudgeProperties judge, JudgeTrustProperties trust,
                              JudgeCalibrationRepository repository, JudgeTrust judgeTrust) {
        this.client = client;
        this.judge = judge;
        this.trust = trust;
        this.repository = repository;
        this.judgeTrust = judgeTrust;
    }

    public CalibrationResponse calibrate(CalibrationRequest request) {
        if (!judge.isConfigured()) {
            throw new ApiExceptions.BusinessRule(
                    "The judge is not configured: set GEMINI_API_KEY and promptproof.judge.enabled=true");
        }
        long distinctKeys = request.items().stream().map(CalibrationItemRequest::key).distinct().count();
        if (distinctKeys != request.items().size()) {
            throw new ApiExceptions.BusinessRule("Calibration item keys must be unique");
        }

        List<CalibrationItem> results = new ArrayList<>();
        int consecutiveErrors = 0;
        for (int i = 0; i < request.items().size(); i++) {
            CalibrationItemRequest item = request.items().get(i);
            if (consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
                results.add(ungraded(item, "Skipped after " + MAX_CONSECUTIVE_ERRORS + " consecutive judge errors"));
                continue;
            }
            if (i > 0) {
                pause();
            }
            CalibrationItem graded = grade(item);
            consecutiveErrors = graded.isGraded() ? 0 : consecutiveErrors + 1;
            results.add(graded);
        }

        JudgeCalibration saved = repository.saveAndFlush(
                new JudgeCalibration(judge.model(), JudgePrompt.VERSION, results, trust.minAgreement()));
        log.info("Judge calibration {}: {}/{} graded, pass/fail agreement {}, trusted={}",
                saved.getId(), saved.getGradedItems(), saved.getTotalItems(), saved.getPassFailAgreement(), saved.isTrusted());
        return CalibrationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<CalibrationResponse> list() {
        return repository.findTop20ByOrderByCreatedAtDesc().stream().map(CalibrationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CalibrationResponse get(UUID id) {
        return repository.findById(id)
                .map(CalibrationResponse::from)
                .orElseThrow(() -> new ApiExceptions.NotFound("Calibration", id));
    }

    @Transactional(readOnly = true)
    public JudgeStatusResponse status() {
        CalibrationSummary latest = judgeTrust.latestForCurrentJudge().map(CalibrationSummary::from).orElse(null);
        return new JudgeStatusResponse(judge.isConfigured(), judge.model(), JudgePrompt.VERSION,
                trust.decisive(), judgeTrust.isDecisive(), trust.minAgreement(), latest);
    }

    private CalibrationItem grade(CalibrationItemRequest item) {
        try {
            JudgeVerdict verdict = client.judge(
                    JudgePrompt.build(item.question(), item.referenceAnswer(), item.assistantAnswer()));
            double score = Math.max(0.0, Math.min(1.0, verdict.score()));
            return new CalibrationItem(item.key(), item.question(), item.referenceAnswer(), item.assistantAnswer(),
                    item.humanLabel(), verdict.verdict(), score, verdict.reasoning(), null);
        } catch (JudgeUnavailableException e) {
            log.warn("Calibration item {} not graded: {}", item.key(), e.getMessage());
            return ungraded(item, e.getMessage());
        }
    }

    private static CalibrationItem ungraded(CalibrationItemRequest item, String error) {
        return new CalibrationItem(item.key(), item.question(), item.referenceAnswer(), item.assistantAnswer(),
                item.humanLabel(), null, null, null, error);
    }

    private void pause() {
        long millis = trust.calibrationDelay().toMillis();
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Calibration was interrupted", e);
        }
    }
}