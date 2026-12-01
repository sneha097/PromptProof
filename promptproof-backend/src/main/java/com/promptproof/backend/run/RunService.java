package com.promptproof.backend.run;

import com.promptproof.backend.hrassist.HrAssistProperties;
import com.promptproof.backend.run.RunDtos.ResultResponse;
import com.promptproof.backend.run.RunDtos.RunRequest;
import com.promptproof.backend.run.RunDtos.RunResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class RunService {

    private final RunStore runStore;
    private final RunExecutor runExecutor;
    private final TaskExecutor taskExecutor;
    private final HrAssistProperties hrAssistProperties;

    public RunService(RunStore runStore, RunExecutor runExecutor,
                      @Qualifier("runTaskExecutor") TaskExecutor taskExecutor,
                      HrAssistProperties hrAssistProperties) {
        this.runStore = runStore;
        this.runExecutor = runExecutor;
        this.taskExecutor = taskExecutor;
        this.hrAssistProperties = hrAssistProperties;
    }

    public RunResponse startRun(RunRequest request) {
        String label = request.label() == null || request.label().isBlank() ? null : request.label().strip();
        // createRun commits before the worker is handed the id, so the worker always finds the run.
        UUID runId = runStore.createRun(request.suiteId(), label, hrAssistProperties.baseUrl());
        try {
            taskExecutor.execute(() -> runExecutor.execute(runId));
        } catch (TaskRejectedException e) {
            runStore.failRun(runId, "Rejected: the run queue is full");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Too many runs are queued. Try again later.");
        }
        return runStore.getRun(runId);
    }

    public RunResponse getRun(UUID runId) {
        return runStore.getRun(runId);
    }

    public List<RunResponse> listRuns(UUID suiteId) {
        return runStore.listRuns(suiteId);
    }

    public List<ResultResponse> getResults(UUID runId) {
        return runStore.getResults(runId);
    }
}