package com.aniket.supportdesk.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class StatusUpdateRequest {

    @NotBlank(message = "Status is required")
    @Pattern(
            regexp = "OPEN|ASSIGNED|IN_PROGRESS|RESOLVED|CLOSED|REOPENED",
            message = "Status must be OPEN, ASSIGNED, IN_PROGRESS, RESOLVED, CLOSED, or REOPENED"
    )
    private String status;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}