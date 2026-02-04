package com.library;

import javax.swing.SwingUtilities;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Minimal event hub for cross-panel UI refreshes.
 * Panels live for the app lifetime, so a simple static listener list is fine.
 */
final class AppEvents {
    private AppEvents() {
    }

    private static final CopyOnWriteArrayList<Runnable> accessionChangedListeners = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<Runnable> auditChangedListeners = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<java.util.function.Consumer<String>> navigationListeners = new CopyOnWriteArrayList<>();

    static void addAccessionChangedListener(Runnable listener) {
        if (listener == null) return;
        accessionChangedListeners.add(listener);
    }

    static void fireAccessionChanged() {
        // Ensure UI updates happen on the EDT.
        SwingUtilities.invokeLater(() -> {
            for (Runnable r : accessionChangedListeners) {
                try {
                    r.run();
                } catch (Exception ignored) {
                    // best-effort: one bad listener should not break others
                }
            }
        });
    }

    static void addAuditChangedListener(Runnable listener) {
        if (listener == null) return;
        auditChangedListeners.add(listener);
    }

    static void fireAuditChanged() {
        SwingUtilities.invokeLater(() -> {
            for (Runnable r : auditChangedListeners) {
                try {
                    r.run();
                } catch (Exception ignored) {
                    // best-effort
                }
            }
        });
    }

    static void addNavigationListener(java.util.function.Consumer<String> listener) {
        if (listener == null) return;
        navigationListeners.add(listener);
    }

    static void fireNavigate(String target) {
        if (target == null) return;
        SwingUtilities.invokeLater(() -> {
            for (java.util.function.Consumer<String> c : navigationListeners) {
                try {
                    c.accept(target);
                } catch (Exception ignored) {
                }
            }
        });
    }
}
