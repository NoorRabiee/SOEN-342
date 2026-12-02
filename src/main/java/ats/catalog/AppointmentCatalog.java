package ats.catalog;

import ats.domain.Appointment;
import ats.domain.AppointmentStatus;
import ats.domain.Availability;
import ats.domain.HealthcareProfessional;
import ats.domain.Referral;
import ats.util.TextUtil;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class AppointmentCatalog {
    private final List<Appointment> appointments = new ArrayList<>();

    public Appointment add(Appointment a) {
        appointments.add(a);
        return a;
    }

    // Register Arrival diagram: appt := getAppointment(appointmentId)
    public Appointment getAppointment(int appointmentId) {
        for (Appointment a : appointments) {
            if (a.getId() == appointmentId) {
                return a;
            }
        }
        return null;
    }

    public List<Appointment> getAll() {
        return new ArrayList<>(appointments);
    }

    /**
     * OCL "A professional may not be double booked": true when another
     * non-cancelled appointment of that professional overlaps [start, end).
     * 9:00-9:30 and 9:30-10:00 do not overlap.
     */
    public boolean hasOverlap(HealthcareProfessional professional, LocalDate date, LocalTime start, LocalTime end) {
        return hasOverlap(professional, date, start, end, null);
    }

    /**
     * Same check, ignoring one appointment (the one being rescheduled).
     * Follow-up requests hold no slot, so they never count as a booking.
     */
    public boolean hasOverlap(HealthcareProfessional professional, LocalDate date, LocalTime start, LocalTime end,
            Appointment ignored) {
        for (Appointment a : appointments) {
            if (a == ignored || a.isFollowUpRequest()) {
                continue;
            }
            if (a.getProfessional() == professional
                    && a.getStatus() != AppointmentStatus.CANCELLED
                    && a.getDate().equals(date)
                    && a.getStart().isBefore(end) && start.isBefore(a.getEnd())) {
                return true;
            }
        }
        return false;
    }

    /** The most recent cancelled appointment that held this slot (its service and location are re-offered). */
    public Appointment findLastCancelled(Availability availability) {
        Appointment last = null;
        for (Appointment a : appointments) {
            if (a.getAvailability() == availability && a.getStatus() == AppointmentStatus.CANCELLED) {
                last = a;
            }
        }
        return last;
    }

    public List<Appointment> findByStatus(AppointmentStatus status) {
        List<Appointment> out = new ArrayList<>();
        for (Appointment a : appointments) {
            if (a.getStatus() == status) {
                out.add(a);
            }
        }
        return sorted(out);
    }

    // ===== Export Appointments to iCal (CO14) =====

    public List<Appointment> findByProfessional(int professionalId, LocalDate startDate) {
        List<Appointment> out = new ArrayList<>();
        for (Appointment a : appointments) {
            if (a.getProfessional().getId() == professionalId && isExportable(a, startDate)) {
                out.add(a);
            }
        }
        return sorted(out);
    }

    public List<Appointment> findByPatient(int patientId, LocalDate startDate) {
        List<Appointment> out = new ArrayList<>();
        for (Appointment a : appointments) {
            if (a.getPatient().getId() == patientId && isExportable(a, startDate)) {
                out.add(a);
            }
        }
        return sorted(out);
    }

    /**
     * Referral type = the requested specialty or professional of the attached
     * referral (e.g. "Cardiology"). "None" matches appointments without a referral.
     */
    public List<Appointment> findByReferralType(String referralType, LocalDate startDate) {
        boolean none = TextUtil.normalize(referralType).equals("none");
        List<Appointment> out = new ArrayList<>();
        for (Appointment a : appointments) {
            Referral r = a.getReferral();
            boolean matches = none
                    ? r == null
                    : r != null && TextUtil.containsAllTokens(r.getReqSpecialtyOrProfessional(), referralType);
            if (matches && isExportable(a, startDate)) {
                out.add(a);
            }
        }
        return sorted(out);
    }

    // Booked (CONFIRMED, ARRIVED or COMPLETED), so not cancelled and not just requested, on or after startDate
    private static boolean isExportable(Appointment a, LocalDate startDate) {
        AppointmentStatus s = a.getStatus();
        boolean booked = s == AppointmentStatus.CONFIRMED || s == AppointmentStatus.ARRIVED
                || s == AppointmentStatus.COMPLETED;
        return booked && !a.getDate().isBefore(startDate);
    }

    private static List<Appointment> sorted(List<Appointment> list) {
        list.sort(Comparator.comparing(Appointment::getDate).thenComparing(Appointment::getStart));
        return list;
    }
}
