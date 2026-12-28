/* ==============================================================================
   SwasthyaCare Clinic — Dedicated Login Page Controller (Patient & Doctor)
   ============================================================================== */

(() => {
    'use strict';

    const $ = (id) => document.getElementById(id);
    const params = new URLSearchParams(window.location.search);
    const nextParam = params.get('next') || '';

    document.addEventListener('DOMContentLoaded', () => {
        // Redirect old ?mode=register links cleanly to the separate Create Account page
        if ((params.get('mode') || '').toLowerCase() === 'register') {
            window.location.replace('/register.html');
            return;
        }

        bindEvents();

        const requestedRole = (params.get('role') || 'PATIENT').toUpperCase();
        switchRole(requestedRole === 'DOCTOR' ? 'DOCTOR' : 'PATIENT');

        checkExistingSession();
    });

    function bindEvents() {
        $('authRolePatient').addEventListener('click', () => switchRole('PATIENT'));
        $('authRoleDoctor').addEventListener('click', () => switchRole('DOCTOR'));

        $('patientLoginForm').addEventListener('submit', handlePatientLogin);
        $('doctorLoginForm').addEventListener('submit', handleDoctorLogin);

        $('fillDemoPatientEmail').addEventListener('click', () => {
            $('patLoginIdentifier').value = 'rahul.verma@example.in';
            $('patLoginPassword').value = 'patient123';
            clearError();
        });
        $('fillDemoPatientPhone').addEventListener('click', () => {
            $('patLoginIdentifier').value = '9845011101';
            $('patLoginPassword').value = 'patient123';
            clearError();
        });
        $('fillDemoDoctorEmail').addEventListener('click', () => {
            $('docLoginIdentifier').value = 'rajesh.kulkarni@swasthyacare.in';
            $('docLoginPassword').value = 'doctor123';
            clearError();
        });
        $('fillDemoDoctorPhone').addEventListener('click', () => {
            $('docLoginIdentifier').value = '9820111201';
            $('docLoginPassword').value = 'doctor123';
            clearError();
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
        clearError();
        $('authRolePatient').classList.toggle('active', role === 'PATIENT');
        $('authRoleDoctor').classList.toggle('active', role === 'DOCTOR');
        $('patientLoginForm').classList.toggle('hidden', role !== 'PATIENT');
        $('doctorLoginForm').classList.toggle('hidden', role !== 'DOCTOR');
    }

    function showError(msg) {
        const el = $('authErrorBanner');
        el.textContent = msg;
        el.classList.remove('hidden');
    }

    function clearError() {
        $('authErrorBanner').classList.add('hidden');
    }

    async function handlePatientLogin(e) {
        e.preventDefault();
        clearError();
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
        clearError();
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
})();
