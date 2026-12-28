-- Seed data for H2 demo profile (mirrors schema_and_seed.sql).
-- Default passwords (doctor123 / patient123) are BCrypt-hashed on boot by PasswordSeedInitializer.

INSERT INTO Specialty (specialty_id, specialty_name, description) VALUES
(1, 'Orthopedics', 'Comprehensive care for bones, joints, spine, sports injuries, and fracture rehabilitation.'),
(2, 'Dermatology', 'Clinical skin, hair, and nail care tailored to Indian skin types and climates.'),
(3, 'General Medicine (Physician)', 'Primary adult healthcare covering fevers, diabetes, hypertension, and preventive checkups.'),
(4, 'Cardiology', 'Heart health evaluation, preventive cardiology, ECG/echo review, and lipid management.'),
(5, 'Pediatrics', 'Warm, gentle care for newborns, infants, children, and adolescents including immunizations.'),
(6, 'ENT', 'Diagnosis and treatment of ear, nose, throat, sinus, allergy, and hearing concerns.');

INSERT INTO Doctor (
    doctor_id, first_name, last_name, phone, email, specialty_id,
    consultation_fee, active, room_number, image_url, qualification, experience_years, bio
) VALUES
(1, 'Rajesh', 'Kulkarni', '+91-9820111201', 'rajesh.kulkarni@swasthyacare.in', 1, 700.00, TRUE, 'G-102', '/images/avatars/dr-rajesh-kulkarni.svg', 'MBBS, MS (Orthopedics), Fellowship in Joint Replacement', 14, 'Dr. Kulkarni believes every joint pain story deserves patience and plain-language answers. He focuses on conservative recovery plans, posture correction, and minimally invasive knee and shoulder care.'),
(2, 'Ananya', 'Sharma', '+91-9820111202', 'ananya.sharma@swasthyacare.in', 2, 650.00, TRUE, 'F-204', '/images/avatars/dr-ananya-sharma.svg', 'MBBS, MD (Dermatology, Venereology & Leprology)', 9, 'Known for her calm, judgement-free consultations, Dr. Sharma treats acne, eczema, hair fall, and pigment concerns with gentle, evidence-backed routines suited for busy everyday lives.'),
(3, 'Vikram', 'Patel', '+91-9820111203', 'vikram.patel@swasthyacare.in', 3, 450.00, TRUE, 'G-105', '/images/avatars/dr-vikram-patel.svg', 'MBBS, MD (Internal Medicine)', 16, 'A trusted family physician who listens first and prescribes thoughtfully. Dr. Patel partners with patients to manage seasonal illnesses, thyroid balance, diabetes, and long-term preventive wellness.'),
(4, 'Meera', 'Iyer', '+91-9820111204', 'meera.iyer@swasthyacare.in', 4, 800.00, TRUE, 'F-201', '/images/avatars/dr-meera-iyer.svg', 'MBBS, MD, DM (Cardiology)', 12, 'Dr. Iyer combines thorough cardiac diagnostics with warm lifestyle guidance. Whether it is blood pressure control, chest discomfort evaluation, or preventive heart screening, she walks families through every step.'),
(5, 'Kavita', 'Nair', '+91-9820111205', 'kavita.nair@swasthyacare.in', 5, 500.00, TRUE, 'G-108', '/images/avatars/dr-kavita-nair.svg', 'MBBS, DCH, DNB (Pediatrics)', 11, 'Parents appreciate Dr. Nair for turning nervous clinic visits into reassuring conversations. She supports families through newborn milestones, childhood nutrition, vaccinations, and sudden fevers.'),
(6, 'Arjun', 'Deshmukh', '+91-9820111206', 'arjun.deshmukh@swasthyacare.in', 6, 600.00, TRUE, 'F-207', '/images/avatars/dr-arjun-deshmukh.svg', 'MBBS, MS (ENT), DORL', 8, 'Dr. Deshmukh cares for chronic sinusitis, ear infections, vertigo, and voice concerns with gentle clinical precision. He takes time to show patients what is causing symptoms so recovery feels simple.'),
(7, 'Siddharth', 'Rao', '+91-9820111207', 'siddharth.rao@swasthyacare.in', 3, 400.00, TRUE, 'G-110', '/images/avatars/dr-siddharth-rao.svg', 'MBBS, DNB (Family Medicine)', 6, 'Newly joined at SwasthyaCare Clinic, Dr. Rao offers unhurried primary consultations for adults, health checkup reviews, travel wellness advice, and day-to-day acute care.');

