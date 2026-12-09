package com.opsflow.backend.repository;

import com.opsflow.backend.entity.HealthCheck;
import com.opsflow.backend.entity.HealthStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface HealthCheckRepository extends JpaRepository<HealthCheck, Long> {

    List<HealthCheck> findByServiceIdOrderByCheckedAtDesc(Long serviceId, Pageable pageable);

    long countByServiceIdAndCheckedAtGreaterThanEqual(Long serviceId, LocalDateTime since);

    long countByServiceIdAndCheckedAtGreaterThanEqualAndStatusIn(
            Long serviceId, LocalDateTime since, Collection<HealthStatus> statuses);

    // Gecikme SLI'ı: yanıt vermiş ve eşikten hızlı kontroller
    long countByServiceIdAndCheckedAtGreaterThanEqualAndStatusInAndResponseTimeMsLessThanEqual(
            Long serviceId, LocalDateTime since, Collection<HealthStatus> statuses, Long maxResponseTimeMs);

    @Modifying
    @Query("delete from HealthCheck h where h.checkedAt < :before")
    int deleteOlderThan(LocalDateTime before);
}
