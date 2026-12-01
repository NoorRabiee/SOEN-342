package ats.persistence;

import ats.domain.ClinicLocation;

import java.util.List;

public class ClinicLocationMapper extends Mapper<ClinicLocation> {

    public ClinicLocationMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(ClinicLocation l) {
        execute("INSERT INTO ClinicLocation (id, name, address) VALUES (?, ?, ?)",
                l.getId(), l.getName(), l.getAddress());
    }

    public List<ClinicLocation> findAll() {
        return query("SELECT id, name, address FROM ClinicLocation ORDER BY id", rs -> {
            ClinicLocation l = new ClinicLocation(rs.getString("name"), rs.getString("address"));
            l.restoreId(rs.getInt("id"));
            return l;
        });
    }
}
