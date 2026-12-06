package com.promptproof.backend.judge;

import com.promptproof.backend.judge.CalibrationDtos.CalibrationRequest;
import com.promptproof.backend.judge.CalibrationDtos.CalibrationResponse;
import com.promptproof.backend.judge.CalibrationDtos.JudgeStatusResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/judge")
public class JudgeController {

    private final CalibrationService calibrationService;

    public JudgeController(CalibrationService calibrationService) {
        this.calibrationService = calibrationService;
    }

    @GetMapping("/status")
    public JudgeStatusResponse status() {
        return calibrationService.status();
    }

    @PostMapping("/calibrations")
    public ResponseEntity<CalibrationResponse> calibrate(@Valid @RequestBody CalibrationRequest request) {
        CalibrationResponse created = calibrationService.calibrate(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/calibrations")
    public List<CalibrationResponse> list() {
        return calibrationService.list();
    }

    @GetMapping("/calibrations/{id}")
    public CalibrationResponse get(@PathVariable UUID id) {
        return calibrationService.get(id);
    }
}