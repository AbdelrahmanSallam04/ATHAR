package com.nonprofit.pattern.proxy;

/**
 * The numbers shown on the admin's dashboard, returned by IAdminService.getSummary().
 */
public record AdminSummary(int totalUsers, int deactivatedUsers,
                           int eventManagers, int beneficiaryManagers,
                           double moneyDonated,
                           long totalEvents, long openEvents) {
}
