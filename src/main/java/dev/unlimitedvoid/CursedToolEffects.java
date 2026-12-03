package dev.unlimitedvoid;
import net.minecraft.world.effect.*;
import net.minecraftforge.registries.*;
/** Soul perception is a timed, synchronized vanilla effect rather than an always-on free damage bypass. */
public final class CursedToolEffects {
    public static final DeferredRegister<MobEffect> EFFECTS=DeferredRegister.create(ForgeRegistries.MOB_EFFECTS,UnlimitedVoid.ID);
    public static final RegistryObject<MobEffect> SOUL_SIGHT=EFFECTS.register("soul_sight",()->new SoulSight());
    public static final RegistryObject<MobEffect> AMPLIFICATION=EFFECTS.register("amplification",()->new ArtEffect(0x8a879f));
    public static final RegistryObject<MobEffect> SIMPLE_DOMAIN=EFFECTS.register("simple_domain",()->new ArtEffect(0x9bdfff));
    public static final RegistryObject<MobEffect> BLACK_FLASH_FOCUS=EFFECTS.register("black_flash_focus",()->new ArtEffect(0x991522));
    public static final RegistryObject<MobEffect> BLACK_FLASH_IMPACT=EFFECTS.register("black_flash_impact",()->new ArtEffect(0x181019));
    private static final class ArtEffect extends MobEffect { ArtEffect(int color){super(MobEffectCategory.BENEFICIAL,color);} }
    private static final class SoulSight extends MobEffect { SoulSight(){super(MobEffectCategory.BENEFICIAL,0x9be8e8);} }
}
