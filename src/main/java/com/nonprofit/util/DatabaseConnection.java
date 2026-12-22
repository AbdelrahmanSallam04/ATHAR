package com.nonprofit.util;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

/**
 * Singleton: the one connection to the database for the whole application.
 * Building a Hibernate SessionFactory is expensive and it is meant to be
 * created once, so the constructor is private and every client goes through
 * getInstance(). Clients only ask for sessions; the SessionFactory stays inside.
 *
 * The constructor reads db/.env into Java system properties, so they resolve
 * in hibernate.cfg.xml and the rest of the app can read them.
 */
public final class DatabaseConnection {

    private static DatabaseConnection instance;

    private final SessionFactory sessionFactory;

    private DatabaseConnection() {
        // 1. Load db/.env into Java System Properties using pure standard Java
        loadEnvFile();

        // 2. Build the SessionFactory using hibernate.cfg.xml
        try {
            sessionFactory = new Configuration().configure().buildSessionFactory();
        } catch (Exception ex) {
            System.err.println("Initial SessionFactory creation failed: " + ex.getMessage());
            throw new IllegalStateException("Could not connect to the database", ex);
        }
    }

    /**
     * Returns the single instance, creating it on the first call.
     * If creation fails, the next call tries again.
     */
    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection();
        }
        return instance;
    }

    /** Opens a new session; the caller closes it (try-with-resources). */
    public Session openSession() {
        return sessionFactory.openSession();
    }

    /**
     * Reads key=value pairs from db/.env and sets them as Java System Properties.
     */
    private static void loadEnvFile() {
        File envFile = findEnvFile();
        if (envFile == null) {
            System.err.println("Warning: db/.env not found (working directory: "
                    + System.getProperty("user.dir") + ")");
            return;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(envFile))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                // Skip empty lines and comment lines
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int eqIdx = line.indexOf('=');
                if (eqIdx > 0) {
                    String key = line.substring(0, eqIdx).trim();
                    String value = line.substring(eqIdx + 1).trim();

                    // Strip optional quotes
                    if ((value.startsWith("\"") && value.endsWith("\"")) ||
                        (value.startsWith("'") && value.endsWith("'"))) {
                        value = value.substring(1, value.length() - 1);
                    }

                    System.setProperty(key, value);
                }
            }
        } catch (Exception e) {
            System.err.println("Warning: Could not read .env file: " + e.getMessage());
        }
    }

    /**
     * Finds db/.env (or .env) by walking up from the compiled classes folder,
     * then from the working directory, so the app runs from any folder.
     */
    private static File findEnvFile() {
        File[] starts = new File[2];
        try {
            starts[0] = new File(DatabaseConnection.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
        } catch (Exception ignored) {
        }
        starts[1] = new File(System.getProperty("user.dir"));

        for (File start : starts) {
            for (File dir = start; dir != null; dir = dir.getParentFile()) {
                File candidate = new File(dir, "db/.env");
                if (candidate.isFile()) {
                    return candidate;
                }
                candidate = new File(dir, ".env");
                if (candidate.isFile()) {
                    return candidate;
                }
            }
        }
        return null;
    }

    /**
     * Closes the connection when the app exits. Static so that exiting
     * does not open a connection that was never made.
     */
    public static synchronized void shutdown() {
        if (instance != null && !instance.sessionFactory.isClosed()) {
            instance.sessionFactory.close();
        }
        instance = null;
    }
}
