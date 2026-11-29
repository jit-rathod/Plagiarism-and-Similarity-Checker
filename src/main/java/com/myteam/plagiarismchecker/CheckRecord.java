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
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * One finished check, saved to the history of the user who ran it.
 *
 * A similarity check stores both texts; an AI check stores one. For each text we
 * also keep where it came from ("PDF: report.pdf" or "Pasted text"), because the
 * history shows whether a check used a PDF or typed text.
 */
@Entity
@Table(name = "check_record")
public class CheckRecord 
{
    public enum CheckType { SIMILARITY, AI }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private AppUser owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CheckType checkType;

    @Column(nullable = false, length = 255)
    private String sourceA;

    // Only used by similarity checks (the second submission)
    @Column(length = 255)
    private String sourceB;

    @Lob
    @Column(nullable = false)
    private String textA;

    @Lob
    private String textB;

    // Overall similarity, or AI likelihood, as a fraction (0.0 - 1.0)
    @Column(nullable = false)
    private double score;

    @Column(nullable = false)
    private boolean flagged;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected CheckRecord() 
    {
        // required by JPA
    }

    public static CheckRecord similarity(AppUser owner, String sourceA, String sourceB,
                                         String textA, String textB, double score, boolean flagged) 
    {
        CheckRecord r = new CheckRecord();
        r.owner = owner;
        r.checkType = CheckType.SIMILARITY;
        r.sourceA = sourceA;
        r.sourceB = sourceB;
        r.textA = textA;
        r.textB = textB;
        r.score = score;
        r.flagged = flagged;
        return r;
    }

    public static CheckRecord ai(AppUser owner, String source, String text, double score, boolean flagged) 
    {
        CheckRecord r = new CheckRecord();
        r.owner = owner;
        r.checkType = CheckType.AI;
        r.sourceA = source;
        r.textA = text;
        r.score = score;
        r.flagged = flagged;
        return r;
    }

    public Long getId() { return id; }
    public AppUser getOwner() { return owner; }
    public CheckType getCheckType() { return checkType; }
    public String getSourceA() { return sourceA; }
    public String getSourceB() { return sourceB; }
    public String getTextA() { return textA; }
    public String getTextB() { return textB; }
    public double getScore() { return score; }
    public boolean isFlagged() { return flagged; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
