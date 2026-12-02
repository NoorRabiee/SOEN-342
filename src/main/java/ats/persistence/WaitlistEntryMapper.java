package ats.persistence;

import ats.domain.HealthcareProfessional;
import ats.domain.MedicalSpecialty;
import ats.domain.Patient;
import ats.domain.WaitlistEntry;

import java.util.List;
import java.util.Map;

public class WaitlistEntryMapper extends Mapper<WaitlistEntry> {

    public WaitlistEntryMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(WaitlistEntry e) {
        execute("INSERT INTO WaitlistEntry (id, patientId, professionalId, specialtyId, priority, startDate, endDate)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)",
                e.getId(), e.getPatient().getId(),
                e.getRequestedProfessional() == null ? null : e.getRequestedProfessional().getId(),
                e.getRequestedSpecialty() == null ? null : e.getRequestedSpecialty().getId(),
                e.getPriority(), e.getStartDate(), e.getEndDate());
    }

    /** Change Waitlist Priority. */
    public void updatePriority(WaitlistEntry e) {
        execute("UPDATE WaitlistEntry SET priority = ? WHERE id = ?", e.getPriority(), e.getId());
    }

    /** removeFromWaitlist / acceptOffer: the entry is deleted. */
    public void delete(WaitlistEntry e) {
        execute("DELETE FROM WaitlistEntry WHERE id = ?", e.getId());
    }

    public List<WaitlistEntry> findAll(Map<Integer, Patient> patientsById,
            Map<Integer, HealthcareProfessional> professionalsById, Map<Integer, MedicalSpecialty> specialtiesById) {
        return query("SELECT * FROM WaitlistEntry ORDER BY id", rs -> {
            Integer professionalId = nullableInt(rs, "professionalId");
            Integer specialtyId = nullableInt(rs, "specialtyId");
            WaitlistEntry e = new WaitlistEntry(patientsById.get(rs.getInt("patientId")),
                    professionalId == null ? null : professionalsById.get(professionalId),
                    specialtyId == null ? null : specialtiesById.get(specialtyId),
                    rs.getInt("priority"), toDate(rs.getString("startDate")), toDate(rs.getString("endDate")));
            e.restoreId(rs.getInt("id"));
            return e;
        });
    }
}
