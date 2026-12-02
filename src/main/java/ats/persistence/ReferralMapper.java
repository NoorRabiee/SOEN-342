package ats.persistence;

import ats.domain.HealthcareProfessional;
import ats.domain.MedicalSpecialty;
import ats.domain.Patient;
import ats.domain.Referral;
import ats.domain.ReferralStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Referral rows. A referral for a specialty stores its specialtyId; a referral
 * to a specific professional stores only the professional's name in
 * reqSpecialtyOrProfessional (the data model has no requested-professional column).
 */
public class ReferralMapper extends Mapper<Referral> {

    public ReferralMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(Referral r) {
        execute("INSERT INTO Referral (id, patientId, consultationId, referringProfessionalId, specialtyId,"
                + " reqSpecialtyOrProfessional, reason, priority, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                r.getId(), r.getPatient().getId(),
                r.getConsultation() == null ? null : r.getConsultation().getId(),
                r.getReferringProfessional().getId(),
                r.getRequestedSpecialty() == null ? null : r.getRequestedSpecialty().getId(),
                r.getReqSpecialtyOrProfessional(), r.getReason(), r.getPriority(), r.getStatus());
    }

    public void updateStatus(Referral r) {
        execute("UPDATE Referral SET status = ? WHERE id = ?", r.getStatus(), r.getId());
    }

    /** Loads every referral (without its consultation, see {@link #findConsultationIds()}). */
    public List<Referral> findAll(Map<Integer, Patient> patientsById,
            Map<Integer, HealthcareProfessional> professionalsById, Map<Integer, MedicalSpecialty> specialtiesById) {
        return query("SELECT * FROM Referral ORDER BY id", rs -> {
            Integer specialtyId = nullableInt(rs, "specialtyId");
            MedicalSpecialty specialty = specialtyId == null ? null : specialtiesById.get(specialtyId);
            HealthcareProfessional requested = null;
            if (specialty == null) {
                requested = findByDisplayName(professionalsById, rs.getString("reqSpecialtyOrProfessional"));
            }
            Referral r = new Referral(professionalsById.get(rs.getInt("referringProfessionalId")),
                    patientsById.get(rs.getInt("patientId")), specialty, requested,
                    rs.getString("reason"), rs.getString("priority"));
            r.restoreId(rs.getInt("id"));
            r.restoreStatus(ReferralStatus.valueOf(rs.getString("status")));
            return r;
        });
    }

    /** referralId -> consultationId, for referrals issued during a consultation. */
    public Map<Integer, Integer> findConsultationIds() {
        Map<Integer, Integer> ids = new HashMap<>();
        query("SELECT id, consultationId FROM Referral WHERE consultationId IS NOT NULL", rs -> {
            ids.put(rs.getInt("id"), rs.getInt("consultationId"));
            return null;
        });
        return ids;
    }

    private static HealthcareProfessional findByDisplayName(Map<Integer, HealthcareProfessional> professionalsById,
            String name) {
        for (HealthcareProfessional hp : professionalsById.values()) {
            if (hp.getDisplayName().equals(name) || hp.getFullName().equals(name)) {
                return hp;
            }
        }
        return null;
    }
}
