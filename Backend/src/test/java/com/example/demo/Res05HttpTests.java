package com.example.demo;

import com.example.demo.service.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Res05HttpTests {
    private static final String API = "/api/admin/resident-statistics";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate http;
    @Autowired private JwtService jwt;

    private final List<String> users = new ArrayList<>();
    private final String prefix = "R5_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

    @AfterEach
    void cleanup() {
        for (String u : users) {
            jdbc.update("DELETE FROM users WHERE name = ?", u);
        }
    }

    @Test
    void enforcesAdminAuthorizationAndReturnsStatistics() {
        ResponseEntity<JsonNode> userRes = http.exchange(
                API, GET, new HttpEntity<>(authHeaders("USER")), JsonNode.class);
        assertThat(userRes.getStatusCode()).isEqualTo(FORBIDDEN);

        ResponseEntity<JsonNode> adminRes = http.exchange(
                API, GET, new HttpEntity<>(authHeaders("ADMIN")), JsonNode.class);
        assertThat(adminRes.getStatusCode()).isEqualTo(OK);
        assertThat(adminRes.getBody().has("totalApartments")).isTrue();
        assertThat(adminRes.getBody().has("activeHouseholds")).isTrue();
        assertThat(adminRes.getBody().has("distinctActiveResidents")).isTrue();
    }

    private HttpHeaders authHeaders(String role) {
        String username = prefix + "-" + role.toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 4);
        jdbc.update("INSERT INTO users (name, password, role, activation) VALUES (?, ?, ?, 1)",
                username, "fixture-not-used-for-login", role);
        users.add(username);
        String token = jwt.generateToken(username, "ROLE_" + role);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }
}
