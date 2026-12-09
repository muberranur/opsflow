package com.opsflow.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "slo_definitions")
public class SloDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long serviceId;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SliType sliType;

    // Ör. 99.5 (%)
    @Column(nullable = false)
    private double targetPercent;

    @Column(nullable = false)
    private int windowDays;

    private Long latencyThresholdMs;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected SloDefinition() {
    }

    public SloDefinition(Long serviceId, String name, SliType sliType, double targetPercent,
                         int windowDays, Long latencyThresholdMs, String description) {
        this.serviceId = serviceId;
        this.name = name;
        this.sliType = sliType;
        this.targetPercent = targetPercent;
        this.windowDays = windowDays;
        this.latencyThresholdMs = latencyThresholdMs;
        this.description = description;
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

    public Long getId() {
        return id;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public SliType getSliType() {
        return sliType;
    }

    public void setSliType(SliType sliType) {
        this.sliType = sliType;
    }

    public double getTargetPercent() {
        return targetPercent;
    }

    public void setTargetPercent(double targetPercent) {
        this.targetPercent = targetPercent;
    }

    public int getWindowDays() {
        return windowDays;
    }

    public void setWindowDays(int windowDays) {
        this.windowDays = windowDays;
    }

    public Long getLatencyThresholdMs() {
        return latencyThresholdMs;
    }

    public void setLatencyThresholdMs(Long latencyThresholdMs) {
        this.latencyThresholdMs = latencyThresholdMs;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
