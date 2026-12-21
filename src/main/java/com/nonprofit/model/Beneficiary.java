package com.nonprofit.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Beneficiary entity extending User.
 * Owns requested {@link Need}s (polymorphic: FinancialNeed, FoodNeed, ClothingNeed);
 * each covered need directly stores the money or donated items given to satisfy it.
 * Holds free workshop tickets ({@link BeneficiaryTicket}).
 */
@Entity
@Table(name = "beneficiaries")
public class Beneficiary extends User {

    @OneToMany(mappedBy = "beneficiary", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Need> needs = new ArrayList<>();

    /** Free workshop tickets this beneficiary holds (read-only side; tickets are saved through their event). */
    @OneToMany(mappedBy = "beneficiary")
    private List<BeneficiaryTicket> tickets = new ArrayList<>();

    public Beneficiary() {
        super();
        setRole("BENEFICIARY");
    }

    public Beneficiary(String name, String contactInfo, String passwordHash) {
        super(name, contactInfo, passwordHash, "BENEFICIARY");
    }

    /** Loaded lazily: read it inside an open session. */
    public List<BeneficiaryTicket> getTickets() {
        return tickets;
    }

    /** Records a new need requested by this beneficiary. */
    public void requestNeed(Need need) {
        if (need == null) {
            throw new IllegalArgumentException("Need cannot be null.");
        }
        need.setBeneficiary(this);
        needs.add(need);
    }

    /** Returns all needs that have been covered/fulfilled for this beneficiary. */
    public List<Need> getFulfilledNeeds() {
        return needs.stream().filter(Need::isCovered).toList();
    }

    public List<Need> getNeeds() {
        return needs;
    }

    public void setNeeds(List<Need> needs) {
        this.needs = needs != null ? needs : new ArrayList<>();
    }
}
