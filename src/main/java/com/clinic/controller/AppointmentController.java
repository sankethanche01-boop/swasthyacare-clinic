package com.clinic.controller;

import com.clinic.dto.AuthUser;
import com.clinic.dto.BookingRequest;
import com.clinic.dto.BookingResponse;
import com.clinic.service.AuthService;
import com.clinic.service.ClinicService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final ClinicService clinicService;

    public AppointmentController(ClinicService clinicService) {
        this.clinicService = clinicService;
    }

    @PostMapping("/book")
    public ResponseEntity<BookingResponse> bookAppointment(
            @RequestBody BookingRequest request,
            HttpSession session
    ) {
        AuthUser sessionUser = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        BookingResponse response = clinicService.bookAppointment(request, sessionUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
