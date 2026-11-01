package com.feepayment.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * EmailService — Dispatches 2-Step Verification OTPs via JavaMailSender (SMTP)
 * with graceful dev-mode console fallback if SMTP is unconfigured or unavailable.
 */
@Service
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    @Value("${app.otp.dev-mode:true}")
    private boolean devMode;

    public EmailService(@Autowired(required = false) JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendOtpEmail(String recipientEmail, String plainOtp, String role, int expiryMinutes) {
        boolean sentSuccessfully = false;

        // Try SMTP delivery if JavaMailSender is available and configured
        if (mailSender != null && mailFrom != null && !mailFrom.isBlank() && !mailFrom.startsWith("${")) {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

                helper.setFrom(mailFrom, "MMCOE Fee Management Security");
                helper.setTo(recipientEmail);
                helper.setSubject("Your MMCOE 2-Step Verification Code: " + plainOtp);

                String htmlContent = buildOtpHtmlEmail(recipientEmail, plainOtp, role, expiryMinutes);
                helper.setText(htmlContent, true);

                mailSender.send(message);
                sentSuccessfully = true;
                log.info("Successfully dispatched OTP email via SMTP to {}", maskEmail(recipientEmail));
            } catch (Exception e) {
                log.warn("SMTP email delivery failed for {} ({}). Falling back to dev-mode logging.",
                        maskEmail(recipientEmail), e.getMessage());
            }
        }

        // If SMTP delivery was not performed or failed, print prominent banner in Dev Mode
        if (!sentSuccessfully && devMode) {
            printDevOtpBanner(recipientEmail, plainOtp, role, expiryMinutes);
        }
    }

    private void printDevOtpBanner(String email, String otp, String role, int expiryMinutes) {
        String border = "=".repeat(78);
        System.out.println("\n" + border);
        System.out.println("  [DEV MODE] 2-STEP VERIFICATION OTP NOTIFICATION");
        System.out.println(border);
        System.out.printf("  Recipient:    %s\n", email);
        System.out.printf("  Role:         %s\n", role);
        System.out.printf("  >>> OTP CODE: %s <<<\n", otp);
        System.out.printf("  Validity:     %d Minutes\n", expiryMinutes);
        System.out.println("  Notice:       SMTP not configured; code printed for local dev verification.");
        System.out.println(border + "\n");
    }

    private String buildOtpHtmlEmail(String email, String otp, String role, int expiryMinutes) {
        return """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"></head>
            <body style="font-family:'Segoe UI',Helvetica,Arial,sans-serif;background-color:#f8fafc;padding:24px;color:#1e293b;">
              <div style="max-width:540px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:12px;padding:32px;box-shadow:0 4px 12px rgba(0,0,0,0.05);">
                <div style="text-align:center;border-bottom:2px solid #2563eb;padding-bottom:16px;margin-bottom:24px;">
                  <h2 style="color:#1e3a5f;margin:0 0 4px 0;font-size:20px;">Marathwada Mitra Mandal's College of Engineering</h2>
                  <p style="color:#64748b;font-size:13px;margin:0;">Fee Payment Management Platform &bull; Security Verification</p>
                </div>
                <p style="font-size:15px;line-height:1.6;">Hello,</p>
                <p style="font-size:14px;line-height:1.6;color:#475569;">
                  A login request was initiated for your <strong>%s</strong> account (<code>%s</code>). Use the single-use verification code below to complete your sign-in:
                </p>
                <div style="text-align:center;margin:28px 0;">
                  <div style="display:inline-block;letter-spacing:10px;font-size:32px;font-weight:800;color:#2563eb;background:#eff6ff;padding:14px 28px;border-radius:8px;border:1px dashed #93c5fd;">
                    %s
                  </div>
                  <p style="font-size:12px;color:#dc2626;margin-top:8px;font-weight:600;">
                    Expires in %d minutes &bull; Single-use only
                  </p>
                </div>
                <p style="font-size:13px;color:#64748b;line-height:1.5;">
                  If you did not initiate this login request, please change your password immediately or alert the MMCOE IT Helpdesk.
                </p>
                <div style="border-top:1px solid #f1f5f9;margin-top:24px;padding-top:16px;text-align:center;font-size:11px;color:#94a3b8;">
                  This is an automated security dispatch from MMCOE Karvenagar, Pune - 411052.
                </div>
              </div>
            </body>
            </html>
            """.formatted(role, maskEmail(email), otp, expiryMinutes);
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "*****";
        String[] parts = email.split("@");
        String user = parts[0];
        String domain = parts[1];
        if (user.length() <= 2) {
            return user.charAt(0) + "***@" + domain;
        }
        return user.substring(0, 2) + "***" + user.substring(user.length() - 1) + "@" + domain;
    }
}
