package dev.unlimitedvoid.client;
import net.minecraftforge.common.ForgeConfigSpec;
public final class ClientQuality {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue QUALITY;
    private static final ForgeConfigSpec.BooleanValue SHINJUKU_MUSIC;
    static{var b=new ForgeConfigSpec.Builder();QUALITY=b.comment("0 full, 1 balanced, 2 economy. Cosmetic only: fire particle budgets and distant particles.").defineInRange("effectQuality",0,0,2);SHINJUKU_MUSIC=b.comment("Loop the local chorus for the Shinjuku Gojo vs Shinjuku Sukuna arena matchup.").define("shinjukuMusic",false);SPEC=b.build();}
    public static int quality(){return QUALITY.get();}
    public static int particlesPerTick(){return quality()==0?300:quality()==1?150:60;}
    public static int aliveParticles(){return quality()==0?4500:quality()==1?2250:900;}
    public static int distance(){return quality()==0?768:quality()==1?256:128;}
    public static String label(){return new String[]{"完整","均衡","省电"}[quality()];}
    public static boolean shinjukuMusic(){return SHINJUKU_MUSIC.get();}
    public static void toggleShinjukuMusic(){SHINJUKU_MUSIC.set(!SHINJUKU_MUSIC.get());SPEC.save();}
    public static void cycle(){QUALITY.set((quality()+1)%3);SPEC.save();}
}
