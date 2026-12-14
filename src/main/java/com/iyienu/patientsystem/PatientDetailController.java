package com.iyienu.patientsystem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PatientDetailController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AccessService access;

    public PatientDetailController(JdbcTemplate jdbc, AuditService audit, AccessService access) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.access = access;
    }

    @GetMapping("/api/patients/{id}")
    public ResponseEntity<Map<String, Object>> get(@PathVariable int id, Authentication auth) {
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT patient_id, first_name, last_name, date_of_birth, gender, phone, address, blood_type, "
            + "insurance_provider, insurance_policy_number, occupation, religion, state_of_origin, "
            + "marital_status, education_level FROM patients WHERE patient_id = ? AND active = TRUE", id);
        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.<String, Object>of("message", "Patient not found."));
        }
        Map<String, Object> p = rows.get(0);
        boolean doctor = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_DOCTOR"));
        if (doctor && !access.canAccess(id)) {
            Map<String, Object> limited = new LinkedHashMap<>();
            limited.put("patient_id", p.get("patient_id"));
            limited.put("first_name", p.get("first_name"));
            limited.put("last_name", p.get("last_name"));
            limited.put("date_of_birth", p.get("date_of_birth"));
            limited.put("gender", p.get("gender"));
            limited.put("restricted", true);
            return ResponseEntity.ok(limited);
        }
        audit.log("VIEW_PATIENT", "patient", id);
        return ResponseEntity.ok(p);
    }
}