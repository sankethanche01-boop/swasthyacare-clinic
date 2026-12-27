package com.clinic.dao;

import com.clinic.model.Invoice;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class InvoiceDao {

    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<Invoice> INVOICE_MAPPER = (rs, rowNum) -> {
        Timestamp issued = rs.getTimestamp("issued_at");
        return new Invoice(
                rs.getInt("invoice_id"),
                rs.getInt("appointment_id"),
                issued != null ? issued.toLocalDateTime() : null,
                rs.getBigDecimal("amount"),
                rs.getString("status")
        );
    };

    public InvoiceDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<Invoice> findByIdForUpdate(Integer invoiceId) {
        String sql = "SELECT invoice_id, appointment_id, issued_at, amount, status "
                + "FROM Invoice WHERE invoice_id = ? FOR UPDATE";
        List<Invoice> results = jdbcTemplate.query(sql, INVOICE_MAPPER, invoiceId);
        return results.stream().findFirst();
    }

    public int updateStatus(Integer invoiceId, String status) {
        String sql = "UPDATE Invoice SET status = ? WHERE invoice_id = ?";
        return jdbcTemplate.update(sql, status, invoiceId);
    }

    public Optional<Map<String, Object>> findReceiptContext(Integer invoiceId) {
        String sql = "SELECT CONCAT(p.first_name, ' ', p.last_name) AS patient_name, "
                + "CONCAT('Dr. ', d.first_name, ' ', d.last_name) AS doctor_name, "
                + "s.specialty_name, d.room_number, a.start_time "
                + "FROM Invoice i "
                + "INNER JOIN Appointment a ON i.appointment_id = a.appointment_id "
                + "INNER JOIN Patient p ON a.patient_id = p.patient_id "
                + "INNER JOIN Doctor d ON a.doctor_id = d.doctor_id "
                + "INNER JOIN Specialty s ON d.specialty_id = s.specialty_id "
                + "WHERE i.invoice_id = ?";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, invoiceId);
        return rows.stream().findFirst();
    }
}
