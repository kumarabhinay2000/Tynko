package com.urlshorter.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;

class EmailOtpServiceTest {

    @Test
    void sendVerificationOtpDispatchesHtmlAndPlainTextMultipartEmail() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        EmailOtpService service = new EmailOtpService(mailSender, "sender@example.com", "app-secret");
        service.sendVerificationOtp("user@example.com", "482910", 10);

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());

        MimeMessage sent = captor.getValue();
        assertThat(sent.getSubject()).isEqualTo("Your Tynko Verification Code: 482910");
        assertThat(sent.getContent()).isInstanceOf(Multipart.class);

        String fullBody = extractText((Multipart) sent.getContent());
        assertThat(fullBody).contains("Verify your email address");
        assertThat(fullBody).contains("Security Code");
        assertThat(fullBody).contains("4 8 2 9 1 0");
        assertThat(fullBody).contains("Valid for 10 minutes");
        assertThat(fullBody).contains("Tynko Link Platform");
        assertThat(fullBody).doesNotContain("—", "–", "·", "•");
    }

    @Test
    void sendPasswordResetOtpDispatchesResetHtmlEmail() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        EmailOtpService service = new EmailOtpService(mailSender, "sender@example.com", "app-secret");
        service.sendPasswordResetOtp("user@example.com", "739204", 10);

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());

        MimeMessage sent = captor.getValue();
        assertThat(sent.getSubject()).isEqualTo("Tynko Password Reset Code: 739204");

        String fullBody = extractText((Multipart) sent.getContent());
        assertThat(fullBody).contains("Reset your Tynko password");
        assertThat(fullBody).contains("Password Reset");
        assertThat(fullBody).contains("7 3 9 2 0 4");
        assertThat(fullBody).contains("Expires in 10 minutes");
        assertThat(fullBody).contains("Tynko Link Platform");
        assertThat(fullBody).doesNotContain("—", "–", "·", "•");
    }

    private String extractText(Multipart multipart) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < multipart.getCount(); i++) {
            Object content = multipart.getBodyPart(i).getContent();
            if (content instanceof Multipart nested) {
                sb.append(extractText(nested));
            } else if (content != null) {
                sb.append(content);
            }
        }
        return sb.toString();
    }
}

