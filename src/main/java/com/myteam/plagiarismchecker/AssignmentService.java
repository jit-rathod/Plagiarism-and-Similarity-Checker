package com.myteam.plagiarismchecker;

import com.myteam.plagiarismchecker.AssignmentViews.AssignmentRow;
import com.myteam.plagiarismchecker.AssignmentViews.DiffPage;
import com.myteam.plagiarismchecker.AssignmentViews.FlaggedPair;
import com.myteam.plagiarismchecker.AssignmentViews.HeatCell;
import com.myteam.plagiarismchecker.AssignmentViews.Member;
import com.myteam.plagiarismchecker.AssignmentViews.Results;
import com.myteam.plagiarismchecker.AssignmentViews.RosterRow;
import com.myteam.plagiarismchecker.AssignmentViews.StudentDetail;
import com.myteam.plagiarismchecker.AssignmentViews.StudentRow;
import com.myteam.plagiarismchecker.AssignmentViews.TeacherDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * All the assignment rules in one place: who may do what, when submissions are
 * accepted, and how the class-wide comparison is run. Scoring itself is delegated
 * to the existing SimilarityChecker, so no similarity logic is duplicated here.
 *
 * Methods take a username (not an entity) and load everything inside their own
 * transaction, so lazy relations are always safe to read.
 */
@Service
public class AssignmentService 
{
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O/1/I
    private static final int CODE_LENGTH = 6;

    private final SecureRandom random = new SecureRandom();

    private final AppUserRepository users;
    private final AssignmentRepository assignments;
    private final AssignmentSubmissionRepository submissions;
    private final AssignmentPairRepository pairs;
    private final SimilarityChecker similarityChecker;
    private final DiffService diffService;

    public AssignmentService(AppUserRepository users, AssignmentRepository assignments,
                             AssignmentSubmissionRepository submissions, AssignmentPairRepository pairs,
                             SimilarityChecker similarityChecker, DiffService diffService) {
        this.users = users;
        this.assignments = assignments;
        this.submissions = submissions;
        this.pairs = pairs;
        this.similarityChecker = similarityChecker;
        this.diffService = diffService;
    }

    // =====================================================================
    // TEACHER: manage assignments
    // =====================================================================

    @Transactional
    public Long createAssignment(String teacherUsername, String title, String description, LocalDateTime dueDate, int thresholdPercent) 
    {
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.isEmpty()) throw new AssignmentException("Please enter a title.");
        if (cleanTitle.length() > 150) throw new AssignmentException("The title can be at most 150 characters.");
        if (dueDate == null) throw new AssignmentException("Please choose a due date.");
        if (!dueDate.isAfter(LocalDateTime.now())) throw new AssignmentException("The due date must be in the future.");
        if (thresholdPercent < 1 || thresholdPercent > 100) throw new AssignmentException("The threshold must be between 1 and 100.");

        String cleanDescription = description == null ? "" : description.trim();
        if (cleanDescription.length() > 2000) throw new AssignmentException("The description can be at most 2000 characters.");

        AppUser teacher = users.findByUsername(teacherUsername)
                .orElseThrow(() -> new AssignmentException("Account not found."));

