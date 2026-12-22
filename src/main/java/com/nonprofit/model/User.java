package com.nonprofit.model;

import com.nonprofit.pattern.observer.IEventObserver;
import com.nonprofit.pattern.strategy.EmailCommunication;
import com.nonprofit.service.CommunicationService;
import com.nonprofit.pattern.strategy.ICommunication;
import com.nonprofit.pattern.strategy.SMSCommunication;
import com.nonprofit.pattern.strategy.SocialMediaCommunication;
import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import java.util.ArrayList;
import java.util.List;

/**
 * Abstract base User entity representing any registered user in the ATHAR system.
 * Uses JOINED inheritance mapping so each role subclass maintains its own table.
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class User implements IEventObserver {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    protected Long id;

    @Column(name = "name", nullable = false)
    protected String name;

    @Column(name = "contact_info", nullable = false, unique = true)
    protected String contactInfo;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "role")
    private String role = "DONOR";

    /** False once an admin deactivates the account: the user can no longer sign in, nothing is deleted. */
    @Column(name = "active")
    @ColumnDefault("true")
    private Boolean active = true;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    protected List<Address> savedAddresses = new ArrayList<>();

    public static final String COMM_EMAIL = "EMAIL";
    public static final String COMM_SMS = "SMS";
    public static final String COMM_SOCIAL_MEDIA = "SOCIAL_MEDIA";

    /** How the user wants to be contacted: EMAIL, SMS or SOCIAL_MEDIA (saved in the database). */
    @Column(name = "communication_preference", length = 20)
    private String communicationPreference = COMM_EMAIL;

    /** Strategy object built from communicationPreference (not saved in the database). */
    @Transient
    private ICommunication communicationStrategy;

    public User() {
    }

    public User(String name, String contactInfo) {
        this(name, contactInfo, null, "DONOR");
    }

    public User(String name, String contactInfo, String passwordHash, String role) {
        this.name = name;
        this.contactInfo = contactInfo;
        this.passwordHash = passwordHash;
        this.role = role != null ? role : "DONOR";
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    /**
     * Alias for getId() for backward compatibility.
     */
    public Long getUserId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getContactInfo() {
        return contactInfo;
    }

    public void setContactInfo(String contactInfo) {
        this.contactInfo = contactInfo;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    /** Accounts created before this column existed count as active. */
    public boolean isActive() {
        return active == null || active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public void addAddress(Address address) {
        address.setUser(this);
        savedAddresses.add(address);
    }

    public List<Address> getSavedAddresses() {
        return savedAddresses;
    }

    public void setSavedAddresses(List<Address> savedAddresses) {
        this.savedAddresses = savedAddresses;
    }

    /** Saved preference; users created before this column existed default to EMAIL. */
    public String getCommunicationPreference() {
        return communicationPreference == null ? COMM_EMAIL : communicationPreference;
    }

    /** Changes the preference; the matching strategy is rebuilt on the next notify(). */
    public void setCommunicationPreference(String communicationPreference) {
        this.communicationPreference = communicationPreference;
        this.communicationStrategy = null;
    }

    /** Strategy pattern: picks the concrete communication strategy for the saved preference. */
    public ICommunication getCommunicationStrategy() {
        if (communicationStrategy == null) {
            communicationStrategy = switch (getCommunicationPreference()) {
                case COMM_SMS -> new SMSCommunication();
                case COMM_SOCIAL_MEDIA -> new SocialMediaCommunication();
                default -> new EmailCommunication();
            };
        }
        return communicationStrategy;
    }

    /**
     * UML defined notification method. Delegates to the user's communication strategy,
     * without knowing whether it is email, SMS or social media.
     */
    public void notify(String message) {
        getCommunicationStrategy().send(message, this);
    }

    /**
     * Observer (UML: User implements IEventObserver). Called by an Event this user attends or
     * volunteers for. Observer decides WHO is told; the Strategy decides HOW: the message goes
     * through the user's chosen channel and is saved to their inbox on the Communications page.
     */
    @Override
    public void update(Event event, String message) {
        new CommunicationService().notifyUser(this, event.getName() + ": " + message);
    }
}
