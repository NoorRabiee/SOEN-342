package ats.domain;

import ats.util.TextUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Appointment {
    private static int nextId = 1;

    /** A follow-up request has a requested time but no slot yet; this is its nominal length. */
    public static final int FOLLOW_UP_MINUTES = 30;

    private int id;
    private final Patient patient;
    private Availability availability;             // null for a follow-up request (CO9)
    private final MedicalService service;          // null for a follow-up request
    private final ClinicLocation location;         // null for a follow-up request
    private final AdministrativeStaff requestedBy; // 0..1, the staff member who made the request
    private Referral referral;                     // 0..1
    private final List<Resource> resources = new ArrayList<>();
    private AppointmentStatus status;
    private String additionalNotes = "";
    private Consultation consultation;             // 0..1, conducted during this appointment
    private final Consultation followUpOf;         // 0..1, the consultation that requested it
    private final LocalDateTime requestedDateTime; // follow-up requests only
    private final String reason;                   // follow-up requests only

    /**
     * CO1 requestAppointment: creates the appointment (REQUESTED), occupies the
     * Availability and links it to the patient, professional, service, location
     * and staff.
     */
    public Appointment(Patient patient, Availability availability, MedicalService service,
            ClinicLocation location, AdministrativeStaff requestedBy) {
        if (patient == null || availability == null || service == null || location == null) {
            throw new IllegalArgumentException("patient, availability, service and location are required");
        }
        if (availability.isBooked()) {
            throw new IllegalStateException("Time slot unavailable");
        }
        // OCL WithinAvailability: the slot must be one of the professional's schedule
        if (!availability.getProfessional().getSchedule().getAvailabilities().contains(availability)) {
            throw new IllegalStateException("Appointment must be within the professional's availability");
        }
        if (!availability.getProfessional().practisesAt(location)) {
            throw new IllegalStateException("Professional not available at this location");
        }
        this.patient = patient;
        this.availability = availability;
        this.service = service;
        this.location = location;
        this.requestedBy = requestedBy;
        this.followUpOf = null;
        this.requestedDateTime = null;
        this.reason = null;
        this.status = AppointmentStatus.REQUESTED;
        this.id = nextId++;
        availability.occupy(this);
    }

    /**
     * CO9 requestFollowUp: a follow-up appointment requested during a
     * consultation. It records the wanted date/time and reason and stays
     * REQUESTED; the staff then books it into a real slot (Book Appointment).
     */
    public Appointment(Patient patient, Consultation followUpOf, LocalDateTime requestedDateTime, String reason) {
        if (patient == null || followUpOf == null) {
            throw new IllegalArgumentException("a follow-up needs a patient and a consultation");
        }
        if (requestedDateTime == null || TextUtil.isBlank(reason)) {
            throw new IllegalArgumentException("Follow-up date/time and reason are required");
        }
        if (!requestedDateTime.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Follow-up date/time must be in the future");
        }
        this.patient = patient;
        this.availability = null;
        this.service = null;
        this.location = null;
        this.requestedBy = null;
        this.followUpOf = followUpOf;
        this.requestedDateTime = requestedDateTime;
        this.reason = reason.trim();
        this.status = AppointmentStatus.REQUESTED;
        this.id = nextId++;
    }

    // Data mappers only: rebuilds a saved appointment without the booking checks
    private Appointment(int id, Patient patient, Availability availability, MedicalService service,
            ClinicLocation location, AdministrativeStaff requestedBy, Consultation followUpOf,
            LocalDateTime requestedDateTime, String reason, AppointmentStatus status, String additionalNotes) {
        this.id = id;
        if (id >= nextId) {
            nextId = id + 1;
        }
        this.patient = patient;
        this.availability = availability;
        this.service = service;
        this.location = location;
        this.requestedBy = requestedBy;
        this.followUpOf = followUpOf;
        this.requestedDateTime = requestedDateTime;
        this.reason = reason;
        this.status = status;
        this.additionalNotes = additionalNotes == null ? "" : additionalNotes;
        // a cancelled appointment no longer holds its slot
        if (availability != null && status != AppointmentStatus.CANCELLED) {
            availability.occupy(this);
        }
    }

    /** Data mappers only: a booked appointment as saved in the database. */
    public static Appointment restoreBooked(int id, Patient patient, Availability availability,
            MedicalService service, ClinicLocation location, AdministrativeStaff requestedBy,
            AppointmentStatus status, String additionalNotes) {
        return new Appointment(id, patient, availability, service, location, requestedBy, null, null, null,
                status, additionalNotes);
    }

    /** Data mappers only: a follow-up request as saved in the database. */
    public static Appointment restoreFollowUp(int id, Patient patient, Consultation followUpOf,
            LocalDateTime requestedDateTime, String reason, AppointmentStatus status, String additionalNotes) {
        Appointment a = new Appointment(id, patient, null, null, null, null, followUpOf, requestedDateTime,
                reason, status, additionalNotes);
        followUpOf.restoreFollowUp(a);
        return a;
    }

    /** Data mappers only. */
    public void restoreReferral(Referral r) {
        this.referral = r;
        if (r != null) {
            r.addAppointment(this);
        }
    }

    /** Data mappers only: re-links an allocated resource without the double-booking check. */
    public void restoreResource(Resource r) {
        if (r != null && !resources.contains(r)) {
            resources.add(r);
            r.restoreAllocation(this);
        }
    }

    /** Data mappers only. */
    public void restoreConsultation(Consultation c) {
        this.consultation = c;
    }

    public int getId() {
        return id;
    }

    public Patient getPatient() {
        return patient;
    }

    public Availability getAvailability() {
        return availability;
    }

    public boolean isFollowUpRequest() {
        return availability == null;
    }

    public HealthcareProfessional getProfessional() {
        return availability != null ? availability.getProfessional() : followUpOf.getProfessional();
    }

    // The appointment's time is the time of its Availability (or the requested time of a follow-up)
    public LocalDate getDate() {
        return availability != null ? availability.getDate() : requestedDateTime.toLocalDate();
    }

    public LocalTime getStart() {
        return availability != null ? availability.getStart() : requestedDateTime.toLocalTime();
    }

    public LocalTime getEnd() {
        return availability != null ? availability.getEnd()
                : requestedDateTime.toLocalTime().plusMinutes(FOLLOW_UP_MINUTES);
    }

    public MedicalService getService() {
        return service;
    }

    public ClinicLocation getLocation() {
        return location;
    }

    public AdministrativeStaff getRequestedBy() {
        return requestedBy;
    }

    public Referral getReferral() {
        return referral;
    }

    public List<Resource> getResources() {
        return Collections.unmodifiableList(resources);
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public String getAdditionalNotes() {
        return additionalNotes;
    }

    public Consultation getConsultation() {
        return consultation;
    }

    public Consultation getFollowUpOf() {
        return followUpOf;
    }

    public LocalDateTime getRequestedDateTime() {
        return requestedDateTime;
    }

    public String getReason() {
        return reason;
    }

    /** True when both appointments hold slots that overlap in time (9:00-9:30 and 9:30-10:00 do not). */
    public boolean overlaps(Appointment other) {
        return other != null && availability != null && other.availability != null
                && availability.overlaps(other.getDate(), other.getStart(), other.getEnd());
    }

    /** CO4 attachReferral: the referral must be ACCEPTED and for this patient. */
    public void attachReferral(Referral r) {
        requireStatus(AppointmentStatus.REQUESTED, "attach a referral to");
        if (r == null || !r.isAccepted() || r.getPatient() != patient) {
            throw new IllegalStateException("Valid referral required for this service");
        }
        this.referral = r;
        r.addAppointment(this);
    }

    /** CO5 allocateResource: fails with "Resource unavailable" if double-booked. */
    public void allocateResource(Resource r) {
        requireStatus(AppointmentStatus.REQUESTED, "allocate a resource to");
        requireSlot();
        if (r == null) {
            throw new IllegalArgumentException("Resource not found");
        }
        if (resources.contains(r)) {
            return; // already allocated to this appointment
        }
        r.allocate(this);
        resources.add(r);
    }

    /**
     * CO6 confirmAppointment: REQUESTED -> CONFIRMED. A service that requires a
     * referral needs one attached, and every resource the service requires must
     * be allocated.
     */
    public void confirm() {
        requireStatus(AppointmentStatus.REQUESTED, "confirm");
        requireSlot();
        if (service.requiresReferral() && referral == null) {
            throw new IllegalStateException("Valid referral required for this service");
        }
        for (Resource required : service.getRequiredResources()) {
            if (!resources.contains(required)) {
                throw new IllegalStateException("Required resource not allocated: " + required.getName());
            }
        }
        status = AppointmentStatus.CONFIRMED;
    }

    /** CO2 registerArrival: CONFIRMED and scheduled for today -> ARRIVED. */
    public void registerArrival() {
        if (status != AppointmentStatus.CONFIRMED || !getDate().equals(LocalDate.now())) {
            throw new IllegalStateException("No valid appointment for today");
        }
        status = AppointmentStatus.ARRIVED;
    }

    /**
     * CO7 startConsultation: the appointment must be ARRIVED. Creates the
     * Consultation linked to this appointment and the conducting professional.
     */
    public Consultation startConsultation(HealthcareProfessional professional) {
        if (status != AppointmentStatus.ARRIVED) {
            throw new IllegalStateException("A consultation can only start for an ARRIVED appointment (is "
                    + status + ")");
        }
        if (consultation != null) {
            throw new IllegalStateException("A consultation was already conducted for this appointment");
        }
        consultation = new Consultation(this, professional);
        return consultation;
    }

    /**
     * CO13 finalizeAppointment: ARRIVED -> COMPLETED, with free-text notes.
     * A consultation must exist for the appointment and must have ended.
     */
    public void complete(String notes) {
        requireStatus(AppointmentStatus.ARRIVED, "complete");
        if (consultation == null) {
            throw new IllegalStateException("No consultation exists for this appointment");
        }
        if (consultation.isInProgress()) {
            throw new IllegalStateException("End the consultation before finalizing the appointment");
        }
        this.additionalNotes = notes == null ? "" : notes.trim();
        status = AppointmentStatus.COMPLETED;
    }

    /** Cancel Appointment: REQUESTED or CONFIRMED -> CANCELLED, and the Availability is freed. */
    public void cancel() {
        if (status != AppointmentStatus.REQUESTED && status != AppointmentStatus.CONFIRMED) {
            throw new IllegalStateException("only a REQUESTED or CONFIRMED appointment can be cancelled (is " + status + ")");
        }
        status = AppointmentStatus.CANCELLED;
        if (availability != null) {
            availability.release();
        }
    }

    /**
     * Reschedule Appointment: moves a REQUESTED or CONFIRMED appointment to
     * another free slot. The old slot is freed and the new one occupied; the
     * allocated resources must be free at the new time.
     *
     * @return the slot that was freed
     */
    public Availability reschedule(Availability newSlot) {
        if (status != AppointmentStatus.REQUESTED && status != AppointmentStatus.CONFIRMED) {
            throw new IllegalStateException("only a REQUESTED or CONFIRMED appointment can be rescheduled (is "
                    + status + ")");
        }
        requireSlot();
        if (newSlot == null) {
            throw new IllegalArgumentException("Time slot unavailable");
        }
        if (newSlot == availability) {
            throw new IllegalArgumentException("The appointment is already in this time slot");
        }
        if (newSlot.isBooked()) {
            throw new IllegalStateException("Time slot unavailable");
        }
        if (!newSlot.getProfessional().practisesAt(location)) {
            throw new IllegalStateException("Professional not available at this location");
        }
        for (Resource r : resources) {
            if (!r.isFreeBetween(newSlot.getDate(), newSlot.getStart(), newSlot.getEnd(), this)) {
                throw new IllegalStateException("Resource unavailable: " + r.getName());
            }
        }
        Availability old = availability;
        old.release();
        newSlot.occupy(this);
        availability = newSlot;
        return old;
    }

    private void requireSlot() {
        if (availability == null) {
            throw new IllegalStateException("This follow-up request has no time slot yet: book it with Book Appointment");
        }
    }

    private void requireStatus(AppointmentStatus expected, String action) {
        if (status != expected) {
            throw new IllegalStateException("cannot " + action + " a " + status + " appointment");
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("#").append(id).append(" ").append(getDate()).append(" ").append(getStart());
        if (isFollowUpRequest()) {
            sb.append(" | ").append(patient.getFullName()).append(" with ")
                    .append(getProfessional().getDisplayName()).append(" | follow-up request (consultation #")
                    .append(followUpOf.getId()).append("): ").append(reason).append(" | ").append(status);
            return sb.toString();
        }
        sb.append("-").append(getEnd()).append(" | ").append(patient.getFullName()).append(" with ")
                .append(getProfessional().getDisplayName()).append(" | ").append(service.getName())
                .append(" @ ").append(location.getName()).append(" | ").append(status);
        if (referral != null) {
            sb.append(" | referral #").append(referral.getId());
        }
        if (!resources.isEmpty()) {
            sb.append(" | resources: ");
            for (int i = 0; i < resources.size(); i++) {
                sb.append(i == 0 ? "" : ", ").append(resources.get(i).getName());
            }
        }
        return sb.toString();
    }
}
