package ats.export;

import net.fortuna.ical4j.model.Calendar;
import net.fortuna.ical4j.model.component.VEvent;
import net.fortuna.ical4j.model.property.Description;
import net.fortuna.ical4j.model.property.Location;
import net.fortuna.ical4j.model.property.ProdId;
import net.fortuna.ical4j.model.property.Uid;
import net.fortuna.ical4j.model.property.immutable.ImmutableCalScale;
import net.fortuna.ical4j.model.property.immutable.ImmutableVersion;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

/** CalendarGateway implementation that wraps the iCal4j library. */
public class ICal4jGateway implements CalendarGateway {
    private static final String PROD_ID = "-//SOEN 342//Appointment Tracking System//EN";
    // The clinics are in Montreal; times are written as UTC so every calendar app reads them the same
    private static final ZoneId CLINIC_ZONE = ZoneId.of("America/Montreal");

    @Override
    public String export(List<CalendarEvent> events) {
        Calendar calendar = new Calendar();
        calendar.add(new ProdId(PROD_ID));
        calendar.add(ImmutableVersion.VERSION_2_0);
        calendar.add(ImmutableCalScale.GREGORIAN);
        for (CalendarEvent ev : events) {
            calendar.add(toVEvent(ev));
        }
        return calendar.toString();
    }

    private VEvent toVEvent(CalendarEvent ev) {
        ZonedDateTime start = ZonedDateTime.of(ev.getDate(), ev.getStart(), CLINIC_ZONE);
        ZonedDateTime end = ZonedDateTime.of(ev.getDate(), ev.getEnd(), CLINIC_ZONE);
        VEvent vEvent = new VEvent(start.toInstant(), end.toInstant(), ev.getSummary());
        vEvent.add(new Uid(ev.getUid()));
        if (ev.getDescription() != null && !ev.getDescription().isEmpty()) {
            vEvent.add(new Description(ev.getDescription()));
        }
        if (ev.getLocation() != null && !ev.getLocation().isEmpty()) {
            vEvent.add(new Location(ev.getLocation()));
        }
        return vEvent;
    }
}
