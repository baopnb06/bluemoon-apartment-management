package com.example.demo;

import com.example.demo.controller.RegisterAuthController;
import com.example.demo.security.JwtAuthenticationFilter;
import com.example.demo.service.JwtService;
import com.example.demo.service.OTPService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class SensitiveAuthenticationLoggingTests {

    @Test
    void rejectedJwtDoesNotLogTokenOrParserDetails(CapturedOutput output) throws Exception {
        String token = "fixture-bearer-token";
        String parserDetails = "fixture-parser-details";
        JwtService jwtService = mock(JwtService.class);
        when(jwtService.extractUsername(token)).thenThrow(new IllegalArgumentException(parserDetails));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        MockFilterChain chain = new MockFilterChain();

        new JwtAuthenticationFilter(jwtService).doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(output.getAll())
                .contains("JWT authentication rejected.")
                .doesNotContain(token, parserDetails);
    }

    @Test
    void resendingOtpDoesNotLogSessionIdOrEmail(CapturedOutput output) {
        String sessionId = "fixture-session-id";
        String email = "logging-test@example.invalid";
        MockHttpSession session = new MockHttpSession(null, sessionId);
        session.setAttribute("email", email);
        OTPService otpService = mock(OTPService.class);
        RegisterAuthController controller = new RegisterAuthController();
        ReflectionTestUtils.setField(controller, "otpService", otpService);

        assertThat(controller.resendOTP(session).getStatusCode().is2xxSuccessful()).isTrue();
        verify(otpService).sendGmailAuthentication(email);
        assertThat(output.getAll()).doesNotContain(sessionId, email);
    }
}
