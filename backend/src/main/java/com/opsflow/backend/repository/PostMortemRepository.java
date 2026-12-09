package com.opsflow.backend.repository;

import com.opsflow.backend.entity.PostMortem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PostMortemRepository extends JpaRepository<PostMortem, Long> {

    Optional<PostMortem> findByIncidentId(Long incidentId);
}
