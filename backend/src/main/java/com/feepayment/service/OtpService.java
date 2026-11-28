package com.feepayment.service;

import com.feepayment.model.LoginOtp;
import com.feepayment.model.PreAuthResponse;
import com.feepayment.model.User;
import com.feepayment.repository.LoginOtpRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * OtpService — Core implementation of 2-Step Verification for all user roles.
 * Security Pillars:
 *   1. SecureRandom 6-digit generation (100000 - 999999).
 *   2. Cryptographic BCrypt hashing of OTP before persistence (never plaintext in DB).
 *   3. Ephemeral single-use preAuthToken as bridge between Step 1 and Step 2.
 *   4. Strict 5-minute expiry, single-use invalidation.
 *   5. Lockout after max failed attempts (default 5).
 *   6. Rate-limiting resends with 60s cooldown and hourly limit.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OtpService {

    private final LoginOtpRepository loginOtpRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.otp.expiration-minutes:5}")
    private int expirationMinutes;

    @Value("${app.otp.max-attempts:5}")
    private int maxAttempts;

    @Value("${app.otp.resend-cooldown-seconds:60}")
    private int resendCooldownSeconds;

    @Value("${app.otp.max-resends-per-hour:5}")
    private int maxResendsPerHour;

    @Value("${app.otp.max-login-codes-per-hour:5}")
    private int maxLoginCodesPerHour;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Step 1: Initiates 2-Step Verification by generating a SecureRandom OTP,
     * hashing it, creating an ephemeral pre-auth token, and sending the code.
     */
    @Transactional
    public PreAuthResponse initiateLoginOtp(User user, String role) {
        var activeSession = loginOtpRepository.findActiveForUser(user.getId(), LocalDateTime.now());
        if (activeSession.isPresent()) return toPreAuthResponse(activeSession.get());

        if (loginOtpRepository.countRecentSessionsForUser(user.getId(), LocalDateTime.now().minusHours(1)) >= maxLoginCodesPerHour) {
            throw new IllegalArgumentException("Too many verification codes requested. Please try again later.");
        }
        // Invalidate any lingering unverified OTP sessions for this user
        loginOtpRepository.invalidateExistingSessionsForUser(user.getId());

        // Generate 6-digit OTP using SecureRandom
        String plainOtp = generateSecureOtp();

        // Create random UUID pre-auth token
        String preAuthToken = UUID.randomUUID().toString();

        // BCrypt hash the OTP before storing in database
        String hashedOtp = passwordEncoder.encode(plainOtp);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusMinutes(expirationMinutes);

        LoginOtp otpRecord = new LoginOtp();
        otpRecord.setUserId(user.getId());
        otpRecord.setEmail(user.getEmail());
        otpRecord.setRole(role);
        otpRecord.setHashedOtp(hashedOtp);
        otpRecord.setPreAuthToken(preAuthToken);
        otpRecord.setAttempts(0);
        otpRecord.setMaxAttempts(maxAttempts);
        otpRecord.setUsed(false);
        otpRecord.setLocked(false);
        otpRecord.setCreatedAt(now);
        otpRecord.setExpiresAt(expiresAt);
        otpRecord.setLastResendAt(now);
        otpRecord.setResendCount(0);

        loginOtpRepository.save(otpRecord);

        // Send OTP via SMTP or Dev Console Fallback
        emailService.sendOtpEmail(user.getEmail(), plainOtp, role, expirationMinutes);

        return toPreAuthResponse(otpRecord);
    }

    private PreAuthResponse toPreAuthResponse(LoginOtp otp) {
        return PreAuthResponse.builder()
                .requiresOtp(true)
                .preAuthToken(otp.getPreAuthToken())
                .maskedEmail(EmailService.maskEmail(otp.getEmail()))
                .role(otp.getRole())
                .expiresInSeconds(expirationMinutes * 60)
                .resendCooldownSeconds(resendCooldownSeconds)
                .message("Verification code has been sent to your registered email.")
                .build();
    }

    /**
     * Step 2: Validates the entered OTP against the BCrypt hash.
     * Enforces single-use, expiry, and max attempts lockout.
     * OTPs are verified only against their stored BCrypt hash.
     */
    @Transactional(noRollbackFor = BadCredentialsException.class)
    public LoginOtp verifyOtp(String preAuthToken, String enteredOtp) {
        LoginOtp otp = loginOtpRepository.findByPreAuthToken(preAuthToken)
                .orElseThrow(() -> new BadCredentialsException("Invalid or expired session. Please log in again."));

        if (otp.isLocked()) {
            throw new BadCredentialsException("Security lockout: Too many failed attempts. Please log in again.");
        }

        if (otp.isUsed()) {
            throw new BadCredentialsException("This verification code has already been used. Please log in again.");
        }

        if (otp.isExpired()) {
            throw new BadCredentialsException("Verification code has expired. Please request a new code or log in again.");
        }

        if (otp.getAttempts() >= otp.getMaxAttempts()) {
            loginOtpRepository.lockSession(preAuthToken);
            throw new BadCredentialsException("Maximum verification attempts exceeded. Your session is locked. Please log in again.");
        }

        // Compare entered OTP with stored BCrypt hash.
        boolean matches = passwordEncoder.matches(enteredOtp, otp.getHashedOtp());

        if (!matches) {
            loginOtpRepository.incrementAttempts(preAuthToken);
            int newAttemptCount = otp.getAttempts() + 1;

            if (newAttemptCount >= otp.getMaxAttempts()) {
                loginOtpRepository.lockSession(preAuthToken);
                throw new BadCredentialsException("Maximum verification attempts exceeded. Your session is locked. Please log in again.");
            } else {
                int remaining = otp.getMaxAttempts() - newAttemptCount;
                throw new BadCredentialsException("Incorrect verification code. " + remaining + " attempts remaining.");
            }
        }

        // Mark OTP as used so it cannot be replayed
        if (!loginOtpRepository.markUsed(preAuthToken, LocalDateTime.now())) {
            throw new BadCredentialsException("This verification code has already been used or expired.");
        }
        return otp;
    }

    /**
     * Resends a fresh OTP code for an active pre-auth session.
     * Enforces 60-second cooldown and maximum resends per hour.
     */
    @Transactional
    public PreAuthResponse resendOtp(String preAuthToken) {
        LoginOtp otp = loginOtpRepository.findByPreAuthToken(preAuthToken)
                .orElseThrow(() -> new BadCredentialsException("Invalid or expired session. Please log in again."));

        if (otp.isUsed() || otp.isLocked()) {
            throw new BadCredentialsException("This session is no longer active. Please log in again.");
        }

        // Check cooldown
        LocalDateTime now = LocalDateTime.now();
        if (otp.getLastResendAt() != null) {
            long elapsedSeconds = Duration.between(otp.getLastResendAt(), now).getSeconds();
            if (elapsedSeconds < resendCooldownSeconds) {
                long waitTime = resendCooldownSeconds - elapsedSeconds;
                throw new IllegalArgumentException("Please wait " + waitTime + " seconds before requesting a new code.");
            }
        }

        // Check maximum resends limit
        if (otp.getResendCount() >= maxResendsPerHour) {
            loginOtpRepository.lockSession(preAuthToken);
            throw new BadCredentialsException("Maximum resend limit reached for this session. Please log in again.");
        }

        // Generate and hash new OTP
        String newPlainOtp = generateSecureOtp();
        String newHashedOtp = passwordEncoder.encode(newPlainOtp);
        LocalDateTime newExpiry = now.plusMinutes(expirationMinutes);

        loginOtpRepository.updateForResend(preAuthToken, newHashedOtp, newExpiry, now);

        // Dispatch new code
        emailService.sendOtpEmail(otp.getEmail(), newPlainOtp, otp.getRole(), expirationMinutes);

        return PreAuthResponse.builder()
                .requiresOtp(true)
                .preAuthToken(preAuthToken)
                .maskedEmail(EmailService.maskEmail(otp.getEmail()))
                .role(otp.getRole())
                .expiresInSeconds(expirationMinutes * 60)
                .resendCooldownSeconds(resendCooldownSeconds)
                .message("A fresh verification code has been dispatched to your email.")
                .build();
    }

    private String generateSecureOtp() {
        int code = 100000 + secureRandom.nextInt(900000);
        return String.valueOf(code);
    }
}
