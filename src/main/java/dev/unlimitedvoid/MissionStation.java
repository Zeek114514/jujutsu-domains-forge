package dev.unlimitedvoid;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public final class MissionStation {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(
            Registries.DIMENSION, new ResourceLocation(UnlimitedVoid.ID, "mission_station"));

    public static final ResourceKey<net.minecraft.world.damagesource.DamageType> RUSH = ResourceKey.create(
            Registries.DAMAGE_TYPE, new ResourceLocation(UnlimitedVoid.ID, "station_rush"));

    private MissionStation() {}
}
