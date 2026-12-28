package com.clinic.dao;

import com.clinic.dto.AuthUser;
import com.clinic.dto.RegisterPatientRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class AuthDao {

    public record AuthRecord(AuthUser user, String passwordHash) {
    }

    private final JdbcTemplate jdbcTemplate;

    public AuthDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void saveOtp(String identifier, String otpCode, LocalDateTime expiresAt) {
        String sql = "INSERT INTO OtpVerification (identifier, otp_code, expires_at, verified) "
                + "VALUES (?, ?, ?, FALSE)";
        jdbcTemplate.update(sql, identifier, otpCode, Timestamp.valueOf(expiresAt));
    }

    /**
     * Checks for a matching unexpired, unverified OTP for either the provided phone or email
     * identifier and marks it verified atomically.
     */
    public boolean verifyAndConsumeOtp(String emailNorm, String phoneDigits, String otpCode) {
        String last10 = phoneDigits.length() >= 10 ? phoneDigits.substring(phoneDigits.length() - 10) : phoneDigits;

        String findSql = "SELECT id FROM OtpVerification "
                + "WHERE verified = FALSE "
                + "  AND expires_at >= NOW() "
                + "  AND otp_code = ? "
                + "  AND (LOWER(identifier) = LOWER(?) OR identifier = ? OR identifier = ?) "
                + "ORDER BY id DESC "
                + "LIMIT 1";

        List<Integer> ids = jdbcTemplate.query(
                findSql,
                (rs, rowNum) -> rs.getInt("id"),
                otpCode,
                emailNorm,
                phoneDigits,
                last10
        );
        if (ids.isEmpty()) {
            return false;
        }
        jdbcTemplate.update("UPDATE OtpVerification SET verified = TRUE WHERE id = ?", ids.get(0));
        return true;
    }

    public boolean patientEmailExists(String email) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM Patient WHERE LOWER(email) = LOWER(?)",
                Integer.class,
                email
        );
        return count != null && count > 0;
    }

    public boolean patientPhoneExists(String phone) {
        String digits = phone.replaceAll("\\D", "");
        String last10 = digits.length() >= 10 ? digits.substring(digits.length() - 10) : digits;
        if (last10.isEmpty()) {
            return false;
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM PatientPhone "
                        + "WHERE phone = ? "
                        + "   OR REPLACE(REPLACE(REPLACE(phone, ' ', ''), '-', ''), '+', '') LIKE ?",
                Integer.class,
                phone.trim(),
                "%" + last10
        );
        return count != null && count > 0;
    }

    public AuthUser insertPatientWithPhone(
            RegisterPatientRequest req,
            String firstName,
            String lastName,
            String normalizedEmail,
            String passwordHash
    ) {
        String insertPatientSql = "INSERT INTO Patient "
                + "(first_name, last_name, city, date_of_birth, email, password_hash) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(insertPatientSql, new String[]{"patient_id"});
            ps.setString(1, firstName);
            ps.setString(2, lastName);
            ps.setString(3, (req.getCity() == null || req.getCity().isBlank()) ? null : req.getCity().trim());
            ps.setDate(4, Date.valueOf(req.getDateOfBirth()));
            ps.setString(5, normalizedEmail);
            ps.setString(6, passwordHash);
            return ps;
        }, keyHolder);

        Integer generatedId = extractKey(keyHolder, "patient_id");
        if (generatedId == null) {
            throw new IllegalStateException("Could not create patient account.");
        }
        int patientId = generatedId;

        String trimmedPhone = req.getPhone().trim();
        Integer phoneExists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM PatientPhone WHERE patient_id = ? AND phone = ?",
                Integer.class,
                patientId,
                trimmedPhone
        );
        if (phoneExists == null || phoneExists == 0) {
            jdbcTemplate.update(
                    "INSERT INTO PatientPhone (patient_id, phone) VALUES (?, ?)",
                    patientId,
                    trimmedPhone
            );
        }

        AuthUser user = new AuthUser();
        user.setId(patientId);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setName((firstName + " " + lastName).trim());
        user.setEmail(normalizedEmail);
        user.setPhone(req.getPhone().trim());
        user.setRole("PATIENT");
        return user;
    }

    public Optional<AuthRecord> findPatientByIdentifier(String identifier) {
        String trimmed = identifier.trim();
        String digits = trimmed.replaceAll("\\D", "");
        boolean isPhoneLike = digits.length() >= 10 && !trimmed.contains("@");
        String phoneSuffix = isPhoneLike ? "%" + digits.substring(digits.length() - 10) : "__NO_PHONE_MATCH__";

        String sql = "SELECT DISTINCT p.patient_id, p.first_name, p.last_name, p.email, p.password_hash, "
                + "(SELECT pp2.phone FROM PatientPhone pp2 WHERE pp2.patient_id = p.patient_id LIMIT 1) AS phone "
                + "FROM Patient p "
                + "LEFT JOIN PatientPhone pp ON p.patient_id = pp.patient_id "
                + "WHERE LOWER(p.email) = LOWER(?) "
                + "   OR pp.phone = ? "
                + "   OR REPLACE(REPLACE(REPLACE(COALESCE(pp.phone, ''), ' ', ''), '-', ''), '+', '') LIKE ? "
                + "LIMIT 1";

        List<AuthRecord> rows = jdbcTemplate.query(sql, (rs, rowNum) -> {
            AuthUser user = new AuthUser();
            user.setId(rs.getInt("patient_id"));
            user.setFirstName(rs.getString("first_name"));
            user.setLastName(rs.getString("last_name"));
            user.setName((rs.getString("first_name") + " " + rs.getString("last_name")).trim());
            user.setEmail(rs.getString("email"));
            user.setPhone(rs.getString("phone"));
            user.setRole("PATIENT");
            return new AuthRecord(user, rs.getString("password_hash"));
        }, trimmed, trimmed, phoneSuffix);

        return rows.stream().findFirst();
    }

    public Optional<AuthRecord> findDoctorByIdentifier(String identifier) {
        String trimmed = identifier.trim();
        String digits = trimmed.replaceAll("\\D", "");
        boolean isPhoneLike = digits.length() >= 10 && !trimmed.contains("@");
        String phoneSuffix = isPhoneLike ? "%" + digits.substring(digits.length() - 10) : "__NO_PHONE_MATCH__";

        String sql = "SELECT d.doctor_id, d.first_name, d.last_name, d.email, d.phone, d.password_hash, "
                + "s.specialty_name, d.room_number "
                + "FROM Doctor d "
                + "INNER JOIN Specialty s ON d.specialty_id = s.specialty_id "
                + "WHERE d.active = TRUE "
                + "  AND (LOWER(d.email) = LOWER(?) "
                + "       OR d.phone = ? "
                + "       OR REPLACE(REPLACE(REPLACE(COALESCE(d.phone, ''), ' ', ''), '-', ''), '+', '') LIKE ?) "
                + "LIMIT 1";

        List<AuthRecord> rows = jdbcTemplate.query(sql, (rs, rowNum) -> {
            AuthUser user = new AuthUser();
            user.setId(rs.getInt("doctor_id"));
            user.setFirstName(rs.getString("first_name"));
            user.setLastName(rs.getString("last_name"));
            user.setName("Dr. " + (rs.getString("first_name") + " " + rs.getString("last_name")).trim());
            user.setEmail(rs.getString("email"));
            user.setPhone(rs.getString("phone"));
            user.setRole("DOCTOR");
            user.setSpecialtyName(rs.getString("specialty_name"));
            user.setRoomNumber(rs.getString("room_number"));
            return new AuthRecord(user, rs.getString("password_hash"));
        }, trimmed, trimmed, phoneSuffix);

        return rows.stream().findFirst();
    }

    private Integer extractKey(KeyHolder keyHolder, String keyName) {
        Map<String, Object> keys = keyHolder.getKeys();
        if (keys != null && !keys.isEmpty()) {
            for (Map.Entry<String, Object> entry : keys.entrySet()) {
                if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(keyName)
                        && entry.getValue() instanceof Number num) {
                    return num.intValue();
                }
            }
            if (keys.size() == 1) {
                Object only = keys.values().iterator().next();
                if (only instanceof Number num) {
                    return num.intValue();
                }
            }
        }
        return null;
    }
}
