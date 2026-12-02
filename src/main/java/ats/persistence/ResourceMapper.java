package ats.persistence;

import ats.domain.Equipment;
import ats.domain.HumanRole;
import ats.domain.Resource;
import ats.domain.Room;

import java.util.List;

/**
 * Single-table inheritance: Room, Equipment and HumanRole all go in the
 * Resource table, told apart by the "type" column.
 */
public class ResourceMapper extends Mapper<Resource> {

    public ResourceMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(Resource r) {
        execute("INSERT INTO Resource (id, name, type) VALUES (?, ?, ?)", r.getId(), r.getName(), r.getType());
    }

    public List<Resource> findAll() {
        return query("SELECT * FROM Resource ORDER BY id", rs -> {
            Resource r = create(rs.getString("type"), rs.getString("name"));
            r.restoreId(rs.getInt("id"));
            return r;
        });
    }

    private static Resource create(String type, String name) {
        switch (type) {
            case "ROOM":
                return new Room(name);
            case "EQUIPMENT":
                return new Equipment(name);
            default:
                return new HumanRole(name);
        }
    }
}
