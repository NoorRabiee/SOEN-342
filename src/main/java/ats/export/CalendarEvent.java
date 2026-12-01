package ats.export;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * One calendar entry, built from an Appointment. It only carries data that is
 * safe to export: no RAMQ number, insurance, diagnosis or additional notes.
 */
public class CalendarEvent {
    private final String uid;
    private final String summary;
    private final String description;
    private final String location;
    private final LocalDate date;
    private final LocalTime start;
    private final LocalTime end;

    public CalendarEvent(String uid, String summary, String description, String location,
            LocalDate date, LocalTime start, LocalTime end) {
        this.uid = uid;
        this.summary = summary;
        this.description = description;
        this.location = location;
        this.date = date;
        this.start = start;
        this.end = end;
    }

    public String getUid() {
        return uid;
    }

    public String getSummary() {
        return summary;
    }

    public String getDescription() {
        return description;
    }

    public String getLocation() {
        return location;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getStart() {
        return start;
    }

    public LocalTime getEnd() {
        return end;
    }
}
