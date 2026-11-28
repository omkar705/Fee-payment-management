/**
 * MMCOE Fee Payment Management Platform — Login & Auth Engine
 * Handles email OTP login and password recovery.
 */
const AUTH_API = '/api/auth';
let activePreAuthToken = null;
let resendTimer = null;

document.addEventListener('DOMContentLoaded', () => {
    // 1. Check existing authenticated session
    const session = getSession();
    if (session && session.role) {
        redirectToDashboard(session.role);
        return;
    }

    // 2. Bind Login Form
    const loginForm = document.getElementById('loginForm');
    if (loginForm) {
        loginForm.addEventListener('submit', handleLogin);
    }
    document.getElementById('verifyOtpBtn')?.addEventListener('click', verifyLoginOtp);
    document.getElementById('resendOtpBtn')?.addEventListener('click', resendLoginOtp);
    document.getElementById('backToLoginBtn')?.addEventListener('click', () => {
        activePreAuthToken = null;
        document.getElementById('otpPanel')?.classList.add('d-none');
        loginForm?.classList.remove('d-none');
        hideAlerts();
    });

    // 3. Password Visibility Toggle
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

    // 4. Forgot Password Form
    const forgotForm = document.getElementById('forgotPasswordForm');
    if (forgotForm) {
        forgotForm.addEventListener('submit', handleForgotPassword);
    }
});

/**
 * Handle Login Form Submission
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

    // 1. Try Backend API first
    try {
        const res = await fetch(`${AUTH_API}/login`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email: username, password: password, role: role })
        });
        const json = await res.json();
        if (!res.ok || !json.success || !json.data?.preAuthToken) {
            throw new Error(json.message || 'Unable to start secure sign in.');
        }
        activePreAuthToken = json.data.preAuthToken;
        document.getElementById('otpEmail').textContent = json.data.maskedEmail;
        document.getElementById('otpPanel').classList.remove('d-none');
        document.getElementById('loginForm').classList.add('d-none');
        document.getElementById('otpCode').focus();
        startResendCountdown(json.data.resendCooldownSeconds || 60);
        showSuccess(json.message || 'Check your email for the verification code.');
        setButtonLoading(submitBtn, false);
    } catch (err) {
        showError(err.message || 'Unable to connect to the server. Please try again.');
        setButtonLoading(submitBtn, false);
    }
}

async function verifyLoginOtp() {
    hideAlerts();
    const otp = document.getElementById('otpCode').value.trim();
    const button = document.getElementById('verifyOtpBtn');
    if (!/^\d{6}$/.test(otp)) return showError('Enter the 6-digit code from your email.');
    button.disabled = true;
    try {
        const response = await fetch(`${AUTH_API}/verify-otp`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ preAuthToken: activePreAuthToken, otp })
        });
        const json = await response.json();
        if (!response.ok || !json.success || !json.data?.token) throw new Error(json.message || 'Code verification failed.');
        saveSession(json.data);
        showSuccess('Email verified. Signing you in...');
        setTimeout(() => redirectToDashboard(json.data.role), 500);
    } catch (err) {
        showError(err.message || 'Unable to verify the code.');
    } finally {
        button.disabled = false;
    }
}

async function resendLoginOtp() {
    const button = document.getElementById('resendOtpBtn');
    button.disabled = true;
    try {
        const response = await fetch(`${AUTH_API}/resend-otp`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ preAuthToken: activePreAuthToken })
        });
        const json = await response.json();
        if (!response.ok || !json.success) throw new Error(json.message || 'Could not resend code.');
        showSuccess(json.message);
        startResendCountdown(json.data?.resendCooldownSeconds || 60);
    } catch (err) {
        showError(err.message || 'Could not resend code.');
        button.disabled = false;
    }
}

function startResendCountdown(seconds) {
    const button = document.getElementById('resendOtpBtn');
    const label = document.getElementById('resendCountdown');
    if (resendTimer) clearInterval(resendTimer);
    let remaining = seconds;
    button.disabled = true;
    label.textContent = `(${remaining}s)`;
    resendTimer = setInterval(() => {
        remaining -= 1;
        label.textContent = remaining > 0 ? `(${remaining}s)` : '';
        if (remaining <= 0) {
            clearInterval(resendTimer);
            resendTimer = null;
            button.disabled = false;
        }
    }, 1000);
}

/**
 * Handle Forgot Password Form Submission
 */
async function handleForgotPassword(e) {
    e.preventDefault();
    const email = document.getElementById('forgotEmail')?.value.trim();
    const role = document.getElementById('forgotRole')?.value;
    const alertBox = document.getElementById('forgotAlert');
    const button = document.getElementById('forgotSubmitBtn');

    if (!email || !role) return showForgotAlert('Enter your registered email and select your account role.', 'danger');
    if (button) { button.disabled = true; button.textContent = 'Sending…'; }
    try {
        const response = await fetch(`${AUTH_API}/forgot-password`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email, role })
        });
        const json = await response.json();
        if (!response.ok || !json.success) throw new Error('Could not submit the request. Please try again.');
        showForgotAlert('If an account matches those details, a password reset link will arrive by email shortly. Check your inbox and spam folder.', 'success');
        if (button) button.textContent = 'Send Instructions';
    } catch (_) {
        showForgotAlert('Unable to connect to the password reset service. Please try again.', 'danger');
        if (button) button.textContent = 'Send Instructions';
    } finally {
        if (button) button.disabled = false;
    }
}

function showForgotAlert(message, type) {
    const alertBox = document.getElementById('forgotAlert');
    if (!alertBox) return;
    alertBox.className = `alert alert-${type} py-2 px-3 mb-3 small`;
    alertBox.textContent = message;
    alertBox.classList.remove('d-none');
}

/**
 * Session Persistence Helpers
 */
function saveSession(data) {
    if (!data.token) throw new Error('A verified server session is required.');
    localStorage.setItem('fpm_token', data.token);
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
    if (token && token.startsWith('demo-token')) {
        ['fpm_token', 'fpm_role', 'fpm_email', 'fpm_name', 'fpm_userId', 'fpm_user'].forEach(key => localStorage.removeItem(key));
        return null;
    }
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

function setButtonLoading(btn, loading) {
    if (!btn) return;
    if (loading) {
        btn.disabled = true;
        btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status"></span>Verifying Account...';
    } else {
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-arrow-right-circle-fill"></i><span>Secure Sign In</span>';
    }
}
