/* ==============================================================================
   SwasthyaCare Clinic — Dedicated Account Registration (OTP) Page Controller
   ============================================================================== */

(() => {
    'use strict';

    const $ = (id) => document.getElementById(id);

    document.addEventListener('DOMContentLoaded', () => {
        $('regDob').max = formatDateISO(new Date());
        $('sendOtpBtn').addEventListener('click', handleSendOtp);
        $('patientRegisterForm').addEventListener('submit', handlePatientRegister);
        checkExistingSession();
    });

    async function checkExistingSession() {
        try {
            const user = await apiJson('/api/auth/me');
            if (user && user.role === 'DOCTOR') {
                window.location.replace('/#doctor-dashboard');
            } else if (user && user.role === 'PATIENT') {
                window.location.replace('/');
            }
        } catch {
            // Stay on registration page for guests
        }
    }

    function showError(msg) {
        $('regSuccessBanner').classList.add('hidden');
        const el = $('regErrorBanner');
        el.textContent = msg;
        el.classList.remove('hidden');
    }

    function showSuccess(msg) {
        $('regErrorBanner').classList.add('hidden');
        const el = $('regSuccessBanner');
        el.textContent = msg;
        el.classList.remove('hidden');
    }

    function clearBanners() {
        $('regErrorBanner').classList.add('hidden');
        $('regSuccessBanner').classList.add('hidden');
    }

    async function handleSendOtp() {
        clearBanners();
        const phone = $('regPhone').value.trim();
        const email = $('regEmail').value.trim();
        const identifier = phone || email;
        if (!identifier) {
            showError('Please enter your mobile number or Gmail before requesting an OTP.');
            return;
        }
        const btn = $('sendOtpBtn');
        btn.disabled = true;
        btn.textContent = 'Sending…';
        try {
            const res = await apiJson('/api/auth/send-otp', {
                method: 'POST',
                body: JSON.stringify({ identifier, email, phone })
            });
            showSuccess(`Demo OTP sent: ${res.demoOtp} (valid for ${res.expiresInMinutes} mins — also logged in server console)`);
            $('regOtpInput').focus();
        } catch (err) {
            showError(err.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Send OTP';
        }
    }

    async function handlePatientRegister(e) {
        e.preventDefault();
        clearBanners();
        const btn = $('regSubmitBtn');
        btn.disabled = true;
        btn.textContent = 'Creating account…';
        try {
            const user = await apiJson('/api/auth/register-patient', {
                method: 'POST',
                body: JSON.stringify({
                    fullName: $('regFullName').value.trim(),
                    email: $('regEmail').value.trim(),
                    phone: $('regPhone').value.trim(),
                    dateOfBirth: $('regDob').value,
                    city: $('regCity').value.trim(),
                    password: $('regPassword').value,
                    otpCode: $('regOtpInput').value.trim()
                })
            });
            localStorage.setItem('clinic_user', JSON.stringify(user));
            showSuccess(`Welcome, ${user.name}! Your account is ready—redirecting to the clinic…`);
            setTimeout(() => { window.location.href = '/'; }, 500);
        } catch (err) {
            showError(err.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Verify & Create Account';
        }
    }

    async function apiJson(url, options = {}) {
        let res;
        try {
            res = await fetch(url, {
                credentials: 'same-origin',
                cache: 'no-store',
                headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
                ...options
            });
        } catch {
            const err = new Error('Unable to connect to the clinic server right now. Please try again.');
            err.status = 0;
            throw err;
        }
        const text = await res.text();
        let data = null;
        if (text) {
            try { data = JSON.parse(text); } catch { data = null; }
        }
        if (!res.ok) {
            const err = new Error((data && data.message) || `Request failed (${res.status})`);
            err.status = res.status;
            throw err;
        }
        return data;
    }

    function formatDateISO(date) {
        const y = date.getFullYear();
        const m = String(date.getMonth() + 1).padStart(2, '0');
        const d = String(date.getDate()).padStart(2, '0');
        return `${y}-${m}-${d}`;
    }
})();
