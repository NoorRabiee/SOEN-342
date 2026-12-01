package ats.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Appointment {
    private static int nextId = 1;

    private final int id;
    private final Patient patient;
    private final Availability availability;
    private final MedicalService service;
    private final ClinicLocation location;
    private final AdministrativeStaff requestedBy; // 0..1, the staff member who made the request
    private Referral referral;                     // 0..1
    private final List<Resource> resources = new ArrayList<>();
    private AppointmentStatus status;
    private String additionalNotes = "";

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
        this.status = AppointmentStatus.REQUESTED;
        this.id = nextId++;
        availability.occupy(this);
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

    public HealthcareProfessional getProfessional() {
        return availability.getProfessional();
    }

    // The appointment's time is the time of its Availability
    public LocalDate getDate() {
        return availability.getDate();
    }

    public LocalTime getStart() {
        return availability.getStart();
    }

    public LocalTime getEnd() {
        return availability.getEnd();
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

    /** CO13 finalizeAppointment: ARRIVED -> COMPLETED, with free-text notes. */
    public void complete(String notes) {
        requireStatus(AppointmentStatus.ARRIVED, "complete");
        this.additionalNotes = notes == null ? "" : notes.trim();
        status = AppointmentStatus.COMPLETED;
    }

    public void cancel() {
        if (status != AppointmentStatus.REQUESTED && status != AppointmentStatus.CONFIRMED) {
            throw new IllegalStateException("only a REQUESTED or CONFIRMED appointment can be cancelled (is " + status + ")");
        }
        status = AppointmentStatus.CANCELLED;
        availability.release();
    }

    private void requireStatus(AppointmentStatus expected, String action) {
        if (status != expected) {
            throw new IllegalStateException("cannot " + action + " a " + status + " appointment");
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("#").append(id).append(" ").append(getDate()).append(" ").append(getStart()).append("-")
                .append(getEnd()).append(" | ").append(patient.getFullName()).append(" with ")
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
