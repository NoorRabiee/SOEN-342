package ats.persistence;

import ats.domain.AccessLogEntry;
import ats.domain.HealthcareProfessional;
import ats.domain.Patient;

import java.util.List;
import java.util.Map;

/** AccessLog rows: one per access to a patient's clinical information. */
public class AccessLogMapper extends Mapper<AccessLogEntry> {

    public AccessLogMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(AccessLogEntry e) {
        execute("INSERT INTO AccessLog (id, professionalId, patientId, timestamp) VALUES (?, ?, ?, ?)",
                e.getId(), e.getProfessional().getId(), e.getPatient().getId(), e.getTimestamp());
    }

    public List<AccessLogEntry> findAll(Map<Integer, HealthcareProfessional> professionalsById,
            Map<Integer, Patient> patientsById) {
        return query("SELECT * FROM AccessLog ORDER BY id", rs -> {
            AccessLogEntry e = new AccessLogEntry(professionalsById.get(rs.getInt("professionalId")),
                    patientsById.get(rs.getInt("patientId")), toDateTime(rs.getString("timestamp")));
            e.restoreId(rs.getInt("id"));
            return e;
        });
    }
}
