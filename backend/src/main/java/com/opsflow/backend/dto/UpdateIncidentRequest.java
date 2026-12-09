
package com.opsflow.backend.dto;

import com.opsflow.backend.entity.IncidentPriority;
import com.opsflow.backend.entity.IncidentStatus;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * PATCH isteği: yalnızca gönderilen (null olmayan) alanlar güncellenir.
 */
public class UpdateIncidentRequest {

    @Size(max = 200, message = "Incident başlığı en fazla 200 karakter olabilir.")
    @Pattern(regexp = "(?s).*\\S.*", message = "Incident başlığı boş olamaz.")
    private String title;

    private String description;

    private IncidentStatus status;

    private IncidentPriority priority;

    @Positive(message = "Sorumlu kullanıcı ID'si pozitif olmalıdır.")
    private Long assigneeId;

    // İsteğe bağlı: zaman çizelgesine not olarak eklenir (ör. çözüm notu)
    @Size(max = 4000, message = "Not en fazla 4000 karakter olabilir.")
    private String note;

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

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

    public Long getAssigneeId() {
        return assigneeId;
    }

    public void setAssigneeId(Long assigneeId) {
        this.assigneeId = assigneeId;
    }
}
