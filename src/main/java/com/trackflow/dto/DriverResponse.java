package com.trackflow.dto;

import com.trackflow.entity.User;

public record DriverResponse(Long id, String username, String fullName) {

    public static DriverResponse from(User user) {
        return new DriverResponse(user.getId(), user.getUsername(), user.getFullName());
    }
}
