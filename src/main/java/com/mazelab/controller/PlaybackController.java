package com.mazelab.controller;

import com.mazelab.event.EventType;
import com.mazelab.event.SearchEvent;
import com.mazelab.view.MazeCanvas;
import javafx.animation.AnimationTimer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Manages the offline replay of pre-recorded SearchEvents on the MazeCanvas
 * without re-running the search algorithm.
 *
 * Provides a deterministic state machine: IDLE, PLAYING, PAUSED, COMPLETED.
 * Features: Play, Pause, Step Forward, Reset, Speed Regulation, and Deferred Path Reveal.
 */
public class PlaybackController {

    /**
     * Discrete lifecycle states of the playback engine.
     */
    public enum PlaybackState {
        IDLE,
        PLAYING,
        PAUSED,
        COMPLETED
    }

    public static final double DEFAULT_SPEED = 20.0;
    public static final double MIN_SPEED = 1.0;
    public static final double MAX_SPEED = 100.0;

    private final MazeCanvas canvas;
    private final List<SearchEvent> events = new ArrayList<>();

    private PlaybackState state = PlaybackState.IDLE;
    private int currentStep = 0;
    private double speed = DEFAULT_SPEED;

    private AnimationTimer animationTimer;
    private long lastFrameTime = 0;
    private double stepAccumulator = 0.0;

    // Callbacks for UI updates
    private Runnable onStateChangedCallback;
    private Consumer<Integer> onStepChangedCallback;
    private Runnable onCompletedCallback;

    /**
     * Constructs a PlaybackController associated with the specified MazeCanvas.
     *
     * @param canvas the target canvas for visualization overlays (can be null for headless testing)
     */
    public PlaybackController(MazeCanvas canvas) {
        this.canvas = canvas;
    }

    /**
     * Replaces the recorded event sequence and resets the playback state to IDLE.
     * Aborts any currently active animation and clears canvas overlays.
     *
     * @param newEvents the sequence of SearchEvents to replay
     */
    public void setEvents(List<SearchEvent> newEvents) {
        stopAnimationTimer();
        this.events.clear();
        if (newEvents != null) {
            this.events.addAll(newEvents);
        }
        this.currentStep = 0;
        this.stepAccumulator = 0.0;
        this.lastFrameTime = 0;
        this.state = PlaybackState.IDLE;

        if (canvas != null) {
            canvas.clearOverlay();
        }

        notifyStepChanged();
        notifyStateChanged();
    }

    /**
     * Starts or resumes playback of recorded events.
     * If previously completed, automatically rewinds to step 0 before playing.
     */
    public void play() {
        if (events.isEmpty()) {
            state = PlaybackState.IDLE;
            notifyStateChanged();
            return;
        }

        if (state == PlaybackState.COMPLETED || currentStep >= events.size()) {
            currentStep = 0;
            stepAccumulator = 0.0;
            lastFrameTime = 0;
            if (canvas != null) {
                canvas.clearOverlay();
            }
            notifyStepChanged();
        }

        state = PlaybackState.PLAYING;
        notifyStateChanged();

        lastFrameTime = 0;
        stepAccumulator = 0.0;

        startAnimationTimer();
    }

    /**
     * Pauses active playback, preserving current event pointer.
     */
    public void pause() {
        stopAnimationTimer();
        if (state == PlaybackState.PLAYING) {
            state = PlaybackState.PAUSED;
            notifyStateChanged();
        }
    }

    /**
     * Advances playback by a single discrete event.
     * Pauses playback if currently playing.
     */
    public void step() {
        if (events.isEmpty()) {
            return;
        }

        if (state == PlaybackState.PLAYING) {
            stopAnimationTimer();
            state = PlaybackState.PAUSED;
        }

        if (currentStep < events.size()) {
            applyNextEvent();
            if (currentStep >= events.size()) {
                state = PlaybackState.COMPLETED;
                notifyStateChanged();
                notifyCompleted();
            } else if (state == PlaybackState.IDLE) {
                state = PlaybackState.PAUSED;
                notifyStateChanged();
            }
        } else {
            if (state != PlaybackState.COMPLETED) {
                state = PlaybackState.COMPLETED;
                notifyStateChanged();
                notifyCompleted();
            }
        }
    }

    /**
     * Advances playback by a batch of events synchronously.
     *
     * @param count number of events to advance
     */
    public void playBatch(int count) {
        if (events.isEmpty() || count <= 0) {
            return;
        }
        for (int i = 0; i < count && currentStep < events.size(); i++) {
            applyNextEvent();
        }
        if (currentStep >= events.size()) {
            state = PlaybackState.COMPLETED;
            stopAnimationTimer();
            notifyStateChanged();
            notifyCompleted();
        }
    }

    /**
     * Fast-forwards to the end of the event sequence.
     */
    public void playToEnd() {
        playBatch(events.size() - currentStep);
    }

