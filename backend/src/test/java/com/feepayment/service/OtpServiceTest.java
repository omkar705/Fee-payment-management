package com.feepayment.service;

import com.feepayment.model.LoginOtp;
import com.feepayment.model.PreAuthResponse;
import com.feepayment.model.Role;
import com.feepayment.model.User;
import com.feepayment.repository.LoginOtpRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("OtpService Unit Tests — 2-Step Verification Security")
class OtpServiceTest {

    @Mock
    private LoginOtpRepository loginOtpRepository;

    @Mock
    private EmailService emailService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private OtpService otpService;

    private User testUser;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(otpService, "expirationMinutes", 5);
        ReflectionTestUtils.setField(otpService, "maxAttempts", 5);
        ReflectionTestUtils.setField(otpService, "resendCooldownSeconds", 60);
        ReflectionTestUtils.setField(otpService, "maxResendsPerHour", 5);
        ReflectionTestUtils.setField(otpService, "devMode", true);

        Role role = new Role();
        role.setId(3);
        role.setName("STUDENT");

        testUser = new User();
        testUser.setId(101L);
        testUser.setEmail("b25it2010@mmcoe.com");
        testUser.setPassword("hashedPwd");
        testUser.setRole(role);
        testUser.setEnabled(true);

        when(passwordEncoder.encode(anyString())).thenAnswer(invocation -> "bcrypt_" + invocation.getArgument(0));
    }

    @Test
    @DisplayName("Step 1: initiateLoginOtp generates 6-digit OTP, hashes it, saves record, and dispatches email")
    void testInitiateLoginOtp_Success() {
        PreAuthResponse response = otpService.initiateLoginOtp(testUser, "STUDENT");

        assertNotNull(response);
        assertTrue(response.isRequiresOtp());
        assertNotNull(response.getPreAuthToken());
        assertEquals("b2***0@mmcoe.com", response.getMaskedEmail());
        assertEquals("STUDENT", response.getRole());
        assertEquals(300, response.getExpiresInSeconds());
        assertEquals(60, response.getResendCooldownSeconds());

        // Invalidate old sessions must be called
        verify(loginOtpRepository, times(1)).invalidateExistingSessionsForUser(101L);

        // Saved record must be captured and verified
        ArgumentCaptor<LoginOtp> captor = ArgumentCaptor.forClass(LoginOtp.class);
        verify(loginOtpRepository, times(1)).save(captor.capture());

        LoginOtp saved = captor.getValue();
        assertEquals(101L, saved.getUserId());
        assertEquals("b25it2010@mmcoe.com", saved.getEmail());
        assertEquals("STUDENT", saved.getRole());
        assertTrue(saved.getHashedOtp().startsWith("bcrypt_"));
        assertFalse(saved.isUsed());
        assertFalse(saved.isLocked());
        assertEquals(0, saved.getAttempts());

        // Email service must receive plain 6-digit OTP
        verify(emailService, times(1)).sendOtpEmail(eq("b25it2010@mmcoe.com"), matches("^\\d{6}$"), eq("STUDENT"), eq(5));
    }

    @Test
    @DisplayName("Step 2: verifyOtp succeeds when preAuthToken matches and entered OTP satisfies BCrypt hash")
    void testVerifyOtp_Success() {
        String token = "test-pre-auth-token-123";
        String enteredOtp = "654321";

        LoginOtp existing = new LoginOtp();
        existing.setId(1L);
        existing.setUserId(101L);
        existing.setEmail("b25it2010@mmcoe.com");
        existing.setRole("STUDENT");
        existing.setHashedOtp("bcrypt_654321");
        existing.setPreAuthToken(token);
        existing.setAttempts(0);
        existing.setMaxAttempts(5);
        existing.setUsed(false);
        existing.setLocked(false);
        existing.setExpiresAt(LocalDateTime.now().plusMinutes(4));

        when(loginOtpRepository.findByPreAuthToken(token)).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches(enteredOtp, "bcrypt_654321")).thenReturn(true);

        LoginOtp verified = otpService.verifyOtp(token, enteredOtp);

        assertNotNull(verified);
        verify(loginOtpRepository, times(1)).markUsed(token);
        verify(loginOtpRepository, never()).incrementAttempts(anyString());
    }

    @Test
    @DisplayName("Step 2: verifyOtp fails on incorrect OTP, increments attempt count and throws BadCredentialsException")
    void testVerifyOtp_IncorrectCode_DecrementsRemainingAttempts() {
        String token = "test-token";
        LoginOtp existing = new LoginOtp();
        existing.setPreAuthToken(token);
        existing.setHashedOtp("bcrypt_123456");
        existing.setAttempts(1);
        existing.setMaxAttempts(5);
        existing.setUsed(false);
        existing.setLocked(false);
        existing.setExpiresAt(LocalDateTime.now().plusMinutes(4));

        when(loginOtpRepository.findByPreAuthToken(token)).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("999999", "bcrypt_123456")).thenReturn(false);

        BadCredentialsException ex = assertThrows(BadCredentialsException.class, () ->
                otpService.verifyOtp(token, "999999")
        );

        assertTrue(ex.getMessage().contains("Incorrect verification code. 3 attempts remaining."));
        verify(loginOtpRepository, times(1)).incrementAttempts(token);
    }

    @Test
    @DisplayName("Step 2: verifyOtp locks session when attempts reach maxAttempts threshold")
    void testVerifyOtp_MaxAttempts_LocksSession() {
        String token = "test-token";
        LoginOtp existing = new LoginOtp();
        existing.setPreAuthToken(token);
        existing.setHashedOtp("bcrypt_123456");
        existing.setAttempts(4); // 4th attempt failed -> becomes 5th
        existing.setMaxAttempts(5);
        existing.setUsed(false);
        existing.setLocked(false);
        existing.setExpiresAt(LocalDateTime.now().plusMinutes(4));

        when(loginOtpRepository.findByPreAuthToken(token)).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("000000", "bcrypt_123456")).thenReturn(false);

        BadCredentialsException ex = assertThrows(BadCredentialsException.class, () ->
                otpService.verifyOtp(token, "000000")
        );

        assertTrue(ex.getMessage().contains("Maximum verification attempts exceeded. Your session is locked."));
        verify(loginOtpRepository, times(1)).lockSession(token);
    }

    @Test
    @DisplayName("Step 2: verifyOtp rejects expired session")
    void testVerifyOtp_Expired() {
        String token = "expired-token";
        LoginOtp existing = new LoginOtp();
        existing.setPreAuthToken(token);
        existing.setExpiresAt(LocalDateTime.now().minusMinutes(1)); // Expired

        when(loginOtpRepository.findByPreAuthToken(token)).thenReturn(Optional.of(existing));

        BadCredentialsException ex = assertThrows(BadCredentialsException.class, () ->
                otpService.verifyOtp(token, "123456")
        );

        assertTrue(ex.getMessage().contains("expired"));
    }

    @Test
    @DisplayName("Step 2: verifyOtp rejects already used code (prevents replay attacks)")
    void testVerifyOtp_AlreadyUsed() {
        String token = "used-token";
        LoginOtp existing = new LoginOtp();
        existing.setPreAuthToken(token);
        existing.setUsed(true);
        existing.setExpiresAt(LocalDateTime.now().plusMinutes(3));

        when(loginOtpRepository.findByPreAuthToken(token)).thenReturn(Optional.of(existing));

        BadCredentialsException ex = assertThrows(BadCredentialsException.class, () ->
                otpService.verifyOtp(token, "123456")
        );

        assertTrue(ex.getMessage().contains("already been used"));
    }

    @Test
    @DisplayName("Resend OTP: Enforces 60-second cooldown period")
    void testResendOtp_CooldownEnforced() {
        String token = "cooldown-token";
        LoginOtp existing = new LoginOtp();
        existing.setPreAuthToken(token);
        existing.setLastResendAt(LocalDateTime.now().minusSeconds(20)); // Only 20s ago!
        existing.setResendCount(1);
        existing.setUsed(false);
        existing.setLocked(false);

        when(loginOtpRepository.findByPreAuthToken(token)).thenReturn(Optional.of(existing));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                otpService.resendOtp(token)
        );

        assertTrue(ex.getMessage().contains("Please wait"));
        verify(loginOtpRepository, never()).updateForResend(anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("Resend OTP: Generates new OTP and updates session when cooldown has elapsed")
    void testResendOtp_SuccessAfterCooldown() {
        String token = "resend-token";
        LoginOtp existing = new LoginOtp();
        existing.setPreAuthToken(token);
        existing.setEmail("admin@mmcoe.com");
        existing.setRole("ADMIN");
        existing.setLastResendAt(LocalDateTime.now().minusSeconds(65)); // 65s ago
        existing.setResendCount(1);
        existing.setUsed(false);
        existing.setLocked(false);

        when(loginOtpRepository.findByPreAuthToken(token)).thenReturn(Optional.of(existing));

        PreAuthResponse response = otpService.resendOtp(token);

        assertNotNull(response);
        assertEquals("ad***n@mmcoe.com", response.getMaskedEmail());
        verify(loginOtpRepository, times(1)).updateForResend(eq(token), anyString(), any(), any());
        verify(emailService, times(1)).sendOtpEmail(eq("admin@mmcoe.com"), matches("^\\d{6}$"), eq("ADMIN"), eq(5));
    }
}
