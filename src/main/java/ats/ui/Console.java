package ats.ui;

import ats.controller.BatchResult;
import ats.controller.SystemController;
import ats.domain.*;

import java.io.PrintStream;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;
import java.util.function.Function;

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

    /** Imports a CSV given on the command line (availability, booked appointments or waiting list). */
    public void preload(String csvPath) {
        out.println("Importing " + csvPath);
        importCsv(csvPath);
    }

    public void run() {
        while (true) {
            out.println("\n[Signed in as " + controller.getCurrentUserLabel() + "]");
            out.println("1. Import CSV  2. Export CSV  3. Make availability  4. Search availability");
            out.println("5. Add patient  6. Book appointment  7. Register arrival  8. Record referral");
            out.println("9. List appointments  10. Export appointments to iCal");
            out.println("11. Sign in / out  12. Conduct consultation  13. Finalize appointment  14. View clinical record");
            out.println("15. Cancel appointment  16. Reschedule appointment  17. Join waitlist  18. Manage waitlist");
            out.println("19. View access log  0. Exit");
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
                    case "11": signInOut(); break;
                    case "12": conductConsultation(); break;
                    case "13": finalizeAppointment(); break;
                    case "14": viewClinicalRecord(); break;
                    case "15": cancelAppointment(); break;
                    case "16": rescheduleAppointment(); break;
                    case "17": joinWaitlist(); break;
                    case "18": manageWaitlist(); break;
                    case "19": viewAccessLog(); break;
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
            BatchResult r = controller.importCsv(Paths.get(path));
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
        LocalDate from = askDate("From (YYYY-MM-DD)");
        LocalDate to = askDate("To (YYYY-MM-DD)");
        String type = ask("Repeat: daily / weekly / monthly");
        RepetitionPattern pattern;
        if (type.equals("weekly")) {
            pattern = RepetitionPattern.weekly(RepetitionPattern.parseDays(ask("Days (e.g. MON,WED)")));
        } else if (type.equals("monthly")) {
            pattern = RepetitionPattern.monthly(RepetitionPattern.parseDaysOfMonth(ask("Days of month (e.g. 1,15)")));
        } else {
            pattern = RepetitionPattern.daily();
        }
        LocalTime start = askTime("Start time (HH:MM)");
        LocalTime end = askTime("End time (HH:MM)");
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
            LocalDate from = askDate("From (YYYY-MM-DD)");
            LocalDate to = askDate("To (YYYY-MM-DD)");
            slots = controller.searchAvailability(specialty, from, to);
        } else {
            listProfessionals();
            int id = askInt("Professional id");
            LocalDate from = askDate("From (YYYY-MM-DD)");
            LocalDate to = askDate("To (YYYY-MM-DD)");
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
        LocalDate dob = askOptionalDate("Date of birth YYYY-MM-DD (blank if unknown)");
        String phone = ask("Phone (blank if none)");
        Patient p = controller.registerPatient(first, last, ramq, dob, phone);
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
                    Integer id = askOptionalInt("Resource id to allocate (blank when done)");
                    if (id == null) {
                        break;
                    }
                    try {
                        out.println("Allocated " + controller.allocateResource(id));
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
        String ramq = ask("RAMQ (blank to skip)");
        LocalDate dob = askOptionalDate("Date of birth YYYY-MM-DD (blank to skip)");
        List<Patient> patients = controller.searchPatient(ramq, dob,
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
        LocalDate startDate = askOptionalDate("Start date YYYY-MM-DD (blank = today)");
        if (startDate == null) {
            startDate = LocalDate.now();
        }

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

    // ===================================================================
    // Part B menus
    // ===================================================================

    // 11. A professional signs in to access clinical information; blank = back to administrative staff
    private void signInOut() {
        listProfessionals();
        Integer id = askOptionalInt("Professional id to sign in (blank = administrative staff)");
        if (id == null) {
            controller.signOut();
        } else {
            controller.signInProfessional(id);
        }
        out.println("Signed in as " + controller.getCurrentUserLabel());
    }

    // 12. Conduct Consultation SSD: startConsultation, recordConsultation, [issueReferral]*, [requestFollowUp],
    // endConsultation
    private void conductConsultation() {
        if (controller.getSignedInProfessional() == null) {
            out.println("A healthcare professional must sign in first.");
            signInOut();
        }
        HealthcareProfessional me = controller.getSignedInProfessional();
        if (me == null) {
            return;
        }
        Consultation c = controller.getCurrentConsultation();
        if (c == null) {
            List<Appointment> arrived = controller.getAppointmentsByStatus(AppointmentStatus.ARRIVED);
            arrived.removeIf(a -> a.getProfessional() != me);
            if (arrived.isEmpty()) {
                out.println("No ARRIVED appointment for " + me.getDisplayName()
                        + " (register the patient's arrival first, menu 7).");
                return;
            }
            for (Appointment a : arrived) {
                out.println(a);
            }
            c = controller.startConsultation(askInt("Appointment id"));
        }

        // patient info and clinical record
        Patient p = c.getPatient();
        out.println("Patient: " + p.getFullName()
                + (p.getDateOfBirth() == null ? "" : ", born " + p.getDateOfBirth()));
        ClinicalRecord record = controller.getClinicalRecordOf(p);
        if (record == null || record.getConsultations().isEmpty()) {
            out.println("Clinical record: no previous consultation");
        } else {
            printRecord(record);
        }

        if (!c.isRecorded()) {
            while (true) {
                try {
                    controller.recordConsultation(ask("Observation"), ask("Diagnosis"), ask("Treatment recommendation"),
                            ask("Follow-up requirement (blank if none)"));
                    out.println("Consultation saved.");
                    break;
                } catch (IllegalArgumentException e) {
                    out.println("error: " + e.getMessage());
                    if (!ask("Try again? (y/n)").equals("y")) {
                        out.println("The consultation stays in progress; choose 12 again to finish it.");
                        return;
                    }
                }
            }
        }

        // <<extend>> Issue Referral
        while (ask("Issue a referral? (y/n)").equals("y")) {
            try {
                Referral r = controller.issueReferral(ask("Requested specialty or professional"),
                        ask("Reason"), ask("Priority (ROUTINE / URGENT)"));
                out.println("Referral issued: " + r);
            } catch (Exception e) {
                out.println("error: " + e.getMessage());
            }
        }

        // <<extend>> Request Follow-Up
        if (!c.getFollowUpReq().isEmpty() && ask("Request the follow-up appointment? (y/n)").equals("y")) {
            try {
                LocalDateTime when = askDateTime("Date and time (YYYY-MM-DD HH:MM)");
                Appointment f = controller.requestFollowUp(when, ask("Reason"));
                out.println("Follow-up requested: " + f);
            } catch (Exception e) {
                out.println("error: " + e.getMessage());
            }
        }

        Consultation done = controller.endConsultation();
        out.println("Consultation ended:");
        out.println("  " + done);
        out.println("Finalize the appointment with menu 13.");
    }

    // 13. Finalize Appointment (CO13)
    private void finalizeAppointment() {
        for (Appointment a : controller.getAppointmentsByStatus(AppointmentStatus.ARRIVED)) {
            out.println(a + (a.getConsultation() == null ? " (no consultation yet)" : ""));
        }
        int id = askInt("Appointment id");
        String notes = ask("Additional notes (fees, prescriptions, other details; blank if none)");
        out.println("Completed: " + controller.finalizeAppointment(id, notes));
    }

    // 14. viewClinicalRecord(patientId): professionals only
    private void viewClinicalRecord() {
        Patient p = findAndSelectPatient();
        printRecord(controller.viewClinicalRecord(p.getId()));
    }

    private void printRecord(ClinicalRecord record) {
        out.println(record);
        for (Consultation c : record.getConsultations()) {
            out.println("  " + c);
        }
    }

    // 15. Cancel Appointment, then Identify Eligible Waitlisted Patients and offer the freed slot
    private void cancelAppointment() {
        listAppointments();
        int id = askInt("Appointment id to cancel");
        Appointment a = controller.getAppointment(id);
        List<WaitlistEntry> eligible = controller.cancelAppointment(id);
        out.println("Cancelled: " + a);
        offerFreedSlot(a.getAvailability(), eligible);
    }

    // 16. Reschedule Appointment
    private void rescheduleAppointment() {
        listAppointments();
        int id = askInt("Appointment id to reschedule");
        out.println("Find the new time slot:");
        if (searchAvailability().isEmpty()) {
            return;
        }
        int newSlot = askInt("New availability id");
        Availability old = controller.getAppointment(id).getAvailability();
        List<WaitlistEntry> eligible = controller.rescheduleAppointment(id, newSlot);
        out.println("Rescheduled: " + controller.getAppointment(id));
        offerFreedSlot(old, eligible);
    }

    private void offerFreedSlot(Availability freed, List<WaitlistEntry> eligible) {
        if (freed == null) {
            return;
        }
        if (eligible.isEmpty()) {
            out.println("No eligible waitlisted patients for the freed slot.");
            return;
        }
        out.println(eligible.size() + " waitlisted patient(s) eligible for the freed slot [" + freed.getId() + "] "
                + freed.getDate() + " " + freed.getStart() + "-" + freed.getEnd());
        if (ask("Offer it now? (y/n)").equals("y")) {
            offerSlot(freed.getId());
        }
    }

    // Offer Appointment to Waitlisted Patient SSD
    private void offerSlot(int availabilityId) {
        while (true) {
            List<WaitlistEntry> eligible;
            try {
                eligible = controller.viewEligibleWaitlistedPatients(availabilityId);
            } catch (IllegalStateException e) {
                out.println(e.getMessage());
                return;
            }
            out.println("Eligible waitlisted patients (by priority):");
            for (WaitlistEntry e : eligible) {
                out.println("  " + e);
            }
            Integer entryId = askOptionalInt("Entry id to contact (blank to stop)");
            if (entryId == null) {
                return;
            }
            Patient p = controller.selectWaitlistEntry(entryId);
            out.println("Contact " + p.getFullName() + ": " + (p.getPhoneNum() == null ? "no phone on file" : p.getPhoneNum()));
            String answer = ask("Does the patient accept? (y = accept, n = decline, r = remove from waitlist)");
            if (answer.equals("y")) {
                out.println("Booked: " + controller.acceptOffer(entryId));
                return;
            } else if (answer.equals("r")) {
                controller.removeFromWaitlist(entryId);
                out.println("Removed from the waitlist.");
            } else {
                controller.declineOffer(entryId);
                out.println("Offer declined; the patient stays on the waitlist.");
            }
        }
    }

    // 17. Join Waitlist (<<extend>> of Book Appointment when no slot suits the patient)
    private void joinWaitlist() {
        Patient p = findAndSelectPatient();
        String by = ask("Wait for (1) a professional or (2) a specialty");
        Integer professionalId = null;
        String specialty = null;
        if (by.equals("1")) {
            listProfessionals();
            professionalId = askInt("Professional id");
        } else {
            specialty = ask("Specialty name");
        }
        Integer priority = askOptionalInt("Priority (1 = most urgent, blank = 3)");
        LocalDate from = askOptionalDate("Earliest date YYYY-MM-DD (blank = any)");
        LocalDate to = askOptionalDate("Latest date YYYY-MM-DD (blank = any)");
        WaitlistEntry e = controller.joinWaitlist(p.getId(), professionalId, specialty,
                priority == null ? 3 : priority, from, to);
        out.println("Added to the waitlist: " + e);
    }

    // 18. Waitlist: view, Change Waitlist Priority, Remove from Waitlist, offer a free slot
    private void manageWaitlist() {
        List<WaitlistEntry> all = controller.getWaitlist();
        if (all.isEmpty()) {
            out.println("The waitlist is empty");
        }
        for (WaitlistEntry e : all) {
            out.println(e);
        }
        String what = ask("(1) change priority  (2) remove an entry  (3) offer a free slot  (blank = back)");
        if (what.equals("1")) {
            out.println("Updated: " + controller.changeWaitlistPriority(askInt("Entry id"), askInt("New priority")));
        } else if (what.equals("2")) {
            controller.removeFromWaitlist(askInt("Entry id"));
            out.println("Removed from the waitlist.");
        } else if (what.equals("3")) {
            out.println("Find the free slot to offer:");
            if (searchAvailability().isEmpty()) {
                return;
            }
            offerSlot(askInt("Availability id"));
        }
    }

    // 19. Every access to clinical information
    private void viewAccessLog() {
        List<AccessLogEntry> log = controller.getAccessLog();
        if (log.isEmpty()) {
            out.println("No access to clinical information yet");
        }
        for (AccessLogEntry e : log) {
            out.println(e);
        }
    }

    private String ask(String prompt) {
        String line = readLine(prompt);
        return line == null ? "0" : line;
    }

    // Prints the prompt and reads one line; null when there is no more input
    private String readLine(String prompt) {
        out.print(prompt + ": ");
        return in.hasNextLine() ? in.nextLine().trim() : null;
    }

    // Asks again until the text can be converted by the parser; hint tells the user what is expected
    private <T> T askValid(String prompt, String hint, Function<String, T> parser) {
        while (true) {
            String text = readLine(prompt);
            if (text == null) {
                throw new IllegalStateException("No more input");
            }
            try {
                return parser.apply(text);
            } catch (NumberFormatException | DateTimeParseException e) {
                out.println("Invalid input \"" + text + "\": " + hint);
            }
        }
    }

    private int askInt(String prompt) {
        return askValid(prompt, "please enter a whole number", Integer::parseInt);
    }

    // Blank gives null
    private Integer askOptionalInt(String prompt) {
        return askValid(prompt, "please enter a whole number or leave it blank",
                text -> text.isEmpty() ? null : Integer.valueOf(text));
    }

    private LocalDate askDate(String prompt) {
        return askValid(prompt, "please use the format YYYY-MM-DD, e.g. 2026-12-06", LocalDate::parse);
    }

    // Blank gives null
    private LocalDate askOptionalDate(String prompt) {
        return askValid(prompt, "please use the format YYYY-MM-DD or leave it blank",
                text -> text.isEmpty() ? null : LocalDate.parse(text));
    }

    private LocalTime askTime(String prompt) {
        return askValid(prompt, "please use the format HH:MM, e.g. 09:30", LocalTime::parse);
    }

    private LocalDateTime askDateTime(String prompt) {
        return askValid(prompt, "please use the format YYYY-MM-DD HH:MM, e.g. 2026-12-06 14:00",
                text -> LocalDateTime.parse(text.replace(' ', 'T')));
    }
}
