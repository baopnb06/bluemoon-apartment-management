package com.example.demo.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DemoPaymentLinks {
    private static final Duration TTL = Duration.ofMinutes(10);
    private final Cache<String, Ticket> links = Caffeine.newBuilder().expireAfterWrite(TTL).maximumSize(2048).build();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;

    public DemoPaymentLinks() {
        this(Clock.systemUTC());
    }

    DemoPaymentLinks(Clock clock) {
        this.clock = clock;
    }

    Ticket issue(long invoiceId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        var ticket = new Ticket(token, invoiceId, clock.instant().plus(TTL));
        links.put(token, ticket);
        return ticket;
    }

    long invoiceId(String token) {
        Ticket ticket = token.matches("[A-Za-z0-9_-]{43}") ? links.getIfPresent(token) : null;
        if (ticket == null || !clock.instant().isBefore(ticket.expiresAt())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Đường dẫn không hợp lệ hoặc đã hết hạn.");
        }
        return ticket.invoiceId();
    }

    record Ticket(String token, long invoiceId, Instant expiresAt) {}
}
