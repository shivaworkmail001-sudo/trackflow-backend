package com.trackflow.dto;

import com.trackflow.entity.Role;

import java.time.Instant;

public record LoginResponse(String token, Instant expiresAt, String username, String fullName, Role role) {
}
