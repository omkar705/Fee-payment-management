package com.feepayment.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * LoginOtp — Represents an active or historical 2-step verification record.
 * Security Note:
 *   - The plain OTP is NEVER persisted; only a salted BCrypt hash is stored in hashedOtp.
 *   - preAuthToken is an unguessable UUID used as a temporary authorization ticket
 *     between Step 1 (password verified) and Step 2 (OTP verified).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginOtp {
    private Long id;
    private Long userId;
    private String email;
    private String role;
    private String hashedOtp;
    private String preAuthToken;
    private int attempts;
    private int maxAttempts = 5;
    private boolean used;
    private boolean locked;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private LocalDateTime lastResendAt;
    private int resendCount;

    public boolean isExpired() {
        return expiresAt != null && LocalDateTime.now().isAfter(expiresAt);
    }

    public boolean isBlocked() {
        return used || locked || isExpired() || attempts >= maxAttempts;
    }
}
