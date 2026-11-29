package com.myteam.plagiarismchecker;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.security.Principal;
/**
 * Student pages: join an assignment with its code and submit work to it.
 * Students never see other students' work or any similarity scores.
 * Access is limited to the USER role in SecurityConfig.
 */
@Controller
@RequestMapping("/student/assignments")
public class StudentAssignmentController 
{
    private final AssignmentService service;
    private final PdfExtractionService pdfExtractionService;

    public StudentAssignmentController(AssignmentService service, PdfExtractionService pdfExtractionService) 
    {
        this.service = service;
        this.pdfExtractionService = pdfExtractionService;
    }

    @GetMapping
    public String list(Principal principal, Model model) 
    {
        model.addAttribute("rows", service.studentAssignments(principal.getName()));
        return "student-assignments";
    }

    @PostMapping("/join")
    public String join(@RequestParam("code") String code, Principal principal, RedirectAttributes ra) 
    {
        try 
        {
            Long id = service.join(principal.getName(), code);
            ra.addFlashAttribute("message", "You have joined the assignment.");
            return "redirect:/student/assignments/" + id;
        } 
        catch (AssignmentException e) 
        {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/student/assignments";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Long id, Principal principal, Model model) 
    {
        model.addAttribute("a", service.studentDetail(principal.getName(), id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "student-assignment-detail";
    }

    @PostMapping("/{id}/submit")
    public String submit(
            @PathVariable("id") Long id,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "file", required = false) MultipartFile file,
            Principal principal,
            RedirectAttributes ra) 
    {
        try 
        {
            String text;
            String source;
            if (file != null && !file.isEmpty()) 
            {
                if (!isPdf(file)) 
                {
                    throw new AssignmentException("Only PDF files can be uploaded. Paste the text instead for other formats.");
                }
                text = pdfExtractionService.extractText(file);
                String name = file.getOriginalFilename();
                if (name == null || name.isBlank()) name = "uploaded file";
                if (name.length() > 200) name = name.substring(0, 200);
                source = "PDF: " + name;
            } 
            else 
            {
                text = content;
                source = "Pasted text";
            }

            service.submit(principal.getName(), id, source, text);
            ra.addFlashAttribute("message", "Your submission has been saved.");
        } 
        catch (AssignmentException e) 
        {
            ra.addFlashAttribute("error", e.getMessage());
        } 
        catch (IOException e) 
        {
            ra.addFlashAttribute("error", "That PDF could not be read. Try another file or paste the text.");
        }
        return "redirect:/student/assignments/" + id;
    }

    private boolean isPdf(MultipartFile file) 
    {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        return name.endsWith(".pdf") || "application/pdf".equals(file.getContentType());
    }
}
