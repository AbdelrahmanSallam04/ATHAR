package com.nonprofit.pattern.strategy;

import com.nonprofit.model.User;

/**
 * Concrete Strategy: sends the message to the user as an SMS.
 * (Simulated: prints to the console instead of calling a real SMS gateway.)
 */
public class SMSCommunication implements ICommunication {

    @Override
    public void send(String message, User user) {
        System.out.println("[SMS] To: " + getDestination(user) + " | " + message);
    }

    @Override
    public String getChannelName() {
        return "SMS";
    }

    @Override
    public String getDestination(User user) {
        return user.getContactInfo();
    }
}
