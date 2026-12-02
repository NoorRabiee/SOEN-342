package ats.domain;

import ats.util.TextUtil;

public class AdministrativeStaff {
    private static int nextId = 1;

    private int id = nextId++;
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

    @Override
    public String toString() {
        return name;
    }
}
