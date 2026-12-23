package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StaffAdminController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AccessService access;

    public StaffAdminController(JdbcTemplate jdbc, AuditService audit, AccessService access) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.access = access;
    }

    public record Reset(String newPassword) {}

    private static ResponseEntity<Map<String, Object>> msg(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.<String, Object>of("message", message));
    }

    private boolean isSelf(int id) {
        Integer me = access.me().userId();
        return me != null && me == id;
    }

    private boolean exists(int id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE user_id = ?", Integer.class, id);
        return n != null && n > 0;
    }

    @GetMapping("/api/admin/users")
    public List<Map<String, Object>> list() {
        return jdbc.queryForList(
            "SELECT u.user_id, u.username, u.role, u.active, u.last_login, d.name AS doctor_name, "
            + "CASE WHEN u.locked_until IS NOT NULL AND u.locked_until > NOW() THEN 1 ELSE 0 END AS locked "
            + "FROM users u LEFT JOIN doctors d ON d.doctor_id = u.doctor_id "
            + "ORDER BY u.active DESC, u.role, u.username");
    }

    @Transactional
    @PostMapping("/api/admin/users/{id}/reset-password")
    public ResponseEntity<Map<String, Object>> reset(@PathVariable int id, @RequestBody Reset body) {
        if (!exists(id)) return msg(HttpStatus.NOT_FOUND, "Account not found.");
        if (isSelf(id)) return msg(HttpStatus.BAD_REQUEST, "Use Change password for your own account.");
        String pwProblem = PasswordPolicy.problem(body.newPassword(), null);
        if (pwProblem != null) return msg(HttpStatus.BAD_REQUEST, pwProblem);
        if (body.newPassword() == null || body.newPassword().length() < 10) {
            return msg(HttpStatus.BAD_REQUEST, "The new password must be at least 10 characters.");
        }
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash(body.newPassword(), salt);
        jdbc.update("UPDATE users SET password_hash = ?, salt = ?, failed_attempts = 0, locked_until = NULL, must_change_password = TRUE WHERE user_id = ?",
            hash, salt, id);
        audit.log("RESET_PASSWORD", "user", id);
        return msg(HttpStatus.OK, "Password reset. Share it with the person in private.");
    }

    @Transactional
    @PostMapping("/api/admin/users/{id}/deactivate")
    public ResponseEntity<Map<String, Object>> deactivate(@PathVariable int id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT role FROM users WHERE user_id = ?", id);
        if (rows.isEmpty()) return msg(HttpStatus.NOT_FOUND, "Account not found.");
        if (isSelf(id)) return msg(HttpStatus.BAD_REQUEST, "You cannot deactivate your own account.");
        if ("ADMIN".equals(rows.get(0).get("role"))) {
            Integer others = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND active = TRUE AND user_id <> ?", Integer.class, id);
            if (others == null || others == 0) {
                return msg(HttpStatus.BAD_REQUEST, "At least one active admin must remain.");
            }
        }
        jdbc.update("UPDATE users SET active = FALSE WHERE user_id = ?", id);
        audit.log("DEACTIVATE_USER", "user", id);
        return msg(HttpStatus.OK, "Account deactivated. Any open session ends on its next request.");
    }

    @Transactional
    @PostMapping("/api/admin/users/{id}/reactivate")
    public ResponseEntity<Map<String, Object>> reactivate(@PathVariable int id) {
        if (!exists(id)) return msg(HttpStatus.NOT_FOUND, "Account not found.");
        jdbc.update("UPDATE users SET active = TRUE, failed_attempts = 0, locked_until = NULL WHERE user_id = ?", id);
        audit.log("REACTIVATE_USER", "user", id);
        return msg(HttpStatus.OK, "Account reactivated.");
    }

    @Transactional
    @PostMapping("/api/admin/users/{id}/unlock")
    public ResponseEntity<Map<String, Object>> unlock(@PathVariable int id) {
        if (!exists(id)) return msg(HttpStatus.NOT_FOUND, "Account not found.");
        jdbc.update("UPDATE users SET failed_attempts = 0, locked_until = NULL WHERE user_id = ?", id);
        audit.log("UNLOCK_USER", "user", id);
        return msg(HttpStatus.OK, "Account unlocked.");
    }
}