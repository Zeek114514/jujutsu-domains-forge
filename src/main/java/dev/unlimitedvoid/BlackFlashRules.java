package dev.unlimitedvoid;

import net.minecraft.world.entity.LivingEntity;

/** Bounded gameplay benefits; the focus state does not teach new techniques. */
public final class BlackFlashRules {
    public static final int WINDOW=200,MAX_STAGE=4,IMPACT=9,COOLDOWN=60;
    private BlackFlashRules(){}
    public static int stage(LivingEntity e){var effect=e.getEffect(CursedToolEffects.BLACK_FLASH_FOCUS.get());return effect==null||effect.getDuration()<=0?0:Math.max(1,Math.min(MAX_STAGE,effect.getAmplifier()+1));}
    public static int chance(int stage){return stage<=0?2:Math.min(5,2+Math.min(MAX_STAGE,stage));}
    public static float attack(int stage){return stage<=0?1:1.04f+.04f*Math.min(MAX_STAGE,stage);}
    public static float cost(float base,int stage){return base*(1-.06f*Math.max(0,Math.min(MAX_STAGE,stage)));}
    public static float regeneration(int stage){return 2+.5f*Math.max(0,Math.min(MAX_STAGE,stage));}
    public static float reverseOutput(int stage){return stage<2?1:1+.25f*(Math.min(MAX_STAGE,stage)-1);}
    public static int reverseInterval(int stage){return stage<2?40:40-4*(Math.min(MAX_STAGE,stage)-1);}
}
