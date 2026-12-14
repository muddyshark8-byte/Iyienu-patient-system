package com.iyienu.patientsystem;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EncounterController {

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final AccessService access;

    public EncounterController(JdbcTemplate jdbc, AuditService audit, AccessService access) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.access = access;
    }

    public record Clerking(Integer patientId, String informantName, String informantRelationship,
                           String informantPhone, String presentingComplaint,
                           String historyOfPresentingComplaint, String pastMedicalSurgicalHistory,
                           String drugHistory, String familyHistory, String socialHistory,
                           String systemsReview, String summary) {}

    public record NewDiagnosis(String description, String icd10Code, String type) {}

    public record NewAddendum(String note) {}

    public record NewAllergy(String allergyName, String severity, String reaction) {}

    // ---------- helpers ----------

    private Map<String, Object> myUser() {
        String username = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName();
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT user_id, doctor_id FROM users WHERE username = ?", username);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Integer myDoctorId() {
        Map<String, Object> u = myUser();
        if (u == null || u.get("doctor_id") == null) return null;
        return ((Number) u.get("doctor_id")).intValue();
    }

    private boolean patientExists(int patientId) {
        Integer n = jdbc.queryForObject(
            "SELECT COUNT(*) FROM patients WHERE patient_id = ? AND active = TRUE", Integer.class, patientId);
        return n != null && n > 0;
    }

    private Integer patientOfEncounter(int encounterId) {
        List<Map<String, Object>> r = jdbc.queryForList("SELECT patient_id FROM encounters WHERE encounter_id = ?", encounterId);
        return r.isEmpty() ? null : ((Number) r.get(0).get("patient_id")).intValue();
    }

    private static ResponseEntity<Map<String, Object>> msg(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.<String, Object>of("message", message));
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static void setClerking(PreparedStatement ps, Clerking c, int start) throws SQLException {
        ps.setString(start, c.informantName());
        ps.setString(start + 1, c.informantRelationship());
        ps.setString(start + 2, c.informantPhone());
        ps.setString(start + 3, c.presentingComplaint());
        ps.setString(start + 4, c.historyOfPresentingComplaint());
        ps.setString(start + 5, c.pastMedicalSurgicalHistory());
        ps.setString(start + 6, c.drugHistory());
        ps.setString(start + 7, c.familyHistory());
        ps.setString(start + 8, c.socialHistory());
        ps.setString(start + 9, c.systemsReview());
        ps.setString(start + 10, c.summary());
    }

    // ---------- encounters ----------

    @Transactional
    @PostMapping("/api/encounters")
    public ResponseEntity<Map<String, Object>> newEncounter(@RequestBody Clerking c) {
        Integer doctorId = myDoctorId();
        if (doctorId == null) {
            return msg(HttpStatus.FORBIDDEN, "Your login is not linked to a doctor record.");
        }
        if (c.patientId() == null || !patientExists(c.patientId())) {
            return msg(HttpStatus.NOT_FOUND, "Patient not found.");
        }
        access.requireAccess(c.patientId());
        String sql = "INSERT INTO encounters (patient_id, doctor_id, informant_name, informant_relationship, "
            + "informant_phone, presenting_complaint, history_of_presenting_complaint, "
            + "past_medical_surgical_history, drug_history, family_history, social_history, "
            + "systems_review, summary) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, c.patientId());
            ps.setInt(2, doctorId);
            setClerking(ps, c, 3);
            return ps;
        }, keys);
        int id = keys.getKey().intValue();
        access.joinTeamOnEncounter(c.patientId());
        audit.log("START_ENCOUNTER", "encounter", id);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.<String, Object>of("message", "Encounter saved as OPEN.", "encounterId", id));
    }

    @Transactional
    @PutMapping("/api/encounters/{id}")
    public ResponseEntity<Map<String, Object>> editEncounter(@PathVariable int id, @RequestBody Clerking c) {
        Integer doctorId = myDoctorId();
        if (doctorId == null) {
            return msg(HttpStatus.FORBIDDEN, "Your login is not linked to a doctor record.");
        }
        int rows = jdbc.update(
            "UPDATE encounters SET informant_name = ?, informant_relationship = ?, informant_phone = ?, "
            + "presenting_complaint = ?, history_of_presenting_complaint = ?, "
            + "past_medical_surgical_history = ?, drug_history = ?, family_history = ?, "
            + "social_history = ?, systems_review = ?, summary = ? "
            + "WHERE encounter_id = ? AND doctor_id = ? AND status = 'OPEN'",
            c.informantName(), c.informantRelationship(), c.informantPhone(), c.presentingComplaint(),
            c.historyOfPresentingComplaint(), c.pastMedicalSurgicalHistory(), c.drugHistory(),
            c.familyHistory(), c.socialHistory(), c.systemsReview(), c.summary(), id, doctorId);
        if (rows == 0) {
            return msg(HttpStatus.CONFLICT, "Could not edit: the encounter must be yours and still OPEN. "
                + "A signed encounter can only change by addendum.");
        }
        audit.log("EDIT_ENCOUNTER", "encounter", id);
        return msg(HttpStatus.OK, "Encounter updated.");
    }

    @Transactional
    @PostMapping("/api/encounters/{id}/diagnoses")
    public ResponseEntity<Map<String, Object>> addDiagnosis(@PathVariable int id, @RequestBody NewDiagnosis d) {
        Integer doctorId = myDoctorId();
        if (doctorId == null) {
            return msg(HttpStatus.FORBIDDEN, "Your login is not linked to a doctor record.");
        }
        if (blank(d.description())) {
            return msg(HttpStatus.BAD_REQUEST, "Diagnosis cannot be empty.");
        }
        String type = d.type() == null ? "" : d.type().trim().toUpperCase();
        if (!type.equals("PRIMARY") && !type.equals("SECONDARY")) {
            return msg(HttpStatus.BAD_REQUEST, "Type must be PRIMARY or SECONDARY.");
        }
        String code = blank(d.icd10Code()) ? null : d.icd10Code().trim().toUpperCase();
        int rows = jdbc.update(
            "INSERT INTO diagnoses (encounter_id, description, icd10_code, type) "
            + "SELECT ?, ?, ?, ? FROM encounters WHERE encounter_id = ? AND doctor_id = ? AND status = 'OPEN'",
            id, d.description().trim(), code, type, id, doctorId);
        if (rows == 0) {
            return msg(HttpStatus.CONFLICT, "Could not add: the encounter must be yours and still OPEN.");
        }
        audit.log("ADD_DIAGNOSIS", "encounter", id);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.<String, Object>of("message", "Diagnosis added."));
    }

    @Transactional
    @PostMapping("/api/encounters/{id}/sign")
    public ResponseEntity<Map<String, Object>> sign(@PathVariable int id) {
        Integer doctorId = myDoctorId();
        if (doctorId == null) {
            return msg(HttpStatus.FORBIDDEN, "Your login is not linked to a doctor record.");
        }
        int rows = jdbc.update(
            "UPDATE encounters SET status = 'SIGNED', signed_at = NOW() "
            + "WHERE encounter_id = ? AND doctor_id = ? AND status = 'OPEN'", id, doctorId);
        if (rows == 0) {
            return msg(HttpStatus.CONFLICT, "Could not sign: the encounter must be yours and still OPEN.");
        }
        audit.log("SIGN_ENCOUNTER", "encounter", id);
        Integer diagnoses = jdbc.queryForObject(
            "SELECT COUNT(*) FROM diagnoses WHERE encounter_id = ?", Integer.class, id);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "Encounter signed and locked.");
        if (diagnoses == null || diagnoses == 0) {
            body.put("warning", "No diagnosis is recorded on this encounter.");
        }
        return ResponseEntity.ok(body);
    }

    @Transactional
    @PostMapping("/api/encounters/{id}/addenda")
    public ResponseEntity<Map<String, Object>> addAddendum(@PathVariable int id, @RequestBody NewAddendum a) {
        Map<String, Object> user = myUser();
        if (user == null) {
            return msg(HttpStatus.FORBIDDEN, "Unknown user.");
        }
        Integer patientId = patientOfEncounter(id);
        if (patientId == null) {
            return msg(HttpStatus.NOT_FOUND, "Encounter not found.");
        }
        access.requireAccess(patientId);
        if (blank(a.note())) {
            return msg(HttpStatus.BAD_REQUEST, "Addendum cannot be empty.");
        }
        int userId = ((Number) user.get("user_id")).intValue();
        int rows = jdbc.update(
            "INSERT INTO encounter_addenda (encounter_id, author_user_id, note) "
            + "SELECT ?, ?, ? FROM encounters WHERE encounter_id = ? AND status = 'SIGNED'",
            id, userId, a.note().trim(), id);
        if (rows == 0) {
            return msg(HttpStatus.CONFLICT, "Addenda can only be added to a SIGNED encounter.");
        }
        audit.log("ADD_ADDENDUM", "encounter", id);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.<String, Object>of("message", "Addendum recorded."));
    }

    @GetMapping("/api/encounters/{id}")
    public ResponseEntity<Map<String, Object>> view(@PathVariable int id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT * FROM encounters WHERE encounter_id = ?", id);
        if (rows.isEmpty()) {
            return msg(HttpStatus.NOT_FOUND, "Encounter not found.");
        }
        Map<String, Object> encounter = rows.get(0);
        int patientId = ((Number) encounter.get("patient_id")).intValue();
        access.requireAccess(patientId);
        audit.log("VIEW_ENCOUNTER", "encounter", id);

        Map<String, Object> encWithDoctor = new LinkedHashMap<>(encounter);
        encWithDoctor.put("doctor_name", jdbc.queryForList("SELECT name FROM doctors WHERE doctor_id = ?", encounter.get("doctor_id"))
            .stream().findFirst().map(r -> r.get("name")).orElse(null));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("encounter", encWithDoctor);
        out.put("patient", jdbc.queryForList(
            "SELECT first_name, last_name, date_of_birth, gender, address, occupation, religion, "
            + "state_of_origin, marital_status, education_level FROM patients WHERE patient_id = ?",
            patientId).stream().findFirst().orElse(null));
        out.put("diagnoses", jdbc.queryForList(
            "SELECT description, icd10_code, type FROM diagnoses WHERE encounter_id = ? ORDER BY type, diagnosis_id", id));
        out.put("allergies", jdbc.queryForList(
            "SELECT allergy_name, severity, reaction FROM allergies WHERE patient_id = ?", patientId));
        out.put("addenda", jdbc.queryForList(
            "SELECT a.created_at, u.username, a.note FROM encounter_addenda a "
            + "JOIN users u ON u.user_id = a.author_user_id WHERE a.encounter_id = ? "
            + "ORDER BY a.created_at, a.addendum_id", id));
        return ResponseEntity.ok(out);
    }

    // ---------- allergies ----------

    @Transactional
    @PostMapping("/api/patients/{patientId}/allergies")
    public ResponseEntity<Map<String, Object>> addAllergy(@PathVariable int patientId, @RequestBody NewAllergy a) {
        if (!patientExists(patientId)) {
            return msg(HttpStatus.NOT_FOUND, "Patient not found.");
        }
        access.requireAccess(patientId);
        if (blank(a.allergyName())) {
            return msg(HttpStatus.BAD_REQUEST, "Allergen cannot be empty.");
        }
        jdbc.update("INSERT INTO allergies (patient_id, allergy_name, severity, reaction) VALUES (?, ?, ?, ?)",
            patientId, a.allergyName().trim(), a.severity(), a.reaction());
        audit.log("ADD_ALLERGY", "patient", patientId);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.<String, Object>of("message", "Allergy recorded."));
    }
}