package com.example.demo;

import com.example.demo.service.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.http.HttpHeaders.*;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpStatus.OK;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class AuthenticationSecurityRegressionTests {
    private static final String LOGIN = "/api/auth/login";
    private static final String PROFILE = "/api/user/profile";
    private static final String USERS = "/api/admin/users";
    private static final String PASSWORD = "Fixture-Pass1!";
    private static final String ALLOWED_ORIGIN = "http://localhost:3000";
    private static final String FOREIGN_ORIGIN = "https://untrusted.example.invalid";

    @Autowired private MockMvc mvc;
    @Autowired private TestRestTemplate http;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtService jwt;
    @Autowired private PasswordEncoder passwords;

    @Value("${app.jwt.secret}")
    private String testSigningKey;

    private String resident;
    private String admin;
    private String fixtureHash;
    private String fixtureEmail;

    @BeforeEach
    void createAccounts() {
        String prefix = "auth05-" + UUID.randomUUID();
        resident = prefix + "-resident";
        admin = prefix + "-admin";
        fixtureHash = passwords.encode(PASSWORD);
        fixtureEmail = prefix + "@example.invalid";
        jdbc.update("INSERT INTO residents (full_name, email) VALUES (?, ?)", prefix, fixtureEmail);
        Long residentId = jdbc.queryForObject("SELECT id FROM residents WHERE email = ?", Long.class, fixtureEmail);
        jdbc.update("INSERT INTO users (name, password, resident_id, role) VALUES (?, ?, ?, 'USER')",
                resident, fixtureHash, residentId);
        jdbc.update("INSERT INTO users (name, password, role) VALUES (?, ?, 'ADMIN')", admin, fixtureHash);
    }

    @AfterEach
    void removeAccounts() {
        jdbc.update("DELETE FROM users WHERE name IN (?, ?)", resident, admin);
        jdbc.update("DELETE FROM residents WHERE email = ?", fixtureEmail);
    }

    @ParameterizedTest(name = "{0} enforces admin access")
    @ValueSource(strings = {
            "/api/admin/residents",
            "/api/admin/resident-requests",
            "/api/admin/fee-types",
            "/api/admin/fee-campaigns",
            "/api/admin/fee-statistics",
            "/api/admin/payments",
            "/api/admin/vehicles",
            "/api/admin/parking-lots",
            "/api/admin/parking-rentals",
            "/api/admin/utilities"
    })
    void adminEndpointsRejectAnonymousAndResidentButAcceptAdmin(String url) throws Exception {
        mvc.perform(get(url)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(url), tokenFor(jwt, jdbc, resident, "ROLE_USER"))).andExpect(status().isForbidden());
        mvc.perform(bearer(get(url), tokenFor(jwt, jdbc, admin, "ROLE_ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void requestsAndTokenRoleCannotGrantAdminPermissionsAndLoginDoesNotCreateCookieAuth() throws Exception {
        // Registrations use a real servlet session. Check that it cannot carry API authority.
        var registration = http.postForEntity("/api/auth/register",
                Map.of("name", resident + "-pending", "email", fixtureEmail, "password", PASSWORD), String.class);
        assertThat(registration.getStatusCode().value()).isEqualTo(202);
        String cookie = registration.getHeaders().getFirst(SET_COOKIE);
        assertThat(cookie != null && cookie.startsWith("JSESSIONID=")).as("registration session cookie is set").isTrue();
        var sessionHeaders = new HttpHeaders();
        sessionHeaders.set(COOKIE, cookie.split(";", 2)[0]);
        var login = http.postForEntity(LOGIN, new HttpEntity<>(
                Map.of("name", resident, "password", PASSWORD, "role", "ADMIN"), sessionHeaders), String.class);
        assertThat(login.getStatusCode()).isEqualTo(OK);
        String token = login.getBody();
        assertThat(jwt.extractRole(token)).isEqualTo("ROLE_USER");
        var claims = jwt.extractAllClaims(token).values();
        assertThat(claims.contains(PASSWORD) || claims.contains(fixtureHash))
                .as("login token omits password and password hash").isFalse();
        var authHeaders = new HttpHeaders();
        authHeaders.putAll(sessionHeaders);
        authHeaders.setBearerAuth(token);
        assertThat(http.exchange(PROFILE, GET, new HttpEntity<>(authHeaders), String.class).getStatusCode()).isEqualTo(OK);
        assertThat(http.exchange(PROFILE, GET, new HttpEntity<>(sessionHeaders), String.class).getStatusCode())
                .isEqualTo(UNAUTHORIZED);
        mvc.perform(bearer(get(USERS), token)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(USERS), tokenFor(jwt, jdbc, resident, "ROLE_ADMIN"))).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredAndInvalidSignatureTokensAreRejectedEvenWithMatchingAccountClaims() throws Exception {
        String valid = tokenFor(jwt, jdbc, resident, "ROLE_USER");
        var claims = jwt.extractAllClaims(valid);
        var key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(testSigningKey));
        String expired = Jwts.builder().subject(resident).claim("role", claims.get("role"))
                .claim("cs", claims.get("cs")).expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(key, Jwts.SIG.HS256).compact();
        int signatureStart = valid.lastIndexOf('.') + 1;
        char replacement = valid.charAt(signatureStart) == 'A' ? 'B' : 'A';
        String invalidSignature = valid.substring(0, signatureStart) + replacement + valid.substring(signatureStart + 1);

        mvc.perform(bearer(get(PROFILE), valid)).andExpect(status().isOk());
        mvc.perform(bearer(get(PROFILE), expired)).andExpect(status().isUnauthorized());
        mvc.perform(bearer(get(PROFILE), invalidSignature)).andExpect(status().isUnauthorized());
    }

    @Test
    void disabledAccountLosesAccessWithAnAlreadyIssuedToken() throws Exception {
        String token = tokenFor(jwt, jdbc, resident, "ROLE_USER");
        mvc.perform(bearer(get(PROFILE), token)).andExpect(status().isOk());
        jdbc.update("UPDATE users SET activation = false WHERE name = ?", resident);
        mvc.perform(bearer(get(PROFILE), token)).andExpect(status().isUnauthorized());
        mvc.perform(post(LOGIN).contentType(APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("name", resident, "password", PASSWORD))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminAccountListContainsTheFixtureWithoutCredentialFields() throws Exception {
        var response = mvc.perform(bearer(get(USERS).param("q", resident), tokenFor(jwt, jdbc, admin, "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value(resident))
                .andExpect(jsonPath("$..password").isEmpty())
                .andExpect(jsonPath("$..passwordHash").isEmpty())
                .andExpect(jsonPath("$..otp").isEmpty())
                .andExpect(jsonPath("$..secret").isEmpty())
                .andReturn().getResponse();

        String body = response.getContentAsString();
        assertThat(body.contains(PASSWORD) || body.contains(fixtureHash))
                .as("admin account response omits password and password hash").isFalse();
    }

    @Test
    void corsAllowsConfiguredOriginForPreflightButStillRequiresAuthentication() throws Exception {
        mvc.perform(preflight(ALLOWED_ORIGIN, "PUT"))
                .andExpect(status().isOk())
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN))
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_METHODS, containsString("PUT")))
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_HEADERS, containsString("authorization")))
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));

        mvc.perform(get(PROFILE).header(ORIGIN, ALLOWED_ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN));
        mvc.perform(bearer(get(PROFILE).header(ORIGIN, ALLOWED_ORIGIN), tokenFor(jwt, jdbc, resident, "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN));
    }

    @Test
    void corsRejectsForeignOriginAndUnconfiguredMethod() throws Exception {
        mvc.perform(preflight(FOREIGN_ORIGIN, "PUT"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist(ACCESS_CONTROL_ALLOW_ORIGIN));
        mvc.perform(preflight(ALLOWED_ORIGIN, "PATCH"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist(ACCESS_CONTROL_ALLOW_ORIGIN));
        mvc.perform(bearer(get(PROFILE).header(ORIGIN, FOREIGN_ORIGIN), tokenFor(jwt, jdbc, resident, "ROLE_USER")))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist(ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    private static MockHttpServletRequestBuilder preflight(String origin, String method) {
        return options(PROFILE).header(ORIGIN, origin).header(ACCESS_CONTROL_REQUEST_METHOD, method)
                .header(ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type");
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header(AUTHORIZATION, "Bearer " + token);
    }
}
