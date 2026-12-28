package com.clinic.dao;

import com.clinic.model.Payment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.Map;

@Repository
public class PaymentDao {

    private final JdbcTemplate jdbcTemplate;

    public PaymentDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Payment insertPayment(Payment payment) {
        String sql = "INSERT INTO Payment (invoice_id, paid_at, amount, payment_method, reference_number) "
                + "VALUES (?, ?, ?, ?, ?)";

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[]{"payment_id"});
            ps.setInt(1, payment.getInvoiceId());
            ps.setTimestamp(2, Timestamp.valueOf(payment.getPaidAt()));
            ps.setBigDecimal(3, payment.getAmount());
            ps.setString(4, payment.getPaymentMethod());
            ps.setString(5, payment.getReferenceNumber());
            return ps;
        }, keyHolder);

        Integer generatedId = extractKey(keyHolder, "payment_id");
        if (generatedId != null) {
            payment.setPaymentId(generatedId);
        }
        return payment;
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
        if (keyHolder.getKeyList().size() == 1) {
            Map<String, Object> row = keyHolder.getKeyList().get(0);
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(keyName)
                        && entry.getValue() instanceof Number num) {
                    return num.intValue();
                }
            }
        }
        return null;
    }
}
