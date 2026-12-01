package ats.persistence;

import ats.domain.Patient;

import java.util.List;

public class PatientMapper extends Mapper<Patient> {

    public PatientMapper(Database db) {
        super(db);
    }

    @Override
    public void insert(Patient p) {
        execute("INSERT INTO Patient (id, firstName, lastName, insuranceNum, dateOfBirth, phoneNum)"
                + " VALUES (?, ?, ?, ?, ?, ?)",
                p.getId(), p.getFirstName(), p.getLastName(), p.getInsuranceNum(), p.getDateOfBirth(),
                p.getPhoneNum());
    }

    public List<Patient> findAll() {
        return query("SELECT * FROM Patient ORDER BY id", rs -> {
            Patient p = new Patient(rs.getString("firstName"), rs.getString("lastName"),
                    rs.getString("insuranceNum"), toDate(rs.getString("dateOfBirth")), rs.getString("phoneNum"));
            p.restoreId(rs.getInt("id"));
            return p;
        });
    }
}
