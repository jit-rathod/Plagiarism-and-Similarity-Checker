package com.myteam.plagiarismchecker;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;

/**
 * Makes the logged-in username and role available to every Thymeleaf view as
 * ${currentUsername} and ${currentRole} ("Teacher" or "User"), so the shared
 * navigation bar can show them without touching any controller.
 */
@ControllerAdvice
public class GlobalModelAdvice 
{
    @ModelAttribute("currentUsername")
    public String currentUsername(Principal principal) 
    {
        return principal == null ? null : principal.getName();
    }

    @ModelAttribute("currentRole")
    public String currentRole(Principal principal) 
    {
        if (principal instanceof Authentication authentication) 
        {
            boolean teacher = authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_TEACHER".equals(a.getAuthority()));
            return teacher ? "Teacher" : "User";
        }
        return null;
    }
}
