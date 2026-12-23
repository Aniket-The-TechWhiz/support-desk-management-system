package com.aniket.supportdesk.dto.response;

import java.time.LocalDateTime;

public record TicketResponse(
        Long id,
        String ticketNumber,
        String title,
        String description,
        String priority,
        String status,
        Long categoryId,
        String categoryName,
        Long createdById,
        String createdByName,
        Long assignedToId,
        String assignedToName,
        boolean overdue,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long version
) {
}
