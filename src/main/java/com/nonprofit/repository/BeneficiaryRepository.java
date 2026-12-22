package com.nonprofit.repository;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.enums.ClothingCategory;
import com.nonprofit.model.ClothingItem;
import com.nonprofit.model.ClothingNeed;
import com.nonprofit.model.enums.ClothingSize;
import com.nonprofit.model.enums.DonationStatus;
import com.nonprofit.model.FinancialNeed;
import com.nonprofit.model.FoodItem;
import com.nonprofit.model.FoodNeed;
import com.nonprofit.model.enums.FoodType;
import com.nonprofit.model.enums.GenderCategory;
import com.nonprofit.model.enums.ItemStatus;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;
import com.nonprofit.model.OrganizationFund;
import com.nonprofit.pattern.template.donation.ClothesDonation;
import com.nonprofit.pattern.template.donation.Donation;
import com.nonprofit.pattern.template.donation.FoodDonation;
import com.nonprofit.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.hibernate.query.Query;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Repository layer for Beneficiary, polymorphic Need subclasses (FinancialNeed, FoodNeed, ClothingNeed),
 * incoming In-Kind Donation intake, and available donated item queries via Hibernate ORM.
 */
public class BeneficiaryRepository {

    public List<Beneficiary> findAllWithDetails() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Beneficiary> beneficiaries = session.createQuery(
                    "select distinct b from Beneficiary b left join fetch b.needs order by b.name asc",
                    Beneficiary.class
            ).getResultList();

