-- ==============================================================================
-- Assignment 4 — Q3(f) : SESSION B (Run side-by-side with session_A.sql)
-- Purpose: (1) Reproduce a Lost Update on Invoice.amount
--          (2) Fix it with pessimistic row locking (SELECT ... FOR UPDATE)
-- ==============================================================================

USE clinic_management;
SELECT CONNECTION_ID() AS session_B_connection_id;

-- ------------------------------------------------------------------------------
-- PART 1: REPRODUCING LOST UPDATE (NO ROW LOCK)
-- ------------------------------------------------------------------------------

-- [STEP B1] Run AFTER [STEP A1]: Session B also reads stale amount = 700.00
START TRANSACTION;
SELECT amount AS session_B_read_amount FROM Invoice WHERE invoice_id = 7;
-- (Now switch to Session A and run [STEP A2]!)

-- [STEP B2] Run AFTER [STEP A2]: Session B adds Rs. 200 X-ray fee to stale 700 -> writes 900.00!
-- This silently overwrites Session A's +150 lab test fee!
UPDATE Invoice
SET amount = 900.00
WHERE invoice_id = 7;
COMMIT;
-- (Now check [STEP A3] in Session A — Rs. 150 was LOST!)


-- ------------------------------------------------------------------------------
-- PART 2: FIXING LOST UPDATE WITH SELECT ... FOR UPDATE
-- ------------------------------------------------------------------------------

-- [STEP B4] Run AFTER [STEP A4] (while Session A has not committed yet):
-- Notice how this statement WAITS (blocks) until Session A executes [STEP A5] COMMIT!
START TRANSACTION;
SELECT amount AS session_B_locked_read_after_A
FROM Invoice
WHERE invoice_id = 7
FOR UPDATE;

-- Once unblocked, Session B sees 850.00 and adds Rs. 200 -> 1050.00!
UPDATE Invoice
SET amount = amount + 200.00
WHERE invoice_id = 7;
COMMIT;

-- Check final value: 1050.00 (both updates preserved!)
SELECT invoice_id, amount AS fixed_result_expected_1050 FROM Invoice WHERE invoice_id = 7;
