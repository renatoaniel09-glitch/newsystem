package com.library;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public class DbConfig {
    private static final Path CONFIG = Paths.get("config", "db.properties");
    private static final Properties P = new Properties();

    static {
        // defaults
        P.setProperty("db.url", "jdbc:postgresql://localhost:5432/librarydb");
        P.setProperty("db.user", "library_user");
        P.setProperty("db.password", "secret");
        // try to load override
        try {
            if (Files.exists(CONFIG)) {
                try (InputStream in = Files.newInputStream(CONFIG)) {
                    P.load(in);
                }
            } else {
                // try classpath resource
                try (InputStream in = DbConfig.class.getResourceAsStream("/config/db.properties")) {
                    if (in != null) P.load(in);
                } catch (Exception ignore) {}
            }
        } catch (IOException ignore) {}

        // environment overrides (useful for running the app on another machine)
        try {
            String envUrl = System.getenv("LIB_DB_URL");
            if (envUrl != null && !envUrl.trim().isEmpty()) {
                P.setProperty("db.url", envUrl.trim());
            }
            String envUser = System.getenv("LIB_DB_USER");
            if (envUser != null && !envUser.trim().isEmpty()) {
                P.setProperty("db.user", envUser.trim());
            }
            String envPass = System.getenv("LIB_DB_PASSWORD");
            if (envPass != null && !envPass.trim().isEmpty()) {
                P.setProperty("db.password", envPass.trim());
            }
        } catch (Exception ignore) {}
    }

    public static String getUrl() { return P.getProperty("db.url"); }
    public static String getUser() { return P.getProperty("db.user"); }
    public static String getPassword() { return P.getProperty("db.password"); }
}
