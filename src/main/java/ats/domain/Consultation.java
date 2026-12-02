package ats.domain;

import ats.util.TextUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The consultation a healthcare professional conducts during an ARRIVED
 * appointment (use case Conduct Consultation).
 * Life cycle: started (CO7) -> recorded (CO3) -> [referrals (CO8)] ->
 * [follow-up (CO9)] -> ended (endConsultation).
 */
public class Consultation {
    private static int nextId = 1;

    private int id = nextId++;
    private final Appointment appointment;
    private final HealthcareProfessional professional;
    private ClinicalRecord clinicalRecord; // set by recordConsultation (CO3)
    private String observation;
    private String diagnosis;
    private String treatmentRec;
    private String followUpReq; // blank = no follow-up needed
    private final List<Referral> referrals = new ArrayList<>();
    private final List<Appointment> followUps = new ArrayList<>();
    private boolean inProgress = true;

    /** CO7: created by Appointment.startConsultation(professional). */
    public Consultation(Appointment appointment, HealthcareProfessional professional) {
        if (appointment == null || professional == null) {
            throw new IllegalArgumentException("a consultation needs an appointment and a professional");
        }
        this.appointment = appointment;
        this.professional = professional;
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

    public Appointment getAppointment() {
        return appointment;
    }

    public Patient getPatient() {
        return appointment.getPatient();
    }

    public HealthcareProfessional getProfessional() {
        return professional;
    }

    public ClinicalRecord getClinicalRecord() {
        return clinicalRecord;
    }

    public String getObservation() {
        return observation;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public String getTreatmentRec() {
        return treatmentRec;
    }

    public String getFollowUpReq() {
        return followUpReq;
    }

    public List<Referral> getReferrals() {
        return Collections.unmodifiableList(referrals);
    }

    public List<Appointment> getFollowUps() {
        return Collections.unmodifiableList(followUps);
    }

    public boolean isInProgress() {
        return inProgress;
    }

    public boolean isRecorded() {
        return clinicalRecord != null;
    }

    /**
     * CO3 recordConsultation: observation, diagnosis and treatment are
     * mandatory ("Incomplete clinical record"), followUpReq is optional.
     */
    public void record(ClinicalRecord record, String observation, String diagnosis, String treatmentRec,
            String followUpReq) {
        requireInProgress();
        if (isRecorded()) {
            throw new IllegalStateException("This consultation is already recorded");
        }
        if (record == null || record.getPatient() != getPatient()) {
            throw new IllegalArgumentException("the clinical record must be the patient's");
        }
        if (TextUtil.isBlank(observation) || TextUtil.isBlank(diagnosis) || TextUtil.isBlank(treatmentRec)) {
            throw new IllegalArgumentException("Incomplete clinical record");
        }
        this.observation = observation.trim();
        this.diagnosis = diagnosis.trim();
        this.treatmentRec = treatmentRec.trim();
        this.followUpReq = followUpReq == null ? "" : followUpReq.trim();
        this.clinicalRecord = record;
        record.addConsultation(this);
    }

    /**
     * CO8 issueReferral: a PENDING referral from this consultation's
     * professional, for this consultation's patient.
     */
    public Referral issueReferral(MedicalSpecialty requestedSpecialty, HealthcareProfessional requestedProfessional,
            String reason, String priority) {
        requireInProgress();
        Referral r = new Referral(professional, getPatient(), requestedSpecialty, requestedProfessional,
                reason, priority);
        r.linkConsultation(this);
        referrals.add(r);
        return r;
    }

    /** CO9 requestFollowUp: needs the follow-up requirement (followUpReq) to be set. */
    public Appointment requestFollowUp(LocalDateTime dateTime, String reason) {
        requireInProgress();
        if (!isRecorded() || TextUtil.isBlank(followUpReq)) {
            throw new IllegalStateException("No follow-up requirement recorded for this consultation");
        }
        Appointment followUp = new Appointment(getPatient(), this, dateTime, reason);
        followUps.add(followUp);
        return followUp;
    }

    /** endConsultation: the consultation must have been recorded first. */
    public void end() {
        requireInProgress();
        if (!isRecorded()) {
            throw new IllegalStateException("Incomplete clinical record");
        }
        inProgress = false;
    }

    private void requireInProgress() {
        if (!inProgress) {
            throw new IllegalStateException("This consultation has already ended");
        }
    }

    // ===== Data mappers only: rebuild a saved consultation without the checks =====

    public void restoreDetails(ClinicalRecord record, String observation, String diagnosis, String treatmentRec,
            String followUpReq, boolean inProgress) {
        this.clinicalRecord = record;
        this.observation = observation;
        this.diagnosis = diagnosis;
        this.treatmentRec = treatmentRec;
        this.followUpReq = followUpReq;
        this.inProgress = inProgress;
        if (record != null) {
            record.addConsultation(this);
        }
    }

    public void restoreReferral(Referral r) {
        if (r != null && !referrals.contains(r)) {
            referrals.add(r);
            r.linkConsultation(this);
        }
    }

    public void restoreFollowUp(Appointment a) {
        if (a != null && !followUps.contains(a)) {
            followUps.add(a);
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Consultation #").append(id).append(" on ").append(appointment.getDate())
                .append(" with ").append(professional.getDisplayName())
                .append(inProgress ? " (in progress)" : " (ended)");
        if (isRecorded()) {
            sb.append("\n    observation: ").append(observation)
                    .append("\n    diagnosis:   ").append(diagnosis)
                    .append("\n    treatment:   ").append(treatmentRec)
                    .append("\n    follow-up:   ").append(followUpReq.isEmpty() ? "none" : followUpReq);
        }
        for (Referral r : referrals) {
            sb.append("\n    referral:    ").append(r);
        }
        for (Appointment f : followUps) {
            sb.append("\n    follow-up appointment: ").append(f);
        }
        return sb.toString();
    }
}
