package com.nonprofit.pattern.proxy;

import com.nonprofit.model.Admin;
import com.nonprofit.model.BeneficiaryManager;
import com.nonprofit.model.EventManager;
import com.nonprofit.model.User;
import com.nonprofit.util.UserSession;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Proxy pattern (Protection Proxy): stands in front of AdminService with the same interface.
 * On every call it
 *  1. checks that the signed-in user is an admin; if not, it refuses with AccessDeniedException;
 *  2. forwards the call to the real AdminService;
 *  3. writes an audit line for every allowed and refused call.
 * The check runs on each call, not once, because someone else may sign in later in the same run.
 */
public class AdminServiceProxy implements IAdminService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final IAdminService realService;

    public AdminServiceProxy(IAdminService realService) {
        this.realService = realService;
    }

    @Override
    public EventManager createEventManager(String name, String contactInfo, String password) {
        return guard("create an Event Manager account",
                () -> realService.createEventManager(name, contactInfo, password),
                created -> "created Event Manager " + describe(created));
    }

    @Override
    public BeneficiaryManager createBeneficiaryManager(String name, String contactInfo, String password) {
        return guard("create a Beneficiary Manager account",
                () -> realService.createBeneficiaryManager(name, contactInfo, password),
                created -> "created Beneficiary Manager " + describe(created));
    }

    @Override
    public List<User> listUsers() {
        return guard("see the list of users", realService::listUsers,
                users -> "listed " + users.size() + " users");
    }

    @Override
    public User deactivateUser(Long userId) {
        return guard("deactivate accounts", () -> realService.deactivateUser(userId),
                user -> "deactivated " + describe(user));
    }

    @Override
    public User reactivateUser(Long userId) {
        return guard("reactivate accounts", () -> realService.reactivateUser(userId),
                user -> "reactivated " + describe(user));
    }

    @Override
    public AdminSummary getSummary() {
        return guard("see the summary", realService::getSummary, summary -> "viewed the summary");
    }

    // ---------- Access check and audit log ----------

    private <T> T guard(String action, Supplier<T> call, Function<T, String> done) {
        User caller = UserSession.getCurrentUser();
        if (!(caller instanceof Admin)) {
            audit("REFUSED", (caller == null ? "nobody signed in" : describe(caller)) + " tried to " + action);
            throw new AccessDeniedException("Only an administrator can " + action + ".");
        }
        T result = call.get();
        audit("ALLOWED", "admin " + describe(caller) + " " + done.apply(result));
        return result;
    }

    private static void audit(String outcome, String text) {
        System.out.println("[Admin audit " + LocalDateTime.now().format(TIME) + "] " + outcome + ": " + text);
    }

    private static String describe(User user) {
        return user.getName() + " (" + user.getContactInfo() + ")";
    }
}
