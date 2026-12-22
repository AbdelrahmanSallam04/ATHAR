package com.nonprofit.repository;

import com.nonprofit.model.ClothingCategory;
import com.nonprofit.model.FoodType;
import com.nonprofit.model.Skill;
import com.nonprofit.util.DatabaseConnection;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;
import java.util.function.Function;

/** Reads and changes the lookup tables: skills, food types and clothing types. */
public class LookupRepository {

    private static final List<String> FIRST_SKILLS = List.of("First aid", "Teaching", "Driving", "Cooking",
            "Photography", "Translation", "Event setup", "Fundraising", "Childcare", "Computer skills");

    // ---------- Skills ----------

    public List<Skill> findSkills() {
        List<Skill> skills = findAll("from Skill s order by s.name", Skill.class);
        if (skills.isEmpty()) {
            fill(FIRST_SKILLS.stream().map(Skill::new).toList());
            skills = findAll("from Skill s order by s.name", Skill.class);
        }
        return skills;
    }

    public void addSkill(String name) {
        inTransaction(session -> {
            session.persist(new Skill(name));
            return null;
        });
    }

    /** Renames the skill in the list and everywhere it was chosen. */
    public void renameSkill(Skill skill, String name) {
        inTransaction(session -> {
            Skill saved = require(session.find(Skill.class, skill.getId()));
            for (String table : List.of("volunteer_skills", "task_required_skill")) {
                session.createNativeMutationQuery("update " + table + " set skill = :new where skill = :old")
                        .setParameter("new", name)
                        .setParameter("old", saved.getName())
                        .executeUpdate();
            }
            saved.setName(name);
            return null;
        });
    }

    /** Deletes the skill unless it is in use; returns how many volunteers and tasks use it. */
    public long deleteSkill(Skill skill) {
        return inTransaction(session -> {
            Skill saved = require(session.find(Skill.class, skill.getId()));
            long uses = 0;
            for (String table : List.of("volunteer_skills", "task_required_skill")) {
                uses += session.createNativeQuery("select count(*) from " + table + " where skill = :name", Long.class)
                        .setParameter("name", saved.getName())
                        .getSingleResult();
            }
            if (uses == 0) {
                session.remove(saved);
            }
            return uses;
        });
    }

    // ---------- Food types ----------

    public List<FoodType> findFoodTypes() {
        List<FoodType> types = findAll("from FoodType f order by f.displayName", FoodType.class);
        if (types.isEmpty()) {
            fill(List.of(
                    new FoodType("OIL", "Oil", "1 L bottle", false),
                    new FoodType("MILK", "Milk", "1 L carton", true),
                    new FoodType("EGGS", "Eggs", "Pack of 10", true),
                    new FoodType("BUTTER", "Butter", "250 g cube", true),
                    new FoodType("PASTA", "Pasta", "500 g pack", false),
                    new FoodType("RICE", "Rice", "3 kg bag", false),
                    new FoodType("CHICKEN", "Chicken", "1 kg", true),
                    new FoodType("MEAT", "Meat", "1 kg", true)));
            types = findAll("from FoodType f order by f.displayName", FoodType.class);
        }
        return types;
    }

    public void addFoodType(FoodType type) {
        inTransaction(session -> {
            session.persist(type);
            return null;
        });
    }

    public void updateFoodType(FoodType type, String name, String standardUnit, boolean perishable) {
        inTransaction(session -> {
            require(session.find(FoodType.class, type.getCode())).setDetails(name, standardUnit, perishable);
            return null;
        });
    }

    /** Deletes the food type unless it is in use; returns how many donated items and requests use it. */
    public long deleteFoodType(FoodType type) {
        return deleteUnlessUsed(FoodType.class, type.getCode(),
                "from FoodItem x where x.foodType = :entry", "from FoodNeed x where x.foodType = :entry");
    }

    // ---------- Clothing types ----------

    public List<ClothingCategory> findClothingCategories() {
        String query = "from ClothingCategory c order by c.displayName";
        List<ClothingCategory> categories = findAll(query, ClothingCategory.class);
        if (categories.isEmpty()) {
            fill(List.of(
                    new ClothingCategory("SHOES", "Shoes"),
                    new ClothingCategory("PANTS", "Pants"),
                    new ClothingCategory("T_SHIRT", "T-Shirt"),
                    new ClothingCategory("SHIRT", "Shirt"),
                    new ClothingCategory("HOODIE", "Hoodie"),
                    new ClothingCategory("JACKET", "Jacket"),
                    new ClothingCategory("SHORTS", "Shorts")));
            categories = findAll(query, ClothingCategory.class);
        }
        return categories;
    }

    public void addClothingCategory(ClothingCategory category) {
        inTransaction(session -> {
            session.persist(category);
            return null;
        });
    }

    public void renameClothingCategory(ClothingCategory category, String name) {
        inTransaction(session -> {
            require(session.find(ClothingCategory.class, category.getCode())).setDisplayName(name);
            return null;
        });
    }

    /** Deletes the clothing type unless it is in use; returns how many donated items and requests use it. */
    public long deleteClothingCategory(ClothingCategory category) {
        return deleteUnlessUsed(ClothingCategory.class, category.getCode(),
                "from ClothingItem x where x.category = :entry", "from ClothingNeed x where x.clothingCategory = :entry");
    }

    // ---------- Helpers ----------

    private static <T> List<T> findAll(String query, Class<T> type) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery(query, type).getResultList();
        }
    }

    /** First use of a list. If another computer fills it at the same moment, its rows are used. */
    private static void fill(List<?> rows) {
        try {
            inTransaction(session -> {
                rows.forEach(session::persist);
                return null;
            });
        } catch (RuntimeException e) {
            System.err.println("Lookup list was not filled here: " + e.getMessage());
        }
    }

    private static <T> long deleteUnlessUsed(Class<T> type, String code, String... usedIn) {
        return inTransaction(session -> {
            T saved = require(session.find(type, code));
            long uses = 0;
            for (String query : usedIn) {
                uses += session.createQuery("select count(x) " + query, Long.class)
                        .setParameter("entry", saved)
                        .getSingleResult();
            }
            if (uses == 0) {
                session.remove(saved);
            }
            return uses;
        });
    }

    private static <T> T require(T saved) {
        if (saved == null) {
            throw new IllegalStateException("This entry was deleted in the meantime. Open the page again to see the current list.");
        }
        return saved;
    }

    private static <T> T inTransaction(Function<Session, T> work) {
        Transaction tx = null;
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            tx = session.beginTransaction();
            T result = work.apply(session);
            tx.commit();
            return result;
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        }
    }
}
