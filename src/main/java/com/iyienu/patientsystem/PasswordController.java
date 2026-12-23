package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PasswordController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public PasswordController(JdbcTemplate jdbc, AuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public record ChangePassword(String currentPassword, String newPassword) {}

    @Transactional
    @PostMapping("/api/me/password")
    public ResponseEntity<Map<String, String>> change(@RequestBody ChangePassword body, Authentication auth) {
        if (body.currentPassword() == null || body.newPassword() == null || body.newPassword().length() < 10) {
            return reply(HttpStatus.BAD_REQUEST, "The new password must be at least 10 characters.");
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT user_id, password_hash, salt FROM users WHERE username = ? AND active = TRUE", auth.getName());
        if (rows.isEmpty()) return reply(HttpStatus.FORBIDDEN, "Unknown user.");

        Map<String, Object> u = rows.get(0);
        boolean ok = PasswordUtil.verify(body.currentPassword(), (String) u.get("salt"), (String) u.get("password_hash"));
        if (!ok) return reply(HttpStatus.BAD_REQUEST, "Your current password is incorrect.");
        String pwProblem = PasswordPolicy.problem(body.newPassword(), auth.getName());
        if (pwProblem != null) return reply(HttpStatus.BAD_REQUEST, pwProblem);
        if (body.currentPassword().equals(body.newPassword())) {
            return reply(HttpStatus.BAD_REQUEST, "Choose a password different from the current one.");
        }

        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash(body.newPassword(), salt);
        int userId = ((Number) u.get("user_id")).intValue();
        jdbc.update("UPDATE users SET password_hash = ?, salt = ?, must_change_password = FALSE WHERE user_id = ?", hash, salt, userId);
        audit.log("CHANGE_PASSWORD", "user", userId);
        return reply(HttpStatus.OK, "Password changed.");
    }

    private static ResponseEntity<Map<String, String>> reply(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}