package com.example.demo.service;

import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SystemResident {
    private final UserRepository users;
    private final String username;

    public SystemResident(UserRepository users, @Value("${app.admin.username:admin}") String username) {
        this.users = users;
        this.username = username;
    }

    public long idOrZero() {
        return users.findTop2ByName(username).stream()
                .filter(user -> username.equalsIgnoreCase(user.getName()) && "ADMIN".equals(user.getRole()))
                .map(user -> user.getResidentId()).filter(java.util.Objects::nonNull)
                .findFirst().orElse(0L);
    }

    public void requireResident(long id) {
        if (id == idOrZero()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hồ sơ quản trị hệ thống không dùng cho nghiệp vụ cư trú.");
        }
    }
}
