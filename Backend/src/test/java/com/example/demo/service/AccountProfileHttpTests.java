package com.example.demo.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.mail.MailSendException;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.mail.username=stub@example.invalid", "spring.mail.password=stub"})
@AutoConfigureMockMvc
@Import(AccountProfileHttpTests.RecoveryConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class AccountProfileHttpTests {
    private static final String PROFILE = "/api/user/profile";
    private static final String CHANGE = "/api/user/change-password";
    private static final String LOGIN = "/api/auth/login";
    private static final String FORGOT = "/api/auth/forgot-password";
    private static final String RESET = "/api/auth/reset-password";
    private static final String PASSWORD = "Fixture-Pass1!";
    private static final String NEW_PASSWORD = "Fixture-Pass2!";
    private static final String CODE = "473826";
    private static final Instant START = Instant.parse("2026-12-09T09:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JwtService jwt;
    @Autowired private Clock recoveryClock;
    @MockitoBean private MailService mail;
    @MockitoBean(name = "recoveryMailExecutor")
    private TaskExecutor mailExecutor;
    private String username;
    private String otherUsername;
    private String email;
    private long resident;
    private long otherResident;

    @BeforeEach
    void setUp() {
        username = "auth04-" + UUID.randomUUID();
        otherUsername = username + "-other";
        email = username + "@example.invalid";
        resident = addAccount(username, email, true);
        otherResident = addAccount(otherUsername, otherUsername + "@example.invalid", false);
        when(recoveryClock.instant()).thenReturn(START);
        when(mail.generateOTP()).thenReturn(CODE);
        doAnswer(invocation -> {
            invocation.getArgument(0, Runnable.class).run();
            return null;
        }).when(mailExecutor).execute(any(Runnable.class));
    }

    @org.junit.jupiter.api.AfterEach
    void cleanUp() {
        for (long id : new long[]{resident, otherResident}) {
            jdbc.update("DELETE FROM users WHERE resident_id = ?", id);
            jdbc.update("DELETE FROM residents WHERE id = ?", id);
        }
    }

    @Test
    void profileAndRenameUseOnlyTheAuthenticatedAccount() throws Exception {
        mvc.perform(get(PROFILE)).andExpect(status().isUnauthorized());
        var oldToken = login(username, PASSWORD);
        var otherToken = login(otherUsername, PASSWORD);
        mvc.perform(get(PROFILE).param("residentId", Long.toString(otherResident))
                        .header("Authorization", bearer(oldToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.resident.id").value(resident)).andExpect(jsonPath("$.resident.email").value(email))
                .andExpect(jsonPath("$.canChangeUsername").value(true)).andExpect(jsonPath("$.password").doesNotExist());
        rename(otherToken, "other-new", PASSWORD).andExpect(status().isForbidden());
        rename(oldToken, otherUsername, PASSWORD).andExpect(status().isConflict());
        rename(oldToken, username + "-new", "bad-old-password").andExpect(status().isBadRequest());

        String renamed = username + "-new";
        mvc.perform(put(PROFILE).header("Authorization", bearer(oldToken)).contentType(APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("username", renamed, "currentPassword", PASSWORD,
                                "residentId", otherResident, "email", "untrusted@example.invalid", "role", "ADMIN"))))
                .andExpect(status().isOk());
        profileWith(oldToken).andExpect(status().isUnauthorized());
        var renamedToken = login(renamed, PASSWORD);
        profileWith(renamedToken).andExpect(status().isOk()).andExpect(jsonPath("$.resident.email").value(email));
        profileWith(otherToken).andExpect(status().isOk()).andExpect(jsonPath("$.username").value(otherUsername))
                .andExpect(jsonPath("$.canChangeUsername").value(false));

        rename(renamedToken, username, PASSWORD).andExpect(status().isOk());
        profileWith(oldToken).andExpect(status().isUnauthorized());
        profileWith(renamedToken).andExpect(status().isUnauthorized());
        profileWith(login(username, PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void changePasswordChecksCurrentPasswordAndInvalidatesAllPreviousTokens(CapturedOutput output) throws Exception {
        String token = login(username, PASSWORD);
        String otherSession = login(username, PASSWORD);
        var otherId = jdbc.queryForObject("SELECT id FROM users WHERE resident_id = ?", Long.class, otherResident);
        request(CHANGE, Map.of("userId", otherId, "oldPassword", PASSWORD, "newPassword", NEW_PASSWORD), token)
                .andExpect(status().isForbidden());
        request(CHANGE, Map.of("oldPassword", "incorrect", "newPassword", NEW_PASSWORD), token)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("error_wrong_old_password"));
        request(CHANGE, Map.of("oldPassword", PASSWORD, "newPassword", "weak"), token)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("error_invalid_password"));
        request(CHANGE, Map.of("oldPassword", PASSWORD, "newPassword", NEW_PASSWORD), token)
                .andExpect(status().isOk());

        profileWith(token).andExpect(status().isUnauthorized());
        profileWith(otherSession).andExpect(status().isUnauthorized());
        profileWith(jwt.generateToken(username, "ROLE_USER", null)).andExpect(status().isUnauthorized());
        request(LOGIN, Map.of("name", username, "password", PASSWORD), null).andExpect(status().isUnauthorized());
        profileWith(login(username, NEW_PASSWORD)).andExpect(status().isOk());
        assertThat(output.getAll()).doesNotContain(token, PASSWORD, NEW_PASSWORD);
    }

    @Test
    void recoveryIsGenericAndBoundToTheAccountAndItsEmail(CapturedOutput output) throws Exception {
        String token = login(username, PASSWORD);
        var accepted = forgot(username).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.accepted").value(true)).andExpect(jsonPath("$.success").doesNotExist())
                .andReturn().getResponse();
        var unknown = forgot(username + "-unregistered").andExpect(status().isAccepted()).andReturn().getResponse();
        assertThat(accepted.getContentAsString()).isEqualTo(unknown.getContentAsString()).doesNotContain(CODE, email);
        verify(mail).sendOTP(email, CODE);

        request(RESET, Map.of("username", otherUsername, "email", email, "otp", CODE, "newPassword", NEW_PASSWORD), null)
                .andExpect(status().isBadRequest());
        reset(username, CODE, "weak").andExpect(status().isBadRequest());
        reset(username, CODE, NEW_PASSWORD).andExpect(status().isOk());
        reset(username, CODE, PASSWORD).andExpect(status().isBadRequest());

        profileWith(token).andExpect(status().isUnauthorized());
        profileWith(login(username, NEW_PASSWORD)).andExpect(status().isOk());
        profileWith(login(otherUsername, PASSWORD)).andExpect(status().isOk());
        assertThat(output.getAll()).doesNotContain(CODE, email, token, NEW_PASSWORD);
    }

    @Test
    void smtpFailureKeepsTheExistingPasswordAndToken(CapturedOutput output) throws Exception {
        String token = login(username, PASSWORD);
        doThrow(new MailSendException("private transport detail " + email + CODE)).when(mail).sendOTP(email, CODE);
        forgot(username).andExpect(status().isAccepted()).andExpect(jsonPath("$.accepted").value(true))
                .andExpect(jsonPath("$.success").doesNotExist());
        reset(username, CODE, NEW_PASSWORD).andExpect(status().isBadRequest());
        profileWith(token).andExpect(status().isOk());
        assertThat(output.getAll()).contains("OTP SMTP delivery failed").doesNotContain(email, CODE, "private transport detail");
    }

    @Test
    void recoveryRechecksEmailAndCredentialSnapshot() throws Exception {
        forgot(username).andExpect(status().isAccepted());
        jdbc.update("UPDATE residents SET email = ? WHERE id = ?", "updated-" + email, resident);
        reset(username, CODE, NEW_PASSWORD).andExpect(status().isBadRequest());
        forgot(username).andExpect(status().isAccepted());

        String token = login(username, PASSWORD);
        request(CHANGE, Map.of("oldPassword", PASSWORD, "newPassword", NEW_PASSWORD), token)
                .andExpect(status().isOk());
        reset(username, CODE, PASSWORD).andExpect(status().isBadRequest());
        profileWith(login(username, NEW_PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void otpExpiryAttemptAndResendLimitsAreEnforced() throws Exception {
        forgot(username).andExpect(status().isAccepted());
        forgot(username.toUpperCase(java.util.Locale.ROOT)).andExpect(status().isAccepted());
        verify(mail, times(1)).sendOTP(email, CODE);

        when(recoveryClock.instant()).thenReturn(START.plusSeconds(300));
        reset(username, CODE, NEW_PASSWORD).andExpect(status().isBadRequest());
        forgot(username).andExpect(status().isAccepted());

        for (int i = 0; i < 5; i++) {
            reset(username, "000000", NEW_PASSWORD).andExpect(status().isBadRequest());
        }
        reset(username, CODE, NEW_PASSWORD).andExpect(status().isBadRequest());

        when(recoveryClock.instant()).thenReturn(START.plusSeconds(360));
        forgot(username).andExpect(status().isAccepted());
        when(recoveryClock.instant()).thenReturn(START.plusSeconds(420));
        forgot(username).andExpect(status().isAccepted());
        verify(mail, times(3)).generateOTP();
        verify(mail, times(3)).sendOTP(email, CODE);
        verifyNoMoreInteractions(mail);
    }

    @Test
    void simultaneousResetRequestsCanOnlyUseACodeOnce() throws Exception {
        forgot(username).andExpect(status().isAccepted());
        Callable<Integer> recovery = () -> reset(username, CODE, NEW_PASSWORD).andReturn().getResponse().getStatus();
        var executor = Executors.newFixedThreadPool(2);
        try {
            var results = executor.invokeAll(java.util.List.of(recovery, recovery), 10, java.util.concurrent.TimeUnit.SECONDS);
            assertThat(java.util.List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(200, 400);
        } finally {
            executor.shutdownNow();
        }
    }

    private long addAccount(String name, String address, boolean verified) {
        jdbc.update("INSERT INTO residents(full_name, email) VALUES (?, ?)", name, address);
        long id = jdbc.queryForObject("SELECT id FROM residents WHERE email = ?", Long.class, address);
        jdbc.update("INSERT INTO users(name, password, resident_id, identity_enforced) VALUES (?, ?, ?, ?)",
                name, passwords.encode(PASSWORD), id, verified);
        return id;
    }

    private String login(String name, String password) throws Exception {
        return request(LOGIN, Map.of("name", name, "password", password), null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private ResultActions profileWith(String token) throws Exception {
        return mvc.perform(get(PROFILE).header("Authorization", bearer(token)));
    }

    private ResultActions rename(String token, String name, String password) throws Exception {
        return mvc.perform(put(PROFILE).header("Authorization", bearer(token)).contentType(APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("username", name, "currentPassword", password))));
    }

    private ResultActions forgot(String name) throws Exception {
        return request(FORGOT, Map.of("username", name), null);
    }

    private ResultActions reset(String name, String code, String password) throws Exception {
        return request(RESET, Map.of("username", name, "otp", code, "newPassword", password), null);
    }

    private ResultActions request(String path, Map<String, ?> data, String token) throws Exception {
        var request = post(path).contentType(APPLICATION_JSON).content(json.writeValueAsBytes(data));
        if (token != null) {
            request.header("Authorization", bearer(token));
        }
        return mvc.perform(request);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @TestConfiguration
    static class RecoveryConfiguration {
        @Bean
        Clock recoveryClock() {
            return mock(Clock.class);
        }

        @Bean
        @Primary
        RegistrationOtpService recoveryOtpService(MailService mail, PasswordEncoder passwords, Clock clock) {
            return new RegistrationOtpService(mail, passwords, clock);
        }
    }
}
