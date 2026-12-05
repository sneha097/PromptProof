package com.promptproof.backend.comparison;

import com.promptproof.backend.comparison.ComparisonDtos.ComparisonResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/runs/{runId}/comparison")
public class ComparisonController {

    private final ComparisonService comparisonService;

    public ComparisonController(ComparisonService comparisonService) {
        this.comparisonService = comparisonService;
    }

    /** ?baseline=<runId> is optional; without it, the previous completed run of the same suite is used. */
    @GetMapping
    public ComparisonResponse compare(@PathVariable UUID runId, @RequestParam(required = false) UUID baseline) {
        return comparisonService.compare(runId, baseline);
    }
}