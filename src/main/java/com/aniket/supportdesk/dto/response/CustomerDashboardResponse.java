package com.aniket.supportdesk.dto.response;

public record CustomerDashboardResponse(
        long totalTickets,
        long openTickets,
        long resolvedTickets,
        long awaitingYourAction
) {
}
