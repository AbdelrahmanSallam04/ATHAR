package com.nonprofit.service;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Checks for event reminders at sign-in and every 30 minutes after that.
 * shortcut: reminders only go out while someone has the app open; move this to a server if ATHAR gets one.
 */
public final class EventReminders {

    private static final ScheduledExecutorService WORKER = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "event-reminders");
        thread.setDaemon(true);
        return thread;
    });
    private static ScheduledFuture<?> checks;

    private EventReminders() {
    }

    /** Called at every sign-in: checks now and restarts the 30 minutes. */
    public static synchronized void start() {
        if (checks != null) {
            checks.cancel(false);
        }
        checks = WORKER.scheduleWithFixedDelay(EventReminders::check, 0, 30, TimeUnit.MINUTES);
    }

    private static void check() {
        try {
            new EventService().sendDueReminders();
        } catch (Throwable t) { // an error here would silently stop the later checks
            System.err.println("Event reminders could not be checked: " + t.getMessage());
        }
    }
}
