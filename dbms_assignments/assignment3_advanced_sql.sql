-- ==============================================================================
-- DBMS ASSIGNMENT 3: Advanced SQL, Views, Triggers, Stored Procedures,
--                    SQL Injection Prevention & Normalization (Q1 & Q2)
-- Database: clinic_management (MySQL 8.0+)
-- Prerequisite: Import ../schema_and_seed.sql first.
-- Tip: To run end-to-end without stopping on the intentional negative tests
--      in Q1(d) and Q1(e), run: mysql --force -u root -p < assignment3_advanced_sql.sql
-- ==============================================================================

USE clinic_management;

-- ==============================================================================
-- Q1(a): INNER JOIN & LEFT JOIN (unmatched rows)
-- ==============================================================================

-- 1. Appointment INNER JOIN Patient (and Doctor/Specialty for readable output)
SELECT
    a.appointment_id,
    CONCAT(p.first_name, ' ', p.last_name) AS patient_name,
    p.city,
    CONCAT('Dr. ', d.first_name, ' ', d.last_name) AS doctor_name,
    a.start_time,
    a.status,
    a.reason
FROM Appointment a
INNER JOIN Patient p ON a.patient_id = p.patient_id
INNER JOIN Doctor d  ON a.doctor_id = d.doctor_id
ORDER BY a.start_time DESC;

-- 2. Doctor LEFT JOIN Appointment ... WHERE appointment_id IS NULL
-- Finds doctors who currently have zero appointments booked (returns Dr. Siddharth Rao).
SELECT
    d.doctor_id,
    CONCAT('Dr. ', d.first_name, ' ', d.last_name) AS doctor_name,
    s.specialty_name,
    d.room_number,
    d.consultation_fee
FROM Doctor d
LEFT JOIN Appointment a ON d.doctor_id = a.doctor_id
INNER JOIN Specialty s  ON d.specialty_id = s.specialty_id
WHERE a.appointment_id IS NULL;


-- ==============================================================================
-- Q1(b): Nested EXISTS Query & GROUP BY / HAVING Aggregation
-- ==============================================================================

-- 1. Nested EXISTS: Patients who currently have at least one UNPAID invoice
SELECT
    p.patient_id,
    CONCAT(p.first_name, ' ', p.last_name) AS patient_name,
    p.email,
    p.city
FROM Patient p
WHERE EXISTS (
    SELECT 1
    FROM Appointment a
    INNER JOIN Invoice i ON a.appointment_id = i.appointment_id
    WHERE a.patient_id = p.patient_id
      AND i.status = 'UNPAID'
)
ORDER BY p.patient_id;

-- 2. GROUP BY doctor_id with HAVING COUNT(*) >= 1
SELECT
    d.doctor_id,
    CONCAT('Dr. ', d.first_name, ' ', d.last_name) AS doctor_name,
    COUNT(a.appointment_id) AS total_non_cancelled_appointments,
    SUM(d.consultation_fee) AS gross_consultation_value
FROM Doctor d
INNER JOIN Appointment a ON d.doctor_id = a.doctor_id
WHERE a.status <> 'CANCELLED'
GROUP BY d.doctor_id, d.first_name, d.last_name
HAVING COUNT(a.appointment_id) >= 1
ORDER BY total_non_cancelled_appointments DESC;

/*
  EXPLANATION — WHERE vs. HAVING:
  - WHERE filters INDIVIDUAL ROWS *before* grouping/aggregation occurs.
    It cannot reference aggregate functions such as COUNT(), SUM(), or AVG().
    Above, WHERE a.status <> 'CANCELLED' discards cancelled rows first.
  - HAVING filters GROUPS *after* GROUP BY and aggregate computation complete.
    Above, HAVING COUNT(a.appointment_id) >= 1 keeps only doctor groups whose
    aggregated non-cancelled appointment count is at least 1.
*/


-- ==============================================================================
-- Q1(c): View Creation & Updatability Test
-- ==============================================================================

DROP VIEW IF EXISTS vw_receptionist_schedule;

CREATE VIEW vw_receptionist_schedule AS
SELECT
    a.appointment_id,
    CONCAT(p.first_name, ' ', p.last_name) AS patient_name,
    CONCAT('Dr. ', d.first_name, ' ', d.last_name) AS doctor_name,
    d.room_number,
    a.start_time,
    a.end_time,
    a.status,
    a.reason
FROM Appointment a
INNER JOIN Patient p ON a.patient_id = p.patient_id
INNER JOIN Doctor d  ON a.doctor_id = d.doctor_id;

-- Preview receptionist schedule
SELECT * FROM vw_receptionist_schedule ORDER BY start_time;

-- Test UPDATE through the view (updates a single base table: Appointment)
UPDATE vw_receptionist_schedule
SET reason = 'Lower back soreness (confirmed via phone check-in)'
WHERE appointment_id = 7;

