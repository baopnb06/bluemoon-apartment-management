package com.example.demo.service;

import com.example.demo.controller.ForgotPasswordController;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.validation.BeanPropertyBindingResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

class OtpMailDeliveryTests {
    @Test
    void smtpUsesConfiguredSenderAndOnlyTheRequestedRecipient() {
        var sender = mock(JavaMailSender.class);
        var properties = configuredMail();
        var mail = new MailService(sender, properties);
        String code = mail.generateOTP();
        String recipient = "recipient@example.invalid";

        mail.sendOTP(recipient, code);

        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(message.capture());
        assertThat(message.getValue().getFrom()).isEqualTo(properties.getUsername());
        assertThat(message.getValue().getTo()).containsExactly(recipient);
        assertThat(message.getValue().getText()).contains(code);
    }

    @Test
    void missingCredentialsReturnUnavailableBeforeLookingUpTheAccount() {
        var otp = mock(OTPService.class);
        var controller = new ForgotPasswordController(otp, new SyncTaskExecutor(), new OtpMailDispatcher(new MailProperties()));
        var request = new ForgotPasswordController.ForgotPasswordRequest("fixture-user");

        var response = controller.sendOTP(request, new BeanPropertyBindingResult(request, "request"));

        assertThat(response.getStatusCode()).isEqualTo(SERVICE_UNAVAILABLE);
        verifyNoInteractions(otp);
    }

    @Test
    void fullQueueReturnsUnavailableBeforeLookingUpTheAccount() {
        var otp = mock(OTPService.class);
        var controller = new ForgotPasswordController(otp, task -> { throw new TaskRejectedException("fixture queue"); },
                new OtpMailDispatcher(configuredMail()));
        var request = new ForgotPasswordController.ForgotPasswordRequest("fixture-user");

        var response = controller.sendOTP(request, new BeanPropertyBindingResult(request, "request"));

        assertThat(response.getStatusCode()).isEqualTo(SERVICE_UNAVAILABLE);
        verifyNoInteractions(otp);
    }

    private static MailProperties configuredMail() {
        var properties = new MailProperties();
        properties.setUsername("sender@example.invalid");
        properties.setPassword("stub");
        return properties;
    }
}
