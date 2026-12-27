-- ==============================================================================
-- DBMS ASSIGNMENT 4: Transactions, Locking, Bulk Seeding & Indexing (Q3 & Q4)
-- Database: clinic_management (MySQL 8.0+)
-- Prerequisite: Import ../schema_and_seed.sql first.
-- Companion files for Q3(f) two-session test: session_A.sql and session_B.sql
-- ==============================================================================

USE clinic_management;

-- ==============================================================================
-- Q3(b): ACID Transactions — COMMIT, ROLLBACK & SAVEPOINT
-- ==============================================================================

-- 1. Core Booking Transaction with COMMIT (persists atomically)
START TRANSACTION;

INSERT INTO Appointment (patient_id, doctor_id, start_time, end_time, status, reason)
VALUES (
    4,
    2,
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 14 DAY), '11:00:00'),
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 14 DAY), '11:20:00'),
    'BOOKED',
    'ACID COMMIT demo — dermatology check'
);
SET @tx_appt_id = LAST_INSERT_ID();

INSERT INTO Invoice (appointment_id, amount, status)
VALUES (@tx_appt_id, 650.00, 'UNPAID');

INSERT INTO Notification (appointment_id, patient_id, message, scheduled_date, status)
VALUES (
    @tx_appt_id,
    4,
    CONCAT('Reminder: Consultation with Dr. Ananya Sharma on ', DATE_ADD(CURDATE(), INTERVAL 14 DAY), ' at 11:00 AM in Room F-204.'),
    DATE_ADD(CURDATE(), INTERVAL 14 DAY),
    'SCHEDULED'
);

COMMIT;

-- Verify persisted rows
SELECT appointment_id, doctor_id, start_time, status, reason
FROM Appointment
WHERE appointment_id = @tx_appt_id;
SELECT invoice_id, appointment_id, amount, status
FROM Invoice
WHERE appointment_id = @tx_appt_id;


-- 2. Second run with ROLLBACK (SELECT before and after confirms Atomicity)
SELECT COUNT(*) AS count_before_rollback FROM Appointment;

START TRANSACTION;

INSERT INTO Appointment (patient_id, doctor_id, start_time, end_time, status, reason)
VALUES (
    5,
    6,
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 15 DAY), '15:00:00'),
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 15 DAY), '15:20:00'),
    'BOOKED',
    'ACID ROLLBACK demo — should never persist'
);
SET @rollback_appt_id = LAST_INSERT_ID();

INSERT INTO Invoice (appointment_id, amount, status)
VALUES (@rollback_appt_id, 600.00, 'UNPAID');

-- Visible inside the uncommitted transaction:
SELECT COUNT(*) AS count_inside_tx_before_rollback FROM Appointment;

ROLLBACK;

-- Back to exact prior count after ROLLBACK:
SELECT COUNT(*) AS count_after_rollback FROM Appointment;


-- 3. Multi-step transaction using SAVEPOINT & ROLLBACK TO SAVEPOINT
START TRANSACTION;

INSERT INTO Appointment (patient_id, doctor_id, start_time, end_time, status, reason)
VALUES (
    6,
    4,
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 16 DAY), '10:00:00'),
    TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 16 DAY), '10:20:00'),
    'BOOKED',
    'SAVEPOINT demo — cardiology follow-up'
);
SET @sp_appt_id = LAST_INSERT_ID();

INSERT INTO Invoice (appointment_id, amount, status)
VALUES (@sp_appt_id, 800.00, 'UNPAID');

SAVEPOINT sp_after_booking;

-- Simulate optional promotional/add-on notification insert that we decide to undo
INSERT INTO Notification (appointment_id, patient_id, message, scheduled_date, status)
VALUES (
    @sp_appt_id,
    6,
    'DRAFT/ERRONEOUS message that will be rolled back to savepoint',
    DATE_ADD(CURDATE(), INTERVAL 16 DAY),
    'SCHEDULED'
);

-- Undo only the work after sp_after_booking, keeping Appointment + Invoice intact!
ROLLBACK TO SAVEPOINT sp_after_booking;

