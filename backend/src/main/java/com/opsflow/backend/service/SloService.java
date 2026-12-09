package com.opsflow.backend.service;

import com.opsflow.backend.config.HealthCheckProperties;
import com.opsflow.backend.dto.CreateSloRequest;
import com.opsflow.backend.dto.SloResponse;
import com.opsflow.backend.dto.UpdateSloRequest;
import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.MonitoredService;
import com.opsflow.backend.entity.SliType;
import com.opsflow.backend.entity.SloDefinition;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.HealthCheckRepository;
import com.opsflow.backend.repository.MonitoredServiceRepository;
import com.opsflow.backend.repository.SloDefinitionRepository;
import com.opsflow.backend.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * SLO tanımları ve SLI hesabı (FR-12).
 *
 *   SLI          = iyi kontrol / toplam kontrol (pencere içinde)
 *   hata bütçesi = (100 - hedef)% kötü kontrole izin
 *   kalan bütçe  = 1 - (gerçek kötü oranı / izin verilen kötü oranı)
 *
 * Ölçüm, OpsFlow'un kendi sağlık kontrollerinden yapılır (gerçek kullanıcı trafiğinden değil).
 */
@Service
public class SloService {

    static final String ENTITY_TYPE = "SLO";
    private static final double AT_RISK_BUDGET_PERCENT = 25.0;
    private static final EnumSet<HealthStatus> ANSWERED =
            EnumSet.of(HealthStatus.HEALTHY, HealthStatus.DEGRADED);

    private final SloDefinitionRepository sloRepository;
    private final MonitoredServiceRepository serviceRepository;
    private final HealthCheckRepository healthCheckRepository;
    private final AuditService auditService;
    private final int maxWindowDays;

    public SloService(SloDefinitionRepository sloRepository,
                      MonitoredServiceRepository serviceRepository,
                      HealthCheckRepository healthCheckRepository,
                      AuditService auditService,
                      HealthCheckProperties healthCheckProperties) {
        this.sloRepository = sloRepository;
        this.serviceRepository = serviceRepository;
        this.healthCheckRepository = healthCheckRepository;
        this.auditService = auditService;
        // Kontrol geçmişi bundan uzun saklanmadığı için daha uzun pencere ölçülemez
        this.maxWindowDays = (int) Math.max(1, healthCheckProperties.retention().toDays());
    }

