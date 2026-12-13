package com.example.demo.service;

import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
public class MailService {
    private static final int OTP_LENGTH = 6;
    private final SecureRandom secureRandom = new SecureRandom();
    private final JavaMailSender mailSender;
    private final MailProperties mail;

    public MailService(JavaMailSender mailSender, MailProperties mail) {
        this.mailSender = mailSender;
        this.mail = mail;
    }

    public void sendOTP(String toEmail, String otp) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mail.getUsername());
        message.setTo(toEmail);
        message.setSubject("Mã xác nhận");
        message.setText("Mã OTP của bạn là: " + otp + "\nMã này chỉ có hiệu lực trong 5 phút.");
        mailSender.send(message);
    }

    public String generateOTP() {
        StringBuilder otp = new StringBuilder();
        for (int i = 0; i < OTP_LENGTH; i++) {
            otp.append(secureRandom.nextInt(10)); // Sinh số từ 0-9
        }
        return otp.toString();
    }
}
