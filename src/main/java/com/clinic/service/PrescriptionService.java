package com.clinic.service;

import com.clinic.dao.AppointmentDao;
import com.clinic.dao.PrescriptionDao;
import com.clinic.dto.AuthUser;
import com.clinic.dto.DoctorAppointmentView;
import com.clinic.dto.PrescriptionMedicineItem;
import com.clinic.dto.PrescriptionView;
import com.clinic.exception.ForbiddenException;
import com.clinic.exception.ResourceNotFoundException;
import com.clinic.exception.UnauthorizedException;
import com.clinic.exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class PrescriptionService {

    private static final Logger log = LoggerFactory.getLogger(PrescriptionService.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg", "webp");

    private final AppointmentDao appointmentDao;
    private final PrescriptionDao prescriptionDao;
    private final Path uploadDir;
    private final JsonMapper jsonMapper;

    public PrescriptionService(
            AppointmentDao appointmentDao,
            PrescriptionDao prescriptionDao,
            @Value("${clinic.uploads.prescriptions-dir:uploads/prescriptions}") String prescriptionsDir
    ) {
        this.appointmentDao = appointmentDao;
        this.prescriptionDao = prescriptionDao;
        this.uploadDir = Paths.get(prescriptionsDir).toAbsolutePath().normalize();
        this.jsonMapper = JsonMapper.builder().build();
    }

    public List<DoctorAppointmentView> getDoctorAppointments(AuthUser sessionUser) {
        int doctorId = requireDoctorId(sessionUser);
        return appointmentDao.findDoctorAppointments(doctorId);
    }

    public PrescriptionView savePrescription(
            AuthUser sessionUser,
            Integer appointmentId,
            String diagnosis,
            String notes,
            List<PrescriptionMedicineItem> items,
            MultipartFile file
    ) {
        int doctorId = requireDoctorId(sessionUser);
        if (appointmentId == null) {
            throw new ValidationException("Appointment ID is required.");
        }
        String cleanDiagnosis = diagnosis == null ? "" : diagnosis.trim();
        if (cleanDiagnosis.isEmpty()) {
            throw new ValidationException("Please enter a diagnosis before saving the prescription.");
        }
        String cleanNotes = (notes == null || notes.isBlank()) ? null : notes.trim();

        validateItems(items);

        String fileUrl = null;
        if (file != null && !file.isEmpty()) {
            fileUrl = storeUploadedFile(appointmentId, file);
        }

        return prescriptionDao.upsertPrescriptionAndCompleteAppointment(
                appointmentId,
                doctorId,
                cleanDiagnosis,
                cleanNotes,
                fileUrl,
                items == null ? Collections.emptyList() : items
        );
    }

    public List<PrescriptionMedicineItem> parseItemsJson(String itemsJson) {
        if (itemsJson == null || itemsJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return jsonMapper.readValue(itemsJson, new TypeReference<List<PrescriptionMedicineItem>>() {});
        } catch (RuntimeException ex) {
            throw new ValidationException("Could not read prescribed medicines list. Please check each medicine row.");
        }
    }

    public PrescriptionView getPrescriptionForViewer(AuthUser sessionUser, Integer appointmentId) {
        if (sessionUser == null) {
            throw new UnauthorizedException("Please log in to view this prescription.");
        }

        Map<String, Object> owner = prescriptionDao.findAppointmentOwner(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));

        int patientId = ((Number) owner.get("patient_id")).intValue();
        int doctorId = ((Number) owner.get("doctor_id")).intValue();

        boolean allowed = ("PATIENT".equalsIgnoreCase(sessionUser.getRole()) && sessionUser.getId().equals(patientId))
                || ("DOCTOR".equalsIgnoreCase(sessionUser.getRole()) && sessionUser.getId().equals(doctorId));

        if (!allowed) {
            throw new ForbiddenException("You do not have permission to view this prescription.");
        }

        return prescriptionDao.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("No prescription has been added for this visit yet."));
    }

    private int requireDoctorId(AuthUser sessionUser) {
        if (sessionUser == null) {
            throw new UnauthorizedException("Please log in as a doctor to access the Doctor Dashboard.");
        }
        if (!"DOCTOR".equalsIgnoreCase(sessionUser.getRole())) {
            throw new ForbiddenException("This action is available only to logged-in doctors.");
        }
        return sessionUser.getId();
    }

    private void validateItems(List<PrescriptionMedicineItem> items) {
        if (items == null) {
            return;
        }
        for (PrescriptionMedicineItem item : items) {
            if (item.getMedicineId() == null) {
                throw new ValidationException("Please select a medicine for every row you add.");
            }
            if (item.getDurationDays() == null || item.getDurationDays() <= 0) {
                throw new ValidationException("Medicine duration (days) must be at least 1.");
            }
            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new ValidationException("Medicine quantity must be at least 1.");
            }
            if (item.getDosage() == null || item.getDosage().isBlank()) {
                item.setDosage("As directed");
            }
            if (item.getFrequency() == null || item.getFrequency().isBlank()) {
                item.setFrequency("Once daily");
            }
        }
    }

    private String storeUploadedFile(Integer appointmentId, MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = extractExtension(original);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new ValidationException("Only PDF, PNG, JPG, JPEG, or WEBP prescription files are allowed.");
        }

        String safeName = "rx_" + appointmentId + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "." + ext;
        try {
            Files.createDirectories(uploadDir);
            Path target = uploadDir.resolve(safeName).normalize();
            if (!target.startsWith(uploadDir)) {
                throw new ValidationException("Invalid upload file path.");
            }
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            log.info("Stored prescription file for appointment #{}: {}", appointmentId, safeName);
            return "/uploads/prescriptions/" + safeName;
        } catch (IOException ex) {
            throw new RuntimeException("Could not store prescription file on the server.", ex);
        }
    }

    private String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT).trim();
    }
}
