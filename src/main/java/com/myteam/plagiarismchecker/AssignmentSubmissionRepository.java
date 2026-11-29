package com.myteam.plagiarismchecker;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssignmentSubmissionRepository extends JpaRepository<AssignmentSubmission, Long> 
{
    List<AssignmentSubmission> findByAssignmentOrderBySubmittedAtAsc(Assignment assignment);
    Optional<AssignmentSubmission> findByAssignmentAndStudent_Username(Assignment assignment, String username);
    long countByAssignment(Assignment assignment);
    @Modifying(flushAutomatically = true)
    @Query("delete from AssignmentSubmission s where s.assignment = :assignment")
    void deleteAllForAssignment(@Param("assignment") Assignment assignment);
}
