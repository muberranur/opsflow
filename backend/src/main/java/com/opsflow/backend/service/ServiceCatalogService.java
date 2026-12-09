package com.opsflow.backend.service;

import com.opsflow.backend.dto.CreateServiceRequest;
import com.opsflow.backend.dto.ServiceHealthResponse;
import com.opsflow.backend.dto.ServiceResponse;
import com.opsflow.backend.dto.UpdateServiceRequest;
import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.entity.Environment;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.MonitoredService;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.HealthCheckRepository;
import com.opsflow.backend.repository.MonitoredServiceRepository;
import com.opsflow.backend.repository.Specs;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.alert.AlertService;
import com.opsflow.backend.service.health.HealthCheckService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

/**
 * Servis envanteri (FR-03) ve sağlık durumu sorguları (FR-04).
 */
@Service
public class ServiceCatalogService {

    private static final String ENTITY_TYPE = "SERVICE";
    private static final int MAX_HISTORY = 100;

    private final MonitoredServiceRepository serviceRepository;
    private final HealthCheckRepository healthCheckRepository;
    private final HealthCheckService healthCheckService;
    private final AuditService auditService;
    private final AlertService alertService;

    public ServiceCatalogService(MonitoredServiceRepository serviceRepository,
                                 HealthCheckRepository healthCheckRepository,
                                 HealthCheckService healthCheckService,
                                 AuditService auditService,
                                 AlertService alertService) {
        this.serviceRepository = serviceRepository;
        this.healthCheckRepository = healthCheckRepository;
        this.healthCheckService = healthCheckService;
        this.auditService = auditService;
        this.alertService = alertService;
    }

    // Filtreli liste (FR-14). Envanter küçük olduğu için sayfalanmaz.
    @Transactional(readOnly = true)
    public List<ServiceResponse> searchServices(Environment environment, HealthStatus status,
                                                Boolean enabled, String query) {

        Specification<MonitoredService> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (environment != null) {
                predicates.add(cb.equal(root.get("environment"), environment));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("healthStatus"), status));
            }
            if (enabled != null) {
                predicates.add(cb.equal(root.get("enabled"), enabled));
            }
            if (Specs.hasText(query)) {
                String pattern = Specs.containsPattern(query);
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern, Specs.LIKE_ESCAPE),
                        cb.like(cb.lower(root.get("ownerTeam")), pattern, Specs.LIKE_ESCAPE)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return serviceRepository.findAll(spec, Sort.by(MonitoredService::getName, MonitoredService::getEnvironment))
                .stream()
                .map(ServiceResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ServiceResponse getService(Long id) {
        return ServiceResponse.from(findService(id));
    }

    @Transactional
    public ServiceResponse createService(CreateServiceRequest request, CurrentUser actor) {

        String name = request.name().trim();
        ensureUnique(name, request.environment());

        MonitoredService service = new MonitoredService(name, request.environment(),
                request.healthUrl().trim());
        service.setOwnerTeam(request.ownerTeam());
        service.setDescription(request.description());

        MonitoredService saved = serviceRepository.save(service);

        auditService.record(actor, AuditAction.SERVICE_CREATED, ENTITY_TYPE, saved.getId(),
                "name=" + saved.getName() + ", environment=" + saved.getEnvironment());

        return ServiceResponse.from(saved);
    }

    @Transactional
    public ServiceResponse updateService(Long id, UpdateServiceRequest request, CurrentUser actor) {

        MonitoredService service = findService(id);
        List<String> changes = new ArrayList<>();

        String newName = request.name() == null ? service.getName() : request.name().trim();
        Environment newEnvironment = request.environment() == null
                ? service.getEnvironment() : request.environment();

        if (!newName.equals(service.getName()) || newEnvironment != service.getEnvironment()) {
            ensureUnique(newName, newEnvironment);
        }
        if (!newName.equals(service.getName())) {
            changes.add("name: " + service.getName() + " -> " + newName);
            service.setName(newName);
        }
        if (newEnvironment != service.getEnvironment()) {
            changes.add("environment: " + service.getEnvironment() + " -> " + newEnvironment);
            service.setEnvironment(newEnvironment);
        }
        if (request.healthUrl() != null && !request.healthUrl().equals(service.getHealthUrl())) {
            changes.add("healthUrl");
            service.setHealthUrl(request.healthUrl().trim());
        }
        if (request.ownerTeam() != null && !request.ownerTeam().equals(service.getOwnerTeam())) {
            changes.add("ownerTeam");
            service.setOwnerTeam(request.ownerTeam());
        }
        if (request.description() != null
                && !Objects.equals(request.description(), service.getDescription())) {
            changes.add("description");
            service.setDescription(request.description());
        }
        if (request.enabled() != null && request.enabled() != service.isEnabled()) {
            changes.add("enabled: " + service.isEnabled() + " -> " + request.enabled());
            service.setEnabled(request.enabled());
            if (!request.enabled()) {
                // Pasif servis izlenmez: açık sağlık alarmları da kapanır
                alertService.resolveHealthAlerts(id);
            }
        }

        MonitoredService saved = serviceRepository.saveAndFlush(service);

        if (!changes.isEmpty()) {
            auditService.record(actor, AuditAction.SERVICE_UPDATED, ENTITY_TYPE, id,
                    String.join(", ", changes));
        }

        return ServiceResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ServiceHealthResponse getHealth(Long id, int limit) {

        MonitoredService service = findService(id);
        LocalDateTime since = LocalDateTime.now().minusHours(24);

        long total = healthCheckRepository.countByServiceIdAndCheckedAtGreaterThanEqual(id, since);
        long available = healthCheckRepository.countByServiceIdAndCheckedAtGreaterThanEqualAndStatusIn(
                id, since, EnumSet.of(HealthStatus.HEALTHY, HealthStatus.DEGRADED));

        Double availability = total == 0 ? null : Math.round(available * 10000.0 / total) / 100.0;

        int safeLimit = Math.min(Math.max(limit, 1), MAX_HISTORY);
        List<ServiceHealthResponse.Check> recent = healthCheckRepository
                .findByServiceIdOrderByCheckedAtDesc(id, PageRequest.of(0, safeLimit))
                .stream()
                .map(ServiceHealthResponse.Check::from)
                .toList();

        return new ServiceHealthResponse(service.getId(), service.getName(),
                service.getHealthStatus(), service.getLastCheckedAt(),
                availability, total, recent);
    }

    // Manuel kontrol: HTTP isteği transaction dışında yapılır (bu metot transactional değil)
    public ServiceHealthResponse checkNow(Long id) {

        MonitoredService service = serviceRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Servis bulunamadı."));

        if (!service.isEnabled()) {
            throw ApiException.conflict("Pasif servisin sağlık kontrolü yapılamaz.");
        }

        healthCheckService.check(service.getId(), service.getHealthUrl());

        return getHealth(id, 10);
    }

    private void ensureUnique(String name, Environment environment) {
        if (serviceRepository.existsByNameAndEnvironment(name, environment)) {
            throw ApiException.conflict("Bu ortamda aynı adla kayıtlı bir servis zaten var.");
        }
    }

    private MonitoredService findService(Long id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Servis bulunamadı."));
    }
}
