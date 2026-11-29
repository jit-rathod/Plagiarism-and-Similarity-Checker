package com.myteam.plagiarismchecker;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CheckRecordRepository extends JpaRepository<CheckRecord, Long> 
{
    List<CheckRecord> findByOwnerOrderByCreatedAtDesc(AppUser owner);

    List<CheckRecord> findByOwnerAndCheckTypeOrderByCreatedAtDesc(AppUser owner, CheckRecord.CheckType checkType);

    // Ownership is part of the lookup, so a user can never open someone else's check
    Optional<CheckRecord> findByIdAndOwner(Long id, AppUser owner);
}
