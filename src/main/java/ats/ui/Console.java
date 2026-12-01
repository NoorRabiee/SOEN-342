package ats.ui;

import ats.controller.BatchResult;
import ats.controller.SystemController;
import ats.domain.*;

import java.io.PrintStream;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Scanner;

// Command line menu: reads input, calls the SystemController, prints the result
public class Console {
    private final SystemController controller;
    private final Scanner in;
    private final PrintStream out;

    public Console(SystemController controller, Scanner in, PrintStream out) {
        this.controller = controller;
        this.in = in;
        this.out = out;
    }

    public void printBanner() {
        out.println("=== Appointment Tracking System ===");
    }

    public void preload(String csvPath) {
        importCsv(csvPath);
    }

    public void run() {
        while (true) {
            out.println("\n1. Import CSV  2. Export CSV  3. Make availability  4. Search availability");
            out.println("5. Add patient  6. Book appointment  7. Register arrival  8. Record referral");
            out.println("9. List appointments  10. Export appointments to iCal  0. Exit");
            String choice = ask("Choice");
            try {
                switch (choice) {
                    case "1": importCsv(ask("CSV file")); break;
                    case "2": exportCsv(); break;
                    case "3": makeAvailability(); break;
                    case "4": searchAvailability(); break;
                    case "5": addPatient(); break;
                    case "6": bookAppointment(); break;
                    case "7": registerArrival(); break;
                    case "8": recordReferral(); break;
                    case "9": listAppointments(); break;
                    case "10": exportToICal(); break;
                    case "0": return;
                    default: out.println("Unknown choice");
                }
            } catch (Exception e) {
                out.println("error: " + e.getMessage());
            }
        }
    }

    private void importCsv(String path) {
        try {
            BatchResult r = controller.importAvailability(Paths.get(path));
            out.println("Imported " + r.getCreated() + ", skipped " + r.getSkipped());
            for (String m : r.getMessages()) {
                out.println("  " + m);
            }
        } catch (Exception e) {
            out.println("error: " + e.getMessage());
        }
    }

    private void exportCsv() throws Exception {
        int n = controller.exportAvailability(Paths.get(ask("Output file")));
        out.println("Exported " + n + " availabilities");
    }

    private void listProfessionals() {
        for (HealthcareProfessional hp : controller.getProfessionals()) {
            out.println(hp.getId() + ". " + hp);
        }
    }

    private void makeAvailability() {
        listProfessionals();
        controller.selectProfessional(askInt("Professional id"));
        LocalDate from = LocalDate.parse(ask("From (YYYY-MM-DD)"));
        LocalDate to = LocalDate.parse(ask("To (YYYY-MM-DD)"));
        String type = ask("Repeat: daily / weekly / monthly");
        RepetitionPattern pattern;
        if (type.equals("weekly")) {
            pattern = RepetitionPattern.weekly(RepetitionPattern.parseDays(ask("Days (e.g. MON,WED)")));
        } else if (type.equals("monthly")) {
            pattern = RepetitionPattern.monthly(RepetitionPattern.parseDaysOfMonth(ask("Days of month (e.g. 1,15)")));
        } else {
            pattern = RepetitionPattern.daily();
        }
        LocalTime start = LocalTime.parse(ask("Start time (HH:MM)"));
        LocalTime end = LocalTime.parse(ask("End time (HH:MM)"));
        int slotDuration = askInt("Slot duration (minutes)");
        List<String> preview = controller.defineAvailability(from, to, pattern, start, end, slotDuration);
        out.println("Preview (" + preview.size() + " slots):");
        for (String line : preview) {
            out.println("  " + line);
        }
        if (ask("Confirm? (y/n)").equals("y")) {
            out.println(controller.confirmAvailability() + " availability slots created");
        }
    }

    // searchAvailability(professionalId | specialtyName, startDate, endDate)
    private List<Availability> searchAvailability() {
        String by = ask("Search by (1) professional or (2) specialty");
        List<Availability> slots;
        if (by.equals("2")) {
            String specialty = ask("Specialty name");
            LocalDate from = LocalDate.parse(ask("From (YYYY-MM-DD)"));
            LocalDate to = LocalDate.parse(ask("To (YYYY-MM-DD)"));
            slots = controller.searchAvailability(specialty, from, to);
        } else {
            listProfessionals();
            int id = askInt("Professional id");
            LocalDate from = LocalDate.parse(ask("From (YYYY-MM-DD)"));
            LocalDate to = LocalDate.parse(ask("To (YYYY-MM-DD)"));
            slots = controller.searchAvailability(id, from, to);
        }
        if (slots.isEmpty()) {
            out.println("No availability found");
        }
        for (Availability a : slots) {
            out.println("[" + a.getId() + "] " + a.getDate() + " " + a.getStart() + "-" + a.getEnd()
                    + " " + a.getProfessional() + " (" + a.getProfessional().getSpecialtyLabel() + ")");
        }
        return slots;
    }

    private void addPatient() {
        String first = ask("First name");
        String last = ask("Last name");
        String ramq = ask("RAMQ (blank if none)");
        String phone = ask("Phone (blank if none)");
        Patient p = controller.registerPatient(first, last, ramq, null, phone);
        out.println("Added " + p);
    }

