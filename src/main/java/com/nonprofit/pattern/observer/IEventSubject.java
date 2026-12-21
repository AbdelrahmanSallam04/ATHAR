package com.nonprofit.pattern.observer;

/**
 * Subject interface of the Observer pattern (UML: IEventSubject).
 * Implemented by Event (the concrete subject). It keeps three groups of observers:
 *  - attendees: users registered for the event
 *  - acceptedVolunteers: volunteers whose application was approved
 *  - postObservers: announcers such as AnnouncementPostObserver, which post to an audience
 */
public interface IEventSubject {

    void addAttendee(IEventObserver observer);

    void addAcceptedVolunteer(IEventObserver observer);

    void addPostObserver(IEventObserver observer);

    /** Removes the observer from every group. */
    void removeObserver(IEventObserver observer);

    void notifyAttendees(String message);

    void notifyAcceptedVolunteers(String message);

    void notifyPostObservers(String message);

    /** Notifies every observer of the event once (e.g. when it is cancelled). */
    void notifyAll(String message);
}
