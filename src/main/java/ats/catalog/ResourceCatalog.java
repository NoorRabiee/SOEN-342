package ats.catalog;

import ats.domain.Resource;

import java.util.ArrayList;
import java.util.List;

/** The list of predefined resources (rooms, equipment, human roles). */
public class ResourceCatalog {
    private final List<Resource> resources = new ArrayList<>();

    public Resource add(Resource resource) {
        resources.add(resource);
        return resource;
    }

    public Resource find(int resourceId) {
        for (Resource r : resources) {
            if (r.getId() == resourceId) {
                return r;
            }
        }
        return null;
    }

    public List<Resource> getAll() {
        return new ArrayList<>(resources);
    }
}
