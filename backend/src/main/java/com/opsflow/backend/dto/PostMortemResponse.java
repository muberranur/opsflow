package com.opsflow.backend.dto;

import com.opsflow.backend.entity.ActionItem;
import com.opsflow.backend.entity.PostMortem;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Post-mortem ve incident zaman çizelgesi birlikte döner (RCA raporu için tek istek yeterli).
 */
public record PostMortemResponse(
        Long id,
        IncidentResponse incident,
        String summary,
        String impact,
        String rootCause,
        String resolution,
        String lessonsLearned,
        List<ActionItemResponse> actionItems,
        List<IncidentUpdateResponse> timeline,
        Long createdBy,
        Long updatedBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public record ActionItemResponse(String description, Long ownerId, LocalDate dueDate,
                                     boolean done) {

        static ActionItemResponse from(ActionItem item) {
            return new ActionItemResponse(item.getDescription(), item.getOwnerId(),
                    item.getDueDate(), item.isDone());
        }
    }

    public static PostMortemResponse from(PostMortem postMortem, IncidentResponse incident,
                                          List<IncidentUpdateResponse> timeline) {
        return new PostMortemResponse(
                postMortem.getId(),
                incident,
                postMortem.getSummary(),
                postMortem.getImpact(),
                postMortem.getRootCause(),
                postMortem.getResolution(),
                postMortem.getLessonsLearned(),
                postMortem.getActionItems().stream().map(ActionItemResponse::from).toList(),
                timeline,
                postMortem.getCreatedBy(),
                postMortem.getUpdatedBy(),
                postMortem.getCreatedAt(),
                postMortem.getUpdatedAt()
        );
    }
}
