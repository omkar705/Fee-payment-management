package com.feepayment.model;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * ResendOtpRequest — Used when a user requests a fresh OTP during an active pre-auth session.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResendOtpRequest {

    @NotBlank(message = "Pre-authorization token is required")
    private String preAuthToken;
}
