package com.clinic.dao;

import com.clinic.model.Doctor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class DoctorDao {

    private final JdbcTemplate jdbcTemplate;

    private static final String BASE_SELECT =
            "SELECT d.doctor_id, d.first_name, d.last_name, d.phone, d.email, "
                    + "d.specialty_id, s.specialty_name, d.consultation_fee, d.active, "
                    + "d.room_number, d.image_url, d.qualification, d.experience_years, d.bio "
                    + "FROM Doctor d "
                    + "INNER JOIN Specialty s ON d.specialty_id = s.specialty_id ";

    private static final RowMapper<Doctor> DOCTOR_MAPPER = (rs, rowNum) -> new Doctor(
            rs.getInt("doctor_id"),
            rs.getString("first_name"),
            rs.getString("last_name"),
            rs.getString("phone"),
            rs.getString("email"),
            rs.getInt("specialty_id"),
            rs.getString("specialty_name"),
            rs.getBigDecimal("consultation_fee"),
            rs.getString("room_number"),
            rs.getString("image_url"),
            rs.getString("qualification"),
            (Integer) rs.getObject("experience_years"),
            rs.getString("bio"),
            rs.getBoolean("active")
    );

    public DoctorDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Doctor> findDoctors(Integer specialtyId, String search) {
        StringBuilder sql = new StringBuilder(BASE_SELECT).append("WHERE d.active = TRUE ");
        List<Object> params = new ArrayList<>();

        if (specialtyId != null) {
            sql.append("AND d.specialty_id = ? ");
            params.add(specialtyId);
        }

        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim() + "%";
            sql.append("AND (CONCAT(d.first_name, ' ', d.last_name) LIKE ? ")
                    .append("OR s.specialty_name LIKE ? ")
                    .append("OR COALESCE(d.qualification, '') LIKE ? ")
                    .append("OR COALESCE(d.bio, '') LIKE ?) ");
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }

        sql.append("ORDER BY d.doctor_id");
        return jdbcTemplate.query(sql.toString(), DOCTOR_MAPPER, params.toArray());
    }

    public Optional<Doctor> findById(Integer doctorId) {
        String sql = BASE_SELECT + "WHERE d.doctor_id = ?";
        List<Doctor> results = jdbcTemplate.query(sql, DOCTOR_MAPPER, doctorId);
        return results.stream().findFirst();
    }
}
