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

To load the sample data at start-up, give the CSV files in this order (availability first, because the
appointments and the waiting list refer to its professionals):

```
java -jar target/appointment-tracking-system-3.0.jar data/sample_availability.csv data/sample_booked_appointments.csv data/sample_waitlist.csv
```

Importing the same files again is safe: rows that are already in the database are skipped.

### Sample data (`data/`)

| File | Columns | What it loads |
|------|---------|---------------|
| `sample_availability.csv` | First Name, Last Name, Title, Specialty, Date, Start, End | Professionals and their availability slots |
| `sample_booked_appointments.csv` | Patient First Name, Patient Last Name, RAMQ, Phone, Professional First Name, Professional Last Name, Service, Location, Date, Start, End, Referred By, Referral Specialty | Booked (CONFIRMED) appointments. Patients are created if new, the slot is created if the schedule does not have it, an ACCEPTED referral is recorded when *Referral Specialty* is given, and the service's required resources are allocated. |
| `sample_waitlist.csv` | Patient First Name, Patient Last Name, RAMQ, Phone, Professional First Name, Professional Last Name, Specialty, Priority, Start Date, End Date, Referred By, Referral Specialty | Waiting list entries, for a professional **or** a specialty. Priority 1 is the most urgent; blank dates mean "any date". |

Menu 1 imports any of the three formats (it recognises the file from its header).

The two tables exactly as given in the Iteration II spec are also accepted (samples in `data/course_format/`):
- *Booked Appointments* (`Professional, Date, Start, End, Patient, Telephone, RAMQ No.`): names are split at the last space. The table has no service or location, so "General Consultation" at the first clinic location is used.
- *Waiting List* (`First Name, Last Name, Telephone, RAMQ, Insurance, Referral Type, Description`, with an optional leading row-number column): the priority is the row order, the dates are "any date", and the specialty is guessed from the Description (Cardiology, Dermatology, Orthopedics, Primary Care, otherwise Family Medicine).

### Files the app creates

| File | What it is |
|------|------------|
| `ats.db` | The SQLite database, created in the folder you run the app from. Delete it to start with an empty system. |
| `*.ics` | iCalendar exports (menu 10), also written to the folder you run the app from. |

Both are ignored by git.

## Menu walkthrough

```
[Signed in as Front Desk (administrative staff)]
1. Import CSV  2. Export CSV  3. Make availability  4. Search availability
5. Add patient  6. Book appointment  7. Register arrival  8. Record referral
9. List appointments  10. Export appointments to iCal
11. Sign in / out  12. Conduct consultation  13. Finalize appointment  14. View clinical record
15. Cancel appointment  16. Reschedule appointment  17. Join waitlist  18. Manage waitlist
19. View access log  0. Exit
```

The console starts as the administrative staff ("Front Desk"). Clinical information (consultations,
clinical records) is only for healthcare professionals: a professional signs in with menu **11**.

