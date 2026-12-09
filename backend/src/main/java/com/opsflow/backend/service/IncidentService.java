package com.opsflow.backend.service;

import com.opsflow.backend.dto.CreateIncidentRequest;
import com.opsflow.backend.dto.IncidentResponse;
import com.opsflow.backend.dto.UpdateIncidentRequest;
import com.opsflow.backend.entity.Incident;
import com.opsflow.backend.entity.IncidentStatus;
import com.opsflow.backend.entity.User;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.IncidentRepository;
import com.opsflow.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;

    public IncidentService(IncidentRepository incidentRepository,
                           UserRepository userRepository) {
        this.incidentRepository = incidentRepository;
        this.userRepository = userRepository;
    }

    // Sorumlu olarak yalnızca var olan ve aktif bir kullanıcı atanabilir
    private void validateAssignee(Long assigneeId) {
        if (assigneeId == null) {
            return;
        }
        boolean activeUser = userRepository.findById(assigneeId)
                .map(User::isEnabled)
                .orElse(false);
        if (!activeUser) {
            throw ApiException.badRequest("Sorumlu kullanıcı bulunamadı veya pasif.");
        }
    }

    // Tüm olayları getir
    @Transactional(readOnly = true)
    public List<IncidentResponse> getAllIncidents() {
        return incidentRepository.findAll()
                .stream()
                .map(IncidentResponse::from)
                .toList();
    }

    // ID'ye göre olay getir
    @Transactional(readOnly = true)
    public Optional<IncidentResponse> getIncidentById(Long id) {
        return incidentRepository.findById(id)
                .map(IncidentResponse::from);
    }

    // Yeni olay oluştur (her zaman OPEN durumunda başlar)
    @Transactional
    public IncidentResponse createIncident(CreateIncidentRequest request) {

        validateAssignee(request.getAssigneeId());

        Incident incident = new Incident(
                request.getTitle(),
                request.getDescription(),
                IncidentStatus.OPEN,
                request.getPriority()
        );
        incident.setAssigneeId(request.getAssigneeId());
        incident.setStartedAt(request.getStartedAt());

        return IncidentResponse.from(incidentRepository.save(incident));
    }

    // Olayı kısmi güncelle: yalnızca istekte gönderilen alanlar değişir
    @Transactional
    public Optional<IncidentResponse> updateIncident(
            Long id,
            UpdateIncidentRequest request) {

        return incidentRepository.findById(id).map(incident -> {

            if (request.getTitle() != null) {
                incident.setTitle(request.getTitle());
            }
            if (request.getDescription() != null) {
                incident.setDescription(request.getDescription());
            }
            if (request.getPriority() != null) {
                incident.setPriority(request.getPriority());
            }
            if (request.getAssigneeId() != null) {
                validateAssignee(request.getAssigneeId());
                incident.setAssigneeId(request.getAssigneeId());
            }
            if (request.getStatus() != null) {
                incident.changeStatus(request.getStatus());
            }

            // flush: @PreUpdate (updatedAt) yanıt oluşturulmadan önce çalışsın
            return IncidentResponse.from(incidentRepository.saveAndFlush(incident));
        });
    }

    // Olayı sil
    @Transactional
    public boolean deleteIncident(Long id) {

        return incidentRepository.findById(id).map(incident -> {
            incidentRepository.delete(incident);
            return true;
        }).orElse(false);
    }
}
