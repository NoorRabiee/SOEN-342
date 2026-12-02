package ats.persistence;

import ats.domain.AdministrativeStaff;

import java.util.List;

public class AdministrativeStaffMapper extends Mapper<AdministrativeStaff> {

    public AdministrativeStaffMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(AdministrativeStaff s) {
        execute("INSERT INTO AdministrativeStaff (id, name) VALUES (?, ?)", s.getId(), s.getName());
    }

    public List<AdministrativeStaff> findAll() {
        return query("SELECT * FROM AdministrativeStaff ORDER BY id", rs -> {
            AdministrativeStaff s = new AdministrativeStaff(rs.getString("name"));
            s.restoreId(rs.getInt("id"));
            return s;
        });
    }
}
