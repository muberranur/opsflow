package com.opsflow.backend.config;

import com.opsflow.backend.dto.AddIncidentNoteRequest;
import com.opsflow.backend.dto.CreateBackupRecordRequest;
import com.opsflow.backend.dto.CreateIncidentFromAlertRequest;
import com.opsflow.backend.dto.CreateIncidentRequest;
import com.opsflow.backend.dto.CreateServiceRequest;
import com.opsflow.backend.dto.CreateSloRequest;
import com.opsflow.backend.dto.CreateUserRequest;
import com.opsflow.backend.dto.PostMortemRequest;
import com.opsflow.backend.dto.PostMortemRequest.ActionItemRequest;
import com.opsflow.backend.dto.UpdateBackupRecordRequest;
import com.opsflow.backend.dto.UpdateIncidentRequest;
import com.opsflow.backend.dto.UpdateServiceRequest;
import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.AlertSource;
import com.opsflow.backend.entity.BackupStatus;
import com.opsflow.backend.entity.Environment;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.IncidentPriority;
import com.opsflow.backend.entity.IncidentStatus;
import com.opsflow.backend.entity.Role;
import com.opsflow.backend.entity.SliType;
import com.opsflow.backend.repository.MonitoredServiceRepository;
import com.opsflow.backend.repository.UserRepository;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.BackupService;
import com.opsflow.backend.service.IncidentService;
import com.opsflow.backend.service.PostMortemService;
import com.opsflow.backend.service.ServiceCatalogService;
import com.opsflow.backend.service.SloService;
import com.opsflow.backend.service.UserService;
import com.opsflow.backend.service.alert.AlertService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Random;

/**
 * Canlı demo verisi (opsflow.demo.enabled=true).
 *
 * İlk açılışta (veritabanında hiç servis yokken) gerçekçi bir operasyon ekibi tablosu
 * kurar: kullanıcılar, izlenen servisler, son 3 günün sağlık kontrolü geçmişi, alarmlar,
 * farklı aşamalarda incident'lar, post-mortem'ler, SLO'lar ve yedek kayıtları.
 *
 * Kayıtlar mümkün olduğunca uygulamanın kendi servisleri üzerinden oluşturulur; böylece
 * iş kuralları ve audit kayıtları da gerçek kullanımdaki gibi işler. Yalnızca geçmiş
 * zamanlar (ör. "3 gün önce çözüldü") JDBC ile geriye alınır.
 *
 * Demo servislerinden ikisi bilerek sorunludur (httpbin): biri 503 döner (DOWN, kritik
 * alarm), diğeri 2 sn gecikir (DEGRADED). Böylece alarm akışı canlı olarak görülür.
 */
