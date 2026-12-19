package com.iyienu.patientsystem;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/drafts/{patientId}/{encounterId}")
public class DraftController {

    private final JdbcTemplate jdbc;
    private final AccessService access;

    public DraftController(JdbcTemplate jdbc, AccessService access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    @GetMapping
    public ResponseEntity<String> get(@PathVariable int patientId, @PathVariable int encounterId) {
        access.requireAccess(patientId);
        List<String> rows = jdbc.queryForList(
            "SELECT content FROM clerking_draft WHERE user_id = ? AND patient_id = ? AND encounter_id = ?",
            String.class, access.me().userId(), patientId, encounterId);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
            .body(rows.isEmpty() ? "{}" : rows.get(0));
    }

    @PutMapping
    public ResponseEntity<Void> save(@PathVariable int patientId, @PathVariable int encounterId,
                                     @RequestBody String content) {
        access.requireAccess(patientId);
        if (content.length() > 200000) return ResponseEntity.badRequest().build();
        jdbc.update("INSERT INTO clerking_draft (user_id, patient_id, encounter_id, content) VALUES (?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE content = ?",
            access.me().userId(), patientId, encounterId, content, content);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> clear(@PathVariable int patientId, @PathVariable int encounterId) {
        jdbc.update("DELETE FROM clerking_draft WHERE user_id = ? AND patient_id = ? AND encounter_id = ?",
            access.me().userId(), patientId, encounterId);
        return ResponseEntity.noContent().build();
    }
}