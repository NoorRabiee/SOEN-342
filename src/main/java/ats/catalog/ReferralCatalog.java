package ats.catalog;

import ats.domain.Patient;
import ats.domain.Referral;

import java.util.ArrayList;
import java.util.List;

public class ReferralCatalog {
    private final List<Referral> referrals = new ArrayList<>();

    public Referral add(Referral referral) {
        referrals.add(referral);
        return referral;
    }

    public Referral find(int referralId) {
        for (Referral r : referrals) {
            if (r.getId() == referralId) {
                return r;
            }
        }
        return null;
    }

    public List<Referral> findByPatient(Patient patient) {
        List<Referral> out = new ArrayList<>();
        for (Referral r : referrals) {
            if (r.getPatient() == patient) {
                out.add(r);
            }
        }
        return out;
    }

    public List<Referral> getAll() {
        return new ArrayList<>(referrals);
    }
}
