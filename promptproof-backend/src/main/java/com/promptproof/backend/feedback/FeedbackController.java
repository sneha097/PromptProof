package com.promptproof.backend.feedback;

import com.promptproof.backend.feedback.FeedbackDtos.ConvertRequest;
import com.promptproof.backend.feedback.FeedbackDtos.FeedbackRequest;
import com.promptproof.backend.feedback.FeedbackDtos.FeedbackResponse;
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
@RequestMapping("/api/v1/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping
    public ResponseEntity<FeedbackResponse> record(@Valid @RequestBody FeedbackRequest request) {
        FeedbackResponse created = feedbackService.record(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    public List<FeedbackResponse> list(@RequestParam(required = false) Rating rating) {
        return feedbackService.list(rating);
    }

    @GetMapping("/{id}")
    public FeedbackResponse get(@PathVariable UUID id) {
        return feedbackService.get(id);
    }

    /** Review action: becomes a regression test case. */
    @PostMapping("/{id}/convert")
    public FeedbackResponse convert(@PathVariable UUID id, @Valid @RequestBody ConvertRequest request) {
        return feedbackService.convert(id, request);
    }

    /** Review action: no test needed. */
    @PostMapping("/{id}/dismiss")
    public FeedbackResponse dismiss(@PathVariable UUID id) {
        return feedbackService.dismiss(id);
    }
}