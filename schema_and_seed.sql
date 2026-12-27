-- ==============================================================================
-- Multi-Doctor Clinic Appointment, Billing & Notification System
-- Master Schema, Extensions, Trigger, Stored Procedure & Seed Data (MySQL 8.0+)
-- Database: clinic_management
-- ==============================================================================

DROP DATABASE IF EXISTS clinic_management;
CREATE DATABASE clinic_management
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE clinic_management;

-- ==============================================================================
-- PART 1: CORE 10-TABLE RELATIONAL SCHEMA (3NF / BCNF)
-- ==============================================================================

-- 1. Specialty
CREATE TABLE Specialty (
    specialty_id INT AUTO_INCREMENT PRIMARY KEY,
    specialty_name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(255)
) ENGINE=InnoDB;

-- 2. Doctor (extended below via ALTER TABLE to demonstrate Logical Data Independence)
CREATE TABLE Doctor (
    doctor_id INT AUTO_INCREMENT PRIMARY KEY,
    first_name VARCHAR(60) NOT NULL,
    last_name VARCHAR(60) NOT NULL,
    phone VARCHAR(25),
    email VARCHAR(120) NOT NULL UNIQUE,
    specialty_id INT NOT NULL,
    consultation_fee DECIMAL(10,2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    room_number VARCHAR(25),
    CONSTRAINT fk_doctor_specialty
        FOREIGN KEY (specialty_id) REFERENCES Specialty(specialty_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    CONSTRAINT chk_doctor_fee
        CHECK (consultation_fee >= 0)
) ENGINE=InnoDB;

-- 3. Patient
CREATE TABLE Patient (
    patient_id INT AUTO_INCREMENT PRIMARY KEY,
    first_name VARCHAR(60) NOT NULL,
    last_name VARCHAR(60) NOT NULL,
    street VARCHAR(150),
    city VARCHAR(80),
    state VARCHAR(80),
    postal_code VARCHAR(20),
    date_of_birth DATE NOT NULL,
    email VARCHAR(120) UNIQUE
) ENGINE=InnoDB;

-- 4. PatientPhone (1NF decomposition for multi-valued phone numbers)
CREATE TABLE PatientPhone (
    patient_id INT NOT NULL,
    phone VARCHAR(25) NOT NULL,
    PRIMARY KEY (patient_id, phone),
    CONSTRAINT fk_patient_phone_patient
        FOREIGN KEY (patient_id) REFERENCES Patient(patient_id)
        ON DELETE CASCADE
) ENGINE=InnoDB;

-- 5. Appointment
CREATE TABLE Appointment (
    appointment_id INT AUTO_INCREMENT PRIMARY KEY,
    patient_id INT NOT NULL,
    doctor_id INT NOT NULL,
    start_time DATETIME NOT NULL,
    end_time DATETIME NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'BOOKED',
    reason VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_appointment_patient
        FOREIGN KEY (patient_id) REFERENCES Patient(patient_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    CONSTRAINT fk_appointment_doctor
        FOREIGN KEY (doctor_id) REFERENCES Doctor(doctor_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    CONSTRAINT chk_appointment_time
        CHECK (end_time > start_time),
    CONSTRAINT chk_appointment_status
        CHECK (status IN ('BOOKED', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    INDEX idx_appointment_doctor_time (doctor_id, start_time)
) ENGINE=InnoDB;

-- 6. Prescription (1:1 optional with Appointment via UNIQUE FK)
CREATE TABLE Prescription (
    prescription_id INT AUTO_INCREMENT PRIMARY KEY,
    appointment_id INT NOT NULL UNIQUE,
    diagnosis VARCHAR(255),
    notes TEXT,
    prescribed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_prescription_appointment
        FOREIGN KEY (appointment_id) REFERENCES Appointment(appointment_id)
        ON DELETE CASCADE
) ENGINE=InnoDB;

-- 7. Medicine
CREATE TABLE Medicine (
    medicine_id INT AUTO_INCREMENT PRIMARY KEY,
    medicine_name VARCHAR(120) NOT NULL,
    strength VARCHAR(40),
    form VARCHAR(40),
    unit_price DECIMAL(10,2) NOT NULL,
    CONSTRAINT chk_medicine_price
        CHECK (unit_price >= 0)
) ENGINE=InnoDB;

-- 8. PrescriptionItem (weak entity keyed by prescription_id + item_no)
CREATE TABLE PrescriptionItem (
    prescription_id INT NOT NULL,
    item_no INT NOT NULL,
    medicine_id INT NOT NULL,
    dosage VARCHAR(60),
    frequency VARCHAR(60),
    duration_days INT NOT NULL,
    quantity INT NOT NULL,
    PRIMARY KEY (prescription_id, item_no),
    CONSTRAINT fk_presc_item_prescription
        FOREIGN KEY (prescription_id) REFERENCES Prescription(prescription_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_presc_item_medicine
        FOREIGN KEY (medicine_id) REFERENCES Medicine(medicine_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    CONSTRAINT chk_presc_item_duration
        CHECK (duration_days > 0),
    CONSTRAINT chk_presc_item_quantity
        CHECK (quantity > 0)
) ENGINE=InnoDB;

-- 9. Invoice (1:1 with Appointment via UNIQUE FK)
CREATE TABLE Invoice (
    invoice_id INT AUTO_INCREMENT PRIMARY KEY,
    appointment_id INT NOT NULL UNIQUE,
    issued_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    amount DECIMAL(10,2) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    CONSTRAINT fk_invoice_appointment
        FOREIGN KEY (appointment_id) REFERENCES Appointment(appointment_id)
        ON DELETE CASCADE,
    CONSTRAINT chk_invoice_amount
        CHECK (amount >= 0),
    CONSTRAINT chk_invoice_status
        CHECK (status IN ('UNPAID', 'PAID', 'PARTIAL', 'CANCELLED'))
) ENGINE=InnoDB;

-- 10. Payment (supports partial or multiple attempts per Invoice)
CREATE TABLE Payment (
    payment_id INT AUTO_INCREMENT PRIMARY KEY,
    invoice_id INT NOT NULL,
    paid_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    amount DECIMAL(10,2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    reference_number VARCHAR(100) UNIQUE,
    CONSTRAINT fk_payment_invoice
        FOREIGN KEY (invoice_id) REFERENCES Invoice(invoice_id)
        ON DELETE RESTRICT,
    CONSTRAINT chk_payment_amount
        CHECK (amount > 0)
) ENGINE=InnoDB;

-- ==============================================================================
-- NON-BREAKING SCHEMA EXTENSIONS (Logical Data Independence)
-- ==============================================================================

ALTER TABLE Doctor
    ADD COLUMN image_url VARCHAR(255),
    ADD COLUMN qualification VARCHAR(120),
    ADD COLUMN experience_years INT DEFAULT 5,
    ADD COLUMN bio TEXT;

CREATE TABLE Notification (
    notification_id INT AUTO_INCREMENT PRIMARY KEY,
    appointment_id INT NOT NULL,
    patient_id INT NOT NULL,
    message VARCHAR(255) NOT NULL,
    scheduled_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_appointment
        FOREIGN KEY (appointment_id) REFERENCES Appointment(appointment_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_notification_patient
        FOREIGN KEY (patient_id) REFERENCES Patient(patient_id)
        ON DELETE RESTRICT,
    CONSTRAINT chk_notification_status
        CHECK (status IN ('SCHEDULED', 'SENT', 'READ', 'CANCELLED'))
) ENGINE=InnoDB;

-- ==============================================================================
-- TRIGGER & STORED PROCEDURE (Active Integrity & Atomic Booking)
-- ==============================================================================

DELIMITER //

CREATE TRIGGER trg_prevent_slot_overlap
BEFORE INSERT ON Appointment
FOR EACH ROW
BEGIN
    DECLARE v_overlap_count INT DEFAULT 0;

    IF NEW.status <> 'CANCELLED' THEN
        SELECT COUNT(*)
          INTO v_overlap_count
          FROM Appointment
         WHERE doctor_id = NEW.doctor_id
           AND status <> 'CANCELLED'
           -- Uses idx_appointment_doctor_time efficiently for same-day clinic slots
           AND start_time >= DATE_SUB(NEW.start_time, INTERVAL 1 DAY)
           AND start_time < NEW.end_time
           AND end_time > NEW.start_time;

        IF v_overlap_count > 0 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Doctor already has an overlapping appointment in the requested time slot.';
        END IF;
    END IF;
END //

CREATE PROCEDURE sp_book_appointment(
    IN  p_patient_id      INT,
    IN  p_doctor_id       INT,
    IN  p_start_time      DATETIME,
    IN  p_end_time        DATETIME,
    IN  p_reason          VARCHAR(255),
    OUT p_appointment_id  INT,
    OUT p_invoice_id      INT,
    OUT p_notification_id INT
)
BEGIN
    DECLARE v_fee DECIMAL(10,2);
    DECLARE v_doc_name VARCHAR(130);
    DECLARE v_room VARCHAR(25);
    DECLARE v_active BOOLEAN;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    IF p_end_time <= p_start_time THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Appointment end_time must be after start_time.';
    END IF;

    START TRANSACTION;

    -- Lock the Doctor row to serialize concurrent bookings for this doctor
    SELECT consultation_fee,
           CONCAT('Dr. ', first_name, ' ', last_name),
           COALESCE(room_number, 'Main Desk'),
           active
      INTO v_fee, v_doc_name, v_room, v_active
      FROM Doctor
     WHERE doctor_id = p_doctor_id
       FOR UPDATE;

    IF v_doc_name IS NULL OR v_active = FALSE THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Selected doctor was not found or is currently inactive.';
    END IF;

    -- 1. Insert Appointment (trigger trg_prevent_slot_overlap guards against overlaps)
    INSERT INTO Appointment (patient_id, doctor_id, start_time, end_time, status, reason)
    VALUES (p_patient_id, p_doctor_id, p_start_time, p_end_time, 'BOOKED', p_reason);
    SET p_appointment_id = LAST_INSERT_ID();

    -- 2. Auto-create UNPAID Invoice matching doctor's consultation_fee
    INSERT INTO Invoice (appointment_id, amount, status)
    VALUES (p_appointment_id, v_fee, 'UNPAID');
    SET p_invoice_id = LAST_INSERT_ID();

    -- 3. Schedule consultation-date Notification reminder
    INSERT INTO Notification (appointment_id, patient_id, message, scheduled_date, status)
    VALUES (
        p_appointment_id,
        p_patient_id,
        CONCAT(
            'Reminder: Your consultation with ', v_doc_name,
            ' is scheduled on ', DATE_FORMAT(p_start_time, '%d %b %Y'),
            ' at ', DATE_FORMAT(p_start_time, '%h:%i %p'),
            ' in Room ', v_room, '.'
        ),
        DATE(p_start_time),
        'SCHEDULED'
    );
    SET p_notification_id = LAST_INSERT_ID();

    COMMIT;
END //

DELIMITER ;

-- ==============================================================================
-- SEED DATA
-- ==============================================================================

-- 6 Specialties
INSERT INTO Specialty (specialty_id, specialty_name, description) VALUES
(1, 'Orthopedics', 'Comprehensive care for bones, joints, spine, sports injuries, and fracture rehabilitation.'),
(2, 'Dermatology', 'Clinical skin, hair, and nail care tailored to Indian skin types and climates.'),
(3, 'General Medicine (Physician)', 'Primary adult healthcare covering fevers, diabetes, hypertension, and preventive checkups.'),
(4, 'Cardiology', 'Heart health evaluation, preventive cardiology, ECG/echo review, and lipid management.'),
(5, 'Pediatrics', 'Warm, gentle care for newborns, infants, children, and adolescents including immunizations.'),
(6, 'ENT', 'Diagnosis and treatment of ear, nose, throat, sinus, allergy, and hearing concerns.');

-- 7 Doctors (Dr. Siddharth Rao intentionally has 0 appointments to showcase LEFT JOIN)
INSERT INTO Doctor (
    doctor_id, first_name, last_name, phone, email, specialty_id,
    consultation_fee, active, room_number, image_url, qualification, experience_years, bio
) VALUES
(
    1, 'Rajesh', 'Kulkarni', '+91-9820111201', 'rajesh.kulkarni@swasthyacare.in', 1,
    700.00, TRUE, 'G-102', '/images/avatars/dr-rajesh-kulkarni.svg',
    'MBBS, MS (Orthopedics), Fellowship in Joint Replacement', 14,
    'Dr. Kulkarni believes every joint pain story deserves patience and plain-language answers. He focuses on conservative recovery plans, posture correction, and minimally invasive knee and shoulder care.'
),
(
    2, 'Ananya', 'Sharma', '+91-9820111202', 'ananya.sharma@swasthyacare.in', 2,
    650.00, TRUE, 'F-204', '/images/avatars/dr-ananya-sharma.svg',
    'MBBS, MD (Dermatology, Venereology & Leprology)', 9,
    'Known for her calm, judgement-free consultations, Dr. Sharma treats acne, eczema, hair fall, and pigment concerns with gentle, evidence-backed routines suited for busy everyday lives.'
),
(
    3, 'Vikram', 'Patel', '+91-9820111203', 'vikram.patel@swasthyacare.in', 3,
    450.00, TRUE, 'G-105', '/images/avatars/dr-vikram-patel.svg',
    'MBBS, MD (Internal Medicine)', 16,
    'A trusted family physician who listens first and prescribes thoughtfully. Dr. Patel partners with patients to manage seasonal illnesses, thyroid balance, diabetes, and long-term preventive wellness.'
),
(
    4, 'Meera', 'Iyer', '+91-9820111204', 'meera.iyer@swasthyacare.in', 4,
    800.00, TRUE, 'F-201', '/images/avatars/dr-meera-iyer.svg',
    'MBBS, MD, DM (Cardiology)', 12,
    'Dr. Iyer combines thorough cardiac diagnostics with warm lifestyle guidance. Whether it is blood pressure control, chest discomfort evaluation, or preventive heart screening, she walks families through every step.'
),
(
    5, 'Kavita', 'Nair', '+91-9820111205', 'kavita.nair@swasthyacare.in', 5,
    500.00, TRUE, 'G-108', '/images/avatars/dr-kavita-nair.svg',
    'MBBS, DCH, DNB (Pediatrics)', 11,
    'Parents appreciate Dr. Nair for turning nervous clinic visits into reassuring conversations. She supports families through newborn milestones, childhood nutrition, vaccinations, and sudden fevers.'
),
(
    6, 'Arjun', 'Deshmukh', '+91-9820111206', 'arjun.deshmukh@swasthyacare.in', 6,
    600.00, TRUE, 'F-207', '/images/avatars/dr-arjun-deshmukh.svg',
    'MBBS, MS (ENT), DORL', 8,
    'Dr. Deshmukh cares for chronic sinusitis, ear infections, vertigo, and voice concerns with gentle clinical precision. He takes time to show patients what is causing symptoms so recovery feels simple.'
),
(
    7, 'Siddharth', 'Rao', '+91-9820111207', 'siddharth.rao@swasthyacare.in', 3,
    400.00, TRUE, 'G-110', '/images/avatars/dr-siddharth-rao.svg',
    'MBBS, DNB (Family Medicine)', 6,
    'Newly joined at SwasthyaCare Clinic, Dr. Rao offers unhurried primary consultations for adults, health checkup reviews, travel wellness advice, and day-to-day acute care.'
);

-- 8 Patients
INSERT INTO Patient (patient_id, first_name, last_name, street, city, state, postal_code, date_of_birth, email) VALUES
(1, 'Rahul', 'Verma', '14 MG Road, Indiranagar', 'Bengaluru', 'Karnataka', '560038', '1991-04-12', 'rahul.verma@example.in'),
(2, 'Priya', 'Deshpande', '8 Prabhat Road, Deccan', 'Pune', 'Maharashtra', '411004', '1994-09-25', 'priya.deshpande@example.in'),
(3, 'Aarav', 'Mehta', '22 CG Road, Navrangpura', 'Ahmedabad', 'Gujarat', '380009', '1988-02-17', 'aarav.mehta@example.in'),
(4, 'Neha', 'Joshi', '45 Linking Road, Bandra West', 'Mumbai', 'Maharashtra', '400050', '1996-11-03', 'neha.joshi@example.in'),
(5, 'Sneha', 'Reddy', '19 Jubilee Hills Rd 36', 'Hyderabad', 'Telangana', '500033', '1990-07-29', 'sneha.reddy@example.in'),
(6, 'Karthik', 'Iyer', '7 Besant Nagar 2nd Ave', 'Chennai', 'Tamil Nadu', '600090', '1979-12-08', 'karthik.iyer@example.in'),
(7, 'Rohan', 'Kapoor', '31 Hauz Khas Enclave', 'New Delhi', 'Delhi', '110016', '1985-06-14', 'rohan.kapoor@example.in'),
(8, 'Divya', 'Menon', '12 Panampilly Nagar', 'Kochi', 'Kerala', '682036', '1999-03-21', 'divya.menon@example.in');

-- PatientPhone (multi-valued phone numbers)
INSERT INTO PatientPhone (patient_id, phone) VALUES
(1, '+91-9845011101'),
(1, '+91-9900111101'),
(2, '+91-9822022202'),
(3, '+91-9825033303'),
(4, '+91-9820044404'),
(4, '+91-9769044404'),
(5, '+91-9849055505'),
(6, '+91-9840066606'),
(7, '+91-9811077707'),
(8, '+91-9847088808');

-- 10 Medicines
INSERT INTO Medicine (medicine_id, medicine_name, strength, form, unit_price) VALUES
(1, 'Paracetamol', '500 mg', 'Tablet', 2.50),
(2, 'Ibuprofen', '400 mg', 'Tablet', 4.00),
(3, 'Amoxicillin-Clavulanate', '625 mg', 'Tablet', 18.00),
(4, 'Cetirizine', '10 mg', 'Tablet', 3.50),
(5, 'Pantoprazole', '40 mg', 'Capsule', 9.00),
(6, 'Atorvastatin', '10 mg', 'Tablet', 7.50),
(7, 'Vitamin D3 (Cholecalciferol)', '60000 IU', 'Sachet', 32.00),
(8, 'Mupirocin Ointment', '2% w/w', 'Ointment', 115.00),
(9, 'Fluticasone Nasal Spray', '50 mcg', 'Spray', 280.00),
(10, 'Azithromycin', '500 mg', 'Tablet', 24.00);

-- 18 Appointments (dynamic dates relative to CURDATE() so slot picker always looks realistic)
INSERT INTO Appointment (appointment_id, patient_id, doctor_id, start_time, end_time, status, reason) VALUES
-- Completed historical visits
(1,  1, 1, TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 12 DAY), '10:00:00'), TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 12 DAY), '10:20:00'), 'COMPLETED', 'Right knee stiffness after morning jogging'),
(2,  3, 2, TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 8 DAY),  '11:00:00'), TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 8 DAY),  '11:20:00'), 'COMPLETED', 'Persistent dry rash on forearms'),
(3,  2, 3, TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 5 DAY),  '09:20:00'), TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 5 DAY),  '09:40:00'), 'COMPLETED', 'Low-grade fever and fatigue for 3 days'),
(4,  6, 4, TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 3 DAY),  '15:00:00'), TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 3 DAY),  '15:20:00'), 'COMPLETED', 'Annual heart health check and lipid review'),

