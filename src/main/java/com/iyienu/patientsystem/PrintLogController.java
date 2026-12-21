package com.iyienu.patientsystem;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PrintLogController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AccessService access;

    public PrintLogController(JdbcTemplate jdbc, AuditService audit, AccessService access) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.access = access;
    }

    @PostMapping("/api/encounters/{id}/printed")
    public ResponseEntity<Void> printed(@PathVariable int id) {
        List<Integer> p = jdbc.queryForList("SELECT patient_id FROM encounters WHERE encounter_id = ?", Integer.class, id);
        if (p.isEmpty()) return ResponseEntity.notFound().build();
        access.requireAccess(p.get(0));
        audit.log("PRINT_ENCOUNTER", "encounter", id);
        return ResponseEntity.noContent().build();
    }
}