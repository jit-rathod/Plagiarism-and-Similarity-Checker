package com.myteam.plagiarismchecker;

import java.util.List;
/**
 * Plain read-only objects handed to the Thymeleaf templates, so the pages never
 * touch JPA entities (and never trigger lazy loading).
 */
public final class AssignmentViews 
{
    private AssignmentViews() { }

    // ---------- teacher ----------

    /** One line in the teacher's assignment list. */
    public record AssignmentRow(Long id, String title, String dueAt, String statusLabel, boolean accepting, int enrolled, int submitted, boolean analysed, String joinCode) { }

    /** One student in an assignment's roster. */
    public record RosterRow(String username, String email, boolean submitted, String submittedAt, String source) { }

    /** Everything the teacher's assignment page needs. */
    public record TeacherDetail(Long id, String title, String description, String dueAt, String statusLabel, boolean accepting, boolean closedManually, String joinCode, int thresholdPercent, int enrolled, int submitted, List<RosterRow> roster, boolean analysed, String analysedAt, int staleCount, boolean canAnalyse) { }

    // ---------- results ----------

    public record Member(Long id, String label, int wordCount) { }

    /** One cell of the pairwise heatmap. */
    public record HeatCell(boolean diagonal, boolean compared, Long aId, Long bId, double percent, boolean flagged, String background, String textColor) { }

    public record FlaggedPair(Long aId, Long bId, String aLabel, String bLabel, double percent) { }

    public record Results(Long id, String title, int thresholdPercent, boolean analysed, String analysedAt, int staleCount, List<Member> members, List<List<HeatCell>> rows, List<FlaggedPair> flagged) { }

    public record DiffPage(Long assignmentId, String title, String aLabel, String bLabel, double percent, boolean flagged, DiffService.DiffResult diff) { }

    // ---------- student ----------

    public record StudentRow(Long id, String title, String teacher, String dueAt, String statusLabel, boolean accepting, boolean submitted, String submittedAt) { }

    public record StudentDetail(Long id, String title, String description, String teacher, String dueAt, String statusLabel, boolean accepting, boolean submitted, String submittedAt, String source, String content) { }
}
