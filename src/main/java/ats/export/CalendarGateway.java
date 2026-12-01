package ats.export;

import java.util.List;

/**
 * Gateway pattern: the domain talks to this interface, never to the iCal
 * library directly. Swapping the library only means writing another
 * implementation of this interface.
 */
public interface CalendarGateway {

    /** Returns the events as the text of an iCalendar (.ics) file. */
    String export(List<CalendarEvent> events);
}
