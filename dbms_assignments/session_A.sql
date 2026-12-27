-- ==============================================================================
-- Assignment 4 — Q3(f) : SESSION A (Run side-by-side with session_B.sql)
-- Purpose: (1) Reproduce a Lost Update on Invoice.amount
--          (2) Fix it with pessimistic row locking (SELECT ... FOR UPDATE)
-- ==============================================================================

USE clinic_management;
SELECT CONNECTION_ID() AS session_A_connection_id;

-- Verify starting value of Invoice #7 (Dr. Kulkarni, initially 700.00)
SELECT invoice_id, amount, status FROM Invoice WHERE invoice_id = 7;

-- ------------------------------------------------------------------------------
-- PART 1: REPRODUCING LOST UPDATE (NO ROW LOCK)
-- Follow the numbered steps strictly alternating between Session A and Session B.
-- ------------------------------------------------------------------------------

-- [STEP A1] Session A starts transaction and reads amount = 700.00
START TRANSACTION;
SELECT amount AS session_A_read_amount FROM Invoice WHERE invoice_id = 7;
-- (Now pause and run [STEP B1] in Session B!)

-- [STEP A2] Session A adds a Rs. 150 lab test fee based on stale 700 -> writes 850.00
UPDATE Invoice
SET amount = 850.00
WHERE invoice_id = 7;
COMMIT;
-- (Now run [STEP B2] in Session B! Session B writes 700 + 200 = 900.00 and OVERWRITES A's +150!)

-- [STEP A3] Check final value: 900.00 instead of expected 1050.00! Session A's update was LOST!
SELECT invoice_id, amount AS lost_update_result FROM Invoice WHERE invoice_id = 7;


-- ------------------------------------------------------------------------------
-- PART 2: FIXING LOST UPDATE WITH SELECT ... FOR UPDATE
-- First reset Invoice #7 back to 700.00 (run once from Session A).
-- ------------------------------------------------------------------------------
UPDATE Invoice SET amount = 700.00 WHERE invoice_id = 7;

-- [STEP A4] Session A acquires an exclusive row lock on Invoice #7
START TRANSACTION;
SELECT amount AS session_A_locked_read
FROM Invoice
WHERE invoice_id = 7
FOR UPDATE;
-- (Now run [STEP B4] in Session B — Session B will BLOCK waiting for A's lock!)

-- [STEP A5] Session A safely adds Rs. 150 -> writes 850.00 and releases lock on COMMIT
UPDATE Invoice
SET amount = amount + 150.00
WHERE invoice_id = 7;
COMMIT;
-- (Session B now unblocks, reads the fresh 850.00, adds Rs. 200 -> 1050.00, and commits!)

-- [STEP A6] Verify final value after Session B commits: EXPECTED 1050.00 (NO lost update!)
SELECT invoice_id, amount AS fixed_result_expected_1050 FROM Invoice WHERE invoice_id = 7;

-- Reset Invoice #7 back to original seed amount
UPDATE Invoice SET amount = 700.00 WHERE invoice_id = 7;
