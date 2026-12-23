package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
public class PhotoController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AccessService access;

    public PhotoController(JdbcTemplate jdbc, AuditService audit, AccessService access) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.access = access;
    }

    private static ResponseEntity<Map<String, String>> reply(HttpStatus s, String m) {
        return ResponseEntity.status(s).body(Map.of("message", m));
    }

    @GetMapping("/api/photo-ids")
    public List<Integer> ids() {
        return jdbc.queryForList("SELECT patient_id FROM patient_photo", Integer.class);
    }

    @GetMapping("/api/patients/{id}/photo")
    public ResponseEntity<byte[]> get(@PathVariable int id) {
        List<byte[]> rows = jdbc.query("SELECT content FROM patient_photo WHERE patient_id = ?",
            (rs, n) -> rs.getBytes(1), id);
        if (rows.isEmpty()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
            .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300").body(rows.get(0));
    }

    @Transactional
    @PutMapping(value = "/api/patients/{id}/photo", consumes = MediaType.ALL_VALUE)
    public ResponseEntity<Map<String, String>> put(@PathVariable int id, @RequestBody byte[] data,
            @RequestHeader(value = "X-Photo-Consent", required = false) String consent) {
        if (!"yes".equals(consent)) return reply(HttpStatus.BAD_REQUEST, "Patient consent is required.");
        boolean jpeg = data.length >= 4 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF;
        if (!jpeg || data.length > 400000) return reply(HttpStatus.BAD_REQUEST, "Use a JPEG photo under 400 KB.");
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM patients WHERE patient_id = ? AND active = TRUE", Integer.class, id);
        if (n == null || n == 0) return reply(HttpStatus.NOT_FOUND, "Patient not found.");
        String who = access.me().username();
        jdbc.update("INSERT INTO patient_photo (patient_id, content, updated_by) VALUES (?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE content = ?, updated_by = ?", id, data, who, data, who);
        audit.log("SET_PHOTO", "patient", id);
        return reply(HttpStatus.OK, "Photo saved.");
    }

    @Transactional
    @DeleteMapping("/api/patients/{id}/photo")
    public ResponseEntity<Map<String, String>> delete(@PathVariable int id) {
        jdbc.update("DELETE FROM patient_photo WHERE patient_id = ?", id);
        audit.log("REMOVE_PHOTO", "patient", id);
        return reply(HttpStatus.OK, "Photo removed.");
    }
}