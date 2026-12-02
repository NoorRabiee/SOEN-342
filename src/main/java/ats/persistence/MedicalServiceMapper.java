package ats.persistence;

import ats.domain.MedicalService;
import ats.domain.Resource;

import java.util.List;
import java.util.Map;

/** MedicalService rows, with the resources each service requires (Service_Resources). */
public class MedicalServiceMapper extends Mapper<MedicalService> {

    public MedicalServiceMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(MedicalService s) {
        execute("INSERT INTO MedicalService (id, name, requiresReferral) VALUES (?, ?, ?)",
                s.getId(), s.getName(), s.requiresReferral());
        for (Resource r : s.getRequiredResources()) {
            execute("INSERT OR IGNORE INTO Service_Resources (serviceId, resourceId) VALUES (?, ?)",
                    s.getId(), r.getId());
        }
    }

    public List<MedicalService> findAll(Map<Integer, Resource> resourcesById) {
        List<MedicalService> all = query("SELECT * FROM MedicalService ORDER BY id", rs -> {
            MedicalService s = new MedicalService(rs.getString("name"), rs.getInt("requiresReferral") != 0);
            s.restoreId(rs.getInt("id"));
            return s;
        });
        for (MedicalService s : all) {
            for (Integer resourceId : query(
                    "SELECT resourceId FROM Service_Resources WHERE serviceId = ? ORDER BY resourceId",
                    rs -> rs.getInt(1), s.getId())) {
                s.addRequiredResource(resourcesById.get(resourceId));
            }
        }
        return all;
    }
}
