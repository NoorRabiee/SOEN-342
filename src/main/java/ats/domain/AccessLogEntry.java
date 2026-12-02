package ats.domain;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * One access to a patient's clinical information by a healthcare
 * professional (CO7: "the access to clinical information is logged").
 * One row of the AccessLog table.
 */
public class AccessLogEntry {
    private static int nextId = 1;

    private int id = nextId++;
    private final HealthcareProfessional professional;
    private final Patient patient;
    private final LocalDateTime timestamp;

    public AccessLogEntry(HealthcareProfessional professional, Patient patient, LocalDateTime timestamp) {
        if (professional == null || patient == null || timestamp == null) {
            throw new IllegalArgumentException("professional, patient and time are required");
        }
        this.professional = professional;
        this.patient = patient;
        this.timestamp = timestamp.truncatedTo(ChronoUnit.SECONDS);
    }

    public int getId() {
        return id;
    }

    /** Data mappers only: gives a loaded object its database id. */
    public void restoreId(int id) {
        this.id = id;
        if (id >= nextId) {
            nextId = id + 1;
        }
    }

    public HealthcareProfessional getProfessional() {
        return professional;
    }

    public Patient getPatient() {
        return patient;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return timestamp.toString().replace('T', ' ') + "  " + professional.getDisplayName()
                + " accessed the clinical information of " + patient.getFullName();
    }
}
