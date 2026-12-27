package com.clinic.dao;

import com.clinic.model.Medicine;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class MedicineDao {

    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<Medicine> MEDICINE_MAPPER = (rs, rowNum) -> new Medicine(
            rs.getInt("medicine_id"),
            rs.getString("medicine_name"),
            rs.getString("strength"),
            rs.getString("form"),
            rs.getBigDecimal("unit_price")
    );

    public MedicineDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Medicine> findAll() {
        String sql = "SELECT medicine_id, medicine_name, strength, form, unit_price "
                + "FROM Medicine ORDER BY medicine_name ASC";
        return jdbcTemplate.query(sql, MEDICINE_MAPPER);
    }
}
