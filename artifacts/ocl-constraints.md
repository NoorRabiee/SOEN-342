# OCL Constraints – Appointment Tracking System

Business rules from Iteration III that the class diagram cannot fully express.
Class, attribute and association names follow the domain model and class diagram.

**Notes on the model used:**
- An `Appointment` occupies exactly one `Availability`. Its `date`, `start` and `end` are those of that Availability (`getDate()`, `getStart()`, `getEnd()` in the code).
- Times are compared with `<` / `<=` (they are ordered `LocalTime` values).
- "Booked" means not cancelled: `status <> AppointmentStatus::CANCELLED`.
- Two intervals overlap only if one starts **strictly before** the other ends. So 9:00–9:30 and 9:30–10:00 do **not** overlap: `a.end <= b.start` is allowed.

---

## 1. Every appointment must have a start time earlier than its end time

```ocl
context Appointment
inv StartBeforeEnd:
    self.start < self.end
```

## 2. Every referral must identify a referring professional

```ocl
context Referral
inv HasReferringProfessional:
    self.referringProfessional->notEmpty()
```

## 3. Every referral must identify a requested specialty or professional

```ocl
context Referral
inv HasRequestedSpecialtyOrProfessional:
    self.requestedSpecialty->notEmpty() or self.requestedProfessional->notEmpty()
```

## 4. A booked appointment must be within the availability period of the professional's schedule

```ocl
context Appointment
inv WithinAvailability:
    self.status <> AppointmentStatus::CANCELLED implies
        self.professional.schedule.availabilities->exists(av |
            av = self.availability
            and av.date = self.date
            and av.startTime <= self.start
            and self.end <= av.endTime)
```

## 5. A professional may not be double booked

No two distinct booked appointments of the same professional may overlap.

```ocl
context HealthcareProfessional
inv NotDoubleBooked:
    self.appointments->select(a | a.status <> AppointmentStatus::CANCELLED)
        ->forAll(a1, a2 |
            (a1 <> a2 and a1.date = a2.date)
                implies (a1.end <= a2.start or a2.end <= a1.start))
```

## 6. No resources may be double booked

```ocl
context Resource
inv NotDoubleBooked:
    self.appointments->select(a | a.status <> AppointmentStatus::CANCELLED)
        ->forAll(a1, a2 |
            (a1 <> a2 and a1.date = a2.date)
                implies (a1.end <= a2.start or a2.end <= a1.start))
```

---

## Where each constraint is enforced in the code

| # | Constraint | Enforced in | Error shown |
|---|-----------|-------------|-------------|
| 1 | StartBeforeEnd | `Availability` constructor, `Schedule.addAvailability`, `TimeSlot` | "start time must be before end time" |
| 2 | HasReferringProfessional | `Referral` constructor | "a referral must identify a referring professional" |
| 3 | HasRequestedSpecialtyOrProfessional | `Referral` constructor | "a referral must identify a requested specialty or professional" |
| 4 | WithinAvailability | `Appointment` constructor (the slot must belong to the professional's `Schedule` and be free) | "Appointment must be within the professional's availability" / "Time slot unavailable" |
| 5 | Professional NotDoubleBooked | `AppointmentCatalog.hasOverlap`, called by `SystemController.requestAppointment`; `Schedule.overlaps` also stops overlapping availabilities | "Time slot unavailable" |
| 6 | Resource NotDoubleBooked | `Resource.isFreeBetween`, called by `Resource.allocate` (CO5) | "Resource unavailable" |
