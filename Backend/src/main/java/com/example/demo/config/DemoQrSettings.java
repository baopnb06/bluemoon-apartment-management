package com.example.demo.config;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public class DemoQrSettings {
    private static final String DEMO_DATABASE = "bluemoon_qr_demo";
    private static final String LOCAL_DATABASE = "bluemoon_db";
    private final URI origin;
    private final String database;

    public DemoQrSettings(Environment environment,
                          @Value("${payment.demo.enabled:false}") boolean enabled,
                          @Value("${payment.demo.frontend-origin:}") String frontendOrigin,
                          @Value("${payment.qr.enabled:false}") boolean vietQr,
                          @Value("${spring.datasource.url}") String databaseUrl,
                          @Value("${spring.datasource.username}") String databaseUser) {
        if (!enabled) {
            origin = null;
            database = null;
            return;
        }
        boolean dedicated = localUrl(databaseUrl, DEMO_DATABASE) && "bluemoon_qr_demo_app".equals(databaseUser);
        boolean existingTest = localUrl(databaseUrl, LOCAL_DATABASE)
                && Boolean.TRUE.equals(environment.getProperty("payment.demo.test-database", Boolean.class, false));
        if (!environment.acceptsProfiles(Profiles.of("qr-demo & !prod & !production")) || vietQr
                || configured(environment, "payment.bank.bin", "payment.bank.account", "sepay.webhook.secret", "SEPAY_WEBHOOK_SECRET")
                || !(dedicated || existingTest)) {
            throw new IllegalStateException("QR Demo requires the qr-demo profile, a local test database and real payments disabled.");
        }
        database = dedicated ? DEMO_DATABASE : LOCAL_DATABASE;
        URI uri = URI.create(frontendOrigin.strip());
        if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null
                || uri.getUserInfo() != null || !uri.getPath().isEmpty() || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalStateException("Set PAYMENT_DEMO_FRONTEND_ORIGIN to an HTTP(S) origin without a path.");
        }
        origin = uri;
    }

    public boolean enabled() {
        return origin != null;
    }

    public String frontendOrigin() {
        return origin.toString();
    }

    public boolean matchesDatabase(String current) {
        return database != null && database.equals(current);
    }

    private static boolean localUrl(String url, String database) {
        return url.matches("jdbc:mysql://(?:localhost|127\\.0\\.0\\.1)(?::[0-9]+)?/" + database + "(?:\\?[^#]*)?");
    }

    private static boolean configured(Environment environment, String... names) {
        return java.util.Arrays.stream(names).anyMatch(name -> !environment.getProperty(name, "").isBlank());
    }
}