            if (!beneficiaries.isEmpty()) {
                initializeAllocatedItems(session, beneficiaries);
            }
            return beneficiaries;
        }
    }

    public Optional<Beneficiary> findByIdWithDetails(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Beneficiary> list = session.createQuery(
                    "select distinct b from Beneficiary b left join fetch b.needs where b.id = :id",
                    Beneficiary.class
            ).setParameter("id", id).getResultList();

            if (list.isEmpty()) {
                return Optional.empty();
            }
            initializeAllocatedItems(session, list);
            return Optional.of(list.get(0));
        }
    }

    /** Eagerly loads allocatedItems for FoodNeed and ClothingNeed subclasses in separate queries. */
    private static void initializeAllocatedItems(Session session, List<Beneficiary> beneficiaries) {
        List<Long> foodNeedIds = new ArrayList<>();
        List<Long> clothingNeedIds = new ArrayList<>();
        for (Beneficiary b : beneficiaries) {
            for (Need n : b.getNeeds()) {
                if (n instanceof FoodNeed && n.getId() != null) {
                    foodNeedIds.add(n.getId());
                } else if (n instanceof ClothingNeed && n.getId() != null) {
                    clothingNeedIds.add(n.getId());
                }
            }
        }
        if (!foodNeedIds.isEmpty()) {
            session.createQuery(
                    "select distinct fn from FoodNeed fn left join fetch fn.allocatedItems where fn.id in :ids",
                    FoodNeed.class
            ).setParameter("ids", foodNeedIds).getResultList();
        }
        if (!clothingNeedIds.isEmpty()) {
            session.createQuery(
                    "select distinct cn from ClothingNeed cn left join fetch cn.allocatedItems where cn.id in :ids",
                    ClothingNeed.class
            ).setParameter("ids", clothingNeedIds).getResultList();
        }
    }

    // â”€â”€â”€ Incoming In-Kind Donations Intake â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    public List<Donation> findIncomingInKindDonations() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<DonationStatus> openStatuses = List.of(DonationStatus.PENDING, DonationStatus.AWAITING_DROPOFF);

            List<FoodDonation> food = session.createQuery(
                    "select distinct f from FoodDonation f left join fetch f.items left join fetch f.donor "
                            + "where f.status in :statuses",
                    FoodDonation.class
            ).setParameter("statuses", openStatuses).getResultList();

            List<ClothesDonation> clothes = session.createQuery(
                    "select distinct c from ClothesDonation c left join fetch c.items left join fetch c.donor "
                            + "where c.status in :statuses",
                    ClothesDonation.class
            ).setParameter("statuses", openStatuses).getResultList();

            List<Donation> combined = new ArrayList<>();
            combined.addAll(food);
            combined.addAll(clothes);
            combined.sort(Comparator.comparing(Donation::getDonatedAt,
                    Comparator.nullsLast(Comparator.reverseOrder())));
            return combined;
        }
    }

    /** The page showed an older state, e.g. another manager handled it first. */
    private static IllegalStateException alreadyHandled() {
        return new IllegalStateException("This was already changed in the meantime. Reopen the page to see its current status.");
    }

    private static void requireNotCovered(Need need) {
        if (need.getStatus() == NeedStatus.COVERED) {
            throw alreadyHandled();
        }
    }

    private static void requireIncoming(Donation donation) {
        if (donation.getStatus() != DonationStatus.PENDING && donation.getStatus() != DonationStatus.AWAITING_DROPOFF) {
            throw alreadyHandled();
        }
    }

    public void markInKindDonationReceived(Long donationId) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            Donation donation = session.get(Donation.class, donationId);
            if (donation == null) {
                throw new IllegalStateException("Donation not found (ID: " + donationId + ").");
            }
            requireIncoming(donation);
            donation.setStatus(DonationStatus.RECEIVED);
            if (donation instanceof FoodDonation fd) {
                for (FoodItem item : fd.getItems()) {
                    if (item.getStatus() == ItemStatus.STILL_PENDING) {
                        item.markAvailable();
                    }
                }
            } else if (donation instanceof ClothesDonation cd) {
                for (ClothingItem item : cd.getItems()) {
                    if (item.getStatus() == ItemStatus.STILL_PENDING) {
                        item.markAvailable();
                    }
                }
            }
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }

    public void cancelInKindDonation(Long donationId) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            Donation donation = session.get(Donation.class, donationId);
            if (donation == null) {
                throw new IllegalStateException("Donation not found (ID: " + donationId + ").");
            }
            requireIncoming(donation);
            donation.setStatus(DonationStatus.CANCELLED);
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }

    public void restoreInKindDonationStatus(Long donationId, DonationStatus restoredStatus,
                                            List<Long> foodItemIdsToPending,
                                            List<Long> clothingItemIdsToPending) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            Donation donation = session.get(Donation.class, donationId);
            if (donation != null && restoredStatus != null) {
                donation.setStatus(restoredStatus);
            }
            if (foodItemIdsToPending != null) {
                for (Long fid : foodItemIdsToPending) {
                    FoodItem item = session.get(FoodItem.class, fid);
                    if (item != null) {
                        item.setStatus(ItemStatus.STILL_PENDING);
                    }
                }
            }
            if (clothingItemIdsToPending != null) {
                for (Long cid : clothingItemIdsToPending) {
                    ClothingItem item = session.get(ClothingItem.class, cid);
                    if (item != null) {
                        item.setStatus(ItemStatus.STILL_PENDING);
                    }
                }
            }
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }

    // â”€â”€â”€ Available Donated Stock Queries â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    public List<FoodItem> findAvailableFoodItems(FoodType foodType) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            String hql = "from FoodItem f where f.status = :status"
                    + (foodType != null ? " and f.foodType = :foodType" : "")
                    + " order by f.id asc";
            Query<FoodItem> query = session.createQuery(hql, FoodItem.class)
                    .setParameter("status", ItemStatus.AVAILABLE);
            if (foodType != null) {
                query.setParameter("foodType", foodType);
            }
            return query.getResultList();
        }
    }

    public List<ClothingItem> findAvailableClothingItems(ClothingCategory category,
                                                         GenderCategory gender,
                                                         ClothingSize size) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            StringBuilder hql = new StringBuilder("from ClothingItem c where c.status = :status");
            if (category != null) hql.append(" and c.category = :category");
            if (gender != null) hql.append(" and c.gender = :gender");
            if (size != null) hql.append(" and c.size = :size");
            hql.append(" order by c.id asc");

            Query<ClothingItem> query = session.createQuery(hql.toString(), ClothingItem.class)
                    .setParameter("status", ItemStatus.AVAILABLE);
            if (category != null) query.setParameter("category", category);
            if (gender != null) query.setParameter("gender", gender);
            if (size != null) query.setParameter("size", size);
            return query.getResultList();
        }
    }

    // â”€â”€â”€ Need & Fulfillment Persistence â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    public Need saveNeed(Long beneficiaryId, Need need) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            Beneficiary managed = session.get(Beneficiary.class, beneficiaryId);
            if (managed == null) {
                throw new IllegalStateException("Beneficiary not found (ID: " + beneficiaryId + ").");
            }
            managed.requestNeed(need);
            session.persist(need);
            tx.commit();
            return need;
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }

    public void updateNeedStatus(Long needId, NeedStatus status) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            Need managed = session.get(Need.class, needId);
            if (managed == null) {
                throw new IllegalStateException("Need not found (ID: " + needId + ").");
            }
            requireNotCovered(managed);
            managed.setStatus(status);
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }

    public void saveFinancialFulfillment(Long needId, double amount, LocalDateTime fulfilledAt) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            OrganizationFund fund = OrganizationFundRepository.getOrInitialize(session);
            fund.withdraw(amount);

            FinancialNeed managed = session.get(FinancialNeed.class, needId);
            if (managed == null) {
                throw new IllegalStateException("Financial need not found (ID: " + needId + ").");
            }
            requireNotCovered(managed);
            managed.setAllocatedAmount(amount);
            managed.setStatus(NeedStatus.COVERED);
            managed.setFulfilledAt(fulfilledAt != null ? fulfilledAt : LocalDateTime.now());
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }

    public void saveFoodFulfillment(Long needId, List<Long> foodItemIds, LocalDateTime fulfilledAt) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            FoodNeed managedNeed = session.get(FoodNeed.class, needId);
            if (managedNeed == null) {
                throw new IllegalStateException("Food need not found (ID: " + needId + ").");
            }
            requireNotCovered(managedNeed);
            managedNeed.getAllocatedItems().clear();
            for (Long fid : foodItemIds) {
                FoodItem item = session.get(FoodItem.class, fid);
                if (item == null || !item.isAvailable()) {
                    throw new IllegalStateException("Food item #" + fid + " is no longer AVAILABLE.");
                }
                item.markGivenAway();
                managedNeed.getAllocatedItems().add(item);
            }
            managedNeed.setStatus(NeedStatus.COVERED);
            managedNeed.setFulfilledAt(fulfilledAt != null ? fulfilledAt : LocalDateTime.now());
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }

    public void saveClothingFulfillment(Long needId, List<Long> clothingItemIds, LocalDateTime fulfilledAt) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            ClothingNeed managedNeed = session.get(ClothingNeed.class, needId);
            if (managedNeed == null) {
                throw new IllegalStateException("Clothing need not found (ID: " + needId + ").");
            }
            requireNotCovered(managedNeed);
            managedNeed.getAllocatedItems().clear();
            for (Long cid : clothingItemIds) {
                ClothingItem item = session.get(ClothingItem.class, cid);
                if (item == null || !item.isAvailable()) {
                    throw new IllegalStateException("Clothing item #" + cid + " is no longer AVAILABLE.");
                }
                item.markGivenAway();
                managedNeed.getAllocatedItems().add(item);
            }
            managedNeed.setStatus(NeedStatus.COVERED);
            managedNeed.setFulfilledAt(fulfilledAt != null ? fulfilledAt : LocalDateTime.now());
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }

    public void revertFulfillment(Long needId, NeedStatus restoredStatus,
                                  Double refundAmount,
                                  List<Long> foodItemIds,
                                  List<Long> clothingItemIds) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();

            Need managed = session.get(Need.class, needId);
            if (managed == null || managed.getStatus() != NeedStatus.COVERED) {
                throw alreadyHandled(); // or the aid would be returned twice
            }
            managed.clearFulfillment();
            managed.setStatus(restoredStatus);

            if (refundAmount != null && refundAmount > 0) {
                OrganizationFund fund = OrganizationFundRepository.getOrInitialize(session);
                fund.deposit(refundAmount);
            }

            if (foodItemIds != null) {
                for (Long fid : foodItemIds) {
                    FoodItem item = session.get(FoodItem.class, fid);
                    if (item != null) {
                        item.markAvailable();
                    }
                }
            }

            if (clothingItemIds != null) {
                for (Long cid : clothingItemIds) {
                    ClothingItem item = session.get(ClothingItem.class, cid);
                    if (item != null) {
                        item.markAvailable();
                    }
                }
            }

            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }
}
