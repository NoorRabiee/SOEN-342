package ats.catalog;

import ats.domain.AccessLogEntry;
import ats.domain.HealthcareProfessional;
import ats.domain.Patient;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Every access to clinical information (CO7, viewClinicalRecord), in the
 * order it happened.
 */
public class AccessLog {
    private final List<AccessLogEntry> entries = new ArrayList<>();

    /** Logs that the professional accessed the patient's clinical information now. */
    public AccessLogEntry log(HealthcareProfessional professional, Patient patient) {
        AccessLogEntry entry = new AccessLogEntry(professional, patient, LocalDateTime.now());
        entries.add(entry);
        return entry;
    }

    /** Adds an entry loaded from the database. */
    public void add(AccessLogEntry entry) {
        entries.add(entry);
    }

    public List<AccessLogEntry> getEntries() {
        return new ArrayList<>(entries);
    }
}
