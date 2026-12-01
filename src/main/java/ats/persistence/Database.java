package ats.persistence;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * The SQLite database. Opens (or creates) the database file and creates every
 * table of the System Data Model on first run.
 */
public class Database implements AutoCloseable {
    private final Connection connection;

    /** @param path the database file, e.g. "ats.db"; ":memory:" for a throw-away database */
    public Database(String path) {
        try {
            connection = DriverManager.getConnection("jdbc:sqlite:" + path);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
            createSchema();
        } catch (SQLException e) {
            throw new PersistenceException("cannot open database " + path, e);
        }
    }

    public Connection getConnection() {
        return connection;
    }

    /**
     * Runs the work as one transaction: everything is saved, or nothing is.
     * A call inside another transaction just joins it.
     */
    public void inTransaction(Runnable work) {
        try {
            if (!connection.getAutoCommit()) {
                work.run(); // already inside a transaction
                return;
            }
            connection.setAutoCommit(false);
            try {
                work.run();
                connection.commit();
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new PersistenceException("transaction failed", e);
        }
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new PersistenceException("cannot close database", e);
        }
    }

    // ===== Schema: one table per class of the System Data Model =====
    // Single-table inheritance: HealthcareProfessional.type and Resource.type.
    // Join tables have a composite primary key made of their two foreign keys.
    private static final String[] SCHEMA = {
        "CREATE TABLE IF NOT EXISTS MedicalSpecialty ("
            + " id INTEGER PRIMARY KEY,"
            + " name TEXT NOT NULL)",

        "CREATE TABLE IF NOT EXISTS ClinicLocation ("
            + " id INTEGER PRIMARY KEY,"
            + " name TEXT NOT NULL,"
            + " address TEXT)",

        "CREATE TABLE IF NOT EXISTS HealthcareProfessional ("
            + " id INTEGER PRIMARY KEY,"
            + " firstName TEXT NOT NULL,"
            + " lastName TEXT NOT NULL,"
            + " title TEXT,"
            + " type TEXT NOT NULL CHECK (type IN ('NURSE','FAMILY_PHYSICIAN','SPECIALIST_PHYSICIAN')))",

        "CREATE TABLE IF NOT EXISTS Professional_Specialties ("
            + " professionalId INTEGER NOT NULL REFERENCES HealthcareProfessional(id),"
            + " specialtyId INTEGER NOT NULL REFERENCES MedicalSpecialty(id),"
            + " PRIMARY KEY (professionalId, specialtyId))",

        "CREATE TABLE IF NOT EXISTS Professional_Locations ("
            + " professionalId INTEGER NOT NULL REFERENCES HealthcareProfessional(id),"
            + " locationId INTEGER NOT NULL REFERENCES ClinicLocation(id),"
            + " PRIMARY KEY (professionalId, locationId))",

        "CREATE TABLE IF NOT EXISTS Schedule ("
            + " id INTEGER PRIMARY KEY,"
            + " professionalId INTEGER NOT NULL UNIQUE REFERENCES HealthcareProfessional(id))",

        "CREATE TABLE IF NOT EXISTS Availability ("
            + " id INTEGER PRIMARY KEY,"
            + " scheduleId INTEGER NOT NULL REFERENCES Schedule(id),"
            + " date TEXT NOT NULL,"
            + " startTime TEXT NOT NULL,"
            + " endTime TEXT NOT NULL,"
            + " CHECK (startTime < endTime))",

        "CREATE TABLE IF NOT EXISTS Patient ("
            + " id INTEGER PRIMARY KEY,"
            + " firstName TEXT NOT NULL,"
            + " lastName TEXT NOT NULL,"
            + " insuranceNum TEXT,"
            + " dateOfBirth TEXT,"
            + " phoneNum TEXT)",

        "CREATE TABLE IF NOT EXISTS AdministrativeStaff ("
            + " id INTEGER PRIMARY KEY,"
            + " name TEXT NOT NULL)",

        "CREATE TABLE IF NOT EXISTS MedicalService ("
            + " id INTEGER PRIMARY KEY,"
            + " name TEXT NOT NULL,"
            + " requiresReferral INTEGER NOT NULL DEFAULT 0)",

        "CREATE TABLE IF NOT EXISTS Resource ("
            + " id INTEGER PRIMARY KEY,"
            + " name TEXT NOT NULL,"
            + " type TEXT NOT NULL CHECK (type IN ('ROOM','EQUIPMENT','HUMAN_ROLE')))",

        "CREATE TABLE IF NOT EXISTS Service_Resources ("
            + " serviceId INTEGER NOT NULL REFERENCES MedicalService(id),"
            + " resourceId INTEGER NOT NULL REFERENCES Resource(id),"
            + " PRIMARY KEY (serviceId, resourceId))",

        "CREATE TABLE IF NOT EXISTS ClinicalRecord ("
            + " id INTEGER PRIMARY KEY,"
            + " patientId INTEGER NOT NULL REFERENCES Patient(id))",

        "CREATE TABLE IF NOT EXISTS Consultation ("
            + " id INTEGER PRIMARY KEY,"
            + " appointmentId INTEGER NOT NULL REFERENCES Appointment(id),"
            + " clinicalRecordId INTEGER REFERENCES ClinicalRecord(id),"
            + " professionalId INTEGER NOT NULL REFERENCES HealthcareProfessional(id),"
            + " observation TEXT,"
            + " diagnosis TEXT,"
            + " treatmentRec TEXT,"
            + " followUpReq TEXT,"
            + " inProgress INTEGER NOT NULL DEFAULT 1)",

        "CREATE TABLE IF NOT EXISTS Referral ("
            + " id INTEGER PRIMARY KEY,"
            + " patientId INTEGER NOT NULL REFERENCES Patient(id),"
            + " consultationId INTEGER REFERENCES Consultation(id),"
            + " referringProfessionalId INTEGER NOT NULL REFERENCES HealthcareProfessional(id),"
            + " specialtyId INTEGER REFERENCES MedicalSpecialty(id),"
            + " reqSpecialtyOrProfessional TEXT NOT NULL,"
            + " reason TEXT,"
            + " priority TEXT,"
            + " status TEXT NOT NULL)",

        "CREATE TABLE IF NOT EXISTS Appointment ("
            + " id INTEGER PRIMARY KEY,"
            + " patientId INTEGER NOT NULL REFERENCES Patient(id),"
            + " availabilityId INTEGER REFERENCES Availability(id),"
            + " serviceId INTEGER REFERENCES MedicalService(id),"
            + " locationId INTEGER REFERENCES ClinicLocation(id),"
            + " referralId INTEGER REFERENCES Referral(id),"
            + " staffId INTEGER REFERENCES AdministrativeStaff(id),"
            + " followUpOfConsultationId INTEGER REFERENCES Consultation(id),"
            + " requestedDateTime TEXT,"
            + " reason TEXT,"
            + " status TEXT NOT NULL,"
            + " additionalNotes TEXT)",

        "CREATE TABLE IF NOT EXISTS Appointment_Resources ("
            + " appointmentId INTEGER NOT NULL REFERENCES Appointment(id),"
            + " resourceId INTEGER NOT NULL REFERENCES Resource(id),"
            + " PRIMARY KEY (appointmentId, resourceId))",

        "CREATE TABLE IF NOT EXISTS WaitlistEntry ("
            + " id INTEGER PRIMARY KEY,"
            + " patientId INTEGER NOT NULL REFERENCES Patient(id),"
            + " professionalId INTEGER REFERENCES HealthcareProfessional(id),"
            + " specialtyId INTEGER REFERENCES MedicalSpecialty(id),"
            + " priority INTEGER NOT NULL,"
            + " startDate TEXT,"
            + " endDate TEXT)",

        "CREATE TABLE IF NOT EXISTS AccessLog ("
            + " id INTEGER PRIMARY KEY,"
            + " professionalId INTEGER NOT NULL REFERENCES HealthcareProfessional(id),"
            + " patientId INTEGER NOT NULL REFERENCES Patient(id),"
            + " timestamp TEXT NOT NULL)",
    };

    private void createSchema() throws SQLException {
        try (Statement st = connection.createStatement()) {
            for (String sql : SCHEMA) {
                st.execute(sql);
            }
        }
    }
}
