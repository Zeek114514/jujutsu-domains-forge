package dev.unlimitedvoid.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.Level;

public final class StationCurse extends Husk {
    public StationCurse(EntityType<? extends Husk> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setNoAi(true);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Husk.createAttributes()
                .add(Attributes.MAX_HEALTH, 128)
                .add(Attributes.KNOCKBACK_RESISTANCE, .65);
    }

    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override protected boolean shouldDropLoot() { return false; }
}
