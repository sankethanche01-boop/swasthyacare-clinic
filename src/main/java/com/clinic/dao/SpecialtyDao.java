package com.clinic.dao;

import com.clinic.model.Specialty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class SpecialtyDao {

    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<Specialty> SPECIALTY_MAPPER = (rs, rowNum) -> new Specialty(
            rs.getInt("specialty_id"),
            rs.getString("specialty_name"),
            rs.getString("description")
    );

    public SpecialtyDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Specialty> findAll() {
        String sql = "SELECT specialty_id, specialty_name, description "
                + "FROM Specialty ORDER BY specialty_id";
        return jdbcTemplate.query(sql, SPECIALTY_MAPPER);
    }
}
