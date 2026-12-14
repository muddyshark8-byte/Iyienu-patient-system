package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DoctorController {

    private final JdbcTemplate jdbc;

    public DoctorController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/doctors")
    public List<Map<String, Object>> getDoctors() {
        return jdbc.queryForList(
            "SELECT doctor_id, name, specialty, phone FROM doctors WHERE active = TRUE ORDER BY doctor_id");
    }
}