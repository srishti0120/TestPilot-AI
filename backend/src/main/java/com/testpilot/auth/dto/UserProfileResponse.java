package com.testpilot.auth.dto;

import com.testpilot.auth.Role;

import java.time.Instant;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String email,
        String fullName,
        Role role,
        Instant createdAt
) {
}
