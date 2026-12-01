package ats.persistence;

import ats.domain.ClinicLocation;
import ats.domain.FamilyPhysician;
import ats.domain.HealthcareProfessional;
import ats.domain.MedicalSpecialty;
import ats.domain.Nurse;
import ats.domain.SpecialistPhysician;

import java.util.List;
import java.util.Map;

/**
 * Single-table inheritance: Nurse, FamilyPhysician and SpecialistPhysician all
 * go in the HealthcareProfessional table, told apart by the "type" column.
 * Also maps the join tables Professional_Specialties and Professional_Locations.
 */
public class HealthcareProfessionalMapper extends Mapper<HealthcareProfessional> {

    public HealthcareProfessionalMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(HealthcareProfessional hp) {
        execute("INSERT INTO HealthcareProfessional (id, firstName, lastName, title, type) VALUES (?, ?, ?, ?, ?)",
                hp.getId(), hp.getFirstName(), hp.getLastName(), hp.getTitle(), typeOf(hp));
        saveLinks(hp);
    }

    /** Saves the professional's specialties and locations (links already saved are skipped). */
    public void saveLinks(HealthcareProfessional hp) {
        for (MedicalSpecialty s : hp.getSpecialties()) {
            execute("INSERT OR IGNORE INTO Professional_Specialties (professionalId, specialtyId) VALUES (?, ?)",
                    hp.getId(), s.getId());
        }
        for (ClinicLocation l : hp.getLocations()) {
            execute("INSERT OR IGNORE INTO Professional_Locations (professionalId, locationId) VALUES (?, ?)",
                    hp.getId(), l.getId());
        }
    }

    /** Loads every professional with its specialties and locations. */
    public List<HealthcareProfessional> findAll(Map<Integer, MedicalSpecialty> specialtiesById,
            Map<Integer, ClinicLocation> locationsById) {
        List<HealthcareProfessional> all = query("SELECT * FROM HealthcareProfessional ORDER BY id", rs -> {
            HealthcareProfessional hp = create(rs.getString("type"), rs.getString("firstName"),
                    rs.getString("lastName"), rs.getString("title"));
            hp.restoreId(rs.getInt("id"));
            return hp;
        });
        for (HealthcareProfessional hp : all) {
            for (Integer specialtyId : query(
                    "SELECT specialtyId FROM Professional_Specialties WHERE professionalId = ?",
                    rs -> rs.getInt(1), hp.getId())) {
                hp.addSpecialty(specialtiesById.get(specialtyId));
            }
            for (Integer locationId : query(
                    "SELECT locationId FROM Professional_Locations WHERE professionalId = ?",
                    rs -> rs.getInt(1), hp.getId())) {
                hp.addLocation(locationsById.get(locationId));
            }
        }
        return all;
    }

    private static String typeOf(HealthcareProfessional hp) {
        if (hp instanceof Nurse) {
            return "NURSE";
        }
        if (hp instanceof FamilyPhysician) {
            return "FAMILY_PHYSICIAN";
        }
        return "SPECIALIST_PHYSICIAN";
    }

    private static HealthcareProfessional create(String type, String first, String last, String title) {
        switch (type) {
            case "NURSE":
                return new Nurse(first, last, title);
            case "FAMILY_PHYSICIAN":
                return new FamilyPhysician(first, last, title);
            default:
                return new SpecialistPhysician(first, last, title);
        }
    }
}
