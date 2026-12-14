package com.iyienu.patientsystem;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PatientWriteController {

    private final JdbcTemplate jdbc;

    public PatientWriteController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record NewPatient(String firstName, String lastName, String dateOfBirth, String gender,
                             String phone, String address, String bloodType,
                             String insuranceProvider, String insurancePolicyNumber,
                             String occupation, String religion, String stateOfOrigin,
                             String maritalStatus, String educationLevel) {}

    @GetMapping("/api/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/api/patients")
    public ResponseEntity<Map<String, String>> addPatient(@RequestBody NewPatient p) {
        if (isBlank(p.firstName()) || isBlank(p.lastName())) {
            return bad("First and last names are required.");
        }
        try {
            LocalDate.parse(p.dateOfBirth());
        } catch (DateTimeParseException | NullPointerException e) {
            return bad("Date of birth must be YYYY-MM-DD.");
        }
        jdbc.update(
            "INSERT INTO patients (first_name, last_name, date_of_birth, gender, phone, address, "
            + "blood_type, insurance_provider, insurance_policy_number, occupation, religion, "
            + "state_of_origin, marital_status, education_level) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            p.firstName().trim(), p.lastName().trim(), p.dateOfBirth(), p.gender(), p.phone(),
            p.address(), p.bloodType(), p.insuranceProvider(), p.insurancePolicyNumber(),
            p.occupation(), p.religion(), p.stateOfOrigin(), p.maritalStatus(), p.educationLevel());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "Patient added."));
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static ResponseEntity<Map<String, String>> bad(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}