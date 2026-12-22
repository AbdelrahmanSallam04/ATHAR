package com.nonprofit.model;

import jakarta.persistence.*;

/**
 * One entry of the skills list, edited by event managers on the Skills list page.
 * Volunteers and tasks save the skill's name, so renaming it here renames it there too.
 */
@Entity
@Table(name = "skill")
public class Skill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "skill_id")
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 60)
    private String name;

    protected Skill() {
    }

    public Skill(String name) {
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
