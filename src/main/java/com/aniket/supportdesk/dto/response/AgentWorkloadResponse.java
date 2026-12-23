package com.aniket.supportdesk.dto.response;

public record AgentWorkloadResponse(
        Long agentId,
        String name,
        String email,
        boolean active,
        long activeTickets,
        long resolvedTickets,
        Double averageResolutionHours,
        Double averageRating
) {
}
