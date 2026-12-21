package com.nonprofit.pattern.strategy;

import com.nonprofit.model.User;

/**
 * Concrete Strategy: sends the message to the user by email.
 * (Simulated: prints to the console instead of calling a real mail server.)
 */
public class EmailCommunication implements ICommunication {

    @Override
    public void send(String message, User user) {
        System.out.println("[EMAIL] To: " + getDestination(user)
                + " | Dear " + user.getName() + ", " + message);
    }

    @Override
    public String getChannelName() {
        return "Email";
    }

    @Override
    public String getDestination(User user) {
        return user.getContactInfo();
    }
}