-- Verify the underlying base table Appointment reflects the update
SELECT appointment_id, reason
FROM Appointment
WHERE appointment_id = 7;

-- Restore original seeded text so repeated lab runs stay clean
UPDATE vw_receptionist_schedule
SET reason = 'Lower back soreness from desk posture'
WHERE appointment_id = 7;

/*
  EXPLANATION — MySQL View Updatability:
  In MySQL, a view is updatable only when there is a 1:1 mapping between rows
  in the view and rows in the target base table. Therefore, vw_receptionist_schedule
  ALLOWS updating columns belonging to ONE base table at a time (e.g., Appointment.reason
  or Appointment.status) because it uses INNER JOIN without DISTINCT, GROUP BY, HAVING,
  UNION, LIMIT, aggregates, or subqueries in the SELECT list.

  It is NOT updatable for:
  1. Derived/computed columns such as patient_name or doctor_name (CONCAT expressions).
  2. A single UPDATE statement modifying columns from multiple base tables simultaneously
     (e.g., changing both Appointment.reason and Doctor.room_number in one UPDATE).
  3. Any view containing aggregates (COUNT/SUM), GROUP BY, DISTINCT, or UNION.
  4. Views defined with LEFT JOIN when attempting to update columns on the NULL-extended
     inner table.
*/


-- ==============================================================================
-- Q1(d): Assertion Equivalent & BEFORE INSERT Overlap-Prevention Trigger
-- ==============================================================================

/*
  Standard SQL-92 CREATE ASSERTION syntax (NOT supported by MySQL 8.0, hence implemented
  below using a BEFORE INSERT trigger with SIGNAL SQLSTATE '45000'):

  CREATE ASSERTION chk_no_doctor_slot_overlap
  CHECK (
      NOT EXISTS (
          SELECT 1
          FROM Appointment a1
          JOIN Appointment a2
            ON a1.doctor_id = a2.doctor_id
           AND a1.appointment_id < a2.appointment_id
           AND a1.status <> 'CANCELLED'
           AND a2.status <> 'CANCELLED'
           AND a1.start_time < a2.end_time
           AND a1.end_time > a2.start_time
      )
  );
*/

DROP TRIGGER IF EXISTS trg_prevent_slot_overlap;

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
           AND start_time >= DATE_SUB(NEW.start_time, INTERVAL 1 DAY)
           AND start_time < NEW.end_time
           AND end_time > NEW.start_time;

        IF v_overlap_count > 0 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Doctor already has an overlapping appointment in the requested time slot.';
        END IF;
    END IF;
END //

DELIMITER ;

-- Failing test INSERT (intentionally overlaps Appointment #7: Dr. 1 today 10:00-10:20)
-- Expected MySQL error: ERROR 1644 (45000): Doctor already has an overlapping appointment...
INSERT INTO Appointment (patient_id, doctor_id, start_time, end_time, status, reason)
VALUES (
    3,
    1,
    TIMESTAMP(CURDATE(), '10:10:00'),
    TIMESTAMP(CURDATE(), '10:30:00'),
    'BOOKED',
    'Intentional overlap test for Q1(d)'
);


-- ==============================================================================
-- Q1(e): Stored Procedure sp_book_appointment (Valid + Overlapping Tests)
-- ==============================================================================

DROP PROCEDURE IF EXISTS sp_book_appointment;

DELIMITER //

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

    INSERT INTO Appointment (patient_id, doctor_id, start_time, end_time, status, reason)
    VALUES (p_patient_id, p_doctor_id, p_start_time, p_end_time, 'BOOKED', p_reason);
    SET p_appointment_id = LAST_INSERT_ID();

    INSERT INTO Invoice (appointment_id, amount, status)
    VALUES (p_appointment_id, v_fee, 'UNPAID');
    SET p_invoice_id = LAST_INSERT_ID();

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

-- Test 1: VALID booking (Dr. Vikram Patel, 10 days from today at 10:00-10:20)
SET @appt_id = NULL, @inv_id = NULL, @notif_id = NULL;
CALL sp_book_appointment(
    1,
    3,
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 10 DAY), '10:00:00'),
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 10 DAY), '10:20:00'),
    'Annual wellness review via sp_book_appointment',
    @appt_id, @inv_id, @notif_id
);

SELECT @appt_id AS new_appointment_id, @inv_id AS new_invoice_id, @notif_id AS new_notification_id;
SELECT * FROM Invoice WHERE invoice_id = @inv_id;
SELECT * FROM Notification WHERE notification_id = @notif_id;

