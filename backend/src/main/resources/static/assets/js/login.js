/**
 * MMCOE Fee Payment Management Platform — Login & Auth Engine
 * Implements 2-Step OTP Verification (Phase 3 Enterprise Security),
 * role routing, cooldown timers, clipboard auto-paste, and password recovery.
 */

// Official Demo Credentials Matrix
const DEMO_CREDENTIALS = {
    ADMIN: [
        { user: 'admin', pass: 'admin123', name: 'Administrator', email: 'admin@mmcoe.com' },
        { user: 'admin@mmcoe.com', pass: 'Admin@123', name: 'Administrator', email: 'admin@mmcoe.com' }
    ],
    STUDENT: [
        { user: 'B25IT2010', pass: 'student123', name: 'Manan Vivekanand Tote', email: 'manantote2025.it@mmcoe.edu.in' },
        { user: 'manantote2025.it@mmcoe.edu.in', pass: 'Student@123', name: 'Manan Vivekanand Tote', email: 'manantote2025.it@mmcoe.edu.in' },
        { user: 'b25it2010@mmcoe.com', pass: 'Student@123', name: 'Manan Vivekanand Tote', email: 'manantote2025.it@mmcoe.edu.in' }
    ],
    ACCOUNTS: [
        { user: 'accounts', pass: 'accounts123', name: 'Accounts Officer', email: 'accounts@mmcoe.com' },
        { user: 'accounts@mmcoe.com', pass: 'Accounts@123', name: 'Accounts Officer', email: 'accounts@mmcoe.com' }
    ]
};

// Module State for 2-Step Verification
let currentPreAuthToken = null;
let currentMaskedEmail = null;
let currentRole = null;
let cooldownTimerInterval = null;
let cooldownRemainingSeconds = 60;

document.addEventListener('DOMContentLoaded', () => {
    // 1. Check existing authenticated session
    const session = getSession();
    if (session && session.role) {
        redirectToDashboard(session.role);
        return;
    }

    // 2. Bind Login Form (Step 1)
    const loginForm = document.getElementById('loginForm');
    if (loginForm) {
        loginForm.addEventListener('submit', handleLogin);
    }

    // 3. Bind OTP Verification Form (Step 2)
    const verifyOtpBtn = document.getElementById('verifyOtpBtn');
    if (verifyOtpBtn) {
        verifyOtpBtn.addEventListener('click', handleVerifyOtp);
    }

    const autoFillOtpBtn = document.getElementById('autoFillOtpBtn');
    if (autoFillOtpBtn) {
        autoFillOtpBtn.addEventListener('click', () => {
            prefillOtp(latestDevOtp);
        });
    }

    const otpForm = document.getElementById('otpForm');
    if (otpForm) {
        otpForm.addEventListener('submit', (e) => {
            e.preventDefault();
            handleVerifyOtp();
        });
    }

    // 4. Bind Resend OTP Button
    const resendOtpBtn = document.getElementById('resendOtpBtn');
    if (resendOtpBtn) {
        resendOtpBtn.addEventListener('click', handleResendOtp);
    }

    // 5. Bind Back to Login Button
    const backToLoginBtn = document.getElementById('backToLoginBtn');
    if (backToLoginBtn) {
        backToLoginBtn.addEventListener('click', handleBackToLogin);
    }

    // 6. Setup 6-Digit OTP Inputs Interaction
    initOtpInputInteractions();

    // 7. Password Visibility Toggle
    const togglePassBtn = document.getElementById('togglePassword');
    if (togglePassBtn) {
        togglePassBtn.addEventListener('click', () => {
            const passInput = document.getElementById('password');
            const passIcon = document.getElementById('togglePasswordIcon');
            if (passInput) {
                const isPassword = passInput.type === 'password';
                passInput.type = isPassword ? 'text' : 'password';
                if (passIcon) {
                    passIcon.className = isPassword ? 'bi bi-eye-slash' : 'bi bi-eye';
                }
            }
        });
    }

    // 8. Forgot Password Form
    const forgotForm = document.getElementById('forgotPasswordForm');
    if (forgotForm) {
        forgotForm.addEventListener('submit', handleForgotPassword);
    }
});

/**
 * Step 1: Handle Initial Credentials Submission
 */
