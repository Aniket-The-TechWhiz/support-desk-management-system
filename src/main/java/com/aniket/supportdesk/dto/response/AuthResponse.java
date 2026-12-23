package com.aniket.supportdesk.dto.response;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        ProfileResponse user
) {
}