package com.clinic.controller;

import com.clinic.dto.PaymentReceipt;
import com.clinic.dto.PaymentRequest;
import com.clinic.service.ClinicService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final ClinicService clinicService;

    public PaymentController(ClinicService clinicService) {
        this.clinicService = clinicService;
    }

    @PostMapping("/pay")
    public PaymentReceipt payInvoice(@RequestBody PaymentRequest request) {
        return clinicService.processPayment(request);
    }
}
