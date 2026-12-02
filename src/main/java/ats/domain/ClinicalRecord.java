package ats.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A patient's clinical record: one per patient, holding every consultation
 * recorded for that patient (Domain model: Patient 1 -- 1 ClinicalRecord,
 * ClinicalRecord 1 -- * Consultation).
 * Confidential: never exported and only visible to healthcare professionals.
 */
public class ClinicalRecord {
    private static int nextId = 1;

    private int id = nextId++;
    private final Patient patient;
    private final List<Consultation> consultations = new ArrayList<>();

    public ClinicalRecord(Patient patient) {
        if (patient == null) {
            throw new IllegalArgumentException("a clinical record belongs to a patient");
        }
        this.patient = patient;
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

    public Patient getPatient() {
        return patient;
    }

    public List<Consultation> getConsultations() {
        return Collections.unmodifiableList(consultations);
    }

    /** CO3: ClinicalRecord associated with the Consultation. */
    public void addConsultation(Consultation consultation) {
        if (consultation != null && !consultations.contains(consultation)) {
            consultations.add(consultation);
        }
    }

    @Override
    public String toString() {
        return "Clinical record #" + id + " of " + patient.getFullName() + " (" + consultations.size()
                + " consultation" + (consultations.size() == 1 ? "" : "s") + ")";
    }
}
