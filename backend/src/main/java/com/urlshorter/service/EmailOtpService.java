package com.urlshorter.service;

import jakarta.mail.internet.MimeMessage;
import java.security.SecureRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
public class EmailOtpService {

    private static final Logger log = LoggerFactory.getLogger(EmailOtpService.class);
    private final SecureRandom secureRandom = new SecureRandom();

    private final JavaMailSender mailSender;
    private final String mailFrom;
    private final String mailPassword;

    public EmailOtpService(
            @Autowired(required = false) JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String mailFrom) {
        this(mailSender, mailFrom, "");
    }

    @Autowired
    public EmailOtpService(
            @Autowired(required = false) JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String mailFrom,
            @Value("${spring.mail.password:}") String mailPassword) {
        this.mailSender = mailSender;
        this.mailFrom = mailFrom == null ? "" : mailFrom.trim();
        this.mailPassword = mailPassword == null ? "" : mailPassword.trim();
    }

    public String generateOtpCode() {
        int code = secureRandom.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    public void sendVerificationOtp(String toEmail, String otp, int expirationMinutes) {
        OtpEmailTemplate template = new OtpEmailTemplate(
                "OTP VERIFICATION CODE",
                "Your Tynko Verification Code: " + otp,
                "Security Code",
                "Verify your email address",
                "Use the 6-digit verification code below to finish signing up for Tynko.",
                "YOUR VERIFICATION CODE",
                "Valid for " + expirationMinutes + " minutes",
                "Never share this code with anyone. Tynko will never ask for your verification code by phone or chat.",
                "If you did not request this email, you can safely ignore it."
        );
        dispatchOtpEmail(template, toEmail, otp, expirationMinutes);
    }

    public void sendPasswordResetOtp(String toEmail, String otp, int expirationMinutes) {
        OtpEmailTemplate template = new OtpEmailTemplate(
                "PASSWORD RESET OTP CODE",
                "Tynko Password Reset Code: " + otp,
                "Password Reset",
                "Reset your Tynko password",
                "Use the 6-digit code below to set a new password for your Tynko account.",
                "PASSWORD RESET CODE",
                "Expires in " + expirationMinutes + " minutes",
                "If you did not request a password reset, you can safely ignore this email. "
                        + "Your password will remain unchanged.",
                "Tynko Account Security"
        );
        dispatchOtpEmail(template, toEmail, otp, expirationMinutes);
    }

    String buildPlainTextBody(OtpEmailTemplate template, String otp) {
        return "Tynko - " + template.badgeLabel() + "\n\n"
                + template.heading() + "\n"
                + template.intro() + "\n\n"
                + template.codeLabel() + ": " + otp + "\n"
                + template.expiryLabel() + "\n\n"
                + template.securityNotice() + "\n\n"
                + template.footerNote() + "\n"
                + "Tynko Link Platform";
    }

    String buildHtmlBody(OtpEmailTemplate template, String otp) {
        String spacedOtp = HtmlUtils.htmlEscape(formatSpacedOtp(otp));
        String badge = HtmlUtils.htmlEscape(template.badgeLabel());
        String heading = HtmlUtils.htmlEscape(template.heading());
        String intro = HtmlUtils.htmlEscape(template.intro());
        String codeLabel = HtmlUtils.htmlEscape(template.codeLabel());
        String expiryLabel = HtmlUtils.htmlEscape(template.expiryLabel());
        String securityNotice = HtmlUtils.htmlEscape(template.securityNotice());
        String footerNote = HtmlUtils.htmlEscape(template.footerNote());

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f1f5f9;\
                font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;\
                color:#0f172a;">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0"
                         style="background-color:#f1f5f9;padding:36px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0"
                               style="max-width:560px;background-color:#ffffff;border-radius:18px;\
                border:1px solid #e2e8f0;overflow:hidden;\
                box-shadow:0 16px 40px -16px rgba(15,23,42,0.12);">
                          <tr>
                            <td style="height:4px;background:linear-gradient(90deg,#38bdf8 0%%,#2563eb 100%%);\
                background-color:#2563eb;font-size:0;line-height:0;">&nbsp;</td>
                          </tr>
                          <tr>
                            <td style="padding:26px 32px 18px 32px;border-bottom:1px solid #f1f5f9;">
                              <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0">
                                <tr>
                                  <td align="left" valign="middle">
                                    <table role="presentation" cellspacing="0" cellpadding="0" border="0">
                                      <tr>
                                        <td valign="middle"
                                            style="width:32px;height:32px;border-radius:9px;\
                background:linear-gradient(135deg,#38bdf8 0%%,#2563eb 100%%);background-color:#2563eb;\
                text-align:center;color:#ffffff;font-weight:800;font-size:18px;line-height:32px;">T</td>
                                        <td valign="middle"
                                            style="padding-left:10px;font-size:20px;font-weight:800;\
                color:#0f172a;letter-spacing:-0.02em;">Tynko</td>
                                      </tr>
                                    </table>
                                  </td>
                                  <td align="right" valign="middle">
                                    <span style="display:inline-block;padding:5px 12px;border-radius:999px;\
                background-color:#e0f2fe;color:#0369a1;font-size:12px;font-weight:600;">%s</span>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td align="center" style="padding:30px 32px 28px 32px;">
                              <h1 style="margin:0 0 10px 0;font-size:24px;line-height:1.25;\
                font-weight:800;color:#0f172a;letter-spacing:-0.02em;">%s</h1>
                              <p style="margin:0 0 26px 0;font-size:15px;line-height:1.6;\
                color:#475569;max-width:420px;">%s</p>
                              <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0"
                                     style="background-color:#f8fafc;border:1.5px solid #bae6fd;\
                border-radius:14px;">
                                <tr>
                                  <td align="center" style="padding:20px 16px 22px 16px;">
                                    <div style="font-size:11px;font-weight:700;letter-spacing:0.12em;\
                text-transform:uppercase;color:#64748b;margin-bottom:10px;">%s</div>
                                    <div style="font-family:'JetBrains Mono','SFMono-Regular',Consolas,\
                'Liberation Mono',Menlo,monospace;font-size:32px;font-weight:800;\
                letter-spacing:0.14em;color:#0f172a;line-height:1.2;">%s</div>
                                  </td>
                                </tr>
                              </table>
                              <div style="margin:18px 0 22px 0;">
                                <span style="display:inline-block;padding:6px 14px;border-radius:999px;\
                background-color:#fef3c7;color:#92400e;font-size:12px;font-weight:600;">%s</span>
                              </div>
                              <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0"
                                     style="background-color:#f8fafc;border:1px solid #e2e8f0;\
                border-radius:10px;">
                                <tr>
                                  <td align="center"
                                      style="padding:13px 18px;font-size:13px;line-height:1.55;\
                color:#475569;">%s</td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td align="center"
                                style="padding:18px 32px 24px 32px;background-color:#f8fafc;\
                border-top:1px solid #f1f5f9;">
                              <p style="margin:0 0 6px 0;font-size:12px;line-height:1.5;color:#64748b;">%s</p>
                              <p style="margin:0;font-size:12px;font-weight:600;color:#94a3b8;">\
                Tynko Link Platform</p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                HtmlUtils.htmlEscape(template.subject()),
                badge,
                heading,
                intro,
                codeLabel,
                spacedOtp,
                expiryLabel,
                securityNotice,
                footerNote
        );
    }

