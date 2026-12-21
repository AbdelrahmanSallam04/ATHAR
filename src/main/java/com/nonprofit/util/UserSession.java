package com.nonprofit.util;

import com.nonprofit.model.Donor;
import com.nonprofit.model.User;

/**
 * Holds the currently authenticated user for the session.
 * Preserves the concrete {@link User} subclass (Donor, Beneficiary, BeneficiaryManager, etc.).
 */
public final class UserSession {

    private static User currentUser;

    private UserSession() {
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static void setCurrentUser(User user) {
        currentUser = user;
    }

    public static Donor getCurrentDonor() {
        return currentUser instanceof Donor donor ? donor : null;
    }

    public static void setCurrentDonor(Donor donor) {
        currentUser = donor;
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }

    public static void clear() {
        currentUser = null;
    }
}
