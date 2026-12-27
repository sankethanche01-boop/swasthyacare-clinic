package com.clinic.controller;

import com.clinic.dao.MedicineDao;
import com.clinic.model.Medicine;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/medicines")
public class MedicineController {

    private final MedicineDao medicineDao;

    public MedicineController(MedicineDao medicineDao) {
        this.medicineDao = medicineDao;
    }

    @GetMapping
    public List<Medicine> listMedicines() {
        return medicineDao.findAll();
    }
}
