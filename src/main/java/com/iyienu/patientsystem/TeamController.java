package com.iyienu.patientsystem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TeamController {

    private static final Set<String> REASONS = Set.of("COVERING", "CONSULT", "HANDOVER", "EMERGENCY");
    private static final Set<String> ROLES = Set.of("PRIMARY", "CONSULTING", "COVERING");

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AccessService access;

    public TeamController(JdbcTemplate jdbc, AuditService audit, AccessService access) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.access = access;
    }

    public record BreakGlass(String reason, String note) {}

    public record Assign(Integer doctorId, String role) {}

    private static ResponseEntity<Map<String, Object>> msg(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.<String, Object>of("message", message));
    }

    private boolean patientExists(int id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM patients WHERE patient_id = ? AND active = TRUE", Integer.class, id);
        return n != null && n > 0;
    }

    @GetMapping("/api/patients/{id}/access")
    public Map<String, Object> myAccess(@PathVariable int id) {
        String a = access.accessFor(id);
        Map<String, Object> out = new HashMap<>();
        out.put("access", a);
        if (a.equals("TEAM")) {
            List<Map<String, Object>> r = jdbc.queryForList(
                "SELECT role FROM care_team WHERE patient_id = ? AND doctor_id = ? AND ended_at IS NULL",
                id, access.me().doctorId());
            out.put("teamRole", r.isEmpty() ? null : r.get(0).get("role"));
        }
        return out;
    }

    @Transactional
    @PostMapping("/api/patients/{id}/break-glass")
    public ResponseEntity<Map<String, Object>> breakGlass(@PathVariable int id, @RequestBody BreakGlass b) {
        if (!patientExists(id)) return msg(HttpStatus.NOT_FOUND, "Patient not found.");
        String reason = b.reason() == null ? "" : b.reason().trim().toUpperCase();
        if (!REASONS.contains(reason)) return msg(HttpStatus.BAD_REQUEST, "Choose a reason.");
        String note = b.note() == null ? "" : b.note().trim();
        if (!reason.equals("EMERGENCY") && note.length() < 5) {
            return msg(HttpStatus.BAD_REQUEST, "Add a short note explaining why you need this chart.");
        }
        if (note.length() > 500) return msg(HttpStatus.BAD_REQUEST, "Keep the note under 500 characters.");

        String current = access.accessFor(id);
        if (current.equals("TEAM") || current.equals("UNASSIGNED")) {
            return msg(HttpStatus.OK, "You can already open this chart.");
        }
        AccessService.Me me = access.me();
        if (me.doctorId() == null) return msg(HttpStatus.FORBIDDEN, "Your login is not linked to a doctor record.");

        jdbc.update(
            "INSERT INTO break_glass_log (user_id, username, doctor_id, patient_id, reason, note) VALUES (?, ?, ?, ?, ?, ?)",
            me.userId(), me.username(), me.doctorId(), id, reason, note.isEmpty() ? null : note);
        audit.log("BREAK_GLASS", "patient", id);
        return msg(HttpStatus.OK, "Access recorded. It lasts 8 hours.");
    }

    @GetMapping("/api/patients/{id}/team")
    public List<Map<String, Object>> team(@PathVariable int id, Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (!admin) access.requireAccess(id);
        return jdbc.queryForList(
            "SELECT c.team_id, c.doctor_id, d.name AS doctor_name, d.specialty, c.role, c.assigned_at "
            + "FROM care_team c JOIN doctors d ON d.doctor_id = c.doctor_id "
            + "WHERE c.patient_id = ? AND c.ended_at IS NULL "
            + "ORDER BY FIELD(c.role, 'PRIMARY', 'CONSULTING', 'COVERING'), c.assigned_at", id);
    }

    @Transactional
    @PostMapping("/api/patients/{id}/team")
    public ResponseEntity<Map<String, Object>> assign(@PathVariable int id, @RequestBody Assign a) {
        if (!patientExists(id)) return msg(HttpStatus.NOT_FOUND, "Patient not found.");
        String role = a.role() == null ? "" : a.role().trim().toUpperCase();
        if (!ROLES.contains(role)) return msg(HttpStatus.BAD_REQUEST, "Choose a role.");
        if (a.doctorId() == null) return msg(HttpStatus.BAD_REQUEST, "Choose a doctor.");
        Integer docOk = jdbc.queryForObject(
            "SELECT COUNT(*) FROM doctors WHERE doctor_id = ? AND active = TRUE", Integer.class, a.doctorId());
        if (docOk == null || docOk == 0) return msg(HttpStatus.BAD_REQUEST, "That doctor does not exist.");

        if (role.equals("PRIMARY")) {
            jdbc.update("UPDATE care_team SET role = 'CONSULTING' WHERE patient_id = ? AND role = 'PRIMARY' "
                + "AND ended_at IS NULL AND doctor_id <> ?", id, a.doctorId());
        }
        int changed = jdbc.update("UPDATE care_team SET role = ? WHERE patient_id = ? AND doctor_id = ? AND ended_at IS NULL",
            role, id, a.doctorId());
        if (changed == 0) {
            jdbc.update("INSERT INTO care_team (patient_id, doctor_id, role, assigned_by_user_id) VALUES (?, ?, ?, ?)",
                id, a.doctorId(), role, access.me().userId());
        }
        audit.log("ASSIGN_DOCTOR", "patient", id);
        return msg(HttpStatus.OK, "Care team updated.");
    }

    @Transactional
    @PostMapping("/api/patients/{id}/team/{teamId}/end")
    public ResponseEntity<Map<String, Object>> end(@PathVariable int id, @PathVariable int teamId) {
        int rows = jdbc.update("UPDATE care_team SET ended_at = NOW() WHERE team_id = ? AND patient_id = ? AND ended_at IS NULL",
            teamId, id);
        if (rows == 0) return msg(HttpStatus.NOT_FOUND, "That assignment was not found.");
        audit.log("END_ASSIGNMENT", "patient", id);
        return msg(HttpStatus.OK, "Doctor removed from the care team.");
    }

    @GetMapping("/api/my-patients")
    public List<Map<String, Object>> myPatients() {
        Integer doctorId = access.me().doctorId();
        if (doctorId == null) return List.of();
        return jdbc.queryForList(
            "SELECT p.patient_id, p.first_name, p.last_name, p.date_of_birth, p.phone, c.role AS team_role, "
            + "(SELECT MAX(e.encounter_date) FROM encounters e WHERE e.patient_id = p.patient_id) AS last_encounter, "
            + "(SELECT COUNT(*) FROM encounters e WHERE e.patient_id = p.patient_id AND e.doctor_id = c.doctor_id "
            + "AND e.status = 'OPEN') AS open_encounters "
            + "FROM care_team c JOIN patients p ON p.patient_id = c.patient_id "
            + "WHERE c.doctor_id = ? AND c.ended_at IS NULL AND p.active = TRUE "
            + "ORDER BY (open_encounters > 0) DESC, last_encounter DESC, p.patient_id DESC", doctorId);
    }

    @GetMapping("/api/admin/break-glass")
    public List<Map<String, Object>> breakGlassLog() {
        return jdbc.queryForList(
            "SELECT b.log_id, b.username, b.patient_id, CONCAT(p.first_name, ' ', p.last_name) AS patient_name, "
            + "b.reason, b.note, b.accessed_at, b.reviewed_by, b.reviewed_at "
            + "FROM break_glass_log b JOIN patients p ON p.patient_id = b.patient_id "
            + "ORDER BY (b.reviewed_at IS NULL) DESC, b.accessed_at DESC LIMIT 200");
    }

    @Transactional
    @PostMapping("/api/admin/break-glass/{logId}/review")
    public ResponseEntity<Map<String, Object>> review(@PathVariable int logId, Authentication auth) {
        int rows = jdbc.update("UPDATE break_glass_log SET reviewed_by = ?, reviewed_at = NOW() "
            + "WHERE log_id = ? AND reviewed_at IS NULL", auth.getName(), logId);
        if (rows == 0) return msg(HttpStatus.NOT_FOUND, "Entry not found or already reviewed.");
        audit.log("REVIEW_BREAK_GLASS", "break_glass", logId);
        return msg(HttpStatus.OK, "Marked as reviewed.");
    }
}