package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PatientController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public PatientController(JdbcTemplate jdbc, AuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    @GetMapping("/api/patients")
    public List<Map<String, Object>> getPatients(@RequestParam(required = false) String q) {
        String base = "SELECT patient_id, first_name, last_name, date_of_birth, phone, blood_type "
                    + "FROM patients WHERE active = TRUE";
        if (q == null || q.trim().isEmpty()) {
            audit.log("VIEW_PATIENTS", "patient", null);
            return jdbc.queryForList(base + " ORDER BY patient_id DESC LIMIT 100");
        }
        String term = q.trim();
        if (term.matches("\\d{1,6}")) {
            int pid = Integer.parseInt(term);
            audit.log("SEARCH_PATIENTS", "patient", pid);
            return jdbc.queryForList(base + " AND patient_id = ?", pid);
        }
        String like = "%" + term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        int id = term.matches("\\d{1,9}") ? Integer.parseInt(term) : -1;
        audit.log("SEARCH_PATIENTS", "patient", id > 0 ? id : null);
        return jdbc.queryForList(
            base + " AND (patient_id = ? OR CONCAT(first_name, ' ', last_name) LIKE ? OR phone LIKE ?) "
                 + "ORDER BY patient_id LIMIT 100",
            id, like, like);
    }
}