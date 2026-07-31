package com.glaps12.ecommerce.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final boolean logVerificationCode;
    private final String fromAddress;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${app.email.log-verification-code:false}") boolean logVerificationCode,
            @Value("${app.email.from:${spring.mail.username:no-reply@brookyshop.local}}") String fromAddress) {
        this.mailSender = mailSender;
        this.logVerificationCode = logVerificationCode;
        this.fromAddress = fromAddress;
    }

    public void sendVerificationEmail(String to, String code) {
        if (logVerificationCode) {
            LOGGER.warn("Development-only verification code for {}: {}", to, code);
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject("BrookyShop - Account Verification");
            message.setText(
                    "Welcome to BrookyShop!\n\n"
                            + "Please use the following code to verify your account: "
                            + code
                            + "\n\nThank you!");
            mailSender.send(message);
        } catch (Exception exception) {
            LOGGER.error("Verification email could not be sent to {}", to, exception);
            throw new EmailDeliveryException("Verification email could not be sent.", exception);
        }
    }

    public static class EmailDeliveryException extends RuntimeException {
        public EmailDeliveryException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
