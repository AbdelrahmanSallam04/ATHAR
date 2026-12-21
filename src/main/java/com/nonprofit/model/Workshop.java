package com.nonprofit.model;

import java.util.Date;

/**
 * Workshop event (UML: Workshop extends Event): a session given by an instructor.
 */
public class Workshop extends Event {

    private String instructor;
    private String materials;

    public Workshop(String name, Date date, String location, int capacity, String instructor, String materials) {
        super(name, date, location, capacity);
        this.instructor = instructor;
        this.materials = materials;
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
