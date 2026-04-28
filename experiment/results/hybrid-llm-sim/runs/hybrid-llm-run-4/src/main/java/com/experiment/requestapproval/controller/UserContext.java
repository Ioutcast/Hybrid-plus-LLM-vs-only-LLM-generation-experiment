package com.experiment.requestapproval.controller;

import com.experiment.requestapproval.domain.Role;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class UserContext {

    private final UUID userId;
    private final Set<Role> roles;

    public UserContext(UUID userId, Set<Role> roles) {
        this.userId = userId;
        this.roles = roles;
    }

    public static UserContext fromHeaders(String userIdHeader, String rolesHeader) {
        if (userIdHeader == null || userIdHeader.isBlank()) {
            throw new IllegalArgumentException("X-User-Id required");
        }
        UUID userId = UUID.fromString(userIdHeader.trim());
        Set<Role> roles;
        if (rolesHeader == null || rolesHeader.isBlank()) {
            roles = Set.of();
        } else {
            roles = Arrays.stream(rolesHeader.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(Role::valueOf)
                    .collect(Collectors.toSet());
        }
        return new UserContext(userId, roles);
    }

    public UUID getUserId() {
        return userId;
    }

    public Set<Role> getRoles() {
        return roles;
    }
}
