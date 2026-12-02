package ats.controller;

import ats.domain.HealthcareProfessional;
import ats.domain.Patient;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Imports the "Booked Appointments" sample table (data/sample_booked_appointments.csv).
 * Columns: Patient First Name, Patient Last Name, RAMQ, Phone, Professional First
 * Name, Professional Last Name, Service, Location, Date, Start, End, and the
 * optional Referred By and Referral Specialty (for services that need a referral).
 * Professionals must exist already (import the availability CSV first).
 */
public class BookedAppointmentCsvImporter {
    private static final String[] REQUIRED = {
        "patient first name", "patient last name", "professional first name", "professional last name",
        "service", "location", "date", "start", "end"
    };

    public BatchResult importFrom(Path file, SystemController controller) throws IOException {
        return CsvRows.read(file, REQUIRED, row -> {
            HealthcareProfessional hp = controller.findProfessional(row.required("professional first name"),
                    row.required("professional last name"));
            Patient patient = controller.findOrRegisterPatient(row.required("patient first name"),
                    row.required("patient last name"), row.get("ramq"), row.get("phone"));
            controller.bookFromCsv(patient, hp, row.required("service"), row.required("location"),
                    LocalDate.parse(row.required("date")), LocalTime.parse(row.required("start")),
                    LocalTime.parse(row.required("end")), row.get("referred by"), row.get("referral specialty"));
        });
    }

    private static final String[] SPEC_REQUIRED = {"professional", "patient", "date", "start", "end"};

    /**
     * The "Booked Appointments" table exactly as in the course sample: Professional, Date, Start, End,
     * Patient, Telephone, RAMQ No. Full names are split at the last space (a leading "Dr." is ignored).
     * The table has no service or location, so the default service and the first clinic location are used.
     */
    public BatchResult importSpecFormat(Path file, SystemController controller) throws IOException {
        return CsvRows.read(file, SPEC_REQUIRED, row -> {
            String[] prof = CsvRows.splitName(row.required("professional"));
            String[] pat = CsvRows.splitName(row.required("patient"));
            HealthcareProfessional hp = controller.findProfessional(prof[0], prof[1]);
            String ramq = row.get("ramq no.").isEmpty() ? row.get("ramq") : row.get("ramq no.");
            String phone = row.get("telephone").isEmpty() ? row.get("phone") : row.get("telephone");
            Patient patient = controller.findOrRegisterPatient(pat[0], pat[1], ramq, phone);
            controller.bookFromCsv(patient, hp, controller.defaultServiceName(), controller.defaultLocationName(),
                    LocalDate.parse(row.required("date")), LocalTime.parse(row.required("start")),
                    LocalTime.parse(row.required("end")), "", "");
        });
    }
}
