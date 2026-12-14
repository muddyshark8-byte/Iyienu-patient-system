package com.iyienu.patientsystem;

public class NoAccessException extends RuntimeException {
    private final int patientId;

    public NoAccessException(int patientId) {
        super("You are not on this patient's care team.");
        this.patientId = patientId;
    }

    public int getPatientId() {
        return patientId;
    }
}