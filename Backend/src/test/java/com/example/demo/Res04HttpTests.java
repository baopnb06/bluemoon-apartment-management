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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.OK;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Res04HttpTests {
    private static final String RES_API = "/api/resident/requests";
    private static final String ADMIN_API = "/api/admin/resident-requests";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate http;
    @Autowired private JwtService jwt;

    private final List<Long> residents = new ArrayList<>();
    private final List<Long> households = new ArrayList<>();
    private final List<Long> apartments = new ArrayList<>();
    private final List<String> users = new ArrayList<>();
    private final String prefix = "R4_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

    @AfterEach
    void cleanup() {
        for (Long resident : residents) {
            jdbc.update("DELETE FROM resident_requests WHERE resident_id = ?", resident);
        }
        for (String u : users) {
            jdbc.update("DELETE FROM users WHERE name = ?", u);
        }
        for (Long household : households) {
            jdbc.update("DELETE FROM memberships WHERE household_id = ?", household);
            jdbc.update("DELETE FROM households WHERE id = ?", household);
        }
        for (Long apartment : apartments) {
            jdbc.update("DELETE FROM apartments WHERE id = ?", apartment);
        }
        for (Long rid : residents) {
            jdbc.update("DELETE FROM residents WHERE id = ?", rid);
        }
    }

    @Test
    void createsAllSupportedTypesAndPreservesVietnameseAndServerOwnership() {
        long resident = insertResident(prefix + " Cư dân A");
        long other = insertResident(prefix + " Cư dân B");
        long household = house(resident, "A");
        house(other, "B");
        var user = authHeaders("USER", resident);
        var otherUser = authHeaders("USER", other);
        for (String type : List.of("COMPLAINT", "SUGGESTION", "UPDATE_INFO")) {
            var payload = complaint();
            payload.put("requestType", type);
            payload.put("residentId", other);
            payload.put("proposedChange", type.equals("UPDATE_INFO") ? Map.of("phone", "0900012345") : null);
            var created = exchange(POST, RES_API, payload, withKey(user, UUID.randomUUID().toString()));
            assertThat(created.getStatusCode()).as(type).isEqualTo(CREATED);
            var detail = created.getBody();
            assertThat(detail.path("residentId").asLong()).isEqualTo(resident);
            assertThat(detail.path("householdId").asLong()).isEqualTo(household);
            assertThat(detail.path("requestType").asText()).isEqualTo(type);
            assertThat(detail.path("status").asText()).isEqualTo("PENDING");
            assertThat(detail.path("subject").asText()).isEqualTo("Mất xe");
            assertThat(detail.path("content").asText()).isEqualTo("Tôi bị mất xe tại khu vực gửi xe.");
            if (!type.equals("UPDATE_INFO")) {
                assertThat(jdbc.queryForObject("SELECT proposed_change IS NULL FROM resident_requests WHERE id=?",
                        Boolean.class, detail.path("id").asLong())).isTrue();
            }
            assertThat(exchange(GET, RES_API + "/" + detail.path("id").asText(), null, otherUser).getStatusCode())
                    .isEqualTo(FORBIDDEN);
        }
        var owned = exchange(GET, RES_API + "?status=PENDING", null, user).getBody().path("items");
        assertThat(owned.findValuesAsText("requestType")).containsExactlyInAnyOrder("COMPLAINT", "SUGGESTION", "UPDATE_INFO");
        assertThat(exchange(GET, RES_API, null, otherUser).getBody().path("items")).isEmpty();
    }

    @Test
    void validatesInputAndRejectsUnauthenticatedOrUnlinkedAccounts() {
        long resident = insertResident(prefix + " Cư dân");
        var user = authHeaders("USER", resident);
        var noSubject = complaint();
        noSubject.remove("subject");
        assertBadRequest(noSubject, user, "Tiêu đề");
        var noContent = complaint();
        noContent.remove("content");
        assertBadRequest(noContent, user, "Nội dung");
        for (Object type : List.of("OTHER", 1)) {
            var invalid = complaint();
            invalid.put("requestType", type);
            assertBadRequest(invalid, user, "Loại yêu cầu không hợp lệ");
        }
        var invalidProposal = complaint();
        invalidProposal.put("proposedChange", Map.of("role", "ADMIN"));
        assertBadRequest(invalidProposal, user, "chỉ áp dụng");
        var oversize = complaint();
        oversize.put("content", "ệ".repeat(22_000));
        assertBadRequest(oversize, user, "vượt quá dung lượng");
        assertBadRequest(complaint(), withKey(user, "invalid-key"), "UUID");
        var unlinked = exchange(POST, RES_API, complaint(), authHeaders("USER", null));
        assertThat(unlinked.getStatusCode()).isEqualTo(FORBIDDEN);
        assertThat(unlinked.getBody().path("detail").asText()).contains("chưa được liên kết");
        assertThat(exchange(POST, RES_API, complaint(), new HttpHeaders()).getStatusCode()).isEqualTo(UNAUTHORIZED);
        long adminProfile = insertResident(prefix + " Hồ sơ quản trị");
        assertThat(exchange(POST, RES_API, complaint(), authHeaders("ADMIN", adminProfile)).getStatusCode()).isEqualTo(FORBIDDEN);
        assertThat(requestCount(resident)).isZero();
        assertThat(requestCount(adminProfile)).isZero();
    }

    @Test
    void adminReceivesAndRespondsAndBothListsReflectFilters() {
        long resident = insertResident(prefix + " Cư dân xử lý");
        var user = authHeaders("USER", resident);
        var admin = authHeaders("ADMIN", null);
        var created = exchange(POST, RES_API, complaint(), user).getBody();
        String id = created.path("id").asText();
        String adminQueue = ADMIN_API + "?requestType=COMPLAINT&query=" + created.path("requestKey").asText();
        assertThat(exchange(GET, adminQueue + "&status=PENDING", null, admin).getBody().path("items").findValuesAsText("id"))
                .containsExactly(id);
        var rejectedDecision = exchange(PUT, ADMIN_API + "/" + id + "/review", Map.of("status", "APPROVED"), admin);
        assertThat(rejectedDecision.getStatusCode()).isEqualTo(BAD_REQUEST);
        assertThat(exchange(PUT, ADMIN_API + "/" + id + "/review", Map.of("status", "RESOLVED"), user).getStatusCode())
                .isEqualTo(FORBIDDEN);
        String response = "Ban quản lý đã kiểm tra khu vực gửi xe.";
        var reviewed = exchange(PUT, ADMIN_API + "/" + id + "/review", Map.of("status", "RESOLVED", "response", response), admin);
        assertThat(reviewed.getStatusCode()).isEqualTo(OK);
        assertThat(reviewed.getBody().path("reviewedByUserId").asLong()).isPositive();
        assertThat(reviewed.getBody().path("reviewedAt").isTextual()).isTrue();
        assertThat(exchange(GET, adminQueue + "&status=PENDING", null, admin).getBody().path("items")).isEmpty();
        assertThat(exchange(GET, RES_API + "?status=PENDING", null, user).getBody().path("items")).isEmpty();
        var resolved = exchange(GET, RES_API + "?status=RESOLVED&page=0&size=1", null, user).getBody();
        assertThat(resolved.path("items").findValuesAsText("id")).containsExactly(id);
        assertThat(resolved.path("items").get(0).path("response").asText()).isEqualTo(response);
        var detail = exchange(GET, RES_API + "/" + id, null, user).getBody();
        assertThat(detail.path("status").asText()).isEqualTo("RESOLVED");
        assertThat(detail.path("response").asText()).isEqualTo(response);
        assertThat(exchange(GET, RES_API + "?status=RESOLVED&page=2147483647", null, user).getBody().path("items")).isEmpty();
    }

    @Test
    void concurrentRetriesCreateOneRecordAndNewKeysCanSendMoreRequests() throws Exception {
        long resident = insertResident(prefix + " Cư dân gửi lại");
        var user = authHeaders("USER", resident);
        String reusedKey = UUID.randomUUID().toString();
        var headers = withKey(user, reusedKey);
        var first = CompletableFuture.supplyAsync(() -> exchange(POST, RES_API, complaint(), headers));
        var second = CompletableFuture.supplyAsync(() -> exchange(POST, RES_API, complaint(), headers));
        var one = first.get(20, TimeUnit.SECONDS);
        var two = second.get(20, TimeUnit.SECONDS);
        assertThat(List.of(one.getStatusCode(), two.getStatusCode())).containsExactlyInAnyOrder(CREATED, OK);
        assertThat(one.getBody().path("id")).isEqualTo(two.getBody().path("id"));
        assertThat(requestCount(resident)).isEqualTo(1);
        var different = complaint();
        different.put("content", "Nội dung khác");
        assertThat(exchange(POST, RES_API, different, headers).getStatusCode()).isEqualTo(CONFLICT);
        assertThat(requestCount(resident)).isEqualTo(1);

        for (int i = 0; i < 2; i++) {
            var next = exchange(POST, RES_API, complaint(), withKey(user, UUID.randomUUID().toString()));
            assertThat(next.getStatusCode()).isEqualTo(CREATED);
            assertThat(next.getBody().path("id")).isNotEqualTo(one.getBody().path("id"));
        }
        long other = insertResident(prefix + " Cư dân khóa riêng");
        var sameKeyOtherAccount = exchange(POST, RES_API, complaint(), withKey(authHeaders("USER", other), reusedKey));
        assertThat(sameKeyOtherAccount.getStatusCode()).isEqualTo(CREATED);
        assertThat(sameKeyOtherAccount.getBody().path("id")).isNotEqualTo(one.getBody().path("id"));
        assertThat(requestCount(resident)).isEqualTo(3);
        assertThat(exchange(GET, RES_API, null, user).getBody().path("items")).hasSize(3);
    }

    @Test
    void residentSubmitOwnRequestCrossUserBlockedAndAdminReviewWhitelist() {
        long res1 = insertResident(prefix + " Resident 1");
        long res2 = insertResident(prefix + " Resident 2");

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

    private static Map<String, Object> complaint() {
        return new LinkedHashMap<>(Map.of("requestType", "COMPLAINT", "subject", "Mất xe",
                "content", "Tôi bị mất xe tại khu vực gửi xe."));
    }

    private static HttpHeaders withKey(HttpHeaders auth, String key) {
        HttpHeaders headers = new HttpHeaders();
        headers.putAll(auth);
        headers.set("Idempotency-Key", key);
        return headers;
    }

    private ResponseEntity<JsonNode> exchange(org.springframework.http.HttpMethod method, String url, Object body, HttpHeaders headers) {
        return http.exchange(url, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private void assertBadRequest(Map<String, Object> payload, HttpHeaders headers, String detail) {
        var response = exchange(POST, RES_API, payload, headers);
        assertThat(response.getStatusCode()).isEqualTo(BAD_REQUEST);
        assertThat(response.getBody().path("detail").asText()).contains(detail);
    }

    private long requestCount(long resident) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM resident_requests WHERE resident_id=?", Long.class, resident);
    }

    private long house(long resident, String suffix) {
        String code = prefix + suffix;
        jdbc.update("INSERT INTO apartments (apartment_number, room_number) VALUES (?,'1')", code);
        Long apartment = jdbc.queryForObject("SELECT id FROM apartments WHERE apartment_number=?", Long.class, code);
        apartments.add(apartment);
        LocalDate from = LocalDate.of(2020, 1, 1);
        jdbc.update("INSERT INTO households (household_code,apartment_id,start_date) VALUES (?,?,?)", code, apartment, from);
        Long household = jdbc.queryForObject("SELECT id FROM households WHERE household_code=?", Long.class, code);
        households.add(household);
        jdbc.update("""
                INSERT INTO memberships (household_id,resident_id,relationship_to_head,is_head,is_primary,start_date)
                VALUES (?,?,'Head',1,1,?)
                """, household, resident, from);
        return household;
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
        long id = kh.getKey().longValue();
        residents.add(id);
        return id;
    }
}
