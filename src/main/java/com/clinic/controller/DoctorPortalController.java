package com.clinic.controller;

import com.clinic.dto.AuthUser;
import com.clinic.dto.DoctorAppointmentView;
import com.clinic.dto.PrescriptionMedicineItem;
import com.clinic.dto.PrescriptionRequest;
import com.clinic.dto.PrescriptionView;
import com.clinic.service.AuthService;
import com.clinic.service.PrescriptionService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/doctor")
public class DoctorPortalController {

    private final PrescriptionService prescriptionService;

    public DoctorPortalController(PrescriptionService prescriptionService) {
        this.prescriptionService = prescriptionService;
    }

    @GetMapping("/appointments")
    public List<DoctorAppointmentView> myAppointments(HttpSession session) {
        AuthUser user = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        return prescriptionService.getDoctorAppointments(user);
    }

    @GetMapping("/appointments/{appointmentId}/prescription")
    public PrescriptionView getPrescription(@PathVariable Integer appointmentId, HttpSession session) {
        AuthUser user = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        return prescriptionService.getPrescriptionForViewer(user, appointmentId);
    }

    @PostMapping(value = "/prescriptions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PrescriptionView> savePrescriptionMultipart(
            @RequestParam Integer appointmentId,
            @RequestParam String diagnosis,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false) String itemsJson,
            @RequestParam(required = false) MultipartFile file,
            HttpSession session
    ) {
        AuthUser user = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        List<PrescriptionMedicineItem> items = prescriptionService.parseItemsJson(itemsJson);
        PrescriptionView saved = prescriptionService.savePrescription(
                user, appointmentId, diagnosis, notes, items, file
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PostMapping(value = "/prescriptions", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PrescriptionView> savePrescriptionJson(
            @RequestBody PrescriptionRequest request,
            HttpSession session
    ) {
        AuthUser user = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        PrescriptionView saved = prescriptionService.savePrescription(
                user,
                request.getAppointmentId(),
                request.getDiagnosis(),
                request.getNotes(),
                request.getItems(),
                null
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
}
