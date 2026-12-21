package com.nonprofit.pattern.observer;

import com.nonprofit.model.Event;

/**
 * A public announcement about an event (UML: AnnouncementPost), created by
 * AnnouncementPostObserver and sent to every user.
 */
public class AnnouncementPost {

    private final String content;
    private final Event event;

    public AnnouncementPost(String content, Event event) {
        this.content = content;
        this.event = event;
    }

    public String getContent() {
        return content;
    }

    public Event getEvent() {
        return event;
    }
}
