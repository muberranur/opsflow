package com.opsflow.backend.repository;

import com.opsflow.backend.entity.SloDefinition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SloDefinitionRepository extends JpaRepository<SloDefinition, Long> {

    List<SloDefinition> findAllByOrderByServiceIdAscNameAsc();

    List<SloDefinition> findByServiceIdOrderByNameAsc(Long serviceId);

    boolean existsByServiceIdAndName(Long serviceId, String name);
}
