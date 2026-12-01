package ats.controller;

import ats.catalog.*;
import ats.domain.*;
import ats.export.AppointmentICalExporter;
import ats.export.ICal4jGateway;
import ats.persistence.*;
import ats.util.TextUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles the system operations from the SSDs (GRASP controller)
 * The Console only talks to this class
 * Design class: it is not part of the domain model
 */
public class SystemController {

    private final HealthcareProfessionalCatalog professionals = new HealthcareProfessionalCatalog();
    private final MedicalSpecialtyCatalog specialties = new MedicalSpecialtyCatalog();
    private final PatientCatalog patients = new PatientCatalog();
    private final ScheduleCatalog schedules = new ScheduleCatalog();
    private final AppointmentCatalog appointments = new AppointmentCatalog();
    private final ClinicLocationCatalog locations = new ClinicLocationCatalog();
    private final MedicalServiceCatalog services = new MedicalServiceCatalog();
    private final ResourceCatalog resources = new ResourceCatalog();
    private final ReferralCatalog referrals = new ReferralCatalog();

    private final AvailabilityCsvImporter importer = new AvailabilityCsvImporter();
    private final AvailabilityCsvExporter exporter = new AvailabilityCsvExporter();
    private final AppointmentICalExporter icalExporter = new AppointmentICalExporter(new ICal4jGateway());

    // The staff member using the console (CO1: Appointment linked to the staff who made the request)
    private final AdministrativeStaff currentStaff = new AdministrativeStaff("Front Desk");

    // Persistence (Data Mapper pattern)
    private final Database db;
    private final MedicalSpecialtyMapper specialtyMapper;
    private final ClinicLocationMapper locationMapper;
    private final HealthcareProfessionalMapper professionalMapper;
    private final ScheduleMapper scheduleMapper;
    private final AvailabilityMapper availabilityMapper;
    private final PatientMapper patientMapper;

    public SystemController(Database db) {
        this.db = db;
        this.specialtyMapper = new MedicalSpecialtyMapper(db);
        this.locationMapper = new ClinicLocationMapper(db);
        this.professionalMapper = new HealthcareProfessionalMapper(db);
        this.scheduleMapper = new ScheduleMapper(db);
        this.availabilityMapper = new AvailabilityMapper(db);
        this.patientMapper = new PatientMapper(db);
        loadFromDatabase();
        seedReferenceData();
    }

    /** Fills the catalogs with what was saved in the database (in foreign-key order). */
    private void loadFromDatabase() {
        Map<Integer, MedicalSpecialty> specialtiesById = new HashMap<>();
        for (MedicalSpecialty s : specialtyMapper.findAll()) {
            specialties.add(s);
            specialtiesById.put(s.getId(), s);
        }
        Map<Integer, ClinicLocation> locationsById = new HashMap<>();
        for (ClinicLocation l : locationMapper.findAll()) {
            locations.add(l);
            locationsById.put(l.getId(), l);
        }
        Map<Integer, HealthcareProfessional> professionalsById = new HashMap<>();
        for (HealthcareProfessional hp : professionalMapper.findAll(specialtiesById, locationsById)) {
            professionals.add(hp);
            professionalsById.put(hp.getId(), hp);
        }
        Map<Integer, Schedule> schedulesById = new HashMap<>();
        for (Schedule s : scheduleMapper.findAll(professionalsById)) {
            schedules.register(s);
            schedulesById.put(s.getId(), s);
        }
        availabilityMapper.loadInto(schedulesById);
        for (Patient p : patientMapper.findAll()) {
            patients.add(p);
        }
    }

    /**
     * The clinic's predefined locations, resources and services.
     * Resources are "a list of predefined resources" (Iteration II).
     */
    private void seedReferenceData() {
        if (locations.getAll().isEmpty()) { // first run: empty database
            ClinicLocation main = locations.add(
                    new ClinicLocation("Clinique Centre-Ville", "1000 Rue Sainte-Catherine O, Montreal"));
            ClinicLocation laval = locations.add(
                    new ClinicLocation("Clinique Laval", "1600 Boul. Le Corbusier, Laval"));
            db.inTransaction(() -> {
                locationMapper.insert(main);
                locationMapper.insert(laval);
            });
        }

        // TODO (Part B, B5): save services and resources too, and only seed them when their tables are empty

        Resource room1 = resources.add(new Room("Exam Room 1"));
        Resource room2 = resources.add(new Room("Procedure Room"));
        Resource ecg = resources.add(new Equipment("ECG Machine"));
        resources.add(new Equipment("Dermatoscope"));
        Resource nurse = resources.add(new HumanRole("Nurse Assistant"));

        services.add(new MedicalService("General Consultation", false));
        MedicalService cardio = services.add(new MedicalService("Cardiology Consultation", true));
        cardio.addRequiredResource(ecg);
        services.add(new MedicalService("Dermatology Consultation", true));
        MedicalService procedure = services.add(new MedicalService("Minor Procedure", false));
        procedure.addRequiredResource(room2);
        procedure.addRequiredResource(nurse);
        services.add(new MedicalService("Follow-up Visit", false)).addRequiredResource(room1);
    }

