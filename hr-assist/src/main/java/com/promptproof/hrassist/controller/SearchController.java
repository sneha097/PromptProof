package com.promptproof.hrassist.controller;

import com.promptproof.hrassist.dto.RetrievedChunk;
import com.promptproof.hrassist.service.RetrievalService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/search")
public class SearchController {

    private final RetrievalService retrievalService;

    public SearchController(RetrievalService retrievalService) {
        this.retrievalService = retrievalService;
    }

    @GetMapping
    public List<RetrievedChunk> search(
            @RequestParam("q") @NotBlank @Size(max = 1000) String question,
            @RequestParam(name = "limit", defaultValue = "4") @Min(1) @Max(10) int limit) {
        return retrievalService.search(question, limit);
    }
}