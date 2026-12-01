package com.example.demo.security;

import java.security.Principal;

public record AccountPrincipal(Long userId, Long residentId, String username, String role, boolean active)
        implements Principal {
    @Override
    public String getName() {
        return username;
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
