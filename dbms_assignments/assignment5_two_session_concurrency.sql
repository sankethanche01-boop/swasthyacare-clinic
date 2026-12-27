-- ==============================================================================
-- DBMS ASSIGNMENT 5 — Q6: Two-Session Concurrency Control Scenarios (MySQL 8.0)
-- Database: clinic_management
-- How to run: Open TWO separate MySQL sessions (Session A & Session B).
--             Execute ONLY the matching session's blocks in strict step order!
-- ==============================================================================

-- ==============================================================================
-- Q6(a): DIRTY READ — READ UNCOMMITTED vs. READ COMMITTED
-- ==============================================================================

-- ----- SESSION A (Writer) -----
USE clinic_management;
SELECT CONNECTION_ID() AS session_A_id;

-- [A1] Start transaction and temporarily update Invoice #10 amount to 9999.00 (DO NOT COMMIT!)
START TRANSACTION;
UPDATE Invoice SET amount = 9999.00 WHERE invoice_id = 10;
-- (Now run [B1] under READ UNCOMMITTED and [B2] under READ COMMITTED in Session B!)

-- [A2] Roll back the bogus change!
ROLLBACK;
SELECT invoice_id, amount AS session_A_after_rollback FROM Invoice WHERE invoice_id = 10;


-- ----- SESSION B (Reader) -----
USE clinic_management;
SELECT CONNECTION_ID() AS session_B_id;

-- [B1] Run under READ UNCOMMITTED while [A1] is still uncommitted:
-- RESULT: DIRTY READ! Session B sees 9999.00 even though Session A will ROLLBACK.
SET SESSION TRANSACTION ISOLATION LEVEL READ UNCOMMITTED;
START TRANSACTION;
SELECT invoice_id, amount AS dirty_read_amount_expected_9999 FROM Invoice WHERE invoice_id = 10;
COMMIT;

-- [B2] Repeat [A1] first, then run under READ COMMITTED:
-- RESULT: NO DIRTY READ! InnoDB returns the committed value (650.00).
SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;
START TRANSACTION;
SELECT invoice_id, amount AS clean_read_amount_expected_650 FROM Invoice WHERE invoice_id = 10;
COMMIT;


-- ==============================================================================
-- Q6(b): NON-REPEATABLE READ — READ COMMITTED vs. REPEATABLE READ
-- ==============================================================================

-- ----- PART 1: REPRODUCE under READ COMMITTED -----
-- [SESSION B — STEP 1] Read Dr. Patel's fee (450.00)
SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;
START TRANSACTION;
SELECT doctor_id, consultation_fee AS read_1_expected_450 FROM Doctor WHERE doctor_id = 3;

-- [SESSION A — STEP 2] Update Dr. Patel's fee to 550.00 and COMMIT
START TRANSACTION;
UPDATE Doctor SET consultation_fee = 550.00 WHERE doctor_id = 3;
COMMIT;

-- [SESSION B — STEP 3] Re-read inside the SAME transaction!
-- RESULT: NON-REPEATABLE READ! Same SELECT now returns 550.00 instead of 450.00.
SELECT doctor_id, consultation_fee AS read_2_non_repeatable_550 FROM Doctor WHERE doctor_id = 3;
COMMIT;

-- Reset fee back to 450.00
UPDATE Doctor SET consultation_fee = 450.00 WHERE doctor_id = 3;


-- ----- PART 2: PREVENT under REPEATABLE READ (MySQL InnoDB default) -----
-- [SESSION B — STEP 4] Read Dr. Patel's fee (450.00) — establishes MVCC snapshot
SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;
START TRANSACTION;
SELECT doctor_id, consultation_fee AS read_1_snapshot_450 FROM Doctor WHERE doctor_id = 3;

-- [SESSION A — STEP 5] Update Dr. Patel's fee to 550.00 and COMMIT
START TRANSACTION;
UPDATE Doctor SET consultation_fee = 550.00 WHERE doctor_id = 3;
COMMIT;

-- [SESSION B — STEP 6] Re-read inside the SAME transaction!
-- RESULT: REPEATABLE READ prevents anomaly — still reads consistent snapshot 450.00!
SELECT doctor_id, consultation_fee AS read_2_consistent_snapshot_450 FROM Doctor WHERE doctor_id = 3;
COMMIT;

-- Reset fee back to 450.00
UPDATE Doctor SET consultation_fee = 450.00 WHERE doctor_id = 3;


-- ==============================================================================
-- Q6(c): DEADLOCK REPRODUCTION (Two Rows Locked in Opposite Order)
-- ==============================================================================

-- ----- SESSION A -----
USE clinic_management;
SELECT CONNECTION_ID() AS session_A_deadlock_id;

-- [A1] Lock Invoice #7 first
START TRANSACTION;
SELECT invoice_id, amount FROM Invoice WHERE invoice_id = 7 FOR UPDATE;
-- (Pause here and run [B1] in Session B to lock Invoice #10!)

-- [A2] Now attempt to lock Invoice #10 (waits on Session B)
SELECT invoice_id, amount FROM Invoice WHERE invoice_id = 10 FOR UPDATE;
-- After [B2] executes, InnoDB deadlock detector rolls back one victim with:
--   ERROR 1213 (40001): Deadlock found when trying to get lock; try restarting transaction
UPDATE Invoice SET amount = amount + 50.00 WHERE invoice_id = 7;
COMMIT;


-- ----- SESSION B -----
USE clinic_management;
SELECT CONNECTION_ID() AS session_B_deadlock_id;

-- [B1] Lock Invoice #10 first (opposite order to Session A!)
START TRANSACTION;
SELECT invoice_id, amount FROM Invoice WHERE invoice_id = 10 FOR UPDATE;

-- [B2] Now attempt to lock Invoice #7 (completes wait-for cycle A -> B -> A => DEADLOCK!)
SELECT invoice_id, amount FROM Invoice WHERE invoice_id = 7 FOR UPDATE;
UPDATE Invoice SET amount = amount + 50.00 WHERE invoice_id = 10;
COMMIT;

/*
  DEADLOCK MITIGATION:
  Always acquire row locks in a consistent, canonical ascending key order
  (e.g., always lock lower invoice_id / doctor_id first). In the Spring Boot app,
  AppointmentDao always locks the Doctor row first before checking/inserting
  Appointment rows, guaranteeing zero circular waits between concurrent bookings.
*/

-- Reset Invoice #7 and #10 to clean seeded amounts after testing
UPDATE Invoice SET amount = 700.00 WHERE invoice_id = 7;
UPDATE Invoice SET amount = 650.00 WHERE invoice_id = 10;
