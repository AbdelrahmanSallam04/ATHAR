package com.nonprofit.pattern.strategy;

import com.nonprofit.model.User;

/**
 * Strategy interface for communication mechanisms as defined in the UML Diagram.
 * Concrete strategies: EmailCommunication, SMSCommunication, SocialMediaCommunication.
 * Each User saves a preference (EMAIL / SMS / SOCIAL_MEDIA); User.getCommunicationStrategy()
 * builds the matching strategy and user.notify(message) delegates to it, so the sender never
 * needs to know which channel is used.
 */
public interface ICommunication {

    /** Delivers the message to the user through this channel. */
    void send(String message, User user);

    /** Display name of the channel, e.g. "Email" (shown in the user's inbox). */
    String getChannelName();

    /** Where this channel delivers to for the given user, e.g. their email address. */
    String getDestination(User user);
}
