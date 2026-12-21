package com.nonprofit.service;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.Donor;
import com.nonprofit.model.Message;
import com.nonprofit.model.User;
import com.nonprofit.model.Volunteer;
import com.nonprofit.pattern.strategy.ICommunication;
import com.nonprofit.repository.MessageRepository;
import com.nonprofit.repository.UserRepository;
import com.nonprofit.util.UserSession;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Communication module: the organization sends messages, users only receive them.
 * Every message goes through the recipient's own strategy (Email / SMS / Social media),
 * then is saved so it appears in their inbox on the Communications page.
 */
public class CommunicationService {

    /**
     * Who an announcement goes to. Only volunteers, donors and beneficiaries ever receive
     * announcements; managers and admins do not.
     */
    public enum Audience {
        VOLUNTEERS("Volunteers", Set.of("VOLUNTEER"), List.of(Volunteer.class)),
        VOLUNTEERS_AND_DONORS("Volunteers & donors", Set.of("VOLUNTEER", "DONOR"),
                List.of(Volunteer.class, Donor.class)),
        BENEFICIARIES("Beneficiaries", Set.of("BENEFICIARY"), List.of(Beneficiary.class));

        private final String label;
        private final Set<String> roles;
        private final List<Class<? extends User>> accountTypes;

        Audience(String label, Set<String> roles, List<Class<? extends User>> accountTypes) {
            this.label = label;
            this.roles = roles;
            this.accountTypes = accountTypes;
        }

        /** Account types (entity classes) that receive this audience's announcements. */
        public List<Class<? extends User>> getAccountTypes() {
            return accountTypes;
        }

        public String getLabel() {
            return label;
        }

        public Set<String> getRoles() {
            return roles;
        }

        /** Label for a value saved in the messages table (older announcements have none). */
        public static String labelOf(String saved) {
            for (Audience audience : values()) {
                if (audience.name().equals(saved)) {
                    return audience.label;
                }
            }
            return "All users";
        }
    }

    /** Audiences each role may post to (first one is the default). Other roles cannot post. */
    private static final Map<String, List<Audience>> AUDIENCES_BY_ROLE = Map.of(
            "EVENT_MANAGER", List.of(Audience.VOLUNTEERS, Audience.VOLUNTEERS_AND_DONORS),
            "BENEFICIARY_MANAGER", List.of(Audience.BENEFICIARIES),
            "ADMIN", List.of(Audience.VOLUNTEERS_AND_DONORS));

    /** One announcement as listed on the manager's Announcements page. */
    public record SentAnnouncement(String content, String audienceLabel, LocalDateTime sentAt, long recipients) {
    }

    private final UserRepository userRepository;
    private final MessageRepository messageRepository;

    public CommunicationService() {
        this(new UserRepository(), new MessageRepository());
    }

    public CommunicationService(UserRepository userRepository, MessageRepository messageRepository) {
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
    }

    // ---------- Sending ----------

    /**
     * Sends a personal message to one user, e.g. a donation thank-you.
     * Never throws: a message that fails must not undo the action that triggered it.
     */
    public void notifyUser(User user, String text) {
        if (user == null || user.getId() == null) {
            return; // not a saved user, nobody to deliver to
        }
        try {
            messageRepository.saveAll(List.of(deliver(user, text, Message.PERSONAL)));
        } catch (RuntimeException e) {
            System.err.println("Could not send message to user " + user.getId() + ": " + e.getMessage());
        }
    }

    /**
     * Sends one announcement to every user in the audience (volunteers, or volunteers and
     * donors). Each user receives it through their own strategy, so the same text goes out
     * as email, SMS or a social media mention. Called by AnnouncementPostObserver for events.
     *
     * @return how many users received it
     */
    public int broadcast(String text, Audience audience) {
        LocalDateTime sentAt = LocalDateTime.now();
        List<Message> messages = new ArrayList<>();
        for (User user : userRepository.findRecipients(audience.getAccountTypes(), audience.getRoles())) {
            ICommunication strategy = user.getCommunicationStrategy();
            user.notify(text);
            messages.add(new Message(user, Message.ANNOUNCEMENT, strategy.getChannelName(),
                    strategy.getDestination(user), text, audience.name(), sentAt));
        }
        messageRepository.saveAll(messages);
        return messages.size();
    }