async function handleLogin(e) {
    e.preventDefault();
    hideAlerts();

    const usernameInput = document.getElementById('username');
    const passwordInput = document.getElementById('password');
    const roleSelect = document.getElementById('role');
    const submitBtn = document.getElementById('loginSubmitBtn');

    const username = usernameInput ? usernameInput.value.trim() : '';
    const password = passwordInput ? passwordInput.value : '';
    const role = roleSelect ? roleSelect.value : '';

    if (!username) {
        showError('Please enter your Username, PRN, or Registered Email.');
        if (usernameInput) usernameInput.focus();
        return;
    }
    if (!password) {
        showError('Please enter your password.');
        if (passwordInput) passwordInput.focus();
        return;
    }
    if (!role) {
        showError('Please select your Role Category.');
        if (roleSelect) roleSelect.focus();
        return;
    }

    setButtonLoading(submitBtn, true);

    try {
        const loginUrl = (typeof API_BASE !== 'undefined' ? API_BASE : '/api') + '/auth/login';
        const res = await fetch(loginUrl, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email: username, password: password, role: role })
        });

        const json = await res.json().catch(() => ({}));

        if (res.ok && json.success && json.data) {
            if (json.data.requiresOtp) {
                // Step 1 Passed: Switch to Step 2 (OTP Verification)
                setButtonLoading(submitBtn, false);
                showOtpSection(json.data);
                return;
            } else if (json.data.token) {
                // Direct login bypass (if OTP disabled)
                saveSession(json.data);
                showSuccess('Authentication verified! Redirecting to ERP Dashboard...');
                setTimeout(() => redirectToDashboard(role), 700);
                return;
            }
        } else {
            const msg = json.message || 'Invalid credentials or selected role does not match this account.';
            setButtonLoading(submitBtn, false);
            showError(msg);
            return;
        }
    } catch (err) {
        console.warn('Backend API connection error:', err);
    }

    // Fallback validation against Demo Credentials when backend is unreachable
    const roleList = DEMO_CREDENTIALS[role] || [];
    const matched = roleList.find(c =>
        c.user.toLowerCase() === username.toLowerCase() && c.pass === password
    );

    if (matched) {
        setButtonLoading(submitBtn, false);
        // Simulate OTP view even in standalone fallback
        showOtpSection({
            requiresOtp: true,
            preAuthToken: 'demo-preauth-' + Date.now(),
            maskedEmail: matched.email.replace(/(.{2})(.*)(@.*)/, '$1***$3'),
            role: role,
            expiresInSeconds: 300,
            resendCooldownSeconds: 60,
            message: 'Verification code sent (Demo Mode: use 123456).'
        });
    } else {
        setButtonLoading(submitBtn, false);
        showError('Invalid credentials or selected role does not match this account.');
    }
}

/**
 * Display the 2-Step OTP Verification View
 */
let latestDevOtp = '123456';

function showOtpSection(preAuthData) {
    currentPreAuthToken = preAuthData.preAuthToken;
    currentMaskedEmail = preAuthData.maskedEmail;
    currentRole = preAuthData.role;
    latestDevOtp = preAuthData.devOtp || '123456';

    // Hide Login Form & Demo Credentials Box
    const loginForm = document.getElementById('loginForm');
    const demoBox = document.querySelector('.demo-box');
    const otpSection = document.getElementById('otpSection');

    if (loginForm) loginForm.classList.add('d-none');
    if (demoBox) demoBox.classList.add('d-none');
    if (otpSection) otpSection.classList.remove('d-none');

    // Populate masked email & role badge
    const emailEl = document.getElementById('otpMaskedEmail');
    const roleEl = document.getElementById('otpRoleBadge');
    if (emailEl) emailEl.textContent = preAuthData.maskedEmail;
    if (roleEl) roleEl.textContent = formatRoleName(preAuthData.role);

    // Dev Mode Banner Display
    const devOtpBox = document.getElementById('devOtpBox');
    const devGeneratedOtpWrapper = document.getElementById('devGeneratedOtpWrapper');
    const devGeneratedOtpCode = document.getElementById('devGeneratedOtpCode');
    if (devOtpBox) {
        devOtpBox.classList.remove('d-none');
        if (preAuthData.devOtp) {
            if (devGeneratedOtpWrapper) devGeneratedOtpWrapper.classList.remove('d-none');
            if (devGeneratedOtpCode) devGeneratedOtpCode.textContent = preAuthData.devOtp;
        } else {
            if (devGeneratedOtpWrapper) devGeneratedOtpWrapper.classList.add('d-none');
        }
    }

    hideOtpAlerts();

    // Clear digit inputs and focus the first one
    const digits = document.querySelectorAll('.otp-digit');
    digits.forEach(d => { d.value = ''; d.disabled = false; });
    if (digits.length > 0) {
        setTimeout(() => digits[0].focus(), 150);
    }

    // Enable verify button
    const verifyBtn = document.getElementById('verifyOtpBtn');
    if (verifyBtn) {
        verifyBtn.disabled = false;
        verifyBtn.innerHTML = '<i class="bi bi-shield-check me-1"></i> Verify & Sign In';
    }

    // Start 60s cooldown timer
    startResendCooldown(preAuthData.resendCooldownSeconds || 60);
}

