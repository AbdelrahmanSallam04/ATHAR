package com.nonprofit.service;

import com.nonprofit.model.Admin;
import com.nonprofit.repository.UserRepository;
import com.nonprofit.util.SecurityUtil;

/**
 * Creates the first admin account when the app starts and none exists yet.
 * Its details come from db/.env (ADMIN_NAME, ADMIN_CONTACT, ADMIN_PASSWORD), which
 * DatabaseConnection has already loaded into system properties. Nobody can sign up as an admin.
 *
 * This is trusted startup code, so it saves through the repository directly instead of
 * through the admin service (whose proxy needs a signed-in admin).
 */
public final class AdminSetup {

    private AdminSetup() {
    }

    public static void ensureAdminExists() {
        UserRepository users = new UserRepository();
        if (users.adminExists()) {
            return;
        }
        String name = System.getProperty("ADMIN_NAME");
        String contact = System.getProperty("ADMIN_CONTACT");
        String password = System.getProperty("ADMIN_PASSWORD");
        if (isBlank(name) || isBlank(contact) || isBlank(password)) {
            System.err.println("Warning: no admin account exists. Add ADMIN_NAME, ADMIN_CONTACT and "
                    + "ADMIN_PASSWORD to db/.env and restart to create one.");
            return;
        }
        String normalizedContact = contact.trim().toLowerCase();
        if (users.existsByContactInfo(normalizedContact)) {
            System.err.println("Warning: ADMIN_CONTACT in db/.env is already used by another account, "
                    + "so no admin was created. Choose a different contact.");
            return;
        }
        if (password.length() < 6) {
            System.err.println("Warning: ADMIN_PASSWORD in db/.env must be at least 6 characters, "
                    + "so no admin was created.");
            return;
        }
        users.save(new Admin(name.trim(), normalizedContact, SecurityUtil.hashPassword(password)));
        System.out.println("[Admin] Created the first admin account: " + normalizedContact);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