        Assignment assignment = new Assignment(teacher, cleanTitle, cleanDescription, dueDate,
                thresholdPercent, newJoinCode());
        return assignments.save(assignment).getId();
    }

    @Transactional(readOnly = true)
    public List<AssignmentRow> teacherAssignments(String teacherUsername) {
        LocalDateTime now = LocalDateTime.now();
        List<AssignmentRow> rows = new ArrayList<>();
        for (Assignment a : assignments.findByTeacher_UsernameOrderByCreatedAtDesc(teacherUsername)) 
        {
            rows.add(new AssignmentRow(a.getId(), a.getTitle(), a.getDueDate().format(DATE_FORMAT),
                    statusLabel(a, now), a.isAcceptingSubmissions(now),
                    a.getStudents().size(), (int) submissions.countByAssignment(a),
                    a.getLastAnalysisAt() != null, a.getJoinCode()));
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public Optional<TeacherDetail> teacherDetail(String teacherUsername, Long id) 
    {
        return assignments.findByIdAndTeacher_Username(id, teacherUsername).map(a -> {
            LocalDateTime now = LocalDateTime.now();
            List<AssignmentSubmission> subs = submissions.findByAssignmentOrderBySubmittedAtAsc(a);

            Map<Long, AssignmentSubmission> byStudent = new HashMap<>();
            for (AssignmentSubmission s : subs) byStudent.put(s.getStudent().getId(), s);

            List<RosterRow> roster = new ArrayList<>();
            for (AppUser student : a.getStudents()) 
            {
                AssignmentSubmission s = byStudent.get(student.getId());
                roster.add(new RosterRow(student.getUsername(), student.getEmail(), s != null,
                        s == null ? "" : s.getSubmittedAt().format(DATE_FORMAT),
                        s == null ? "" : s.getSource()));
            }
            roster.sort((x, y) -> x.username().compareToIgnoreCase(y.username()));

            LocalDateTime analysedAt = a.getLastAnalysisAt();
            return new TeacherDetail(a.getId(), a.getTitle(), a.getDescription(),
                    a.getDueDate().format(DATE_FORMAT), statusLabel(a, now),
                    a.isAcceptingSubmissions(now), a.getStatus() == Assignment.Status.CLOSED,
                    a.getJoinCode(), a.getThresholdPercent(), a.getStudents().size(), subs.size(), roster,
                    analysedAt != null, analysedAt == null ? "" : analysedAt.format(DATE_FORMAT),
                    staleCount(subs, analysedAt), subs.size() >= 2);
        });
    }

    @Transactional
    public void toggleStatus(String teacherUsername, Long id) {
        findOwned(teacherUsername, id).toggleStatus();
    }

    @Transactional
    public void deleteAssignment(String teacherUsername, Long id) {
        Assignment a = findOwned(teacherUsername, id);
        // children first, so no foreign key is ever violated
        pairs.deleteAllForAssignment(a);
        submissions.deleteAllForAssignment(a);
        assignments.delete(a);
    }

    // =====================================================================
    // TEACHER: class-wide analysis, heatmap, diff
    // =====================================================================

    /** Compares every pair of submissions and saves the result, replacing any earlier run. */
    @Transactional
    public int runAnalysis(String teacherUsername, Long id) {
        Assignment a = findOwned(teacherUsername, id);

        List<AssignmentSubmission> subs = submissions.findByAssignmentOrderBySubmittedAtAsc(a);
        if (subs.size() < 2) {
            throw new AssignmentException("At least 2 submissions are needed to run the analysis.");
        }

        pairs.deleteAllForAssignment(a);

        double threshold = a.getThresholdPercent() / 100.0;
        List<AssignmentPair> created = new ArrayList<>();
        for (int i = 0; i < subs.size(); i++) {
            for (int j = i + 1; j < subs.size(); j++) {
                SimilarityChecker.SimilarityResult r =
                        similarityChecker.compare(subs.get(i).getContent(), subs.get(j).getContent());
                created.add(new AssignmentPair(a, subs.get(i), subs.get(j),
                        r.overallScore(), r.overallScore() >= threshold));
            }
        }
        pairs.saveAll(created);
        a.markAnalysed(LocalDateTime.now());
        return created.size();
    }

    @Transactional(readOnly = true)
    public Optional<Results> results(String teacherUsername, Long id) {
        return assignments.findByIdAndTeacher_Username(id, teacherUsername).map(a -> {
            List<AssignmentSubmission> subs = submissions.findByAssignmentOrderBySubmittedAtAsc(a);
            LocalDateTime analysedAt = a.getLastAnalysisAt();

            if (analysedAt == null) {
                return new Results(a.getId(), a.getTitle(), a.getThresholdPercent(), false, "",
                        0, List.of(), List.of(), List.of());
            }

            Map<String, AssignmentPair> byPair = new HashMap<>();
            List<AssignmentPair> allPairs = pairs.findByAssignment(a);
            for (AssignmentPair p : allPairs) {
                byPair.put(pairKey(p.getSubmissionA().getId(), p.getSubmissionB().getId()), p);
            }

            List<Member> members = new ArrayList<>();
            for (AssignmentSubmission s : subs) {
                members.add(new Member(s.getId(), s.getStudent().getUsername(), wordCount(s.getContent())));
            }

            List<List<HeatCell>> rows = new ArrayList<>();
            for (AssignmentSubmission rowSub : subs) {
                List<HeatCell> cells = new ArrayList<>();
                for (AssignmentSubmission colSub : subs) {
                    if (rowSub.getId().equals(colSub.getId())) {
                        cells.add(new HeatCell(true, true, rowSub.getId(), colSub.getId(), 100.0,
                                false, "#e5e7eb", "#6b7280"));
                        continue;
                    }
                    AssignmentPair p = byPair.get(pairKey(rowSub.getId(), colSub.getId()));
                    if (p == null) {
                        // submitted after the last analysis, so not compared yet
                        cells.add(new HeatCell(false, false, rowSub.getId(), colSub.getId(), 0.0,
                                false, "#f1f5f9", "#94a3b8"));
                        continue;
                    }
                    double pct = percent(p.getScore());
                    cells.add(new HeatCell(false, true, rowSub.getId(), colSub.getId(), pct,
                            p.isFlagged(), heatColor(pct), pct >= 60 ? "#ffffff" : "#1f2937"));
                }
                rows.add(cells);
            }

            List<FlaggedPair> flagged = new ArrayList<>();
            for (AssignmentPair p : allPairs) {
                if (p.isFlagged()) {
                    flagged.add(new FlaggedPair(p.getSubmissionA().getId(), p.getSubmissionB().getId(),
                            p.getSubmissionA().getStudent().getUsername(),
                            p.getSubmissionB().getStudent().getUsername(), percent(p.getScore())));
                }
            }
            flagged.sort((x, y) -> Double.compare(y.percent(), x.percent()));

            return new Results(a.getId(), a.getTitle(), a.getThresholdPercent(), true,
                    analysedAt.format(DATE_FORMAT), staleCount(subs, analysedAt), members, rows, flagged);
        });
    }

    @Transactional(readOnly = true)
    public Optional<DiffPage> diff(String teacherUsername, Long id, Long submissionAId, Long submissionBId) 
    {
        Optional<Assignment> found = assignments.findByIdAndTeacher_Username(id, teacherUsername);
        if (found.isEmpty()) return Optional.empty();
        Assignment a = found.get();

        AssignmentSubmission subA = null;
        AssignmentSubmission subB = null;
        for (AssignmentSubmission s : submissions.findByAssignmentOrderBySubmittedAtAsc(a)) 
        {
            if (s.getId().equals(submissionAId)) subA = s;
            if (s.getId().equals(submissionBId)) subB = s;
        }
        if (subA == null || subB == null || subA.getId().equals(subB.getId())) return Optional.empty();

        // Score and flag are read live from the two texts, so the page is always consistent with them
        SimilarityChecker.SimilarityResult r = similarityChecker.compare(subA.getContent(), subB.getContent());
        boolean flagged = r.overallScore() >= a.getThresholdPercent() / 100.0;

        return Optional.of(new DiffPage(a.getId(), a.getTitle(),
                subA.getStudent().getUsername(), subB.getStudent().getUsername(),
                percent(r.overallScore()), flagged,
                diffService.compare(subA.getContent(), subB.getContent())));
    }

    // =====================================================================
    // STUDENT: join and submit
    // =====================================================================

    /** Adds the student to the assignment with that join code. Returns the assignment id. */
    @Transactional
    public Long join(String studentUsername, String rawCode) 
    {
        String code = rawCode == null ? "" : rawCode.toUpperCase().replaceAll("[^A-Z0-9]", "");
        if (code.isEmpty()) throw new AssignmentException("Please enter a join code.");

        Assignment a = assignments.findByJoinCode(code)
                .orElseThrow(() -> new AssignmentException("No assignment found for that code. Check it and try again."));

        AppUser student = users.findByUsername(studentUsername)
                .orElseThrow(() -> new AssignmentException("Account not found."));

        a.getStudents().add(student);
        return a.getId();
    }

    @Transactional(readOnly = true)
    public List<StudentRow> studentAssignments(String studentUsername) 
    {
        LocalDateTime now = LocalDateTime.now();
        List<StudentRow> rows = new ArrayList<>();
        for (Assignment a : assignments.findJoinedBy(studentUsername)) 
        {
            Optional<AssignmentSubmission> mine = submissions.findByAssignmentAndStudent_Username(a, studentUsername);
            rows.add(new StudentRow(a.getId(), a.getTitle(), a.getTeacher().getUsername(),
                    a.getDueDate().format(DATE_FORMAT), statusLabel(a, now), a.isAcceptingSubmissions(now),
                    mine.isPresent(), mine.map(s -> s.getSubmittedAt().format(DATE_FORMAT)).orElse("")));
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public Optional<StudentDetail> studentDetail(String studentUsername, Long id) 
    {
        if (!assignments.isEnrolled(id, studentUsername)) return Optional.empty();
        return assignments.findById(id).map(a -> {
            LocalDateTime now = LocalDateTime.now();
            Optional<AssignmentSubmission> mine = submissions.findByAssignmentAndStudent_Username(a, studentUsername);
            return new StudentDetail(a.getId(), a.getTitle(), a.getDescription(), a.getTeacher().getUsername(),
                    a.getDueDate().format(DATE_FORMAT), statusLabel(a, now), a.isAcceptingSubmissions(now),
                    mine.isPresent(),
                    mine.map(s -> s.getSubmittedAt().format(DATE_FORMAT)).orElse(""),
                    mine.map(AssignmentSubmission::getSource).orElse(""),
                    mine.map(AssignmentSubmission::getContent).orElse(""));
        });
    }

    /** Saves the student's work, replacing an earlier submission if there is one. */
    @Transactional
    public void submit(String studentUsername, Long id, String source, String content) 
    {
        if (!assignments.isEnrolled(id, studentUsername)) 
        {
            throw new AssignmentException("You have not joined this assignment.");
        }
        Assignment a = assignments.findById(id)
                .orElseThrow(() -> new AssignmentException("Assignment not found."));

        if (!a.isAcceptingSubmissions(LocalDateTime.now())) 
        {
            throw new AssignmentException("This assignment is no longer accepting submissions.");
        }
        if (content == null || content.isBlank()) 
        {
            throw new AssignmentException("Nothing to submit: paste some text or upload a PDF with readable text.");
        }

        Optional<AssignmentSubmission> existing = submissions.findByAssignmentAndStudent_Username(a, studentUsername);
        if (existing.isPresent()) 
        {
            existing.get().replaceWith(source, content);
        } 
        else 
        {
            AppUser student = users.findByUsername(studentUsername)
                    .orElseThrow(() -> new AssignmentException("Account not found."));
            submissions.save(new AssignmentSubmission(a, student, source, content));
        }
    }

    // =====================================================================
    // helpers
    // =====================================================================

    private Assignment findOwned(String teacherUsername, Long id) 
    {
        return assignments.findByIdAndTeacher_Username(id, teacherUsername)
                .orElseThrow(() -> new AssignmentException("Assignment not found."));
    }

    private String newJoinCode() 
    {
        String code;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < CODE_LENGTH; i++) 
            {
                sb.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            code = sb.toString();
        } while (assignments.existsByJoinCode(code));
        return code;
    }

    private String statusLabel(Assignment a, LocalDateTime now) 
    {
        if (a.getStatus() == Assignment.Status.CLOSED) return "Closed";
        return now.isBefore(a.getDueDate()) ? "Open" : "Past due";
    }

    /** Submissions made or changed after the last analysis, so the results are out of date. */
    private int staleCount(List<AssignmentSubmission> subs, LocalDateTime analysedAt) 
    {
        if (analysedAt == null) return 0;
        int count = 0;
        for (AssignmentSubmission s : subs) 
        {
            if (s.getSubmittedAt().isAfter(analysedAt)) count++;
        }
        return count;
    }

    private String pairKey(Long x, Long y) 
    {
        return x < y ? x + ":" + y : y + ":" + x;
    }

    private double percent(double fraction) 
    {
        return Math.round(fraction * 1000) / 10.0;
    }

    private int wordCount(String text) 
    {
        if (text == null || text.isBlank()) return 0;
        return text.trim().split("\\s+").length;
    }

    /** Green (low) to red (high); lightness drops as the score rises so high scores stand out. */
    static String heatColor(double percent) 
    {
        double p = Math.max(0, Math.min(100, percent));
        int hue = (int) Math.round(120 - 1.2 * p);
        int lightness = (int) Math.round(90 - 0.42 * p);
        return "hsl(" + hue + ", 70%, " + lightness + "%)";
    }
}