-- NO_SHOW and CANCELLED records (all CHECK statuses demonstrated)
(5,  8, 5, TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 2 DAY),  '11:40:00'), TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 2 DAY),  '12:00:00'), 'NO_SHOW',   'Routine pediatric wellness consultation'),
(6,  5, 6, TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY),  '16:00:00'), TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY),  '16:20:00'), 'CANCELLED', 'Mild ear fullness after flight'),

-- Today's live booked slots
(7,  2, 1, TIMESTAMP(CURDATE(), '10:00:00'), TIMESTAMP(CURDATE(), '10:20:00'), 'BOOKED', 'Lower back soreness from desk posture'),
(8,  5, 1, TIMESTAMP(CURDATE(), '11:20:00'), TIMESTAMP(CURDATE(), '11:40:00'), 'BOOKED', 'Ankle sprain follow-up review'),
(9,  4, 2, TIMESTAMP(CURDATE(), '10:40:00'), TIMESTAMP(CURDATE(), '11:00:00'), 'BOOKED', 'Scalp irritation and seasonal dandruff'),
(10, 6, 2, TIMESTAMP(CURDATE(), '14:00:00'), TIMESTAMP(CURDATE(), '14:20:00'), 'BOOKED', 'Allergic skin patch assessment'),
(11, 7, 3, TIMESTAMP(CURDATE(), '09:40:00'), TIMESTAMP(CURDATE(), '10:00:00'), 'BOOKED', 'Quarterly blood pressure and HbA1c review'),
(12, 1, 4, TIMESTAMP(CURDATE(), '15:00:00'), TIMESTAMP(CURDATE(), '15:20:00'), 'BOOKED', 'Preventive ECG and palpitations check'),
(13, 4, 5, TIMESTAMP(CURDATE(), '12:00:00'), TIMESTAMP(CURDATE(), '12:20:00'), 'BOOKED', 'Seasonal cough evaluation for niece'),

