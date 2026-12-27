package com.clinic.dao;

import com.clinic.model.Patient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.util.List;
import java.util.Optional;

@Repository
public class PatientDao {

    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<Patient> PATIENT_MAPPER = (rs, rowNum) -> {
        Date dob = rs.getDate("date_of_birth");
        return new Patient(
                rs.getInt("patient_id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("street"),
                rs.getString("city"),
                rs.getString("state"),
                rs.getString("postal_code"),
                dob != null ? dob.toLocalDate() : null,
                rs.getString("email"),
                rs.getString("phone")
        );
    };

    public PatientDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<Patient> findByEmail(String email) {
        String sql = "SELECT p.patient_id, p.first_name, p.last_name, p.street, p.city, p.state, "
                + "p.postal_code, p.date_of_birth, p.email, "
                + "(SELECT pp.phone FROM PatientPhone pp WHERE pp.patient_id = p.patient_id LIMIT 1) AS phone "
                + "FROM Patient p WHERE LOWER(p.email) = LOWER(?)";
        List<Patient> results = jdbcTemplate.query(sql, PATIENT_MAPPER, email);
        return results.stream().findFirst();
    }
}
