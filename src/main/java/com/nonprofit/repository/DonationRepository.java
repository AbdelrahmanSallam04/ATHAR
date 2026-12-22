package com.nonprofit.repository;

import com.nonprofit.pattern.template.donation.ClothesDonation;
import com.nonprofit.pattern.template.donation.Donation;
import com.nonprofit.pattern.template.donation.FoodDonation;
import com.nonprofit.util.DatabaseConnection;
import org.hibernate.Session;

import java.util.List;

/**
 * Read access to donations of every type (money, food, clothes).
 */
public class DonationRepository {

    /**
     * All donations of one donor, newest first. Each element is the real
     * subclass (MoneyDonation, FoodDonation or ClothesDonation).
     * Item lists are loaded before the session closes so they can be shown later.
     */
    public List<Donation> findByDonor(Long donorId) {
        return find(donorId);
    }

    /** Every donor's donations, newest first, with their items loaded. */
    public List<Donation> findAll() {
        return find(null);
    }

    /** Donations of one donor, or of everyone if donorId is null. */
    private static List<Donation> find(Long donorId) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            List<Donation> donations = session.createQuery(
                            "from Donation d where :donorId is null or d.donor.id = :donorId order by d.donatedAt desc",
                            Donation.class)
                    .setParameter("donorId", donorId, Long.class)
                    .getResultList();

            // Load all item lists with one query per type instead of one per donation.
            // The same session returns the same objects, so their lists get filled in.
            if (donations.stream().anyMatch(FoodDonation.class::isInstance)) {
                session.createQuery("select distinct f from FoodDonation f left join fetch f.items "
                                + "where :donorId is null or f.donor.id = :donorId", FoodDonation.class)
                        .setParameter("donorId", donorId, Long.class)
                        .getResultList();
            }
            if (donations.stream().anyMatch(ClothesDonation.class::isInstance)) {
                session.createQuery("select distinct c from ClothesDonation c left join fetch c.items "
                                + "where :donorId is null or c.donor.id = :donorId", ClothesDonation.class)
                        .setParameter("donorId", donorId, Long.class)
                        .getResultList();
            }

            return donations;
        }
    }
}
