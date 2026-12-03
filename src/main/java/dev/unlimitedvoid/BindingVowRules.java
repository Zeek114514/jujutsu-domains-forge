package dev.unlimitedvoid;

/** Explicit game balance, not a claim about canonical multipliers. */
public final class BindingVowRules {
    public static final int PUBLIC=1,COMPACT=2,ALL_IN=3;
    public static final int PREPARE=40,WINDOW=200,COOLDOWN=600,BURNOUT=600;
    public static final float PUBLIC_POWER=1.3f,COMPACT_POWER=1.5f,RADIUS=.6f,MIN_ENERGY=30;
    public static float allInPower(float energy,float maximum){
        if(!Float.isFinite(energy)||!Float.isFinite(maximum)||maximum<=0)return 1;
        return 1.5f+.5f*Math.max(0,Math.min(1,energy/maximum));
    }
    public static String name(int kind){return switch(kind){case PUBLIC->"公开术式";case COMPACT->"缩小领域";case ALL_IN->"孤注一掷";default->"无束缚";};}
    private BindingVowRules(){}
}
