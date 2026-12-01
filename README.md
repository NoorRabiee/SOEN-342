# SOEN 342 – Appointment Tracking System

A command-line system for clinics to manage patients, professionals' availability, appointments, referrals and resources.
It saves its data in a SQLite database and can export appointments to iCalendar (`.ics`) files.

## Team Members

| Name | Student ID | Email |
| ----| ---- |---- |
| Noor Rabie | 40319050 | no_rabie@live.concordia.ca
| Ishrak Mellah | 40317450 | i_mella@live.concordia.ca
| Yasmine Albouchi | 40312832 | y_albou@live.concordia.ca

## Requirements

- Java 17 or newer (`java -version`)
- Maven 3.8 or newer (`mvn -v`)

The libraries (iCal4j, SQLite JDBC driver) are downloaded by Maven on the first build.

## Build and run

From the project folder:

```
mvn package
java -jar target/appointment-tracking-system-3.0.jar
```

To also import availabilities from a CSV file at start-up, give its path:

```
java -jar target/appointment-tracking-system-3.0.jar data/sample_availability.csv
```

### Files the app creates

| File | What it is |
|------|------------|
| `ats.db` | The SQLite database, created in the folder you run the app from. Delete it to start with an empty system. |
| `*.ics` | iCalendar exports (menu 10), also written to the folder you run the app from. |

Both are ignored by git.

## Menu walkthrough

```
1. Import CSV  2. Export CSV  3. Make availability  4. Search availability
5. Add patient  6. Book appointment  7. Register arrival  8. Record referral
9. List appointments  10. Export appointments to iCal  0. Exit
```

| # | Option | Use case | What it does |
|---|--------|----------|--------------|
| 1 | Import CSV | Import Availability from CSV | Loads professionals and availability slots from a CSV file (format of `data/sample_availability.csv`). Slots that already exist are skipped. |
| 2 | Export CSV | Export Availability to CSV | Writes every availability slot to a CSV file. |
| 3 | Make availability | Make Availability | Pick a professional, a date range, a repetition (daily / weekly days / monthly days), start and end time and a slot duration. Shows a preview of the slots and creates them on confirmation. Nothing is created if any slot overlaps an existing one. |
| 4 | Search availability | Search Availability | Free slots of one professional, or of every professional of a specialty, in a date range. |
| 5 | Add patient | Register Patient | First and last name are required; RAMQ number and phone are optional. |
| 6 | Book appointment | Book Appointment | Find the patient, pick a free slot, a service and a clinic location. If the service needs a referral, attach an ACCEPTED one. If it needs resources (room, equipment, nurse role), allocate them. Then confirm. If any step fails, the booking is cancelled and the slot is freed. |
| 7 | Register arrival | Register Arrival | Marks a CONFIRMED appointment scheduled **today** as ARRIVED. |
| 8 | Record referral | (Book Appointment with Referral) | Records an accepted referral the clinic received for a patient, so it can be attached when booking. |
| 9 | List appointments | – | Shows every appointment with its status, referral and resources. |
| 10 | Export appointments to iCal | Export Appointments to iCal | Exports the booked appointments of a professional, a patient or a referral type (e.g. `Cardiology`, or `None`) from a start date (blank = today) to an `.ics` file. Cancelled appointments and confidential data (RAMQ, insurance, diagnosis, notes) are never exported. A professional's calendar also leaves out patient names. |

### Quick demo

1. Start with the sample CSV: `java -jar target/appointment-tracking-system-3.0.jar data/sample_availability.csv`
2. **5** – add a patient.
3. **3** – make availability for professional 1 **today**, 09:00 to 10:00, 30-minute slots.
4. **6** – book one of those slots for the patient (service 1 "General Consultation", location 1).
5. **7** – register the patient's arrival with the appointment id.
6. **10** – export professional 1's calendar and open the `.ics` file in a calendar app.
7. Exit (**0**) and start again: everything is still there.

The services, resources and clinic locations available for booking are predefined (see `seedReferenceData()` in `SystemController`).

## Project structure

```
src/main/java/ats/
├── Main.java            entry point: opens the database and starts the console
├── ui/                  Console (presentation layer)
├── controller/          SystemController (GRASP controller for the system operations), CSV import/export
├── domain/              domain classes (Patient, HealthcareProfessional, Appointment, Referral, Resource, ...)
├── catalog/             catalogs that hold and find the domain objects
├── export/              iCal export: AppointmentICalExporter, CalendarEvent,
│                        CalendarGateway (Gateway pattern) and ICal4jGateway (wraps iCal4j)
├── persistence/         SQLite: Database (connection + schema) and one Data Mapper per table
└── util/                text helpers
```

### Design patterns used

- **Controller (GRASP):** `SystemController` receives every system operation from the console.
- **Gateway:** `CalendarGateway` hides the iCal4j library from the domain. `ICal4jGateway` is the only class that uses it.
- **Data Mapper:** each mapper in `persistence/` moves one kind of object between memory and its table, so domain classes contain no SQL.
- **Single-table inheritance:** Nurse / FamilyPhysician / SpecialistPhysician share the `HealthcareProfessional` table, and Room / Equipment / HumanRole share the `Resource` table, each with a `type` column.

## Artifacts

All diagrams and documents are in [`artifacts/`](artifacts/):

- Use-case diagram, domain model, class diagram
- System sequence diagrams, system operations, operation contracts
- Interaction diagrams and the iCal export sequence diagram
- System data model
- [OCL constraints](artifacts/ocl-constraints.md)
