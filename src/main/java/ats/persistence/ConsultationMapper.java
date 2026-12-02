package ats.persistence;

import ats.domain.Appointment;
import ats.domain.ClinicalRecord;
import ats.domain.Consultation;
import ats.domain.HealthcareProfessional;

import java.util.List;
import java.util.Map;

public class ConsultationMapper extends Mapper<Consultation> {

    public ConsultationMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(Consultation c) {
        execute("INSERT INTO Consultation (id, appointmentId, clinicalRecordId, professionalId, observation,"
                + " diagnosis, treatmentRec, followUpReq, inProgress) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                c.getId(), c.getAppointment().getId(),
                c.getClinicalRecord() == null ? null : c.getClinicalRecord().getId(),
                c.getProfessional().getId(), c.getObservation(), c.getDiagnosis(), c.getTreatmentRec(),
                c.getFollowUpReq(), c.isInProgress());
    }

    /** Saves the recorded details (CO3) and whether it is still in progress (endConsultation). */
    public void update(Consultation c) {
        execute("UPDATE Consultation SET clinicalRecordId = ?, observation = ?, diagnosis = ?, treatmentRec = ?,"
                + " followUpReq = ?, inProgress = ? WHERE id = ?",
                c.getClinicalRecord() == null ? null : c.getClinicalRecord().getId(),
                c.getObservation(), c.getDiagnosis(), c.getTreatmentRec(), c.getFollowUpReq(),
                c.isInProgress(), c.getId());
    }

    /** Loads every consultation and links it to its appointment and clinical record. */
    public List<Consultation> findAll(Map<Integer, Appointment> appointmentsById,
            Map<Integer, HealthcareProfessional> professionalsById, Map<Integer, ClinicalRecord> recordsById) {
        return query("SELECT * FROM Consultation ORDER BY id", rs -> {
            Appointment appt = appointmentsById.get(rs.getInt("appointmentId"));
            Consultation c = new Consultation(appt, professionalsById.get(rs.getInt("professionalId")));
            c.restoreId(rs.getInt("id"));
            Integer recordId = nullableInt(rs, "clinicalRecordId");
            c.restoreDetails(recordId == null ? null : recordsById.get(recordId),
                    rs.getString("observation"), rs.getString("diagnosis"), rs.getString("treatmentRec"),
                    rs.getString("followUpReq"), rs.getInt("inProgress") != 0);
            appt.restoreConsultation(c);
            return c;
        });
    }
}
