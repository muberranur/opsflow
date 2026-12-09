package com.opsflow.backend.repository;

import com.opsflow.backend.entity.Incident;
import com.opsflow.backend.entity.IncidentPriority;
import com.opsflow.backend.entity.IncidentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;

public interface IncidentRepository
        extends JpaRepository<Incident, Long>, JpaSpecificationExecutor<Incident> {

    long countByStatusIn(Collection<IncidentStatus> statuses);

    long countByPriorityAndStatusIn(IncidentPriority priority, Collection<IncidentStatus> statuses);
}
