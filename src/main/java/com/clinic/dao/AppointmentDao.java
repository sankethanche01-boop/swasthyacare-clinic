package com.clinic.dao;

import com.clinic.dto.BookingRequest;
import com.clinic.dto.BookingResponse;
import com.clinic.dto.DoctorAppointmentView;
import com.clinic.dto.PatientAppointmentView;
import com.clinic.exception.ResourceNotFoundException;
import com.clinic.exception.SlotAlreadyBookedException;
import com.clinic.model.Appointment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Repository
public class AppointmentDao {

    private static final Logger log = LoggerFactory.getLogger(AppointmentDao.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<Appointment> APPOINTMENT_MAPPER = (rs, rowNum) -> {
        Timestamp created = rs.getTimestamp("created_at");
        return new Appointment(
                rs.getInt("appointment_id"),
                rs.getInt("patient_id"),
                rs.getInt("doctor_id"),
                rs.getTimestamp("start_time").toLocalDateTime(),
                rs.getTimestamp("end_time").toLocalDateTime(),
                rs.getString("status"),
                rs.getString("reason"),
                created != null ? created.toLocalDateTime() : null
        );
    };

    private static final String PATIENT_APPT_BASE_SELECT =
            "SELECT a.appointment_id, a.start_time, a.end_time, a.status AS appointment_status, a.reason, "
                    + "CONCAT(p.first_name, ' ', p.last_name) AS patient_name, p.email AS patient_email, "
                    + "CONCAT('Dr. ', d.first_name, ' ', d.last_name) AS doctor_name, "
                    + "s.specialty_name, d.room_number, d.image_url, "
                    + "i.invoice_id, i.amount, i.status AS invoice_status, "
                    + "pay.payment_method, pay.reference_number, pay.paid_at, "
                    + "n.notification_id, n.message AS notification_message, "
                    + "n.scheduled_date AS notification_date, n.status AS notification_status, "
                    + "pr.prescription_id, pr.diagnosis, pr.file_url AS prescription_file_url "
                    + "FROM Patient p "
                    + "INNER JOIN Appointment a ON p.patient_id = a.patient_id "
                    + "INNER JOIN Doctor d ON a.doctor_id = d.doctor_id "
                    + "INNER JOIN Specialty s ON d.specialty_id = s.specialty_id "
                    + "LEFT JOIN Invoice i ON a.appointment_id = i.appointment_id "
                    + "LEFT JOIN Payment pay ON pay.payment_id = ("
                    + "    SELECT MAX(p2.payment_id) FROM Payment p2 WHERE p2.invoice_id = i.invoice_id"
                    + ") "
                    + "LEFT JOIN Notification n ON n.notification_id = ("
                    + "    SELECT MAX(n2.notification_id) FROM Notification n2 WHERE n2.appointment_id = a.appointment_id"
                    + ") "
                    + "LEFT JOIN Prescription pr ON a.appointment_id = pr.appointment_id ";

    private static final RowMapper<PatientAppointmentView> PATIENT_APPT_MAPPER = (rs, rowNum) -> {
        PatientAppointmentView view = new PatientAppointmentView();
        view.setAppointmentId(rs.getInt("appointment_id"));
        view.setStartTime(rs.getTimestamp("start_time").toLocalDateTime());
        view.setEndTime(rs.getTimestamp("end_time").toLocalDateTime());
        view.setAppointmentStatus(rs.getString("appointment_status"));
        view.setReason(rs.getString("reason"));
        view.setPatientName(rs.getString("patient_name"));
        view.setPatientEmail(rs.getString("patient_email"));
        view.setDoctorName(rs.getString("doctor_name"));
        view.setSpecialtyName(rs.getString("specialty_name"));
        view.setRoomNumber(rs.getString("room_number"));
        view.setDoctorImageUrl(rs.getString("image_url"));
        view.setInvoiceId((Integer) rs.getObject("invoice_id"));
        view.setAmount(rs.getBigDecimal("amount"));
        view.setInvoiceStatus(rs.getString("invoice_status"));
        view.setPaymentMethod(rs.getString("payment_method"));
        view.setReferenceNumber(rs.getString("reference_number"));
        Timestamp paidAt = rs.getTimestamp("paid_at");
        view.setPaidAt(paidAt != null ? paidAt.toLocalDateTime() : null);
        view.setNotificationId((Integer) rs.getObject("notification_id"));
        view.setNotificationMessage(rs.getString("notification_message"));
        Date notifDate = rs.getDate("notification_date");
        view.setNotificationDate(notifDate != null ? notifDate.toLocalDate() : null);
        view.setNotificationStatus(rs.getString("notification_status"));
        view.setPrescriptionId((Integer) rs.getObject("prescription_id"));
        view.setDiagnosis(rs.getString("diagnosis"));
        view.setPrescriptionFileUrl(rs.getString("prescription_file_url"));
        return view;
    };

    public AppointmentDao(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Fetches non-cancelled appointments for a doctor on a given date using a sargable range
     * so MySQL utilizes idx_appointment_doctor_time (doctor_id, start_time).
     */
    public List<Appointment> findBookedByDoctorAndDate(Integer doctorId, LocalDate date) {
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime nextDayStart = date.plusDays(1).atStartOfDay();

        String sql = "SELECT appointment_id, patient_id, doctor_id, start_time, end_time, status, reason, created_at "
                + "FROM Appointment "
                + "WHERE doctor_id = ? "
                + "  AND status <> 'CANCELLED' "
                + "  AND start_time >= ? "
                + "  AND start_time < ? "
                + "ORDER BY start_time";

        return jdbcTemplate.query(
                sql,
                APPOINTMENT_MAPPER,
                doctorId,
                Timestamp.valueOf(dayStart),
                Timestamp.valueOf(nextDayStart)
        );
    }

    /**
     * Atomically books a slot for either an authenticated patient (ALWAYS reusing their
     * logged-in patient_id — never inserting a duplicate Patient row) or a guest patient.
     * Allows the same patient to book multiple distinct slots (same or different doctors).
     * Blocks only when the exact same doctor has an overlapping non-cancelled appointment.
     */
    public BookingResponse bookAppointmentAtomic(BookingRequest req, LocalDateTime endTime, Integer authenticatedPatientId) {
        try (Connection conn = dataSource.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                // 1. Acquire pessimistic row lock on Doctor (single-table lock works cleanly in MySQL 8.0 and H2)
                String lockDoctorSql = "SELECT doctor_id, first_name, last_name, specialty_id, consultation_fee, "
                        + "room_number, active FROM Doctor WHERE doctor_id = ? FOR UPDATE";

                String doctorName;
                int specialtyId;
                String specialtyName = "";
                String roomNumber;
                BigDecimal consultationFee;

                try (PreparedStatement ps = conn.prepareStatement(lockDoctorSql)) {
                    ps.setInt(1, req.getDoctorId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new ResourceNotFoundException("We couldn't find the selected doctor.");
                        }
                        if (!rs.getBoolean("active")) {
                            throw new SlotAlreadyBookedException("This doctor is currently not accepting appointments.");
                        }
                        doctorName = "Dr. " + rs.getString("first_name") + " " + rs.getString("last_name");
                        specialtyId = rs.getInt("specialty_id");
                        roomNumber = rs.getString("room_number") != null ? rs.getString("room_number") : "Main Desk";
                        consultationFee = rs.getBigDecimal("consultation_fee");
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT specialty_name FROM Specialty WHERE specialty_id = ?")) {
                    ps.setInt(1, specialtyId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            specialtyName = rs.getString("specialty_name");
                        }
                    }
                }

                // 2. Check for overlapping appointment slots for THIS doctor only (serialized by Doctor row FOR UPDATE lock above)
                String overlapSql = "SELECT COUNT(*) FROM Appointment "
                        + "WHERE doctor_id = ? "
                        + "  AND status <> 'CANCELLED' "
                        + "  AND start_time >= ? "
                        + "  AND start_time < ? "
                        + "  AND end_time > ?";

                try (PreparedStatement ps = conn.prepareStatement(overlapSql)) {
                    ps.setInt(1, req.getDoctorId());
                    ps.setTimestamp(2, Timestamp.valueOf(req.getStartTime().minusDays(1)));
                    ps.setTimestamp(3, Timestamp.valueOf(endTime));
                    ps.setTimestamp(4, Timestamp.valueOf(req.getStartTime()));
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && rs.getInt(1) > 0) {
                            throw new SlotAlreadyBookedException(
                                    "That time slot was just booked for this doctor. Please choose another available time."
                            );
                        }
                    }
                }

                // 3. Resolve Patient ID: ALWAYS reuse authenticated patient_id when logged in
                int patientId;
                String patientFullName;
                String normalizedEmail;

                if (authenticatedPatientId != null) {
                    String findAuthPatientSql = "SELECT patient_id, first_name, last_name, email FROM Patient WHERE patient_id = ?";
                    try (PreparedStatement ps = conn.prepareStatement(findAuthPatientSql)) {
                        ps.setInt(1, authenticatedPatientId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                throw new ResourceNotFoundException("Logged-in patient account was not found.");
                            }
                            patientId = rs.getInt("patient_id");
                            patientFullName = rs.getString("first_name") + " " + rs.getString("last_name");
                            normalizedEmail = rs.getString("email");
                        }
                    }
                } else {
                    normalizedEmail = req.getEmail().trim().toLowerCase(Locale.ROOT);
                    String findPatientSql = "SELECT patient_id, first_name, last_name FROM Patient WHERE LOWER(email) = ?";
                    try (PreparedStatement ps = conn.prepareStatement(findPatientSql)) {
                        ps.setString(1, normalizedEmail);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                patientId = rs.getInt("patient_id");
                                patientFullName = rs.getString("first_name") + " " + rs.getString("last_name");
                            } else {
                                patientId = insertPatient(conn, req, normalizedEmail);
                                patientFullName = req.getFirstName().trim() + " " + req.getLastName().trim();
                            }
                        }
                    }
                }

                if (req.getPhone() != null && !req.getPhone().isBlank()) {
                    String trimmedPhone = req.getPhone().trim();
                    boolean exists = false;
                    try (PreparedStatement checkPs = conn.prepareStatement(
                            "SELECT COUNT(*) FROM PatientPhone WHERE patient_id = ? AND phone = ?")) {
                        checkPs.setInt(1, patientId);
                        checkPs.setString(2, trimmedPhone);
                        try (ResultSet rs = checkPs.executeQuery()) {
                            if (rs.next() && rs.getInt(1) > 0) {
                                exists = true;
                            }
                        }
                    }
                    if (!exists) {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO PatientPhone (patient_id, phone) VALUES (?, ?)")) {
                            ps.setInt(1, patientId);
                            ps.setString(2, trimmedPhone);
                            ps.executeUpdate();
                        }
                    }
                }

                // 4. Insert Appointment
                int appointmentId;
                String cleanReason = (req.getReason() == null || req.getReason().isBlank())
                        ? "General consultation"
                        : req.getReason().trim();
                String insertApptSql = "INSERT INTO Appointment (patient_id, doctor_id, start_time, end_time, status, reason) "
                        + "VALUES (?, ?, ?, ?, 'BOOKED', ?)";
                try (PreparedStatement ps = conn.prepareStatement(insertApptSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, patientId);
                    ps.setInt(2, req.getDoctorId());
                    ps.setTimestamp(3, Timestamp.valueOf(req.getStartTime()));
                    ps.setTimestamp(4, Timestamp.valueOf(endTime));
                    ps.setString(5, cleanReason);
                    ps.executeUpdate();
                    appointmentId = extractGeneratedId(ps, "Appointment");
                }

                // 5. Auto-create UNPAID Invoice matching doctor's consultation fee
                int invoiceId;
                String insertInvSql = "INSERT INTO Invoice (appointment_id, amount, status) VALUES (?, ?, 'UNPAID')";
                try (PreparedStatement ps = conn.prepareStatement(insertInvSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, appointmentId);
                    ps.setBigDecimal(2, consultationFee);
                    ps.executeUpdate();
                    invoiceId = extractGeneratedId(ps, "Invoice");
                }

                // 6. Schedule consultation-date Notification reminder
                String notifMessage = String.format(
                        "Reminder: Your consultation with %s is scheduled on %s at %s in Room %s.",
                        doctorName,
                        req.getStartTime().format(DATE_FMT),
                        req.getStartTime().format(TIME_FMT),
                        roomNumber
                );
                int notificationId;
                String insertNotifSql = "INSERT INTO Notification (appointment_id, patient_id, message, scheduled_date, status) "
                        + "VALUES (?, ?, ?, ?, 'SCHEDULED')";
                try (PreparedStatement ps = conn.prepareStatement(insertNotifSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, appointmentId);
                    ps.setInt(2, patientId);
                    ps.setString(3, notifMessage);
                    ps.setDate(4, Date.valueOf(req.getStartTime().toLocalDate()));
                    ps.executeUpdate();
                    notificationId = extractGeneratedId(ps, "Notification");
                }

                conn.commit();
                log.info("Booked appointment #{} (invoice #{}, notification #{}) for patient #{} with {}",
                        appointmentId, invoiceId, notificationId, patientId, doctorName);

                BookingResponse response = new BookingResponse();
                response.setAppointmentId(appointmentId);
                response.setInvoiceId(invoiceId);
                response.setNotificationId(notificationId);
                response.setPatientId(patientId);
                response.setPatientName(patientFullName);
                response.setPatientEmail(normalizedEmail);
                response.setDoctorId(req.getDoctorId());
                response.setDoctorName(doctorName);
                response.setSpecialtyName(specialtyName);
                response.setRoomNumber(roomNumber);
                response.setStartTime(req.getStartTime());
                response.setEndTime(endTime);
                response.setAmount(consultationFee);
                response.setAppointmentStatus("BOOKED");
                response.setInvoiceStatus("UNPAID");
                response.setReason(cleanReason);
                response.setNotificationMessage(notifMessage);
                return response;

            } catch (SQLException ex) {
                safeRollback(conn);
                if ("45000".equals(ex.getSQLState())) {
                    throw new SlotAlreadyBookedException(
                            "That time slot was just booked for this doctor. Please choose another available time.",
                            ex
                    );
                }
                throw new RuntimeException("Database transaction failed while booking appointment", ex);
            } catch (RuntimeException ex) {
                safeRollback(conn);
                throw ex;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Could not establish database connection for booking", ex);
        }
    }

    public List<PatientAppointmentView> findPatientAppointmentsByPatientId(Integer patientId) {
        String sql = PATIENT_APPT_BASE_SELECT
                + "WHERE p.patient_id = ? "
                + "ORDER BY a.start_time DESC, a.appointment_id DESC";
        return jdbcTemplate.query(sql, PATIENT_APPT_MAPPER, patientId);
    }

    public List<PatientAppointmentView> findPatientAppointmentsByEmail(String email) {
        String sql = PATIENT_APPT_BASE_SELECT
                + "WHERE LOWER(p.email) = LOWER(?) "
                + "ORDER BY a.start_time DESC, a.appointment_id DESC";
        return jdbcTemplate.query(sql, PATIENT_APPT_MAPPER, email.trim());
    }

    public List<DoctorAppointmentView> findDoctorAppointments(Integer doctorId) {
        String sql = "SELECT a.appointment_id, a.patient_id, "
                + "CONCAT(p.first_name, ' ', p.last_name) AS patient_name, p.email AS patient_email, "
                + "(SELECT pp.phone FROM PatientPhone pp WHERE pp.patient_id = p.patient_id LIMIT 1) AS patient_phone, "
                + "a.start_time, a.end_time, a.status AS appointment_status, a.reason, "
                + "i.invoice_id, i.amount, i.status AS invoice_status, "
                + "pr.prescription_id, pr.diagnosis, pr.file_url AS prescription_file_url "
                + "FROM Appointment a "
                + "INNER JOIN Patient p ON a.patient_id = p.patient_id "
                + "LEFT JOIN Invoice i ON a.appointment_id = i.appointment_id "
                + "LEFT JOIN Prescription pr ON a.appointment_id = pr.appointment_id "
                + "WHERE a.doctor_id = ? "
                + "ORDER BY a.start_time DESC, a.appointment_id DESC";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            DoctorAppointmentView view = new DoctorAppointmentView();
            view.setAppointmentId(rs.getInt("appointment_id"));
            view.setPatientId(rs.getInt("patient_id"));
            view.setPatientName(rs.getString("patient_name"));
            view.setPatientEmail(rs.getString("patient_email"));
            view.setPatientPhone(rs.getString("patient_phone"));
            view.setStartTime(rs.getTimestamp("start_time").toLocalDateTime());
            view.setEndTime(rs.getTimestamp("end_time").toLocalDateTime());
            view.setAppointmentStatus(rs.getString("appointment_status"));
            view.setReason(rs.getString("reason"));
            view.setInvoiceId((Integer) rs.getObject("invoice_id"));
            view.setAmount(rs.getBigDecimal("amount"));
            view.setInvoiceStatus(rs.getString("invoice_status"));
            view.setPrescriptionId((Integer) rs.getObject("prescription_id"));
            view.setDiagnosis(rs.getString("diagnosis"));
            view.setPrescriptionFileUrl(rs.getString("prescription_file_url"));
            return view;
        }, doctorId);
    }

    private int insertPatient(Connection conn, BookingRequest req, String normalizedEmail) throws SQLException {
        String sql = "INSERT INTO Patient (first_name, last_name, street, city, state, postal_code, date_of_birth, email) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, req.getFirstName().trim());
            ps.setString(2, req.getLastName().trim());
            ps.setString(3, blankToNull(req.getStreet()));
            ps.setString(4, blankToNull(req.getCity()));
            ps.setString(5, blankToNull(req.getState()));
            ps.setString(6, blankToNull(req.getPostalCode()));
            ps.setDate(7, Date.valueOf(req.getDateOfBirth()));
            ps.setString(8, normalizedEmail);
            ps.executeUpdate();
            return extractGeneratedId(ps, "Patient");
        }
    }

    private int extractGeneratedId(PreparedStatement ps, String entityName) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) {
                return keys.getInt(1);
            }
            throw new SQLException("Failed to retrieve generated key for " + entityName);
        }
    }

    private void safeRollback(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException rollbackEx) {
            log.warn("Rollback failed: {}", rollbackEx.getMessage());
        }
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
