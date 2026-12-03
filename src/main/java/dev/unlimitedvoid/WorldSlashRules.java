package dev.unlimitedvoid;

public final class WorldSlashRules {
    public static final int TAP_TICKS = 6;
    public static final int CHANT_TICKS = 50;
    public static final int HOLD_TIMEOUT = 120;
    public static final int COOLDOWN = 1800;
    public static final int BURNOUT = 1200;
    public static final int RANGE = 40;
    public static final double REACH_MARGIN = 1.15;
    public static final double MAX_MOVEMENT_SQUARED = .25 * .25;

    public static float cost(float maximum) { return maximum * .8f; }
    public static float deposit(float maximum) { return maximum * .1f; }

    private WorldSlashRules() {}
}
