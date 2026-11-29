package com.myteam.plagiarismchecker;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AssignmentPairRepository extends JpaRepository<AssignmentPair, Long> 
{
    List<AssignmentPair> findByAssignment(Assignment assignment);
    @Modifying(flushAutomatically = true)
    @Query("delete from AssignmentPair p where p.assignment = :assignment")
    void deleteAllForAssignment(@Param("assignment") Assignment assignment);
}