-- Now insert the corrected notification and COMMIT the whole transaction
INSERT INTO Notification (appointment_id, patient_id, message, scheduled_date, status)
VALUES (
    @sp_appt_id,
    6,
    CONCAT('Reminder: Consultation with Dr. Meera Iyer on ', DATE_ADD(CURDATE(), INTERVAL 16 DAY), ' at 10:00 AM in Room F-201.'),
    DATE_ADD(CURDATE(), INTERVAL 16 DAY),
    'SCHEDULED'
);

COMMIT;

SELECT * FROM Notification WHERE appointment_id = @sp_appt_id;


-- ==============================================================================
-- Q3(f): Two-Session Lost Update Reproduction & SELECT ... FOR UPDATE Fix
-- ==============================================================================
/*
  Run the two companion scripts side-by-side in TWO separate MySQL sessions:
    - Terminal / Tab 1: dbms_assignments/session_A.sql
    - Terminal / Tab 2: dbms_assignments/session_B.sql
  Both start with SELECT CONNECTION_ID(); and walk step-by-step through:
    Part 1: Reproducing a Lost Update on Invoice.amount (without row locking).
    Part 2: Preventing the Lost Update using SELECT ... FOR UPDATE (pessimistic lock).
*/


-- ==============================================================================
-- Q4(a): Stored Procedure sp_seed_10k_appointments() (WHILE loop -> 10,000 rows)
-- ==============================================================================

DROP PROCEDURE IF EXISTS sp_seed_10k_appointments;

DELIMITER //

CREATE PROCEDURE sp_seed_10k_appointments()
BEGIN
    DECLARE v_i INT DEFAULT 0;
    DECLARE v_doc_id INT;
    DECLARE v_pat_id INT;
    DECLARE v_day_offset INT;
    DECLARE v_slot_idx INT;
    DECLARE v_start DATETIME;
    DECLARE v_end DATETIME;
    DECLARE v_reason VARCHAR(255);
    DECLARE v_status VARCHAR(20);

    -- Remove previous bulk-seeded rows if re-running this procedure
    DELETE FROM Appointment WHERE reason LIKE '[BULK-10K]%';

    -- Disable autocommit inside the bulk loop for fast InnoDB batch flushing
    SET @prev_autocommit = @@autocommit;
    SET autocommit = 0;

    WHILE v_i < 10000 DO
        -- Cycle across doctors 1..6 and patients 1..8
        SET v_doc_id = (v_i MOD 6) + 1;
        SET v_pat_id = (v_i MOD 8) + 1;

        -- Each doctor gets 24 distinct 20-minute slots per day (09:00 to 16:40)
        -- 10,000 rows / (6 doctors * 24 slots) = ~70 days starting 2025-01-01
        -- Zero overlap with trg_prevent_slot_overlap and zero conflict with live dates!
        SET v_slot_idx   = FLOOR(v_i / 6) MOD 24;
        SET v_day_offset = FLOOR(v_i / (6 * 24));

        SET v_start = DATE_ADD(
            TIMESTAMP(DATE_ADD('2025-01-01', INTERVAL v_day_offset DAY), '09:00:00'),
            INTERVAL (v_slot_idx * 20) MINUTE
        );
        SET v_end = DATE_ADD(v_start, INTERVAL 20 MINUTE);

        SET v_reason = CASE (v_i MOD 5)
            WHEN 0 THEN '[BULK-10K] Routine health checkup'
            WHEN 1 THEN '[BULK-10K] Follow-up consultation'
            WHEN 2 THEN '[BULK-10K] Seasonal fever assessment'
            WHEN 3 THEN '[BULK-10K] Lab report review'
            ELSE        '[BULK-10K] Preventive wellness screening'
        END;

        SET v_status = CASE (v_i MOD 10)
            WHEN 8 THEN 'CANCELLED'
            WHEN 9 THEN 'NO_SHOW'
            ELSE        'COMPLETED'
        END;

        INSERT INTO Appointment (patient_id, doctor_id, start_time, end_time, status, reason)
        VALUES (v_pat_id, v_doc_id, v_start, v_end, v_status, v_reason);

        SET v_i = v_i + 1;

        IF (v_i MOD 500) = 0 THEN
            COMMIT;
        END IF;
    END WHILE;

    COMMIT;
    SET autocommit = @prev_autocommit;

    SELECT COUNT(*) AS total_appointments_after_bulk_seed FROM Appointment;