@Component
@Order(2)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final Duration HISTORY = Duration.ofDays(3);
    private static final Duration HISTORY_STEP = Duration.ofMinutes(10);

    private final DemoProperties demo;
    private final UserRepository userRepository;
    private final UserService userService;
    private final MonitoredServiceRepository serviceRepository;
    private final ServiceCatalogService serviceCatalog;
    private final IncidentService incidentService;
    private final PostMortemService postMortemService;
    private final AlertService alertService;
    private final SloService sloService;
    private final BackupService backupService;
    private final JdbcTemplate jdbc;

    private final SecureRandom secureRandom = new SecureRandom();

    public DemoDataSeeder(DemoProperties demo,
                          UserRepository userRepository,
                          UserService userService,
                          MonitoredServiceRepository serviceRepository,
                          ServiceCatalogService serviceCatalog,
                          IncidentService incidentService,
                          PostMortemService postMortemService,
                          AlertService alertService,
                          SloService sloService,
                          BackupService backupService,
                          JdbcTemplate jdbc) {
        this.demo = demo;
        this.userRepository = userRepository;
        this.userService = userService;
        this.serviceRepository = serviceRepository;
        this.serviceCatalog = serviceCatalog;
        this.incidentService = incidentService;
        this.postMortemService = postMortemService;
        this.alertService = alertService;
        this.sloService = sloService;
        this.backupService = backupService;
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {

        if (!demo.enabled()) {
            return;
        }

        CurrentUser demoUser = ensureUser("Demo Kullanıcı", demo.email(), Role.OPERATOR);

        if (serviceRepository.count() > 0) {
            log.info("Demo modu açık; veri zaten var, örnek veri yüklenmedi.");
            return;
        }

        log.info("Demo modu açık; örnek veri yükleniyor...");

        CurrentUser deniz = ensureUser("Deniz Kaya", "deniz.kaya@opsflow.dev", Role.ADMIN);
        CurrentUser ece = ensureUser("Ece Demir", "ece.demir@opsflow.dev", Role.OPERATOR);
        ensureUser("Can Arslan", "can.arslan@opsflow.dev", Role.VIEWER);

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);

        // ---- İzlenen servisler -------------------------------------------------------
        String selfUrl = demo.selfUrl().replaceAll("/+$", "");
        long api = createService(deniz, "opsflow-api", Environment.PRODUCTION, selfUrl + "/api/health",
                "Platform", "OpsFlow'un kendi API'si (Spring Boot).");
        long github = createService(deniz, "github-api", Environment.PRODUCTION, "https://www.githubstatus.com/api/v2/status.json",
                "Platform", "Dış bağımlılık: GitHub (CI/CD entegrasyonu); resmi durum sayfası izlenir.");
        long edge = createService(deniz, "cloudflare-edge", Environment.PRODUCTION,
                "https://www.cloudflare.com/cdn-cgi/trace", "Network", "CDN / edge katmanı.");
        long payments = createService(deniz, "payment-gateway", Environment.STAGING, "https://httpbin.org/status/503",
                "Payments", "Ödeme sağlayıcısının sandbox ortamı. Demo: bilerek HTTP 503 döner (DOWN).");
        long search = createService(deniz, "search-service", Environment.STAGING, "https://httpbin.org/delay/2",
                "Search", "Ürün arama servisi. Demo: bilerek 2 sn gecikir (DEGRADED).");
        long legacy = createService(deniz, "legacy-reports", Environment.DEVELOPMENT, "https://example.com",
                "Data", "Eski raporlama servisi; taşındığı için izleme dışı.");
        serviceCatalog.updateService(legacy,
                new UpdateServiceRequest(null, null, null, null, null, false), deniz);

        // Sağlık kontrolü geçmişi (SLO ve grafikler ilk ziyarette dolu görünsün)
        LocalDateTime dbOutageStart = now.minusDays(3).plusHours(4);
        LocalDateTime dbOutageEnd = dbOutageStart.plusMinutes(40);
        LocalDateTime paymentsDownSince = now.minusMinutes(25);
        LocalDateTime searchSlowSince = now.minusHours(2);

        seedHistory(api, now, 1, (t, r) -> t.isAfter(dbOutageStart) && t.isBefore(dbOutageEnd)
                ? down(503, "HTTP 503") : healthy(60 + r.nextInt(120)));
        seedHistory(github, now, 2, (t, r) -> r.nextInt(100) == 0 ? degraded(1100 + r.nextInt(600))
                : healthy(150 + r.nextInt(250)));
        seedHistory(edge, now, 3, (t, r) -> healthy(30 + r.nextInt(90)));
        seedHistory(payments, now, 4, (t, r) -> t.isAfter(paymentsDownSince)
                ? down(503, "HTTP 503") : healthy(200 + r.nextInt(200)));
        seedHistory(search, now, 5, (t, r) -> t.isAfter(searchSlowSince)
                ? degraded(2050 + r.nextInt(400)) : healthy(300 + r.nextInt(400)));

        // ---- Alarmlar (Prometheus kaynaklı; sağlık kontrolü alarmları canlı oluşur) ---
        var searchLatency = alertService.raise("prometheus:demo-search-latency", AlertSource.PROMETHEUS,
                AlertSeverity.WARNING, "search-service p95 gecikmesi 2 saniyenin üzerinde",
                "p95 > 2s (son 10 dk). Etiketler: {alertname=HighRequestLatency, service=search-service}",
                search, searchSlowSince.plusMinutes(5));
        alertService.raise("prometheus:demo-host-memory", AlertSource.PROMETHEUS, AlertSeverity.WARNING,
                "Sunucu bellek kullanımı %90'ın üzerinde",
                "node_memory kullanımı %91 (15 dk). Etiketler: {alertname=HostHighMemory, instance=node-exporter}",
                null, now.minusMinutes(35));
        alertService.raise("prometheus:demo-backup-too-old", AlertSource.PROMETHEUS, AlertSeverity.CRITICAL,
                "26 saattir başarılı yedek yok (opsflow-postgres)",
                "Etiketler: {alertname=BackupTooOld, target=opsflow-postgres}",
                null, now.minusDays(2).withHour(4).withMinute(0));
        alertService.resolveIfActive("prometheus:demo-backup-too-old", now.minusDays(1).withHour(2).withMinute(9));

        // ---- Incident'lar -------------------------------------------------------------

        // 1) Alarmdan açılmış, üzerinde çalışılan incident
        long searchIncident = alertService.createIncident(searchLatency.getId(),
                new CreateIncidentFromAlertRequest("Arama servisinde yüksek gecikme",
                        IncidentPriority.MEDIUM, ece.id()), ece).id();
        update(searchIncident, ece, IncidentStatus.IN_PROGRESS,
                "Grafana'da yalnızca /search uç noktasında yavaşlama var; diğer uç noktalar normal.");
        note(searchIncident, ece, "Yavaş sorgu bulundu: filtreli aramada tam tablo taraması. "
                + "Staging'de indeks eklenerek deneniyor.");
        // Zaman çizelgesi: açıldı, atandı, IN_PROGRESS + not, not
        backdate(searchIncident, searchSlowSince.plusMinutes(5), Duration.ofSeconds(5),
                Duration.ofMinutes(6), Duration.ofSeconds(1), Duration.ofMinutes(25));

        // 2) Yeni açılmış kritik incident
        long paymentsIncident = createIncident(demoUser, "Ödeme sağlayıcısı HTTP 503 dönüyor",
                "payment-gateway sağlık kontrolleri art arda başarısız. Checkout akışı staging'de test edilemiyor.",
                IncidentPriority.CRITICAL, demoUser.id(), paymentsDownSince);
        update(paymentsIncident, demoUser, IncidentStatus.ACKNOWLEDGED,
                "Sağlayıcının durum sayfasında planlı bakım duyurusu yok; destek kaydı açıldı.");
        // açıldı, atandı, ACKNOWLEDGED + not
        backdate(paymentsIncident, paymentsDownSince.plusMinutes(2), Duration.ofSeconds(5),
                Duration.ofMinutes(7), Duration.ofSeconds(1));

        // 3) Çözülmüş, post-mortem'i yazılmış incident
        long dbIncident = createIncident(deniz, "Veritabanı bağlantı havuzu tükendi",
                "opsflow-api isteklerine 503 dönüyor; loglarda 'Connection is not available, request timed out'.",
                IncidentPriority.HIGH, deniz.id(), dbOutageStart);
        update(dbIncident, deniz, IncidentStatus.IN_PROGRESS,
                "HikariCP bekleyen bağlantı sayısı 30'un üzerinde. Uzun süren rapor sorgusu bağlantıları tutuyor.");
        note(dbIncident, deniz, "Rapor işi durduruldu; bağlantılar serbest kaldı, 5xx oranı düşüyor.");
        update(dbIncident, deniz, IncidentStatus.RESOLVED,
                "Servis normale döndü. Rapor sorgusuna 30 sn zaman aşımı eklendi.");
        update(dbIncident, deniz, IncidentStatus.CLOSED, null);
        postMortemService.save(dbIncident, new PostMortemRequest(
                "Rapor sorgusu bağlantı havuzunu 40 dakika boyunca doldurdu.",
                "opsflow-api 40 dakika boyunca isteklerin yaklaşık %60'ına 503 döndü. Veri kaybı yok.",
                "Gece çalışan rapor işi index kullanmayan bir sorguyla tüm bağlantıları uzun süre tuttu; "
                        + "sorguda zaman aşımı yoktu.",
                "Rapor işi durduruldu, sorguya zaman aşımı ve index eklendi, rapor işi ayrı bir okuma "
                        + "replikasına taşındı.",
                "Toplu işler kullanıcı trafiğiyle aynı bağlantı havuzunu paylaşmamalı. "
                        + "Havuz doluluğu için erken uyarı alarmı gerekli.",
                List.of(
                        new ActionItemRequest("Rapor sorgularına statement_timeout ekle", deniz.id(),
                                LocalDate.now().minusDays(1), true),
                        new ActionItemRequest("hikaricp_connections_pending için Prometheus alarmı yaz",
                                ece.id(), LocalDate.now().plusDays(4), false),
                        new ActionItemRequest("Raporları okuma replikasına taşı", deniz.id(),
                                LocalDate.now().plusDays(14), false))), deniz);
        // açıldı, atandı, IN_PROGRESS + not, not, RESOLVED + not, CLOSED (ertesi gün)
        backdate(dbIncident, dbOutageStart.plusMinutes(3), Duration.ofSeconds(5), Duration.ofMinutes(4),
                Duration.ofSeconds(1), Duration.ofMinutes(21), Duration.ofMinutes(12), Duration.ofSeconds(1),
                Duration.ofHours(20));

        // 4) Kapatılmış, daha eski incident
        LocalDateTime corsStart = now.minusDays(6).withHour(9).withMinute(12);
        long corsIncident = createIncident(ece, "Panel API'ye erişemiyor (CORS hatası)",
                "Yeni frontend adresi yayına alındıktan sonra tarayıcı istekleri CORS nedeniyle reddediliyor.",
                IncidentPriority.MEDIUM, ece.id(), corsStart);
        update(corsIncident, ece, IncidentStatus.RESOLVED,
                "CORS_ALLOWED_ORIGINS'e yeni adres eklendi ve backend yeniden başlatıldı.");
        postMortemService.save(corsIncident, new PostMortemRequest(
                "Yayın kontrol listesinde CORS adımı yoktu.",
                "Panel 26 dakika kullanılamadı; API ve izleme etkilenmedi.",
                "Frontend adresi değişti ancak backend'in izinli kaynak listesi güncellenmedi.",
                "İzinli kaynak listesi güncellendi.",
                null,
                List.of(new ActionItemRequest("Yayın kontrol listesine CORS doğrulaması ekle", ece.id(),
                        LocalDate.now().minusDays(3), true))), ece);
        // açıldı, atandı, RESOLVED + not
        backdate(corsIncident, corsStart.plusMinutes(4), Duration.ofSeconds(5), Duration.ofMinutes(26),
                Duration.ofSeconds(1));

        // 5) Kimseye atanmamış, düşük öncelikli incident
        long diskIncident = createIncident(ece, "Staging sunucusunda disk kullanımı %85",
                "Log dosyaları büyüyor; rotasyon ayarı kontrol edilmeli.", IncidentPriority.LOW, null,
                now.minusHours(5));
        backdate(diskIncident, now.minusHours(5), Duration.ofMinutes(1));

        // ---- SLO'lar --------------------------------------------------------------------
        slo(deniz, api, "API erişilebilirliği", SliType.AVAILABILITY, 99.0, 7, null,
                "OpsFlow API'si sağlık kontrollerine yanıt veriyor mu?");
        slo(deniz, github, "GitHub API erişilebilirliği", SliType.AVAILABILITY, 99.5, 7, null, null);
        slo(deniz, edge, "Edge yanıt süresi", SliType.LATENCY, 99.0, 7, 800L, "Kontrollerin %99'u 800 ms altında.");
        slo(deniz, payments, "Ödeme erişilebilirliği", SliType.AVAILABILITY, 99.9, 30, null, null);
        slo(deniz, search, "Arama yanıt süresi", SliType.LATENCY, 95.0, 7, 1000L,
                "Kontrollerin %95'i 1 sn altında.");

        // ---- Yedekler -------------------------------------------------------------------
        seedBackups(deniz, now);

        log.info("Demo verisi yüklendi. Demo girişi: POST /api/auth/demo ({})", demo.email());
    }

    // ---------------------------------------------------------------------------------

    private CurrentUser ensureUser(String name, String email, Role role) {
        return userRepository.findByEmail(UserService.normalizeEmail(email))
                .map(u -> new CurrentUser(u.getId(), u.getEmail()))
                .orElseGet(() -> {
                    // Demo hesaplarının şifresi rastgeledir; giriş yalnızca /api/auth/demo ile yapılır
                    var created = userService.createUser(
                            new CreateUserRequest(name, email, randomPassword(), role), null);
                    return new CurrentUser(created.id(), created.email());
                });
    }

    private String randomPassword() {
        byte[] bytes = new byte[24];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private long createService(CurrentUser actor, String name, Environment env, String url,
                               String team, String description) {
        return serviceCatalog.createService(new CreateServiceRequest(name, env, url, team, description), actor).id();
    }

    private long createIncident(CurrentUser actor, String title, String description,
                                IncidentPriority priority, Long assigneeId, LocalDateTime startedAt) {
        CreateIncidentRequest request = new CreateIncidentRequest();
        request.setTitle(title);
        request.setDescription(description);
        request.setPriority(priority);
        request.setAssigneeId(assigneeId);
        request.setStartedAt(startedAt);
        return incidentService.createIncident(request, actor).id();
    }

    private void update(long incidentId, CurrentUser actor, IncidentStatus status, String note) {
        UpdateIncidentRequest request = new UpdateIncidentRequest();
        request.setStatus(status);
        request.setNote(note);
        incidentService.updateIncident(incidentId, request, actor);
    }

    private void note(long incidentId, CurrentUser actor, String note) {
        incidentService.addNote(incidentId, new AddIncidentNoteRequest(note), actor);
    }

    private void slo(CurrentUser actor, long serviceId, String name, SliType type, double target,
                     int windowDays, Long latencyMs, String description) {
        sloService.create(new CreateSloRequest(serviceId, name, type, target, windowDays, latencyMs,
                description), actor);
    }

    /**
     * Incident'ı ve zaman çizelgesini geçmişe taşır: ilk kayıt {@code createdAt} anında,
     * sonrakiler sırasıyla verilen aralıklarla. Çözüm zamanı, durumu RESOLVED/CLOSED yapan
     * ilk kaydın zamanı olur.
     */
    private void backdate(long incidentId, LocalDateTime createdAt, Duration... gaps) {
        List<Long> updateIds = jdbc.queryForList(
                "SELECT id FROM incident_updates WHERE incident_id = ? ORDER BY id", Long.class, incidentId);

        LocalDateTime time = createdAt;
        for (int i = 0; i < updateIds.size(); i++) {
            if (i > 0) {
                time = time.plus(i - 1 < gaps.length ? gaps[i - 1] : Duration.ofMinutes(1));
            }
            jdbc.update("UPDATE incident_updates SET created_at = ? WHERE id = ?", ts(time), updateIds.get(i));
        }

        jdbc.update("""
                UPDATE incidents SET created_at = ?, updated_at = ?,
                  resolved_at = CASE WHEN resolved_at IS NULL THEN NULL ELSE (
                    SELECT MIN(u.created_at) FROM incident_updates u
                    WHERE u.incident_id = ? AND u.type = 'STATUS_CHANGE'
                      AND (u.message LIKE '%-> RESOLVED' OR u.message LIKE '%-> CLOSED')) END
                WHERE id = ?""", ts(createdAt), ts(time), incidentId, incidentId);

        jdbc.update("UPDATE post_mortems SET created_at = ?, updated_at = ? WHERE incident_id = ?",
                ts(time), ts(time), incidentId);
    }

    private void seedBackups(CurrentUser actor, LocalDateTime now) {
        long size = 18_400_000;
        Long restoreTested = null;
        for (int daysAgo = 6; daysAgo >= 0; daysAgo--) {
            LocalDateTime start = now.toLocalDate().minusDays(daysAgo).atTime(2, 0);
            if (start.isAfter(now)) {
                continue;
            }
            boolean failed = daysAgo == 2;
            size += 150_000 + daysAgo * 7_000L;
            var record = backupService.record(new CreateBackupRecordRequest("opsflow-postgres",
                    failed ? BackupStatus.FAILED : BackupStatus.SUCCEEDED, start,
                    start.plusSeconds(failed ? 31 : 40 + daysAgo),
                    failed ? null : size,
                    failed ? null : "/backups/opsflow-" + start.toLocalDate() + ".dump",
                    failed ? "pg_dump: error: connection to server failed: timeout expired" : null), actor);
            if (daysAgo == 1) {
                restoreTested = record.id();
            }
        }
        if (restoreTested != null) {
            backupService.update(restoreTested, new UpdateBackupRecordRequest(null, null, null, null, true,
                    "Geçici veritabanına geri yüklendi: 9 tablo, 8 migration doğrulandı, süre 14 sn."), actor);
        }
        backupService.record(new CreateBackupRecordRequest("grafana-data", BackupStatus.SUCCEEDED,
                now.toLocalDate().minusDays(3).atTime(3, 0), now.toLocalDate().minusDays(3).atTime(3, 0, 12),
                4_200_000L, "/backups/grafana-data.tar.gz", null), actor);
    }

    // ---- Sağlık kontrolü geçmişi --------------------------------------------------------

    private record Sample(HealthStatus status, Integer httpStatus, long responseMs, String error) {
    }

    private interface SampleFn {
        Sample at(LocalDateTime time, Random random);
    }

    private static Sample healthy(long ms) {
        return new Sample(HealthStatus.HEALTHY, 200, ms, null);
    }

    private static Sample degraded(long ms) {
        return new Sample(HealthStatus.DEGRADED, 200, ms, null);
    }

    private static Sample down(int httpStatus, String error) {
        return new Sample(HealthStatus.DOWN, httpStatus, 180, error);
    }

    private void seedHistory(long serviceId, LocalDateTime now, long seed, SampleFn fn) {
        Random random = new Random(seed);
        List<Object[]> rows = new ArrayList<>();
        Sample last = null;
        LocalDateTime lastTime = null;
        int failures = 0;

        for (LocalDateTime t = now.minus(HISTORY); !t.isAfter(now); t = t.plus(HISTORY_STEP)) {
            last = fn.at(t, random);
            lastTime = t;
            failures = last.status() == HealthStatus.DOWN ? failures + 1 : 0;
            rows.add(new Object[]{serviceId, last.status().name(), last.httpStatus(), last.responseMs(),
                    last.error(), ts(t)});
        }

        jdbc.batchUpdate("""
                INSERT INTO health_checks (service_id, status, http_status, response_time_ms, error, checked_at)
                VALUES (?, ?, ?, ?, ?, ?)""", rows);

        // Gerçek kontroller başlayana kadar panel "bilinmiyor" göstermesin.
        // Ardışık hata sayısı 1'de bırakılır: ilk gerçek DOWN kontrolü alarmı tetikler.
        jdbc.update("""
                UPDATE monitored_services SET health_status = ?, last_checked_at = ?, last_response_time_ms = ?,
                  last_error = ?, consecutive_failures = ? WHERE id = ?""",
                last.status().name(), ts(lastTime), last.responseMs(), last.error(), Math.min(failures, 1),
                serviceId);
    }

    private static Timestamp ts(LocalDateTime time) {
        return Timestamp.valueOf(time);
    }
}
