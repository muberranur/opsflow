package com.opsflow.backend.repository;

import com.opsflow.backend.entity.Alert;
import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.AlertSource;
import com.opsflow.backend.entity.AlertStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AlertRepository
        extends JpaRepository<Alert, Long>, JpaSpecificationExecutor<Alert> {

    Optional<Alert> findFirstByFingerprintAndStatusIn(String fingerprint,
                                                      Collection<AlertStatus> statuses);

    List<Alert> findByServiceIdAndSourceAndStatusIn(Long serviceId, AlertSource source,
                                                    Collection<AlertStatus> statuses);

    long countByStatusIn(Collection<AlertStatus> statuses);

    long countBySeverityAndStatusIn(AlertSeverity severity, Collection<AlertStatus> statuses);
}