    private void dispatchOtpEmail(
            OtpEmailTemplate template,
            String toEmail,
            String otp,
            int expirationMinutes) {
        log.info("=================== [{}] ===================", template.logHeader());
        log.info("Target Email: {}", toEmail);
        log.info("OTP Code:     {}", otp);
        log.info("Expires in:   {} minutes", expirationMinutes);
        log.info("===============================================================");

        if (mailSender != null && !mailFrom.isBlank() && !mailPassword.isBlank()) {
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                helper.setFrom(mailFrom);
                helper.setTo(toEmail);
                helper.setSubject(template.subject());
                helper.setText(buildPlainTextBody(template, otp), buildHtmlBody(template, otp));
                mailSender.send(mimeMessage);
                log.info("HTML OTP email ({}) successfully dispatched to {}", template.logHeader(), toEmail);
            } catch (Exception ex) {
                log.warn("Could not dispatch SMTP email to {}: {}. Dev log OTP available above.",
                        toEmail, ex.getMessage());
            }
        } else {
            log.info("SMTP mail credentials not fully configured in .env. OTP logged above for verification.");
        }
    }

    private String formatSpacedOtp(String otp) {
        if (otp == null || otp.isBlank()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < otp.length(); i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(otp.charAt(i));
        }
        return sb.toString();
    }

    record OtpEmailTemplate(
            String logHeader,
            String subject,
            String badgeLabel,
            String heading,
            String intro,
            String codeLabel,
            String expiryLabel,
            String securityNotice,
            String footerNote
    ) {
    }
}
