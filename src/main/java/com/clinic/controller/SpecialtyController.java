package com.clinic.controller;

import com.clinic.model.Specialty;
import com.clinic.service.ClinicService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/specialties")
public class SpecialtyController {

    private final ClinicService clinicService;

    public SpecialtyController(ClinicService clinicService) {
        this.clinicService = clinicService;
    }

    @GetMapping
    public List<Specialty> listSpecialties() {
        return clinicService.getSpecialties();
    }
}