| # | Option | Use case | What it does |
|---|--------|----------|--------------|
| 1 | Import CSV | Import Availability from CSV | Loads a CSV file in any of the three formats above (availability, booked appointments, waiting list). Rows already in the system are skipped and reported. |
| 2 | Export CSV | Export Availability to CSV | Writes every availability slot to a CSV file. |
| 3 | Make availability | Make Availability | Pick a professional, a date range, a repetition (daily / weekly days / monthly days), start and end time and a slot duration. Shows a preview of the slots and creates them on confirmation. Nothing is created if any slot overlaps an existing one. |
| 4 | Search availability | Search Availability | Free slots of one professional, or of every professional of a specialty, in a date range. |
| 5 | Add patient | Register Patient | First and last name are required; RAMQ number and phone are optional. |
| 6 | Book appointment | Book Appointment | Find the patient, pick a free slot, a service and a clinic location. If the service needs a referral, attach an ACCEPTED one. If it needs resources (room, equipment, nurse role), allocate them. Then confirm. If any step fails, the booking is cancelled and the slot is freed. |
| 7 | Register arrival | Register Arrival | Marks a CONFIRMED appointment scheduled **today** as ARRIVED. |
| 8 | Record referral | (Book Appointment with Referral) | Records an accepted referral the clinic received for a patient, so it can be attached when booking. |
| 9 | List appointments | – | Shows every appointment with its status, referral and resources. |
| 10 | Export appointments to iCal | Export Appointments to iCal | Exports the booked appointments of a professional, a patient or a referral type (e.g. `Cardiology`, or `None`) from a start date (blank = today) to an `.ics` file. Cancelled appointments and confidential data (RAMQ, insurance, diagnosis, notes) are never exported. A professional's calendar also leaves out patient names. |
| 11 | Sign in / out | – | A healthcare professional signs in (blank = back to the administrative staff). Shown at the top of the menu. |
| 12 | Conduct consultation | Conduct Consultation (CO7, CO3, CO8, CO9) | For the signed-in professional: pick one of **their** ARRIVED appointments (`startConsultation`, the access is logged), see the patient's clinical record, then record observation, diagnosis, treatment and follow-up requirement (`recordConsultation`; a missing field gives "Incomplete clinical record"). Optionally issue referrals (`issueReferral`, a specialty such as `Cardiology` or a professional's name, created PENDING) and request the follow-up appointment (`requestFollowUp`, only if a follow-up requirement was recorded). Then `endConsultation`. A consultation left unfinished is resumed next time. |
| 13 | Finalize appointment | Finalize Appointment (CO13) | ARRIVED → COMPLETED, with free-text *additional notes* (fees, prescriptions and other details, since payments and prescriptions are not tracked). Needs an ended consultation. |
| 14 | View clinical record | viewClinicalRecord (Register Arrival alt. flow) | Staff get **"Access denied - insufficient role"**. A signed-in professional sees every consultation, referral and follow-up of the patient; the access is logged. |
| 15 | Cancel appointment | Cancel Appointment + Identify Eligible Waitlisted Patients | Cancels a REQUESTED or CONFIRMED appointment and frees its slot. Lists the waitlisted patients eligible for that slot and offers to run *Offer Appointment to Waitlisted Patient* right away. |
| – | (from 15, 16 or 18) | Offer Appointment to Waitlisted Patient (CO11) | Eligible patients by priority (`viewEligibleWaitlistedPatients`). Pick one to see their phone (`selectWaitlistEntry`), then accept (`acceptOffer`: CONFIRMED appointment with the cancelled appointment's service and location, entry removed), decline (`declineOffer`: stays on the waitlist, not offered this slot again) or remove (`removeFromWaitlist`). |
| 16 | Reschedule appointment | Reschedule Appointment | Moves a REQUESTED or CONFIRMED appointment to another free slot: the old slot is freed, the new one occupied. The professional must practise at the location and the allocated resources must be free at the new time. The freed slot can then be offered to the waitlist. |
| 17 | Join waitlist | Join Waitlist | A patient waits for a professional **or** a specialty, with a priority (1 = most urgent) and an optional date range. |
| 18 | Manage waitlist | Change Waitlist Priority, Remove Patient from Waitlist | Lists the waitlist by priority; change an entry's priority, remove an entry, or offer a free slot. |
| 19 | View access log | – | Every access to clinical information: who, which patient, when. |

### Quick demo

**Part A – booking, arrival, export**

1. Start with the sample CSV: `java -jar target/appointment-tracking-system-3.0.jar data/sample_availability.csv`
2. **5** – add a patient.
3. **3** – make availability for professional 1 **today**, 09:00 to 10:00, 30-minute slots.
4. **6** – book one of those slots for the patient (service 1 "General Consultation", location 1).
5. **7** – register the patient's arrival with the appointment id.
6. **10** – export professional 1's calendar and open the `.ics` file in a calendar app.
7. Exit (**0**) and start again: everything is still there.

**Part B – consultation, finalize, waitlist** (delete `ats.db` first to start clean)

1. Start with all the sample data:
   `java -jar target/appointment-tracking-system-3.0.jar data/sample_availability.csv data/sample_booked_appointments.csv data/sample_waitlist.csv`
2. **9** – the 7 booked appointments. **18** – the waitlist (then press Enter).
3. **15** – cancel appointment **2** (Chloe Martin, cardiology with Dr. Bouchard). Lea Fortin (priority 1) and Gabriel Ouellet are eligible.
   Answer `y`, contact entry **2** and decline (`n`), then contact entry **1** and accept (`y`): Lea is booked, with her referral and the ECG machine.
4. **3** – make availability for professional 1 (Dr. Tremblay) **today**, then **6** – book it for Olivier Lefebvre (service 1, location 1), and **7** – register his arrival.
5. **14** – view Olivier's clinical record as the staff: "Access denied - insufficient role".
6. **12** – sign in as professional **1** and conduct the consultation: leave the diagnosis blank once to see "Incomplete clinical record", then fill it in with a follow-up requirement, issue a referral to `Cardiology`, and request the follow-up.
7. **13** – finalize the appointment with additional notes. **14** – the record is now visible. **19** – the access log.
8. **16** – reschedule another appointment; the freed slot can be offered to the waitlist.
9. Exit and start again (without the CSV files): everything is still there.

The services, resources and clinic locations available for booking are predefined (see `seedReferenceData()` in `SystemController`).
They are saved in the database on the first run, together with the "Front Desk" administrative staff.

## Project structure

```
src/main/java/ats/
├── Main.java            entry point: opens the database and starts the console
├── ui/                  Console (presentation layer)
├── controller/          SystemController (GRASP controller for the system operations), CSV import/export
│                        (availability, booked appointments, waiting list)
├── domain/              domain classes (Patient, HealthcareProfessional, Appointment, Referral, Resource, ...)
├── catalog/             catalogs that hold and find the domain objects (incl. Consultation, ClinicalRecord,
│                        WaitlistEntry catalogs and the AccessLog)
├── export/              iCal export: AppointmentICalExporter, CalendarEvent,
│                        CalendarGateway (Gateway pattern) and ICal4jGateway (wraps iCal4j)
├── persistence/         SQLite: Database (connection + schema) and one Data Mapper per table
└── util/                text helpers
```

### Design patterns used

- **Controller (GRASP):** `SystemController` receives every system operation from the console.
- **Gateway:** `CalendarGateway` hides the iCal4j library from the domain. `ICal4jGateway` is the only class that uses it.
- **Data Mapper:** each mapper in `persistence/` moves one kind of object between memory and its table, so domain classes contain no SQL.
  Every create or update is saved right away; everything is loaded back at start-up in foreign-key order.
- **Single-table inheritance:** Nurse / FamilyPhysician / SpecialistPhysician share the `HealthcareProfessional` table, and Room / Equipment / HumanRole share the `Resource` table, each with a `type` column.

## Artifacts

All diagrams and documents are in [`artifacts/`](artifacts/):

- Use-case diagram, domain model, class diagram
- System sequence diagrams, system operations, operation contracts
- Interaction diagrams and the iCal export sequence diagram
- System data model
- [OCL constraints](artifacts/object-constraint-language.pdf)

## Contributions

| Member | Iteration I | Iteration II | Iteration III |
|--------|-------------|--------------|---------------|
| Noor Rabie | • GitHub repository setup<br>• System sequence diagrams | • System sequence diagrams<br>• Interaction diagrams<br>• Console proof of concept (menu + diagram operations) | • Maven setup<br>• New domain classes and catalogs<br>• Slot-based Make Availability<br>• Book Appointment and Register Arrival<br>• iCal export (Gateway pattern)<br>• SQLite persistence layer (Data Mapper)<br>• Updated SSDs and interaction diagrams<br>• iCal export sequence diagram<br>• System data model<br>• Date of birth on Register Patient<br>• Console input checks |
| Ishrak Mellah | • Domain model<br>• Use case diagram | • Updated use case diagram and domain model<br>• Core domain model<br>• Catalog and controller layers | • Updated use case diagram and domain model<br>• OCL constraints<br>• Fixes to the course-format CSV import<br>• Missing system operations and contracts<br>• README update |
| Yasmine Albouchi | • Scenarios<br>• System operations<br>• Operation contracts | • Class diagram | • Updated class diagram<br>• Updated system operations and operation contracts<br>• Consultation, Clinical Record and Waitlist domain classes and catalogs<br>• Mappers for the remaining tables<br>• Conduct Consultation, Finalize, View Clinical Record<br>• Cancel, Reschedule and Waitlist use cases with their console menus<br>• CSV import of booked appointments and waiting list<br>• README Part B walkthrough |

In Iteration I, Ishrak pushed everyone's files to the repository, so the git history shows them under her name.

## Demo Video
https://youtu.be/Of9_a6nyMN0
