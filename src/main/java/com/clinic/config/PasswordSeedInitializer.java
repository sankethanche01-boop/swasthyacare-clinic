package com.clinic.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Ensures seeded Doctors and Patients have genuine salted BCrypt password hashes
 * immediately on startup (only updates NULL or blank password_hash rows) and creates
 * the local uploads/prescriptions directory if missing.
 */
@Component
public class PasswordSeedInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PasswordSeedInitializer.class);

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final String defaultDoctorPassword;
    private final String defaultPatientPassword;
    private final String prescriptionsDir;

    public PasswordSeedInitializer(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            @Value("${clinic.auth.default-doctor-password:doctor123}") String defaultDoctorPassword,
            @Value("${clinic.auth.default-patient-password:patient123}") String defaultPatientPassword,
            @Value("${clinic.uploads.prescriptions-dir:uploads/prescriptions}") String prescriptionsDir
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.defaultDoctorPassword = defaultDoctorPassword;
        this.defaultPatientPassword = defaultPatientPassword;
        this.prescriptionsDir = prescriptionsDir;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            Path dir = Paths.get(prescriptionsDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            log.info("Prescription uploads directory ready: {}", dir);
        } catch (Exception ex) {
            log.warn("Could not initialize uploads directory {}: {}", prescriptionsDir, ex.getMessage());
        }

        try {
            String docHash = passwordEncoder.encode(defaultDoctorPassword);
            int updatedDocs = jdbcTemplate.update(
                    "UPDATE Doctor SET password_hash = ? WHERE password_hash IS NULL OR password_hash = ''",
                    docHash
            );
            String patHash = passwordEncoder.encode(defaultPatientPassword);
            int updatedPats = jdbcTemplate.update(
                    "UPDATE Patient SET password_hash = ? WHERE password_hash IS NULL OR password_hash = ''",
                    patHash
            );
            if (updatedDocs > 0 || updatedPats > 0) {
                log.info("Seeded BCrypt default passwords for {} doctor(s) and {} patient(s).", updatedDocs, updatedPats);
            }
        } catch (Exception ex) {
            log.warn("Default password seeding skipped (ensure schema_update.sql has been imported): {}", ex.getMessage());
        }
    }
}
