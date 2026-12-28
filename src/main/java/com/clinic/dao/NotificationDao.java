package com.clinic.dao;

import com.clinic.dto.NotificationAlert;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;

@Repository
public class NotificationDao {

    private final JdbcTemplate jdbcTemplate;

    public NotificationDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Marks scheduled reminders due today or earlier as SENT (called by background scheduler).
     */
    public int markDueRemindersAsSent(LocalDate today) {
        String sql = "UPDATE Notification "
                + "SET status = 'SENT' "
                + "WHERE status = 'SCHEDULED' "
                + "  AND scheduled_date <= ? "
                + "  AND appointment_id IN ("
                + "      SELECT appointment_id FROM Appointment WHERE status = 'BOOKED'"
                + "  )";
        return jdbcTemplate.update(sql, Date.valueOf(today));
    }

    public List<NotificationAlert> findUpcomingAlerts(int lookaheadDays, String emailFilter) {
        return findUpcomingAlerts(lookaheadDays, emailFilter, null);
    }

    public List<NotificationAlert> findUpcomingAlertsForDoctor(int lookaheadDays, Integer doctorId) {
        return findUpcomingAlerts(lookaheadDays, null, doctorId);
    }

    private List<NotificationAlert> findUpcomingAlerts(int lookaheadDays, String emailFilter, Integer doctorIdFilter) {
        LocalDate endDate = LocalDate.now().plusDays(lookaheadDays);
        LocalDate today = LocalDate.now();

        boolean hasEmail = emailFilter != null && !emailFilter.isBlank();
        boolean hasDoctor = doctorIdFilter != null;

        String sql = "SELECT n.notification_id, n.appointment_id, "
                + "CONCAT(p.first_name, ' ', p.last_name) AS patient_name, p.email AS patient_email, "
                + "CONCAT('Dr. ', d.first_name, ' ', d.last_name) AS doctor_name, "
                + "s.specialty_name, d.room_number, a.start_time, n.scheduled_date, n.message, n.status "
                + "FROM Notification n "
                + "INNER JOIN Appointment a ON n.appointment_id = a.appointment_id "
                + "INNER JOIN Patient p ON n.patient_id = p.patient_id "
                + "INNER JOIN Doctor d ON a.doctor_id = d.doctor_id "
                + "INNER JOIN Specialty s ON d.specialty_id = s.specialty_id "
                + "WHERE a.status = 'BOOKED' "
                + "  AND n.scheduled_date <= ? "
                + (hasEmail ? "  AND LOWER(p.email) = LOWER(?) " : "")
                + (hasDoctor ? "  AND a.doctor_id = ? " : "")
                + "ORDER BY CASE WHEN n.scheduled_date <= ? THEN 0 ELSE 1 END ASC, a.start_time ASC "
                + "LIMIT 30";

        java.util.List<Object> paramList = new java.util.ArrayList<>();
        paramList.add(Date.valueOf(endDate));
        if (hasEmail) paramList.add(emailFilter.trim());
        if (hasDoctor) paramList.add(doctorIdFilter);
        paramList.add(Date.valueOf(today));

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            NotificationAlert alert = new NotificationAlert();
            alert.setNotificationId(rs.getInt("notification_id"));
            alert.setAppointmentId(rs.getInt("appointment_id"));
            alert.setPatientName(rs.getString("patient_name"));
            alert.setPatientEmail(rs.getString("patient_email"));
            alert.setDoctorName(rs.getString("doctor_name"));
            alert.setSpecialtyName(rs.getString("specialty_name"));
            alert.setRoomNumber(rs.getString("room_number"));
            Timestamp start = rs.getTimestamp("start_time");
            alert.setAppointmentStartTime(start != null ? start.toLocalDateTime() : null);
            Date sched = rs.getDate("scheduled_date");
            LocalDate scheduledDate = sched != null ? sched.toLocalDate() : null;
            alert.setScheduledDate(scheduledDate);
            alert.setMessage(rs.getString("message"));
            alert.setStatus(rs.getString("status"));
            alert.setDueToday(scheduledDate != null && !scheduledDate.isAfter(today));
            return alert;
        }, paramList.toArray());
    }

    public int markAsRead(Integer notificationId) {
        String sql = "UPDATE Notification SET status = 'READ' WHERE notification_id = ?";
        return jdbcTemplate.update(sql, notificationId);
    }
}
