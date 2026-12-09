package com.opsflow.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * İzlenen bir uygulama/servis. (Spring'in @Service anotasyonuyla karışmasın diye
 * sınıf adı MonitoredService.)
 */
@Entity
@Table(name = "monitored_services")
public class MonitoredService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Environment environment;

    @Column(nullable = false, length = 500)
    private String healthUrl;

    @Column(length = 100)
    private String ownerTeam;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean enabled = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private HealthStatus healthStatus = HealthStatus.UNKNOWN;

    private LocalDateTime lastCheckedAt;

    private Long lastResponseTimeMs;

    @Column(length = 500)
    private String lastError;

    @Column(nullable = false)
    private int consecutiveFailures;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected MonitoredService() {
    }

    public MonitoredService(String name, Environment environment, String healthUrl) {
        this.name = name;
        this.environment = environment;
        this.healthUrl = healthUrl;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * Bir sağlık kontrolünün sonucunu uygular. Başarısız kontrollerde ardışık hata
     * sayacı artar, başarılı kontrolde sıfırlanır.
     */
    public void applyCheckResult(HealthStatus status, Long responseTimeMs, String error,
                                 LocalDateTime checkedAt) {
        this.healthStatus = status;
        this.lastResponseTimeMs = responseTimeMs;
        this.lastError = error;
        this.lastCheckedAt = checkedAt;
        this.consecutiveFailures = status == HealthStatus.DOWN ? consecutiveFailures + 1 : 0;
    }

    // Pasife alınan servis izlenmez; durumu bilinmiyor sayılır
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            this.healthStatus = HealthStatus.UNKNOWN;
            this.consecutiveFailures = 0;
        }
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Environment getEnvironment() {
        return environment;
    }

    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    public String getHealthUrl() {
        return healthUrl;
    }

    public void setHealthUrl(String healthUrl) {
        this.healthUrl = healthUrl;
    }

    public String getOwnerTeam() {
        return ownerTeam;
    }

    public void setOwnerTeam(String ownerTeam) {
        this.ownerTeam = ownerTeam;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public HealthStatus getHealthStatus() {
        return healthStatus;
    }

    public LocalDateTime getLastCheckedAt() {
        return lastCheckedAt;
    }

    public Long getLastResponseTimeMs() {
        return lastResponseTimeMs;
    }

    public String getLastError() {
        return lastError;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
