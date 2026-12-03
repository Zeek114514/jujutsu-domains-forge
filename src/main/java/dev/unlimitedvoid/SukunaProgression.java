package dev.unlimitedvoid;

public enum SukunaProgression {
    DISMANTLE(1, "dismantle"),
    CLEAVE(4, "cleave"),
    REINFORCEMENT(6, "reinforcement"),
    REVERSE(8, "reverse"),
    FURNACE(12, "furnace"),
    SHRINE(16, "shrine"),
    MAHORAGA(20, "mahoraga");

    public static final int MAX_FINGERS = 20;
    private final int fingers;
    private final String translation;

    SukunaProgression(int fingers, String name) {
        this.fingers = fingers;
        this.translation = "progression.unlimitedvoid.sukuna." + name;
    }

    public int fingers() { return fingers; }
    public String translation() { return translation; }
    public boolean unlocked(int count) { return count >= fingers; }

    public static int clamp(int count) { return Math.max(0, Math.min(MAX_FINGERS, count)); }
}
