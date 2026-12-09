package com.opsflow.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddIncidentNoteRequest(
        @NotBlank(message = "Not boş olamaz.")
        @Size(max = 4000, message = "Not en fazla 4000 karakter olabilir.")
        String note
) {
}
