package com.example.demo.service;

import com.example.demo.config.DemoQrSettings;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

class DemoQrSettingsTests {
    private static final String DEMO_JDBC = "jdbc:mysql://127.0.0.1:33479/bluemoon_qr_demo?sslMode=DISABLED";
    private static final String ORIGIN = "http://192.168.50.20:3000";
    private static final String DEMO_USER = "bluemoon_qr_demo_app";

    @Test
    void realModeRejectsDemoConfirmationBeforeAccessingAnyData() {
        var normal = new DemoQrSettings(new MockEnvironment(), false, "", true,
                "jdbc:mysql://localhost:3307/bluemoon_db", "bluemoon_app");
        var jdbc = mock(JdbcTemplate.class);
        var ledger = mock(PaymentLedgerService.class);
        var demo = new DemoQrPaymentService(normal, jdbc, null, null, ledger, null, null, null);
        assertThat(normal.enabled()).isFalse();
        assertThatThrownBy(() -> demo.confirm(null, "unused"))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(NOT_FOUND));
        verifyNoInteractions(jdbc, ledger);
    }

    @Test
    void refusesDemoWithoutItsProfileDatabaseAccountAndExclusiveMode() {
        var environment = new MockEnvironment();
        assertThatThrownBy(() -> new DemoQrSettings(environment, true, ORIGIN, false, DEMO_JDBC, DEMO_USER))
                .isInstanceOf(IllegalStateException.class);
        environment.setActiveProfiles("qr-demo");
        assertThatThrownBy(() -> new DemoQrSettings(environment, true, ORIGIN, true, DEMO_JDBC, DEMO_USER))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new DemoQrSettings(environment, true, ORIGIN, false,
                "jdbc:mysql://localhost:3307/bluemoon_db", "bluemoon_app")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new DemoQrSettings(environment, true, ORIGIN, false, DEMO_JDBC, "bluemoon_app"))
                .isInstanceOf(IllegalStateException.class);
        environment.setActiveProfiles("qr-demo", "production");
        assertThatThrownBy(() -> new DemoQrSettings(environment, true, ORIGIN, false, DEMO_JDBC, DEMO_USER))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void verifiesTheDatabaseUsedByTheCurrentConnection() {
        var environment = new MockEnvironment();
        environment.setActiveProfiles("qr-demo");
        var settings = new DemoQrSettings(environment, true, ORIGIN, false, DEMO_JDBC, DEMO_USER);
        assertThat(settings.frontendOrigin()).isEqualTo(ORIGIN);
        var jdbc = mock(JdbcTemplate.class);
        var ledger = mock(PaymentLedgerService.class);
        when(jdbc.queryForObject("SELECT DATABASE()", String.class)).thenReturn("bluemoon_db");
        var demo = new DemoQrPaymentService(settings, jdbc, null, null, ledger, null, null, null);
        assertThatThrownBy(() -> demo.confirm(null, "unused"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(SERVICE_UNAVAILABLE));
        verifyNoInteractions(ledger);
    }

    @Test
    void permitsAnExplicitLocalTestDatabaseAndBlocksBankConfigurationAndLedger() {
        var environment = new MockEnvironment().withProperty("payment.demo.test-database", "true");
        environment.setActiveProfiles("qr-demo");
        String local = "jdbc:mysql://localhost:3307/bluemoon_db";
        var settings = new DemoQrSettings(environment, true, ORIGIN, false, local, "bluemoon_app");
        assertThat(settings.matchesDatabase("bluemoon_db")).isTrue();

        var jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT DATABASE()", String.class)).thenReturn("bluemoon_db");
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(PaymentLedgerService.DEMO_PROVIDER))).thenReturn(true);
        var ledger = mock(PaymentLedgerService.class);
        var demo = new DemoQrPaymentService(settings, jdbc, null, null, ledger, null, null, null);
        assertThatThrownBy(() -> demo.confirm(null, "unused"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(SERVICE_UNAVAILABLE));
        verifyNoInteractions(ledger);

        environment.setProperty("payment.bank.account", "123456");
        assertThatThrownBy(() -> new DemoQrSettings(environment, true, ORIGIN, false, local, "bluemoon_app"))
                .isInstanceOf(IllegalStateException.class);
    }
}
