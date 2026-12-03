package dev.unlimitedvoid.server;

import dev.unlimitedvoid.DomainEntities;
import dev.unlimitedvoid.DomainItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

final class SealRecoveryTrial implements EquipmentTrial {
    private static final int GUARD = 16;
    private static final int REQUIRED_INTERRUPTS = 2;
    private static final int CAST_TICKS = 44;
    private final StationLayout layout;
    private final ServerBossEvent bar;
    private LivingEntity guard;
    private LivingEntity captive;
    private long chargeUntil;
    private long nextCast;
    private int interrupts;
    private boolean released;

    SealRecoveryTrial(StationLayout layout, ServerBossEvent bar) {
        this.layout = layout;
        this.bar = bar;
    }

    @Override public void start(ServerPlayer player) {
        layout.resetVault();
        guard = DomainEntities.STATION_CURSE.get().create(layout.level);
        captive = EntityType.VILLAGER.create(layout.level);
        spawn(guard, GUARD, "guard");
        spawn(captive, 29, "captive");
        captive.setGlowingTag(true);
        bar.setName(text("approach"));
        MissionToolLoan.give(player, loanItem(), text("loan"));
        message(player, "loan_received");
    }

    private void spawn(LivingEntity entity, int z, String name) {
        var pos = layout.at(0, z);
        entity.moveTo(pos.x, pos.y, pos.z, 180, 0);
        entity.setInvulnerable(true);
        entity.setSilent(true);
        entity.setCustomName(text(name));
        entity.setCustomNameVisible(true);
        if (entity instanceof net.minecraft.world.entity.Mob mob) mob.setNoAi(true);
        layout.level.addFreshEntity(entity);
    }

    @Override public void tick(ServerPlayer player) {
        if (released) return;
        if (layout.level.getGameTime() % 20 == 0 && !MissionToolLoan.has(player, loanItem())) {
            MissionToolLoan.give(player, loanItem(), text("loan"));
        }
        if (interrupts == REQUIRED_INTERRUPTS) return;
        if (!guard.isAlive()) {
            guard = DomainEntities.STATION_CURSE.get().create(layout.level);
            spawn(guard, GUARD, "guard");
            guard.setGlowingTag(chargeUntil != 0);
        }
        long now = layout.level.getGameTime();
        if (chargeUntil != 0) {
            if (now >= chargeUntil) {
                chargeUntil = 0;
                nextCast = now + 30;
                guard.setGlowingTag(false);
                bar.setName(text("wait"));
                bar.setProgress(interrupts / (float) REQUIRED_INTERRUPTS);
                play(SoundEvents.WARDEN_SONIC_BOOM);
                layout.level.sendParticles(ParticleTypes.SONIC_BOOM, guard.getX(), guard.getY() + 1, guard.getZ(), 1, 0, 0, 0, 0);
                if (guard.distanceToSqr(player) < 12 * 12 && guard.hasLineOfSight(player)
                        && !CombatArtsService.absorb(player, 9)) player.hurt(player.damageSources().magic(), 9);
            } else if (now % 4 == 0) {
                bar.setProgress((chargeUntil - now) / (float) CAST_TICKS);
                layout.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, guard.getX(), guard.getY() + 1,
                        guard.getZ(), 12, .35, .55, .35, .03);
            }
        } else if (now >= nextCast && guard.distanceToSqr(player) < 8.5 * 8.5 && guard.hasLineOfSight(player)) {
            chargeUntil = now + CAST_TICKS;
            bar.setName(text("interrupt", interrupts, REQUIRED_INTERRUPTS));
            bar.setProgress(1);
            guard.setGlowingTag(true);
            play(SoundEvents.WARDEN_SONIC_CHARGE);
        }
    }

    @Override public boolean attack(ServerPlayer player, Entity target) {
        if (target != guard) return false;
        if (chargeUntil > layout.level.getGameTime() && spearContact(player, guard.blockPosition())
                && player.hasLineOfSight(guard)) {
            chargeUntil = 0;
            nextCast = layout.level.getGameTime() + 28;
            guard.setGlowingTag(false);
            interrupts++;
            play(SoundEvents.SHIELD_BREAK);
            layout.level.sendParticles(ParticleTypes.CRIT, guard.getX(), guard.getY() + 1, guard.getZ(), 18, .35, .45, .35, .12);
            bar.setProgress(interrupts / (float) REQUIRED_INTERRUPTS);
            if (interrupts == REQUIRED_INTERRUPTS) {
                guard.discard();
                bar.setColor(BossEvent.BossBarColor.YELLOW);
                bar.setName(text("unseal"));
                message(player, "unseal");
            } else {
                bar.setName(text("wait"));
            }
        }
        return true;
    }

    boolean unseal(ServerPlayer player, BlockPos position) {
        if (released || interrupts != REQUIRED_INTERRUPTS
                || !(layout.vaultSeal().equals(position) || layout.vaultSeal().above().equals(position))
                || !spearContact(player, position)) return false;
        released = true;
        layout.sealVault(true);
        captive.setGlowingTag(false);
        bar.setColor(BossEvent.BossBarColor.GREEN);
        bar.setName(text("return"));
        play(SoundEvents.BEACON_ACTIVATE);
        layout.level.sendParticles(ParticleTypes.END_ROD, position.getX() + .5, position.getY() + .5,
                position.getZ() + .5, 30, .5, .45, .5, .05);
        return true;
    }

    @Override public boolean released() { return released; }

    @Override public Item loanItem() { return DomainItems.INVERTED_SPEAR.get(); }

    private boolean spearContact(ServerPlayer player, BlockPos position) {
        return player.getMainHandItem().is(DomainItems.INVERTED_SPEAR.get())
                && position.distToCenterSqr(player.getX(), player.getY(), player.getZ()) <= 4.5 * 4.5;
    }

    private void play(SoundEvent sound) {
        layout.level.playSound(null, BlockPos.containing(layout.at(0, GUARD)), sound, SoundSource.HOSTILE, .8f, 1);
    }

    static Component text(String key, Object... values) {
        return Component.translatable("mission.unlimitedvoid.vault." + key, values);
    }

    static void message(ServerPlayer player, String key) { player.displayClientMessage(text(key), true); }
}
