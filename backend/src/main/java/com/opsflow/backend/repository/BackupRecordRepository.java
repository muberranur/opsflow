package com.opsflow.backend.repository;

import com.opsflow.backend.entity.BackupRecord;
import com.opsflow.backend.entity.BackupStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BackupRecordRepository
        extends JpaRepository<BackupRecord, Long>, JpaSpecificationExecutor<BackupRecord> {

    @Query("select distinct b.target from BackupRecord b order by b.target")
    List<String> findTargets();

    Optional<BackupRecord> findFirstByTargetOrderByStartedAtDescIdDesc(String target);

    Optional<BackupRecord> findFirstByTargetAndStatusOrderByStartedAtDescIdDesc(
            String target, BackupStatus status);

    Optional<BackupRecord> findFirstByTargetAndRestoreTestedAtIsNotNullOrderByRestoreTestedAtDesc(
            String target);

    // Prometheus: hedef başına son başarılı yedeğin bitiş zamanı
    @Query("""
            select b.target as target, max(b.finishedAt) as finishedAt
            from BackupRecord b
            where b.status = com.opsflow.backend.entity.BackupStatus.SUCCEEDED
              and b.finishedAt is not null
            group by b.target
            """)
    List<LastSuccess> findLastSuccessPerTarget();

    interface LastSuccess {
        String getTarget();

        LocalDateTime getFinishedAt();
    }
}
