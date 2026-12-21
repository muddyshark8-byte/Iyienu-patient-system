package com.iyienu.patientsystem;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DoctorWriteController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public DoctorWriteController(JdbcTemplate jdbc, AuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public record NewDoctor(String name, String specialty, String phone) {}

    @Transactional
    @PostMapping("/api/doctors")
    public ResponseEntity<Map<String, String>> addDoctor(@RequestBody NewDoctor d) {
        if (d.name() == null || d.name().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Name is required."));
        }
        jdbc.update("INSERT INTO doctors (name, specialty, phone) VALUES (?, ?, ?)",
                d.name().trim(), d.specialty(), d.phone());
        audit.log("ADD_DOCTOR", "doctor", null);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "Doctor added."));
    }

    @Transactional
    @PostMapping("/api/doctors/{id}/deactivate")
    public ResponseEntity<Map<String, String>> deactivate(@PathVariable int id) {
        Integer open = jdbc.queryForObject("SELECT COUNT(*) FROM encounters WHERE doctor_id = ? AND status = 'OPEN'", Integer.class, id);
        if (open != null && open > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "This doctor still has " + open + " open encounter(s). Ask them to sign them first."));
        }
        int rows = jdbc.update("UPDATE doctors SET active = FALSE WHERE doctor_id = ? AND active = TRUE", id);
        if (rows == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Doctor not found."));
        }
        audit.log("DEACTIVATE_DOCTOR", "doctor", id);
        return ResponseEntity.ok(Map.of("message", "Doctor deactivated."));
    }
}