    @Transactional(readOnly = true)
    public List<SloResponse> list(Long serviceId) {
        List<SloDefinition> slos = serviceId == null
                ? sloRepository.findAllByOrderByServiceIdAscNameAsc()
                : sloRepository.findByServiceIdOrderByNameAsc(serviceId);

        Map<Long, String> names = serviceRepository.findAllById(
                        slos.stream().map(SloDefinition::getServiceId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(MonitoredService::getId, MonitoredService::getName));

        LocalDateTime now = LocalDateTime.now();
        return slos.stream()
                .map(slo -> SloResponse.from(slo, names.get(slo.getServiceId()), measure(slo, now)))
                .toList();
    }

    @Transactional(readOnly = true)
    public SloResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public SloResponse create(CreateSloRequest request, CurrentUser actor) {

        MonitoredService service = serviceRepository.findById(request.serviceId())
                .orElseThrow(() -> ApiException.badRequest("Servis bulunamadı."));
        String name = request.name().trim();
        if (sloRepository.existsByServiceIdAndName(service.getId(), name)) {
            throw ApiException.conflict("Bu servis için aynı adda bir SLO zaten var.");
        }
        validate(request.sliType(), request.latencyThresholdMs(), request.windowDays());

        SloDefinition saved = sloRepository.save(new SloDefinition(service.getId(), name,
                request.sliType(), request.targetPercent(), request.windowDays(),
                request.sliType() == SliType.LATENCY ? request.latencyThresholdMs() : null,
                request.description()));

        auditService.record(actor, AuditAction.SLO_CREATED, ENTITY_TYPE, saved.getId(),
                "service=" + service.getName() + ", " + saved.getSliType()
                        + " " + saved.getTargetPercent() + "% / " + saved.getWindowDays() + "d");

        return toResponse(saved);
    }

    @Transactional
    public SloResponse update(Long id, UpdateSloRequest request, CurrentUser actor) {

        SloDefinition slo = find(id);
        List<String> changes = new ArrayList<>();

        if (request.name() != null && !request.name().trim().equals(slo.getName())) {
            String name = request.name().trim();
            if (sloRepository.existsByServiceIdAndName(slo.getServiceId(), name)) {
                throw ApiException.conflict("Bu servis için aynı adda bir SLO zaten var.");
            }
            changes.add("name");
            slo.setName(name);
        }
        if (request.sliType() != null && request.sliType() != slo.getSliType()) {
            changes.add("sliType: " + slo.getSliType() + " -> " + request.sliType());
            slo.setSliType(request.sliType());
        }
        if (request.targetPercent() != null && request.targetPercent() != slo.getTargetPercent()) {
            changes.add("target: " + slo.getTargetPercent() + " -> " + request.targetPercent());
            slo.setTargetPercent(request.targetPercent());
        }
        if (request.windowDays() != null && request.windowDays() != slo.getWindowDays()) {
            changes.add("windowDays: " + slo.getWindowDays() + " -> " + request.windowDays());
            slo.setWindowDays(request.windowDays());
        }
        if (request.latencyThresholdMs() != null
                && !Objects.equals(request.latencyThresholdMs(), slo.getLatencyThresholdMs())) {
            changes.add("latencyThresholdMs");
            slo.setLatencyThresholdMs(request.latencyThresholdMs());
        }
        if (request.description() != null
                && !Objects.equals(request.description(), slo.getDescription())) {
            changes.add("description");
            slo.setDescription(request.description());
        }
        if (slo.getSliType() == SliType.AVAILABILITY) {
            slo.setLatencyThresholdMs(null);
        }
        validate(slo.getSliType(), slo.getLatencyThresholdMs(), slo.getWindowDays());

        SloDefinition saved = sloRepository.saveAndFlush(slo);

        if (!changes.isEmpty()) {
            auditService.record(actor, AuditAction.SLO_UPDATED, ENTITY_TYPE, id,
                    String.join(", ", changes));
        }
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id, CurrentUser actor) {
        SloDefinition slo = find(id);
        sloRepository.delete(slo);
        auditService.record(actor, AuditAction.SLO_DELETED, ENTITY_TYPE, id, "name=" + slo.getName());
    }

    // Dashboard özeti için: tüm SLO'ların durumu
    @Transactional(readOnly = true)
    public Map<SloResponse.State, Long> countByState() {
        LocalDateTime now = LocalDateTime.now();
        return sloRepository.findAll().stream()
                .map(slo -> measure(slo, now).state())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }

    SloResponse.Measurement measure(SloDefinition slo, LocalDateTime now) {

        LocalDateTime since = now.minusDays(slo.getWindowDays());
        long total = healthCheckRepository.countByServiceIdAndCheckedAtGreaterThanEqual(
                slo.getServiceId(), since);

        if (total == 0) {
            return new SloResponse.Measurement(since, 0, 0, null, null, SloResponse.State.NO_DATA);
        }

        long good = slo.getSliType() == SliType.LATENCY
                ? healthCheckRepository
                        .countByServiceIdAndCheckedAtGreaterThanEqualAndStatusInAndResponseTimeMsLessThanEqual(
                                slo.getServiceId(), since, ANSWERED, slo.getLatencyThresholdMs())
                : healthCheckRepository.countByServiceIdAndCheckedAtGreaterThanEqualAndStatusIn(
                        slo.getServiceId(), since, ANSWERED);

        double sli = good * 100.0 / total;
        double allowedBad = 100.0 - slo.getTargetPercent();
        double actualBad = 100.0 - sli;
        double budgetRemaining = (1 - actualBad / allowedBad) * 100.0;

        SloResponse.State state = sli < slo.getTargetPercent() ? SloResponse.State.BREACHED
                : budgetRemaining < AT_RISK_BUDGET_PERCENT ? SloResponse.State.AT_RISK
                : SloResponse.State.MET;

        return new SloResponse.Measurement(since, total, good, round(sli),
                round(budgetRemaining), state);
    }

    private SloResponse toResponse(SloDefinition slo) {
        String serviceName = serviceRepository.findById(slo.getServiceId())
                .map(MonitoredService::getName).orElse(null);
        return SloResponse.from(slo, serviceName, measure(slo, LocalDateTime.now()));
    }

    private void validate(SliType type, Long latencyThresholdMs, int windowDays) {
        if (type == SliType.LATENCY && latencyThresholdMs == null) {
            throw ApiException.badRequest("Gecikme SLO'su için latencyThresholdMs zorunludur.");
        }
        if (windowDays > maxWindowDays) {
            throw ApiException.badRequest("Ölçüm penceresi, kontrol geçmişinin saklanma süresini ("
                    + maxWindowDays + " gün) aşamaz.");
        }
    }

    private SloDefinition find(Long id) {
        return sloRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("SLO bulunamadı."));
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
