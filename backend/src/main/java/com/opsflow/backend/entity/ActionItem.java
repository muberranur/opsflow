package com.opsflow.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.LocalDate;

/**
 * Post-mortem'den çıkan takip aksiyonu.
 */
@Embeddable
public class ActionItem {

    @Column(nullable = false, length = 500)
    private String description;

    private Long ownerId;

    private LocalDate dueDate;

    @Column(nullable = false)
    private boolean done;

    protected ActionItem() {
    }

    public ActionItem(String description, Long ownerId, LocalDate dueDate, boolean done) {
        this.description = description;
        this.ownerId = ownerId;
        this.dueDate = dueDate;
        this.done = done;
    }

    public String getDescription() {
        return description;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public boolean isDone() {
        return done;
    }
}
