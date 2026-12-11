package com.example.demo.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.mail.username=stub@example.invalid", "spring.mail.password=stub"})
@AutoConfigureMockMvc
@Import(ResidentRegistrationHttpTests.TestOtpConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class ResidentRegistrationHttpTests {
    private static final String CODE = "473826";
    private static final String PASSWORD = "Fixture-Pass1!";
    private static final String REGISTER = "/api/auth/register";
    private static final String RESEND = "/api/auth/resend-otp";
    private static final String VERIFY = "/api/auth/verify-otp";
    private static final Instant START = Instant.parse("2026-12-01T10:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder passwords;
    @Autowired private CustomUserDetailsService accounts;
    @Autowired private Clock registrationTestClock;
    @MockitoBean private MailService mail;
    @MockitoBean(name = "registrationMailExecutor")
    private TaskExecutor mailExecutor;
    private final List<Long> residentIds = new ArrayList<>();
    private String fixture;

    @BeforeEach
    void setUp() {
        fixture = "auth02-" + UUID.randomUUID();
        when(registrationTestClock.instant()).thenReturn(START);
        when(mail.generateOTP()).thenReturn(CODE);
        doAnswer(invocation -> {
            invocation.getArgument(0, Runnable.class).run();
            return null;
        }).when(mailExecutor).execute(any(Runnable.class));
    }

    @AfterEach
    void cleanUp() {
        for (long id : residentIds) {
            jdbc.update("DELETE FROM users WHERE resident_id = ?", id);
            jdbc.update("DELETE FROM residents WHERE id = ?", id);
        }
    }

    @Test
    void registersExistingProfileAndUsesOnlyItsEmailAndUserRole(CapturedOutput output) throws Exception {
        String recordedEmail = fixture + "Owner@example.invalid";
        long resident = resident(recordedEmail);
        var session = new MockHttpSession();
        submit(session, Map.of("name", " " + fixture + " ", "email", " " + recordedEmail.toUpperCase(Locale.ROOT) + " ",
                "password", PASSWORD, "role", "ADMIN", "residentId", Long.MAX_VALUE,
                "otpEmail", "other@example.invalid", "fullName", "Should not replace resident"))
                .andExpect(status().isAccepted());
        resend(session).andExpect(status().isAccepted());
        verify(mail).sendOTP(recordedEmail, CODE);
        confirm(session, CODE).andExpect(status().isOk());
        confirm(session, CODE).andExpect(status().isBadRequest());

        assertThat(accountCount(resident)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM users WHERE resident_id=? AND verified_resident_id=?
                    AND identity_enforced=1 AND registered_name=? AND role='USER' AND activation=1
                """, Integer.class, resident, resident, fixture)).isEqualTo(1);
        assertThat(passwords.matches(PASSWORD, jdbc.queryForObject(
                "SELECT password FROM users WHERE resident_id=?", String.class, resident))).isTrue();
        var principal = accounts.loadUserByUsername(fixture);
        assertThat(principal.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
        assertThat(jdbc.queryForObject("SELECT email FROM residents WHERE id=?", String.class, resident)).isEqualTo(recordedEmail);
        assertThat(jdbc.queryForObject("SELECT full_name FROM residents WHERE id=?", String.class, resident)).isEqualTo(fixture);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE full_name=?", Integer.class, fixture)).isEqualTo(1);
        assertThat(output.getAll()).doesNotContain(CODE, PASSWORD);
    }

    @Test
    void smtpFailureDoesNotExposeIdentityOrActivateTheCode(CapturedOutput output) throws Exception {
        String email = fixture + "smtp@example.invalid";
        resident(email);
        doThrow(new MailAuthenticationException("private transport detail " + email + CODE)).when(mail).sendOTP(email, CODE);
        var eligible = start(fixture, email);
        var unknown = new MockHttpSession();
        begin(unknown, fixture, fixture + "missing@example.invalid").andExpect(status().isAccepted());
        assertThat(body(resend(eligible).andExpect(status().isAccepted())))
                .isEqualTo(body(resend(unknown).andExpect(status().isAccepted())));
        confirm(eligible, CODE).andExpect(status().isBadRequest());
        assertThat(output.getAll()).contains("OTP SMTP authentication failed").doesNotContain(email, CODE, "private transport detail");
    }

    @Test
    void identityOutcomesHaveSameResponsesAndOnlyEligibleProfileReceivesMail() throws Exception {
        var eligible = new MockHttpSession();
        String validEmail = fixture + "valid@example.invalid";
        resident(validEmail);
        String accepted = body(begin(eligible, fixture, validEmail).andExpect(status().isAccepted()));
        String delivery = body(resend(eligible).andExpect(status().isAccepted()));
        String denied = body(confirm(eligible, "000000").andExpect(status().isBadRequest()));

        String legacyEmail = fixture + "legacy@example.invalid";
        long legacy = resident(legacyEmail);
        jdbc.update("INSERT INTO users (name, password, role, resident_id, identity_enforced, activation) VALUES (?, ?, 'USER', ?, 0, 0)",
                fixture + "-legacy", passwords.encode(PASSWORD), legacy);
        String ambiguousEmail = fixture + "ambiguous@example.invalid";
        long firstAmbiguous = resident(ambiguousEmail);
        long secondAmbiguous = resident(" " + ambiguousEmail);
        long missingEmail = resident(null);
        String adminEmail = fixture + "admin@example.invalid";
        long adminProfile = resident(adminEmail);
        jdbc.update("UPDATE residents SET role='ADMIN' WHERE id=?", adminProfile);
        for (String email : List.of(fixture + "-missing@example.invalid", legacyEmail, ambiguousEmail, adminEmail)) {
            var session = new MockHttpSession();
            assertThat(body(begin(session, fixture, email).andExpect(status().isAccepted()))).isEqualTo(accepted);
            assertThat(body(resend(session).andExpect(status().isAccepted()))).isEqualTo(delivery);
            assertThat(body(confirm(session, CODE).andExpect(status().isBadRequest()))).isEqualTo(denied);
        }

        verify(mail).sendOTP(validEmail, CODE);
        verify(mail, never()).sendOTP(legacyEmail, CODE);
        verify(mail, never()).sendOTP(ambiguousEmail, CODE);
        verify(mail, never()).sendOTP(adminEmail, CODE);
        assertThat(accountCount(legacy)).isEqualTo(1);
        assertThat(accountCount(firstAmbiguous)).isZero();
        assertThat(accountCount(secondAmbiguous)).isZero();
        assertThat(accountCount(missingEmail)).isZero();
    }

    @Test
    void rejectsOldChallengeAfterProfileEmailChangesOrAccountIsLinked() throws Exception {
        String oldEmail = fixture + "old@example.invalid";
        long resident = resident(oldEmail);
        var session = start(fixture, oldEmail);
        jdbc.update("UPDATE residents SET email=? WHERE id=?", fixture + "new@example.invalid", resident);
        when(registrationTestClock.instant()).thenReturn(START.plusSeconds(60));
        resend(session).andExpect(status().isAccepted());
        verify(mail).sendOTP(oldEmail, CODE);
        confirm(session, CODE).andExpect(status().isBadRequest());
        assertThat(accountCount(resident)).isZero();

        String email = fixture + "linkedlater@example.invalid";
        long linkedLater = resident(email);
        var second = start(fixture, email);
        jdbc.update("INSERT INTO users (name, password, resident_id, identity_enforced) VALUES (?, ?, ?, 0)",
                fixture + "-existing", passwords.encode(PASSWORD), linkedLater);
        confirm(second, CODE).andExpect(status().isBadRequest());
        assertThat(accountCount(linkedLater)).isEqualTo(1);
    }

    @Test
    void rejectsLegacyUsernameAndInvalidRequest() throws Exception {
        String availableEmail = fixture + "open@example.invalid";
        long available = resident(availableEmail);
        long linked = resident(fixture + "linked@example.invalid");
        jdbc.update("INSERT INTO users (name, password, resident_id, identity_enforced) VALUES (?, ?, ?, 0)",
                fixture, passwords.encode(PASSWORD), linked);
        var session = start(fixture.toUpperCase(Locale.ROOT), availableEmail);
        confirm(session, CODE).andExpect(status().isBadRequest());
        assertThat(accountCount(available)).isZero();
        submit(new MockHttpSession(), Map.of("name", " ", "email", availableEmail)).andExpect(status().isBadRequest());
    }

    @Test
    void concurrentSessionsCannotCreateTwoAccountsForOneResident() throws Exception {
        String email = fixture + "race@example.invalid";
        long resident = resident(email);
        var first = start(fixture + "-first", email);
        when(registrationTestClock.instant()).thenReturn(START.plusSeconds(60));
        var second = start(fixture + "-second", email);
        confirmConcurrently(first, second);
        assertThat(accountCount(resident)).isEqualTo(1);
    }

    @Test
    void concurrentSessionsCannotClaimSameUsernameForDifferentResidents() throws Exception {
        String firstEmail = fixture + "first@example.invalid";
        String secondEmail = fixture + "second@example.invalid";
        long first = resident(firstEmail);
        long second = resident(secondEmail);
        confirmConcurrently(start(fixture, firstEmail), start(fixture, secondEmail));
        assertThat(accountCount(first) + accountCount(second)).isEqualTo(1);
    }

    private void confirmConcurrently(MockHttpSession first, MockHttpSession second) throws Exception {
        var workers = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var one = workers.submit(() -> {
                start.await();
                return confirm(first, CODE).andReturn().getResponse().getStatus();
            });
            var two = workers.submit(() -> {
                start.await();
                return confirm(second, CODE).andReturn().getResponse().getStatus();
            });
            start.countDown();
            assertThat(List.of(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 400);
        } finally {
            workers.shutdownNow();
        }
    }

    private long resident(String email) {
        var keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO residents (full_name, email, role) VALUES (?, ?, 'RESIDENT')",
                    java.sql.Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, fixture);
            statement.setString(2, email);
            return statement;
        }, keys);
        long id = keys.getKey().longValue();
        residentIds.add(id);
        return id;
    }

    private int accountCount(long resident) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE resident_id=?", Integer.class, resident);
    }

    private MockHttpSession start(String username, String email) throws Exception {
        var session = new MockHttpSession();
        begin(session, username, email).andExpect(status().isAccepted());
        resend(session).andExpect(status().isAccepted());
        return session;
    }

    private ResultActions begin(MockHttpSession session, String username, String email) throws Exception {
        return submit(session, Map.of("name", username, "email", email, "password", PASSWORD));
    }

    private ResultActions submit(MockHttpSession session, Map<String, Object> request) throws Exception {
        return mvc.perform(post(REGISTER).session(session).contentType(APPLICATION_JSON).content(json.writeValueAsBytes(request)));
    }

    private ResultActions resend(MockHttpSession session) throws Exception {
        return mvc.perform(post(RESEND).session(session));
    }

    private ResultActions confirm(MockHttpSession session, String code) throws Exception {
        return mvc.perform(post(VERIFY).session(session).contentType(APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("otp", code))));
    }

    private String body(ResultActions response) throws Exception {
        return response.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    @TestConfiguration
    static class TestOtpConfiguration {
        @Bean
        Clock registrationTestClock() {
            return mock(Clock.class);
        }

        @Bean
        @Primary
        RegistrationOtpService testRegistrationOtpService(MailService mail, PasswordEncoder passwords, Clock clock) {
            return new RegistrationOtpService(mail, passwords, clock);
        }
    }
}
