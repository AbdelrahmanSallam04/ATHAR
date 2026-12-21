package com.nonprofit.pattern.observer;

import com.nonprofit.model.Event;

/**
 * Observer interface (UML: IEventObserver).
 * An Event (the subject) calls update() on its observers when something happens to it,
 * e.g. it is published, started or cancelled.
 * Implemented by User (attendees and accepted volunteers) and AnnouncementPostObserver.
 */
public interface IEventObserver {
    void update(Event event, String message);
}
