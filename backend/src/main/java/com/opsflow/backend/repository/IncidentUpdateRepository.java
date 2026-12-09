package com.opsflow.backend.repository;

import com.opsflow.backend.entity.IncidentUpdate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidentUpdateRepository extends JpaRepository<IncidentUpdate, Long> {

    List<IncidentUpdate> findByIncidentIdOrderByCreatedAtAscIdAsc(Long incidentId);
}
