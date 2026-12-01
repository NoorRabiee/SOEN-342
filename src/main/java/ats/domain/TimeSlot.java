package ats.domain;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** A start/end pair inside one day; used by Make Availability (splitIntoSlots). */
public class TimeSlot {
    private final LocalTime start;
    private final LocalTime end;

    public TimeSlot(LocalTime start, LocalTime end) {
        if (start == null || end == null || !start.isBefore(end)) {
            throw new IllegalArgumentException("slot start must be before its end");
        }
        this.start = start;
        this.end = end;
    }

    public LocalTime getStart() {
        return start;
    }

    public LocalTime getEnd() {
        return end;
    }

    /**
     * Make Availability diagram: slots = startTime to endTime cut into periods of
     * slotDuration minutes. A last piece shorter than slotDuration is dropped.
     */
    public static List<TimeSlot> split(LocalTime startTime, LocalTime endTime, int slotDuration) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime) || slotDuration <= 0) {
            throw new IllegalArgumentException("Invalid date, time or slot duration");
        }
        List<TimeSlot> slots = new ArrayList<>();
        LocalTime s = startTime;
        while (true) {
            LocalTime e = s.plusMinutes(slotDuration);
            // stop when the slot would pass endTime (or wrap past midnight)
            if (e.isAfter(endTime) || !e.isAfter(s)) {
                break;
            }
            slots.add(new TimeSlot(s, e));
            s = e;
        }
        return slots;
    }

    @Override
    public String toString() {
        return start + "-" + end;
    }
}
