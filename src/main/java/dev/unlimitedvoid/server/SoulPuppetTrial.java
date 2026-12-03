package dev.unlimitedvoid.server;

import dev.unlimitedvoid.DomainEntities;
import dev.unlimitedvoid.DomainItems;
import dev.unlimitedvoid.entity.StationCurse;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;

final class SoulPuppetTrial implements EquipmentTrial {
    private static final int PUPPET_COUNT = 3;
    private static final int SIGHT_TICKS = 90;
    private final StationLayout layout;
    private final ServerBossEvent bar;
    private final StationCurse[] puppets = new StationCurse[PUPPET_COUNT];
    private int truePuppet;
    private int formation;
    private long sightUntil;
    private long nextSight;
    private boolean complete;

    SoulPuppetTrial(StationLayout layout, ServerBossEvent bar) {
        this.layout = layout;
        this.bar = bar;
    }

    @Override public void start(ServerPlayer player) {
        layout.resetSoulTrial();
        truePuppet = layout.level.random.nextInt(PUPPET_COUNT);
        for (int i = 0; i < PUPPET_COUNT; i++) puppets[i] = spawnPuppet(i);
        bar.setName(text("search"));
        MissionToolLoan.give(player, loanItem(), text("loan"));
        message(player, "loan_received");
    }

    private StationCurse spawnPuppet(int index) {
        var puppet = DomainEntities.STATION_CURSE.get().create(layout.level);
        puppet.setInvulnerable(true);
        puppet.setSilent(true);
        puppet.setCustomName(text("puppet"));
        puppet.setCustomNameVisible(true);
        position(puppet, index);
        layout.level.addFreshEntity(puppet);
        return puppet;
    }

    private void position(StationCurse puppet, int index) {
        int seat = (index + formation) % PUPPET_COUNT;
        var pos = layout.at((seat - 1) * 5, 18);
        puppet.moveTo(pos.x, pos.y, pos.z, 180, 0);
    }

    @Override public void tick(ServerPlayer player) {
        if (complete) return;
        long now = layout.level.getGameTime();
        if (now % 20 == 0 && !MissionToolLoan.has(player, loanItem())) MissionToolLoan.give(player, loanItem(), text("loan"));
        for (int i = 0; i < PUPPET_COUNT; i++) {
            if (!puppets[i].isAlive()) puppets[i] = spawnPuppet(i);
        }
        if (sightUntil == 0) return;
        if (now >= sightUntil) {
            hideSoul();
        } else if (now % 4 == 0) {
            bar.setProgress((sightUntil - now) / (float) SIGHT_TICKS);
            var puppet = puppets[truePuppet];
            puppet.setGlowingTag(true);
            layout.level.sendParticles(ParticleTypes.SOUL, puppet.getX(), puppet.getY() + 1.4,
                    puppet.getZ() + .35, 8, .26, .48, .22, .015);
        }
    }

    void sense(ServerPlayer player) {
        long now = layout.level.getGameTime();
        if (complete || now < nextSight) return;
        sightUntil = now + SIGHT_TICKS;
        nextSight = sightUntil + 35;
        player.getCooldowns().addCooldown(loanItem(), SIGHT_TICKS + 35);
        puppets[truePuppet].setGlowingTag(true);
        bar.setProgress(1);
        bar.setName(text("visible"));
        player.displayClientMessage(Component.empty(), true);
        layout.level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .9f, 1.1f);
    }

    @Override public boolean attack(ServerPlayer player, Entity target) {
        for (int index = 0; index < PUPPET_COUNT; index++) {
            if (puppets[index] != target) continue;
            if (!complete && player.getMainHandItem().is(loanItem()) && player.distanceToSqr(target) <= 4.5 * 4.5
                    && player.hasLineOfSight(target)) {
                long now = layout.level.getGameTime();
                if (index == truePuppet && now < sightUntil) {
                    complete = true;
                    for (var puppet : puppets) {
                        layout.level.sendParticles(ParticleTypes.SOUL, puppet.getX(), puppet.getY() + 1,
                                puppet.getZ(), 22, .4, .65, .4, .04);
                        puppet.discard();
                    }
                    bar.setColor(BossEvent.BossBarColor.GREEN);
                    bar.setProgress(1);
                    bar.setName(text("return"));
                    layout.level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE,
                            SoundSource.PLAYERS, .85f, 1.3f);
                } else {
                    boolean sightWasOpen = now < sightUntil;
                    hideSoul();
                    formation = (formation + 1 + layout.level.random.nextInt(2)) % PUPPET_COUNT;
                    for (int i = 0; i < PUPPET_COUNT; i++) {
                        position(puppets[i], i);
                        var puppet = puppets[i];
                        layout.level.sendParticles(ParticleTypes.SMOKE, puppet.getX(), puppet.getY() + .8,
                                puppet.getZ(), 10, .3, .5, .3, .04);
                    }
                    if (sightWasOpen) {
                        nextSight = now + 28;
                        player.getCooldowns().addCooldown(loanItem(), 28);
                    }
                    message(player, sightWasOpen ? "decoy" : "need_sight");
                }
            }
            return true;
        }
        return false;
    }

    private void hideSoul() {
        sightUntil = 0;
        puppets[truePuppet].setGlowingTag(false);
        bar.setProgress(0);
        bar.setName(text("search"));
    }

    @Override public boolean released() { return complete; }

    @Override public Item loanItem() { return DomainItems.SPLIT_SOUL_KATANA.get(); }

    static Component text(String key) { return Component.translatable("mission.unlimitedvoid.soul." + key); }

    static void message(ServerPlayer player, String key) { player.displayClientMessage(text(key), true); }
}
