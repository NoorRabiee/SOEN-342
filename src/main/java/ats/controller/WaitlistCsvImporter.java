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

    private static final String[] SPEC_REQUIRED = {"first name", "last name"};

    /**
     * The "Waiting List Patient Info" table exactly as in the course sample: (row number), First Name,
     * Last Name, Telephone, RAMQ, Insurance, Referral Type, Description. The table names no professional or
     * specialty, so the specialty is guessed from the Description (Family Medicine when nothing matches).
     * The priority is the row order (first row = 1 = most urgent); the dates are "any date".
     */
    public BatchResult importSpecFormat(Path file, SystemController controller) throws IOException {
        int[] priority = {0};
        return CsvRows.read(file, SPEC_REQUIRED, row -> {
            priority[0]++;
            Patient patient = controller.findOrRegisterPatient(row.required("first name"), row.required("last name"),
                    row.get("ramq"), row.get("telephone"));
            controller.waitlistFromCsv(patient, null, specialtyFor(row.get("description")), priority[0],
                    null, null, "", "");
        });
    }

    static String specialtyFor(String description) {
        String d = description == null ? "" : description.toLowerCase();
        if (d.contains("cardio") || d.contains("palpitation")) return "Cardiology";
        if (d.contains("dermat")) return "Dermatology";
        if (d.contains("orthop")) return "Orthopedics";
        if (d.contains("primary care")) return "Primary Care";
        return "Family Medicine";
    }
}
