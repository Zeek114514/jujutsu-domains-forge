package dev.unlimitedvoid;
/** Small, bounded progression policy shared by UI, persistence validation and the server gate. */
public final class ProgressionRules {
    private ProgressionRules(){}
    public static int level(int xp){return 1+Math.max(0,Math.min(760,xp))/40;}
    public static int maximum(int xp){return 100+(level(xp)-1)*5;}
    public static int cost(int ability){return switch(ability){case 0->12;case 1->24;case 2->60;case 3->45;case 4,5->75;default->Integer.MAX_VALUE;};}
    public static int required(int ability){return switch(ability){case 0->1;case 1->4;case 2->8;case 4->12;default->100;};}
    public static SukunaProgression fingerAbility(int ability) {
        return switch (ability) {
            case 3 -> SukunaProgression.FURNACE;
            case 5 -> SukunaProgression.SHRINE;
            default -> null;
        };
    }
    public static boolean unlocked(int path,int xp,int fingers,int ability){
        if (ability < 0 || ability > 5) return false;
        var sukuna = fingerAbility(ability);
        return sukuna != null ? sukuna.unlocked(fingers) : path == 1 && level(xp) >= required(ability);
    }
}
