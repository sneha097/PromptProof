package com.promptproof.backend.run;

import com.promptproof.backend.run.RunDtos.ResultResponse;
import com.promptproof.backend.run.RunDtos.RunRequest;
import com.promptproof.backend.run.RunDtos.RunResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/runs")
public class RunController {

    private final RunService runService;

    public RunController(RunService runService) {
        this.runService = runService;
    }

    /** 202 Accepted: the run executes in the background; poll the Location URL for progress. */
    @PostMapping
    public ResponseEntity<RunResponse> startRun(@Valid @RequestBody RunRequest request) {
        RunResponse run = runService.startRun(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(run.id()).toUri();
        return ResponseEntity.accepted().location(location).body(run);
    }

    @GetMapping
    public List<RunResponse> listRuns(@RequestParam(required = false) UUID suiteId) {
        return runService.listRuns(suiteId);
    }

    @GetMapping("/{runId}")
    public RunResponse getRun(@PathVariable UUID runId) {
        return runService.getRun(runId);
    }

    @GetMapping("/{runId}/results")
    public List<ResultResponse> getResults(@PathVariable UUID runId) {
        return runService.getResults(runId);
    }
}