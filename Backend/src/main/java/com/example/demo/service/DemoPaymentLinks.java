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
        return issue(invoiceId, null);
    }

    Ticket issue(Contribution contribution) {
        return issue(null, contribution);
    }

    private Ticket issue(Long invoiceId, Contribution contribution) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        var ticket = new Ticket(token, invoiceId, contribution, clock.instant().plus(TTL));
        links.put(token, ticket);
        return ticket;
    }

    long invoiceId(String token) {
        var ticket = require(token);
        if (ticket.invoiceId() == null) {
            throw new ResponseStatusException(HttpStatus.GONE, "Đường dẫn không dùng cho hóa đơn.");
        }
        return ticket.invoiceId();
    }

    Ticket require(String token) {
        Ticket ticket = token.matches("[A-Za-z0-9_-]{43}") ? links.getIfPresent(token) : null;
        if (ticket == null || !clock.instant().isBefore(ticket.expiresAt())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Đường dẫn không hợp lệ hoặc đã hết hạn.");
        }
        return ticket;
    }

    record Ticket(String token, Long invoiceId, Contribution contribution, Instant expiresAt) {}

    record Contribution(long campaignId, long householdId, long userId, long residentId,
                        java.math.BigDecimal amount, java.util.UUID requestKey) {}
}
