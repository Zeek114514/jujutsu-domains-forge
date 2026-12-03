package dev.unlimitedvoid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.*;

public final class DomainSounds {
    public static final DeferredRegister<SoundEvent> EVENTS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,UnlimitedVoid.ID);
    public static final RegistryObject<SoundEvent> BLACK_FLASH=event("black_flash");
    public static final RegistryObject<SoundEvent> SUKUNA_TRANSFORM_VOICE=event("sukuna_transform_voice");
    public static final RegistryObject<SoundEvent> GOJO_TRANSFORM_VOICE=event("gojo_transform_voice");
    public static final RegistryObject<SoundEvent> VOID_EXPAND=event("void_expand");
    public static final RegistryObject<SoundEvent> SHRINE_EXPAND=event("shrine_expand");
    public static final RegistryObject<SoundEvent> FUGA_OPEN=event("fuga_open");
    public static final RegistryObject<SoundEvent> FUGA_LAUNCH=event("fuga_launch");
    public static final RegistryObject<SoundEvent> FUGA_IMPACT=event("fuga_impact");
    public static final RegistryObject<SoundEvent> MAXIMUM_BLUE_VOICE=event("maximum_blue_voice"),MAXIMUM_BLUE_RELEASE=event("maximum_blue_release");
    public static final RegistryObject<SoundEvent> SHRINE_CUT=event("shrine_cut"),SHRINE_HIT=event("shrine_hit");
    public static final RegistryObject<SoundEvent> SLASH_WIND=event("slash_wind");
    public static final RegistryObject<SoundEvent> SLASH_HIT=event("slash_hit");
    public static final RegistryObject<SoundEvent> COLLAPSE=event("domain_collapse");
    public static final RegistryObject<SoundEvent> SHELL_BREAK=event("shell_break");
    public static final RegistryObject<SoundEvent> VOID_AMBIENCE=event("void_ambience");
    public static final RegistryObject<SoundEvent> SHRINE_AMBIENCE=event("shrine_ambience");
    public static final RegistryObject<SoundEvent> MAHORAGA_TURN=event("mahoraga_turn");
    public static final RegistryObject<SoundEvent> MAHORAGA_NPC_SUMMON=event("mahoraga_npc_summon");
    public static final RegistryObject<SoundEvent> MAHORAGA_PLAYER_SUMMON=event("mahoraga_player_summon");
    private static RegistryObject<SoundEvent> event(String name) {
        return EVENTS.register(name,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(UnlimitedVoid.ID,name)));
    }
    public static float gain(float base) { return base*DomainConfig.SOUND_VOLUME.get().floatValue(); }
}
