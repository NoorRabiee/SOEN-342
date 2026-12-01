# Iteration III – Coding Task Split

Due: **Wednesday, December 2nd, 2026, 23:59**. Tag the final commit with `git tag iteration-iii`.

**How the split works:** Part A is done **first and completely**, without waiting on anyone.
Part B starts after Part A is pushed, and builds on top of it. Nothing in Part A depends on Part B.

**What already exists (Iteration II PoC):** Patient, HealthcareProfessional (+ Nurse / FamilyPhysician / SpecialistPhysician),
MedicalSpecialty, Schedule, Availability, RecurrenceRule, Appointment, the 5 catalogs, SystemController, Console,
CSV import/export of availability, and simple versions of searchPatient, searchAvailability, Make Availability,
requestAppointment / confirmAppointment and registerArrival.

**Difficulty points:** 1 = small (a few hours), 2 = medium, 3 = large. Part A has **17 points** and Part B has **15** (Noor also took the README).

---

## Part A: Noor (+ Claude). Do this first.

| # | Task | What to code | Contracts / diagrams it follows | Pts |
|---|------|--------------|---------------------------------|-----|
| A0 | Project setup | Add `pom.xml` (Maven) with `ical4j` and `sqlite-jdbc` dependencies. Rename packages from `main.java.ats.*` to `ats.*` so Maven compiles. Rename `main.java` → `Main.java`. | – | 2 |
| A1 | Domain classes batch 1 | `ClinicLocation`, `MedicalService`, abstract `Resource` + `Room`, `Equipment`, `HumanRole`, `AdministrativeStaff`, `TimeSlot`, `Referral` + `ReferralStatus` enum (PENDING / ACCEPTED / REJECTED). Catalogs: `ClinicLocationCatalog`, `MedicalServiceCatalog`, `ResourceCatalog`, `ReferralCatalog`. Link HealthcareProfessional ↔ ClinicLocation ("practises at"). | Class diagram | 2 |
| A2 | Book Appointment (full version) | `requestAppointment(patientId, availabilityId, serviceId, locationId)` with checks (slot free, professional practises at location), `attachReferral(referralId)` (must be ACCEPTED), `allocateResource(resourceId)` (reject if the resource is double-booked), `confirmAppointment()`. Console menu + error messages from the failure SSD. | CO1, CO4, CO5, CO6, Book Appointment SSDs | 3 |
| A3 | Register Arrival | `registerArrival(appointmentId)` checks status CONFIRMED **and** date = today, otherwise "No valid appointment for today". Console menu. | CO2, Register Arrival interaction diagram | 1 |
| A4 | Export Appointments to iCal | `CalendarEvent`, `«interface» CalendarGateway`, `ICal4jGateway` (Gateway pattern), `AppointmentICalExporter`. `AppointmentCatalog.findByProfessional / findByPatient / findByReferralType`. Exclude CANCELLED appointments and ones before startDate. Leave out RAMQ, insurance, diagnosis and notes. Hide patient names for a professional's export. Console writes the `.ics` file. | CO14, export sequence diagram | 3 |
| A5 | Persistence part 1: infrastructure | `Database` class (SQLite connection, creates **all** tables from the Data Model on first run). Data Mapper pattern: base `Mapper` + mappers for `Patient`, `HealthcareProfessional` (single-table inheritance on `type`, + `Professional_Specialties`, `Professional_Locations`), `MedicalSpecialty`, `ClinicLocation`, `Schedule`, `Availability`. Load everything at startup. | System Data Model | 3 |
| A6 | OCL constraints | Write `artifacts/ocl-constraints.md` with the 6 OCL rules: start < end; a referral has a referring professional; a referral has a requested specialty or professional; an appointment is inside its availability; a professional is not double-booked; a resource is not double-booked (9:00–9:30 and 9:30–10:00 do **not** overlap). Add a check in the code for each rule. | p03 "Formal Specifications" | 2 |
| A7 | README | How to build/run (`mvn package`, `java -jar`), a walkthrough of the menus, and where the `.db` and `.ics` files go. Part B adds its own menus to the walkthrough at the end. | – | 1 |
| | | | **Total** | **17** |

## Part B: Teammate. Starts after Part A is pushed.

