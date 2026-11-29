package com.myteam.plagiarismchecker;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * An assignment created by a teacher. Students join it with the join code and then
 * submit their work to it. The teacher runs one class-wide similarity analysis over
 * all submissions.
 */
@Entity
@Table(name = "assignment")
public class Assignment {

    public enum Status { OPEN, CLOSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id")
    private AppUser teacher;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private LocalDateTime dueDate;

    // Short code the teacher shares in class; students type it to join
    @Column(nullable = false, unique = true, length = 12)
    private String joinCode;

    // Pairs scoring at or above this percentage are flagged for review
    @Column(nullable = false)
    private int thresholdPercent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.OPEN;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // null until the teacher runs the analysis for the first time
    private LocalDateTime lastAnalysisAt;

    @ManyToMany
    @JoinTable(name = "assignment_student",
            joinColumns = @JoinColumn(name = "assignment_id"),
            inverseJoinColumns = @JoinColumn(name = "student_id"))
    private Set<AppUser> students = new HashSet<>();

    protected Assignment() {
        // required by JPA
    }

    public Assignment(AppUser teacher, String title, String description,
                      LocalDateTime dueDate, int thresholdPercent, String joinCode) {
        this.teacher = teacher;
        this.title = title;
        this.description = description;
        this.dueDate = dueDate;
        this.thresholdPercent = thresholdPercent;
        this.joinCode = joinCode;
    }

    /** Students can submit only while the assignment is open and the due date has not passed. */
    public boolean isAcceptingSubmissions(LocalDateTime now) {
        return status == Status.OPEN && now.isBefore(dueDate);
    }

    public void toggleStatus() {
        status = (status == Status.OPEN) ? Status.CLOSED : Status.OPEN;
    }

    public void markAnalysed(LocalDateTime when) {
        this.lastAnalysisAt = when;
    }

    public Long getId() { return id; }
    public AppUser getTeacher() { return teacher; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public LocalDateTime getDueDate() { return dueDate; }
    public String getJoinCode() { return joinCode; }
    public int getThresholdPercent() { return thresholdPercent; }
    public Status getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getLastAnalysisAt() { return lastAnalysisAt; }
    public Set<AppUser> getStudents() { return students; }
}
