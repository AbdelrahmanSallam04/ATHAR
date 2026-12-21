package com.nonprofit.pattern.strategy;

import com.nonprofit.model.User;

/**
 * Concrete Strategy: reaches the user through social media (direct message / mention).
 * (Simulated: prints to the console instead of calling a real social media API.)
 */
public class SocialMediaCommunication implements ICommunication {

    @Override
    public void send(String message, User user) {
        System.out.println("[SOCIAL MEDIA] " + getDestination(user) + " | " + message);
    }

    @Override
    public String getChannelName() {
        return "Social media";
    }

    @Override
    public String getDestination(User user) {
        return "@" + user.getName().replace(" ", "");
    }
}
