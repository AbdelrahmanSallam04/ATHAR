package com.nonprofit.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Workshop event (UML: Workshop extends Event): a session given by an instructor.
 * Product of the Factory Method: created by WorkshopCreator.
 */
@Entity
@DynamicUpdate // editing writes only what changed, never a status or total another user just saved
@Table(name = "workshop")
public class Workshop extends Event {

    @Column(name = "instructor", nullable = false)
    private String instructor;

    @Column(name = "materials")
    private String materials;

    /** For Hibernate only. */
    protected Workshop() {
    }

    public Workshop(String instructor, String materials) {
        this.instructor = instructor;
        this.materials = materials;
    }

    /** Only beneficiaries attend workshops, with a free ticket. */
    @Override
    public Ticket createTicket(User user) {
        if (!(user instanceof Beneficiary beneficiary)) {
            throw new IllegalArgumentException("Only beneficiaries can register for a workshop.");
        }
        return new BeneficiaryTicket(this, beneficiary);
    }

    @Override
    public void copyDetails(Event changes) {
        super.copyDetails(changes);
        instructor = ((Workshop) changes).instructor;
        materials = ((Workshop) changes).materials;
    }

    @Override
    public String getTypeLabel() {
        return "Workshop";
    }

    @Override
    public String getDetails() {
        String details = "Instructor: " + instructor;
        return materials == null || materials.isBlank() ? details : details + " · Materials: " + materials;
    }

    public String getInstructor() {
        return instructor;
    }

    public void setInstructor(String instructor) {
        this.instructor = instructor;
    }

    public String getMaterials() {
        return materials;
    }

    public void setMaterials(String materials) {
        this.materials = materials;
    }
}
