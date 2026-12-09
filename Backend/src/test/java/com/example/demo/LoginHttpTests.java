package com.example.demo;

import com.example.demo.controller.AuthController;
import com.example.demo.exception.GlobalExceptionHandler;
import com.example.demo.security.JwtAuthenticationFilter;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.CustomUserDetailsService;
import com.example.demo.service.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginHttpTests {
    private byte[] signingKey;
    private JwtService jwtService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        signingKey = new byte[32];
        new SecureRandom().nextBytes(signingKey);
        jwtService = new JwtService(Base64.getEncoder().encodeToString(signingKey), 60_000);

        var passwordEncoder = new BCryptPasswordEncoder();
        var users = mock(UserRepository.class);
        String hash = passwordEncoder.encode("fixture-password");
        stubAccount(users, 1L, "active-user", "USER", true, hash);
        stubAccount(users, 2L, "disabled-user", "USER", false, hash);
        stubAccount(users, 3L, "active-admin", "ADMIN", true, hash);
        var provider = new DaoAuthenticationProvider(passwordEncoder);
        provider.setUserDetailsService(new CustomUserDetailsService(users, jwtService));
        mvc = createMvc(new ProviderManager(provider));
    }

    @ParameterizedTest
    @CsvSource({"active-user, ROLE_USER", "active-admin, ROLE_ADMIN"})
    void validCredentialsReturnSignedToken(String username, String role) throws Exception {
        var response = login(mvc, username, "fixture-password")
                .andExpect(status().isOk())
                .andReturn().getResponse();

        String token = response.getContentAsString();
        assertThat(jwtService.extractUsername(token)).isEqualTo(username);
        assertThat(jwtService.extractRole(token)).isEqualTo(role);
        assertThat(jwtService.extractAllClaims(token).get("cs", String.class)).isNotBlank();
        assertThat(token).doesNotContain("fixture-password");
    }

    private static void stubAccount(UserRepository users, long id, String name, String role, boolean active, String hash) {
        var account = new com.example.demo.entity.User();
        account.setId(id);
        account.setName(name);
        account.setRole(role);
        account.setActivation(active);
        account.setPassword(hash);
        when(users.findTop2ByName(name)).thenReturn(List.of(account));
    }

    @ParameterizedTest
    @CsvSource({
            "active-user, wrong-password",
            "unknown-user, fixture-password",
            "disabled-user, fixture-password"
    })
    void invalidCredentialsReturnSameSafeResponse(String username, String password) throws Exception {
        login(mvc, username, password)
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Invalid username or password."));
    }

    @Test
    void authenticationServiceFailureReturnsSafeServerError() throws Exception {
        MockMvc failingMvc = createMvc(authentication -> {
            throw new AuthenticationServiceException("Internal fixture details");
        });

        login(failingMvc, "active-user", "fixture-password")
                .andExpect(status().isInternalServerError())
                .andExpect(content().string("Could not sign in. Please try again later."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "{}", "{\"name\":\"active-user\"}", "{\"name\":\" \",\"password\":\"fixture-password\"}"})
    void invalidRequestIsBadRequest(String body) throws Exception {
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidAndExpiredTokensDoNotAuthenticate() throws Exception {
        String expiredToken = Jwts.builder()
                .subject("active-user")
                .claim("role", "ROLE_USER")
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(signingKey), Jwts.SIG.HS256)
                .compact();
        var filter = new JwtAuthenticationFilter(jwtService, mock(UserRepository.class));

        try {
            for (String token : new String[] {"invalid-token", expiredToken}) {
                SecurityContextHolder.clearContext();
                var request = new MockHttpServletRequest();
                request.addHeader("Authorization", "Bearer " + token);
                var chain = new MockFilterChain();

                filter.doFilter(request, new MockHttpServletResponse(), chain);

                assertThat(chain.getRequest()).isSameAs(request);
                assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
            }
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private MockMvc createMvc(AuthenticationManager authenticationManager) {
        return MockMvcBuilders.standaloneSetup(new AuthController(authenticationManager, jwtService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ResultActions login(MockMvc client, String username, String password) throws Exception {
        return client.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content("""
                        {"name":"%s","password":"%s"}
                        """.formatted(username, password)));
    }
}
