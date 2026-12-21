package com.iyienu.patientsystem;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PatientEditController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AccessService access;

    public PatientEditController(JdbcTemplate jdbc, AuditService audit, AccessService access) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.access = access;
    }

    private static ResponseEntity<Map<String, String>> reply(HttpStatus s, String m) {
        return ResponseEntity.status(s).body(Map.of("message", m));
    }

    private boolean exists(int id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM patients WHERE patient_id = ? AND active = TRUE", Integer.class, id);
        return n != null && n > 0;
    }

    @Transactional
    @PutMapping("/api/patients/{id}")
    public ResponseEntity<Map<String, String>> edit(@PathVariable int id,
            @RequestBody PatientWriteController.NewPatient p, Authentication auth) {
        boolean doctor = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_DOCTOR"));
        if (doctor) access.requireAccess(id);
        if (!exists(id)) return reply(HttpStatus.NOT_FOUND, "Patient not found.");
        if (p.firstName() == null || p.firstName().trim().isEmpty() || p.lastName() == null || p.lastName().trim().isEmpty()) {
            return reply(HttpStatus.BAD_REQUEST, "First and last names are required.");
        }
        try {
            LocalDate.parse(p.dateOfBirth());
        } catch (DateTimeParseException | NullPointerException e) {
            return reply(HttpStatus.BAD_REQUEST, "Date of birth must be YYYY-MM-DD.");
        }
        jdbc.update("UPDATE patients SET first_name = ?, last_name = ?, date_of_birth = ?, gender = ?, phone = ?, address = ?, "
            + "blood_type = ?, insurance_provider = ?, insurance_policy_number = ?, occupation = ?, religion = ?, "
            + "state_of_origin = ?, marital_status = ?, education_level = ? WHERE patient_id = ? AND active = TRUE",
            p.firstName().trim(), p.lastName().trim(), p.dateOfBirth(), p.gender(), p.phone(), p.address(),
            p.bloodType(), p.insuranceProvider(), p.insurancePolicyNumber(), p.occupation(), p.religion(),
            p.stateOfOrigin(), p.maritalStatus(), p.educationLevel(), id);
        audit.log("EDIT_PATIENT", "patient", id);
        return reply(HttpStatus.OK, "Patient updated.");
    }

    @Transactional
    @PostMapping("/api/patients/{id}/deactivate")
    public ResponseEntity<Map<String, String>> deactivate(@PathVariable int id) {
        if (!exists(id)) return reply(HttpStatus.NOT_FOUND, "Patient not found.");
        Integer open = jdbc.queryForObject("SELECT COUNT(*) FROM encounters WHERE patient_id = ? AND status = 'OPEN'", Integer.class, id);
        if (open != null && open > 0) {
            return reply(HttpStatus.CONFLICT, "This patient has " + open + " open encounter(s). The doctor must sign them first.");
        }
        jdbc.update("UPDATE patients SET active = FALSE WHERE patient_id = ? AND active = TRUE", id);
        audit.log("DEACTIVATE_PATIENT", "patient", id);
        return reply(HttpStatus.OK, "Patient deactivated.");
    }
}