package ats.catalog;

import ats.domain.Appointment;
import ats.domain.Consultation;

import java.util.ArrayList;
import java.util.List;

public class ConsultationCatalog {
    private final List<Consultation> consultations = new ArrayList<>();

    public Consultation add(Consultation consultation) {
        consultations.add(consultation);
        return consultation;
    }

    public Consultation find(int consultationId) {
        for (Consultation c : consultations) {
            if (c.getId() == consultationId) {
                return c;
            }
        }
        return null;
    }

    public Consultation findByAppointment(Appointment appointment) {
        for (Consultation c : consultations) {
            if (c.getAppointment() == appointment) {
                return c;
            }
        }
        return null;
    }

    public List<Consultation> getAll() {
        return new ArrayList<>(consultations);
    }
}
