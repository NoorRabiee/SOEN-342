package ats.catalog;

import ats.domain.Availability;
import ats.domain.WaitlistEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The waitlist, always listed by priority (1 = most urgent), then first come, first served. */
public class WaitlistEntryCatalog {
    private static final Comparator<WaitlistEntry> BY_PRIORITY =
            Comparator.comparingInt(WaitlistEntry::getPriority).thenComparingInt(WaitlistEntry::getId);

    private final List<WaitlistEntry> entries = new ArrayList<>();

    public WaitlistEntry add(WaitlistEntry entry) {
        for (WaitlistEntry e : entries) {
            if (e.sameRequestAs(entry)) {
                throw new IllegalStateException("Patient is already on the waitlist for this request (entry #"
                        + e.getId() + ")");
            }
        }
        entries.add(entry);
        return entry;
    }

    public WaitlistEntry find(int entryId) {
        for (WaitlistEntry e : entries) {
            if (e.getId() == entryId) {
                return e;
            }
        }
        return null;
    }

    /** Identify Eligible Waitlisted Patients for a freed slot, ordered by priority. */
    public List<WaitlistEntry> findEligible(Availability availability) {
        List<WaitlistEntry> out = new ArrayList<>();
        for (WaitlistEntry e : entries) {
            if (e.isEligibleFor(availability)) {
                out.add(e);
            }
        }
        out.sort(BY_PRIORITY);
        return out;
    }

    public void remove(WaitlistEntry entry) {
        entries.remove(entry);
    }

    public List<WaitlistEntry> getAll() {
        List<WaitlistEntry> out = new ArrayList<>(entries);
        out.sort(BY_PRIORITY);
        return out;
    }
}
