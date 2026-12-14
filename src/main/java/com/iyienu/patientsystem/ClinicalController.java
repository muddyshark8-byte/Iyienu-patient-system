package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ClinicalController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AccessService access;

    public ClinicalController(JdbcTemplate jdbc, AuditService audit, AccessService access) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.access = access;
    }

    @GetMapping("/api/patients/{patientId}/allergies")
    public List<Map<String, Object>> getAllergies(@PathVariable int patientId) {
        access.requireAccess(patientId);
        audit.log("VIEW_ALLERGIES", "patient", patientId);
        return jdbc.queryForList(
            "SELECT allergy_id, allergy_name, severity, reaction " +
            "FROM allergies WHERE patient_id = ? ORDER BY allergy_id",
            patientId);
    }

    @GetMapping("/api/patients/{patientId}/encounters")
    public List<Map<String, Object>> getEncounters(@PathVariable int patientId) {
        access.requireAccess(patientId);
        audit.log("VIEW_ENCOUNTER_LIST", "patient", patientId);
        return jdbc.queryForList(
            "SELECT e.encounter_id, e.encounter_date, e.status, e.presenting_complaint, e.signed_at, " +
            "e.doctor_id, d.name AS doctor_name " +
            "FROM encounters e LEFT JOIN doctors d ON d.doctor_id = e.doctor_id " +
            "WHERE e.patient_id = ? ORDER BY e.encounter_date DESC",
            patientId);
    }
}