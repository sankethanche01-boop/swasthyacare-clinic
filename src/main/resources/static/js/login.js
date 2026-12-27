/* ==============================================================================
   SwasthyaCare Clinic — Dedicated Login & OTP Registration Page Controller
   ============================================================================== */

(() => {
    'use strict';

    const $ = (id) => document.getElementById(id);
    const params = new URLSearchParams(window.location.search);
    const nextParam = params.get('next') || '';

    document.addEventListener('DOMContentLoaded', () => {
        $('regDob').max = formatDateISO(new Date());
        bindEvents();

        const requestedRole = (params.get('role') || 'PATIENT').toUpperCase();
        const requestedMode = (params.get('mode') || 'login').toLowerCase();
        switchRole(requestedRole === 'DOCTOR' ? 'DOCTOR' : 'PATIENT');
        if (requestedRole !== 'DOCTOR') {
            switchPatientMode(requestedMode === 'register' ? 'register' : 'login');
        }

        // If already logged in, redirect straight to their workspace
        checkExistingSession();
    });

    function bindEvents() {
        $('authRolePatient').addEventListener('click', () => switchRole('PATIENT'));
        $('authRoleDoctor').addEventListener('click', () => switchRole('DOCTOR'));
        $('patientSubLogin').addEventListener('click', () => switchPatientMode('login'));
        $('patientSubRegister').addEventListener('click', () => switchPatientMode('register'));

        $('patientLoginForm').addEventListener('submit', handlePatientLogin);
        $('doctorLoginForm').addEventListener('submit', handleDoctorLogin);
        $('sendOtpBtn').addEventListener('click', handleSendOtp);
        $('patientRegisterForm').addEventListener('submit', handlePatientRegister);

        // Quick demo autofill buttons
        $('fillDemoPatientEmail').addEventListener('click', () => {
            $('patLoginIdentifier').value = 'rahul.verma@example.in';
            $('patLoginPassword').value = 'patient123';
            clearBanners();
        });
        $('fillDemoPatientPhone').addEventListener('click', () => {
            $('patLoginIdentifier').value = '9845011101';
            $('patLoginPassword').value = 'patient123';
            clearBanners();
        });
        $('fillDemoDoctorEmail').addEventListener('click', () => {
            $('docLoginIdentifier').value = 'rajesh.kulkarni@swasthyacare.in';
            $('docLoginPassword').value = 'doctor123';
            clearBanners();
        });
        $('fillDemoDoctorPhone').addEventListener('click', () => {
            $('docLoginIdentifier').value = '9820111201';
            $('docLoginPassword').value = 'doctor123';
            clearBanners();
        });
    }

    async function checkExistingSession() {
        try {
            const user = await apiJson('/api/auth/me');
            if (user && user.role === 'DOCTOR') {
                window.location.replace('/#doctor-dashboard');
            } else if (user && user.role === 'PATIENT') {
                window.location.replace(nextParam === 'appointments' ? '/#appointments' : '/');
            }
        } catch {
            // Stay on login page for guests
        }
    }

    function switchRole(role) {
        clearBanners();
        $('authRolePatient').classList.toggle('active', role === 'PATIENT');
        $('authRoleDoctor').classList.toggle('active', role === 'DOCTOR');
        $('authPatientPanel').classList.toggle('hidden', role !== 'PATIENT');
        $('authDoctorPanel').classList.toggle('hidden', role !== 'DOCTOR');
    }

    function switchPatientMode(mode) {
        clearBanners();
        $('patientSubLogin').classList.toggle('active', mode === 'login');
        $('patientSubRegister').classList.toggle('active', mode === 'register');
        $('patientLoginForm').classList.toggle('hidden', mode !== 'login');
        $('patientRegisterForm').classList.toggle('hidden', mode !== 'register');
    }

    function showError(msg) {
        $('authOtpBanner').classList.add('hidden');
        const el = $('authErrorBanner');
        el.textContent = msg;
        el.classList.remove('hidden');
    }

    function showSuccess(msg) {
        $('authErrorBanner').classList.add('hidden');
        const el = $('authOtpBanner');
        el.textContent = msg;
        el.classList.remove('hidden');
    }

    function clearBanners() {
        $('authErrorBanner').classList.add('hidden');
        $('authOtpBanner').classList.add('hidden');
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
        btn.textContent = 'Verifying…';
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
            showSuccess(`Welcome, ${user.name}! Redirecting to SwasthyaCare…`);
            setTimeout(() => { window.location.href = '/'; }, 500);
        } catch (err) {
            showError(err.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Verify & Register';
        }
    }

    async function handlePatientLogin(e) {
        e.preventDefault();
        clearBanners();
        const btn = $('patLoginSubmitBtn');
        btn.disabled = true;
        btn.textContent = 'Signing in…';
        try {
            const user = await apiJson('/api/auth/login/patient', {
                method: 'POST',
                body: JSON.stringify({
                    identifier: $('patLoginIdentifier').value.trim(),
                    password: $('patLoginPassword').value
                })
            });
            localStorage.setItem('clinic_user', JSON.stringify(user));
            window.location.href = nextParam === 'appointments' ? '/#appointments' : '/';
        } catch (err) {
            showError(err.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Sign In as Patient';
        }
    }

    async function handleDoctorLogin(e) {
        e.preventDefault();
        clearBanners();
        const btn = $('docLoginSubmitBtn');
        btn.disabled = true;
        btn.textContent = 'Signing in…';
        try {
            const user = await apiJson('/api/auth/login/doctor', {
                method: 'POST',
                body: JSON.stringify({
                    identifier: $('docLoginIdentifier').value.trim(),
                    password: $('docLoginPassword').value
                })
            });
            localStorage.setItem('clinic_user', JSON.stringify(user));
            window.location.href = '/#doctor-dashboard';
        } catch (err) {
            showError(err.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Sign In to Doctor Dashboard';
        }
    }

    async function apiJson(url, options = {}) {
        let res;
        try {
            res = await fetch(url, {
                credentials: 'same-origin',
                headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
                ...options
            });
        } catch {
            const err = new Error('Unable to connect to the clinic server right now. Please confirm http://localhost:8080 is running and try again.');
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
