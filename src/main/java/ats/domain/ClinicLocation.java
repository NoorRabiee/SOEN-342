package ats.domain;

import ats.util.TextUtil;

public class ClinicLocation {
    private static int nextId = 1;

    private final int id = nextId++;
    private final String name;
    private final String address;

    public ClinicLocation(String name, String address) {
        if (TextUtil.isBlank(name)) {
            throw new IllegalArgumentException("location name is required");
        }
        this.name = name.trim();
        this.address = address == null ? "" : address.trim();
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    @Override
    public String toString() {
        return address.isEmpty() ? name : name + " (" + address + ")";
    }
}
