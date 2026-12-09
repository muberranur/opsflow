package com.opsflow.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Incident zaman çizelgesindeki bir kayıt. Değiştirilemez.
 */
@Entity
@Table(name = "incident_updates")
public class IncidentUpdate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long incidentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private IncidentUpdateType type;

    @Column(nullable = false, updatable = false, length = 4000)
    private String message;

    @Column(updatable = false)
    private Long authorId;

    @Column(updatable = false, length = 254)
    private String authorEmail;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected IncidentUpdate() {
    }

    public IncidentUpdate(Long incidentId, IncidentUpdateType type, String message,
                          Long authorId, String authorEmail) {
        this.incidentId = incidentId;
        this.type = type;
        this.message = message;
        this.authorId = authorId;
        this.authorEmail = authorEmail;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getIncidentId() {
        return incidentId;
    }

    public IncidentUpdateType getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public String getAuthorEmail() {
        return authorEmail;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
