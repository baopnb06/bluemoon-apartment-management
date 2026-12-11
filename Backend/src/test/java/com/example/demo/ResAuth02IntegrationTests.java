package com.example.demo;

import com.example.demo.service.JwtService;
import com.example.demo.service.MailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.mail.username=stub@example.invalid", "spring.mail.password=stub"})
@AutoConfigureMockMvc
class ResAuth02IntegrationTests {
    private static final String OTP_CODE = "619482";
    private static final String PASSWORD = "Fixture-Pass1!";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtService jwt;
    @MockitoBean private MailService mail;
    @MockitoBean(name = "registrationMailExecutor")
    private TaskExecutor mailExecutor;

    private final List<Long> createdResidents = new ArrayList<>();
    private final List<String> createdUsers = new ArrayList<>();
    private String prefix;

    @BeforeEach
    void setUp() {
        prefix = "RA2_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        when(mail.generateOTP()).thenReturn(OTP_CODE);
        doAnswer(invocation -> {
            invocation.getArgument(0, Runnable.class).run();
            return null;
        }).when(mailExecutor).execute(any(Runnable.class));
    }

    @AfterEach
    void cleanup() {
        for (Long rid : createdResidents) {
            jdbc.update("DELETE FROM users WHERE resident_id = ?", rid);
            jdbc.update("DELETE FROM residents WHERE id = ?", rid);
        }
        for (String u : createdUsers) {
            jdbc.update("DELETE FROM users WHERE name = ?", u);
        }
    }

    @Test
    void adminManagedResidentEmailVerifiesCleanlyWithAuth02AndInvalidatesPendingOtpOnEmailChange() throws Exception {
        String adminToken = adminToken();

        // 1. Admin creates resident via RES-02 with mixed-case email
        String recordedEmail = prefix + ".Owner@Example.Invalid";
        Map<String, Object> residentReq = new LinkedHashMap<>();
        residentReq.put("fullName", prefix + " Resident One");
        residentReq.put("email", recordedEmail);
        residentReq.put("phone", "0901112233");
        residentReq.put("birthDate", "1992-03-15");
        residentReq.put("birthYear", 1992);
        residentReq.put("gender", "MALE");
        residentReq.put("status", "THUONGTRU");

        String createResp = mvc.perform(post("/api/admin/residents")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(residentReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long residentId = json.readTree(createResp).get("id").asLong();
        createdResidents.add(residentId);

        // 2. RES-02 blocks duplicate email differing only by case so AUTH-02 never sees ambiguous profiles
        Map<String, Object> duplicateEmailReq = new LinkedHashMap<>(residentReq);
        duplicateEmailReq.put("fullName", prefix + " Duplicate");
        duplicateEmailReq.put("email", recordedEmail.toLowerCase(Locale.ROOT));
        mvc.perform(post("/api/admin/residents")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(duplicateEmailReq)))
                .andExpect(status().isConflict());

        // 3. Resident registers via AUTH-02 using lowercase + whitespace email -> OTP sent to DB email -> account linked
        String username = prefix.toLowerCase(Locale.ROOT) + "_user1";
        var session1 = new MockHttpSession();
        mvc.perform(post("/api/auth/register")
                        .session(session1)
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "name", username,
                                "email", "  " + recordedEmail.toLowerCase(Locale.ROOT) + "  ",
                                "password", PASSWORD
                        ))))
                .andExpect(status().isAccepted());
        mvc.perform(post("/api/auth/resend-otp").session(session1))
                .andExpect(status().isAccepted());
        verify(mail).sendOTP(recordedEmail, OTP_CODE);

        mvc.perform(post("/api/auth/verify-otp")
                        .session(session1)
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("otp", OTP_CODE))))
                .andExpect(status().isOk());

        Integer linkedCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM users
                WHERE name = ? AND resident_id = ? AND verified_resident_id = ?
                  AND identity_enforced = 1 AND role = 'USER' AND activation = 1
                """, Integer.class, username, residentId, residentId);
        assertThat(linkedCount).isEqualTo(1);

        // 4. Second resident: if Admin updates residents.email via RES-02 after OTP issued, AUTH-02 rejects old OTP
        String initialEmail2 = prefix + ".Two@Example.Invalid";
        Map<String, Object> resident2Req = new LinkedHashMap<>(residentReq);
        resident2Req.put("fullName", prefix + " Resident Two");
        resident2Req.put("email", initialEmail2);
        String createResp2 = mvc.perform(post("/api/admin/residents")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(resident2Req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long resident2Id = json.readTree(createResp2).get("id").asLong();
        createdResidents.add(resident2Id);

        String username2 = prefix.toLowerCase(Locale.ROOT) + "_user2";
        var session2 = new MockHttpSession();
        mvc.perform(post("/api/auth/register")
                        .session(session2)
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "name", username2,
                                "email", initialEmail2,
                                "password", PASSWORD
                        ))))
                .andExpect(status().isAccepted());
        mvc.perform(post("/api/auth/resend-otp").session(session2))
                .andExpect(status().isAccepted());
        verify(mail).sendOTP(initialEmail2, OTP_CODE);

        // Admin changes email before resident verifies OTP
        resident2Req.put("email", prefix + ".TwoUpdated@Example.Invalid");
        mvc.perform(put("/api/admin/residents/" + resident2Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(resident2Req)))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/verify-otp")
                        .session(session2)
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("otp", OTP_CODE))))
                .andExpect(status().isBadRequest());

        Integer user2Count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE resident_id = ?", Integer.class, resident2Id);
        assertThat(user2Count).isZero();
    }

    private String adminToken() {
        String adminUser = prefix + "-ADMIN";
        jdbc.update("INSERT INTO users (name, password, role, activation) VALUES (?, ?, 'ADMIN', 1)",
                adminUser, "fixture-not-used-for-login");
        createdUsers.add(adminUser);
        return tokenFor(jwt, jdbc, adminUser, "ROLE_ADMIN");
    }
}
