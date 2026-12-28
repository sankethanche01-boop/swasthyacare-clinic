-- H2 (MODE=MySQL) mirror of schema_and_seed.sql + schema_update.sql
-- Used ONLY when spring.profiles.active=demo (no external DB_URL/DB_HOST configured).

CREATE TABLE IF NOT EXISTS Specialty (
    specialty_id INT AUTO_INCREMENT PRIMARY KEY,
    specialty_name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS Doctor (
    doctor_id INT AUTO_INCREMENT PRIMARY KEY,
    first_name VARCHAR(60) NOT NULL,
    last_name VARCHAR(60) NOT NULL,
    phone VARCHAR(25),
    email VARCHAR(120) NOT NULL UNIQUE,
    specialty_id INT NOT NULL,
    consultation_fee DECIMAL(10,2) NOT NULL CHECK (consultation_fee >= 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    room_number VARCHAR(25),
    image_url VARCHAR(255),
    qualification VARCHAR(120),
    experience_years INT DEFAULT 5,
    bio TEXT,
    password_hash VARCHAR(255) NULL,
    CONSTRAINT fk_doctor_specialty FOREIGN KEY (specialty_id) REFERENCES Specialty(specialty_id)
);

CREATE TABLE IF NOT EXISTS Patient (
    patient_id INT AUTO_INCREMENT PRIMARY KEY,
    first_name VARCHAR(60) NOT NULL,
    last_name VARCHAR(60) NOT NULL,
    street VARCHAR(150),
    city VARCHAR(80),
    state VARCHAR(80),
    postal_code VARCHAR(20),
    date_of_birth DATE NOT NULL,
    email VARCHAR(120) UNIQUE,
    password_hash VARCHAR(255) NULL
);

CREATE TABLE IF NOT EXISTS PatientPhone (
    patient_id INT NOT NULL,
    phone VARCHAR(25) NOT NULL,
    PRIMARY KEY (patient_id, phone),
    CONSTRAINT fk_patient_phone_patient FOREIGN KEY (patient_id) REFERENCES Patient(patient_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS Appointment (
    appointment_id INT AUTO_INCREMENT PRIMARY KEY,
    patient_id INT NOT NULL,
    doctor_id INT NOT NULL,
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'BOOKED',
    reason VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_appointment_patient FOREIGN KEY (patient_id) REFERENCES Patient(patient_id),
    CONSTRAINT fk_appointment_doctor FOREIGN KEY (doctor_id) REFERENCES Doctor(doctor_id),
    CONSTRAINT chk_appointment_time CHECK (end_time > start_time),
    CONSTRAINT chk_appointment_status CHECK (status IN ('BOOKED', 'COMPLETED', 'CANCELLED', 'NO_SHOW'))
);

CREATE INDEX IF NOT EXISTS idx_appointment_doctor_time ON Appointment (doctor_id, start_time);

CREATE TABLE IF NOT EXISTS Prescription (
    prescription_id INT AUTO_INCREMENT PRIMARY KEY,
    appointment_id INT NOT NULL UNIQUE,
    diagnosis VARCHAR(255),
    notes TEXT,
    file_url VARCHAR(255) NULL,
    prescribed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_prescription_appointment FOREIGN KEY (appointment_id) REFERENCES Appointment(appointment_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS Medicine (
    medicine_id INT AUTO_INCREMENT PRIMARY KEY,
    medicine_name VARCHAR(120) NOT NULL,
    strength VARCHAR(40),
    form VARCHAR(40),
    unit_price DECIMAL(10,2) NOT NULL CHECK (unit_price >= 0)
);

CREATE TABLE IF NOT EXISTS PrescriptionItem (
    prescription_id INT NOT NULL,
    item_no INT NOT NULL,
    medicine_id INT NOT NULL,
    dosage VARCHAR(60),
    frequency VARCHAR(60),
    duration_days INT NOT NULL CHECK (duration_days > 0),
    quantity INT NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (prescription_id, item_no),
    CONSTRAINT fk_presc_item_prescription FOREIGN KEY (prescription_id) REFERENCES Prescription(prescription_id) ON DELETE CASCADE,
    CONSTRAINT fk_presc_item_medicine FOREIGN KEY (medicine_id) REFERENCES Medicine(medicine_id)
);

CREATE TABLE IF NOT EXISTS Invoice (
    invoice_id INT AUTO_INCREMENT PRIMARY KEY,
    appointment_id INT NOT NULL UNIQUE,
    issued_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    amount DECIMAL(10,2) NOT NULL CHECK (amount >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    CONSTRAINT fk_invoice_appointment FOREIGN KEY (appointment_id) REFERENCES Appointment(appointment_id) ON DELETE CASCADE,
    CONSTRAINT chk_invoice_status CHECK (status IN ('UNPAID', 'PAID', 'PARTIAL', 'CANCELLED'))
);

CREATE TABLE IF NOT EXISTS Payment (
    payment_id INT AUTO_INCREMENT PRIMARY KEY,
    invoice_id INT NOT NULL,
    paid_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    amount DECIMAL(10,2) NOT NULL CHECK (amount > 0),
    payment_method VARCHAR(30) NOT NULL,
    reference_number VARCHAR(100) UNIQUE,
    CONSTRAINT fk_payment_invoice FOREIGN KEY (invoice_id) REFERENCES Invoice(invoice_id)
);

CREATE TABLE IF NOT EXISTS Notification (
    notification_id INT AUTO_INCREMENT PRIMARY KEY,
    appointment_id INT NOT NULL,
    patient_id INT NOT NULL,
    message VARCHAR(255) NOT NULL,
    scheduled_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_appointment FOREIGN KEY (appointment_id) REFERENCES Appointment(appointment_id) ON DELETE CASCADE,
    CONSTRAINT fk_notification_patient FOREIGN KEY (patient_id) REFERENCES Patient(patient_id),
    CONSTRAINT chk_notification_status CHECK (status IN ('SCHEDULED', 'SENT', 'READ', 'CANCELLED'))
);

CREATE TABLE IF NOT EXISTS OtpVerification (
    id INT AUTO_INCREMENT PRIMARY KEY,
    identifier VARCHAR(120) NOT NULL,
    otp_code VARCHAR(6) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    verified BOOLEAN NOT NULL DEFAULT FALSE
);
