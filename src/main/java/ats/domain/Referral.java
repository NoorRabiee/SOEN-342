package ats.domain;

import ats.util.TextUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A consultation request: records the referring professional, the requested
 * specialty or professional, the clinical reason, priority and status.
 * A referral may result in one or more appointments.
 */
public class Referral {
    private static int nextId = 1;

    private int id = nextId++;
    private final HealthcareProfessional referringProfessional;
    private final Patient patient;
    private final MedicalSpecialty requestedSpecialty;          // 0..1
    private final HealthcareProfessional requestedProfessional; // 0..1
    private final String reason;
    private final String priority;
    private ReferralStatus status = ReferralStatus.PENDING;
    private Consultation consultation; // 0..1, the consultation that issued it (CO8)
    private final List<Appointment> appointments = new ArrayList<>();

    public Referral(HealthcareProfessional referringProfessional, Patient patient,
            MedicalSpecialty requestedSpecialty, HealthcareProfessional requestedProfessional,
            String reason, String priority) {
        // OCL: every referral must identify a referring professional
        if (referringProfessional == null) {
            throw new IllegalArgumentException("a referral must identify a referring professional");
        }
        // OCL: every referral must identify a requested specialty or professional
        if (requestedSpecialty == null && requestedProfessional == null) {
            throw new IllegalArgumentException("a referral must identify a requested specialty or professional");
        }
        if (patient == null) {
            throw new IllegalArgumentException("a referral is for a patient");
        }
        this.referringProfessional = referringProfessional;
        this.patient = patient;
        this.requestedSpecialty = requestedSpecialty;
        this.requestedProfessional = requestedProfessional;
        this.reason = reason == null ? "" : reason.trim();
        this.priority = TextUtil.isBlank(priority) ? "ROUTINE" : priority.trim().toUpperCase();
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

    public HealthcareProfessional getReferringProfessional() {
        return referringProfessional;
    }

    public Patient getPatient() {
        return patient;
    }

    public MedicalSpecialty getRequestedSpecialty() {
        return requestedSpecialty;
    }

    public HealthcareProfessional getRequestedProfessional() {
        return requestedProfessional;
    }

    /** The "reqSpecialtyOrProfessional" attribute of the domain model, as text. */
    public String getReqSpecialtyOrProfessional() {
        return requestedProfessional != null
                ? requestedProfessional.getDisplayName()
                : requestedSpecialty.getName();
    }

    public String getReason() {
        return reason;
    }

    public String getPriority() {
        return priority;
    }

    public Consultation getConsultation() {
        return consultation;
    }

    /** CO8: Referral associated with the Consultation that issued it. */
    void linkConsultation(Consultation c) {
        this.consultation = c;
    }

    /** Data mappers only: the status saved in the database. */
    public void restoreStatus(ReferralStatus saved) {
        this.status = saved;
    }

    public ReferralStatus getStatus() {
        return status;
    }

    public boolean isAccepted() {
        return status == ReferralStatus.ACCEPTED;
    }

    public void accept() {
        if (status != ReferralStatus.PENDING) {
            throw new IllegalStateException("only a PENDING referral can be accepted (is " + status + ")");
        }
        status = ReferralStatus.ACCEPTED;
    }

    public void reject() {
        if (status != ReferralStatus.PENDING) {
            throw new IllegalStateException("only a PENDING referral can be rejected (is " + status + ")");
        }
        status = ReferralStatus.REJECTED;
    }

    /** Domain model: Referral "results in" * Appointment. */
    public void addAppointment(Appointment appointment) {
        if (appointment != null && !appointments.contains(appointment)) {
            appointments.add(appointment);
        }
    }

    public List<Appointment> getAppointments() {
        return Collections.unmodifiableList(appointments);
    }

    @Override
    public String toString() {
        return "#" + id + " " + patient.getFullName() + " -> " + getReqSpecialtyOrProfessional()
                + " (" + priority + ", " + status + ") from " + referringProfessional.getDisplayName();
    }
}
