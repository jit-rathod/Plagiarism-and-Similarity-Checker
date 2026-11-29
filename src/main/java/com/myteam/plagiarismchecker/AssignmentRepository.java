package com.myteam.plagiarismchecker;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    List<Assignment> findByTeacher_UsernameOrderByCreatedAtDesc(String username);

    // Ownership is part of the lookup, so a teacher can never open another teacher's assignment
    Optional<Assignment> findByIdAndTeacher_Username(Long id, String username);

    Optional<Assignment> findByJoinCode(String joinCode);

    boolean existsByJoinCode(String joinCode);

    @Query("select a from Assignment a join a.students s where s.username = :username order by a.dueDate asc")
    List<Assignment> findJoinedBy(@Param("username") String username);

    @Query("select count(a) > 0 from Assignment a join a.students s where a.id = :id and s.username = :username")
    boolean isEnrolled(@Param("id") Long id, @Param("username") String username);
}