-- Test 2: OVERLAPPING booking (same doctor & time — rolled back atomically!)
-- Expected MySQL error: ERROR 1644 (45000): Doctor already has an overlapping appointment...
CALL sp_book_appointment(
    2,
    3,
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 10 DAY), '10:10:00'),
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 10 DAY), '10:30:00'),
    'Overlapping test — must fail and roll back',
    @appt_id_bad, @inv_id_bad, @notif_id_bad
);


-- ==============================================================================
-- Q1(f): SQL Injection Vulnerability & Prepared Statement Defense
-- ==============================================================================

/*
  UNSAFE VULNERABLE QUERY (NEVER USE STRING CONCATENATION!):
  Suppose user input is:  ' OR '1'='1
  Concatenating it produces:

      SELECT patient_id, first_name, last_name, email
      FROM Patient
      WHERE first_name = '' OR '1'='1';

  Because '1'='1' is ALWAYS TRUE, the WHERE clause matches EVERY row in Patient,
  exposing the entire patient directory (data breach / authentication bypass).
*/

-- SAFE REWRITE using PREPARE, EXECUTE ... USING, and DEALLOCATE PREPARE
PREPARE stmt_find_patient FROM
    'SELECT patient_id, first_name, last_name, email, city
     FROM Patient
     WHERE first_name = ?';

-- Test 1: Legitimate input -> returns Priya Deshpande
SET @search_name = 'Priya';
EXECUTE stmt_find_patient USING @search_name;

