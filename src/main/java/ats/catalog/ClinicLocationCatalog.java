package ats.catalog;

import ats.domain.ClinicLocation;

import java.util.ArrayList;
import java.util.List;

public class ClinicLocationCatalog {
    private final List<ClinicLocation> locations = new ArrayList<>();

    public ClinicLocation add(ClinicLocation location) {
        locations.add(location);
        return location;
    }

    public ClinicLocation find(int locationId) {
        for (ClinicLocation l : locations) {
            if (l.getId() == locationId) {
                return l;
            }
        }
        return null;
    }

    public List<ClinicLocation> getAll() {
        return new ArrayList<>(locations);
    }
}
