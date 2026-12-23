package com.aniket.supportdesk.dto.response;

import java.time.LocalDateTime;

public record UserSummaryResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String role,
        Boolean active,
        LocalDateTime createdAt
) {
}
