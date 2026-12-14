package com.iyienu.patientsystem;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    private final AuditService audit;

    public ApiExceptionHandler(AuditService audit) {
        this.audit = audit;
    }

    @ExceptionHandler(NoAccessException.class)
    public ResponseEntity<Map<String, Object>> noAccess(NoAccessException e) {
        audit.log("ACCESS_DENIED", "patient", e.getPatientId());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", "NO_ACCESS");
        body.put("message", e.getMessage());
        body.put("patientId", e.getPatientId());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }
}