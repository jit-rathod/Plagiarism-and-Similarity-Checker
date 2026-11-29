package com.myteam.plagiarismchecker;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The History pages. Teachers and normal users use the same pages and each
 * sees only the checks they ran themselves.
 */
@Controller
public class HistoryController 
{

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    /** One line in the history table. */
    public record HistoryRow(Long id, String typeLabel, boolean similarity, String input,
                             String result, boolean flagged, String createdAt) { }

    /** Everything the detail page needs about one saved check. */
    public record HistoryDetail(Long id, boolean similarity, String typeLabel, String createdAt,
                                String sourceA, String sourceB, String textA, String textB, boolean flagged) { }

    private final AppUserRepository users;
    private final CheckRecordRepository records;
    private final SimilarityChecker similarityChecker;

    public HistoryController(AppUserRepository users, CheckRecordRepository records, SimilarityChecker similarityChecker) 
    {
        this.users = users;
        this.records = records;
        this.similarityChecker = similarityChecker;
    }

    @GetMapping("/history")
    public String history(@RequestParam(value = "type", defaultValue = "all") String type, Principal principal, Model model) 
    {
        AppUser owner = currentUser(principal);

        String filter = ("similarity".equals(type) || "ai".equals(type)) ? type : "all";
        List<CheckRecord> found = switch (filter) 
        {
            case "similarity" -> records.findByOwnerAndCheckTypeOrderByCreatedAtDesc(owner, CheckRecord.CheckType.SIMILARITY);
            case "ai" -> records.findByOwnerAndCheckTypeOrderByCreatedAtDesc(owner, CheckRecord.CheckType.AI);
            default -> records.findByOwnerOrderByCreatedAtDesc(owner);
        };

        List<HistoryRow> rows = new ArrayList<>();
        for (CheckRecord r : found) 
        {
            boolean similarity = r.getCheckType() == CheckRecord.CheckType.SIMILARITY;
            String input = similarity
                    ? kind(r.getSourceA()) + " + " + kind(r.getSourceB())
                    : kind(r.getSourceA());
            String result = similarity
                    ? percent(r.getScore()) + "% similar"
                    : percent(r.getScore()) + "% AI likelihood";
            rows.add(new HistoryRow(r.getId(), typeLabel(similarity), similarity, input,
                    result, r.isFlagged(), r.getCreatedAt().format(DATE_FORMAT)));
        }

        model.addAttribute("rows", rows);
        model.addAttribute("filter", filter);
        return "history";
    }

    @GetMapping("/history/{id}")
    public String detail(@PathVariable("id") Long id, Principal principal, Model model) 
    {
        AppUser owner = currentUser(principal);
        CheckRecord r = records.findByIdAndOwner(id, owner)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        boolean similarity = r.getCheckType() == CheckRecord.CheckType.SIMILARITY;
        model.addAttribute("detail", new HistoryDetail(
                r.getId(), similarity, typeLabel(similarity), r.getCreatedAt().format(DATE_FORMAT),
                r.getSourceA(), r.getSourceB(), r.getTextA(), r.getTextB(), r.isFlagged()));

        // Scores are deterministic, so we recompute the full breakdown from the saved text
        if (similarity) 
        {
            model.addAttribute("result", similarityChecker.compare(r.getTextA(), r.getTextB()));
        } 
        else 
        {
            model.addAttribute("aiResult", similarityChecker.analyzeAiContent(r.getTextA()));
        }
        return "history-detail";
    }

    // ---------- helpers ----------

    private AppUser currentUser(Principal principal) 
    {
        return users.findByUsername(principal.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private String typeLabel(boolean similarity) 
    {
        return similarity ? "Text similarity" : "AI content check";
    }

    private String kind(String source) 
    {
        return source != null && source.startsWith("PDF") ? "PDF" : "Text";
    }

    private double percent(double fraction) 
    {
        return Math.round(fraction * 1000) / 10.0;
    }
}
