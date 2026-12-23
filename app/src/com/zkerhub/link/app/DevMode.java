package com.zkerhub.link.app;

/**
 * The taps on the About version line that turn developer mode on (S140, S146 11). Pure Java: the caller passes the time
 * (elapsed real time, never the wall clock). A gap longer than {@code DEV_TAP_GAP_MS} starts the count again; once on, taps
 * only say so and never turn it off (the switch does that).
 */
final class DevMode {
    static final String NOTE = "Turning this off hides Car readings and all developer options below.";
    static final String KEEP_LABEL = "Keep the sign when the screen sleeps";
    static final String KEEP_NOTE = "For testing. Off: sleep ends the sign.";
    static final String KEEP_CHECKS_LABEL = "Keep screen tests while driving";
    static final String KEEP_CHECKS_NOTE = "For supervised testing only: screen checks keep running while the car moves.";
    static final String TEST_BUILDS_LABEL = "Include test builds";
    static final String TEST_BUILDS_NOTE = "Check for updates also offers pre-release builds.";
    static final String OFF_LABEL = "Developer mode";

    /** What one tap did: whether developer mode is now on, and the line to show under the version (empty for none). */
    static final class Result {
        final boolean turnedOn;
        final String hint;

        Result(boolean turnedOn, String hint) {
            this.turnedOn = turnedOn;
            this.hint = hint;
        }
    }

    private int taps;
    private long lastAt;

    Result tap(long nowMs, boolean alreadyOn) {
        if (alreadyOn) {
            return new Result(false, "Developer mode is already on. Its switch is on this page.");
        }
        taps = taps > 0 && nowMs - lastAt <= Theme.DEV_TAP_GAP_MS ? taps + 1 : 1;
        lastAt = nowMs;
        int left = Theme.DEV_TAPS - taps;
        if (left <= 0) {
            taps = 0;
            return new Result(true, "Developer mode is on: Car readings is on the home screen, and the test switches are on this page.");
        }
        return new Result(false, taps >= Theme.DEV_HINT_AFTER
                ? left + " more tap" + (left == 1 ? "" : "s") + " to turn on developer mode." : "");
    }

    /** Leaving About starts the count again (S152 O6). */
    void reset() {
        taps = 0;
    }
}
