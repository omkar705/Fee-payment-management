package com.feepayment.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * PreAuthResponse — Issued after successful password verification (Step 1).
 * Instructs the client to present the 6-digit OTP screen before full JWT issuance.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PreAuthResponse {
    @Builder.Default
    private boolean requiresOtp = true;
    private String preAuthToken;
    private String maskedEmail;
    private String role;
    private int expiresInSeconds;
    private int resendCooldownSeconds;
    private String message;
    private String devOtp;
}