-- Test 2: SQL Injection payload -> treated strictly as literal string, returns 0 rows!
SET @search_name = ''' OR ''1''=''1';
EXECUTE stmt_find_patient USING @search_name;

DEALLOCATE PREPARE stmt_find_patient;

/*
  EXPLANATION — Why Prepared Statements Prevent SQL Injection:
  1. The database parses and compiles the SQL structure (AST) *before* binding parameters.
  2. The placeholder `?` can only accept a scalar data value — never SQL keywords,
     quotes that terminate a literal, or boolean expressions like OR '1'='1'.
  3. Thus the payload `' OR '1'='1` is compared verbatim against Patient.first_name
     and safely returns zero rows.
*/


-- ==============================================================================
-- Q2: Normalization (UNF -> 1NF -> 2NF -> 3NF -> BCNF -> 4NF) & EER Hierarchy
-- ==============================================================================

-- Q2(a): Flat denormalized demo table (6 rows showing insertion/update/deletion anomalies)
DROP TABLE IF EXISTS clinic_flat_demo;

CREATE TABLE clinic_flat_demo (
    appointment_id  INT,
    patient_name    VARCHAR(100),
    patient_phones  VARCHAR(100),    -- Multi-valued (violates 1NF!)
    patient_city    VARCHAR(60),
    doctor_name     VARCHAR(100),
    specialty_name  VARCHAR(80),
    specialty_desc  VARCHAR(200),    -- Transitive dependency: doctor -> specialty -> desc (violates 3NF!)
    room_number     VARCHAR(20),
    medicine_name   VARCHAR(80),     -- Repeating group / composite key partial dependency (violates 2NF!)
    unit_price      DECIMAL(10,2),
    consultation_fee DECIMAL(10,2)
) ENGINE=InnoDB;

INSERT INTO clinic_flat_demo VALUES
(101, 'Rahul Verma',    '9845011101, 9900111101', 'Bengaluru', 'Dr. Rajesh Kulkarni', 'Orthopedics', 'Bones, joints & spine care', 'G-102', 'Ibuprofen',   4.00, 700.00),
(101, 'Rahul Verma',    '9845011101, 9900111101', 'Bengaluru', 'Dr. Rajesh Kulkarni', 'Orthopedics', 'Bones, joints & spine care', 'G-102', 'Pantoprazole',9.00, 700.00),
(102, 'Aarav Mehta',    '9825033303',             'Ahmedabad', 'Dr. Ananya Sharma',   'Dermatology', 'Skin, hair & nail care',     'F-204', 'Cetirizine',  3.50, 650.00),
(103, 'Priya Deshpande','9822022202',             'Pune',      'Dr. Vikram Patel',    'General Med', 'Primary adult healthcare',   'G-105', 'Paracetamol', 2.50, 450.00),
(104, 'Karthik Iyer',   '9840066606',             'Chennai',   'Dr. Meera Iyer',      'Cardiology',  'Heart & vascular care',      'F-201', 'Atorvastatin',7.50, 800.00),
(105, 'Rahul Verma',    '9845011101, 9900111101', 'Bengaluru', 'Dr. Rajesh Kulkarni', 'Orthopedics', 'Bones, joints & spine care', 'G-102', 'Vitamin D3', 32.00, 700.00);

SELECT * FROM clinic_flat_demo;

/*
  ANOMALIES IN clinic_flat_demo:
  - Insertion Anomaly: Cannot register a new Doctor or Medicine until an appointment exists.
  - Update Anomaly: Changing Dr. Kulkarni's room_number or Orthopedics' specialty_desc
    requires updating 3 rows; missing one leaves inconsistent data.
  - Deletion Anomaly: Deleting Appointment 104 permanently erases Dr. Meera Iyer,
    Cardiology's description, and Atorvastatin's price.

  FUNCTIONAL DEPENDENCIES (FDs):
  - appointment_id -> patient_name, patient_city, doctor_name, consultation_fee
  - doctor_name -> specialty_name, room_number, consultation_fee
  - specialty_name -> specialty_desc
  - medicine_name -> unit_price
  - (appointment_id, medicine_name) -> row uniqueness (ignoring multi-valued phones)
*/

-- Q2(b) - 1NF: Eliminate repeating groups & make every attribute atomic (PatientPhone table).
-- Q2(c) - 2NF: Remove partial dependencies on composite key (appointment_id, medicine_name):
--              separate Medicine(medicine_id, name, unit_price) and Appointment(...) tables.
-- Q2(d) - 3NF / BCNF: Remove transitive dependencies (doctor -> specialty -> specialty_desc):
--              Specialty(specialty_id, specialty_name, description)
--              Doctor(doctor_id, ..., specialty_id FK, consultation_fee, room_number)
--              Patient(patient_id, ..., city, state, postal_code, date_of_birth, email)
--              PatientPhone(patient_id PK/FK, phone PK)
--              Appointment(appointment_id, patient_id FK, doctor_id FK, start_time, end_time, ...)
--              Prescription(prescription_id, appointment_id UNIQUE FK, ...)
--              PrescriptionItem(prescription_id PK/FK, item_no PK, medicine_id FK, ...)
--              Invoice(invoice_id, appointment_id UNIQUE FK, amount, status)
--              Payment(payment_id, invoice_id FK, amount, payment_method, reference_number)
--              Every determinant in every table is a superkey => BCNF achieved, lossless-join
--              and dependency-preserving!

-- Q2(e): 4NF Decomposition Example (Multi-Valued Dependencies)
-- Suppose a doctor independently holds multiple certifications AND speaks multiple languages:
--   doctor_id ->> certification
--   doctor_id ->> language_spoken
-- Storing both in one table DoctorSkill(doctor_id, certification, language_spoken) creates
-- redundant Cartesian rows. Decomposing into two 4NF tables eliminates the MVD redundancy:

DROP TABLE IF EXISTS DoctorCertification_4NF;
DROP TABLE IF EXISTS DoctorLanguage_4NF;

CREATE TABLE DoctorCertification_4NF (
    doctor_id     INT NOT NULL,
    certification VARCHAR(120) NOT NULL,
    PRIMARY KEY (doctor_id, certification),
    FOREIGN KEY (doctor_id) REFERENCES Doctor(doctor_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE DoctorLanguage_4NF (
    doctor_id       INT NOT NULL,
    language_spoken VARCHAR(50) NOT NULL,
    PRIMARY KEY (doctor_id, language_spoken),
    FOREIGN KEY (doctor_id) REFERENCES Doctor(doctor_id) ON DELETE CASCADE
) ENGINE=InnoDB;

INSERT INTO DoctorCertification_4NF VALUES
(1, 'Fellowship in Joint Replacement'),
(1, 'AO Trauma Basic Principles'),
(4, 'Fellowship in Preventive Cardiology'),
(4, 'Adult Echocardiography Board');

INSERT INTO DoctorLanguage_4NF VALUES
(1, 'English'), (1, 'Hindi'), (1, 'Marathi'),
(4, 'English'), (4, 'Tamil'), (4, 'Hindi');

SELECT * FROM DoctorCertification_4NF;
SELECT * FROM DoctorLanguage_4NF;

/*
  Q2(f): EER Specialization / Generalization Hierarchy Mapping
         Person (superclass: first_name, last_name, email, phone)
            ├── Doctor  (subclass: doctor_id, specialty_id, consultation_fee, room_number, ...)
            └── Patient (subclass: patient_id, street, city, state, postal_code, date_of_birth)

  Three Relational Mapping Options:
  1. Class-Table Inheritance (Joined): Person(person_id PK, ...), Doctor(person_id PK/FK, ...),
     Patient(person_id PK/FK, ...). Best normalization, zero NULLs, requires JOINs on every read.
  2. Single-Table Inheritance: Person(person_id, role, ...all Doctor+Patient cols...). Fast reads,
     no JOINs, but introduces many NULLable columns and weaker NOT NULL enforcement.
  3. Concrete-Table Inheritance (used in clinic_management): Separate Doctor and Patient tables
     each storing name/email directly. Matches the required 10-table schema with zero extra JOINs
     and clean constraints, while the Java OOP backend preserves the true IS-A hierarchy via
     `abstract class Person` -> `Doctor extends Person`, `Patient extends Person`.
*/