-- Upcoming slots (Tomorrow and beyond)
(14, 1, 1, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '09:40:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '10:00:00'), 'BOOKED', 'Knee mobility follow-up with X-ray'),
(15, 8, 2, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '11:00:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '11:20:00'), 'BOOKED', 'Skincare routine consultation'),
(16, 7, 4, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '15:40:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '16:00:00'), 'BOOKED', 'Cholesterol report discussion'),
(17, 3, 3, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '10:20:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '10:40:00'), 'BOOKED', 'Routine preventive health checkup'),
(18, 2, 6, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 3 DAY), '11:20:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 3 DAY), '11:40:00'), 'BOOKED', 'Recurring morning sinus congestion');

-- Prescriptions for the 4 completed visits
INSERT INTO Prescription (prescription_id, appointment_id, diagnosis, notes, prescribed_at) VALUES
(1, 1, 'Early Patellofemoral Strain', 'Apply cold pack 15 min twice daily; avoid steep stairs for 2 weeks; review after physiotherapy.', TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 12 DAY), '10:18:00')),
(2, 2, 'Mild Contact Dermatitis', 'Switch to fragrance-free cleanser and apply ointment thinly after bathing.', TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 8 DAY), '11:17:00')),
(3, 3, 'Acute Viral Upper Respiratory Infection', 'Rest, warm fluids, and monitor temperature twice daily. Return if fever persists beyond 5 days.', TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 5 DAY), '09:38:00')),
(4, 4, 'Borderline Hyperlipidemia', 'Continue brisk walking 30 min/day, reduce refined carbs, repeat fasting lipid profile in 3 months.', TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 3 DAY), '15:19:00'));

