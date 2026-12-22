package com.nonprofit.model.enums;

import java.util.Arrays;
import java.util.List;

/**
 * The skills volunteers can have and tasks can require. This is the only place to add one.
 * Volunteers and tasks save the label, so both sides always use the same wording.
 */
public enum Skill {
    FIRST_AID("First aid"),
    TEACHING("Teaching"),
    DRIVING("Driving"),
    COOKING("Cooking"),
    PHOTOGRAPHY("Photography"),
    TRANSLATION("Translation"),
    EVENT_SETUP("Event setup"),
    FUNDRAISING("Fundraising"),
    CHILDCARE("Childcare"),
    COMPUTER_SKILLS("Computer skills");

    private final String label;

    Skill(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static List<String> labels() {
        return Arrays.stream(values()).map(Skill::getLabel).toList();
    }
}