    // set-up
    // helpers (PoC convenience)

    // Returns the existing professional (adding the specialty if new) or creates one
    public HealthcareProfessional registerProfessional(String first, String last, String title, String specialtyName) {
        MedicalSpecialty specialty = (specialtyName == null || specialtyName.trim().isEmpty())
                ? null
                : specialties.getOrCreate(specialtyName);
        HealthcareProfessional existing = professionals.findByFullName(first, last);
        if (existing != null) {
            existing.addSpecialty(specialty);
            db.inTransaction(() -> {
                if (specialty != null) {
                    specialtyMapper.insert(specialty);
                }
                professionalMapper.saveLinks(existing);
            });
            return existing;
        }
        HealthcareProfessional hp = professionals.create(first, last, title, specialty);
        schedules.register(hp.getSchedule());
        // the CSV has no location column: new professionals practise at the main clinic
        hp.addLocation(locations.getAll().get(0));
        db.inTransaction(() -> {
            if (specialty != null) {
                specialtyMapper.insert(specialty);
            }
            professionalMapper.insert(hp);
            scheduleMapper.insert(hp.getSchedule());
        });
        return hp;
    }

    public Patient registerPatient(String first, String last, String insuranceNum, LocalDate dob, String phone) {
        Patient p = patients.add(new Patient(first, last, insuranceNum, dob, phone));
        patientMapper.insert(p);
        return p;
    }

    // Make Availability