| # | Task | What to code | Contracts / diagrams it follows | Pts |
|---|------|--------------|---------------------------------|-----|
| B1 | Domain classes batch 2 | `Consultation`, `ClinicalRecord`, `WaitlistEntry`, `AccessLog`. Catalogs: `ConsultationCatalog`, `ClinicalRecordCatalog`, `WaitlistEntryCatalog`. | Class diagram | 2 |
| B2 | Conduct Consultation | `startConsultation(appointmentId)` (status must be ARRIVED, writes an `AccessLog`), `recordConsultation(...)` (creates a `ClinicalRecord`, rejects missing fields), `issueReferral(...)` (uses A1's `Referral`), `requestFollowUp(dateTime, reason)`, `endConsultation()`. Console menu. | CO3, CO7, CO8, CO9, Conduct Consultation SSDs | 3 |
| B3 | Waitlist use cases | Join Waitlist (by professional / specialty / date range), Cancel Appointment (frees the Availability) + Identify Eligible Waitlisted Patients, `viewEligibleWaitlistedPatients`, `selectWaitlistEntry`, `acceptOffer`, `declineOffer`, `removeFromWaitlist`, Change Waitlist Priority. Console menus. | CO11, Offer Appointment SSDs | 3 |
| B4 | Finalize, Clinical Record access, Reschedule | `finalizeAppointment(appointmentId, additionalNotes)` → COMPLETED (needs a Consultation). `viewClinicalRecord(patientId)`, which returns "Access denied – insufficient role" for staff. Reschedule Appointment (old slot freed, new slot occupied). Console menus. | CO13, Register Arrival failure SSD | 2 |
| B5 | Persistence part 2: mappers | Using A5's base `Mapper` and `Database`: mappers for `Appointment` (+ `Appointment_Resources`), `Referral`, `Resource` (single-table on `type`), `MedicalService` (+ `Service_Resources`), `AdministrativeStaff`, `Consultation`, `ClinicalRecord`, `WaitlistEntry`, `AccessLog`. Save on every create/update. | System Data Model | 3 |
| B6 | Seed data | CSV import for the "Booked Appointments" and "Waiting List" sample tables from p02, plus seed clinic locations, services and resources so the demo has data. Add sample CSV files to `data/`. | p02 sample CSVs | 2 |
| B7 | Final tag | Add the Part B menus to the README walkthrough, then the final `git tag iteration-iii`. | – | 0 |
| | | | **Total** | **15** |

---

## Notes

**Already in place for Part B (from Part A):**
- `Appointment.complete(notes)` does ARRIVED → COMPLETED and stores `additionalNotes` (B4 only needs to check that a Consultation exists, then call it).
- `Appointment.cancel()` sets CANCELLED and frees the Availability (B3 Cancel Appointment can call it).
- `Referral` is created PENDING with `accept()` / `reject()`. Menu 8 "Record referral" creates an ACCEPTED referral received by the clinic; B2's `issueReferral` creates PENDING ones.
- `SystemController` seeds the clinic locations, services and resources in `seedReferenceData()`. CSV-imported professionals practise at location 1.

**Persistence (for B5), in `ats.persistence`:**
- `Database` already creates **all** tables (see `SCHEMA`). Don't create tables in your mappers.
- New mappers extend `Mapper<T>`: implement `insert(T)` and use the `execute(sql, params...)` / `query(sql, rowReader, params...)` helpers. `PatientMapper` is the simplest example to copy.
- Ids must survive a restart: give the class a non-final `id` and a `restoreId(int)` method (copy it from `Patient`), and call it when loading.
- Loading happens in `SystemController.loadFromDatabase()`, in foreign-key order. Add your mappers at the end (after patients).
- Saving: call the mapper right after the change in `SystemController` (see `registerPatient`). Wrap several inserts in `db.inTransaction(() -> { ... })`.
- Services, resources and the "Front Desk" staff are still re-created in memory on every start (see the TODO in `seedReferenceData()`). Save them, and only seed when their tables are empty.
- Loading an `Appointment` needs a way to rebuild it without the booking checks (it may be CANCELLED or COMPLETED). For example, add a second constructor that takes the status and only re-occupies the Availability when the appointment is not cancelled.

- Part A leaves Part B a working base: everything compiles, the database exists with all tables, and `Referral` and `Resource` are ready to use.
- If a method name or class ends up different from the class diagram / interaction diagrams, update the diagram too
  (the spec says diagrams must match the final code).
