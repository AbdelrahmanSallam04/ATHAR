package com.nonprofit.pattern.proxy;

import com.nonprofit.model.Admin;
import com.nonprofit.model.BeneficiaryManager;
import com.nonprofit.model.EventManager;
import com.nonprofit.model.User;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.repository.EventRepository;
import com.nonprofit.repository.MoneyDonationRepository;
import com.nonprofit.repository.UserRepository;
import com.nonprofit.service.AuthService;
import com.nonprofit.util.SecurityUtil;

import java.util.List;

/**
 * Proxy pattern (Real Subject): does the admin work and nothing else. It holds no security
 * checks: the AdminServiceProxy in front of it decides who may call it.
 */
public class AdminService implements IAdminService {

    private final UserRepository userRepository;
    private final AuthService authService;
    private final MoneyDonationRepository donationRepository;
    private final EventRepository eventRepository;

    public AdminService() {
        this(new UserRepository(), new MoneyDonationRepository(), new EventRepository());
    }

    public AdminService(UserRepository userRepository, MoneyDonationRepository donationRepository,
                        EventRepository eventRepository) {
        this.userRepository = userRepository;
        this.authService = new AuthService(userRepository);
        this.donationRepository = donationRepository;
        this.eventRepository = eventRepository;
    }

    @Override
    public EventManager createEventManager(String name, String contactInfo, String password) {
        String contact = authService.checkNewAccount(name, contactInfo, password);
        EventManager manager = new EventManager(name.trim(), contact, SecurityUtil.hashPassword(password));
        userRepository.save(manager);
        return manager;
    }

    @Override
    public BeneficiaryManager createBeneficiaryManager(String name, String contactInfo, String password) {
        String contact = authService.checkNewAccount(name, contactInfo, password);
        BeneficiaryManager manager = new BeneficiaryManager(name.trim(), contact, SecurityUtil.hashPassword(password));
        userRepository.save(manager);
        return manager;
    }

    @Override
    public List<User> listUsers() {
        return userRepository.findAll();
    }

    @Override
    public User deactivateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("This account could not be found."));
        // There must always be an admin who can sign in, so admin accounts stay active
        if (user instanceof Admin) {
            throw new IllegalStateException("Administrator accounts can't be deactivated.");
        }
        return userRepository.updateActive(userId, false);
    }

    @Override
    public User reactivateUser(Long userId) {
        return userRepository.updateActive(userId, true);
    }

    @Override
    public AdminSummary getSummary() {
        List<User> users = userRepository.findAll();
        int deactivated = (int) users.stream().filter(user -> !user.isActive()).count();
        int eventManagers = (int) users.stream().filter(user -> user instanceof EventManager).count();
        int beneficiaryManagers = (int) users.stream().filter(user -> user instanceof BeneficiaryManager).count();
        return new AdminSummary(users.size(), deactivated, eventManagers, beneficiaryManagers,
                donationRepository.totalDonated(),
                eventRepository.countAll(), eventRepository.countByStatus(EventStatus.OPEN));
    }
}
