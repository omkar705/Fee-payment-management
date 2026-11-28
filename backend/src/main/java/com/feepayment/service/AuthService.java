package com.feepayment.service;

import com.feepayment.config.JwtUtil;
import com.feepayment.model.*;
import com.feepayment.repository.PasswordResetTokenRepository;
import com.feepayment.repository.StudentRepository;
import com.feepayment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final UserDetailsServiceImpl userDetailsService;
    private final AuditLogService auditLogService;
    private final OtpService otpService;
    private final EmailService emailService;

    private static final SecureRandom RESET_TOKEN_RANDOM = new SecureRandom();
    @Value("${app.public-base-url:http://localhost:8080}")
    private String publicBaseUrl;
    @Value("${app.password-reset.expiration-minutes:30}")
    private int passwordResetExpirationMinutes;

    @Transactional
    public PreAuthResponse login(LoginRequest request) {
        request.setEmail(request.getEmail().trim().toLowerCase(Locale.ROOT));
        // Authenticate credentials
        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
            );
        } catch (Exception e) {
            throw new BadCredentialsException("Invalid credentials.");
        }

        // Load user
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials."));

        // Verify role matches selection
        String dbRole = user.getRole().getName();
        String requestedRole = request.getRole().toUpperCase();

        if (!dbRole.equals(requestedRole)) {
            throw new BadCredentialsException("Invalid credentials or selected role does not match this account.");
        }

        // Check account enabled
        if (!user.getEnabled()) {
            throw new BadCredentialsException("Your account has been deactivated. Please contact the administrator.");
        }

        // Generate JWT
        return otpService.initiateLoginOtp(user, dbRole);
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public LoginResponse verifyOtp(VerifyOtpRequest request) {
        LoginOtp otpRecord = otpService.verifyOtp(request.getPreAuthToken(), request.getOtp());
        User user = userRepository.findById(otpRecord.getUserId())
                .orElseThrow(() -> new BadCredentialsException("Invalid or expired login session."));
        if (!Boolean.TRUE.equals(user.getEnabled())) throw new BadCredentialsException("Account is disabled.");
        userRepository.markEmailVerified(user.getId());
        String role = user.getRole().getName();
        UserDetails details = userDetailsService.loadUserByUsername(user.getEmail());
        String token = jwtUtil.generateToken(details, role);
        String displayName = getDisplayName(user);
        auditLogService.logAction(user.getEmail(), "USER_LOGIN_OTP_VERIFIED", "User",
                String.valueOf(user.getId()), "Successful email verification login as " + role);
        return new LoginResponse(token, user.getEmail(), role, displayName, user.getId());
    }

    @Transactional
    public PreAuthResponse resendOtp(ResendOtpRequest request) {
        return otpService.resendOtp(request.getPreAuthToken());
    }

    private String getDisplayName(User user) {
        String role = user.getRole().getName();
        if ("STUDENT".equals(role)) {
            return studentRepository.findByUserId(user.getId())
                    .map(Student::getName)
                    .orElse(user.getEmail());
        } else if ("ADMIN".equals(role)) {
            return "Administrator";
        } else if ("ACCOUNTS".equals(role)) {
            return "Accounts Officer";
        }
        return user.getEmail();
    }

    @Transactional
    public String forgotPassword(ForgotPasswordRequest request) {
        // Always respond generically to prevent email enumeration
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        Optional<User> userOpt = userRepository.findByEmail(email);

        if (userOpt.isPresent()) {
            User user = userOpt.get();
            String dbRole = user.getRole().getName();

            // Role must match
            if (!dbRole.equalsIgnoreCase(request.getRole())) {
                return "If the account exists, a password reset link has been sent to your registered email.";
            }

            if (tokenRepository.hasRecentRequest(user.getId(),
                    java.sql.Timestamp.valueOf(LocalDateTime.now().minusSeconds(60)))) {
                return "If the account exists, a password reset link has been sent to your registered email.";
            }

            // Delete existing tokens for this user
            tokenRepository.deleteByUser(user);

            // Create new token
            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUser(user);
            resetToken.setUserId(user.getId());
            byte[] tokenBytes = new byte[32];
            RESET_TOKEN_RANDOM.nextBytes(tokenBytes);
            String plainToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
            resetToken.setToken(hashResetToken(plainToken));
            resetToken.setExpiryDate(LocalDateTime.now().plusMinutes(passwordResetExpirationMinutes));
            resetToken.setUsed(false);
            tokenRepository.save(resetToken);

            String resetUrl = publicBaseUrl.replaceAll("/+$", "")
                    + "/forgot-password.html#token=" + plainToken;
            emailService.sendPasswordResetEmail(user.getEmail(), resetUrl, passwordResetExpirationMinutes);
        }

        return "If the account exists, a password reset link has been sent to your registered email.";
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match.");
        }

        if (!request.getNewPassword().matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{12,128}$")) {
            throw new IllegalArgumentException("Use at least 12 characters with uppercase, lowercase, a number, and a symbol.");
        }

        PasswordResetToken resetToken = tokenRepository.findByTokenForUpdate(hashResetToken(request.getToken()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired reset link."));

        if (resetToken.getExpiryDate() == null || resetToken.isExpired()) {
            throw new IllegalArgumentException("Reset link has expired. Please request a new one.");
        }

        if (resetToken.getUsed()) {
            throw new IllegalArgumentException("This reset link has already been used.");
        }

        if (!tokenRepository.markUsedIfValid(resetToken.getId())) {
            throw new IllegalArgumentException("Invalid or expired reset link.");
        }

        // Update password only after atomically consuming the single-use token.
        User user = resetToken.getUser();
        userRepository.updatePassword(user.getId(), passwordEncoder.encode(request.getNewPassword()));
    }

    private static String hashResetToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable.", impossible);
        }
    }
}
