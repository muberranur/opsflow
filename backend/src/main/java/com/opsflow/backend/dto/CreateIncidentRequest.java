
package com.opsflow.backend.dto;

import com.opsflow.backend.entity.IncidentPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public class CreateIncidentRequest {

    @NotBlank(message = "Incident başlığı boş olamaz.")
    @Size(max = 200, message = "Incident başlığı en fazla 200 karakter olabilir.")
    private String title;

    private String description;

    @NotNull(message = "Incident önceliği seçilmelidir.")
    private IncidentPriority priority;

    @Positive(message = "Sorumlu kullanıcı ID'si pozitif olmalıdır.")
    private Long assigneeId;

    // Boş bırakılırsa kaydın oluşturulduğu an kullanılır
    @PastOrPresent(message = "Başlangıç zamanı gelecekte olamaz.")
    private LocalDateTime startedAt;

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

    public IncidentPriority getPriority() {
        return priority;
    }

    public void setPriority(IncidentPriority priority) {
        this.priority = priority;
    }

    public Long getAssigneeId() {
        return assigneeId;
    }

    public void setAssigneeId(Long assigneeId) {
        this.assigneeId = assigneeId;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }
}