    /**
     * Seeks directly to the target step in the recorded event sequence.
     * Reconstructs the canvas state up to that point.
     *
     * @param targetStep index between 0 and events.size()
     */
    public void seekToStep(int targetStep) {
        if (events.isEmpty()) {
            return;
        }
        stopAnimationTimer();
        int bounded = Math.max(0, Math.min(targetStep, events.size()));
        this.currentStep = 0;
        this.stepAccumulator = 0.0;
        this.lastFrameTime = 0;

        if (canvas != null) {
            canvas.clearOverlay();
        }

        for (int i = 0; i < bounded; i++) {
            applyNextEvent();
        }

        if (currentStep >= events.size()) {
            state = PlaybackState.COMPLETED;
            notifyCompleted();
        } else if (currentStep > 0) {
            state = PlaybackState.PAUSED;
        } else {
            state = PlaybackState.IDLE;
        }

        notifyStepChanged();
        notifyStateChanged();
    }

    /**
     * Rewinds playback to step 0 and clears all canvas overlays, returning to IDLE.
     */
    public void reset() {
        stopAnimationTimer();
        currentStep = 0;
        stepAccumulator = 0.0;
        lastFrameTime = 0;
        state = PlaybackState.IDLE;

        if (canvas != null) {
            canvas.clearOverlay();
        }

        notifyStepChanged();
        notifyStateChanged();
    }

    /**
     * Updates playback speed in events per second / tick rate.
     *
     * @param speed playback rate factor (clamped to positive values)
     */
    public void setSpeed(double speed) {
        if (!Double.isFinite(speed)) {
            this.speed = DEFAULT_SPEED;
        } else {
            this.speed = Math.max(0.1, speed);
        }
    }

    /**
     * Computes the target events per second for the current speed setting.
     *
     * @return events to process per second
     */
    public double getStepsPerSecond() {
        // Smooth non-linear curve: speed 1 -> 2/s, speed 20 -> ~50/s, speed 50 -> ~250/s, speed 100 -> ~1000/s
        return Math.max(1.0, speed * speed / 10.0 + speed * 1.5);
    }

    // --- Animation Handling ---

    private void onAnimationFrame(long now) {
        if (state != PlaybackState.PLAYING) {
            return;
        }

        if (lastFrameTime <= 0) {
            lastFrameTime = now;
            return;
        }

        double deltaSeconds = (now - lastFrameTime) / 1_000_000_000.0;
        lastFrameTime = now;

        // Clamp delta to avoid huge jumps on frame stutter
        if (deltaSeconds > 0.1) {
            deltaSeconds = 0.1;
        }

        stepAccumulator += deltaSeconds * getStepsPerSecond();
        int stepsToTake = (int) stepAccumulator;

        if (stepsToTake > 0) {
            stepAccumulator -= stepsToTake;
            for (int i = 0; i < stepsToTake && currentStep < events.size(); i++) {
                applyNextEvent();
            }

            if (currentStep >= events.size()) {
                state = PlaybackState.COMPLETED;
                stopAnimationTimer();
                notifyStateChanged();
                notifyCompleted();
            }
        }
    }

    private void applyNextEvent() {
        SearchEvent event = events.get(currentStep);
        currentStep++;

        if (canvas != null) {
            switch (event.type()) {
                case FRONTIER_ADDED -> {
                    if (event.position() != null) {
                        canvas.markFrontier(event.position());
                    }
                }
                case CELL_EXPLORED -> {
                    if (event.position() != null) {
                        canvas.markExplored(event.position());
                    }
                }
                case PATH_FOUND -> {
                    // Deferred reveal: only rendered when PATH_FOUND event is reached
                    if (event.path() != null) {
                        canvas.drawPath(event.path());
                    }
                }
                case NO_PATH_FOUND -> {
                    // Search completed without path; canvas overlays remain as explored
                }
            }
        }

        notifyStepChanged();
    }

    private void startAnimationTimer() {
        if (animationTimer == null) {
            try {
                animationTimer = new AnimationTimer() {
                    @Override
                    public void handle(long now) {
                        onAnimationFrame(now);
                    }
                };
            } catch (Exception e) {
                // Headless fallback
                animationTimer = null;
            }
        }
        if (animationTimer != null) {
            animationTimer.start();
        }
    }

    private void stopAnimationTimer() {
        if (animationTimer != null) {
            try {
                animationTimer.stop();
            } catch (Exception ignored) {
            }
        }
    }

    // --- Observer Notification Helpers ---

    private void notifyStateChanged() {
        if (onStateChangedCallback != null) {
            onStateChangedCallback.run();
        }
    }

    private void notifyStepChanged() {
        if (onStepChangedCallback != null) {
            onStepChangedCallback.accept(currentStep);
        }
    }

    private void notifyCompleted() {
        if (onCompletedCallback != null) {
            onCompletedCallback.run();
        }
    }

    // --- Listener Registration ---

    public void setOnStateChanged(Runnable callback) {
        this.onStateChangedCallback = callback;
    }

    public void setOnStepChanged(Consumer<Integer> callback) {
        this.onStepChangedCallback = callback;
    }

    public void setOnCompleted(Runnable callback) {
        this.onCompletedCallback = callback;
    }

    // --- Accessors ---

    public PlaybackState getState() {
        return state;
    }

    public int getCurrentStep() {
        return currentStep;
    }

    public int getTotalSteps() {
        return events.size();
    }

    public double getSpeed() {
        return speed;
    }

    public List<SearchEvent> getEvents() {
        return Collections.unmodifiableList(events);
    }

    public MazeCanvas getCanvas() {
        return canvas;
    }
}
