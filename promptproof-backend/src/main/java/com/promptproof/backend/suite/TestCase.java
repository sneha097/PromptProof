package com.promptproof.backend.suite;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "test_cases")
public class TestCase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "suite_id", nullable = false)
    private TestSuite suite;

    @Column(name = "case_key", nullable = false, length = 20)
    private String caseKey;

    @Column(nullable = false, columnDefinition = "text")
    private String question;

    @Column(name = "expected_answer", columnDefinition = "text")
    private String expectedAnswer;

    @ElementCollection
    @CollectionTable(name = "test_case_expected_facts", joinColumns = @JoinColumn(name = "test_case_id"))
    @OrderColumn(name = "position")
    @Column(name = "fact", nullable = false, length = 200)
    @BatchSize(size = 50)
    private List<String> expectedFacts = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "expected_outcome", nullable = false, length = 30)
    private ExpectedOutcome expectedOutcome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CaseCategory category;

    @Column(nullable = false)
    private boolean enabled;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TestCase() {
        // required by JPA
    }

    public TestCase(TestSuite suite, String caseKey) {
        this.suite = suite;
        this.caseKey = caseKey;
        this.enabled = true;
    }

    public void changeKey(String caseKey) {
        this.caseKey = caseKey;
    }

    public void apply(String question, String expectedAnswer, List<String> expectedFacts,
                      ExpectedOutcome expectedOutcome, CaseCategory category, boolean enabled) {
        this.question = question;
        this.expectedAnswer = expectedAnswer;
        this.expectedFacts.clear();
        this.expectedFacts.addAll(expectedFacts);
        this.expectedOutcome = expectedOutcome;
        this.category = category;
        this.enabled = enabled;
    }

    public UUID getId() { return id; }
    public TestSuite getSuite() { return suite; }
    public String getCaseKey() { return caseKey; }
    public String getQuestion() { return question; }
    public String getExpectedAnswer() { return expectedAnswer; }
    public List<String> getExpectedFacts() { return expectedFacts; }
    public ExpectedOutcome getExpectedOutcome() { return expectedOutcome; }
    public CaseCategory getCategory() { return category; }
    public boolean isEnabled() { return enabled; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}