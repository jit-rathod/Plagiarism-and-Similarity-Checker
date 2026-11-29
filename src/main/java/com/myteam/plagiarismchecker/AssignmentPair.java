package com.myteam.plagiarismchecker;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * The computed similarity between two submissions of the same assignment.
 * Running the analysis again replaces all pairs of that assignment.
 */
@Entity
@Table(name = "assignment_pair")
public class AssignmentPair 
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_a_id")
    private AssignmentSubmission submissionA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_b_id")
    private AssignmentSubmission submissionB;

    // Overall score as a fraction (0.0 - 1.0), the same value SimilarityChecker reports
    @Column(nullable = false)
    private double score;

    @Column(nullable = false)
    private boolean flagged;

    protected AssignmentPair() 
    {
        // required by JPA
    }

    public AssignmentPair(Assignment assignment, AssignmentSubmission submissionA, AssignmentSubmission submissionB, double score, boolean flagged) 
    {
        this.assignment = assignment;
        this.submissionA = submissionA;
        this.submissionB = submissionB;
        this.score = score;
        this.flagged = flagged;
    }

    public Long getId() { return id; }
    public Assignment getAssignment() { return assignment; }
    public AssignmentSubmission getSubmissionA() { return submissionA; }
    public AssignmentSubmission getSubmissionB() { return submissionB; }
    public double getScore() { return score; }
    public boolean isFlagged() { return flagged; }
}
