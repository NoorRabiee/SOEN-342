package ats.persistence;

import ats.domain.HealthcareProfessional;
import ats.domain.Schedule;

import java.util.List;
import java.util.Map;

public class ScheduleMapper extends Mapper<Schedule> {

    public ScheduleMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(Schedule s) {
        execute("INSERT INTO Schedule (id, professionalId) VALUES (?, ?)", s.getId(), s.getProfessional().getId());
    }

    /** Loads each professional's Schedule and gives it its database id. */
    public List<Schedule> findAll(Map<Integer, HealthcareProfessional> professionalsById) {
        return query("SELECT id, professionalId FROM Schedule ORDER BY id", rs -> {
            Schedule s = professionalsById.get(rs.getInt("professionalId")).getSchedule();
            s.restoreId(rs.getInt("id"));
            return s;
        });
    }
}