    /** Post written by an event manager (or admin) on the Announcements / Communications page. */
    public int sendAnnouncement(User sender, String text, Audience audience) {
        if (audience == null) {
            throw new IllegalArgumentException("Choose who should receive the post.");
        }
        if (!allowedAudiences(sender).contains(audience)) {
            throw new IllegalStateException("You can't send announcements to " + audience.getLabel().toLowerCase() + ".");
        }
        String content = text == null ? "" : text.trim();
        if (content.isEmpty()) {
            throw new IllegalArgumentException("Write the announcement before sending it.");
        }
        if (content.length() > 1000) {
            throw new IllegalArgumentException("Announcements can be at most 1000 characters.");
        }
        return broadcast(content, audience);
    }

    /** Audiences this user may post to; empty if they cannot post. */
    public List<Audience> allowedAudiences(User user) {
        if (user == null || user.getRole() == null) {
            return List.of();
        }
        return AUDIENCES_BY_ROLE.getOrDefault(user.getRole().toUpperCase(), List.of());
    }

    /** Announcements this manager's role sends (e.g. beneficiary posts for a beneficiary manager). */
    public List<SentAnnouncement> getSentAnnouncements(User manager) {
        Set<String> labels = new java.util.HashSet<>();
        for (Audience audience : allowedAudiences(manager)) {
            labels.add(audience.getLabel());
        }
        return getSentAnnouncements().stream()
                .filter(sent -> labels.contains(sent.audienceLabel()))
                .toList();
    }

    /** Announcements sent so far (posts and event announcements), newest first. */
    public List<SentAnnouncement> getSentAnnouncements() {
        // Each announcement is saved once per recipient: group the copies back into one entry
        // (same text and audience, sent within the same second).
        Map<String, SentAnnouncement> grouped = new LinkedHashMap<>();
        for (Object[] row : messageRepository.findRecentAnnouncementCopies(5000)) {
            String content = (String) row[0];
            String audience = (String) row[1];
            LocalDateTime sentAt = ((LocalDateTime) row[2]).truncatedTo(ChronoUnit.SECONDS);
            String key = content + '\u0000' + audience + '\u0000' + sentAt;
            SentAnnouncement previous = grouped.get(key);
            grouped.put(key, new SentAnnouncement(content, Audience.labelOf(audience), sentAt,
                    previous == null ? 1 : previous.recipients() + 1));
        }
        return new ArrayList<>(grouped.values());
    }

    /**
     * Strategy pattern: notify() hands the message to whichever strategy the user chose;
     * this method never checks which one it is.
     */
    private Message deliver(User user, String text, String kind) {
        ICommunication strategy = user.getCommunicationStrategy();
        user.notify(text);
        return new Message(user, kind, strategy.getChannelName(), strategy.getDestination(user), text);
    }

    // ---------- Preference ----------

    /** The logged-in user as stored in the database (with their saved preference), or null. */
    public User getCurrentUser() {
        User session = UserSession.getCurrentUser();
        if (session == null || session.getId() == null) {
            return null;
        }
        return userRepository.findById(session.getId()).orElse(null);
    }

    /**
     * Saves a new preference and confirms it through the newly chosen channel.
     * Also used by the Profile page, so both pages stay in step.
     */
    public User updatePreference(User user, String preference) {
        User updated = userRepository.updateCommunicationPreference(user.getId(), preference);
        User session = UserSession.getCurrentUser();
        if (session != null && updated.getId().equals(session.getId())) {
            session.setCommunicationPreference(preference);
        }
        notifyUser(updated, "You will now receive ATHAR updates by "
                + updated.getCommunicationStrategy().getChannelName() + ".");
        return updated;
    }

    // ---------- Inbox ----------

    public List<Message> getInbox(User user) {
        return messageRepository.findByRecipient(user.getId());
    }

    public boolean canSendAnnouncements(User user) {
        return !allowedAudiences(user).isEmpty();
    }
}
