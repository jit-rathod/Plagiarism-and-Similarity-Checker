package com.myteam.plagiarismchecker;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

import java.util.Map;

/**
 * Saves each finished check to the logged-in user's history.
 *
 * It runs right after SimilarityController handles POST /check or POST /check-ai,
 * reads the result objects that controller already put in the model, and stores
 * them. It also looks at the uploaded form to note whether each input was a PDF
 * or pasted text. That way SimilarityController needs no changes at all.
 * A failure to save is logged but never breaks the page the user is looking at.
 */
@Component
public class CheckHistoryInterceptor implements HandlerInterceptor 
{
    private static final Logger log = LoggerFactory.getLogger(CheckHistoryInterceptor.class);

    private static final double SIMILARITY_FLAG_THRESHOLD = 0.7;
    private static final double AI_LIKELY_THRESHOLD = 0.6;

    private final AppUserRepository users;
    private final CheckRecordRepository records;

    public CheckHistoryInterceptor(AppUserRepository users, CheckRecordRepository records) 
    {
        this.users = users;
        this.records = records;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView modelAndView) 
    {
        if (modelAndView == null) return;

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return;

        try 
        {
            AppUser owner = users.findByUsername(auth.getName()).orElse(null);
            if (owner == null) return;

            Map<String, Object> model = modelAndView.getModel();

            if (model.get("result") instanceof SimilarityChecker.SimilarityResult result) 
            {
                String textA = asText(model.get("submissionA"));
                String textB = asText(model.get("submissionB"));
                if (!textA.isBlank() && !textB.isBlank()) 
                {
                    boolean flagged = result.overallScore() >= SIMILARITY_FLAG_THRESHOLD;
                    records.save(CheckRecord.similarity(owner,
                            sourceLabel(request, "fileA"), sourceLabel(request, "fileB"),
                            textA, textB, result.overallScore(), flagged));
                }
            } 
            else if (model.get("aiResult") instanceof SimilarityChecker.AiLikelihoodResult aiResult) 
            {
                String text = asText(model.get("aiContent"));
                if (!text.isBlank()) 
                {
                    boolean flagged = aiResult.aiLikelihood() >= AI_LIKELY_THRESHOLD;
                    records.save(CheckRecord.ai(owner, sourceLabel(request, "file"),
                            text, aiResult.aiLikelihood(), flagged));
                }
            }
        } 
        catch (RuntimeException e) 
        {
            log.warn("Could not save check to history", e);
        }
    }

    /** "PDF: report.pdf" if a file was uploaded in that form field, otherwise "Pasted text". */
    private String sourceLabel(HttpServletRequest request, String fileField) 
    {
        if (request instanceof MultipartHttpServletRequest multipart) 
        {
            MultipartFile file = multipart.getFile(fileField);
            if (file != null && !file.isEmpty()) 
            {
                String name = file.getOriginalFilename();
                if (name == null || name.isBlank()) name = "uploaded file";
                if (name.length() > 200) name = name.substring(0, 200);
                return "PDF: " + name;
            }
        }
        return "Pasted text";
    }

    private String asText(Object value) 
    {
        return value == null ? "" : value.toString();
    }
}
