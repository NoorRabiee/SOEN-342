package ats.domain;

public class Equipment extends Resource {
    public Equipment(String name) {
        super(name);
    }

    @Override
    public String getType() {
        return "EQUIPMENT";
    }
}
