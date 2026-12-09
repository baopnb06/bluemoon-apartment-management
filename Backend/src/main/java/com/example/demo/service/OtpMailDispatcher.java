package com.example.demo.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataAccessException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class OtpMailDispatcher {
    private static final Logger log = LoggerFactory.getLogger(OtpMailDispatcher.class);
    private final MailProperties mail;

    public OtpMailDispatcher(MailProperties mail) {
        this.mail = mail;
    }

    public boolean submit(TaskExecutor executor, Runnable delivery) {
        if (!StringUtils.hasText(mail.getUsername()) || !StringUtils.hasText(mail.getPassword())) {
            return false;
        }
        try {
            executor.execute(() -> {
                try {
                    delivery.run();
                } catch (MailAuthenticationException ex) {
                    log.warn("OTP SMTP authentication failed. Check the configured mail account and App Password.");
                } catch (MailException ex) {
                    log.warn("OTP SMTP delivery failed. Check the SMTP connection, TLS and sender configuration.");
                } catch (DataAccessException ex) {
                    log.warn("OTP delivery could not check the account data.");
                }
            });
            return true;
        } catch (TaskRejectedException ex) {
            log.warn("OTP delivery queue is full.");
            return false;
        }
    }
}
