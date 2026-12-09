package com.example.demo.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class RegistrationOtpService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(5);
    private static final Duration SEND_WINDOW = Duration.ofMinutes(15);
    private static final Duration RESEND_DELAY = Duration.ofSeconds(60);
    private static final int MAX_SENDS = 3;
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final MailService mailService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final Cache<Destination, SendWindow> sends = Caffeine.newBuilder()
            .expireAfterAccess(SEND_WINDOW)
            .maximumSize(10_000)
            .build();

    @Autowired
    public RegistrationOtpService(MailService mailService, PasswordEncoder passwordEncoder) {
        this(mailService, passwordEncoder, Clock.systemUTC());
    }

    RegistrationOtpService(MailService mailService, PasswordEncoder passwordEncoder, Clock clock) {
        this.mailService = mailService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public boolean send(Challenge challenge) {
        synchronized (challenge) {
            if (challenge.consumed || !reserveSend(challenge)) {
                return false;
            }

            String code = mailService.generateOTP();
            String hash = passwordEncoder.encode(code);
            mailService.sendOTP(challenge.email, code);
            challenge.hash = hash;
            challenge.expiresAt = clock.instant().plus(CODE_LIFETIME);
            challenge.failedAttempts = 0;
            return true;
        }
    }

    public boolean consume(Challenge challenge, String code) {
        synchronized (challenge) {
            if (challenge.hash == null || !clock.instant().isBefore(challenge.expiresAt)
                    || challenge.failedAttempts >= MAX_FAILED_ATTEMPTS) {
                return false;
            }
            if (code == null || !code.matches("[0-9]{6}") || !passwordEncoder.matches(code, challenge.hash)) {
                challenge.failedAttempts++;
                return false;
            }

            challenge.hash = null;
            challenge.consumed = true;
            return true;
        }
    }

    private boolean reserveSend(Challenge challenge) {
        var key = new Destination(challenge.purpose, challenge.email.toLowerCase(Locale.ROOT));
        var allowed = new AtomicBoolean();
        sends.asMap().compute(key, (ignored, window) -> {
            Instant now = clock.instant();
            if (window != null && now.isBefore(window.lastSend().plus(RESEND_DELAY))) {
                return window;
            }
            if (window == null || !now.isBefore(window.start().plus(SEND_WINDOW))) {
                allowed.set(true);
                return new SendWindow(now, now, 1);
            }
            if (window.count() >= MAX_SENDS) {
                return window;
            }
            allowed.set(true);
            return new SendWindow(window.start(), now, window.count() + 1);
        });
        return allowed.get();
    }

    private record Destination(Purpose purpose, String email) {}

    private record SendWindow(Instant start, Instant lastSend, int count) {}

    enum Purpose { REGISTRATION, RECOVERY }

    public static final class Challenge {
        private final String email;
        private final Purpose purpose;
        private String hash;
        private Instant expiresAt;
        private int failedAttempts;
        private boolean consumed;

        public Challenge(String email) {
            this(email, Purpose.REGISTRATION);
        }

        Challenge(String email, Purpose purpose) {
            this.email = email;
            this.purpose = purpose;
        }
    }
}
