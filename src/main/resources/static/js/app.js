/* ==============================================================================
   SwasthyaCare Multi-Doctor Clinic — Full SPA (Auth + OTP + Multi-Booking +
   Doctor Dashboard + Prescription Upload/Viewer + Payment Gateway)
   ============================================================================== */

(() => {
    'use strict';

    const DEFAULT_AVATAR = '/images/avatars/default-doctor.svg';

    const state = {
        currentUser: null,        // { id, name, email, phone, role, specialtyName, roomNumber }
        specialties: [],
        doctors: [],
        medicines: [],
        selectedSpecialtyId: '',
        searchQuery: '',
        activeDoctor: null,
        selectedDate: '',
        selectedSlot: null,
        loadedSlots: [],
        activeShift: 'all',
        pendingBooking: null,
        selectedPayMethod: 'UPI',
        lastPatientEmail: '',
        patientAppointments: [],
        doctorAppointments: [],
        notifications: []
    };

    const $ = (id) => document.getElementById(id);

    document.addEventListener('DOMContentLoaded', async () => {
        if ($('gateRegDob')) $('gateRegDob').max = formatDateISO(new Date());
        bindEvents();
        bindGateEvents();
        renderSimulatedQr();

        // Check existing session: logged-in users go straight to Home/Doctor Dashboard;
        // new visitors start at Screen 1: Create Account -> Screen 2: Login -> Screen 3: Home!
        await restoreSession();
        if (isDoctor()) {
            showScreen('home');
            switchView('doctorDashboard');
            loadSpecialties();
            loadDoctors();
            loadNotifications();
        } else if (isPatient()) {
            showScreen('home');
            switchView(window.location.hash === '#appointments' ? 'appointments' : 'doctors');
            loadSpecialties();
            loadDoctors();
            loadNotifications();
        } else {
            showScreen('register');
        }
        setInterval(() => {
            if (state.currentUser) loadNotifications();
        }, 60000);
    });

    // ==================== SINGLE-URL SCREEN SWITCHER ====================
    // Screens: 'register' (Step 1) -> 'login' (Step 2) -> 'home' (Step 3)
    function showScreen(screenName) {
        $('screenRegister').classList.toggle('hidden', screenName !== 'register');
        $('screenLogin').classList.toggle('hidden', screenName !== 'login');
        $('screenHome').classList.toggle('hidden', screenName !== 'home');
        window.scrollTo({ top: 0, behavior: 'auto' });
    }

    function bindGateEvents() {
        $('goToLoginFromRegTopBtn').addEventListener('click', () => {
            switchGateRole('PATIENT');
            clearGateBanners();
            showScreen('login');
        });
        $('goToLoginFromRegBtn').addEventListener('click', () => {
            switchGateRole('PATIENT');
            clearGateBanners();
            showScreen('login');
        });
        $('goToDoctorLoginFromRegBtn').addEventListener('click', () => {
            switchGateRole('DOCTOR');
            clearGateBanners();
            showScreen('login');
        });
        $('goToRegFromLoginTopBtn').addEventListener('click', () => {
            clearGateBanners();
            showScreen('register');
        });
        $('goToRegFromLoginBtn').addEventListener('click', () => {
            clearGateBanners();
            showScreen('register');
        });

        $('openLoginBtn').addEventListener('click', () => {
            switchGateRole('PATIENT');
            clearGateBanners();
            showScreen('login');
        });
        $('openRegisterBtn').addEventListener('click', () => {
            clearGateBanners();
            showScreen('register');
        });

        $('gateRolePatient').addEventListener('click', () => switchGateRole('PATIENT'));
        $('gateRoleDoctor').addEventListener('click', () => switchGateRole('DOCTOR'));

        $('gateSendOtpBtn').addEventListener('click', handleGateSendOtp);
        $('gateRegisterForm').addEventListener('submit', handleGateRegister);
        $('gatePatientLoginForm').addEventListener('submit', handleGatePatientLogin);
        $('gateDoctorLoginForm').addEventListener('submit', handleGateDoctorLogin);

        $('gateFillPatEmail').addEventListener('click', () => {
            $('gatePatIdentifier').value = 'rahul.verma@example.in';
            $('gatePatPassword').value = 'patient123';
            clearGateBanners();
        });
        $('gateFillPatPhone').addEventListener('click', () => {
            $('gatePatIdentifier').value = '9845011101';
            $('gatePatPassword').value = 'patient123';
            clearGateBanners();
        });
        $('gateFillDocEmail').addEventListener('click', () => {
            $('gateDocIdentifier').value = 'rajesh.kulkarni@swasthyacare.in';
            $('gateDocPassword').value = 'doctor123';
            clearGateBanners();
        });
        $('gateFillDocPhone').addEventListener('click', () => {
            $('gateDocIdentifier').value = '9820111201';
            $('gateDocPassword').value = 'doctor123';
            clearGateBanners();
        });
    }

    function switchGateRole(role) {
        clearGateBanners();
        $('gateRolePatient').classList.toggle('active', role === 'PATIENT');
        $('gateRoleDoctor').classList.toggle('active', role === 'DOCTOR');
        $('gatePatientLoginForm').classList.toggle('hidden', role !== 'PATIENT');
        $('gateDoctorLoginForm').classList.toggle('hidden', role !== 'DOCTOR');
    }

    function clearGateBanners() {
        ['gateRegError', 'gateRegSuccess', 'gateLoginError', 'gateLoginInfo'].forEach((id) => {
            const el = $(id);
            if (el) el.classList.add('hidden');
        });
    }

    function showGateMsg(id, msg) {
        const el = $(id);
        if (!el) return;
        el.textContent = msg;
        el.classList.remove('hidden');
    }

    async function handleGateSendOtp() {
        clearGateBanners();
        const phone = $('gateRegPhone').value.trim();
        const email = $('gateRegEmail').value.trim();
        const identifier = phone || email;
        if (!identifier) {
            showGateMsg('gateRegError', 'Please enter your mobile number or Gmail before requesting an OTP.');
            return;
        }
        const btn = $('gateSendOtpBtn');
        btn.disabled = true;
        btn.textContent = 'Sending…';
        try {
            const res = await apiJson('/api/auth/send-otp', {
                method: 'POST',
                body: JSON.stringify({ identifier, email, phone })
            });
            showGateMsg('gateRegSuccess', `Demo OTP sent: ${res.demoOtp} (valid for ${res.expiresInMinutes} mins — also logged in server console)`);
            $('gateRegOtp').focus();
        } catch (err) {
            showGateMsg('gateRegError', err.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Send OTP';
        }
    }

    async function handleGateRegister(e) {
        e.preventDefault();
        clearGateBanners();
        const btn = $('gateRegSubmitBtn');
        btn.disabled = true;
        btn.textContent = 'Creating account…';
        try {
            const user = await apiJson('/api/auth/register-patient', {
                method: 'POST',
                body: JSON.stringify({
                    fullName: $('gateRegFullName').value.trim(),
                    email: $('gateRegEmail').value.trim(),
                    phone: $('gateRegPhone').value.trim(),
                    dateOfBirth: $('gateRegDob').value,
                    city: $('gateRegCity').value.trim(),
                    password: $('gateRegPassword').value,
                    otpCode: $('gateRegOtp').value.trim()
                })
            });

            // Explicit Create Account -> Login -> Home flow:
            // end the auto-created session so user signs in cleanly on Screen 2
            try { await apiJson('/api/auth/logout', { method: 'POST' }); } catch { /* ignore */ }
            applyUserSession(null);

            const prefillEmail = user.email || $('gateRegEmail').value.trim();
            $('gateRegisterForm').reset();
            switchGateRole('PATIENT');
            $('gatePatIdentifier').value = prefillEmail;
            $('gatePatPassword').value = '';
            showGateMsg('gateLoginInfo', `Account created for ${user.name}! Now please sign in below to open the clinic home page.`);
            showScreen('login');
            $('gatePatPassword').focus();
        } catch (err) {
            showGateMsg('gateRegError', err.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Verify & Continue to Login →';
        }
    }

    async function handleGatePatientLogin(e) {
        e.preventDefault();
        clearGateBanners();
        const btn = $('gatePatLoginBtn');
        btn.disabled = true;
        btn.textContent = 'Signing in…';
        try {
            const user = await apiJson('/api/auth/login/patient', {
                method: 'POST',
                body: JSON.stringify({
                    identifier: $('gatePatIdentifier').value.trim(),
                    password: $('gatePatPassword').value
                })
            });
            applyUserSession(user);
            showScreen('home');
            switchView('doctors');
            loadSpecialties();
            loadDoctors();
            loadNotifications();
            showToast(`Welcome, ${user.name}!`);
        } catch (err) {
            showGateMsg('gateLoginError', err.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Sign In & Open Home →';
        }
    }

    async function handleGateDoctorLogin(e) {
        e.preventDefault();
        clearGateBanners();
        const btn = $('gateDocLoginBtn');
        btn.disabled = true;
        btn.textContent = 'Signing in…';
        try {
            const user = await apiJson('/api/auth/login/doctor', {
                method: 'POST',
                body: JSON.stringify({
                    identifier: $('gateDocIdentifier').value.trim(),
                    password: $('gateDocPassword').value
                })
            });
            applyUserSession(user);
            showScreen('home');
            switchView('doctorDashboard');
            loadSpecialties();
            loadDoctors();
            loadNotifications();
            showToast(`Welcome, ${user.name}!`);
        } catch (err) {
            showGateMsg('gateLoginError', err.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Sign In to Doctor Dashboard →';
        }
    }

    // ==================== EVENT BINDING ====================
    function bindEvents() {
        $('brandHomeLink').addEventListener('click', (e) => {
            e.preventDefault();
            switchView('doctors');
        });
        document.querySelectorAll('.nav-tab').forEach((btn) => {
            btn.addEventListener('click', () => switchView(btn.dataset.view));
        });

        // Auth logout (login & register live on dedicated /login.html page)
        $('logoutBtn').addEventListener('click', handleLogout);

        // Search debounce
        let searchTimer;
        $('doctorSearchInput').addEventListener('input', (e) => {
            clearTimeout(searchTimer);
            searchTimer = setTimeout(() => {
                state.searchQuery = e.target.value.trim();
                loadDoctors();
            }, 220);
        });

        // Notifications
        $('notificationBellBtn').addEventListener('click', (e) => {
            e.stopPropagation();
            const popover = $('notifPopover');
            const opening = popover.classList.contains('hidden');
            popover.classList.toggle('hidden');
            $('notificationBellBtn').setAttribute('aria-expanded', String(opening));
            if (opening) loadNotifications();
        });
        $('notifRefreshBtn').addEventListener('click', (e) => {
            e.stopPropagation();
            loadNotifications();
        });
        $('goToMyApptsFromBell').addEventListener('click', () => {
            $('notifPopover').classList.add('hidden');
            switchView('appointments');
        });
        document.addEventListener('click', (e) => {
            const popover = $('notifPopover');
            if (!popover.classList.contains('hidden')
                && !popover.contains(e.target)
                && !$('notificationBellBtn').contains(e.target)) {
                popover.classList.add('hidden');
                $('notificationBellBtn').setAttribute('aria-expanded', 'false');
            }
        });

        // Slot Picker
        $('closeSlotModalBtn').addEventListener('click', closeSlotModal);
        $('slotModalBackdrop').addEventListener('click', (e) => {
            if (e.target === $('slotModalBackdrop')) closeSlotModal();
        });
        $('slotDateInput').addEventListener('change', (e) => {
            state.selectedDate = e.target.value;
            state.selectedSlot = null;
            updateSelectedSlotSummary();
            if (state.activeDoctor && state.selectedDate) {
                loadDoctorSlots(state.activeDoctor.doctorId, state.selectedDate);
            }
        });
        document.querySelectorAll('.quick-dates .pill').forEach((btn) => {
            btn.addEventListener('click', () => {
                const offset = Number(btn.dataset.dayOffset || 0);
                const dateStr = formatDateISO(addDays(new Date(), offset));
                $('slotDateInput').value = dateStr;
                state.selectedDate = dateStr;
                state.selectedSlot = null;
                updateSelectedSlotSummary();
                if (state.activeDoctor) loadDoctorSlots(state.activeDoctor.doctorId, dateStr);
            });
        });
        document.querySelectorAll('#shiftFilterPills .pill').forEach((btn) => {
            btn.addEventListener('click', () => {
                state.activeShift = btn.dataset.shift || 'all';
                document.querySelectorAll('#shiftFilterPills .pill').forEach((p) => {
                    p.classList.toggle('active', p === btn);
                });
                renderSlotGrid();
            });
        });
        $('continueToPatientBtn').addEventListener('click', openPatientStepFromSlot);

        // Checkout Modal
        $('closeCheckoutModalBtn').addEventListener('click', closeCheckoutModal);
        $('checkoutModalBackdrop').addEventListener('click', (e) => {
            if (e.target === $('checkoutModalBackdrop')) closeCheckoutModal();
        });
        $('backToSlotPickerBtn').addEventListener('click', () => {
            closeCheckoutModal();
            if (state.activeDoctor) $('slotModalBackdrop').classList.remove('hidden');
        });
        $('patientDetailsForm').addEventListener('submit', handleReserveSlotSubmit);

        document.querySelectorAll('.pay-tab').forEach((tab) => {
            tab.addEventListener('click', () => selectPaymentMethod(tab.dataset.method));
        });
        document.querySelectorAll('.handle-chip').forEach((chip) => {
            chip.addEventListener('click', () => {
                const input = $('upiIdInput');
                const handle = chip.dataset.handle;
                const local = input.value.split('@')[0].trim() || 'patient';
                input.value = local + handle;
                input.focus();
            });
        });

        $('cardNumberInput').addEventListener('input', (e) => {
            const digits = e.target.value.replace(/\D/g, '').slice(0, 16);
            e.target.value = digits.replace(/(\d{4})(?=\d)/g, '$1 ');
        });
        $('cardExpiryInput').addEventListener('input', (e) => {
            const digits = e.target.value.replace(/\D/g, '').slice(0, 4);
            e.target.value = digits.length >= 3 ? `${digits.slice(0, 2)}/${digits.slice(2)}` : digits;
        });

        $('payLaterBtn').addEventListener('click', async () => {
            showToast('Slot reserved! Showing all your booked appointments.');
            closeCheckoutModal();
            switchView('appointments');
            await refreshPatientAppointmentsView();
        });
        $('submitPaymentBtn').addEventListener('click', handlePaymentSubmit);

        $('printReceiptBtn').addEventListener('click', () => {
            document.body.classList.remove('printing-rx');
            window.print();
        });
        $('receiptViewApptsBtn').addEventListener('click', async () => {
            closeCheckoutModal();
            switchView('appointments');
            await refreshPatientAppointmentsView();
        });
        $('receiptDoneBtn').addEventListener('click', async () => {
            closeCheckoutModal();
            loadDoctors();
            loadNotifications();
            if (isPatient()) await refreshPatientAppointmentsView();
        });

        // My Appointments
        $('refreshMyApptsBtn').addEventListener('click', refreshPatientAppointmentsView);
        $('bookAnotherSlotBtn').addEventListener('click', () => switchView('doctors'));
        $('patientLookupForm').addEventListener('submit', (e) => {
            e.preventDefault();
            const email = $('patientLookupEmail').value.trim();
            if (email) {
                state.lastPatientEmail = email;
                lookupPatientAppointments(email);
            }
        });
        document.querySelectorAll('.sample-chip').forEach((chip) => {
            chip.addEventListener('click', () => {
                const email = chip.dataset.email;
                $('patientLookupEmail').value = email;
                state.lastPatientEmail = email;
                lookupPatientAppointments(email);
            });
        });

        // Doctor Dashboard
        $('refreshDoctorDashBtn').addEventListener('click', loadDoctorDashboard);
        $('closeRxWriteModalBtn').addEventListener('click', closeRxWriteModal);
        $('cancelRxWriteBtn').addEventListener('click', closeRxWriteModal);
        $('rxWriteModalBackdrop').addEventListener('click', (e) => {
            if (e.target === $('rxWriteModalBackdrop')) closeRxWriteModal();
        });
        $('addMedicineRowBtn').addEventListener('click', () => addMedicineRow());
        $('rxWriteForm').addEventListener('submit', handleSavePrescription);

        // Prescription Viewer
        $('closeRxViewModalBtn').addEventListener('click', closeRxViewModal);
        $('doneRxViewBtn').addEventListener('click', closeRxViewModal);
        $('rxViewModalBackdrop').addEventListener('click', (e) => {
            if (e.target === $('rxViewModalBackdrop')) closeRxViewModal();
        });
        $('printRxBtn').addEventListener('click', () => {
            document.body.classList.add('printing-rx');
            window.print();
            setTimeout(() => document.body.classList.remove('printing-rx'), 300);
        });

        // Escape closes top modal
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape') {
                $('notifPopover').classList.add('hidden');
                if (!$('rxViewModalBackdrop').classList.contains('hidden')) closeRxViewModal();
                else if (!$('rxWriteModalBackdrop').classList.contains('hidden')) closeRxWriteModal();
                else if (!$('checkoutModalBackdrop').classList.contains('hidden')) closeCheckoutModal();
                else if (!$('slotModalBackdrop').classList.contains('hidden')) closeSlotModal();
            }
        });
    }

    // ==================== AUTH & SESSION ====================
    function isPatient() {
        return state.currentUser && state.currentUser.role === 'PATIENT';
    }

    function isDoctor() {
        return state.currentUser && state.currentUser.role === 'DOCTOR';
    }

    async function restoreSession() {
        try {
            const user = await apiJson('/api/auth/me');
            applyUserSession(user);
        } catch {
            // Fall back to empty guest state if not signed in on server
            localStorage.removeItem('clinic_user');
            applyUserSession(null);
        }
    }

    function applyUserSession(user) {
        state.currentUser = user;
        if (user) {
            localStorage.setItem('clinic_user', JSON.stringify(user));
            $('guestAuthBtns').classList.add('hidden');
            $('userChip').classList.remove('hidden');
            $('navUserName').textContent = user.name;
            const roleEl = $('navUserRole');
            roleEl.textContent = user.role;
            roleEl.classList.toggle('doctor', user.role === 'DOCTOR');
        } else {
            localStorage.removeItem('clinic_user');
            $('guestAuthBtns').classList.remove('hidden');
            $('userChip').classList.add('hidden');
            $('navApptCount').classList.add('hidden');
        }

        $('tabAppointments').classList.toggle('hidden', isDoctor());
        $('tabDoctorDashboard').classList.toggle('hidden', !isDoctor());
        $('patientSignedInBanner').classList.toggle('hidden', !isPatient());
        $('patientLookupForm').classList.toggle('hidden', isPatient());
        $('guestSampleBar').classList.toggle('hidden', isPatient());

        if (isPatient()) {
            $('patientBannerName').textContent = user.name;
            $('patientBannerEmail').textContent = user.email || user.phone || '';
            state.lastPatientEmail = user.email || '';
            lookupPatientAppointments('');
        } else if (isDoctor()) {
            $('doctorDashTitle').textContent = `${user.name} — Dashboard`;
            $('doctorDashSub').textContent =
                `${user.specialtyName || 'Specialist'} · Room ${user.roomNumber || 'Main'} · Write or upload prescriptions for your consultations.`;
        } else {
            $('myApptsHeading').textContent = 'My Appointments & Prescriptions';
        }
    }

    function openAuthModal(role = 'PATIENT', mode = 'login') {
        clearGateBanners();
        if (mode === 'register') {
            showScreen('register');
            return;
        }
        switchGateRole(role === 'DOCTOR' ? 'DOCTOR' : 'PATIENT');
        showScreen('login');
    }

    async function handleLogout() {
        try {
            await apiJson('/api/auth/logout', { method: 'POST' });
        } catch {
            // proceed clearing client state
        }
        state.patientAppointments = [];
        state.doctorAppointments = [];
        applyUserSession(null);
        $('patientAppointmentsResult').innerHTML =
            '<div class="empty-card"><p>Sign in to view your appointments and prescriptions.</p></div>';
        $('gatePatPassword').value = '';
        $('gateDocPassword').value = '';
        switchGateRole('PATIENT');
        clearGateBanners();
        showScreen('login');
        showToast('You have been logged out safely.');
    }

    // ==================== VIEWS ====================
    function switchView(viewName) {
        if (viewName === 'doctorDashboard' && !isDoctor()) {
            openAuthModal('DOCTOR');
            return;
        }
        document.querySelectorAll('.nav-tab').forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.view === viewName);
        });
        $('viewDoctors').classList.toggle('hidden', viewName !== 'doctors');
        $('viewAppointments').classList.toggle('hidden', viewName !== 'appointments');
        $('viewDoctorDashboard').classList.toggle('hidden', viewName !== 'doctorDashboard');

        if (viewName === 'appointments') refreshPatientAppointmentsView();
        if (viewName === 'doctorDashboard') loadDoctorDashboard();
        window.scrollTo({ top: 0, behavior: 'smooth' });
    }

    // ==================== SPECIALTIES & DOCTORS ====================
    async function loadSpecialties() {
        try {
            const list = await apiJson('/api/specialties');
            state.specialties = list;
            renderSpecialtyPills(list);
        } catch (err) {
            console.warn('Could not load specialties:', err.message);
        }
    }

    function renderSpecialtyPills(specialties) {
        const container = $('specialtyPills');
        const allBtn = `<button type="button" class="pill ${state.selectedSpecialtyId === '' ? 'active' : ''}" data-specialty-id="">All Doctors</button>`;
        const items = specialties.map((s) => {
            const shortName = s.specialtyName.replace('General Medicine (Physician)', 'General Physician');
            const active = String(s.specialtyId) === String(state.selectedSpecialtyId) ? 'active' : '';
            return `<button type="button" class="pill ${active}" data-specialty-id="${s.specialtyId}">${escapeHtml(shortName)}</button>`;
        }).join('');
        container.innerHTML = allBtn + items;

        container.querySelectorAll('.pill').forEach((btn) => {
            btn.addEventListener('click', () => {
                state.selectedSpecialtyId = btn.dataset.specialtyId;
                container.querySelectorAll('.pill').forEach((p) => p.classList.remove('active'));
                btn.classList.add('active');
                loadDoctors();
            });
        });
    }

    async function loadDoctors() {
        const grid = $('doctorGrid');
        grid.innerHTML = '<div class="skeleton-card"></div><div class="skeleton-card"></div><div class="skeleton-card"></div>';

        const params = new URLSearchParams();
        if (state.selectedSpecialtyId) params.set('specialtyId', state.selectedSpecialtyId);
        if (state.searchQuery) params.set('search', state.searchQuery);

        try {
            const query = params.toString() ? `?${params.toString()}` : '';
            const doctors = await apiJson(`/api/doctors${query}`);
            state.doctors = doctors;

            if (!state.selectedSpecialtyId && !state.searchQuery) {
                $('heroDoctorCount').textContent = String(doctors.length);
            }
            $('resultsMeta').textContent = doctors.length === 1
                ? 'Showing 1 specialist ready to see you'
                : `Showing ${doctors.length} specialists ready to see you`;

            renderDoctorCards(doctors);
        } catch (err) {
            $('resultsMeta').textContent = 'Unable to reach clinic server';
            grid.innerHTML = `<div class="empty-card" style="grid-column: 1 / -1;"><strong>Couldn’t load doctors right now.</strong><p>${escapeHtml(err.message)}</p></div>`;
        }
    }

    function renderDoctorCards(doctors) {
        const grid = $('doctorGrid');
        if (!doctors.length) {
            grid.innerHTML = `
                <div class="empty-card" style="grid-column: 1 / -1;">
                    <strong>No specialists matched your search.</strong>
                    <p>Try clearing the filter or searching by a different specialty or symptom.</p>
                </div>`;
            return;
        }

        grid.innerHTML = doctors.map((doc) => {
            const imgSrc = doc.imageUrl || DEFAULT_AVATAR;
            const shortSpec = (doc.specialtyName || '').replace('General Medicine (Physician)', 'General Physician');
            return `
                <article class="doctor-card">
                    <div class="doc-card-top">
                        <img src="${escapeAttr(imgSrc)}" alt="${escapeAttr(doc.displayName || ('Dr. ' + doc.fullName))}" class="doc-avatar" onerror="this.onerror=null;this.src='${DEFAULT_AVATAR}';">
                        <div class="doc-card-identity">
                            <span class="specialty-badge">${escapeHtml(shortSpec)}</span>
                            <h3>${escapeHtml(doc.displayName || ('Dr. ' + doc.firstName + ' ' + doc.lastName))}</h3>
                            <p class="doc-qual">${escapeHtml(doc.qualification || '')}</p>
                        </div>
                    </div>
                    <div class="doc-chips">
                        <span class="meta-chip">${Number(doc.experienceYears || 0)} yrs experience</span>
                        <span class="meta-chip">Room ${escapeHtml(doc.roomNumber || 'Main')}</span>
                    </div>
                    <p class="doc-bio">${escapeHtml(doc.bio || 'Compassionate, patient-first specialist consultation.')}</p>
                    <div class="doc-card-footer">
                        <div class="fee-block">
                            <small>Consultation fee</small>
                            <strong>${formatRupees(doc.consultationFee)}</strong>
                        </div>
                        <button type="button" class="btn btn-primary btn-sm view-book-btn" data-doctor-id="${doc.doctorId}">
                            View Profile &amp; Book
                        </button>
                    </div>
                </article>`;
        }).join('');

        grid.querySelectorAll('.view-book-btn').forEach((btn) => {
            btn.addEventListener('click', () => {
                const doc = state.doctors.find((d) => String(d.doctorId) === btn.dataset.doctorId);
                if (doc) openSlotModal(doc);
            });
        });
    }

    // ==================== SLOT PICKER ====================
    function openSlotModal(doc) {
        state.activeDoctor = doc;
        state.selectedSlot = null;
        state.activeShift = 'all';
        document.querySelectorAll('#shiftFilterPills .pill').forEach((p) => {
            p.classList.toggle('active', p.dataset.shift === 'all');
        });

        const now = new Date();
        // Open 24x7: default to today unless past the last slot (11:40 PM)
        const defaultDate = (now.getHours() === 23 && now.getMinutes() >= 39)
            ? addDays(now, 1)
            : now;
        const todayStr = formatDateISO(now);
        const defaultStr = formatDateISO(defaultDate);

        state.selectedDate = defaultStr;
        $('slotDateInput').min = todayStr;
        $('slotDateInput').value = defaultStr;

        const img = $('slotModalDoctorImg');
        img.src = doc.imageUrl || DEFAULT_AVATAR;
        img.onerror = () => { img.onerror = null; img.src = DEFAULT_AVATAR; };

        $('slotModalSpecialty').textContent = doc.specialtyName || '';
        $('slotModalDoctorName').textContent = doc.displayName || (`Dr. ${doc.firstName} ${doc.lastName}`);
        $('slotModalQual').textContent = doc.qualification || '';
        $('slotModalExp').textContent = `${doc.experienceYears || 0} yrs experience`;
        $('slotModalRoom').textContent = `Room ${doc.roomNumber || 'Main'}`;
        $('slotModalFee').textContent = formatRupees(doc.consultationFee);
        $('slotModalBio').textContent = doc.bio || '';

        updateSelectedSlotSummary();
        $('slotModalBackdrop').classList.remove('hidden');
        loadDoctorSlots(doc.doctorId, defaultStr);
    }

    function closeSlotModal() {
        $('slotModalBackdrop').classList.add('hidden');
    }

    async function loadDoctorSlots(doctorId, dateStr) {
        const grid = $('slotGrid');
        grid.innerHTML = '<div class="slot-loading">Checking live 24×7 availability…</div>';

        try {
            const slots = await apiJson(`/api/doctors/${doctorId}/slots?date=${encodeURIComponent(dateStr)}`);
            state.loadedSlots = slots;
            renderSlotGrid();
        } catch (err) {
            grid.innerHTML = `<div class="slot-loading">${escapeHtml(err.message)}</div>`;
        }
    }

    function renderSlotGrid() {
        const grid = $('slotGrid');
        const allSlots = state.loadedSlots || [];
        if (!allSlots.length) {
            grid.innerHTML = '<div class="slot-loading">No slots configured for this date.</div>';
            return;
        }

        const shift = state.activeShift || 'all';
        const filtered = allSlots.filter((slot) => {
            if (shift === 'all') return true;
            const hour = new Date(slot.startTime).getHours();
            if (shift === 'night') return hour >= 0 && hour < 6;
            if (shift === 'morning') return hour >= 6 && hour < 12;
            if (shift === 'afternoon') return hour >= 12 && hour < 18;
            if (shift === 'evening') return hour >= 18 && hour < 24;
            return true;
        });

        if (!filtered.length) {
            grid.innerHTML = '<div class="slot-loading">No slots in this shift. Try All Day (24×7).</div>';
            return;
        }

        grid.innerHTML = filtered.map((slot) => {
            const isBookedByMe = Boolean(slot.bookedByMe);
            const isBooked = slot.status === 'BOOKED';
            const isPast = Boolean(slot.past);
            const isSelected = state.selectedSlot && state.selectedSlot.startTime === slot.startTime;
            const disabled = isBooked || isPast;
            let cls = 'slot-chip';
            let subText = 'Available';
            if (isBookedByMe) {
                cls = 'slot-chip booked-by-me';
                subText = 'Booked by You';
            } else if (isBooked) {
                cls = 'slot-chip booked';
                subText = 'Booked';
            } else if (isPast) {
                subText = 'Earlier';
            } else if (isSelected) {
                cls = 'slot-chip selected';
            }
            return `
                <button type="button" class="${cls}" data-start="${escapeAttr(slot.startTime)}" data-end="${escapeAttr(slot.endTime)}" data-label="${escapeAttr(slot.label)}" ${disabled ? 'disabled' : ''}>
                    ${escapeHtml(slot.label)}
                    <small>${subText}</small>
                </button>`;
        }).join('');

        grid.querySelectorAll('.slot-chip:not(:disabled)').forEach((chip) => {
            chip.addEventListener('click', () => {
                grid.querySelectorAll('.slot-chip').forEach((c) => c.classList.remove('selected'));
                chip.classList.add('selected');
                state.selectedSlot = {
                    startTime: chip.dataset.start,
                    endTime: chip.dataset.end,
                    label: chip.dataset.label
                };
                updateSelectedSlotSummary();
            });
        });
    }

    function updateSelectedSlotSummary() {
        const summary = $('selectedSlotSummary');
        const nextBtn = $('continueToPatientBtn');
        if (!state.selectedSlot) {
            summary.innerHTML = 'Please choose an available 20-minute time slot to continue.';
            nextBtn.disabled = true;
            return;
        }
        summary.innerHTML = `Selected: <strong>${escapeHtml(formatPrettyDate(state.selectedDate))} at ${escapeHtml(state.selectedSlot.label)}</strong>`;
        nextBtn.disabled = false;
    }

    // ==================== CHECKOUT MODAL ====================
    function openPatientStepFromSlot() {
        if (!state.activeDoctor || !state.selectedSlot) return;
        closeSlotModal();
        clearCheckoutError();
        setCheckoutStep(1);

        const docName = state.activeDoctor.displayName || (`Dr. ${state.activeDoctor.firstName} ${state.activeDoctor.lastName}`);
        $('checkoutSlotBanner').textContent =
            `${docName} · ${formatPrettyDate(state.selectedDate)} at ${state.selectedSlot.label} · Room ${state.activeDoctor.roomNumber} · ${formatRupees(state.activeDoctor.consultationFee)}`;

        // Toggle guest fields vs logged-in patient reuse
        const loggedPatient = isPatient();
        $('authBookingNote').classList.toggle('hidden', !loggedPatient);
        if (loggedPatient) {
            $('authBookingWho').textContent = `${state.currentUser.name} (${state.currentUser.email})`;
        }
        document.querySelectorAll('#patientDetailsForm .guest-only').forEach((field) => {
            field.classList.toggle('hidden', loggedPatient);
            field.querySelectorAll('input').forEach((inp) => {
                if (inp.id !== 'patCity') inp.required = !loggedPatient;
            });
        });

        $('patDob').max = formatDateISO(new Date());
        $('checkoutModalBackdrop').classList.remove('hidden');
        if (loggedPatient) $('patReason').focus();
        else $('patFirstName').focus();
    }

    function openPaymentForExistingAppointment(appt) {
        clearCheckoutError();
        state.pendingBooking = {
            appointmentId: appt.appointmentId,
            invoiceId: appt.invoiceId,
            doctorName: appt.doctorName,
            specialtyName: appt.specialtyName,
            roomNumber: appt.roomNumber,
            patientName: appt.patientName,
            patientEmail: appt.patientEmail,
            startTime: appt.startTime,
            amount: appt.amount,
            notificationMessage: appt.notificationMessage || ''
        };
        state.lastPatientEmail = appt.patientEmail;
        renderFeeSummary(state.pendingBooking);
        selectPaymentMethod('UPI');
        setCheckoutStep(2);
        $('checkoutModalBackdrop').classList.remove('hidden');
    }

    function closeCheckoutModal() {
        $('checkoutModalBackdrop').classList.add('hidden');
        clearCheckoutError();
    }

    function setCheckoutStep(stepNumber) {
        $('checkoutStep1').classList.toggle('hidden', stepNumber !== 1);
        $('checkoutStep2').classList.toggle('hidden', stepNumber !== 2);
        $('checkoutProcessing').classList.toggle('hidden', stepNumber !== 'processing');
        $('checkoutStep3').classList.toggle('hidden', stepNumber !== 3);

        const numeric = stepNumber === 'processing' ? 2 : Number(stepNumber);
        document.querySelectorAll('#checkoutStepper .step-item').forEach((el) => {
            const s = Number(el.dataset.step);
            el.classList.toggle('active', s === numeric);
            el.classList.toggle('done', s < numeric);
        });
    }

    function showCheckoutError(msg) {
        const banner = $('checkoutErrorBanner');
        banner.textContent = msg;
        banner.classList.remove('hidden');
    }

    function clearCheckoutError() {
        $('checkoutErrorBanner').classList.add('hidden');
    }

    async function handleReserveSlotSubmit(e) {
        e.preventDefault();
        clearCheckoutError();
        const btn = $('reserveSlotBtn');
        btn.disabled = true;
        btn.textContent = 'Reserving your slot…';

        const payload = {
            doctorId: state.activeDoctor.doctorId,
            startTime: state.selectedSlot.startTime,
            reason: $('patReason').value.trim() || 'General consultation'
        };

        if (!isPatient()) {
            payload.firstName = $('patFirstName').value.trim();
            payload.lastName = $('patLastName').value.trim();
            payload.email = $('patEmail').value.trim();
            payload.phone = $('patPhone').value.trim();
            payload.dateOfBirth = $('patDob').value;
            payload.city = $('patCity').value.trim();
        }

        try {
            const booking = await apiJson('/api/appointments/book', {
                method: 'POST',
                body: JSON.stringify(payload)
            });

            state.pendingBooking = booking;
            state.lastPatientEmail = booking.patientEmail;
            renderFeeSummary(booking);
            selectPaymentMethod('UPI');
            setCheckoutStep(2);

            // Immediately re-fetch appointments & reminders so every new booking appears right away
            loadNotifications();
            refreshPatientAppointmentsSilent();
        } catch (err) {
            showCheckoutError(err.message);
            if (err.status === 409 && state.activeDoctor && state.selectedDate) {
                loadDoctorSlots(state.activeDoctor.doctorId, state.selectedDate);
            }
        } finally {
            btn.disabled = false;
            btn.textContent = 'Reserve Slot & Proceed to Payment';
        }
    }

    function renderFeeSummary(booking) {
        $('feeSummaryCard').innerHTML = `
            <div class="fee-row"><span>Specialist</span><strong>${escapeHtml(booking.doctorName)} (${escapeHtml(booking.specialtyName || '')})</strong></div>
            <div class="fee-row"><span>Consultation Slot</span><strong>${escapeHtml(formatDateTimeDisplay(booking.startTime))} · Room ${escapeHtml(booking.roomNumber || 'Main')}</strong></div>
            <div class="fee-row"><span>Invoice Reference</span><strong>#INV-${escapeHtml(String(booking.invoiceId))}</strong></div>
            <div class="fee-row"><span>Booking &amp; Reminder Fee</span><span>₹0 (Free)</span></div>
            <div class="fee-row total"><span>Total Consultation Fee</span><span>${formatRupees(booking.amount)}</span></div>
        `;
    }

    function selectPaymentMethod(method) {
        state.selectedPayMethod = method;
        document.querySelectorAll('.pay-tab').forEach((tab) => {
            const active = tab.dataset.method === method;
            tab.classList.toggle('active', active);
            tab.setAttribute('aria-selected', String(active));
        });
        $('panelUPI').classList.toggle('hidden', method !== 'UPI');
        $('panelCARD').classList.toggle('hidden', method !== 'CARD');
        $('panelCASH').classList.toggle('hidden', method !== 'CASH');
        const fee = state.pendingBooking ? formatRupees(state.pendingBooking.amount) : '';
        $('submitPaymentBtn').textContent = method === 'CASH' ? 'Confirm Booking (Pay at Clinic)' : `Pay ${fee} Securely`;
        clearCheckoutError();
    }

    async function handlePaymentSubmit() {
        clearCheckoutError();
        if (!state.pendingBooking) return;

        const method = state.selectedPayMethod;
        const reqBody = { invoiceId: state.pendingBooking.invoiceId, paymentMethod: method };

        if (method === 'UPI') {
            const upiId = $('upiIdInput').value.trim();
            if (!/^[a-zA-Z0-9._-]{2,64}@[a-zA-Z]{2,32}$/.test(upiId)) {
                showCheckoutError('Please enter a valid UPI ID (for example, name@okaxis or mobile@ybl).');
                return;
            }
            reqBody.upiId = upiId;
        } else if (method === 'CARD') {
            const cardDigits = $('cardNumberInput').value.replace(/\D/g, '');
            const holder = $('cardHolderInput').value.trim();
            const expiry = $('cardExpiryInput').value.trim();
            const cvv = $('cardCvvInput').value.trim();
            if (cardDigits.length !== 16) return showCheckoutError('Please enter a valid 16-digit card number.');
            if (holder.length < 2) return showCheckoutError('Please enter the cardholder name.');
            if (!/^(0[1-9]|1[0-2])\/\d{2}$/.test(expiry)) return showCheckoutError('Please enter card expiry in MM/YY format.');
            if (!/^\d{3,4}$/.test(cvv)) return showCheckoutError('Please enter a valid 3 or 4 digit CVV.');
            reqBody.cardNumber = cardDigits;
            reqBody.cardHolderName = holder;
            reqBody.cardExpiry = expiry;
            reqBody.cardCvv = cvv;
        }

        $('processingTitle').textContent = method === 'CASH'
            ? 'Confirming your clinic appointment…'
            : 'Securing your slot & verifying payment…';
        setCheckoutStep('processing');

        try {
            const [receipt] = await Promise.all([
                apiJson('/api/payments/pay', { method: 'POST', body: JSON.stringify(reqBody) }),
                delay(1500)
            ]);
            renderReceipt(receipt, state.pendingBooking);
            setCheckoutStep(3);
            loadNotifications();
            refreshPatientAppointmentsSilent();
        } catch (err) {
            setCheckoutStep(2);
            showCheckoutError(err.message);
        }
    }

    function renderReceipt(receipt, booking) {
        const isPaid = receipt.invoiceStatus === 'PAID';
        $('receiptHeadline').textContent = isPaid
            ? 'Your visit is confirmed—we’ll see you soon'
            : 'Your slot is confirmed—pay at reception';
        $('receiptSubline').textContent = receipt.message || 'A gentle consultation-date reminder is scheduled for you.';
        const badge = $('receiptStatusBadge');
        badge.textContent = isPaid ? 'PAID' : 'PAY AT CLINIC';
        badge.className = `status-pill ${isPaid ? 'status-paid' : 'status-pay_at_clinic'}`;

        $('receiptDetailsGrid').innerHTML = `
            <div><small>Reference Number</small><strong>${escapeHtml(receipt.referenceNumber)}</strong></div>
            <div><small>Invoice ID</small><strong>#INV-${escapeHtml(String(receipt.invoiceId))}</strong></div>
            <div><small>Patient</small><strong>${escapeHtml(receipt.patientName || booking.patientName || '')}</strong></div>
            <div><small>Payment Method</small><strong>${escapeHtml(receipt.paymentMethod)} · ${escapeHtml(receipt.instrumentSummary || '')}</strong></div>
            <div><small>Specialist</small><strong>${escapeHtml(receipt.doctorName || booking.doctorName || '')}</strong></div>
            <div><small>Room Number</small><strong>Room ${escapeHtml(receipt.roomNumber || booking.roomNumber || 'Main')}</strong></div>
            <div><small>Date &amp; Time</small><strong>${escapeHtml(formatDateTimeDisplay(receipt.appointmentStartTime || booking.startTime))}</strong></div>
            <div><small>${isPaid ? 'Amount Paid' : 'Amount Due at Clinic'}</small><strong>${formatRupees(receipt.amount)}</strong></div>
        `;
        const reminderText = booking.notificationMessage
            || `Reminder: Your consultation with ${receipt.doctorName || booking.doctorName} is scheduled on ${formatDateTimeDisplay(receipt.appointmentStartTime || booking.startTime)} in Room ${receipt.roomNumber || booking.roomNumber}.`;
        $('receiptReminderBox').innerHTML = `<strong>Scheduled Reminder:</strong> ${escapeHtml(stripReminderPrefix(reminderText))}`;
    }

    // ==================== MY APPOINTMENTS & PRESCRIPTIONS ====================
    async function refreshPatientAppointmentsView() {
        if (isPatient()) {
            await lookupPatientAppointments('');
        } else if (state.lastPatientEmail) {
            $('patientLookupEmail').value = state.lastPatientEmail;
            await lookupPatientAppointments(state.lastPatientEmail);
        }
    }

    async function refreshPatientAppointmentsSilent() {
        if (isPatient() || state.lastPatientEmail) {
            try {
                await lookupPatientAppointments(isPatient() ? '' : state.lastPatientEmail);
            } catch {
                // ignore background refresh error
            }
        }
    }

    async function lookupPatientAppointments(email) {
        const container = $('patientAppointmentsResult');
        if (!container.dataset.loadedOnce) {
            container.innerHTML = '<div class="empty-card">Loading all your consultations…</div>';
        }
        try {
            const url = email
                ? `/api/patients/appointments?email=${encodeURIComponent(email)}`
                : '/api/patients/appointments';
            const visits = await apiJson(url);
            state.patientAppointments = visits;
            container.dataset.loadedOnce = '1';

            // Update count badges everywhere!
            $('myApptsHeading').textContent = `My Appointments (${visits.length})`;
            const navBadge = $('navApptCount');
            navBadge.textContent = String(visits.length);
            navBadge.classList.toggle('hidden', visits.length === 0);

            if (!visits.length) {
                container.innerHTML = `
                    <div class="empty-card">
                        <strong>No appointments booked yet.</strong>
                        <p>Head over to Find a Doctor to schedule your first consultation.</p>
                    </div>`;
                return;
            }

            // Explicitly render EVERY single booking in the returned array
            container.innerHTML = `<div class="appt-list">${visits.map(renderPatientApptCard).join('')}</div>`;

            container.querySelectorAll('.pay-now-btn').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const match = visits.find((v) => String(v.appointmentId) === btn.dataset.apptId);
                    if (match) openPaymentForExistingAppointment(match);
                });
            });
            container.querySelectorAll('.view-rx-btn').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const apptId = Number(btn.dataset.apptId);
                    openPrescriptionViewer(apptId);
                });
            });
        } catch (err) {
            container.innerHTML = `<div class="empty-card"><strong>Couldn’t load appointments</strong><p>${escapeHtml(err.message)}</p></div>`;
        }
    }

    function renderPatientApptCard(appt) {
        const apptStatusClass = `status-${(appt.appointmentStatus || '').toLowerCase()}`;
        const invStatusClass = `status-${(appt.invoiceStatus || '').toLowerCase()}`;
        const canPayNow = appt.appointmentStatus === 'BOOKED' && appt.invoiceStatus === 'UNPAID' && appt.invoiceId;
        const hasRx = Boolean(appt.prescriptionId);
        const img = appt.doctorImageUrl || DEFAULT_AVATAR;

        return `
            <article class="appt-card">
                <div class="appt-card-main">
                    <div class="appt-doc-row">
                        <img src="${escapeAttr(img)}" alt="${escapeAttr(appt.doctorName)}" class="appt-avatar" onerror="this.onerror=null;this.src='${DEFAULT_AVATAR}';">
                        <div>
                            <h3>${escapeHtml(appt.doctorName)}</h3>
                            <small>${escapeHtml(appt.specialtyName)} · Room ${escapeHtml(appt.roomNumber || 'Main')}</small>
                        </div>
                    </div>
                    <div class="appt-badges">
                        <span class="status-pill ${apptStatusClass}">${escapeHtml(appt.appointmentStatus)}</span>
                        ${appt.invoiceStatus ? `<span class="status-pill ${invStatusClass}">Fee: ${escapeHtml(appt.invoiceStatus)}</span>` : ''}
                    </div>
                </div>

                <div class="appt-meta-grid">
                    <div><small>Consultation Slot</small><strong>${escapeHtml(formatDateTimeDisplay(appt.startTime))}</strong></div>
                    <div><small>Fee Amount</small><strong>${appt.amount != null ? formatRupees(appt.amount) : '—'}</strong></div>
                    <div><small>Receipt Ref</small><strong>${escapeHtml(appt.referenceNumber || (appt.invoiceId ? `#INV-${appt.invoiceId}` : '—'))}</strong></div>
                    <div><small>Reason</small><span>${escapeHtml(appt.reason || 'Consultation')}</span></div>
                </div>

                ${appt.notificationMessage ? `
                    <div class="appt-reminder-strip">
                        <span><strong>Reminder:</strong> ${escapeHtml(stripReminderPrefix(appt.notificationMessage))}</span>
                        <span class="meta-chip">${escapeHtml(appt.notificationStatus || 'SCHEDULED')}</span>
                    </div>
                ` : ''}

                ${(canPayNow || hasRx) ? `
                    <div class="appt-actions">
                        ${hasRx ? `<button type="button" class="btn btn-soft btn-sm view-rx-btn" data-appt-id="${appt.appointmentId}">View Prescription</button>` : ''}
                        ${canPayNow ? `<button type="button" class="btn btn-primary btn-sm pay-now-btn" data-appt-id="${appt.appointmentId}">Pay Consultation Fee (${formatRupees(appt.amount)})</button>` : ''}
                    </div>
                ` : ''}
            </article>
        `;
    }

    // ==================== DOCTOR DASHBOARD & PRESCRIPTION UPLOAD ====================
    async function loadDoctorDashboard() {
        if (!isDoctor()) return;
        const listEl = $('doctorAppointmentsList');
        listEl.innerHTML = '<div class="empty-card"><p>Loading your appointments…</p></div>';

        try {
            const [appts, meds] = await Promise.all([
                apiJson('/api/doctor/appointments'),
                state.medicines.length ? Promise.resolve(state.medicines) : apiJson('/api/medicines')
            ]);
            state.doctorAppointments = appts;
            state.medicines = meds;

            $('kpiTotal').textContent = String(appts.length);
            $('kpiBooked').textContent = String(appts.filter((a) => a.appointmentStatus === 'BOOKED').length);
            $('kpiCompleted').textContent = String(appts.filter((a) => a.appointmentStatus === 'COMPLETED').length);
            $('kpiRx').textContent = String(appts.filter((a) => Boolean(a.prescriptionId)).length);

            if (!appts.length) {
                listEl.innerHTML = '<div class="empty-card"><p>No appointments booked with you yet.</p></div>';
                return;
            }

            listEl.innerHTML = appts.map((a) => {
                const statusCls = `status-${(a.appointmentStatus || '').toLowerCase()}`;
                const payCls = `status-${(a.invoiceStatus || '').toLowerCase()}`;
                const hasRx = Boolean(a.prescriptionId);
                return `
                    <article class="appt-card">
                        <div class="appt-card-main">
                            <div>
                                <h3 style="margin:0;">${escapeHtml(a.patientName)}</h3>
                                <small style="color:var(--subtle);">${escapeHtml(a.patientEmail || '')}${a.patientPhone ? ' · ' + escapeHtml(a.patientPhone) : ''}</small>
                            </div>
                            <div class="appt-badges">
                                <span class="status-pill ${statusCls}">${escapeHtml(a.appointmentStatus)}</span>
                                ${a.invoiceStatus ? `<span class="status-pill ${payCls}">Fee: ${escapeHtml(a.invoiceStatus)}</span>` : ''}
                            </div>
                        </div>
                        <div class="appt-meta-grid">
                            <div><small>Date &amp; Slot</small><strong>${escapeHtml(formatDateTimeDisplay(a.startTime))}</strong></div>
                            <div><small>Reason</small><span>${escapeHtml(a.reason || 'Consultation')}</span></div>
                            <div><small>Fee</small><strong>${a.amount != null ? formatRupees(a.amount) : '—'}</strong></div>
                            <div><small>Prescription</small><strong>${hasRx ? escapeHtml(a.diagnosis || 'Saved') : 'Pending'}</strong></div>
                        </div>
                        <div class="appt-actions">
                            ${hasRx ? `<button type="button" class="btn btn-soft btn-sm doc-view-rx-btn" data-appt-id="${a.appointmentId}">View Prescription</button>` : ''}
                            <button type="button" class="btn btn-primary btn-sm doc-write-rx-btn" data-appt-id="${a.appointmentId}">
                                ${hasRx ? 'Update Prescription / File' : 'Write / Upload Prescription'}
                            </button>
                        </div>
                    </article>
                `;
            }).join('');

            listEl.querySelectorAll('.doc-write-rx-btn').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const appt = appts.find((a) => String(a.appointmentId) === btn.dataset.apptId);
                    if (appt) openRxWriteModal(appt);
                });
            });
            listEl.querySelectorAll('.doc-view-rx-btn').forEach((btn) => {
                btn.addEventListener('click', () => openPrescriptionViewer(Number(btn.dataset.apptId)));
            });
        } catch (err) {
            listEl.innerHTML = `<div class="empty-card"><strong>Could not load schedule</strong><p>${escapeHtml(err.message)}</p></div>`;
        }
    }

    async function openRxWriteModal(appt) {
        $('rxWriteError').classList.add('hidden');
        $('rxAppointmentId').value = appt.appointmentId;
        $('rxWriteSubtitle').textContent = `${appt.patientName} · ${formatDateTimeDisplay(appt.startTime)} · ${appt.reason || 'Consultation'}`;
        $('rxDiagnosis').value = '';
        $('rxNotes').value = '';
        $('rxFileInput').value = '';
        $('rxFileHint').textContent = 'Optional PDF, PNG, or JPG (max 10 MB).';
        $('rxMedicineRows').innerHTML = '';

        if (appt.prescriptionId) {
            try {
                const existing = await apiJson(`/api/doctor/appointments/${appt.appointmentId}/prescription`);
                $('rxDiagnosis').value = existing.diagnosis || '';
                $('rxNotes').value = existing.notes || '';
                if (existing.fileUrl) {
                    $('rxFileHint').textContent = `Current file attached: ${existing.fileUrl}. Choose a new file to replace it.`;
                }
                if (existing.items && existing.items.length) {
                    existing.items.forEach((item) => addMedicineRow(item));
                } else {
                    addMedicineRow();
                }
            } catch {
                addMedicineRow();
            }
        } else {
            addMedicineRow();
        }
        $('rxWriteModalBackdrop').classList.remove('hidden');
    }

    function closeRxWriteModal() {
        $('rxWriteModalBackdrop').classList.add('hidden');
    }

    function addMedicineRow(prefill = null) {
        const container = $('rxMedicineRows');
        const row = document.createElement('div');
        row.className = 'rx-med-row';

        const options = state.medicines.map((m) => {
            const sel = prefill && String(prefill.medicineId) === String(m.medicineId) ? 'selected' : '';
            return `<option value="${m.medicineId}" ${sel}>${escapeHtml(m.medicineName)} (${escapeHtml(m.strength || '')})</option>`;
        }).join('');

        row.innerHTML = `
            <select class="rx-med-id" aria-label="Medicine">${options}</select>
            <input type="text" class="rx-dosage" placeholder="Dosage" value="${escapeAttr(prefill?.dosage || '1 tablet')}">
            <input type="text" class="rx-frequency" placeholder="Frequency" value="${escapeAttr(prefill?.frequency || 'Twice daily after food')}">
            <input type="number" class="rx-days" min="1" placeholder="Days" value="${escapeAttr(prefill?.durationDays || 5)}">
            <input type="number" class="rx-qty" min="1" placeholder="Qty" value="${escapeAttr(prefill?.quantity || 10)}">
            <button type="button" class="rx-remove-btn" title="Remove row" aria-label="Remove medicine">&times;</button>
        `;
        row.querySelector('.rx-remove-btn').addEventListener('click', () => row.remove());
        container.appendChild(row);
    }

    async function handleSavePrescription(e) {
        e.preventDefault();
        $('rxWriteError').classList.add('hidden');

        const items = Array.from(document.querySelectorAll('#rxMedicineRows .rx-med-row')).map((row) => ({
            medicineId: Number(row.querySelector('.rx-med-id').value),
            dosage: row.querySelector('.rx-dosage').value.trim(),
            frequency: row.querySelector('.rx-frequency').value.trim(),
            durationDays: Number(row.querySelector('.rx-days').value || 1),
            quantity: Number(row.querySelector('.rx-qty').value || 1)
        }));

        const formData = new FormData();
        formData.append('appointmentId', $('rxAppointmentId').value);
        formData.append('diagnosis', $('rxDiagnosis').value.trim());
        formData.append('notes', $('rxNotes').value.trim());
        formData.append('itemsJson', JSON.stringify(items));
        const file = $('rxFileInput').files[0];
        if (file) formData.append('file', file);

        const btn = $('saveRxBtn');
        btn.disabled = true;
        btn.textContent = 'Saving…';

        try {
            const res = await fetch('/api/doctor/prescriptions', { method: 'POST', body: formData });
            const text = await res.text();
            const data = text ? JSON.parse(text) : null;
            if (!res.ok) throw new Error((data && data.message) || 'Could not save prescription.');

            closeRxWriteModal();
            showToast('Prescription saved & appointment marked COMPLETED!');
            await loadDoctorDashboard();
        } catch (err) {
            const el = $('rxWriteError');
            el.textContent = err.message;
            el.classList.remove('hidden');
        } finally {
            btn.disabled = false;
            btn.textContent = 'Save Prescription & Mark Completed';
        }
    }

    // ==================== PRESCRIPTION VIEWER ====================
    async function openPrescriptionViewer(appointmentId) {
        if (!state.currentUser) {
            showToast('Please log in to view your prescription.');
            openAuthModal('PATIENT', 'login');
            return;
        }
        try {
            const endpoint = isDoctor()
                ? `/api/doctor/appointments/${appointmentId}/prescription`
                : `/api/patients/appointments/${appointmentId}/prescription`;
            const rx = await apiJson(endpoint);

            $('rxViewHeaderSub').textContent = `${rx.doctorName} · ${rx.specialtyName || ''} · Room ${rx.roomNumber || 'Main'}`;
            $('rxViewMetaGrid').innerHTML = `
                <div><small>Patient</small><strong>${escapeHtml(rx.patientName || '')}</strong></div>
                <div><small>Doctor</small><strong>${escapeHtml(rx.doctorName || '')}</strong></div>
                <div><small>Visit Date</small><strong>${escapeHtml(formatDateTimeDisplay(rx.appointmentStartTime))}</strong></div>
                <div><small>Prescribed At</small><strong>${escapeHtml(formatDateTimeDisplay(rx.prescribedAt))}</strong></div>
            `;
            $('rxViewDiagnosis').textContent = rx.diagnosis || '—';
            $('rxViewNotes').textContent = rx.notes || '';

            const body = $('rxViewMedicinesBody');
            if (rx.items && rx.items.length) {
                body.innerHTML = rx.items.map((item) => `
                    <tr>
                        <td><strong>${escapeHtml(item.medicineName)}</strong></td>
                        <td>${escapeHtml(item.strength || '—')}</td>
                        <td>${escapeHtml(item.dosage || '—')}</td>
                        <td>${escapeHtml(item.frequency || '—')}</td>
                        <td>${Number(item.durationDays || 0)} days</td>
                        <td>${Number(item.quantity || 0)}</td>
                    </tr>
                `).join('');
            } else {
                body.innerHTML = '<tr><td colspan="6" style="text-align:center;color:var(--subtle);">No structured medicines listed (see uploaded prescription file).</td></tr>';
            }

            const fileBox = $('rxViewFileBox');
            if (rx.fileUrl) {
                fileBox.classList.remove('hidden');
                $('rxViewFileLink').href = rx.fileUrl;
            } else {
                fileBox.classList.add('hidden');
            }

            $('rxViewModalBackdrop').classList.remove('hidden');
        } catch (err) {
            showToast(err.message);
        }
    }

    function closeRxViewModal() {
        $('rxViewModalBackdrop').classList.add('hidden');
        document.body.classList.remove('printing-rx');
    }

    // ==================== NOTIFICATIONS ====================
    async function loadNotifications() {
        try {
            const alerts = await apiJson('/api/notifications');
            state.notifications = alerts;
            const unreadCount = alerts.filter((a) => a.status !== 'READ').length;

            const badge = $('bellBadge');
            badge.textContent = unreadCount > 9 ? '9+' : String(unreadCount);
            badge.classList.toggle('hidden', unreadCount === 0);

            const list = $('notifList');
            if (!alerts.length) {
                list.innerHTML = isPatient() || isDoctor()
                    ? '<div class="notif-empty">All caught up! No upcoming reminders right now.</div>'
                    : '<div class="notif-empty">Sign in to view your personal consultation reminders.</div>';
                return;
            }

            list.innerHTML = alerts.slice(0, 12).map((a) => {
                const isRead = a.status === 'READ';
                return `
                    <div class="notif-item ${isRead ? '' : 'unread'}">
                        <span class="notif-dot ${isRead ? 'read' : ''}" aria-hidden="true"></span>
                        <div class="notif-body">
                            <p>${escapeHtml(a.message)}</p>
                            <div class="notif-meta">
                                <span>${a.dueToday ? '<span class="notif-due">Today</span> ' : ''}${escapeHtml(a.patientName || '')}</span>
                                ${!isRead ? `<button type="button" class="text-btn mark-read-btn" data-notif-id="${a.notificationId}">Mark read</button>` : '<span>Read</span>'}
                            </div>
                        </div>
                    </div>`;
            }).join('');

            list.querySelectorAll('.mark-read-btn').forEach((btn) => {
                btn.addEventListener('click', async (e) => {
                    e.stopPropagation();
                    try {
                        await apiJson(`/api/notifications/${btn.dataset.notifId}/read`, { method: 'POST' });
                        loadNotifications();
                    } catch {
                        showToast('Could not update reminder status.');
                    }
                });
            });
        } catch {
            $('notifList').innerHTML = '<div class="notif-empty">Reminders will appear once the server is connected.</div>';
        }
    }

    // ==================== SIMULATED QR & UTILITIES ====================
    function renderSimulatedQr() {
        const matrix = [
            '11111110101001111111',
            '10000010010101000001',
            '10111010111001011101',
            '10111010001101011101',
            '10111010101001011101',
            '10000010011001000001',
            '11111110101011111111',
            '00000000110100000000',
            '11010111001101101010',
            '00111000101010011101',
            '10100110110011010011',
            '01011001011100101100',
            '00000000101101101011',
            '11111110010010011001',
            '10000010111011100110',
            '10111010001100111011',
            '10111010110110100100',
            '10111010011001011011',
            '10000010100110100101',
            '11111110011010111011'
        ];
        const rects = [];
        for (let r = 0; r < matrix.length; r++) {
            for (let c = 0; c < matrix[r].length; c++) {
                if (matrix[r][c] === '1') rects.push(`<rect x="${c + 1}" y="${r + 1}" width="1" height="1" rx="0.18"/>`);
            }
        }
        $('upiQrWrap').innerHTML =
            `<svg viewBox="0 0 22 22" fill="#134E4A" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="UPI QR">${rects.join('')}</svg>`;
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
            const err = new Error('Unable to connect to the clinic server right now. Please check that http://localhost:8080 is running and try again.');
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

    function addDays(date, days) {
        const copy = new Date(date.getTime());
        copy.setDate(copy.getDate() + days);
        return copy;
    }

    function formatDateISO(date) {
        const y = date.getFullYear();
        const m = String(date.getMonth() + 1).padStart(2, '0');
        const d = String(date.getDate()).padStart(2, '0');
        return `${y}-${m}-${d}`;
    }

    function formatPrettyDate(isoDate) {
        if (!isoDate) return '';
        const [y, m, d] = isoDate.split('-').map(Number);
        return new Date(y, m - 1, d).toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' });
    }

    function formatDateTimeDisplay(isoDateTime) {
        if (!isoDateTime) return '—';
        const dt = new Date(isoDateTime);
        if (Number.isNaN(dt.getTime())) return isoDateTime;
        return dt.toLocaleString('en-IN', {
            day: 'numeric', month: 'short', year: 'numeric',
            hour: '2-digit', minute: '2-digit', hour12: true
        });
    }

    function formatRupees(amount) {
        const num = Number(amount || 0);
        return `₹${num.toLocaleString('en-IN', { maximumFractionDigits: num % 1 === 0 ? 0 : 2 })}`;
    }

    function delay(ms) {
        return new Promise((resolve) => setTimeout(resolve, ms));
    }

    function showToast(msg) {
        const toast = $('toastBanner');
        toast.textContent = msg;
        toast.classList.remove('hidden');
        clearTimeout(showToast._timer);
        showToast._timer = setTimeout(() => toast.classList.add('hidden'), 3400);
    }

    function stripReminderPrefix(msg) {
        return String(msg ?? '').replace(/^Reminder:\s*/i, '');
    }

    function escapeHtml(str) {
        return String(str ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function escapeAttr(str) {
        return escapeHtml(str);
    }
})();
