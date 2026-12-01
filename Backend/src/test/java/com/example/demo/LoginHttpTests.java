package com.example.demo;

import com.example.demo.controller.AuthController;
import com.example.demo.exception.GlobalExceptionHandler;
import com.example.demo.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginHttpTests {
    private JwtService jwtService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        byte[] signingKey = new byte[32];
        new SecureRandom().nextBytes(signingKey);
        jwtService = new JwtService(Base64.getEncoder().encodeToString(signingKey), 60_000);

        var passwordEncoder = new BCryptPasswordEncoder();
        var active = User.withUsername("active-user")
                .password(passwordEncoder.encode("fixture-password")).roles("USER").build();
        var disabled = User.withUserDetails(active).username("disabled-user").disabled(true).build();
        var provider = new DaoAuthenticationProvider(passwordEncoder);
        provider.setUserDetailsService(new InMemoryUserDetailsManager(active, disabled));
        mvc = createMvc(new ProviderManager(provider));
    }

    @Test
    void validCredentialsReturnSignedToken() throws Exception {
        var response = login(mvc, "active-user", "fixture-password")
                .andExpect(status().isOk())
                .andReturn().getResponse();

        String token = response.getContentAsString();
        assertThat(jwtService.extractUsername(token)).isEqualTo("active-user");
        assertThat(jwtService.extractRole(token)).isEqualTo("ROLE_USER");
        assertThat(token).doesNotContain("fixture-password");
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

    @Test
    void malformedJsonRemainsBadRequest() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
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
