package com.breakuphelperai.repository;

import com.breakuphelperai.entity.HealingLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HealingLogRepository extends JpaRepository<HealingLog, Long> {
    List<HealingLog> findByUserIdOrderByLogDateDesc(Long userId);
    Optional<HealingLog> findByUserIdAndLogDate(Long userId, LocalDate logDate);
    long countByUserIdAndNoContactMaintainedTrue(Long userId);
}