INSERT INTO Patient (patient_id, first_name, last_name, street, city, state, postal_code, date_of_birth, email) VALUES
(1, 'Rahul', 'Verma', '14 MG Road, Indiranagar', 'Bengaluru', 'Karnataka', '560038', DATE '1991-04-12', 'rahul.verma@example.in'),
(2, 'Priya', 'Deshpande', '8 Prabhat Road, Deccan', 'Pune', 'Maharashtra', '411004', DATE '1994-09-25', 'priya.deshpande@example.in'),
(3, 'Aarav', 'Mehta', '22 CG Road, Navrangpura', 'Ahmedabad', 'Gujarat', '380009', DATE '1988-02-17', 'aarav.mehta@example.in'),
(4, 'Neha', 'Joshi', '45 Linking Road, Bandra West', 'Mumbai', 'Maharashtra', '400050', DATE '1996-11-03', 'neha.joshi@example.in'),
(5, 'Sneha', 'Reddy', '19 Jubilee Hills Rd 36', 'Hyderabad', 'Telangana', '500033', DATE '1990-07-29', 'sneha.reddy@example.in'),
(6, 'Karthik', 'Iyer', '7 Besant Nagar 2nd Ave', 'Chennai', 'Tamil Nadu', '600090', DATE '1979-12-08', 'karthik.iyer@example.in'),
(7, 'Rohan', 'Kapoor', '31 Hauz Khas Enclave', 'New Delhi', 'Delhi', '110016', DATE '1985-06-14', 'rohan.kapoor@example.in'),
(8, 'Divya', 'Menon', '12 Panampilly Nagar', 'Kochi', 'Kerala', '682036', DATE '1999-03-21', 'divya.menon@example.in');

INSERT INTO PatientPhone (patient_id, phone) VALUES
(1, '+91-9845011101'), (1, '+91-9900111101'),
(2, '+91-9822022202'), (3, '+91-9825033303'),
(4, '+91-9820044404'), (4, '+91-9769044404'),
(5, '+91-9849055505'), (6, '+91-9840066606'),
(7, '+91-9811077707'), (8, '+91-9847088808');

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

