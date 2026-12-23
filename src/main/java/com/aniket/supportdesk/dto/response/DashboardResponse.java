package com.aniket.supportdesk.dto.response;

import java.util.List;
import java.util.Map;

public record DashboardResponse(
        long totalTickets,
        long openTickets,
        long assignedTickets,
        long inProgressTickets,
        long resolvedTickets,
        long closedTickets,
        long reopenedTickets,
        long unassignedTickets,
        long overdueTickets,
        long totalAgents,
        long activeAgents,
        long totalCustomers,
        Double averageResolutionHours,
        Map<String, Long> ticketsByStatus,
        Map<String, Long> ticketsByPriority,
        List<AgentWorkloadResponse> agentWorkload
) {
}
