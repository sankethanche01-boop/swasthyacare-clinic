package com.clinic.controller;

import com.clinic.dto.AuthUser;
import com.clinic.dto.LoginRequest;
import com.clinic.dto.RegisterPatientRequest;
import com.clinic.dto.SendOtpRequest;
import com.clinic.service.AuthService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/send-otp")
    public Map<String, Object> sendOtp(@RequestBody SendOtpRequest request) {
        return authService.sendOtp(request);
    }

    @PostMapping("/register-patient")
    public ResponseEntity<AuthUser> registerPatient(
            @RequestBody RegisterPatientRequest request,
            HttpSession session
    ) {
        AuthUser user = authService.registerPatient(request);
        session.setAttribute(AuthService.SESSION_USER_KEY, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    @PostMapping("/login/patient")
    public AuthUser loginPatient(@RequestBody LoginRequest request, HttpSession session) {
        AuthUser user = authService.loginPatient(request);
        session.setAttribute(AuthService.SESSION_USER_KEY, user);
        return user;
    }

    @PostMapping("/login/doctor")
    public AuthUser loginDoctor(@RequestBody LoginRequest request, HttpSession session) {
        AuthUser user = authService.loginDoctor(request);
        session.setAttribute(AuthService.SESSION_USER_KEY, user);
        return user;
    }

    @GetMapping("/me")
    public ResponseEntity<?> currentUser(HttpSession session) {
        AuthUser user = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("authenticated", false));
        }
        return ResponseEntity.ok(user);
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpSession session) {
        session.invalidate();
        return Map.of("loggedOut", true);
    }
}
