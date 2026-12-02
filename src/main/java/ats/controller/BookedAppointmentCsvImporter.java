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
}
