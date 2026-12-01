package ats.domain;

import ats.util.TextUtil;

public class AdministrativeStaff {
    private static int nextId = 1;

    private final int id = nextId++;
    private final String name;

    public AdministrativeStaff(String name) {
        if (TextUtil.isBlank(name)) {
            throw new IllegalArgumentException("staff name is required");
        }
        this.name = name.trim();
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return name;
    }
}