-- PrescriptionItems
INSERT INTO PrescriptionItem (prescription_id, item_no, medicine_id, dosage, frequency, duration_days, quantity) VALUES
(1, 1, 2, '400 mg', 'Twice daily after food', 5, 10),
(1, 2, 5, '40 mg', 'Once daily before breakfast', 5, 5),
(1, 3, 7, '60000 IU', 'Once weekly with milk', 28, 4),
(2, 1, 8, 'Thin layer', 'Twice daily on affected area', 7, 1),
(2, 2, 4, '10 mg', 'Once daily at bedtime', 7, 7),
(3, 1, 1, '500 mg', 'Thrice daily if fever > 99.5F', 5, 15),
(3, 2, 4, '10 mg', 'Once daily at night', 5, 5),
(4, 1, 6, '10 mg', 'Once daily after dinner', 30, 30);

-- Invoices (mix of PAID, UNPAID, CANCELLED)
INSERT INTO Invoice (invoice_id, appointment_id, issued_at, amount, status) VALUES
(1,  1,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 12 DAY), '10:00:00'), 700.00, 'PAID'),
(2,  2,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 8 DAY),  '11:00:00'), 650.00, 'PAID'),
(3,  3,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 5 DAY),  '09:20:00'), 450.00, 'PAID'),
(4,  4,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 3 DAY),  '15:00:00'), 800.00, 'PAID'),
(5,  5,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 2 DAY),  '11:40:00'), 500.00, 'UNPAID'),
(6,  6,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY),  '16:00:00'), 600.00, 'CANCELLED'),
(7,  7,  NOW(), 700.00, 'UNPAID'),
(8,  8,  NOW(), 700.00, 'PAID'),
(9,  9,  NOW(), 650.00, 'PAID'),
(10, 10, NOW(), 650.00, 'UNPAID'),
(11, 11, NOW(), 450.00, 'PAID'),
(12, 12, NOW(), 800.00, 'PAID'),
(13, 13, NOW(), 500.00, 'PAID'),
(14, 14, NOW(), 700.00, 'UNPAID'),
(15, 15, NOW(), 650.00, 'PAID'),
(16, 16, NOW(), 800.00, 'UNPAID'),
(17, 17, NOW(), 450.00, 'UNPAID'),
(18, 18, NOW(), 600.00, 'UNPAID');

