package ats.catalog;

import ats.domain.MedicalService;

import java.util.ArrayList;
import java.util.List;

public class MedicalServiceCatalog {
    private final List<MedicalService> services = new ArrayList<>();

    public MedicalService add(MedicalService service) {
        services.add(service);
        return service;
    }

    public MedicalService find(int serviceId) {
        for (MedicalService s : services) {
            if (s.getId() == serviceId) {
                return s;
            }
        }
        return null;
    }

    public List<MedicalService> getAll() {
        return new ArrayList<>(services);
    }
}
