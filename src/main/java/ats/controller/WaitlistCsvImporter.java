package ats.controller;

import ats.domain.HealthcareProfessional;
import ats.domain.Patient;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Imports the "Waiting List" sample table (data/sample_waitlist.csv).
 * Columns: Patient First Name, Patient Last Name, RAMQ, Phone, Professional
 * First Name, Professional Last Name, Specialty, Priority, Start Date, End Date,
 * and the optional Referred By and Referral Specialty.
 * Give either the professional or the specialty; blank dates mean "any date".
 */
public class WaitlistCsvImporter {
    private static final String[] REQUIRED = {"patient first name", "patient last name", "priority"};

    public BatchResult importFrom(Path file, SystemController controller) throws IOException {
        return CsvRows.read(file, REQUIRED, row -> {
            String profFirst = row.get("professional first name");
            String profLast = row.get("professional last name");
            HealthcareProfessional hp = profFirst.isEmpty() && profLast.isEmpty()
                    ? null
                    : controller.findProfessional(profFirst, profLast);
            Patient patient = controller.findOrRegisterPatient(row.required("patient first name"),
                    row.required("patient last name"), row.get("ramq"), row.get("phone"));
            controller.waitlistFromCsv(patient, hp, row.get("specialty"),
                    Integer.parseInt(row.required("priority")), row.dateOrNull("start date"),
                    row.dateOrNull("end date"), row.get("referred by"), row.get("referral specialty"));
        });
    }
}