-- Payments for PAID invoices
INSERT INTO Payment (payment_id, invoice_id, paid_at, amount, payment_method, reference_number) VALUES
(1,  1,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 12 DAY), '09:55:00'), 700.00, 'UPI',  'PAY-2026-1001'),
(2,  2,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 8 DAY),  '10:52:00'), 650.00, 'CARD', 'PAY-2026-1002'),
(3,  3,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 5 DAY),  '09:12:00'), 450.00, 'CASH', 'PAY-2026-1003'),
(4,  4,  TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 3 DAY),  '14:50:00'), 800.00, 'CARD', 'PAY-2026-1004'),
(5,  8,  NOW(), 700.00, 'UPI',  'PAY-2026-1005'),
(6,  9,  NOW(), 650.00, 'UPI',  'PAY-2026-1006'),
(7,  11, NOW(), 450.00, 'CARD', 'PAY-2026-1007'),
(8,  12, NOW(), 800.00, 'UPI',  'PAY-2026-1008'),
(9,  13, NOW(), 500.00, 'CASH', 'PAY-2026-1009'),
(10, 15, NOW(), 650.00, 'UPI',  'PAY-2026-1010');

-- Consultation-date Notifications dynamically generated for all BOOKED appointments
INSERT INTO Notification (appointment_id, patient_id, message, scheduled_date, status)
SELECT
    a.appointment_id,
    a.patient_id,
    CONCAT(
        'Reminder: Your consultation with Dr. ', d.first_name, ' ', d.last_name,
        ' is scheduled on ', DATE_FORMAT(a.start_time, '%d %b %Y'),
        ' at ', DATE_FORMAT(a.start_time, '%h:%i %p'),
        ' in Room ', d.room_number, '.'
    ),
    DATE(a.start_time),
    'SCHEDULED'
FROM Appointment a
JOIN Doctor d ON a.doctor_id = d.doctor_id
WHERE a.status = 'BOOKED'
ORDER BY a.start_time;

-- Quick sanity summary after import
SELECT 'Specialties' AS entity, COUNT(*) AS total FROM Specialty
UNION ALL SELECT 'Doctors', COUNT(*) FROM Doctor
UNION ALL SELECT 'Patients', COUNT(*) FROM Patient
UNION ALL SELECT 'Appointments', COUNT(*) FROM Appointment
UNION ALL SELECT 'Prescriptions', COUNT(*) FROM Prescription
UNION ALL SELECT 'Invoices', COUNT(*) FROM Invoice
UNION ALL SELECT 'Payments', COUNT(*) FROM Payment
UNION ALL SELECT 'Notifications', COUNT(*) FROM Notification;
