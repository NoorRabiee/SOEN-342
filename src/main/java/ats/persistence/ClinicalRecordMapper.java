package ats.persistence;

import ats.domain.ClinicalRecord;
import ats.domain.Patient;

import java.util.List;
import java.util.Map;

/** ClinicalRecord rows. Its consultations point to it (Consultation.clinicalRecordId). */
public class ClinicalRecordMapper extends Mapper<ClinicalRecord> {

    public ClinicalRecordMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(ClinicalRecord r) {
        execute("INSERT INTO ClinicalRecord (id, patientId) VALUES (?, ?)", r.getId(), r.getPatient().getId());
    }

    public List<ClinicalRecord> findAll(Map<Integer, Patient> patientsById) {
        return query("SELECT * FROM ClinicalRecord ORDER BY id", rs -> {
            ClinicalRecord r = new ClinicalRecord(patientsById.get(rs.getInt("patientId")));
            r.restoreId(rs.getInt("id"));
            return r;
        });
    }
}
