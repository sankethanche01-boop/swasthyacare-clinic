package com.clinic.service;

import com.clinic.dao.AppointmentDao;
import com.clinic.dao.DoctorDao;
import com.clinic.dao.InvoiceDao;
import com.clinic.dao.PaymentDao;
import com.clinic.dao.SpecialtyDao;
import com.clinic.dto.AuthUser;
import com.clinic.dto.BookingRequest;
import com.clinic.dto.BookingResponse;
import com.clinic.dto.PatientAppointmentView;
import com.clinic.dto.PaymentReceipt;
import com.clinic.dto.PaymentRequest;
import com.clinic.exception.PaymentFailedException;
import com.clinic.exception.ResourceNotFoundException;
import com.clinic.exception.ValidationException;
import com.clinic.model.Appointment;
import com.clinic.model.Doctor;
import com.clinic.model.Invoice;
import com.clinic.model.Payment;
import com.clinic.model.Specialty;
import com.clinic.model.TimeSlot;
import com.clinic.payment.PaymentGateway;
import com.clinic.payment.PaymentGatewayFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class ClinicService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final DateTimeFormatter SLOT_LABEL_FMT =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);

    private final SpecialtyDao specialtyDao;
    private final DoctorDao doctorDao;
    private final AppointmentDao appointmentDao;
    private final InvoiceDao invoiceDao;
    private final PaymentDao paymentDao;
    private final PaymentGatewayFactory paymentGatewayFactory;
    private final NotificationSchedulerService notificationSchedulerService;

    private final boolean open24x7;
    private final LocalTime clinicStart;
    private final LocalTime clinicEnd;
    private final int slotMinutes;

    public ClinicService(
            SpecialtyDao specialtyDao,
            DoctorDao doctorDao,
            AppointmentDao appointmentDao,
            InvoiceDao invoiceDao,
            PaymentDao paymentDao,
            PaymentGatewayFactory paymentGatewayFactory,
            NotificationSchedulerService notificationSchedulerService,
            @Value("${clinic.hours.open-24x7:true}") boolean open24x7Prop,
            @Value("${clinic.hours.start:00:00}") String clinicStartStr,
            @Value("${clinic.hours.end:24:00}") String clinicEndStr,
            @Value("${clinic.hours.slot-minutes:20}") int slotMinutes
    ) {
        this.specialtyDao = specialtyDao;
        this.doctorDao = doctorDao;
        this.appointmentDao = appointmentDao;
        this.invoiceDao = invoiceDao;
        this.paymentDao = paymentDao;
        this.paymentGatewayFactory = paymentGatewayFactory;
        this.notificationSchedulerService = notificationSchedulerService;
        String cleanStart = clinicStartStr == null ? "00:00" : clinicStartStr.trim();
        String cleanEnd = clinicEndStr == null ? "24:00" : clinicEndStr.trim();
        this.open24x7 = open24x7Prop
                || ("00:00".equals(cleanStart) && ("24:00".equals(cleanEnd) || "23:59".equals(cleanEnd)));
        this.clinicStart = this.open24x7 ? LocalTime.MIDNIGHT : LocalTime.parse(cleanStart);
        this.clinicEnd = this.open24x7 ? LocalTime.MAX : LocalTime.parse(cleanEnd);
        this.slotMinutes = slotMinutes;
    }

    public List<Specialty> getSpecialties() {
        return specialtyDao.findAll();
    }

    public List<Doctor> getDoctors(Integer specialtyId, String search) {
        return doctorDao.findDoctors(specialtyId, search);
    }

    public Doctor getDoctorById(Integer doctorId) {
        return doctorDao.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
    }

    public List<TimeSlot> getDoctorSlots(Integer doctorId, LocalDate date, Integer viewerPatientId) {
        getDoctorById(doctorId);

        List<Appointment> existing = appointmentDao.findBookedByDoctorAndDate(doctorId, date);
        List<TimeSlot> slots = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        LocalDateTime dayStart = open24x7 ? date.atStartOfDay() : LocalDateTime.of(date, clinicStart);
        LocalDateTime dayEndExclusive = open24x7 ? date.plusDays(1).atStartOfDay() : LocalDateTime.of(date, clinicEnd);
        LocalDateTime cursor = dayStart;
        while (!cursor.plusMinutes(slotMinutes).isAfter(dayEndExclusive)) {
            LocalDateTime slotStart = cursor;
            LocalDateTime slotEnd = slotStart.plusMinutes(slotMinutes);

            Appointment overlapping = existing.stream()
                    .filter(appt -> appt.getStartTime().isBefore(slotEnd) && appt.getEndTime().isAfter(slotStart))
                    .findFirst()
                    .orElse(null);

            boolean booked = overlapping != null;
            boolean bookedByMe = booked && viewerPatientId != null
                    && viewerPatientId.equals(overlapping.getPatientId());
            boolean past = slotStart.isBefore(now);

            slots.add(new TimeSlot(
                    slotStart,
                    slotEnd,
                    slotStart.toLocalTime().format(SLOT_LABEL_FMT),
                    booked ? "BOOKED" : "AVAILABLE",
                    past,
                    bookedByMe
            ));
            cursor = slotEnd;
        }
        return slots;
    }

    public BookingResponse bookAppointment(BookingRequest request, AuthUser sessionUser) {
        Integer authenticatedPatientId = (sessionUser != null && "PATIENT".equalsIgnoreCase(sessionUser.getRole()))
                ? sessionUser.getId()
                : null;

        validateBookingRequest(request, authenticatedPatientId != null);
        LocalDateTime endTime = request.getStartTime().plusMinutes(slotMinutes);
        BookingResponse response = appointmentDao.bookAppointmentAtomic(request, endTime, authenticatedPatientId);
        notificationSchedulerService.scanAndRefresh();
        return response;
    }

    @Transactional
    public PaymentReceipt processPayment(PaymentRequest request) {
        if (request == null || request.getInvoiceId() == null) {
            throw new ValidationException("Invoice reference is required to complete payment.");
        }

        Invoice invoice = invoiceDao.findByIdForUpdate(request.getInvoiceId())
                .orElseThrow(() -> new ResourceNotFoundException("We couldn't find that invoice."));

        if ("PAID".equalsIgnoreCase(invoice.getStatus())) {
            throw new PaymentFailedException("This invoice has already been paid. Thank you!");
        }
        if ("CANCELLED".equalsIgnoreCase(invoice.getStatus())) {
            throw new PaymentFailedException("This invoice belongs to a cancelled appointment.");
        }

        PaymentGateway gateway = paymentGatewayFactory.getGateway(request.getPaymentMethod());
        PaymentReceipt receipt = gateway.processPayment(invoice, request);

        if ("PAID".equals(receipt.getPaymentStatus())) {
            Payment payment = new Payment();
            payment.setInvoiceId(invoice.getInvoiceId());
            payment.setPaidAt(receipt.getPaidAt());
            payment.setAmount(invoice.getAmount());
            payment.setPaymentMethod(receipt.getPaymentMethod());
            payment.setReferenceNumber(receipt.getReferenceNumber());

            Payment saved = paymentDao.insertPayment(payment);
            invoiceDao.updateStatus(invoice.getInvoiceId(), "PAID");
            receipt.setPaymentId(saved.getPaymentId());
        }

        invoiceDao.findReceiptContext(invoice.getInvoiceId()).ifPresent(ctx -> {
            receipt.setPatientName(stringValue(ctx.get("patient_name")));
            receipt.setDoctorName(stringValue(ctx.get("doctor_name")));
            receipt.setSpecialtyName(stringValue(ctx.get("specialty_name")));
            receipt.setRoomNumber(stringValue(ctx.get("room_number")));
            receipt.setAppointmentStartTime(toLocalDateTime(ctx.get("start_time")));
        });

        return receipt;
    }

    public List<PatientAppointmentView> getPatientAppointments(AuthUser sessionUser, String emailParam) {
        if (sessionUser != null && "PATIENT".equalsIgnoreCase(sessionUser.getRole())
                && (emailParam == null || emailParam.isBlank())) {
            return appointmentDao.findPatientAppointmentsByPatientId(sessionUser.getId());
        }
        if (sessionUser != null && "PATIENT".equalsIgnoreCase(sessionUser.getRole())
                && sessionUser.getEmail() != null
                && sessionUser.getEmail().equalsIgnoreCase(emailParam.trim())) {
            return appointmentDao.findPatientAppointmentsByPatientId(sessionUser.getId());
        }
        if (emailParam == null || emailParam.isBlank() || !EMAIL_PATTERN.matcher(emailParam.trim()).matches()) {
            throw new ValidationException("Please log in or enter a valid email address to look up your appointments.");
        }
        return appointmentDao.findPatientAppointmentsByEmail(emailParam.trim());
    }

    private void validateBookingRequest(BookingRequest req, boolean authenticatedPatient) {
        if (req == null) {
            throw new ValidationException("Booking details are required.");
        }
        if (req.getDoctorId() == null) {
            throw new ValidationException("Please select a doctor.");
        }
        if (req.getStartTime() == null) {
            throw new ValidationException("Please select a preferred appointment date and time slot.");
        }
        if (!open24x7) {
            LocalTime slotTime = req.getStartTime().toLocalTime();
            if (slotTime.isBefore(clinicStart) || slotTime.plusMinutes(slotMinutes).isAfter(clinicEnd)) {
                throw new ValidationException("Appointments are available during clinic operating hours.");
            }
        }
        if (req.getStartTime().isBefore(LocalDateTime.now().minusMinutes(1))) {
            throw new ValidationException("Please select an upcoming time slot.");
        }

        // Guest bookings must supply patient identity fields; authenticated patients reuse session patient_id
        if (!authenticatedPatient) {
            if (isBlank(req.getFirstName()) || isBlank(req.getLastName())) {
                throw new ValidationException("Please enter both your first and last name.");
            }
            if (isBlank(req.getEmail()) || !EMAIL_PATTERN.matcher(req.getEmail().trim()).matches()) {
                throw new ValidationException("Please enter a valid email address.");
            }
            if (isBlank(req.getPhone())) {
                throw new ValidationException("Please enter a valid 10 to 15 digit mobile number.");
            }
            String cleanPhone = req.getPhone().trim();
            String phoneDigits = cleanPhone.replaceAll("\\D", "");
            if (cleanPhone.length() > 25 || phoneDigits.length() < 10 || phoneDigits.length() > 15) {
                throw new ValidationException("Please enter a valid 10 to 15 digit mobile number.");
            }
            if (req.getFirstName().trim().length() > 60 || req.getLastName().trim().length() > 60) {
                throw new ValidationException("Name must be 60 characters or fewer.");
            }
            if (req.getEmail().trim().length() > 120) {
                throw new ValidationException("Email address must be 120 characters or fewer.");
            }
            if (req.getDateOfBirth() == null || req.getDateOfBirth().isAfter(LocalDate.now())) {
                throw new ValidationException("Please enter a valid date of birth.");
            }
        }

        if (isBlank(req.getReason())) {
            req.setReason("General consultation");
        } else if (req.getReason().trim().length() > 255) {
            req.setReason(req.getReason().trim().substring(0, 255));
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private String stringValue(Object obj) {
        return obj == null ? null : obj.toString();
    }

    private LocalDateTime toLocalDateTime(Object obj) {
        if (obj instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (obj instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        return null;
    }
}
