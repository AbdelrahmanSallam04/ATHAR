package com.nonprofit.pattern.proxy;

import com.nonprofit.model.BeneficiaryManager;
import com.nonprofit.model.EventManager;
import com.nonprofit.model.User;

import java.util.List;

/**
 * Proxy pattern (Subject): the admin operations. The admin page only knows this interface,
 * and is given an AdminServiceProxy, so every call is checked before it reaches AdminService.
 */
public interface IAdminService {

    EventManager createEventManager(String name, String contactInfo, String password);

    BeneficiaryManager createBeneficiaryManager(String name, String contactInfo, String password);

    List<User> listUsers();

    User deactivateUser(Long userId);

    User reactivateUser(Long userId);

    AdminSummary getSummary();
}
