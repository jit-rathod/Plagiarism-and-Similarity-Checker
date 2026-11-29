package com.myteam.plagiarismchecker;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
/**
 * Teacher pages: create and manage assignments, run the class-wide analysis and
 * review the heatmap and side-by-side diffs. Access is limited to the TEACHER
 * role in SecurityConfig.
 */
@Controller
@RequestMapping("/teacher/assignments")
public class TeacherAssignmentController {

    private static final int DEFAULT_THRESHOLD = 70;

    private final AssignmentService service;

    public TeacherAssignmentController(AssignmentService service) 
    {
        this.service = service;
    }

    @GetMapping
    public String list(Principal principal, Model model) 
    {
        model.addAttribute("activeNav", "assignments");
        model.addAttribute("rows", service.teacherAssignments(principal.getName()));
        return "teacher-assignments";
    }

    @GetMapping("/new")
    public String newForm(Model model) 
    {
        model.addAttribute("threshold", DEFAULT_THRESHOLD);
        return "teacher-assignment-new";
    }

    @PostMapping
    public String create(
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam("dueDate") String dueDate,
            @RequestParam(value = "threshold", defaultValue = "70") int threshold,
            Principal principal,
            Model model) 
    {
        try 
        {
            LocalDateTime due = parseDueDate(dueDate);
            Long id = service.createAssignment(principal.getName(), title, description, due, threshold);
            return "redirect:/teacher/assignments/" + id;
        } 
        catch (AssignmentException e) 
        {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("title", title);
            model.addAttribute("description", description);
            model.addAttribute("dueDate", dueDate);
            model.addAttribute("threshold", threshold);
            return "teacher-assignment-new";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Long id, Principal principal, Model model) 
    {
        model.addAttribute("a", service.teacherDetail(principal.getName(), id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "teacher-assignment-detail";
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable("id") Long id, Principal principal, RedirectAttributes ra) 
    {
        try 
        {
            service.toggleStatus(principal.getName(), id);
            ra.addFlashAttribute("message", "Assignment status updated.");
        } 
        catch (AssignmentException e) 
        {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teacher/assignments/" + id;
    }

    @PostMapping("/{id}/analyze")
    public String analyze(@PathVariable("id") Long id, Principal principal, RedirectAttributes ra) 
    {
        try 
        {
            int count = service.runAnalysis(principal.getName(), id);
            ra.addFlashAttribute("message", "Analysis complete: " + count + " pairs compared.");
            return "redirect:/teacher/assignments/" + id + "/results";
        } 
        catch (AssignmentException e) 
        {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/teacher/assignments/" + id;
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable("id") Long id, Principal principal, RedirectAttributes ra) 
    {
        try 
        {
            service.deleteAssignment(principal.getName(), id);
            ra.addFlashAttribute("message", "Assignment deleted.");
        } 
        catch (AssignmentException e) 
        {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teacher/assignments";
    }

    @GetMapping("/{id}/results")
    public String results(@PathVariable("id") Long id, Principal principal, Model model) 
    {
        model.addAttribute("r", service.results(principal.getName(), id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "teacher-assignment-results";
    }

    @GetMapping("/{id}/diff")
    public String diff(
            @PathVariable("id") Long id,
            @RequestParam("a") Long submissionAId,
            @RequestParam("b") Long submissionBId,
            Principal principal,
            Model model) 
    {
        model.addAttribute("d", service.diff(principal.getName(), id, submissionAId, submissionBId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "teacher-assignment-diff";
    }

    // ---------- helpers ----------

    private LocalDateTime parseDueDate(String raw) 
    {
        if (raw == null || raw.isBlank()) throw new AssignmentException("Please choose a due date.");
        try 
        {
            return LocalDateTime.parse(raw.trim()); // the browser sends e.g. 2026-11-20T23:59
        } 
        catch (DateTimeParseException e) 
        {
            throw new AssignmentException("That due date is not valid.");
        }
    }
}
