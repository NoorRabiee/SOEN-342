package ats.domain;

import java.time.LocalDate;

/**
 * A patient waiting for an earlier slot with a professional or any
 * professional of a specialty, optionally within a date range.
 * Priority 1 is the most urgent; equal priorities are served first come, first served.
 */
public class WaitlistEntry {
    private static int nextId = 1;

    private int id = nextId++;
    private final Patient patient;
    private final HealthcareProfessional requestedProfessional; // 0..1
    private final MedicalSpecialty requestedSpecialty;          // 0..1
    private int priority;
    private final LocalDate startDate; // null = no lower bound
    private final LocalDate endDate;   // null = no upper bound

    public WaitlistEntry(Patient patient, HealthcareProfessional requestedProfessional,
            MedicalSpecialty requestedSpecialty, int priority, LocalDate startDate, LocalDate endDate) {
        if (patient == null) {
            throw new IllegalArgumentException("No patient found");
        }
        if (requestedProfessional == null && requestedSpecialty == null) {
            throw new IllegalArgumentException("A professional or a specialty is required to join the waitlist");
        }
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Invalid date range");
        }
        checkPriority(priority);
        this.patient = patient;
        this.requestedProfessional = requestedProfessional;
        this.requestedSpecialty = requestedSpecialty;
        this.priority = priority;
        this.startDate = startDate;
        this.endDate = endDate;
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

    public HealthcareProfessional getRequestedProfessional() {
        return requestedProfessional;
    }

    public MedicalSpecialty getRequestedSpecialty() {
        return requestedSpecialty;
    }

    public int getPriority() {
        return priority;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    /** Change Waitlist Priority. */
    public void changePriority(int newPriority) {
        checkPriority(newPriority);
        this.priority = newPriority;
    }

    /**
     * Identify Eligible Waitlisted Patients: the slot is free, belongs to the
     * requested professional (or to a professional of the requested specialty)
     * and falls inside the patient's date range.
     */
    public boolean isEligibleFor(Availability availability) {
        if (availability == null || availability.isBooked()) {
            return false;
        }
        HealthcareProfessional hp = availability.getProfessional();
        if (requestedProfessional != null && requestedProfessional != hp) {
            return false;
        }
        if (requestedSpecialty != null && !hp.hasSpecialtyLike(requestedSpecialty.getName())) {
            return false;
        }
        LocalDate d = availability.getDate();
        if (startDate != null && d.isBefore(startDate)) {
            return false;
        }
        return endDate == null || !d.isAfter(endDate);
    }

    /** Same patient waiting for the same thing over the same period. */
    public boolean sameRequestAs(WaitlistEntry other) {
        return other != null && other.patient == patient
                && other.requestedProfessional == requestedProfessional
                && other.requestedSpecialty == requestedSpecialty
                && java.util.Objects.equals(other.startDate, startDate)
                && java.util.Objects.equals(other.endDate, endDate);
    }

    private static void checkPriority(int priority) {
        if (priority < 1) {
            throw new IllegalArgumentException("Priority must be 1 (most urgent) or more");
        }
    }

    public String getRequestLabel() {
        if (requestedProfessional != null) {
            return requestedProfessional.getDisplayName();
        }
        return requestedSpecialty.getName();
    }

    @Override
    public String toString() {
        String range = (startDate == null ? "any date" : startDate.toString()) + " to "
                + (endDate == null ? "any date" : endDate.toString());
        return "#" + id + " " + patient.getFullName() + " -> " + getRequestLabel()
                + " | priority " + priority + " | " + range;
    }
}
