package com.promptproof.backend.run;

import com.promptproof.backend.evaluation.EvaluationService;
import com.promptproof.backend.evaluation.Evaluator;
import com.promptproof.backend.hrassist.ChatReply;
import com.promptproof.backend.hrassist.HrAssistClient;
import com.promptproof.backend.hrassist.HrAssistException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Executes one run on the worker thread: ask, evaluate, store, for each case. No transaction spans an HTTP call.
 * Stops early when HR Assist keeps failing, instead of spending minutes collecting identical errors.
 */
@Component
public class RunExecutor {

    private static final Logger log = LoggerFactory.getLogger(RunExecutor.class);

    /** After this many ERROR results in a row, the target is treated as unavailable and the run stops. */
    static final int MAX_CONSECUTIVE_ERRORS = 3;

    private final RunStore runStore;
    private final HrAssistClient hrAssistClient;
    private final EvaluationService evaluationService;
    private final RunProperties properties;

    public RunExecutor(RunStore runStore, HrAssistClient hrAssistClient,
                       EvaluationService evaluationService, RunProperties properties) {
        this.runStore = runStore;
        this.hrAssistClient = hrAssistClient;
        this.evaluationService = evaluationService;
        this.properties = properties;
    }

    public void execute(UUID runId) {
        try {
            List<CasePlan> plan = runStore.startRun(runId);
            log.info("Run {} started with {} cases", runId, plan.size());

            int consecutiveErrors = 0;
            for (int i = 0; i < plan.size(); i++) {
                if (i > 0) {
                    pause();
                }
                EvalResult result = runCase(runId, plan.get(i));
                runStore.saveResult(runId, result);

                // Any answered case (passed or failed) proves the target is reachable, so the counter resets.
                consecutiveErrors = result.getStatus() == ResultStatus.ERROR ? consecutiveErrors + 1 : 0;
                if (consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
                    String message = "Stopped early after " + consecutiveErrors
                            + " consecutive errors: HR Assist or its AI provider looks unavailable. Last error: "
                            + result.getErrorMessage();
                    log.warn("Run {} {}", runId, message);
                    runStore.failRun(runId, message);
                    return;
                }
            }

            runStore.completeRun(runId);
            log.info("Run {} completed", runId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            runStore.failRun(runId, "Run was interrupted because the service is shutting down");
        } catch (Exception e) {
            log.error("Run {} failed", runId, e);
            runStore.failRun(runId, "Run failed: " + e.getMessage());
        }
    }

    private EvalResult runCase(UUID runId, CasePlan plan) {
        long started = System.nanoTime();
        try {
            ChatReply reply = hrAssistClient.ask(plan.question());
            long latencyMs = elapsedMs(started);
            Evaluator.Input input = new Evaluator.Input(plan.question(), plan.expectedAnswer(), plan.expectedOutcome(),
                    plan.expectedFacts(), reply.outcome(), reply.answer());
            List<CheckRecord> checks = evaluationService.evaluate(input).stream()
                    .map(check -> new CheckRecord(check.evaluator(), check.passed(), check.score(), check.reason(),
                            check.advisory()))
                    .toList();
            return EvalResult.evaluated(runId, plan, reply, latencyMs, checks);
        } catch (HrAssistException e) {
            log.warn("Case {} could not be executed: {}", plan.caseKey(), e.getMessage());
            return EvalResult.error(runId, plan, elapsedMs(started), e.getMessage());
        }
    }

    private void pause() throws InterruptedException {
        long millis = properties.delayBetweenCases().toMillis();
        if (millis > 0) {
            Thread.sleep(millis);
        }
    }

    private static long elapsedMs(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000;
    }
}