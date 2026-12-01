package ats.persistence;

import ats.domain.MedicalSpecialty;

import java.util.List;

public class MedicalSpecialtyMapper extends Mapper<MedicalSpecialty> {

    public MedicalSpecialtyMapper(Database db) {
        super(db);
    }

    /** Saves the specialty unless it is already in the table. */
    @Override
    public void insert(MedicalSpecialty s) {
        execute("INSERT OR IGNORE INTO MedicalSpecialty (id, name) VALUES (?, ?)", s.getId(), s.getName());
    }

    public List<MedicalSpecialty> findAll() {
        return query("SELECT id, name FROM MedicalSpecialty ORDER BY id", rs -> {
            MedicalSpecialty s = new MedicalSpecialty(rs.getString("name"));
            s.restoreId(rs.getInt("id"));
            return s;
        });
    }
}
