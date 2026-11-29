package com.myteam.plagiarismchecker;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * One student's work for one assignment. A student has at most one submission per
 * assignment; submitting again replaces the earlier one.
 */
@Entity
@Table(name = "assignment_submission", uniqueConstraints = @UniqueConstraint(columnNames = {"assignment_id", "student_id"}))
public class AssignmentSubmission 
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private AppUser student;

    // "PDF: report.pdf" or "Pasted text"
    @Column(nullable = false, length = 255)
    private String source;

    @Lob
    @Column(nullable = false)
    private String content;

    @Column(nullable = false)
    private LocalDateTime submittedAt = LocalDateTime.now();

    protected AssignmentSubmission() 
    {
        // required by JPA
    }

    public AssignmentSubmission(Assignment assignment, AppUser student, String source, String content) 
    {
        this.assignment = assignment;
        this.student = student;
        this.source = source;
        this.content = content;
    }

    /** Resubmission: keep the same row, swap in the new work and timestamp. */
    public void replaceWith(String source, String content) 
    {
        this.source = source;
        this.content = content;
        this.submittedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Assignment getAssignment() { return assignment; }
    public AppUser getStudent() { return student; }
    public String getSource() { return source; }
    public String getContent() { return content; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
}

