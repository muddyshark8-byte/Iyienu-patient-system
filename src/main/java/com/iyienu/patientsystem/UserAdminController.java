package com.iyienu.patientsystem;

import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserAdminController {

    private static final Set<String> ROLES = Set.of("ADMIN", "DOCTOR", "RECEPTIONIST");

    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public UserAdminController(JdbcTemplate jdbc, AuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public record NewUser(String username, String password, String role, Integer doctorId) {}

    @Transactional
    @PostMapping("/api/users")
    public ResponseEntity<Map<String, String>> create(@RequestBody NewUser u) {
        String username = u.username() == null ? "" : u.username().trim();
        String role = u.role() == null ? "" : u.role().trim().toUpperCase();

        if (username.isEmpty()) return reply(HttpStatus.BAD_REQUEST, "Username is required.");
        String pwProblem = PasswordPolicy.problem(u.password(), username);
        if (pwProblem != null) return reply(HttpStatus.BAD_REQUEST, pwProblem);
        if (u.password() == null || u.password().length() < 10) {
            return reply(HttpStatus.BAD_REQUEST, "Password must be at least 10 characters.");
        }
        if (!ROLES.contains(role)) return reply(HttpStatus.BAD_REQUEST, "Role must be ADMIN, DOCTOR or RECEPTIONIST.");

        Integer taken = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE username = ?", Integer.class, username);
        if (taken != null && taken > 0) return reply(HttpStatus.CONFLICT, "That username is already taken.");

        Integer doctorId = null;
        if (role.equals("DOCTOR")) {
            if (u.doctorId() == null) return reply(HttpStatus.BAD_REQUEST, "Choose the doctor this login belongs to.");
            Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM doctors WHERE doctor_id = ? AND active = TRUE", Integer.class, u.doctorId());
            if (n == null || n == 0) return reply(HttpStatus.BAD_REQUEST, "That doctor does not exist.");
            doctorId = u.doctorId();
        }

        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash(u.password(), salt);
        jdbc.update("INSERT INTO users (username, password_hash, salt, role, doctor_id, must_change_password) VALUES (?, ?, ?, ?, ?, TRUE)",
            username, hash, salt, role, doctorId);
        audit.log("CREATE_USER", "user", null);
        return reply(HttpStatus.CREATED, "Login created.");
    }

    private static ResponseEntity<Map<String, String>> reply(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}