INSERT INTO Appointment (appointment_id, patient_id, doctor_id, start_time, end_time, status, reason) VALUES
(1,  1, 1, DATEADD('MINUTE', 600, CAST(DATEADD('DAY', -12, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 620, CAST(DATEADD('DAY', -12, CURRENT_DATE) AS TIMESTAMP)), 'COMPLETED', 'Right knee stiffness after morning jogging'),
(2,  3, 2, DATEADD('MINUTE', 660, CAST(DATEADD('DAY', -8,  CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 680, CAST(DATEADD('DAY', -8,  CURRENT_DATE) AS TIMESTAMP)), 'COMPLETED', 'Persistent dry rash on forearms'),
(3,  2, 3, DATEADD('MINUTE', 560, CAST(DATEADD('DAY', -5,  CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 580, CAST(DATEADD('DAY', -5,  CURRENT_DATE) AS TIMESTAMP)), 'COMPLETED', 'Low-grade fever and fatigue for 3 days'),
(4,  6, 4, DATEADD('MINUTE', 900, CAST(DATEADD('DAY', -3,  CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 920, CAST(DATEADD('DAY', -3,  CURRENT_DATE) AS TIMESTAMP)), 'COMPLETED', 'Annual heart health check and lipid review'),
(5,  8, 5, DATEADD('MINUTE', 700, CAST(DATEADD('DAY', -2,  CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 720, CAST(DATEADD('DAY', -2,  CURRENT_DATE) AS TIMESTAMP)), 'NO_SHOW',   'Routine pediatric wellness consultation'),
(6,  5, 6, DATEADD('MINUTE', 960, CAST(DATEADD('DAY', -1,  CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 980, CAST(DATEADD('DAY', -1,  CURRENT_DATE) AS TIMESTAMP)), 'CANCELLED', 'Mild ear fullness after flight'),
(7,  2, 1, DATEADD('MINUTE', 600, CAST(CURRENT_DATE AS TIMESTAMP)), DATEADD('MINUTE', 620, CAST(CURRENT_DATE AS TIMESTAMP)), 'BOOKED', 'Lower back soreness from desk posture'),
(8,  5, 1, DATEADD('MINUTE', 680, CAST(CURRENT_DATE AS TIMESTAMP)), DATEADD('MINUTE', 700, CAST(CURRENT_DATE AS TIMESTAMP)), 'BOOKED', 'Ankle sprain follow-up review'),
(9,  4, 2, DATEADD('MINUTE', 640, CAST(CURRENT_DATE AS TIMESTAMP)), DATEADD('MINUTE', 660, CAST(CURRENT_DATE AS TIMESTAMP)), 'BOOKED', 'Scalp irritation and seasonal dandruff'),
(10, 6, 2, DATEADD('MINUTE', 840, CAST(CURRENT_DATE AS TIMESTAMP)), DATEADD('MINUTE', 860, CAST(CURRENT_DATE AS TIMESTAMP)), 'BOOKED', 'Allergic skin patch assessment'),
(11, 7, 3, DATEADD('MINUTE', 580, CAST(CURRENT_DATE AS TIMESTAMP)), DATEADD('MINUTE', 600, CAST(CURRENT_DATE AS TIMESTAMP)), 'BOOKED', 'Quarterly blood pressure and HbA1c review'),
(12, 1, 4, DATEADD('MINUTE', 900, CAST(CURRENT_DATE AS TIMESTAMP)), DATEADD('MINUTE', 920, CAST(CURRENT_DATE AS TIMESTAMP)), 'BOOKED', 'Preventive ECG and palpitations check'),
(13, 4, 5, DATEADD('MINUTE', 720, CAST(CURRENT_DATE AS TIMESTAMP)), DATEADD('MINUTE', 740, CAST(CURRENT_DATE AS TIMESTAMP)), 'BOOKED', 'Seasonal cough evaluation for niece'),
(14, 1, 1, DATEADD('MINUTE', 580, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 600, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), 'BOOKED', 'Knee mobility follow-up with X-ray'),
(15, 8, 2, DATEADD('MINUTE', 660, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 680, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), 'BOOKED', 'Skincare routine consultation'),
(16, 7, 4, DATEADD('MINUTE', 940, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 960, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), 'BOOKED', 'Cholesterol report discussion'),
(17, 3, 3, DATEADD('MINUTE', 620, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 640, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), 'BOOKED', 'Routine preventive health checkup'),
(18, 2, 6, DATEADD('MINUTE', 680, CAST(DATEADD('DAY', 3, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 700, CAST(DATEADD('DAY', 3, CURRENT_DATE) AS TIMESTAMP)), 'BOOKED', 'Recurring morning sinus congestion');

INSERT INTO Prescription (prescription_id, appointment_id, diagnosis, notes, prescribed_at) VALUES
(1, 1, 'Early Patellofemoral Strain', 'Apply cold pack 15 min twice daily; avoid steep stairs for 2 weeks; review after physiotherapy.', DATEADD('MINUTE', 618, CAST(DATEADD('DAY', -12, CURRENT_DATE) AS TIMESTAMP))),
(2, 2, 'Mild Contact Dermatitis', 'Switch to fragrance-free cleanser and apply ointment thinly after bathing.', DATEADD('MINUTE', 677, CAST(DATEADD('DAY', -8, CURRENT_DATE) AS TIMESTAMP))),
(3, 3, 'Acute Viral Upper Respiratory Infection', 'Rest, warm fluids, and monitor temperature twice daily. Return if fever persists beyond 5 days.', DATEADD('MINUTE', 578, CAST(DATEADD('DAY', -5, CURRENT_DATE) AS TIMESTAMP))),
(4, 4, 'Borderline Hyperlipidemia', 'Continue brisk walking 30 min/day, reduce refined carbs, repeat fasting lipid profile in 3 months.', DATEADD('MINUTE', 919, CAST(DATEADD('DAY', -3, CURRENT_DATE) AS TIMESTAMP)));

INSERT INTO PrescriptionItem (prescription_id, item_no, medicine_id, dosage, frequency, duration_days, quantity) VALUES
(1, 1, 2, '400 mg', 'Twice daily after food', 5, 10),
(1, 2, 5, '40 mg', 'Once daily before breakfast', 5, 5),
(1, 3, 7, '60000 IU', 'Once weekly with milk', 28, 4),
(2, 1, 8, 'Thin layer', 'Twice daily on affected area', 7, 1),
(2, 2, 4, '10 mg', 'Once daily at bedtime', 7, 7),
(3, 1, 1, '500 mg', 'Thrice daily if fever > 99.5F', 5, 15),
(3, 2, 4, '10 mg', 'Once daily at night', 5, 5),
(4, 1, 6, '10 mg', 'Once daily after dinner', 30, 30);

INSERT INTO Invoice (invoice_id, appointment_id, issued_at, amount, status) VALUES
(1,  1,  DATEADD('MINUTE', 600, CAST(DATEADD('DAY', -12, CURRENT_DATE) AS TIMESTAMP)), 700.00, 'PAID'),
(2,  2,  DATEADD('MINUTE', 660, CAST(DATEADD('DAY', -8,  CURRENT_DATE) AS TIMESTAMP)), 650.00, 'PAID'),
(3,  3,  DATEADD('MINUTE', 560, CAST(DATEADD('DAY', -5,  CURRENT_DATE) AS TIMESTAMP)), 450.00, 'PAID'),
(4,  4,  DATEADD('MINUTE', 900, CAST(DATEADD('DAY', -3,  CURRENT_DATE) AS TIMESTAMP)), 800.00, 'PAID'),
(5,  5,  DATEADD('MINUTE', 700, CAST(DATEADD('DAY', -2,  CURRENT_DATE) AS TIMESTAMP)), 500.00, 'UNPAID'),
(6,  6,  DATEADD('MINUTE', 960, CAST(DATEADD('DAY', -1,  CURRENT_DATE) AS TIMESTAMP)), 600.00, 'CANCELLED'),
(7,  7,  CURRENT_TIMESTAMP, 700.00, 'UNPAID'),
(8,  8,  CURRENT_TIMESTAMP, 700.00, 'PAID'),
(9,  9,  CURRENT_TIMESTAMP, 650.00, 'PAID'),
(10, 10, CURRENT_TIMESTAMP, 650.00, 'UNPAID'),
(11, 11, CURRENT_TIMESTAMP, 450.00, 'PAID'),
(12, 12, CURRENT_TIMESTAMP, 800.00, 'PAID'),
(13, 13, CURRENT_TIMESTAMP, 500.00, 'PAID'),
(14, 14, CURRENT_TIMESTAMP, 700.00, 'UNPAID'),
(15, 15, CURRENT_TIMESTAMP, 650.00, 'PAID'),
(16, 16, CURRENT_TIMESTAMP, 800.00, 'UNPAID'),
(17, 17, CURRENT_TIMESTAMP, 450.00, 'UNPAID'),
(18, 18, CURRENT_TIMESTAMP, 600.00, 'UNPAID');

INSERT INTO Payment (payment_id, invoice_id, paid_at, amount, payment_method, reference_number) VALUES
(1,  1,  DATEADD('MINUTE', 595, CAST(DATEADD('DAY', -12, CURRENT_DATE) AS TIMESTAMP)), 700.00, 'UPI',  'PAY-2026-1001'),
(2,  2,  DATEADD('MINUTE', 652, CAST(DATEADD('DAY', -8,  CURRENT_DATE) AS TIMESTAMP)), 650.00, 'CARD', 'PAY-2026-1002'),
(3,  3,  DATEADD('MINUTE', 552, CAST(DATEADD('DAY', -5,  CURRENT_DATE) AS TIMESTAMP)), 450.00, 'CASH', 'PAY-2026-1003'),
(4,  4,  DATEADD('MINUTE', 890, CAST(DATEADD('DAY', -3,  CURRENT_DATE) AS TIMESTAMP)), 800.00, 'CARD', 'PAY-2026-1004'),
(5,  8,  CURRENT_TIMESTAMP, 700.00, 'UPI',  'PAY-2026-1005'),
(6,  9,  CURRENT_TIMESTAMP, 650.00, 'UPI',  'PAY-2026-1006'),
(7,  11, CURRENT_TIMESTAMP, 450.00, 'CARD', 'PAY-2026-1007'),
(8,  12, CURRENT_TIMESTAMP, 800.00, 'UPI',  'PAY-2026-1008'),
(9,  13, CURRENT_TIMESTAMP, 500.00, 'CASH', 'PAY-2026-1009'),
(10, 15, CURRENT_TIMESTAMP, 650.00, 'UPI',  'PAY-2026-1010');

INSERT INTO Notification (notification_id, appointment_id, patient_id, message, scheduled_date, status) VALUES
(1,  7,  2, 'Reminder: Your consultation with Dr. Rajesh Kulkarni is scheduled today at 10:00 AM in Room G-102.', CURRENT_DATE, 'SCHEDULED'),
(2,  8,  5, 'Reminder: Your consultation with Dr. Rajesh Kulkarni is scheduled today at 11:20 AM in Room G-102.', CURRENT_DATE, 'SCHEDULED'),
(3,  9,  4, 'Reminder: Your consultation with Dr. Ananya Sharma is scheduled today at 10:40 AM in Room F-204.',   CURRENT_DATE, 'SCHEDULED'),
(4,  10, 6, 'Reminder: Your consultation with Dr. Ananya Sharma is scheduled today at 02:00 PM in Room F-204.',   CURRENT_DATE, 'SCHEDULED'),
(5,  11, 7, 'Reminder: Your consultation with Dr. Vikram Patel is scheduled today at 09:40 AM in Room G-105.',    CURRENT_DATE, 'SCHEDULED'),
(6,  12, 1, 'Reminder: Your consultation with Dr. Meera Iyer is scheduled today at 03:00 PM in Room F-201.',      CURRENT_DATE, 'SCHEDULED'),
(7,  13, 4, 'Reminder: Your consultation with Dr. Kavita Nair is scheduled today at 12:00 PM in Room G-108.',     CURRENT_DATE, 'SCHEDULED'),
(8,  14, 1, 'Reminder: Your consultation with Dr. Rajesh Kulkarni is scheduled tomorrow at 09:40 AM in Room G-102.', DATEADD('DAY', 1, CURRENT_DATE), 'SCHEDULED'),
(9,  15, 8, 'Reminder: Your consultation with Dr. Ananya Sharma is scheduled tomorrow at 11:00 AM in Room F-204.',   DATEADD('DAY', 1, CURRENT_DATE), 'SCHEDULED'),
(10, 16, 7, 'Reminder: Your consultation with Dr. Meera Iyer is scheduled tomorrow at 03:40 PM in Room F-201.',      DATEADD('DAY', 1, CURRENT_DATE), 'SCHEDULED'),
(11, 17, 3, 'Reminder: Your consultation with Dr. Vikram Patel is scheduled in 2 days at 10:20 AM in Room G-105.',   DATEADD('DAY', 2, CURRENT_DATE), 'SCHEDULED'),
(12, 18, 2, 'Reminder: Your consultation with Dr. Arjun Deshmukh is scheduled in 3 days at 11:20 AM in Room F-207.', DATEADD('DAY', 3, CURRENT_DATE), 'SCHEDULED');

-- Advance identity sequences past explicit seeded IDs so new inserts never collide
ALTER TABLE Specialty    ALTER COLUMN specialty_id    RESTART WITH 7;
ALTER TABLE Doctor       ALTER COLUMN doctor_id       RESTART WITH 8;
ALTER TABLE Patient      ALTER COLUMN patient_id      RESTART WITH 9;
ALTER TABLE Appointment  ALTER COLUMN appointment_id  RESTART WITH 19;
ALTER TABLE Prescription ALTER COLUMN prescription_id RESTART WITH 5;
ALTER TABLE Medicine     ALTER COLUMN medicine_id     RESTART WITH 11;
ALTER TABLE Invoice      ALTER COLUMN invoice_id      RESTART WITH 19;
ALTER TABLE Payment      ALTER COLUMN payment_id      RESTART WITH 11;
ALTER TABLE Notification ALTER COLUMN notification_id RESTART WITH 13;
