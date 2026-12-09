package com.opsflow.backend.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IncidentTest {

    private Incident newIncident() {
        return new Incident("DB down", null, IncidentStatus.OPEN, IncidentPriority.HIGH);
    }

    @Test
    void resolvingSetsResolvedAt() {
        Incident incident = newIncident();

        incident.changeStatus(IncidentStatus.RESOLVED);

        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(incident.getResolvedAt()).isNotNull();
    }

    @Test
    void closingAfterResolveKeepsOriginalResolvedAt() {
        Incident incident = newIncident();
        incident.changeStatus(IncidentStatus.RESOLVED);
        var resolvedAt = incident.getResolvedAt();

        incident.changeStatus(IncidentStatus.CLOSED);

        assertThat(incident.getResolvedAt()).isEqualTo(resolvedAt);
    }

    @Test
    void reopeningClearsResolvedAt() {
        Incident incident = newIncident();
        incident.changeStatus(IncidentStatus.RESOLVED);

        incident.changeStatus(IncidentStatus.IN_PROGRESS);

        assertThat(incident.getResolvedAt()).isNull();
    }

    @Test
    void acknowledgingDoesNotSetResolvedAt() {
        Incident incident = newIncident();

        incident.changeStatus(IncidentStatus.ACKNOWLEDGED);

        assertThat(incident.getResolvedAt()).isNull();
    }
}
