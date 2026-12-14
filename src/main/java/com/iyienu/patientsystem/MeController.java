package com.iyienu.patientsystem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeController {

    private final JdbcTemplate jdbc;

    public MeController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/me")
    public Map<String, Object> me(Authentication auth) {
        String username = auth.getName();
        String role = auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT d.doctor_id, d.name FROM users u JOIN doctors d ON d.doctor_id = u.doctor_id WHERE u.username = ?",
            username);
        Map<String, Object> out = new HashMap<>();
        out.put("username", username);
        out.put("role", role);
        out.put("doctorId", rows.isEmpty() ? null : rows.get(0).get("doctor_id"));
        out.put("doctorName", rows.isEmpty() ? null : rows.get(0).get("name"));
        return out;
    }
}