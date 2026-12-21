package com.nonprofit.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * A message the organization sent to one user, saved so it shows in their inbox.
 * The channel and destination record which communication strategy delivered it.
 * An announcement sent to everyone is saved as one Message per user, because each
 * user receives it through their own channel.
 */
@Entity
@Table(name = "messages")
public class Message {

    /** Kinds of message shown in the inbox filter. */
    public static final String PERSONAL = "PERSONAL";
    public static final String ANNOUNCEMENT = "ANNOUNCEMENT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "message_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @Column(name = "kind", nullable = false, length = 20)
    private String kind;

    @Column(name = "channel", nullable = false, length = 30)
    private String channel;

    @Column(name = "destination")
    private String destination;

    @Column(name = "content", nullable = false, length = 1000)
    private String content;

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;

    /** Who an announcement was addressed to, e.g. "VOLUNTEERS" (null for personal messages). */
    @Column(name = "audience", length = 30)
    private String audience;

    public Message() {
    }

    public Message(User recipient, String kind, String channel, String destination, String content) {
        this(recipient, kind, channel, destination, content, null, LocalDateTime.now());
    }

    /** Used for announcements: every copy shares the same audience and time. */
    public Message(User recipient, String kind, String channel, String destination, String content,
                   String audience, LocalDateTime sentAt) {
        this.recipient = recipient;
        this.kind = kind;
        this.channel = channel;
        this.destination = destination;
        this.content = content;
        this.audience = audience;
        this.sentAt = sentAt;
    }

    public Long getId() {
        return id;
    }

    public User getRecipient() {
        return recipient;
    }

    public String getKind() {
        return kind;
    }

    public boolean isAnnouncement() {
        return ANNOUNCEMENT.equals(kind);
    }

    public String getChannel() {
        return channel;
    }

    public String getDestination() {
        return destination;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public String getAudience() {
        return audience;
    }
}
