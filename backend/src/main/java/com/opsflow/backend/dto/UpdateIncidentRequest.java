
package com.opsflow.backend.dto;

import com.opsflow.backend.entity.IncidentPriority;
import com.opsflow.backend.entity.IncidentStatus;

public class UpdateIncidentRequest {

    private String title;
    private String description;
    private IncidentStatus status;
    private IncidentPriority priority;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }

    public IncidentPriority getPriority() {
        return priority;
    }

    public void setPriority(IncidentPriority priority) {
        this.priority = priority;
    }
}
