package com.library;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public class AppSettings {
    private static final Path CONFIG_PATH = Paths.get("config", "library.properties");
    private static AppSettings instance;

    private final Properties props = new Properties();

    private AppSettings() {
        // defaults
        props.setProperty("library.name", "My Library");
        props.setProperty("library.address", "");
        props.setProperty("circulation.defaultLoanDays", "7");
        props.setProperty("circulation.perDayRate", "10.00");
        props.setProperty("payments.currency", "PHP");
        props.setProperty("notifications.enabled", "true");
        props.setProperty("notifications.pollSeconds", "15");
        load();
    }

    public static synchronized AppSettings get() {
        if (instance == null) instance = new AppSettings();
        return instance;
    }

    public synchronized void load() {
        try {
            if (Files.exists(CONFIG_PATH)) {
                try (InputStream in = Files.newInputStream(CONFIG_PATH)) {
                    props.load(in);
                }
            }
        } catch (IOException ignore) {}
    }

    public synchronized void save() throws IOException {
        Path dir = CONFIG_PATH.getParent();
        if (dir != null && !Files.exists(dir)) Files.createDirectories(dir);
        try (OutputStream out = Files.newOutputStream(CONFIG_PATH)) {
            props.store(out, "Library settings");
        }
    }

    public String get(String key) { return props.getProperty(key); }
    public String get(String key, String def) { return props.getProperty(key, def); }
    public void set(String key, String value) { props.setProperty(key, value == null ? "" : value); }

    // Convenience getters/setters
    public String getLibraryName() { return get("library.name", "My Library"); }
    public void setLibraryName(String v) { set("library.name", v); }

    public String getLibraryAddress() { return get("library.address", ""); }
    public void setLibraryAddress(String v) { set("library.address", v); }

    public int getDefaultLoanDays() { try { return Integer.parseInt(get("circulation.defaultLoanDays", "7")); } catch (Exception e) { return 7; } }
    public void setDefaultLoanDays(int d) { set("circulation.defaultLoanDays", String.valueOf(d)); }

    public String getPerDayRate() { return get("circulation.perDayRate", "10.00"); }
    public void setPerDayRate(String v) { set("circulation.perDayRate", v); }

    public String getCurrency() { return get("payments.currency", "PHP"); }
    public void setCurrency(String v) { set("payments.currency", v); }

    public boolean isNotificationsEnabled() { return "true".equalsIgnoreCase(get("notifications.enabled", "true")); }
    public void setNotificationsEnabled(boolean b) { set("notifications.enabled", b ? "true" : "false"); }

    public int getNotificationPollSeconds() { try { return Integer.parseInt(get("notifications.pollSeconds", "15")); } catch (Exception e) { return 15; } }
    public void setNotificationPollSeconds(int s) { set("notifications.pollSeconds", String.valueOf(s)); }
}
