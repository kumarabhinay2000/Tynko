package com.urlshorter.service;

import java.security.SecureRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailOtpService {

    private static final Logger log = LoggerFactory.getLogger(EmailOtpService.class);
    private final SecureRandom secureRandom = new SecureRandom();

    private final JavaMailSender mailSender;
    private final String mailFrom;

    public EmailOtpService(
            @Autowired(required = false) JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String mailFrom) {
        this.mailSender = mailSender;
        this.mailFrom = mailFrom;
    }

    public String generateOtpCode() {
        int code = secureRandom.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    public void sendVerificationOtp(String toEmail, String otp, int expirationMinutes) {
        log.info("=================== [OTP VERIFICATION CODE] ===================");
        log.info("Target Email: {}", toEmail);
        log.info("OTP Code:     {}", otp);
        log.info("Expires in:   {} minutes", expirationMinutes);
        log.info("===============================================================");

        if (mailSender != null && mailFrom != null && !mailFrom.isBlank()) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(mailFrom);
                message.setTo(toEmail);
                message.setSubject("Your Tynko Verification Code: " + otp);
                message.setText(
                        "Welcome to Tynko!\n\n"
                                + "Your 6-digit verification code is: " + otp + "\n"
                                + "This code will expire in " + expirationMinutes + " minutes.\n\n"
                                + "If you did not request this registration, please ignore this email."
                );
                mailSender.send(message);
                log.info("Verification email successfully dispatched to {}", toEmail);
            } catch (Exception ex) {
                log.warn("Could not dispatch SMTP email to {}: {}. Dev log OTP available above.", toEmail, ex.getMessage());
            }
        } else {
            log.info("SMTP mail username not configured in .env. OTP logged above for verification.");
        }
    }
}
