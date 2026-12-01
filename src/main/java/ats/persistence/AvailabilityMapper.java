package ats.persistence;

import ats.domain.Availability;
import ats.domain.Schedule;

import java.util.List;
import java.util.Map;

/**
 * Availability rows. Whether a slot is booked is not stored here: the
 * Appointment row points to its availabilityId.
 */
public class AvailabilityMapper extends Mapper<Availability> {

    public AvailabilityMapper(Database db) {
        super(db);
    }

    /** Saves the slot unless it is already in the table. */
    @Override
    public void insert(Availability a) {
        execute("INSERT OR IGNORE INTO Availability (id, scheduleId, date, startTime, endTime) VALUES (?, ?, ?, ?, ?)",
                a.getId(), a.getSchedule().getId(), a.getDate(), a.getStart(), a.getEnd());
    }

    /** Saves every slot not saved yet, as one transaction. */
    public void insertAll(List<Availability> availabilities) {
        db.inTransaction(() -> {
            for (Availability a : availabilities) {
                insert(a);
            }
        });
    }

    /** Loads every slot back into its Schedule. */
    public void loadInto(Map<Integer, Schedule> schedulesById) {
        query("SELECT * FROM Availability ORDER BY id", rs -> {
            Schedule s = schedulesById.get(rs.getInt("scheduleId"));
            Availability a = s.addAvailability(toDate(rs.getString("date")),
                    toTime(rs.getString("startTime")), toTime(rs.getString("endTime")));
            a.restoreId(rs.getInt("id"));
            return a;
        });
    }
}
