package ats.export;

import ats.domain.Appointment;
import ats.domain.ClinicLocation;
import ats.domain.MedicalService;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns appointments into CalendarEvents and hands them to the CalendarGateway.
 * This is where confidential data is filtered out (CO14).
 */
public class AppointmentICalExporter {
    private final CalendarGateway gateway;

    public AppointmentICalExporter(CalendarGateway gateway) {
        this.gateway = gateway;
    }

    /**
     * @param includePatientNames false for a professional's calendar, so patient
     *                            names are excluded too
     */
    public String export(List<Appointment> appointments, boolean includePatientNames) {
        List<CalendarEvent> events = new ArrayList<>();
        for (Appointment appt : appointments) {
            events.add(toEvent(appt, includePatientNames));
        }
        return gateway.export(events);
    }

    /**
     * Only the date, time, service, professional, location and (optionally) the
     * patient's name are copied. Never copied: RAMQ / insurance number, date of
     * birth, phone, diagnosis, referral reason, additional notes.
     */
    private CalendarEvent toEvent(Appointment appt, boolean includePatientNames) {
        ClinicLocation loc = appt.getLocation();
        MedicalService srv = appt.getService();
        String professional = appt.getProfessional().getDisplayName();

        String summary = includePatientNames
                ? srv.getName() + " - " + appt.getPatient().getFullName()
                : srv.getName();
        String description = "Appointment #" + appt.getId() + " with " + professional
                + " (" + appt.getStatus() + ")";
        String location = loc.getAddress().isEmpty() ? loc.getName() : loc.getName() + ", " + loc.getAddress();

        return new CalendarEvent("appointment-" + appt.getId() + "@ats.soen342", summary, description,
                location, appt.getDate(), appt.getStart(), appt.getEnd());
    }
}
