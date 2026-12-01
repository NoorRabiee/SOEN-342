package ats.domain;

public class Room extends Resource {
    public Room(String name) {
        super(name);
    }

    @Override
    public String getType() {
        return "ROOM";
    }
}
