package com.opsflow.backend.repository;

import com.opsflow.backend.entity.Environment;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.MonitoredService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface MonitoredServiceRepository
        extends JpaRepository<MonitoredService, Long>, JpaSpecificationExecutor<MonitoredService> {

    boolean existsByNameAndEnvironment(String name, Environment environment);

    Optional<MonitoredService> findFirstByNameIgnoreCase(String name);

    List<MonitoredService> findByEnabledTrue();

    long countByEnabledTrueAndHealthStatus(HealthStatus status);

    long countByEnabledFalse();
}
