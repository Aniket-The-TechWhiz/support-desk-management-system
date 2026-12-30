package com.aniket.supportdesk.dto.response;

import java.time.LocalDateTime;

public record TicketDetailResponse(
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
        LocalDateTime slaDueAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime resolvedAt,
        LocalDateTime closedAt,
        LocalDateTime withdrawnAt,
        Integer rating,
        String ratingComment,
        Long version
) {
}
