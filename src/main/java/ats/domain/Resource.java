package ats.domain;

import ats.util.TextUtil;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A predefined resource a service may need: a room, equipment, or a human role
 * (e.g. "Nurse"), which is a role and not a specific person.
 */
public abstract class Resource {
    private static int nextId = 1;

    private int id = nextId++;
    private final String name;
    // Domain model: Appointment "uses" * Resource
    private final List<Appointment> appointments = new ArrayList<>();

    protected Resource(String name) {
        if (TextUtil.isBlank(name)) {
            throw new IllegalArgumentException("resource name is required");
        }
        this.name = name.trim();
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

    public String getName() {
        return name;
    }

    /** ROOM, EQUIPMENT or HUMAN_ROLE (the "type" column of the data model). */
    public abstract String getType();

    /**
     * OCL "No resources may be double booked": true when no other non-cancelled
     * appointment using this resource overlaps [start, end) on that date.
     * 9:00-9:30 and 9:30-10:00 do not overlap.
     */
    public boolean isFreeBetween(LocalDate date, LocalTime start, LocalTime end) {
        return isFreeBetween(date, start, end, null);
    }

    /** Same check, ignoring one appointment (used when that appointment is rescheduled). */
    public boolean isFreeBetween(LocalDate date, LocalTime start, LocalTime end, Appointment ignored) {
        for (Appointment a : appointments) {
            if (a == ignored || a.getStatus() == AppointmentStatus.CANCELLED) {
                continue;
            }
            Availability av = a.getAvailability();
            if (av.overlaps(date, start, end)) {
                return false;
            }
        }
        return true;
    }

    /** Allocate Resources (CO5): links this resource to the appointment. */
    public void allocate(Appointment appointment) {
        Availability av = appointment.getAvailability();
        if (!isFreeBetween(av.getDate(), av.getStart(), av.getEnd())) {
            throw new IllegalStateException("Resource unavailable");
        }
        appointments.add(appointment);
    }

    // Data mappers only (through Appointment.restoreResource): no double-booking check
    void restoreAllocation(Appointment appointment) {
        if (!appointments.contains(appointment)) {
            appointments.add(appointment);
        }
    }

    public List<Appointment> getAppointments() {
        return Collections.unmodifiableList(appointments);
    }

    @Override
    public String toString() {
        return name + " [" + getType() + "]";
    }
}