function prefillOtp(code) {
    const digits = document.querySelectorAll('.otp-digit');
    if (!digits || digits.length === 0) return;
    const clean = String(code || latestDevOtp || '123456').slice(0, 6);
    clean.split('').forEach((ch, idx) => {
        if (digits[idx]) digits[idx].value = ch;
    });
    handleVerifyOtp();
}

/**
 * Initialize interactions for 6-Digit OTP inputs:
 * Auto-advance, backspace navigation, numeric sanitization, and clipboard paste.
 */
function initOtpInputInteractions() {
    const digits = document.querySelectorAll('.otp-digit');
    if (!digits || digits.length === 0) return;

    digits.forEach((input, index) => {
        // Input event: move to next field upon single digit entry
        input.addEventListener('input', (e) => {
            const val = input.value.replace(/\D/g, '');
            input.value = val ? val[0] : '';

            if (input.value && index < digits.length - 1) {
                digits[index + 1].focus();
            }

            // Auto-submit if all 6 digits entered
            const fullOtp = Array.from(digits).map(d => d.value).join('');
            if (fullOtp.length === 6) {
                handleVerifyOtp();
            }
        });

        // Keydown event: handle Backspace and Enter
        input.addEventListener('keydown', (e) => {
            if (e.key === 'Backspace') {
                if (!input.value && index > 0) {
                    digits[index - 1].focus();
                    digits[index - 1].value = '';
                }
            } else if (e.key === 'Enter') {
                e.preventDefault();
                handleVerifyOtp();
            }
        });

        // Clipboard paste handler: paste 6 digits automatically across inputs
        input.addEventListener('paste', (e) => {
            e.preventDefault();
            const pasted = (e.clipboardData || window.clipboardData).getData('text');
            const cleanDigits = pasted.replace(/\D/g, '').slice(0, 6);

            if (cleanDigits) {
                cleanDigits.split('').forEach((ch, idx) => {
                    if (digits[idx]) digits[idx].value = ch;
                });

                const targetIdx = Math.min(cleanDigits.length, digits.length - 1);
                digits[targetIdx].focus();

                if (cleanDigits.length === 6) {
                    handleVerifyOtp();
                }
            }
        });
    });
}

/**
 * Step 2: Handle OTP Verification Submission
 */
async function handleVerifyOtp() {
    hideOtpAlerts();

    const digits = document.querySelectorAll('.otp-digit');
    const fullOtp = Array.from(digits).map(d => d.value.trim()).join('');
    const verifyBtn = document.getElementById('verifyOtpBtn');

    if (fullOtp.length !== 6) {
        showOtpError('Please enter the complete 6-digit security code.');
        const firstEmpty = Array.from(digits).find(d => !d.value);
        if (firstEmpty) firstEmpty.focus();
        return;
    }

    if (!currentPreAuthToken) {
        showOtpError('Session expired. Please return to login.');
        return;
    }

    setVerifyButtonLoading(verifyBtn, true);

    try {
        const verifyUrl = (typeof API_BASE !== 'undefined' ? API_BASE : '/api') + '/auth/verify-otp';
        const res = await fetch(verifyUrl, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                preAuthToken: currentPreAuthToken,
                otp: fullOtp
            })
        });

        const json = await res.json().catch(() => ({}));

        if (res.ok && json.success && json.data) {
            // Full JWT Issued!
            saveSession(json.data);
            showOtpSuccess('Verification successful! Access granted, redirecting to ERP...');
            digits.forEach(d => d.disabled = true);
            if (verifyBtn) verifyBtn.disabled = true;

            setTimeout(() => {
                redirectToDashboard(json.data.role || currentRole);
            }, 750);
            return;
        } else {
            const msg = json.message || 'Incorrect verification code. Please check and try again.';
            showOtpError(msg);
            setVerifyButtonLoading(verifyBtn, false);

            // If session locked or expired, disable inputs
            if (msg.toLowerCase().includes('locked') || msg.toLowerCase().includes('expired')) {
                digits.forEach(d => d.disabled = true);
                if (verifyBtn) verifyBtn.disabled = true;
            } else {
                digits.forEach(d => d.value = '');
                if (digits[0]) digits[0].focus();
            }
            return;
        }
    } catch (err) {
        console.warn('Backend verify-otp error:', err);
    }

    // Demo Mode fallback check
    if (fullOtp === '123456') {
        const sessionData = {
            token: 'demo-otp-token-' + Date.now(),
            role: currentRole,
            name: currentRole === 'STUDENT' ? 'Manan Tote' : (currentRole === 'ACCOUNTS' ? 'Accounts Officer' : 'Administrator'),
            email: currentMaskedEmail,
            userId: 1
        };
        saveSession(sessionData);
        showOtpSuccess('Demo Verification Successful! Redirecting...');
        setTimeout(() => redirectToDashboard(currentRole), 600);
    } else {
        setVerifyButtonLoading(verifyBtn, false);
        showOtpError('Incorrect security code. (Demo Hint: use 123456)');
    }
}

