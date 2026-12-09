package com.opsflow.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "post_mortems")
public class PostMortem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private Long incidentId;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String impact;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String rootCause;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String resolution;

    @Column(columnDefinition = "TEXT")
    private String lessonsLearned;

    @ElementCollection
    @CollectionTable(name = "post_mortem_action_items",
            joinColumns = @JoinColumn(name = "post_mortem_id"))
    @OrderColumn(name = "position")
    private List<ActionItem> actionItems = new ArrayList<>();

    @Column(updatable = false)
    private Long createdBy;

    private Long updatedBy;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected PostMortem() {
    }

    public PostMortem(Long incidentId, Long createdBy) {
        this.incidentId = incidentId;
        this.createdBy = createdBy;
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

    public void update(String summary, String impact, String rootCause, String resolution,
                       String lessonsLearned, List<ActionItem> actionItems, Long updatedBy) {
        this.summary = summary;
        this.impact = impact;
        this.rootCause = rootCause;
        this.resolution = resolution;
        this.lessonsLearned = lessonsLearned;
        this.actionItems.clear();
        this.actionItems.addAll(actionItems);
        this.updatedBy = updatedBy;
        // Yalnızca liste değiştiğinde de updatedAt güncellensin
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getIncidentId() {
        return incidentId;
    }

    public String getSummary() {
        return summary;
    }

    public String getImpact() {
        return impact;
    }

    public String getRootCause() {
        return rootCause;
    }

    public String getResolution() {
        return resolution;
    }

    public String getLessonsLearned() {
        return lessonsLearned;
    }

    public List<ActionItem> getActionItems() {
        return actionItems;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
