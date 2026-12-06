package com.promptproof.backend.run;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.run.RunDtos.ResultResponse;
import com.promptproof.backend.run.RunDtos.RunResponse;
import com.promptproof.backend.suite.TestCase;
import com.promptproof.backend.suite.TestCaseRepository;
import com.promptproof.backend.suite.TestSuite;
import com.promptproof.backend.suite.TestSuiteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** All database work for runs, each method one short transaction. Never called while waiting on HR Assist. */
@Service
public class RunStore {

    private final EvalRunRepository runRepository;
    private final EvalResultRepository resultRepository;
    private final TestSuiteRepository suiteRepository;
    private final TestCaseRepository caseRepository;

    public RunStore(EvalRunRepository runRepository, EvalResultRepository resultRepository,
                    TestSuiteRepository suiteRepository, TestCaseRepository caseRepository) {
        this.runRepository = runRepository;
        this.resultRepository = resultRepository;
        this.suiteRepository = suiteRepository;
        this.caseRepository = caseRepository;
    }

    @Transactional
    public UUID createRun(UUID suiteId, String label, String targetUrl) {
        TestSuite suite = suiteRepository.findById(suiteId)
                .orElseThrow(() -> new ApiExceptions.NotFound("Suite", suiteId));
        long enabled = caseRepository.findBySuiteIdOrderByCaseKeyAsc(suiteId).stream()
                .filter(TestCase::isEnabled).count();
        if (enabled == 0) {
            throw new ApiExceptions.BusinessRule("Suite '" + suite.getName() + "' has no enabled test cases to run");
        }
        EvalRun run = new EvalRun(suite.getId(), suite.getName(), suite.getDatasetVersion(), label, targetUrl, (int) enabled);
        return runRepository.saveAndFlush(run).getId();
    }

    /** Marks the run RUNNING and returns an immutable snapshot of its cases. */
    @Transactional
    public List<CasePlan> startRun(UUID runId) {
        EvalRun run = requireRun(runId);
        TestSuite suite = suiteRepository.findById(run.getSuiteId())
                .orElseThrow(() -> new IllegalStateException("Suite was deleted before the run started"));
        if (suite.getDatasetVersion() != run.getDatasetVersion()) {
            throw new IllegalStateException("Suite changed from dataset version " + run.getDatasetVersion()
                    + " to " + suite.getDatasetVersion() + " while the run was queued; start a new run");
        }
        run.start();
        return caseRepository.findBySuiteIdOrderByCaseKeyAsc(suite.getId()).stream()
                .filter(TestCase::isEnabled)
                                .map(c -> new CasePlan(c.getId(), c.getCaseKey(), c.getCategory(), c.getQuestion(),
                        c.getExpectedAnswer(), c.getExpectedOutcome(), List.copyOf(c.getExpectedFacts())))
                .toList();
    }

    @Transactional
    public void saveResult(UUID runId, EvalResult result) {
        EvalRun run = requireRun(runId);
        resultRepository.save(result);
        run.recordResult(result.getStatus());
    }

    @Transactional
    public void completeRun(UUID runId) {
        requireRun(runId).complete();
    }

    @Transactional
    public void failRun(UUID runId, String message) {
        runRepository.findById(runId).ifPresent(run -> {
            if (!run.isFinished()) {
                run.fail(message);
            }
        });
    }

    @Transactional
    public int failInterruptedRuns() {
        List<EvalRun> unfinished = runRepository.findByStatusIn(List.of(RunStatus.QUEUED, RunStatus.RUNNING));
        unfinished.forEach(run -> run.fail("Interrupted: the service restarted before this run finished"));
        return unfinished.size();
    }

    @Transactional(readOnly = true)
    public RunResponse getRun(UUID runId) {
        return RunResponse.from(requireRun(runId));
    }

    @Transactional(readOnly = true)
    public List<RunResponse> listRuns(UUID suiteId) {
        List<EvalRun> runs = suiteId == null
                ? runRepository.findTop50ByOrderByCreatedAtDesc()
                : runRepository.findTop50BySuiteIdOrderByCreatedAtDesc(suiteId);
        return runs.stream().map(RunResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ResultResponse> getResults(UUID runId) {
        requireRun(runId);
        return resultRepository.findByRunIdOrderByCaseKeyAsc(runId).stream().map(ResultResponse::from).toList();
    }

    private EvalRun requireRun(UUID runId) {
        return runRepository.findById(runId).orElseThrow(() -> new ApiExceptions.NotFound("Run", runId));
    }
}