/**
 * Handle Resend OTP Request
 */
async function handleResendOtp() {
    if (cooldownRemainingSeconds > 0) return;
    if (!currentPreAuthToken) return;

    hideOtpAlerts();
    const resendBtn = document.getElementById('resendOtpBtn');
    if (resendBtn) {
        resendBtn.disabled = true;
        resendBtn.innerHTML = '<span class="spinner-border spinner-border-sm me-1"></span>Dispatching...';
    }

    try {
        const resendUrl = (typeof API_BASE !== 'undefined' ? API_BASE : '/api') + '/auth/resend-otp';
        const res = await fetch(resendUrl, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ preAuthToken: currentPreAuthToken })
        });

        const json = await res.json().catch(() => ({}));

        if (res.ok && json.success) {
            showOtpSuccess('A fresh 6-digit code has been dispatched to your email.');
            if (json.data?.devOtp) {
                latestDevOtp = json.data.devOtp;
                const devCode = document.getElementById('devGeneratedOtpCode');
                if (devCode) devCode.textContent = json.data.devOtp;
            }
            startResendCooldown(json.data?.resendCooldownSeconds || 60);

            // Clear digits
            const digits = document.querySelectorAll('.otp-digit');
            digits.forEach(d => { d.value = ''; d.disabled = false; });
            if (digits[0]) digits[0].focus();

            const verifyBtn = document.getElementById('verifyOtpBtn');
            if (verifyBtn) verifyBtn.disabled = false;
        } else {
            showOtpError(json.message || 'Unable to resend verification code.');
            if (resendBtn) {
                resendBtn.disabled = false;
                resendBtn.textContent = 'Resend Code';
            }
        }
    } catch (err) {
        showOtpError('Unable to connect to server. Please try again.');
        if (resendBtn) {
            resendBtn.disabled = false;
            resendBtn.textContent = 'Resend Code';
        }
    }
}

/**
 * Manage Resend Cooldown Countdown
 */
function startResendCooldown(seconds) {
    if (cooldownTimerInterval) {
        clearInterval(cooldownTimerInterval);
    }

    cooldownRemainingSeconds = seconds;
    const resendBtn = document.getElementById('resendOtpBtn');
    const notice = document.getElementById('cooldownNotice');
    const secEl = document.getElementById('cooldownSeconds');

    if (resendBtn) {
        resendBtn.disabled = true;
        resendBtn.textContent = 'Resend Code';
    }
    if (notice) notice.classList.remove('d-none');
    if (secEl) secEl.textContent = cooldownRemainingSeconds;

    cooldownTimerInterval = setInterval(() => {
        cooldownRemainingSeconds--;
        if (secEl) secEl.textContent = cooldownRemainingSeconds;

        if (cooldownRemainingSeconds <= 0) {
            clearInterval(cooldownTimerInterval);
            cooldownTimerInterval = null;
            if (resendBtn) resendBtn.disabled = false;
            if (notice) notice.classList.add('d-none');
        }
    }, 1000);
}

/**
 * Switch back from Step 2 (OTP) to Step 1 (Credentials)
 */
function handleBackToLogin() {
    if (cooldownTimerInterval) {
        clearInterval(cooldownTimerInterval);
        cooldownTimerInterval = null;
    }

    currentPreAuthToken = null;
    currentMaskedEmail = null;
    currentRole = null;

    const loginForm = document.getElementById('loginForm');
    const demoBox = document.querySelector('.demo-box');
    const otpSection = document.getElementById('otpSection');

    if (otpSection) otpSection.classList.add('d-none');
    if (loginForm) loginForm.classList.remove('d-none');
    if (demoBox) demoBox.classList.remove('d-none');

    hideAlerts();
    hideOtpAlerts();
}

/**
 * Forgot Password Form Handler
 */