    // Book Appointment SSD: searchPatient, selectPatient, searchAvailability, requestAppointment,
    // [attachReferral], [allocateResource]*, confirmAppointment
    private void bookAppointment() {
        Patient patient = findAndSelectPatient();

        if (searchAvailability().isEmpty()) {
            return;
        }
        int availabilityId = askInt("Availability id");
        for (MedicalService s : controller.getServices()) {
            out.println(s.getId() + ". " + s + requiredResourcesLabel(s));
        }
        int serviceId = askInt("Service id");
        for (ClinicLocation l : controller.getLocations()) {
            out.println(l.getId() + ". " + l);
        }
        int locationId = askInt("Location id");

        Appointment appt = controller.requestAppointment(patient.getId(), availabilityId, serviceId, locationId);
        out.println("Requested: " + appt);
        try {
            // <<extend>> Book Appointment with Referral
            boolean needsReferral = appt.getService().requiresReferral();
            if (needsReferral || ask("Attach a referral? (y/n)").equals("y")) {
                if (needsReferral) {
                    out.println("This service requires a referral.");
                }
                for (Referral r : controller.getReferrals()) {
                    if (r.getPatient() == patient) {
                        out.println(r.getId() + ". " + r);
                    }
                }
                out.println("Attached referral " + controller.attachReferral(askInt("Referral id")));
            }

            // <<extend>> Allocate Resources, loop [for each Resource required]
            if (!appt.getService().getRequiredResources().isEmpty()
                    || ask("Allocate resources? (y/n)").equals("y")) {
                for (Resource r : controller.getResources()) {
                    out.println(r.getId() + ". " + r);
                }
                while (true) {
                    String id = ask("Resource id to allocate (blank when done)");
                    if (id.isEmpty()) {
                        break;
                    }
                    try {
                        out.println("Allocated " + controller.allocateResource(Integer.parseInt(id)));
                    } catch (Exception e) {
                        out.println("error: " + e.getMessage());
                    }
                }
            }

            out.println("Confirmed: " + controller.confirmAppointment());
        } catch (Exception e) {
            out.println("error: " + e.getMessage());
            controller.cancelCurrentBooking();
            out.println("Booking cancelled, the time slot is free again.");
        }
    }

    private Patient findAndSelectPatient() {
        List<Patient> patients = controller.searchPatient(ask("RAMQ (blank to skip)"), null,
                ask("Phone (blank to skip)"), ask("Name (blank to skip)"));
        for (Patient p : patients) {
            out.println(p.getId() + ". " + p);
        }
        return controller.selectPatient(askInt("Patient id"));
    }

    private String requiredResourcesLabel(MedicalService s) {
        if (s.getRequiredResources().isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(" - needs: ");
        for (int i = 0; i < s.getRequiredResources().size(); i++) {
            sb.append(i == 0 ? "" : ", ").append(s.getRequiredResources().get(i).getName());
        }
        return sb.toString();
    }

    private void registerArrival() {
        Appointment a = controller.registerArrival(askInt("Appointment id"));
        out.println("Arrival registered: " + a);
    }

    private void recordReferral() {
        Patient patient = findAndSelectPatient();
        listProfessionals();
        int referringId = askInt("Referring professional id");
        String specialty = ask("Requested specialty");
        String reason = ask("Reason");
        String priority = ask("Priority (ROUTINE / URGENT)");
        Referral r = controller.recordReferral(patient.getId(), referringId, specialty, reason, priority);
        out.println("Recorded referral " + r);
    }

    // Export Appointments to iCal sequence diagram
    private void exportToICal() throws java.io.IOException {
        String by = ask("Export for (1) professional, (2) patient or (3) referral type");
        Integer professionalId = null;
        Integer patientId = null;
        String referralType = null;
        String fileName;
        if (by.equals("1")) {
            listProfessionals();
            professionalId = askInt("Professional id");
            fileName = "professional-" + professionalId + ".ics";
        } else if (by.equals("2")) {
            patientId = findAndSelectPatient().getId();
            fileName = "patient-" + patientId + ".ics";
        } else if (by.equals("3")) {
            referralType = ask("Referral type (a specialty such as Cardiology, or None)");
            fileName = "referral-" + referralType.trim().replaceAll("\\W+", "_").toLowerCase() + ".ics";
        } else {
            out.println("Unknown choice");
            return;
        }
        String text = ask("Start date YYYY-MM-DD (blank = today)");
        LocalDate startDate = text.isEmpty() ? LocalDate.now() : LocalDate.parse(text);

        String ics = controller.exportAppointments(professionalId, patientId, referralType, startDate);
        java.nio.file.Path file = Paths.get(fileName);
        java.nio.file.Files.writeString(file, ics);
        out.println("Exported to " + file.toAbsolutePath());
    }

    private void listAppointments() {
        List<Appointment> all = controller.getAppointments();
        if (all.isEmpty()) {
            out.println("No appointments");
        }
        for (Appointment a : all) {
            out.println(a);
        }
    }

    private String ask(String prompt) {
        out.print(prompt + ": ");
        return in.hasNextLine() ? in.nextLine().trim() : "0";
    }

    private int askInt(String prompt) {
        return Integer.parseInt(ask(prompt));
    }
}
