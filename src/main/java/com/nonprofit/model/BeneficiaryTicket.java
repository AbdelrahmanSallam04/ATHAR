package com.nonprofit.model;

import jakarta.persistence.*;

/**
 * Free ticket for a Workshop, held by a beneficiary; used to know how many will attend.
 */
@Entity
@Table(name = "beneficiary_ticket")
public class BeneficiaryTicket extends Ticket {

    @ManyToOne(optional = false)
    @JoinColumn(name = "beneficiary_id", nullable = false)
    private Beneficiary beneficiary;

    /** For Hibernate only. */
    protected BeneficiaryTicket() {
    }

    public BeneficiaryTicket(Event event, Beneficiary beneficiary) {
        super(event);
        this.beneficiary = beneficiary;
    }

    @Override
    public User getHolder() {
        return beneficiary;
    }

    @Override
    public String getTypeLabel() {
        return "Beneficiary";
    }

    public Beneficiary getBeneficiary() {
        return beneficiary;
    }
}
