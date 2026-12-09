package com.example.demo;

import com.example.demo.service.JwtService;
import org.springframework.jdbc.core.JdbcTemplate;

final class TestTokens {
    private TestTokens() {}

    static String tokenFor(JwtService jwt, JdbcTemplate jdbc, String username, String role) {
        return jdbc.queryForObject("SELECT id, name, password FROM users WHERE name = ?",
                (row, index) -> jwt.generateToken(row.getString("name"), role,
                        jwt.credentialStamp(row.getLong("id"), row.getString("password"))), username);
    }
}
