package com.promptproof.backend.suite;

import com.promptproof.backend.suite.SuiteDtos.CaseRequest;
import com.promptproof.backend.suite.SuiteDtos.CaseResponse;
import com.promptproof.backend.suite.SuiteDtos.SuiteRequest;
import com.promptproof.backend.suite.SuiteDtos.SuiteResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/suites")
public class SuiteController {

    private final SuiteService suiteService;

    public SuiteController(SuiteService suiteService) {
        this.suiteService = suiteService;
    }

    @PostMapping
    public ResponseEntity<SuiteResponse> createSuite(@Valid @RequestBody SuiteRequest request) {
        SuiteResponse created = suiteService.createSuite(request);
        return ResponseEntity.created(location("/{id}", created.id())).body(created);
    }

    @GetMapping
    public List<SuiteResponse> listSuites() {
        return suiteService.listSuites();
    }

    @GetMapping("/{suiteId}")
    public SuiteResponse getSuite(@PathVariable UUID suiteId) {
        return suiteService.getSuite(suiteId);
    }

    @DeleteMapping("/{suiteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSuite(@PathVariable UUID suiteId) {
        suiteService.deleteSuite(suiteId);
    }

    @PostMapping("/{suiteId}/cases")
    public ResponseEntity<CaseResponse> addCase(@PathVariable UUID suiteId, @Valid @RequestBody CaseRequest request) {
        CaseResponse created = suiteService.addCase(suiteId, request);
        return ResponseEntity.created(location("/{id}", created.id())).body(created);
    }

    @GetMapping("/{suiteId}/cases")
    public List<CaseResponse> listCases(@PathVariable UUID suiteId) {
        return suiteService.listCases(suiteId);
    }

    @GetMapping("/{suiteId}/cases/{caseId}")
    public CaseResponse getCase(@PathVariable UUID suiteId, @PathVariable UUID caseId) {
        return suiteService.getCase(suiteId, caseId);
    }

    @PutMapping("/{suiteId}/cases/{caseId}")
    public CaseResponse updateCase(@PathVariable UUID suiteId, @PathVariable UUID caseId,
                                   @Valid @RequestBody CaseRequest request) {
        return suiteService.updateCase(suiteId, caseId, request);
    }

    @DeleteMapping("/{suiteId}/cases/{caseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCase(@PathVariable UUID suiteId, @PathVariable UUID caseId) {
        suiteService.deleteCase(suiteId, caseId);
    }

    private static URI location(String path, UUID id) {
        return ServletUriComponentsBuilder.fromCurrentRequest().path(path).buildAndExpand(id).toUri();
    }
}