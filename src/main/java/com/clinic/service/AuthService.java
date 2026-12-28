package com.clinic.service;

import com.clinic.dao.AuthDao;
import com.clinic.dto.AuthUser;
import com.clinic.dto.LoginRequest;
import com.clinic.dto.RegisterPatientRequest;
import com.clinic.dto.SendOtpRequest;
import com.clinic.exception.UnauthorizedException;
import com.clinic.exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final SecureRandom RANDOM = new SecureRandom();

    public static final String SESSION_USER_KEY = "CLINIC_AUTH_USER";

    private final AuthDao authDao;
    private final PasswordEncoder passwordEncoder;

    public AuthService(AuthDao authDao, PasswordEncoder passwordEncoder) {
        this.authDao = authDao;
        this.passwordEncoder = passwordEncoder;
    }

    public Map<String, Object> sendOtp(SendOtpRequest request) {
        String identifier = pickOtpIdentifier(request);
        if (identifier == null || identifier.isBlank()) {
            throw new ValidationException("Please enter your mobile number or email address to receive an OTP.");
        }

        String normalized;
        if (identifier.contains("@")) {
            if (!EMAIL_PATTERN.matcher(identifier.trim()).matches()) {
                throw new ValidationException("Please enter a valid Gmail or email address.");
            }
            normalized = identifier.trim().toLowerCase(Locale.ROOT);
        } else {
            String digits = identifier.replaceAll("\\D", "");
            if (digits.length() < 10) {
                throw new ValidationException("Please enter a valid 10-digit mobile number.");
            }
            normalized = digits.length() > 10 ? digits.substring(digits.length() - 10) : digits;
        }

        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(5);
        authDao.saveOtp(normalized, otp, expiresAt);

        // Log clearly to Java console for lab/demo verification
        log.info("============================================================");
        log.info("[DEMO OTP] Verification code for {} is: {} (valid 5 minutes)", normalized, otp);
        log.info("============================================================");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Demo OTP sent! Use the 6-digit code below within 5 minutes.");
        response.put("identifier", normalized);
        response.put("demoOtp", otp);
        response.put("expiresInMinutes", 5);
        return response;
    }

    @Transactional
    public AuthUser registerPatient(RegisterPatientRequest req) {
        if (req == null) {
            throw new ValidationException("Registration details are required.");
        }

        String firstName = req.getFirstName();
        String lastName = req.getLastName();
        if ((firstName == null || firstName.isBlank()) && req.getFullName() != null && !req.getFullName().isBlank()) {
            String[] parts = req.getFullName().trim().split("\\s+", 2);
            firstName = parts[0];
            lastName = parts.length > 1 ? parts[1] : ".";
        }
        if (firstName == null || firstName.isBlank()) {
            throw new ValidationException("Please enter your full name.");
        }
        if (lastName == null || lastName.isBlank()) {
            lastName = ".";
        }

        String email = req.getEmail() == null ? "" : req.getEmail().trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new ValidationException("Please enter a valid Gmail or email address.");
        }

        String phone = req.getPhone() == null ? "" : req.getPhone().trim();
        String digits = phone.replaceAll("\\D", "");
        if (phone.length() > 25 || digits.length() < 10 || digits.length() > 15) {
            throw new ValidationException("Please enter a valid 10 to 15 digit mobile number.");
        }

        if (req.getDateOfBirth() == null || req.getDateOfBirth().isAfter(LocalDate.now())) {
            throw new ValidationException("Please enter a valid date of birth.");
        }

        if (req.getPassword() == null || req.getPassword().length() < 6) {
            throw new ValidationException("Please choose a password with at least 6 characters.");
        }

        String otpCode = req.getOtpCode() == null ? "" : req.getOtpCode().trim();
        if (!otpCode.matches("^\\d{6}$")) {
            throw new ValidationException("Please enter the 6-digit OTP code sent to you.");
        }

        if (authDao.patientEmailExists(email)) {
            throw new ValidationException("An account with this email already exists. Please log in instead.");
        }
        if (authDao.patientPhoneExists(phone)) {
            throw new ValidationException("An account with this mobile number already exists. Please log in instead.");
        }

        boolean otpValid = authDao.verifyAndConsumeOtp(email, digits, otpCode);
        if (!otpValid) {
            throw new ValidationException("Invalid or expired OTP code. Please click 'Send OTP' and try again.");
        }

        String passwordHash = passwordEncoder.encode(req.getPassword());
        return authDao.insertPatientWithPhone(req, firstName.trim(), lastName.trim(), email, passwordHash);
    }

    public AuthUser loginPatient(LoginRequest req) {
        validateLoginInput(req);
        AuthDao.AuthRecord record = authDao.findPatientByIdentifier(req.getIdentifier())
                .orElseThrow(() -> new UnauthorizedException("No patient account matched that mobile number or email."));

        if (record.passwordHash() == null || !passwordEncoder.matches(req.getPassword(), record.passwordHash())) {
            throw new UnauthorizedException("Incorrect password. Please try again.");
        }
        return record.user();
    }

    public AuthUser loginDoctor(LoginRequest req) {
        validateLoginInput(req);
        AuthDao.AuthRecord record = authDao.findDoctorByIdentifier(req.getIdentifier())
                .orElseThrow(() -> new UnauthorizedException("No active doctor account matched that mobile number or email."));

        if (record.passwordHash() == null || !passwordEncoder.matches(req.getPassword(), record.passwordHash())) {
            throw new UnauthorizedException("Incorrect password. Please try again.");
        }
        return record.user();
    }

    private void validateLoginInput(LoginRequest req) {
        if (req == null || req.getIdentifier() == null || req.getIdentifier().isBlank()) {
            throw new ValidationException("Please enter your mobile number or Gmail address.");
        }
        if (req.getPassword() == null || req.getPassword().isBlank()) {
            throw new ValidationException("Please enter your password.");
        }
    }

    private String pickOtpIdentifier(SendOtpRequest req) {
        if (req == null) {
            return null;
        }
        if (req.getIdentifier() != null && !req.getIdentifier().isBlank()) {
            return req.getIdentifier().trim();
        }
        if (req.getPhone() != null && !req.getPhone().isBlank()) {
            return req.getPhone().trim();
        }
        if (req.getEmail() != null && !req.getEmail().isBlank()) {
            return req.getEmail().trim();
        }
        return null;
    }
}