    /**
     * Creates one availability slot of {@code slotMinutes} for every day in [from,
     * to] that matches the pattern,
     * from {@code start} to {@code end}. Slots that overlap an existing one are
     * skipped.
     */
    public BatchResult makeAvailability(HealthcareProfessional hp, LocalDate from, LocalDate to,
            RepetitionPattern pattern, LocalTime start, LocalTime end, int slotMinutes) {
        if (hp == null || from == null || to == null || pattern == null || start == null || end == null) {
            throw new IllegalArgumentException("professional, dates, pattern and times are required");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("start date must not be after end date");
        }
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("start time must be before end time");
        }
        if (slotMinutes <= 0) {
            throw new IllegalArgumentException("slot length must be positive");
        }
        BatchResult result = new BatchResult();
        int startMin = start.getHour() * 60 + start.getMinute();
        int endMin = end.getHour() * 60 + end.getMinute();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (!pattern.matches(d)) {
                continue;
            }
            for (int m = startMin; m + slotMinutes <= endMin; m += slotMinutes) {
                try {
                    hp.getSchedule().addAvailability(d, LocalTime.of(m / 60, m % 60),
                            LocalTime.of((m + slotMinutes) / 60, (m + slotMinutes) % 60));
                    result.created();
                } catch (IllegalStateException overlap) {
                    result.skipped(null);
                }
            }
        }
        availabilityMapper.insertAll(hp.getSchedule().getAvailabilities());
        return result;
    }

    // Search
    // Availability

    public List<Availability> searchAvailability(String professionalNamePart, String specialtyPart,
            LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("start date must not be after end date");
        }
        return schedules.searchFree(professionalNamePart, specialtyPart, from, to);
    }

    // Book
    // Appointment (SSD operations)

    private Patient selectedPatient;
    private Appointment currentBooking; // the REQUESTED appointment being built

    public List<Patient> searchPatient(String insuranceNum, LocalDate dob, String phone, String namePart) {
        List<Patient> found = patients.search(insuranceNum, dob, phone, namePart);
        if (found.isEmpty()) {
            throw new IllegalStateException("No patient found");
        }
        return found;
    }

    public Patient selectPatient(int patientId) {
        Patient p = patients.find(patientId);
        if (p == null) {
            throw new IllegalArgumentException("No patient found");
        }
        selectedPatient = p;
        return p;
    }

    // searchAvailability(specialtyName, startDate, endDate): the other form of the SSD operation
    public List<Availability> searchAvailability(String specialtyName, LocalDate startDate, LocalDate endDate) {
        checkDateRange(startDate, endDate);
        boolean known = false;
        for (HealthcareProfessional hp : professionals.getAll()) {
            if (hp.hasSpecialtyLike(specialtyName)) {
                known = true;
            }
        }
        if (TextUtil.isBlank(specialtyName) || !known) {
            throw new IllegalArgumentException("Professional or specialty not found");
        }
        return schedules.searchFree(null, specialtyName, startDate, endDate);
    }

    /** CO1: fails with "Time slot unavailable" or "Professional not available at this location". */
    public Appointment requestAppointment(int patientId, int availabilityId, int serviceId, int locationId) {
        if (currentBooking != null) {
            throw new IllegalStateException("Finish or cancel the current booking first");
        }
        Patient patient = patients.find(patientId);
        if (patient == null) {
            throw new IllegalArgumentException("No patient found");
        }
        Availability av = schedules.findAvailability(availabilityId);
        if (av == null) {
            throw new IllegalArgumentException("Time slot unavailable");
        }
        MedicalService service = services.find(serviceId);
        if (service == null) {
            throw new IllegalArgumentException("Medical service not found");
        }
        ClinicLocation location = locations.find(locationId);
        if (location == null) {
            throw new IllegalArgumentException("Clinic location not found");
        }
        // OCL: a professional may not be double booked
        if (appointments.hasOverlap(av.getProfessional(), av.getDate(), av.getStart(), av.getEnd())) {
            throw new IllegalStateException("Time slot unavailable");
        }
        currentBooking = appointments.add(new Appointment(patient, av, service, location, currentStaff));
        return currentBooking;
    }

    /** CO4 (<<extend>> Book Appointment with Referral). */
    public Referral attachReferral(int referralId) {
        Referral r = referrals.find(referralId);
        requireCurrentBooking().attachReferral(r);
        return r;
    }

    /** CO5 (<<extend>> Allocate Resources), called once per resource. */
    public Resource allocateResource(int resourceId) {
        Resource r = resources.find(resourceId);
        requireCurrentBooking().allocateResource(r);
        return r;
    }

    /** CO6: REQUESTED -> CONFIRMED, ends the current booking. */
    public Appointment confirmAppointment() {
        Appointment a = requireCurrentBooking();
        a.confirm();
        currentBooking = null;
        return a;
    }

    /** Abandons the booking in progress so its time slot is freed again. */
    public void cancelCurrentBooking() {
        if (currentBooking != null) {
            currentBooking.cancel();
            currentBooking = null;
        }
    }

    public Appointment getCurrentBooking() {
        return currentBooking;
    }

    private Appointment requireCurrentBooking() {
        if (currentBooking == null) {
            throw new IllegalStateException("No appointment is being booked (call requestAppointment first)");
        }
        return currentBooking;
    }

    private static void checkDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Invalid date range");
        }
    }

    /**
     * Records a referral the clinic received (e.g. from a family physician) as
     * ACCEPTED, so it can be attached when booking. PoC helper, not a system
     * operation; referrals issued during a consultation come from issueReferral.
     */
    public Referral recordReferral(int patientId, int referringProfessionalId, String specialtyName,
            String reason, String priority) {
        Patient patient = patients.find(patientId);
        HealthcareProfessional referring = professionals.find(referringProfessionalId);
        if (patient == null || referring == null) {
            throw new IllegalArgumentException("Patient or referring professional not found");
        }
        MedicalSpecialty specialty = TextUtil.isBlank(specialtyName) ? null : specialties.getOrCreate(specialtyName);
        Referral r = new Referral(referring, patient, specialty, null, reason, priority);
        r.accept();
        return referrals.add(r);
    }

    // ===== Operations from the interaction diagrams =====

    // Search Availability (by professional)
    public List<Availability> searchAvailability(int professionalId, LocalDate startDate, LocalDate endDate) {
        HealthcareProfessional hp = professionals.find(professionalId);
        if (hp == null) {
            throw new IllegalArgumentException("Professional or specialty not found");
        }
        checkDateRange(startDate, endDate);
        Schedule sch = hp.getSchedule();
        return sch.getFreeAvailabilities(startDate, endDate);
    }

    // Make Availability: selectProfessional -> defineAvailability -> confirmAvailability
    private Schedule selectedSchedule;
    private List<LocalDate> dates;
    private List<TimeSlot> slots;

    public Schedule selectProfessional(int professionalId) {
        HealthcareProfessional hp = professionals.find(professionalId);
        if (hp == null) {
            throw new IllegalArgumentException("Professional not found");
        }
        selectedSchedule = hp.getSchedule();
        return selectedSchedule;
    }

    // Returns the preview: one line per generated slot ("2026-11-02 09:00-09:30")
    public List<String> defineAvailability(LocalDate startDate, LocalDate endDate,
            RepetitionPattern repetitionPattern, LocalTime startTime, LocalTime endTime, int slotDuration) {
        if (selectedSchedule == null) {
            throw new IllegalStateException("Select a professional first");
        }
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Invalid date, time or slot duration");
        }
        RecurrenceRule rule = new RecurrenceRule(startDate, endDate, repetitionPattern);
        List<LocalDate> newDates = rule.generateDates();
        List<TimeSlot> newSlots = TimeSlot.split(startTime, endTime, slotDuration);
        if (newDates.isEmpty() || newSlots.isEmpty()) {
            throw new IllegalStateException("No time slots generated");
        }
        // All slots are validated before any is created
        List<String> preview = new java.util.ArrayList<>();
        for (LocalDate date : newDates) {
            for (TimeSlot slot : newSlots) {
                if (selectedSchedule.overlaps(date, slot.getStart(), slot.getEnd())) {
                    throw new IllegalStateException("Overlapping availability");
                }
                preview.add(date + " " + slot);
            }
        }
        dates = newDates;
        slots = newSlots;
        return preview;
    }

    // CO10: one Availability per generated slot, each linked to the professional's Schedule
    public int confirmAvailability() {
        if (dates == null || slots == null) {
            throw new IllegalStateException("Define the availability first");
        }
        int created = 0;
        for (LocalDate date : dates) {
            for (TimeSlot slot : slots) {
                selectedSchedule.addAvailability(date, slot.getStart(), slot.getEnd());
                created++;
            }
        }
        availabilityMapper.insertAll(selectedSchedule.getAvailabilities());
        dates = null;
        slots = null;
        return created;
    }

    // Register Arrival
    public Appointment registerArrival(int appointmentId) {
        Appointment appt = appointments.getAppointment(appointmentId);
        if (appt == null) {
            throw new IllegalStateException("No valid appointment for today");
        }
        appt.registerArrival();
        return appt;
    }

    // Export Appointments to iCal (CO14)

    /**
     * exportAppointments(professionalId | patientId | referralType, startDate).
     * Exactly one selector must be given; startDate null means today.
     * A professional's calendar leaves out patient names.
     */
    public String exportAppointments(Integer professionalId, Integer patientId, String referralType,
            LocalDate startDate) {
        int selected = (professionalId != null ? 1 : 0) + (patientId != null ? 1 : 0)
                + (TextUtil.isBlank(referralType) ? 0 : 1);
        if (selected != 1) {
            throw new IllegalArgumentException("Select exactly one of a professional, a patient or a referral type");
        }
        LocalDate from = startDate == null ? LocalDate.now() : startDate;
        List<Appointment> appts;
        boolean includePatientNames;
        if (professionalId != null) {
            if (professionals.find(professionalId) == null) {
                throw new IllegalArgumentException("Professional not found");
            }
            appts = appointments.findByProfessional(professionalId, from);
            includePatientNames = false;
        } else if (patientId != null) {
            if (patients.find(patientId) == null) {
                throw new IllegalArgumentException("No patient found");
            }
            appts = appointments.findByPatient(patientId, from);
            includePatientNames = true;
        } else {
            appts = appointments.findByReferralType(referralType, from);
            includePatientNames = true;
        }
        if (appts.isEmpty()) {
            throw new IllegalStateException("No booked appointments to export from " + from);
        }
        return icalExporter.export(appts, includePatientNames);
    }

    // CSV

    public BatchResult importAvailability(Path file) throws IOException {
        BatchResult result = importer.importFrom(file, this);
        availabilityMapper.insertAll(schedules.getAllAvailabilities());
        return result;
    }

    public int exportAvailability(Path file) throws IOException {
        return exporter.exportTo(file, schedules);
    }

    // read access for the UI

    public List<HealthcareProfessional> getProfessionals() {
        return professionals.getAll();
    }

    public List<Patient> getPatients() {
        return patients.getAll();
    }

    public List<Appointment> getAppointments() {
        return appointments.getAll();
    }

    public List<Availability> getAllAvailabilities() {
        return schedules.getAllAvailabilities();
    }

    public List<ClinicLocation> getLocations() {
        return locations.getAll();
    }

    public List<MedicalService> getServices() {
        return services.getAll();
    }

    public List<Resource> getResources() {
        return resources.getAll();
    }

    public List<Referral> getReferrals() {
        return referrals.getAll();
    }
}
