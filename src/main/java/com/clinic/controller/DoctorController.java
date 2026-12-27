package com.clinic.controller;

import com.clinic.dto.AuthUser;
import com.clinic.model.Doctor;
import com.clinic.model.TimeSlot;
import com.clinic.service.AuthService;
import com.clinic.service.ClinicService;
import jakarta.servlet.http.HttpSession;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    private final ClinicService clinicService;

    public DoctorController(ClinicService clinicService) {
        this.clinicService = clinicService;
    }

    @GetMapping
    public List<Doctor> listDoctors(
            @RequestParam(required = false) Integer specialtyId,
            @RequestParam(required = false) String search
    ) {
        return clinicService.getDoctors(specialtyId, search);
    }

    @GetMapping("/{id}")
    public Doctor getDoctor(@PathVariable Integer id) {
        return clinicService.getDoctorById(id);
    }

    @GetMapping("/{id}/slots")
    public List<TimeSlot> getDoctorSlots(
            @PathVariable Integer id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            HttpSession session
    ) {
        AuthUser user = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        Integer viewerPatientId = (user != null && "PATIENT".equalsIgnoreCase(user.getRole())) ? user.getId() : null;
        return clinicService.getDoctorSlots(id, date, viewerPatientId);
    }
}
