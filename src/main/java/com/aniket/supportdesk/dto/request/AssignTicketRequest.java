package com.aniket.supportdesk.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class AssignTicketRequest {

    @NotNull(message = "Agent ID is required")
    @Positive(message = "Agent ID must be a positive number")
    private Long agentId;

    public Long getAgentId() {
        return agentId;
    }

    public void setAgentId(Long agentId) {
        this.agentId = agentId;
    }
}
