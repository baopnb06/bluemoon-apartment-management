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
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Res04HttpTests {
    private static final String RES_API = "/api/resident/requests";
    private static final String ADMIN_API = "/api/admin/resident-requests";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate http;
    @Autowired private JwtService jwt;

    private final List<Long> residents = new ArrayList<>();
    private final List<String> users = new ArrayList<>();
    private final List<Long> requests = new ArrayList<>();
    private final String prefix = "R4_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

    @AfterEach
    void cleanup() {
        for (Long reqId : requests) {
            jdbc.update("DELETE FROM resident_requests WHERE id = ?", reqId);
        }
        for (String u : users) {
            jdbc.update("DELETE FROM users WHERE name = ?", u);
        }
        for (Long rid : residents) {
            jdbc.update("DELETE FROM residents WHERE id = ?", rid);
        }
    }

    @Test
    void residentSubmitOwnRequestCrossUserBlockedAndAdminReviewWhitelist() {
        long res1 = insertResident(prefix + " Resident 1");
        long res2 = insertResident(prefix + " Resident 2");
        residents.add(res1);
        residents.add(res2);

        HttpHeaders user1 = authHeaders("USER", res1);
        HttpHeaders user2 = authHeaders("USER", res2);
        HttpHeaders admin = authHeaders("ADMIN", null);

        Map<String, Object> reqBody = Map.of(
                "requestType", "UPDATE_INFO",
                "subject", "Cập nhật số điện thoại",
                "content", "Đổi sang số mới",
                "proposedChange", Map.of(
                        "phone", "0988777666",
                        "role", "ADMIN"
                )
        );
        ResponseEntity<JsonNode> created = http.exchange(RES_API, POST, new HttpEntity<>(reqBody, user1), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(CREATED);
        long reqId = created.getBody().get("id").asLong();
        requests.add(reqId);

        // User 2 cannot view User 1's request -> 403
        ResponseEntity<JsonNode> crossGet = http.exchange(RES_API + "/" + reqId, GET, new HttpEntity<>(user2), JsonNode.class);
        assertThat(crossGet.getStatusCode()).isEqualTo(FORBIDDEN);

        // User cannot access admin endpoint -> 403
        ResponseEntity<JsonNode> userAdmin = http.exchange(ADMIN_API, GET, new HttpEntity<>(user1), JsonNode.class);
        assertThat(userAdmin.getStatusCode()).isEqualTo(FORBIDDEN);

        // Admin approves -> updates phone, ignores role
        Map<String, Object> reviewBody = Map.of("status", "APPROVED", "response", "Đã duyệt");
        ResponseEntity<JsonNode> reviewed = http.exchange(
                ADMIN_API + "/" + reqId + "/review", PUT, new HttpEntity<>(reviewBody, admin), JsonNode.class);
        assertThat(reviewed.getStatusCode()).isEqualTo(OK);
        assertThat(reviewed.getBody().get("status").asText()).isEqualTo("APPROVED");

        String updatedPhone = jdbc.queryForObject("SELECT phone FROM residents WHERE id = ?", String.class, res1);
        String role = jdbc.queryForObject("SELECT role FROM residents WHERE id = ?", String.class, res1);
        assertThat(updatedPhone).isEqualTo("0988777666");
        assertThat(role).isEqualTo("RESIDENT");

        // Second review -> 409 CONFLICT
        ResponseEntity<JsonNode> secondReview = http.exchange(
                ADMIN_API + "/" + reqId + "/review", PUT, new HttpEntity<>(reviewBody, admin), JsonNode.class);
        assertThat(secondReview.getStatusCode()).isEqualTo(CONFLICT);
    }

    private HttpHeaders authHeaders(String role, Long residentId) {
        String username = prefix + "-" + role.toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 4);
        jdbc.update("INSERT INTO users (name, password, role, activation, resident_id) VALUES (?, ?, ?, 1, ?)",
                username, "fixture-not-used-for-login", role, residentId);
        users.add(username);
        String token = tokenFor(jwt, jdbc, username, "ROLE_" + role);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private long insertResident(String fullName) {
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO residents (full_name, role, status) VALUES (?, 'RESIDENT', 'THUONGTRU')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, fullName);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }
}
