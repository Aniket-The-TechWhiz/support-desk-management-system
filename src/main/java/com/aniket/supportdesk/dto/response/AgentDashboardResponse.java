package com.aniket.supportdesk.dto.response;

public record AgentDashboardResponse(
        long activeTickets,
        long awaitingAcceptance,
        long highPriorityTickets,
        long resolvedTickets,
        long unassignedQueue,
        Double averageResolutionHours,
        Double averageRating
) {
}
