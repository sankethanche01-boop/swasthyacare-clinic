package com.clinic.controller;

import com.clinic.dto.AuthUser;
import com.clinic.dto.PatientAppointmentView;
import com.clinic.dto.PrescriptionView;
import com.clinic.service.AuthService;
import com.clinic.service.ClinicService;
import com.clinic.service.PrescriptionService;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final ClinicService clinicService;
    private final PrescriptionService prescriptionService;

    public PatientController(ClinicService clinicService, PrescriptionService prescriptionService) {
        this.clinicService = clinicService;
        this.prescriptionService = prescriptionService;
    }

    @GetMapping("/appointments")
    public List<PatientAppointmentView> getAppointments(
            @RequestParam(required = false) String email,
            HttpSession session
    ) {
        AuthUser user = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        return clinicService.getPatientAppointments(user, email);
    }

    @GetMapping("/appointments/{appointmentId}/prescription")
    public PrescriptionView getPrescription(
            @PathVariable Integer appointmentId,
            HttpSession session
    ) {
        AuthUser user = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        return prescriptionService.getPrescriptionForViewer(user, appointmentId);
    }
}
