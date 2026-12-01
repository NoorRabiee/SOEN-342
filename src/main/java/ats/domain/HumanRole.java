package ats.domain;

/** A human resource treated as a role (e.g. "Nurse assistant"), not a specific person. */
public class HumanRole extends Resource {
    public HumanRole(String name) {
        super(name);
    }

    @Override
    public String getType() {
        return "HUMAN_ROLE";
    }
}
