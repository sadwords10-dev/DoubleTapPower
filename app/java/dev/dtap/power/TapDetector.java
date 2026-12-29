package dev.dtap.power;

/** Pure-Java double tap detector. Fires when the second finger lift completes a clean double tap. */
public final class TapDetector {
    public static final int DOWN = 0, UP = 1, MOVE = 2;
    private static final long MAX_PRESS = 250, MIN_GAP = 30, MAX_GAP = 300;
    private final float slop, near;
    private float downX, downY, tapX, tapY;
    private long downAt, tapAt;
    private boolean pressed, haveTap, second;

    public TapDetector(float density) {
        slop = 16 * density;
        near = 64 * density;
    }

    public void reset() { pressed = haveTap = second = false; }

    /** Any action other than DOWN/UP/MOVE (second finger, cancel) resets the detector. */
    public boolean onEvent(int action, float x, float y, long time) {
        switch (action) {
            case DOWN:
                long gap = time - tapAt;
                second = haveTap && gap >= MIN_GAP && gap <= MAX_GAP && dist(x, y, tapX, tapY) <= near;
                haveTap = false;
                pressed = true;
                downX = x; downY = y; downAt = time;
                return false;
            case MOVE:
                if (pressed && dist(x, y, downX, downY) > slop) reset();
                return false;
            case UP:
                boolean tap = pressed && time - downAt <= MAX_PRESS && dist(x, y, downX, downY) <= slop;
                boolean fire = tap && second;
                reset();
                if (tap && !fire) { haveTap = true; tapX = x; tapY = y; tapAt = time; }
                return fire;
            default:
                reset();
                return false;
        }
    }

    private static double dist(float a, float b, float c, float d) { return Math.hypot(a - c, b - d); }
}
