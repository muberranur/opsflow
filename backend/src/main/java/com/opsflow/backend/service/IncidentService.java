
package com.opsflow.backend.service;

import com.opsflow.backend.dto.CreateIncidentRequest;
import com.opsflow.backend.dto.IncidentResponse;
import com.opsflow.backend.dto.UpdateIncidentRequest;
import com.opsflow.backend.entity.Incident;
import com.opsflow.backend.entity.IncidentStatus;
import com.opsflow.backend.repository.IncidentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;

    public IncidentService(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    // Tüm olayları getir
    public List<IncidentResponse> getAllIncidents() {
        return incidentRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // ID'ye göre olay getir
    public Optional<IncidentResponse> getIncidentById(Long id) {
        return incidentRepository.findById(id)
                .map(this::convertToResponse);
    }

    // Yeni olay oluştur
    public IncidentResponse createIncident(CreateIncidentRequest request) {

        Incident incident = new Incident(
                request.getTitle(),
                request.getDescription(),
                IncidentStatus.OPEN,
                request.getPriority()
        );

        Incident savedIncident = incidentRepository.save(incident);

        return convertToResponse(savedIncident);
    }

    // Olayı güncelle
    public Optional<IncidentResponse> updateIncident(
            Long id,
            UpdateIncidentRequest request) {

        return incidentRepository.findById(id).map(incident -> {

            incident.setTitle(request.getTitle());
            incident.setDescription(request.getDescription());
            incident.setStatus(request.getStatus());
            incident.setPriority(request.getPriority());

            Incident updatedIncident = incidentRepository.save(incident);

            return convertToResponse(updatedIncident);
        });
    }

    // Olayı sil
    public boolean deleteIncident(Long id) {

        return incidentRepository.findById(id).map(incident -> {
            incidentRepository.delete(incident);
            return true;
        }).orElse(false);
    }

    // Entity nesnesini Response DTO'ya dönüştür
    private IncidentResponse convertToResponse(Incident incident) {

        return new IncidentResponse(
                incident.getId(),
                incident.getTitle(),
                incident.getDescription(),
                incident.getStatus(),
                incident.getPriority(),
                incident.getCreatedAt()
        );
    }
}
