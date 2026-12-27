-- ==============================================================================
-- SwasthyaCare Clinic — Non-Breaking Schema Upgrade (Auth, OTP & Prescription Files)
-- Database: clinic_management (MySQL 8.0+)
-- IMPORTANT: Run AFTER ../schema_and_seed.sql. Does NOT drop any existing tables!
-- ==============================================================================

USE clinic_management;

-- Helper procedure so re-running schema_update.sql is completely idempotent
DROP PROCEDURE IF EXISTS sp_add_col_if_missing;

DELIMITER //

CREATE PROCEDURE sp_add_col_if_missing(
    IN p_table  VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_def    VARCHAR(255)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name   = p_table
          AND column_name  = p_column
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_def);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

-- Exact non-breaking ALTER TABLE upgrades (executed safely if not already present)
--   ALTER TABLE Patient      ADD COLUMN password_hash VARCHAR(255) NULL;
--   ALTER TABLE Doctor       ADD COLUMN password_hash VARCHAR(255) NULL;
--   ALTER TABLE Prescription ADD COLUMN file_url      VARCHAR(255) NULL;
CALL sp_add_col_if_missing('Patient',      'password_hash', 'VARCHAR(255) NULL');
CALL sp_add_col_if_missing('Doctor',       'password_hash', 'VARCHAR(255) NULL');
CALL sp_add_col_if_missing('Prescription', 'file_url',      'VARCHAR(255) NULL');

DROP PROCEDURE IF EXISTS sp_add_col_if_missing;

-- Lightweight OTP verification table for Patient Registration
CREATE TABLE IF NOT EXISTS OtpVerification (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    identifier VARCHAR(120) NOT NULL,
    otp_code   VARCHAR(6)   NOT NULL,
    expires_at DATETIME     NOT NULL,
    verified   BOOLEAN      NOT NULL DEFAULT FALSE,
    INDEX idx_otp_identifier_exp (identifier, expires_at)
) ENGINE=InnoDB;

-- Default seeded password policy:
--   All seeded Doctors  -> doctor123  (salted BCrypt $2a$10$ hash)
--   All seeded Patients -> patient123 (salted BCrypt $2a$10$ hash)
-- Note: On Spring Boot startup, PasswordSeedInitializer automatically computes and
-- stores real salted BCrypt hashes using BCryptPasswordEncoder for any Doctor or
-- Patient row whose password_hash is NULL or empty, guaranteeing 100% verified hashes
-- for immediate out-of-the-box login without overwriting user-changed passwords.

SELECT 'schema_update.sql applied cleanly' AS status;
SELECT table_name, column_name, data_type
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND (
      (table_name = 'Patient'      AND column_name = 'password_hash') OR
      (table_name = 'Doctor'       AND column_name = 'password_hash') OR
      (table_name = 'Prescription' AND column_name = 'file_url')
  )
ORDER BY table_name;
