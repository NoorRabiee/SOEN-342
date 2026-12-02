package ats.controller;

import ats.catalog.*;
import ats.domain.*;
import ats.export.AppointmentICalExporter;
import ats.export.ICal4jGateway;
import ats.persistence.*;
import ats.util.TextUtil;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    private final ConsultationCatalog consultations = new ConsultationCatalog();
    private final ClinicalRecordCatalog clinicalRecords = new ClinicalRecordCatalog();
    private final WaitlistEntryCatalog waitlist = new WaitlistEntryCatalog();
    private final AccessLog accessLog = new AccessLog();

    private final AvailabilityCsvImporter importer = new AvailabilityCsvImporter();
    private final AvailabilityCsvExporter exporter = new AvailabilityCsvExporter();
    private final AppointmentICalExporter icalExporter = new AppointmentICalExporter(new ICal4jGateway());
    private final BookedAppointmentCsvImporter appointmentImporter = new BookedAppointmentCsvImporter();
    private final WaitlistCsvImporter waitlistImporter = new WaitlistCsvImporter();

    // The staff member using the console (CO1: Appointment linked to the staff who made the request).
    // Loaded from the database, or created on the first run (seedReferenceData).
    private AdministrativeStaff currentStaff;

    // Who is using the console: null = the administrative staff, otherwise a signed-in professional.
    // Only a professional may access clinical information ("Access denied - insufficient role").
    private HealthcareProfessional signedInProfessional;

    // Persistence (Data Mapper pattern)
    private final Database db;
    private final MedicalSpecialtyMapper specialtyMapper;
    private final ClinicLocationMapper locationMapper;
    private final HealthcareProfessionalMapper professionalMapper;
    private final ScheduleMapper scheduleMapper;
    private final AvailabilityMapper availabilityMapper;
    private final PatientMapper patientMapper;
    private final AdministrativeStaffMapper staffMapper;
    private final ResourceMapper resourceMapper;
    private final MedicalServiceMapper serviceMapper;
    private final ClinicalRecordMapper clinicalRecordMapper;
    private final ReferralMapper referralMapper;
    private final AppointmentMapper appointmentMapper;
    private final ConsultationMapper consultationMapper;
    private final WaitlistEntryMapper waitlistMapper;
    private final AccessLogMapper accessLogMapper;

    public SystemController(Database db) {
        this.db = db;
        this.specialtyMapper = new MedicalSpecialtyMapper(db);
        this.locationMapper = new ClinicLocationMapper(db);
        this.professionalMapper = new HealthcareProfessionalMapper(db);
        this.scheduleMapper = new ScheduleMapper(db);
        this.availabilityMapper = new AvailabilityMapper(db);
        this.patientMapper = new PatientMapper(db);
        this.staffMapper = new AdministrativeStaffMapper(db);
        this.resourceMapper = new ResourceMapper(db);
        this.serviceMapper = new MedicalServiceMapper(db);
        this.clinicalRecordMapper = new ClinicalRecordMapper(db);
        this.referralMapper = new ReferralMapper(db);
        this.appointmentMapper = new AppointmentMapper(db);
        this.consultationMapper = new ConsultationMapper(db);
        this.waitlistMapper = new WaitlistEntryMapper(db);
        this.accessLogMapper = new AccessLogMapper(db);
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
        Map<Integer, Patient> patientsById = new HashMap<>();
        for (Patient p : patientMapper.findAll()) {
            patients.add(p);
            patientsById.put(p.getId(), p);
        }

        // ===== Part B (B5) =====
        Map<Integer, AdministrativeStaff> staffById = new HashMap<>();
        for (AdministrativeStaff s : staffMapper.findAll()) {
            staffById.put(s.getId(), s);
            if (currentStaff == null) {
                currentStaff = s;
            }
        }
        Map<Integer, Resource> resourcesById = new HashMap<>();
        for (Resource r : resourceMapper.findAll()) {
            resources.add(r);
            resourcesById.put(r.getId(), r);
        }
        Map<Integer, MedicalService> servicesById = new HashMap<>();
        for (MedicalService s : serviceMapper.findAll(resourcesById)) {
            services.add(s);
            servicesById.put(s.getId(), s);
        }
        Map<Integer, ClinicalRecord> recordsById = new HashMap<>();
        for (ClinicalRecord r : clinicalRecordMapper.findAll(patientsById)) {
            clinicalRecords.add(r);
            recordsById.put(r.getId(), r);
        }
        Map<Integer, Referral> referralsById = new HashMap<>();
        for (Referral r : referralMapper.findAll(patientsById, professionalsById, specialtiesById)) {
            referrals.add(r);
            referralsById.put(r.getId(), r);
        }
        Map<Integer, Availability> availabilitiesById = new HashMap<>();
        for (Availability a : schedules.getAllAvailabilities()) {
            availabilitiesById.put(a.getId(), a);
        }
        Map<Integer, Appointment> appointmentsById = new HashMap<>();
        for (Appointment a : appointmentMapper.findBooked(patientsById, availabilitiesById, servicesById,
                locationsById, staffById, referralsById, resourcesById)) {
            appointments.add(a);
            appointmentsById.put(a.getId(), a);
        }
        Map<Integer, Consultation> consultationsById = new HashMap<>();
        for (Consultation c : consultationMapper.findAll(appointmentsById, professionalsById, recordsById)) {
            consultations.add(c);
            consultationsById.put(c.getId(), c);
        }
        for (Map.Entry<Integer, Integer> link : referralMapper.findConsultationIds().entrySet()) {
            consultationsById.get(link.getValue()).restoreReferral(referralsById.get(link.getKey()));
        }
        for (Appointment followUp : appointmentMapper.findFollowUps(patientsById, consultationsById)) {
            appointments.add(followUp);
        }
        for (WaitlistEntry e : waitlistMapper.findAll(patientsById, professionalsById, specialtiesById)) {
            waitlist.add(e);
        }
        for (AccessLogEntry e : accessLogMapper.findAll(professionalsById, patientsById)) {
            accessLog.add(e);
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

        if (currentStaff == null) { // first run: no staff saved yet
            AdministrativeStaff frontDesk = new AdministrativeStaff("Front Desk");
            staffMapper.insert(frontDesk);
            currentStaff = frontDesk;
        }

        if (resources.getAll().isEmpty() && services.getAll().isEmpty()) { // first run: seed and save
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

            db.inTransaction(() -> {
                for (Resource r : resources.getAll()) {
                    resourceMapper.insert(r);
                }
                for (MedicalService s : services.getAll()) {
                    serviceMapper.insert(s);
                }
            });
        }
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
        appointmentMapper.insert(currentBooking);
        return currentBooking;
    }

    /** CO4 (<<extend>> Book Appointment with Referral). */
    public Referral attachReferral(int referralId) {
        Referral r = referrals.find(referralId);
        Appointment a = requireCurrentBooking();
        a.attachReferral(r);
        appointmentMapper.update(a);
        return r;
    }

    /** CO5 (<<extend>> Allocate Resources), called once per resource. */
    public Resource allocateResource(int resourceId) {
        Resource r = resources.find(resourceId);
        Appointment a = requireCurrentBooking();
        a.allocateResource(r);
        appointmentMapper.update(a);
        return r;
    }

    /** CO6: REQUESTED -> CONFIRMED, ends the current booking. */
    public Appointment confirmAppointment() {
        Appointment a = requireCurrentBooking();
        a.confirm();
        appointmentMapper.update(a);
        currentBooking = null;
        return a;
    }

    /** Abandons the booking in progress so its time slot is freed again. */
    public void cancelCurrentBooking() {
        if (currentBooking != null) {
            currentBooking.cancel();
            appointmentMapper.update(currentBooking);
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
        referrals.add(r);
        db.inTransaction(() -> {
            if (specialty != null) {
                specialtyMapper.insert(specialty);
            }
            referralMapper.insert(r);
        });
        return r;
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
        appointmentMapper.update(appt);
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

    // ===================================================================
    // Who is using the console (clinical information is for professionals only)
    // ===================================================================

    /** A healthcare professional signs in; they can then access clinical information. */
    public HealthcareProfessional signInProfessional(int professionalId) {
        HealthcareProfessional hp = professionals.find(professionalId);
        if (hp == null) {
            throw new IllegalArgumentException("Professional not found");
        }
        if (currentConsultation != null && currentConsultation.getProfessional() != hp) {
            throw new IllegalStateException("End the consultation in progress first");
        }
        signedInProfessional = hp;
        return hp;
    }

    /** Back to the administrative staff (the default user). */
    public void signOut() {
        if (currentConsultation != null) {
            throw new IllegalStateException("End the consultation in progress first");
        }
        signedInProfessional = null;
    }

    public HealthcareProfessional getSignedInProfessional() {
        return signedInProfessional;
    }

    public String getCurrentUserLabel() {
        return signedInProfessional != null
                ? signedInProfessional.getDisplayName() + " (healthcare professional)"
                : currentStaff.getName() + " (administrative staff)";
    }

    private HealthcareProfessional requireProfessional() {
        if (signedInProfessional == null) {
            throw new IllegalStateException("Access denied - insufficient role");
        }
        return signedInProfessional;
    }

    // ===================================================================
    // Register Arrival (alternative flow): viewClinicalRecord(patientId)
    // ===================================================================

    /**
     * Staff get "Access denied - insufficient role". A professional gets the
     * patient's clinical record, and the access is logged.
     */
    public ClinicalRecord viewClinicalRecord(int patientId) {
        HealthcareProfessional hp = requireProfessional();
        Patient patient = patients.find(patientId);
        if (patient == null) {
            throw new IllegalArgumentException("No patient found");
        }
        logAccess(hp, patient);
        ClinicalRecord record = clinicalRecords.findByPatient(patient);
        if (record == null) {
            throw new IllegalStateException("No clinical record yet for " + patient.getFullName());
        }
        return record;
    }

    private void logAccess(HealthcareProfessional hp, Patient patient) {
        accessLogMapper.insert(accessLog.log(hp, patient));
    }

    public List<AccessLogEntry> getAccessLog() {
        return accessLog.getEntries();
    }

    // ===================================================================
    // Conduct Consultation: CO7, CO3, CO8, CO9, endConsultation
    // ===================================================================

    private Consultation currentConsultation;

    /**
     * CO7 startConsultation: the appointment must be ARRIVED and belong to the
     * signed-in professional. Creates the Consultation and logs the access to
     * the patient's clinical information. A consultation left in progress
     * (e.g. the app was closed) is resumed.
     */
    public Consultation startConsultation(int appointmentId) {
        HealthcareProfessional hp = requireProfessional();
        if (currentConsultation != null) {
            throw new IllegalStateException("End the consultation in progress first");
        }
        Appointment appt = appointments.getAppointment(appointmentId);
        if (appt == null) {
            throw new IllegalArgumentException("Appointment not found");
        }
        if (appt.getProfessional() != hp) {
            throw new IllegalStateException("Access denied - this appointment is with " + appt.getProfessional());
        }
        Consultation c = appt.getConsultation();
        if (c != null && c.isInProgress()) {
            currentConsultation = c; // resume
        } else {
            c = consultations.add(appt.startConsultation(hp));
            currentConsultation = c;
            consultationMapper.insert(c);
        }
        logAccess(hp, appt.getPatient());
        return c;
    }

    /** The patient's clinical record shown when a consultation starts (null if none yet). */
    public ClinicalRecord getClinicalRecordOf(Patient patient) {
        requireProfessional();
        return clinicalRecords.findByPatient(patient);
    }

    /**
     * CO3 recordConsultation: "Incomplete clinical record" when observation,
     * diagnosis or treatment is missing. Creates the patient's ClinicalRecord
     * the first time.
     */
    public ClinicalRecord recordConsultation(String observation, String diagnosis, String treatmentRec,
            String followUpReq) {
        Consultation c = requireConsultation();
        ClinicalRecord existing = clinicalRecords.findByPatient(c.getPatient());
        ClinicalRecord record = existing != null ? existing : new ClinicalRecord(c.getPatient());
        c.record(record, observation, diagnosis, treatmentRec, followUpReq); // validates first
        if (existing == null) {
            clinicalRecords.add(record);
        }
        db.inTransaction(() -> {
            if (existing == null) {
                clinicalRecordMapper.insert(record);
            }
            consultationMapper.update(c);
        });
        return record;
    }

    /**
     * CO8 issueReferral: reqSpecialtyOrProfessional is a professional's name
     * (e.g. "Marc Bouchard") or a specialty (e.g. "Cardiology"). The referral
     * is PENDING until the receiving clinic accepts it.
     */
    public Referral issueReferral(String reqSpecialtyOrProfessional, String reason, String priority) {
        Consultation c = requireConsultation();
        if (TextUtil.isBlank(reqSpecialtyOrProfessional)) {
            throw new IllegalArgumentException("A requested specialty or professional is required");
        }
        HealthcareProfessional requestedProfessional = findProfessionalByName(reqSpecialtyOrProfessional);
        MedicalSpecialty specialty = requestedProfessional != null ? null
                : specialties.getOrCreate(reqSpecialtyOrProfessional);
        Referral r = referrals.add(c.issueReferral(specialty, requestedProfessional, reason, priority));
        db.inTransaction(() -> {
            if (specialty != null) {
                specialtyMapper.insert(specialty);
            }
            referralMapper.insert(r);
        });
        return r;
    }

    /** CO9 requestFollowUp: a REQUESTED follow-up appointment linked to the consultation. */
    public Appointment requestFollowUp(LocalDateTime dateTime, String reason) {
        Consultation c = requireConsultation();
        Appointment followUp = appointments.add(c.requestFollowUp(dateTime, reason));
        appointmentMapper.insert(followUp);
        return followUp;
    }

    /** endConsultation: returns the consultation summary. */
    public Consultation endConsultation() {
        Consultation c = requireConsultation();
        c.end();
        consultationMapper.update(c);
        currentConsultation = null;
        return c;
    }

    public Consultation getCurrentConsultation() {
        return currentConsultation;
    }

    private Consultation requireConsultation() {
        requireProfessional();
        if (currentConsultation == null) {
            throw new IllegalStateException("No consultation in progress (call startConsultation first)");
        }
        return currentConsultation;
    }

    private HealthcareProfessional findProfessionalByName(String name) {
        List<HealthcareProfessional> found = professionals.search(name, null);
        return found.size() == 1 ? found.get(0) : null;
    }

    // ===================================================================
    // Finalize Appointment (CO13)
    // ===================================================================

    /** CO13: ARRIVED -> COMPLETED with the "additional notes" free text; a Consultation must exist. */
    public Appointment finalizeAppointment(int appointmentId, String additionalNotes) {
        Appointment appt = appointments.getAppointment(appointmentId);
        if (appt == null) {
            throw new IllegalArgumentException("Appointment not found");
        }
        appt.complete(additionalNotes);
        appointmentMapper.update(appt);
        return appt;
    }

    // ===================================================================
    // Cancel Appointment + Identify Eligible Waitlisted Patients
    // ===================================================================

    /**
     * Cancels a REQUESTED or CONFIRMED appointment; its Availability is freed.
     * Returns the waitlisted patients eligible for the freed slot (by priority).
     */
    public List<WaitlistEntry> cancelAppointment(int appointmentId) {
        Appointment appt = appointments.getAppointment(appointmentId);
        if (appt == null) {
            throw new IllegalArgumentException("Appointment not found");
        }
        if (appt == currentBooking) {
            currentBooking = null;
        }
        appt.cancel();
        appointmentMapper.update(appt);
        return appt.getAvailability() == null ? new ArrayList<>() : waitlist.findEligible(appt.getAvailability());
    }

    // ===================================================================
    // Reschedule Appointment
    // ===================================================================

    /**
     * Moves the appointment to another free slot: the old slot is freed and the
     * new one occupied. Returns the waitlisted patients eligible for the freed slot.
     */
    public List<WaitlistEntry> rescheduleAppointment(int appointmentId, int newAvailabilityId) {
        Appointment appt = appointments.getAppointment(appointmentId);
        if (appt == null) {
            throw new IllegalArgumentException("Appointment not found");
        }
        Availability newSlot = schedules.findAvailability(newAvailabilityId);
        if (newSlot == null) {
            throw new IllegalArgumentException("Time slot unavailable");
        }
        // OCL: a professional may not be double booked
        if (appointments.hasOverlap(newSlot.getProfessional(), newSlot.getDate(), newSlot.getStart(),
                newSlot.getEnd(), appt)) {
            throw new IllegalStateException("Time slot unavailable");
        }
        Availability freed = appt.reschedule(newSlot);
        appointmentMapper.update(appt);
        return waitlist.findEligible(freed);
    }

    // ===================================================================
    // Waitlist: Join Waitlist, Change Waitlist Priority, Remove from Waitlist
    // ===================================================================

    /**
     * Join Waitlist (<<extend>> of Book Appointment): the patient waits for a
     * professional OR a specialty, optionally within [startDate, endDate].
     * Priority 1 is the most urgent.
     */
    public WaitlistEntry joinWaitlist(int patientId, Integer professionalId, String specialtyName, int priority,
            LocalDate startDate, LocalDate endDate) {
        Patient patient = patients.find(patientId);
        if (patient == null) {
            throw new IllegalArgumentException("No patient found");
        }
        HealthcareProfessional hp = null;
        if (professionalId != null) {
            hp = professionals.find(professionalId);
            if (hp == null) {
                throw new IllegalArgumentException("Professional or specialty not found");
            }
        }
        MedicalSpecialty specialty = null;
        if (hp == null && !TextUtil.isBlank(specialtyName)) {
            specialty = findSpecialty(specialtyName);
            if (specialty == null) {
                throw new IllegalArgumentException("Professional or specialty not found");
            }
        }
        WaitlistEntry entry = waitlist.add(new WaitlistEntry(patient, hp, specialty, priority, startDate, endDate));
        waitlistMapper.insert(entry);
        return entry;
    }

    /** Change Waitlist Priority. */
    public WaitlistEntry changeWaitlistPriority(int entryId, int newPriority) {
        WaitlistEntry entry = requireEntry(entryId);
        entry.changePriority(newPriority);
        waitlistMapper.updatePriority(entry);
        return entry;
    }

    /** removeFromWaitlist (<<extend>> Remove Patient from Waitlist). */
    public void removeFromWaitlist(int entryId) {
        WaitlistEntry entry = requireEntry(entryId);
        waitlist.remove(entry);
        waitlistMapper.delete(entry);
        if (selectedEntry == entry) {
            selectedEntry = null;
        }
    }

    public List<WaitlistEntry> getWaitlist() {
        return waitlist.getAll();
    }

    private WaitlistEntry requireEntry(int entryId) {
        WaitlistEntry entry = waitlist.find(entryId);
        if (entry == null) {
            throw new IllegalArgumentException("Waitlist entry not found");
        }
        return entry;
    }

    private MedicalSpecialty findSpecialty(String name) {
        for (MedicalSpecialty s : specialties.getAll()) {
            if (TextUtil.normalize(s.getName()).equals(TextUtil.normalize(name))) {
                return s;
            }
        }
        for (MedicalSpecialty s : specialties.getAll()) {
            if (TextUtil.normalize(s.getName()).contains(TextUtil.normalize(name))) {
                return s;
            }
        }
        return null;
    }

    // ===================================================================
    // Offer Appointment to Waitlisted Patient
    // ===================================================================

    private Availability offeredAvailability;
    private WaitlistEntry selectedEntry;
    private final Set<WaitlistEntry> declined = new HashSet<>(); // declined the current offer

    /** Eligible waitlisted patients for a free slot, by priority ("No eligible waitlisted patients"). */
    public List<WaitlistEntry> viewEligibleWaitlistedPatients(int availabilityId) {
        Availability av = schedules.findAvailability(availabilityId);
        if (av == null || av.isBooked()) {
            throw new IllegalStateException("Time slot unavailable");
        }
        if (av != offeredAvailability) {
            offeredAvailability = av;
            declined.clear();
        }
        selectedEntry = null;
        List<WaitlistEntry> eligible = eligibleForOffer();
        if (eligible.isEmpty()) {
            throw new IllegalStateException("No eligible waitlisted patients");
        }
        return eligible;
    }

    /** selectWaitlistEntry: returns the patient so the staff can contact them. */
    public Patient selectWaitlistEntry(int entryId) {
        selectedEntry = requireOfferedEntry(entryId);
        return selectedEntry.getPatient();
    }

    /**
     * CO11 acceptOffer: creates a CONFIRMED appointment for the waitlisted
     * patient in the offered slot and removes the entry from the waitlist.
     * The service and location are those of the cancelled appointment that held
     * the slot; required resources are allocated and, if the service requires
     * one, the patient's ACCEPTED referral is attached.
     */
    public Appointment acceptOffer(int entryId) {
        WaitlistEntry entry = requireOfferedEntry(entryId);
        Availability av = offeredAvailability;
        HealthcareProfessional hp = av.getProfessional();
        if (appointments.hasOverlap(hp, av.getDate(), av.getStart(), av.getEnd())) {
            throw new IllegalStateException("Time slot unavailable");
        }
        Appointment previous = appointments.findLastCancelled(av);
        MedicalService service = previous != null ? previous.getService() : defaultService();
        ClinicLocation location = previous != null && hp.practisesAt(previous.getLocation())
                ? previous.getLocation()
                : hp.getLocations().iterator().next();

        Appointment appt = new Appointment(entry.getPatient(), av, service, location, currentStaff);
        try {
            if (service.requiresReferral()) {
                appt.attachReferral(findAcceptedReferral(entry.getPatient(), hp));
            }
            for (Resource r : service.getRequiredResources()) {
                appt.allocateResource(r);
            }
            appt.confirm();
        } catch (RuntimeException e) {
            appt.cancel(); // frees the slot again; nothing was saved
            throw e;
        }
        appointments.add(appt);
        waitlist.remove(entry);
        db.inTransaction(() -> {
            appointmentMapper.insert(appt);
            waitlistMapper.delete(entry);
        });
        offeredAvailability = null;
        selectedEntry = null;
        declined.clear();
        return appt;
    }

    /** declineOffer: the patient stays on the waitlist but is not offered this slot again. */
    public void declineOffer(int entryId) {
        WaitlistEntry entry = requireOfferedEntry(entryId);
        declined.add(entry);
        if (selectedEntry == entry) {
            selectedEntry = null;
        }
    }

    public Availability getOfferedAvailability() {
        return offeredAvailability;
    }

    private List<WaitlistEntry> eligibleForOffer() {
        List<WaitlistEntry> eligible = waitlist.findEligible(offeredAvailability);
        eligible.removeAll(declined);
        return eligible;
    }

    private WaitlistEntry requireOfferedEntry(int entryId) {
        if (offeredAvailability == null) {
            throw new IllegalStateException("View the eligible waitlisted patients for a slot first");
        }
        WaitlistEntry entry = waitlist.find(entryId);
        if (entry == null || !eligibleForOffer().contains(entry)) {
            throw new IllegalArgumentException("Waitlist entry #" + entryId + " is not eligible for this slot");
        }
        return entry;
    }

    // An ACCEPTED referral of the patient to this professional or to one of their specialties
    private Referral findAcceptedReferral(Patient patient, HealthcareProfessional hp) {
        for (Referral r : referrals.findByPatient(patient)) {
            if (!r.isAccepted()) {
                continue;
            }
            if (r.getRequestedProfessional() == hp
                    || (r.getRequestedSpecialty() != null && hp.hasSpecialtyLike(r.getRequestedSpecialty().getName()))) {
                return r;
            }
        }
        throw new IllegalStateException("Valid referral required for this service");
    }

    private MedicalService defaultService() {
        for (MedicalService s : services.getAll()) {
            if (!s.requiresReferral() && s.getRequiredResources().isEmpty()) {
                return s;
            }
        }
        return services.getAll().get(0);
    }

    // ===================================================================
    // Seed data (B6): booked appointments and waitlist CSV imports
    // ===================================================================

    /** Finds the patient by RAMQ number, or by name (and phone), or registers a new one. */
    public Patient findOrRegisterPatient(String first, String last, String insuranceNum, String phone) {
        if (!TextUtil.isBlank(insuranceNum)) {
            List<Patient> byRamq = patients.search(insuranceNum, null, null, null);
            if (!byRamq.isEmpty()) {
                return byRamq.get(0);
            }
        }
        for (Patient p : patients.getAll()) {
            boolean sameName = TextUtil.normalize(p.getFirstName()).equals(TextUtil.normalize(first))
                    && TextUtil.normalize(p.getLastName()).equals(TextUtil.normalize(last));
            boolean samePhone = TextUtil.isBlank(phone) || p.getPhoneNum() == null
                    || TextUtil.digitsOnly(p.getPhoneNum()).equals(TextUtil.digitsOnly(phone));
            if (sameName && samePhone && (TextUtil.isBlank(insuranceNum) || p.getInsuranceNum() == null)) {
                return p;
            }
        }
        return registerPatient(first, last, insuranceNum, null, phone);
    }

    public HealthcareProfessional findProfessional(String first, String last) {
        HealthcareProfessional hp = professionals.findByFullName(first, last);
        if (hp == null) {
            throw new IllegalArgumentException("Professional not found: " + first + " " + last
                    + " (import the availability CSV first)");
        }
        return hp;
    }

    /**
     * Books one appointment from the "Booked Appointments" CSV through the same
     * operations as the console (CO1, CO4, CO5, CO6). The slot is created if the
     * professional's schedule does not have it yet. A row whose slot is already
     * booked is skipped, so importing the same file twice adds nothing.
     */
    public Appointment bookFromCsv(Patient patient, HealthcareProfessional hp, String serviceName,
            String locationName, LocalDate date, LocalTime start, LocalTime end, String referredBy,
            String referralSpecialty) {
        MedicalService service = findByName(services.getAll(), serviceName, MedicalService::getName, "Medical service");
        ClinicLocation location = findByName(locations.getAll(), locationName, ClinicLocation::getName,
                "Clinic location");
        Availability slot = null;
        for (Availability a : hp.getSchedule().getAvailabilities()) {
            if (a.getDate().equals(date) && a.getStart().equals(start) && a.getEnd().equals(end)) {
                slot = a;
            }
        }
        if (slot == null) {
            slot = hp.getSchedule().addAvailability(date, start, end); // fails if it overlaps another slot
            availabilityMapper.insert(slot);
        }
        if (slot.isBooked()) {
            throw new IllegalStateException("Time slot unavailable (already booked)");
        }
        Appointment appt = requestAppointment(patient.getId(), slot.getId(), service.getId(), location.getId());
        try {
            if (!TextUtil.isBlank(referralSpecialty)) {
                HealthcareProfessional referring = findProfessionalByName(referredBy);
                if (referring == null) {
                    throw new IllegalArgumentException("Referring professional not found: " + referredBy);
                }
                attachReferral(recordReferral(patient.getId(), referring.getId(), referralSpecialty,
                        "Imported referral", "ROUTINE").getId());
            }
            for (Resource r : service.getRequiredResources()) {
                allocateResource(r.getId());
            }
            return confirmAppointment();
        } catch (RuntimeException e) {
            cancelCurrentBooking();
            throw e;
        }
    }

    /** One row of the "Waiting List" CSV; an optional referral is recorded with it. */
    public WaitlistEntry waitlistFromCsv(Patient patient, HealthcareProfessional hp, String specialtyName,
            int priority, LocalDate startDate, LocalDate endDate, String referredBy, String referralSpecialty) {
        WaitlistEntry entry = joinWaitlist(patient.getId(), hp == null ? null : hp.getId(), specialtyName,
                priority, startDate, endDate);
        if (!TextUtil.isBlank(referralSpecialty)) {
            HealthcareProfessional referring = findProfessionalByName(referredBy);
            if (referring == null) {
                throw new IllegalArgumentException("Referring professional not found: " + referredBy);
            }
            recordReferral(patient.getId(), referring.getId(), referralSpecialty, "Imported referral", "ROUTINE");
        }
        return entry;
    }

    private static <T> T findByName(List<T> items, String name, java.util.function.Function<T, String> getName,
            String what) {
        for (T item : items) {
            if (TextUtil.normalize(getName.apply(item)).equals(TextUtil.normalize(name))) {
                return item;
            }
        }
        throw new IllegalArgumentException(what + " not found: " + name);
    }

    /**
     * Imports any of the sample CSV formats, told apart by their header (the two course-format tables
 * are recognised too, see BookedAppointmentCsvImporter / WaitlistCsvImporter.importSpecFormat):
     * availability (First Name, ..., Date, Start, End), booked appointments
     * (has a "Service" column) or waiting list (has a "Priority" column).
     */
    public BatchResult importCsv(Path file) throws IOException {
        String header;
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            header = reader.readLine();
        }
        String h = header == null ? "" : header.toLowerCase();
        if (h.contains("service")) {
            return appointmentImporter.importFrom(file, this);
        }
        if (h.contains("priority")) {
            return waitlistImporter.importFrom(file, this);
        }
        // the two tables exactly as in the course sample (no Service / Priority column)
        if (h.contains("ramq no") || (h.contains("professional") && h.contains("patient"))) {
            return appointmentImporter.importSpecFormat(file, this);
        }
        if (h.contains("referral type") && h.contains("description")) {
            return waitlistImporter.importSpecFormat(file, this);
        }
        return importAvailability(file);
    }

    /** Used by the course-format booked-appointment CSV, which has no service or location column. */
    public String defaultServiceName() {
        return "General Consultation";
    }

    public String defaultLocationName() {
        return locations.getAll().get(0).getName();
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

    public List<Appointment> getAppointmentsByStatus(AppointmentStatus status) {
        return appointments.findByStatus(status);
    }

    public Appointment getAppointment(int appointmentId) {
        return appointments.getAppointment(appointmentId);
    }
}
