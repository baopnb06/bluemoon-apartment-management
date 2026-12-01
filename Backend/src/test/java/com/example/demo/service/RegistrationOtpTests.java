package com.example.demo.service;

import com.example.demo.service.RegistrationOtpService.Challenge;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RegistrationOtpTests {
    private static final String EMAIL = "resident@example.invalid";
    private static final String CODE = "123456";
    private static final String NEW_CODE = "654321";
    private static final Instant START = Instant.parse("2026-12-01T10:00:00Z");

    private final MailService mail = mock(MailService.class);
    private final Clock clock = mock(Clock.class);
    private final RegistrationOtpService service = new RegistrationOtpService(mail, new BCryptPasswordEncoder(4), clock);
    private final Challenge challenge = new Challenge(EMAIL);

    @Test
    void codeBelongsToOneChallengeAndCanBeUsedOnlyOnce() {
        when(clock.instant()).thenReturn(START);
        when(mail.generateOTP()).thenReturn(CODE);

        assertThat(service.send(challenge)).isTrue();
        assertThat(service.consume(new Challenge(EMAIL), CODE)).isFalse();
        assertThat(service.consume(challenge, CODE)).isTrue();
        assertThat(service.consume(challenge, CODE)).isFalse();
        assertThat(service.send(challenge)).isFalse();
    }

    @Test
    void codeExpiresAtFiveMinutes() {
        when(clock.instant()).thenReturn(START);
        when(mail.generateOTP()).thenReturn(CODE);
        assertThat(service.send(challenge)).isTrue();

        when(clock.instant()).thenReturn(START.plus(Duration.ofMinutes(5)));
        assertThat(service.consume(challenge, CODE)).isFalse();
    }

    @Test
    void capsFailedAttemptsAndResendsByRecipient() {
        when(clock.instant()).thenReturn(START);
        when(mail.generateOTP()).thenReturn(CODE, NEW_CODE);
        assertThat(service.send(challenge)).isTrue();
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(service.consume(challenge, "000000")).isFalse();
        }
        assertThat(service.consume(challenge, CODE)).isFalse();

        when(clock.instant()).thenReturn(START.plusSeconds(59));
        assertThat(service.send(challenge)).isFalse();
        when(clock.instant()).thenReturn(START.plusSeconds(60));
        assertThat(service.send(challenge)).isTrue();
        assertThat(service.consume(challenge, CODE)).isFalse();
        assertThat(service.consume(challenge, NEW_CODE)).isTrue();
        when(clock.instant()).thenReturn(START.plusSeconds(120));
        assertThat(service.send(new Challenge(EMAIL))).isTrue();
        when(clock.instant()).thenReturn(START.plusSeconds(180));
        assertThat(service.send(new Challenge("RESIDENT@example.invalid"))).isFalse();
        when(clock.instant()).thenReturn(START.plus(Duration.ofMinutes(15)));
        assertThat(service.send(new Challenge(EMAIL))).isTrue();
    }

    @Test
    void mailFailureDoesNotActivateCode() {
        when(clock.instant()).thenReturn(START);
        when(mail.generateOTP()).thenReturn(CODE);
        doThrow(new MailSendException("Fixture mail failure")).when(mail).sendOTP(EMAIL, CODE);

        assertThatThrownBy(() -> service.send(challenge)).isInstanceOf(MailSendException.class);
        assertThat(service.consume(challenge, CODE)).isFalse();
    }

    @Test
    void concurrentVerificationConsumesOnlyOnce() throws Exception {
        when(clock.instant()).thenReturn(START);
        when(mail.generateOTP()).thenReturn(CODE);
        assertThat(service.send(challenge)).isTrue();

        var workers = Executors.newFixedThreadPool(2);
        try {
            var first = workers.submit(() -> service.consume(challenge, CODE));
            var second = workers.submit(() -> service.consume(challenge, CODE));
            assertThat(first.get(5, TimeUnit.SECONDS)).isNotEqualTo(second.get(5, TimeUnit.SECONDS));
        } finally {
            workers.shutdownNow();
        }
    }
}
