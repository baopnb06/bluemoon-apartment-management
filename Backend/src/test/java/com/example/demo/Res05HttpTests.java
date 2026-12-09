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

import static com.example.demo.TestTokens.tokenFor;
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

        HttpHeaders admin = authHeaders("ADMIN");
        ResponseEntity<JsonNode> beforeRes = http.exchange(
                API, GET, new HttpEntity<>(admin), JsonNode.class);
        assertThat(beforeRes.getStatusCode()).isEqualTo(OK);
        long beforeDistinct = beforeRes.getBody().get("distinctActiveResidents").asLong();
        long beforeHouseholds = beforeRes.getBody().get("activeHouseholds").asLong();

        // Create 2 households where the same resident holds 2 active memberships (1 primary + 1 non-primary)
        // Verify distinctActiveResidents increments by 1 (no double-counting).
        var today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        long apt1 = insert("INSERT INTO apartments (apartment_number, room_number, floor, area, status, type) VALUES (?, '501', 5, 70.0, 'OCCUPIED', 'STANDARD')", prefix + "-501");
        long apt2 = insert("INSERT INTO apartments (apartment_number, room_number, floor, area, status, type) VALUES (?, '502', 5, 75.0, 'OCCUPIED', 'STANDARD')", prefix + "-502");
        long res1 = insert("INSERT INTO residents (full_name, role, status) VALUES (?, 'RESIDENT', 'THUONGTRU')", prefix + " Distinct Resident");
        long res2 = insert("INSERT INTO residents (full_name, role, status) VALUES (?, 'RESIDENT', 'THUONGTRU')", prefix + " Head Two");
        long hh1 = insert("INSERT INTO households (apartment_id, household_code, start_date) VALUES (?, ?, ?)", apt1, prefix + "-HH1", today.minusDays(5));
        long hh2 = insert("INSERT INTO households (apartment_id, household_code, start_date) VALUES (?, ?, ?)", apt2, prefix + "-HH2", today.minusDays(5));
        try {
            jdbc.update("INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date) VALUES (?, ?, 'Chủ hộ', 1, 1, ?)", hh1, res1, today.minusDays(5));
            jdbc.update("INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date) VALUES (?, ?, 'Chủ hộ', 1, 1, ?)", hh2, res2, today.minusDays(5));
            jdbc.update("INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date) VALUES (?, ?, 'Ở ghép', 0, 0, ?)", hh2, res1, today.minusDays(2));

            ResponseEntity<JsonNode> afterRes = http.exchange(
                    API + "?asOfDate=" + today, GET, new HttpEntity<>(admin), JsonNode.class);
            assertThat(afterRes.getStatusCode()).isEqualTo(OK);
            assertThat(afterRes.getBody().get("activeHouseholds").asLong()).isEqualTo(beforeHouseholds + 2);
            // Only 2 distinct residents (res1, res2) despite 3 active memberships
            assertThat(afterRes.getBody().get("distinctActiveResidents").asLong()).isEqualTo(beforeDistinct + 2);
        } finally {
            jdbc.update("DELETE FROM memberships WHERE household_id IN (?, ?)", hh1, hh2);
            jdbc.update("DELETE FROM households WHERE id IN (?, ?)", hh1, hh2);
            jdbc.update("DELETE FROM apartments WHERE id IN (?, ?)", apt1, apt2);
            jdbc.update("DELETE FROM residents WHERE id IN (?, ?)", res1, res2);
        }
    }

    private long insert(String sql, Object... args) {
        var kh = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    private HttpHeaders authHeaders(String role) {
        String username = prefix + "-" + role.toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 4);
        jdbc.update("INSERT INTO users (name, password, role, activation) VALUES (?, ?, ?, 1)",
                username, "fixture-not-used-for-login", role);
        users.add(username);
        String token = tokenFor(jwt, jdbc, username, "ROLE_" + role);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }
}