END //

DELIMITER ;

-- Execute the 10,000-row seeding procedure
CALL sp_seed_10k_appointments();
ANALYZE TABLE Appointment;


-- ==============================================================================
-- Q4(b): EXPLAIN Before & After Indexing a Non-Key Column (`reason`)
-- ==============================================================================

-- Ensure clean state before running "before index" EXPLAIN
-- (If idx_appointment_reason already exists, drop it first manually or via dynamic SQL)
SET @drop_idx_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = 'clinic_management'
          AND table_name = 'Appointment'
          AND index_name = 'idx_appointment_reason'
    ),
    'DROP INDEX idx_appointment_reason ON Appointment',
    'SELECT ''idx_appointment_reason not present yet'' AS info'
);
PREPARE stmt_drop_idx FROM @drop_idx_sql;
EXECUTE stmt_drop_idx;
DEALLOCATE PREPARE stmt_drop_idx;

-- BEFORE index: Expect type = ALL (Full Table Scan, ~10,000+ rows examined)
EXPLAIN
SELECT appointment_id, doctor_id, patient_id, start_time, reason
FROM Appointment
WHERE reason = '[BULK-10K] Lab report review';

-- Create B-Tree secondary index on non-key column `reason`
CREATE INDEX idx_appointment_reason ON Appointment(reason);
ANALYZE TABLE Appointment;

-- AFTER index: Expect type = ref, key = idx_appointment_reason (~2,000 rows vs full scan)
EXPLAIN
SELECT appointment_id, doctor_id, patient_id, start_time, reason
FROM Appointment
WHERE reason = '[BULK-10K] Lab report review';


-- ==============================================================================
-- Q4(c): Index-Defeating Query (Leading Wildcard LIKE '%check%')
-- ==============================================================================

-- Leading wildcard '%' prevents B-Tree left-to-right binary search, forcing type = ALL!
EXPLAIN
SELECT appointment_id, doctor_id, start_time, reason
FROM Appointment
WHERE reason LIKE '%check%';

/*
  Other common index-defeating anti-pattern (bonus demonstration):
  Wrapping the indexed column in a function defeats idx_appointment_doctor_time:
    EXPLAIN SELECT * FROM Appointment WHERE DATE(start_time) = '2025-01-15';
  Fix: Use a sargable half-open range instead:
    WHERE start_time >= '2025-01-15 00:00:00' AND start_time < '2025-01-16 00:00:00'
*/


-- ==============================================================================
-- Q4(e): Composite Index Leftmost-Prefix Rule on idx_appointment_doctor_time
--        Index definition: INDEX idx_appointment_doctor_time (doctor_id, start_time)
-- ==============================================================================

-- Query 1: Leading column ONLY (doctor_id) -> USES idx_appointment_doctor_time (type = ref)
EXPLAIN
SELECT appointment_id, doctor_id, start_time, status
FROM Appointment
WHERE doctor_id = 1;

-- Query 2: BOTH columns in order (doctor_id + start_time range) -> USES idx_appointment_doctor_time (type = range)
EXPLAIN
SELECT appointment_id, doctor_id, start_time, status
FROM Appointment
WHERE doctor_id = 1
  AND start_time >= '2025-02-01 09:00:00'
  AND start_time <  '2025-02-05 17:00:00';

-- Query 3: Non-leading column ONLY (start_time without doctor_id)
-- Violates the leftmost-prefix rule -> CANNOT use idx_appointment_doctor_time for lookup (type = ALL)!
EXPLAIN
SELECT appointment_id, doctor_id, start_time, status
FROM Appointment
WHERE start_time = '2025-02-01 10:00:00';

/*
  CONCLUSION (Leftmost-Prefix Rule):
  A B-Tree composite index on (doctor_id, start_time) sorts rows primarily by doctor_id
  and secondarily by start_time within each doctor. Therefore MySQL can navigate the
  index tree when queries filter on:
    - (doctor_id)                    -> YES
    - (doctor_id, start_time)        -> YES
    - (start_time) alone             -> NO (cannot skip the leading doctor_id column)
*/
