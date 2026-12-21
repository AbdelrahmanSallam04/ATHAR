package com.nonprofit.pattern.observer;

import com.nonprofit.model.Event;
import com.nonprofit.service.CommunicationService;
import com.nonprofit.service.CommunicationService.Audience;

import java.text.SimpleDateFormat;

/**
 * Concrete Observer 
 * Attached to every event as its post observer. When the event notifies its post
 * observers (on create, publish or cancel), this creates an AnnouncementPost and
 * broadcasts it to its audience (volunteers, or volunteers and donors). Each recipient
 * gets it through their own communication strategy (Email / SMS / Social media) and it
 * appears in their inbox as an announcement. Managers never receive it.
 */
public class AnnouncementPostObserver implements IEventObserver {

    private final CommunicationService communicationService;
    private final Audience audience;

    public AnnouncementPostObserver(Audience audience) {
        this(new CommunicationService(), audience);
    }

    public AnnouncementPostObserver(CommunicationService communicationService, Audience audience) {
        this.communicationService = communicationService;
        this.audience = audience;
    }

    @Override
    public void update(Event event, String message) {
        AnnouncementPost post = createPost(event, message);
        communicationService.broadcast(post.getContent(), audience);
    }

    public Audience getAudience() {
        return audience;
    }

    public AnnouncementPost createPost(Event event, String message) {
        StringBuilder content = new StringBuilder(event.getName()).append(": ").append(message);
        if (event.getDate() != null || event.getLocation() != null) {
            content.append(" (");
            if (event.getDate() != null) {
                content.append(new SimpleDateFormat("MMM d, yyyy HH:mm").format(event.getDate()));
            }
            if (event.getDate() != null && event.getLocation() != null) {
                content.append(", ");
            }
            if (event.getLocation() != null) {
                content.append(event.getLocation());
            }
            content.append(")");
        }
        return new AnnouncementPost(content.toString(), event);
    }
}
