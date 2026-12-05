package com.promptproof.backend.feedback;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FeedbackRepository extends JpaRepository<Feedback, UUID> {

    List<Feedback> findTop100ByOrderByCreatedAtDesc();

    List<Feedback> findTop100ByRatingOrderByCreatedAtDesc(Rating rating);
}