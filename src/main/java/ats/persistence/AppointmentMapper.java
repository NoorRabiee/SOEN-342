package ats.persistence;

import ats.domain.AdministrativeStaff;
import ats.domain.Appointment;
import ats.domain.AppointmentStatus;
import ats.domain.Availability;
import ats.domain.ClinicLocation;
import ats.domain.Consultation;
import ats.domain.MedicalService;
import ats.domain.Patient;
import ats.domain.Referral;
import ats.domain.Resource;

import java.util.List;
import java.util.Map;

/**
 * Appointment rows and the Appointment_Resources join table.
 * Booked appointments point to their Availability; follow-up requests (CO9)
 * have no Availability but point to the consultation that requested them.
 */
public class AppointmentMapper extends Mapper<Appointment> {

    public AppointmentMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(Appointment a) {
        execute("INSERT INTO Appointment (id, patientId, availabilityId, serviceId, locationId, referralId, staffId,"
                + " followUpOfConsultationId, requestedDateTime, reason, status, additionalNotes)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                a.getId(), a.getPatient().getId(),
                a.getAvailability() == null ? null : a.getAvailability().getId(),
                a.getService() == null ? null : a.getService().getId(),
                a.getLocation() == null ? null : a.getLocation().getId(),
                a.getReferral() == null ? null : a.getReferral().getId(),
                a.getRequestedBy() == null ? null : a.getRequestedBy().getId(),
                a.getFollowUpOf() == null ? null : a.getFollowUpOf().getId(),
                a.getRequestedDateTime(), a.getReason(), a.getStatus(), a.getAdditionalNotes());
        saveResources(a);
    }

    /** Saves what can change after creation: slot (reschedule), referral, status, notes, resources. */
    public void update(Appointment a) {
        execute("UPDATE Appointment SET availabilityId = ?, referralId = ?, status = ?, additionalNotes = ?"
                + " WHERE id = ?",
                a.getAvailability() == null ? null : a.getAvailability().getId(),
                a.getReferral() == null ? null : a.getReferral().getId(),
                a.getStatus(), a.getAdditionalNotes(), a.getId());
        saveResources(a);
    }

    private void saveResources(Appointment a) {
        for (Resource r : a.getResources()) {
            execute("INSERT OR IGNORE INTO Appointment_Resources (appointmentId, resourceId) VALUES (?, ?)",
                    a.getId(), r.getId());
        }
    }

    /** Loads the booked appointments (the ones with an Availability), with referral and resources. */
    public List<Appointment> findBooked(Map<Integer, Patient> patientsById,
            Map<Integer, Availability> availabilitiesById, Map<Integer, MedicalService> servicesById,
            Map<Integer, ClinicLocation> locationsById, Map<Integer, AdministrativeStaff> staffById,
            Map<Integer, Referral> referralsById, Map<Integer, Resource> resourcesById) {
        List<Appointment> all = query(
                "SELECT * FROM Appointment WHERE availabilityId IS NOT NULL ORDER BY id", rs -> {
                    Integer staffId = nullableInt(rs, "staffId");
                    Appointment a = Appointment.restoreBooked(rs.getInt("id"),
                            patientsById.get(rs.getInt("patientId")),
                            availabilitiesById.get(rs.getInt("availabilityId")),
                            servicesById.get(rs.getInt("serviceId")),
                            locationsById.get(rs.getInt("locationId")),
                            staffId == null ? null : staffById.get(staffId),
                            AppointmentStatus.valueOf(rs.getString("status")),
                            rs.getString("additionalNotes"));
                    Integer referralId = nullableInt(rs, "referralId");
                    if (referralId != null) {
                        a.restoreReferral(referralsById.get(referralId));
                    }
                    return a;
                });
        for (Appointment a : all) {
            for (Integer resourceId : query(
                    "SELECT resourceId FROM Appointment_Resources WHERE appointmentId = ? ORDER BY resourceId",
                    rs -> rs.getInt(1), a.getId())) {
                a.restoreResource(resourcesById.get(resourceId));
            }
        }
        return all;
    }

    /** Loads the follow-up requests; their consultations must be loaded first. */
    public List<Appointment> findFollowUps(Map<Integer, Patient> patientsById,
            Map<Integer, Consultation> consultationsById) {
        return query("SELECT * FROM Appointment WHERE availabilityId IS NULL ORDER BY id", rs ->
                Appointment.restoreFollowUp(rs.getInt("id"),
                        patientsById.get(rs.getInt("patientId")),
                        consultationsById.get(rs.getInt("followUpOfConsultationId")),
                        toDateTime(rs.getString("requestedDateTime")),
                        rs.getString("reason"),
                        AppointmentStatus.valueOf(rs.getString("status")),
                        rs.getString("additionalNotes")));
    }
}
