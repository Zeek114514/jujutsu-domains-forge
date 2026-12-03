package dev.unlimitedvoid;

/** The first two IDs are kept for players saved by 1.19.0. */
public enum TechniqueForm {
    GOJO, SUKUNA, SELF;

    public static TechniqueForm fromSavedId(int id) {
        return switch (id) {
            case 0 -> GOJO;
            case 1 -> SUKUNA;
            default -> SELF;
        };
    }
}
