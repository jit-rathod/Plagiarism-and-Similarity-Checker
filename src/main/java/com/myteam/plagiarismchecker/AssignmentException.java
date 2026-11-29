package com.myteam.plagiarismchecker;
/**
 * A problem the user can understand and fix (closed assignment, wrong join code,
 * too few submissions...). Controllers catch it and show the message on the page.
 */
public class AssignmentException extends RuntimeException 
{
    public AssignmentException(String message) 
    {
        super(message);
    }
}