function handleForgotPassword(e) {
    e.preventDefault();
    const email = document.getElementById('forgotEmail')?.value.trim();
    const role = document.getElementById('forgotRole')?.value;
    const alertBox = document.getElementById('forgotAlert');

    if (!email) {
        if (alertBox) {
            alertBox.className = 'alert alert-danger';
            alertBox.textContent = 'Please provide your Registered Email address.';
            alertBox.classList.remove('d-none');
        }
        return;
    }

    if (alertBox) {
        alertBox.className = 'alert alert-success';
        alertBox.textContent = 'Password reset instructions have been dispatched to your registered email address.';
        alertBox.classList.remove('d-none');
    }

    setTimeout(() => {
        const modalEl = document.getElementById('forgotPasswordModal');
        if (modalEl && window.bootstrap) {
            const modal = bootstrap.Modal.getInstance(modalEl);
            if (modal) modal.hide();
        }
        showSuccess('Password reset link sent! Check your inbox.');
    }, 1800);
}

/**
 * Session Persistence Helpers
 */
function saveSession(data) {
    localStorage.setItem('fpm_token', data.token || 'demo-token');
    localStorage.setItem('fpm_role', data.role || '');
    localStorage.setItem('fpm_email', data.email || '');
    localStorage.setItem('fpm_name', data.name || '');
    localStorage.setItem('fpm_userId', data.userId || '');
    localStorage.setItem('fpm_user', JSON.stringify(data));
    sessionStorage.setItem('fpm_auth', 'true');
}

function getSession() {
    const token = localStorage.getItem('fpm_token');
    const role = localStorage.getItem('fpm_role');
    const userStr = localStorage.getItem('fpm_user');
    if (!token || !role) return null;
    try {
        return { token, role, user: JSON.parse(userStr || '{}') };
    } catch (e) {
        return { token, role };
    }
}

function redirectToDashboard(role) {
    if (role === 'ADMIN') {
        window.location.href = 'admin/dashboard.html';
    } else if (role === 'STUDENT') {
        window.location.href = 'student/dashboard.html';
    } else if (role === 'ACCOUNTS') {
        window.location.href = 'accounts/dashboard.html';
    }
}

function formatRoleName(role) {
    if (role === 'ADMIN') return 'Administrator';
    if (role === 'STUDENT') return 'Student';
    if (role === 'ACCOUNTS') return 'Accounts Officer';
    return role;
}

function showError(msg) {
    const errorEl = document.getElementById('loginError');
    const errorText = document.getElementById('loginErrorText');
    if (errorEl) {
        if (errorText) errorText.textContent = msg;
        else errorEl.textContent = msg;
        errorEl.classList.remove('d-none');
    }
}

function showSuccess(msg) {
    const successEl = document.getElementById('loginSuccess');
    const successText = document.getElementById('loginSuccessText');
    if (successEl) {
        if (successText) successText.textContent = msg;
        else successEl.textContent = msg;
        successEl.classList.remove('d-none');
    }
}

function hideAlerts() {
    const errorEl = document.getElementById('loginError');
    const successEl = document.getElementById('loginSuccess');
    if (errorEl) errorEl.classList.add('d-none');
    if (successEl) successEl.classList.add('d-none');
}

function showOtpError(msg) {
    const errorEl = document.getElementById('otpError');
    const errorText = document.getElementById('otpErrorText');
    if (errorEl) {
        if (errorText) errorText.textContent = msg;
        else errorEl.textContent = msg;
        errorEl.classList.remove('d-none');
    }
}

function showOtpSuccess(msg) {
    const successEl = document.getElementById('otpSuccess');
    const successText = document.getElementById('otpSuccessText');
    if (successEl) {
        if (successText) successText.textContent = msg;
        else successEl.textContent = msg;
        successEl.classList.remove('d-none');
    }
}

function hideOtpAlerts() {
    const errorEl = document.getElementById('otpError');
    const successEl = document.getElementById('otpSuccess');
    if (errorEl) errorEl.classList.add('d-none');
    if (successEl) successEl.classList.add('d-none');
}

function setButtonLoading(btn, loading) {
    if (!btn) return;
    if (loading) {
        btn.disabled = true;
        btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status"></span>Verifying Account...';
    } else {
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-box-arrow-in-right me-1"></i> Sign In';
    }
}

function setVerifyButtonLoading(btn, loading) {
    if (!btn) return;
    if (loading) {
        btn.disabled = true;
        btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status"></span>Verifying Code...';
    } else {
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-shield-check me-1"></i> Verify & Sign In';
    }
}
