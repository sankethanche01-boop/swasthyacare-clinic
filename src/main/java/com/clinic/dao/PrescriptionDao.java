package com.clinic.dao;

import com.clinic.dto.PrescriptionMedicineItem;
import com.clinic.dto.PrescriptionView;
import com.clinic.exception.ForbiddenException;
import com.clinic.exception.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class PrescriptionDao {

    private final JdbcTemplate jdbcTemplate;

    public PrescriptionDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<Map<String, Object>> findAppointmentOwner(Integer appointmentId) {
        String sql = "SELECT appointment_id, doctor_id, patient_id, status FROM Appointment WHERE appointment_id = ?";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, appointmentId);
        return rows.stream().findFirst();
    }

    @Transactional
    public PrescriptionView upsertPrescriptionAndCompleteAppointment(
            Integer appointmentId,
            Integer doctorId,
            String diagnosis,
            String notes,
            String uploadedFileUrl,
            List<PrescriptionMedicineItem> items
    ) {
        Map<String, Object> appt = findAppointmentOwner(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));

        Integer owningDoctorId = ((Number) appt.get("doctor_id")).intValue();
        if (!owningDoctorId.equals(doctorId)) {
            throw new ForbiddenException("You can only write prescriptions for your own appointments.");
        }

        // Check if a prescription already exists for this appointment (UNIQUE appointment_id)
        List<Integer> existingIds = jdbcTemplate.query(
                "SELECT prescription_id FROM Prescription WHERE appointment_id = ?",
                (rs, rowNum) -> rs.getInt("prescription_id"),
                appointmentId
        );

        int prescriptionId;
        if (existingIds.isEmpty()) {
            String insertSql = "INSERT INTO Prescription (appointment_id, diagnosis, notes, file_url, prescribed_at) "
                    + "VALUES (?, ?, ?, ?, NOW())";
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(con -> {
                PreparedStatement ps = con.prepareStatement(insertSql, new String[]{"prescription_id"});
                ps.setInt(1, appointmentId);
                ps.setString(2, diagnosis);
                ps.setString(3, notes);
                ps.setString(4, uploadedFileUrl);
                return ps;
            }, keyHolder);
            Integer generatedId = extractKey(keyHolder, "prescription_id");
            if (generatedId == null) {
                throw new IllegalStateException("Failed to create prescription record.");
            }
            prescriptionId = generatedId;
        } else {
            prescriptionId = existingIds.get(0);
            if (uploadedFileUrl != null) {
                jdbcTemplate.update(
                        "UPDATE Prescription SET diagnosis = ?, notes = ?, file_url = ?, prescribed_at = NOW() "
                                + "WHERE prescription_id = ?",
                        diagnosis, notes, uploadedFileUrl, prescriptionId
                );
            } else {
                jdbcTemplate.update(
                        "UPDATE Prescription SET diagnosis = ?, notes = ?, prescribed_at = NOW() "
                                + "WHERE prescription_id = ?",
                        diagnosis, notes, prescriptionId
                );
            }
            jdbcTemplate.update("DELETE FROM PrescriptionItem WHERE prescription_id = ?", prescriptionId);
        }

        // Save medicines with sequential item_no per prescription
        if (items != null && !items.isEmpty()) {
            String insertItemSql = "INSERT INTO PrescriptionItem "
                    + "(prescription_id, item_no, medicine_id, dosage, frequency, duration_days, quantity) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)";
            int itemNo = 1;
            for (PrescriptionMedicineItem item : items) {
                jdbcTemplate.update(
                        insertItemSql,
                        prescriptionId,
                        itemNo++,
                        item.getMedicineId(),
                        item.getDosage(),
                        item.getFrequency(),
                        item.getDurationDays(),
                        item.getQuantity()
                );
            }
        }

        // Automatically transition appointment status to COMPLETED
        jdbcTemplate.update(
                "UPDATE Appointment SET status = 'COMPLETED' WHERE appointment_id = ?",
                appointmentId
        );

        return findByAppointmentId(appointmentId)
                .orElseThrow(() -> new IllegalStateException("Unable to load saved prescription."));
    }

    public Optional<PrescriptionView> findByAppointmentId(Integer appointmentId) {
        String headerSql = "SELECT pr.prescription_id, pr.appointment_id, pr.diagnosis, pr.notes, "
                + "pr.file_url, pr.prescribed_at, "
                + "CONCAT('Dr. ', d.first_name, ' ', d.last_name) AS doctor_name, "
                + "s.specialty_name, d.room_number, "
                + "CONCAT(p.first_name, ' ', p.last_name) AS patient_name, p.email AS patient_email, "
                + "a.start_time "
                + "FROM Prescription pr "
                + "INNER JOIN Appointment a ON pr.appointment_id = a.appointment_id "
                + "INNER JOIN Doctor d ON a.doctor_id = d.doctor_id "
                + "INNER JOIN Specialty s ON d.specialty_id = s.specialty_id "
                + "INNER JOIN Patient p ON a.patient_id = p.patient_id "
                + "WHERE pr.appointment_id = ?";

        List<PrescriptionView> headers = jdbcTemplate.query(headerSql, (rs, rowNum) -> {
            PrescriptionView view = new PrescriptionView();
            view.setPrescriptionId(rs.getInt("prescription_id"));
            view.setAppointmentId(rs.getInt("appointment_id"));
            view.setDiagnosis(rs.getString("diagnosis"));
            view.setNotes(rs.getString("notes"));
            view.setFileUrl(rs.getString("file_url"));
            Timestamp prescribedAt = rs.getTimestamp("prescribed_at");
            view.setPrescribedAt(prescribedAt != null ? prescribedAt.toLocalDateTime() : null);
            view.setDoctorName(rs.getString("doctor_name"));
            view.setSpecialtyName(rs.getString("specialty_name"));
            view.setRoomNumber(rs.getString("room_number"));
            view.setPatientName(rs.getString("patient_name"));
            view.setPatientEmail(rs.getString("patient_email"));
            Timestamp start = rs.getTimestamp("start_time");
            view.setAppointmentStartTime(start != null ? start.toLocalDateTime() : null);
            return view;
        }, appointmentId);

        if (headers.isEmpty()) {
            return Optional.empty();
        }

        PrescriptionView view = headers.get(0);

        String itemsSql = "SELECT pi.item_no, pi.medicine_id, m.medicine_name, m.strength, m.form, "
                + "m.unit_price, pi.dosage, pi.frequency, pi.duration_days, pi.quantity "
                + "FROM PrescriptionItem pi "
                + "INNER JOIN Medicine m ON pi.medicine_id = m.medicine_id "
                + "WHERE pi.prescription_id = ? "
                + "ORDER BY pi.item_no ASC";

        List<PrescriptionMedicineItem> items = jdbcTemplate.query(itemsSql, (rs, rowNum) -> {
            PrescriptionMedicineItem item = new PrescriptionMedicineItem();
            item.setItemNo(rs.getInt("item_no"));
            item.setMedicineId(rs.getInt("medicine_id"));
            item.setMedicineName(rs.getString("medicine_name"));
            item.setStrength(rs.getString("strength"));
            item.setForm(rs.getString("form"));
            item.setUnitPrice(rs.getBigDecimal("unit_price"));
            item.setDosage(rs.getString("dosage"));
            item.setFrequency(rs.getString("frequency"));
            item.setDurationDays(rs.getInt("duration_days"));
            item.setQuantity(rs.getInt("quantity"));
            return item;
        }, view.getPrescriptionId());

        view.setItems(items);
        return Optional.of(view);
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
