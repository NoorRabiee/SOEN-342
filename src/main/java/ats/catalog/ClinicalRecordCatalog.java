package ats.catalog;

import ats.domain.ClinicalRecord;
import ats.domain.Patient;

import java.util.ArrayList;
import java.util.List;

/** One clinical record per patient. */
public class ClinicalRecordCatalog {
    private final List<ClinicalRecord> records = new ArrayList<>();

    public ClinicalRecord add(ClinicalRecord record) {
        if (findByPatient(record.getPatient()) != null) {
            throw new IllegalStateException("this patient already has a clinical record");
        }
        records.add(record);
        return record;
    }

    public ClinicalRecord find(int recordId) {
        for (ClinicalRecord r : records) {
            if (r.getId() == recordId) {
                return r;
            }
        }
        return null;
    }

    public ClinicalRecord findByPatient(Patient patient) {
        for (ClinicalRecord r : records) {
            if (r.getPatient() == patient) {
                return r;
            }
        }
        return null;
    }

    public List<ClinicalRecord> getAll() {
        return new ArrayList<>(records);
    }
}
