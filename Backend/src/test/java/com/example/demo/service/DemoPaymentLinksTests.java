package com.example.demo.service;

import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.GONE;

class DemoPaymentLinksTests {
    @Test
    void randomTokensBindOnlyToTheirInvoiceAndExpire() {
        var clock = mock(Clock.class);
        Instant now = Instant.parse("2026-12-01T10:00:00Z");
        when(clock.instant()).thenReturn(now);
        var links = new DemoPaymentLinks(clock);
        var one = links.issue(161);
        var two = links.issue(162);
        assertThat(one.token()).matches("[A-Za-z0-9_-]{43}").isNotEqualTo(two.token());
        assertThat(links.invoiceId(one.token())).isEqualTo(161);
        assertThat(links.invoiceId(two.token())).isEqualTo(162);
        assertThatThrownBy(() -> links.invoiceId("161")).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> links.invoiceId("X".repeat(43))).isInstanceOf(ResponseStatusException.class);
        when(clock.instant()).thenReturn(one.expiresAt());
        assertThatThrownBy(() -> links.invoiceId(one.token())).isInstanceOfSatisfying(
                ResponseStatusException.class, error -> assertThat(error.getStatusCode()).isEqualTo(GONE));
    }
}
