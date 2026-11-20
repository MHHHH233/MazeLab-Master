package com.mazelab;

import javafx.application.Platform;

/**
 * Headless test initialization helper for JavaFX runtime toolkit.
 */
public final class JavaFxTestSupport {

    private static volatile boolean initialized = false;

    private JavaFxTestSupport() {
    }

    /**
     * Ensures that the JavaFX Application Platform is booted before running headless JavaFX tests.
     */
    public static synchronized void ensurePlatformInitialized() {
        if (!initialized) {
            try {
                Platform.startup(() -> {});
            } catch (IllegalStateException ignored) {
                // Platform was already started
            }
            initialized = true;
        }
    }
}
