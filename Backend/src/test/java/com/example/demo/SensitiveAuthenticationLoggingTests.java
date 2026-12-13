package com.example.demo;

import com.example.demo.controller.RegisterAuthController;
import com.example.demo.controller.RegisterController;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.JwtAuthenticationFilter;
import com.example.demo.service.JwtService;
import com.example.demo.service.MailService;
import com.example.demo.service.OtpMailDispatcher;
import com.example.demo.service.RegistrationOtpService;
import com.example.demo.service.ResidentRegistrationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.validation.BeanPropertyBindingResult;

import java.util.List;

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
        when(jwtService.extractAllClaims(token)).thenThrow(new IllegalArgumentException(parserDetails));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        MockFilterChain chain = new MockFilterChain();

        new JwtAuthenticationFilter(jwtService, mock(UserRepository.class)).doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(output.getAll())
                .contains("JWT authentication rejected.")
                .doesNotContain(token, parserDetails);
    }

    @Test
    void resendingOtpDoesNotLogSessionIdEmailOrCode(CapturedOutput output) {
        String sessionId = "fixture-session-id";
        String email = "logging-test@example.invalid";
        String code = "938241";
        MockHttpSession session = new MockHttpSession(null, sessionId);
        var request = new RegisterController.RegistrationRequest("fixture-user", email, "Fixture-Pass1!");
        var mailService = mock(MailService.class);
        when(mailService.generateOTP()).thenReturn(code);
        var passwords = new BCryptPasswordEncoder(4);
        var otpService = new RegistrationOtpService(mailService, passwords);
        var residents = mock(ResidentRepository.class);
        var profile = mock(ResidentRepository.RegistrationProfile.class);
        when(profile.getId()).thenReturn(1L);
        when(profile.getEmail()).thenReturn(email);
        when(residents.findRegistrationProfiles(email)).thenReturn(List.of(profile));
        var registration = new ResidentRegistrationService(residents, mock(UserRepository.class), passwords, otpService);
        new RegisterController(registration).registerUser(request, new BeanPropertyBindingResult(request, "request"), session);
        var mail = new MailProperties();
        mail.setUsername("stub@example.invalid");
        mail.setPassword("stub");
        var controller = new RegisterAuthController(registration, new SyncTaskExecutor(),
                new OtpMailDispatcher(mail));

        assertThat(controller.resendOTP(session).getStatusCode().is2xxSuccessful()).isTrue();
        verify(mailService).sendOTP(email, code);
        assertThat(output.getAll()).doesNotContain(sessionId, email, code);
    }
}
