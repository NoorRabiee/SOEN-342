package ats.domain;

import ats.util.TextUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MedicalService {
    private static int nextId = 1;

    private int id = nextId++;
    private final String name;
    private final boolean requiresReferral;
    // Domain model: MedicalService "requires" * Resource
    private final List<Resource> requiredResources = new ArrayList<>();

    public MedicalService(String name, boolean requiresReferral) {
        if (TextUtil.isBlank(name)) {
            throw new IllegalArgumentException("service name is required");
        }
        this.name = name.trim();
        this.requiresReferral = requiresReferral;
    }

    public int getId() {
        return id;
    }

    /** Data mappers only: gives a loaded object its database id. */
    public void restoreId(int id) {
        this.id = id;
        if (id >= nextId) {
            nextId = id + 1;
        }
    }

    public String getName() {
        return name;
    }

    public boolean requiresReferral() {
        return requiresReferral;
    }

    public void addRequiredResource(Resource resource) {
        if (resource != null && !requiredResources.contains(resource)) {
            requiredResources.add(resource);
        }
    }

    public List<Resource> getRequiredResources() {
        return Collections.unmodifiableList(requiredResources);
    }

    @Override
    public String toString() {
        return requiresReferral ? name + " (referral required)" : name;
    }
}
