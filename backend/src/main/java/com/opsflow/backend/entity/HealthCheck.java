package com.opsflow.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Tek bir sağlık kontrolünün sonucu. Değiştirilmez; eski kayıtlar periyodik silinir.
 */
@Entity
@Table(name = "health_checks")
public class HealthCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long serviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private HealthStatus status;

    @Column(updatable = false)
    private Integer httpStatus;

    @Column(updatable = false)
    private Long responseTimeMs;

    @Column(updatable = false, length = 500)
    private String error;

    @Column(nullable = false, updatable = false)
    private LocalDateTime checkedAt;

    protected HealthCheck() {
    }

    public HealthCheck(Long serviceId, HealthStatus status, Integer httpStatus,
                       Long responseTimeMs, String error, LocalDateTime checkedAt) {
        this.serviceId = serviceId;
        this.status = status;
        this.httpStatus = httpStatus;
        this.responseTimeMs = responseTimeMs;
        this.error = error;
        this.checkedAt = checkedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public HealthStatus getStatus() {
        return status;
    }

    public Integer getHttpStatus() {
        return httpStatus;
    }

    public Long getResponseTimeMs() {
        return responseTimeMs;
    }

    public String getError() {
        return error;
    }

    public LocalDateTime getCheckedAt() {
        return checkedAt;
    }
}
