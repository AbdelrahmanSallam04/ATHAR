package com.nonprofit.service;

import com.nonprofit.model.FoodType;
import com.nonprofit.model.Skill;
import com.nonprofit.repository.LookupRepository;

import java.util.List;
import java.util.Locale;

/** Rules for the lookup lists: names are required and unique, and entries in use can't be deleted. */
public class LookupService {

    private static final int MAX_LENGTH = 60;

    private final LookupRepository repository;

    public LookupService() {
        this(new LookupRepository());
    }

    public LookupService(LookupRepository repository) {
        this.repository = repository;
    }

    // ---------- Skills ----------

    public List<Skill> getSkills() {
        return repository.findSkills();
    }

    public List<String> getSkillNames() {
        return getSkills().stream().map(Skill::getName).toList();
    }

    /** Adds a skill, or renames the given one. */
    public void saveSkill(Skill skill, String name) {
        String newName = required(name, "Name");
        for (Skill other : getSkills()) {
            if (other.getName().equalsIgnoreCase(newName) && (skill == null || !other.getId().equals(skill.getId()))) {
                throw new IllegalArgumentException("“" + other.getName() + "” is already in the list.");
            }
        }
        if (skill == null) {
            repository.addSkill(newName);
        } else {
            repository.renameSkill(skill, newName);
        }
    }

    public void deleteSkill(Skill skill) {
        requireNotLast(getSkills().size());
        refuseIfUsed(skill.getName(), repository.deleteSkill(skill), "volunteer profiles or tasks");
    }

    // ---------- Food types ----------

    public List<FoodType> getFoodTypes() {
        return repository.findFoodTypes();
    }

    /** Adds a food type, or changes the given one. */
    public void saveFoodType(FoodType type, String name, String standardUnit, boolean perishable) {
        String newName = required(name, "Name");
        String unit = required(standardUnit, "Standard unit");
        List<FoodType> all = getFoodTypes();
        for (FoodType other : all) {
            if (other.getDisplayName().equalsIgnoreCase(newName) && !other.equals(type)) {
                throw new IllegalArgumentException("“" + other.getDisplayName() + "” is already in the list.");
            }
        }
        if (type == null) {
            repository.addFoodType(new FoodType(newCode(newName, all), newName, unit, perishable));
        } else {
            repository.updateFoodType(type, newName, unit, perishable);
        }
    }

    public void deleteFoodType(FoodType type) {
        requireNotLast(getFoodTypes().size());
        refuseIfUsed(type.getDisplayName(), repository.deleteFoodType(type), "donated items or requests");
    }

    /** "Olive oil" becomes OLIVE_OIL; a number is added if a renamed food type already has that code. */
    static String newCode(String name, List<FoodType> existing) {
        String base = name.toUpperCase(Locale.ENGLISH).replaceAll("[^\\p{L}\\p{N}]+", "_");
        String code = base;
        for (int i = 2; isTaken(code, existing); i++) {
            code = base + "_" + i;
        }
        return code;
    }

    private static boolean isTaken(String code, List<FoodType> existing) {
        return existing.stream().anyMatch(type -> type.getCode().equalsIgnoreCase(code));
    }

    // ---------- Rules ----------

    private static String required(String value, String field) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException(field + " is required.");
        }
        if (text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException(field + " can be at most " + MAX_LENGTH + " characters.");
        }
        return text;
    }

    private static void requireNotLast(int size) {
        if (size <= 1) {
            throw new IllegalStateException("Keep at least one entry in the list.");
        }
    }

    private static void refuseIfUsed(String name, long uses, String where) {
        if (uses > 0) {
            throw new IllegalStateException("“" + name + "” is used in " + uses + " " + where
                    + ", so it can't be deleted. You can edit it instead.");
        }
    }
}
