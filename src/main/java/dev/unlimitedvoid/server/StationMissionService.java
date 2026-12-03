package dev.unlimitedvoid.server;

import dev.unlimitedvoid.DomainEntities;
import dev.unlimitedvoid.MissionStation;
import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.entity.StationCurse;
import dev.unlimitedvoid.network.MissionNetwork.MissionAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID)
public final class StationMissionService {
    private static final String RETURN = "uv_station_return";
    private static final String REWARD_PENDING = "uv_station_reward_pending";
    private static final String CLEARED = "uv_station_first_clear";
    private static final String VAULT_CLEARED = "uv_seal_vault_cleared";
    private static final String SOUL_CLEARED = "uv_soul_puppet_cleared";
    private static final int MAX_RUNS = 8;
    private static final int TIME_LIMIT = 20 * 60 * 20;
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private enum Stage { INVESTIGATE, ANCHORS, EXORCISE, COMPLETE }
    private enum Attack { WAIT, RUSH_WARNING, RUSH, PULSE_WARNING }
    public static void request(ServerPlayer player, boolean enter) {
        request(player, enter ? MissionAction.STATION : MissionAction.LEAVE);
    }

    public static void request(ServerPlayer player, MissionAction action) {
        if (!player.isAlive() || player.isSpectator()) return;
        long now = player.server.overworld().getGameTime();
        if (player.getPersistentData().contains("uv_station_request")
                && now - player.getPersistentData().getLong("uv_station_request") < 10) return;
        player.getPersistentData().putLong("uv_station_request", now);
        if (action == MissionAction.LEAVE) {
            if (player.level().dimension() == MissionStation.DIMENSION) finish(player);
        } else {
            start(player, action);
        }
    }

    private static void start(ServerPlayer player, MissionAction action) {
        if (player.level().dimension() == MissionStation.DIMENSION) return;
        if (TechniqueLoadoutService.busy(player) || player.isPassenger() || player.isSleeping()) {
            message(player, "busy");
            return;
        }
        if (action == MissionAction.VAULT && !firstCleared(player)) {
            SealRecoveryTrial.message(player, "require_station");
            return;
        }
        if (action == MissionAction.SOUL && !vaultCleared(player)) {
            SoulPuppetTrial.message(player, "require_vault");
            return;
        }
        if (action != MissionAction.STATION && player.getInventory().getFreeSlot() < 0) {
            if (action == MissionAction.SOUL) SoulPuppetTrial.message(player, "need_space");
            else SealRecoveryTrial.message(player, "need_space");
            return;
        }
        ServerLevel level = player.server.getLevel(MissionStation.DIMENSION);
        if (level == null) {
            message(player, "unavailable");
            return;
        }
        boolean[] occupied = new boolean[MAX_RUNS];
        for (Run run : RUNS.values()) occupied[run.slot] = true;
        int slot = 0;
        while (slot < MAX_RUNS && occupied[slot]) slot++;
        if (slot == MAX_RUNS) {
            message(player, "occupied");
            return;
        }

        Run run = new Run(level, slot, action);
        if (run.trial != null) run.trial.start(player);
        else run.layout.reset();
        rememberPosition(player);
        RUNS.put(player.getUUID(), run);
        Vec3 arrival = run.layout.at(0, StationLayout.ENTRANCE);
        player.teleportTo(level, arrival.x, arrival.y, arrival.z, 0, 0);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        run.bar.addPlayer(player);
        if (run.trial == null) message(player, "investigate");
        cue(player, SoundEvents.AMBIENT_CAVE.value(), .8f, .8f);
    }

    private static void rememberPosition(ServerPlayer player) {
        CompoundTag origin = new CompoundTag();
        origin.putString("Dimension", player.level().dimension().location().toString());
        origin.putDouble("X", player.getX());
        origin.putDouble("Y", player.getY());
        origin.putDouble("Z", player.getZ());
        origin.putFloat("Yaw", player.getYRot());
        origin.putFloat("Pitch", player.getXRot());
        player.getPersistentData().put(RETURN, origin);
    }

    private static void removeRun(ServerPlayer player) {
        Run run = RUNS.remove(player.getUUID());
        if (run == null) return;
        run.bar.removeAllPlayers();
        run.layout.clearEntities();
    }

    private static void finish(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        CompoundTag origin = data.getCompound(RETURN);
        ResourceLocation dimension = ResourceLocation.tryParse(origin.getString("Dimension"));
        ServerLevel home = dimension == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
        Vec3 point = new Vec3(origin.getDouble("X"), origin.getDouble("Y"), origin.getDouble("Z"));
        if (!data.contains(RETURN, Tag.TAG_COMPOUND) || home == null || home.dimension() == MissionStation.DIMENSION
                || !Double.isFinite(point.lengthSqr()) || !Level.isInSpawnableBounds(BlockPos.containing(point))) {
            home = player.server.overworld();
            point = Vec3.atBottomCenterOf(home.getSharedSpawnPos());
        }

        if (player.level().dimension() == MissionStation.DIMENSION) {
            DomainService.nullify(player.getUUID());
            LimitlessService.nullify(player.getUUID());
            CombatArtsService.cleanup(player);
        }
        player.stopRiding();
        MissionToolLoan.remove(player);
        player.teleportTo(home, point.x, point.y, point.z, origin.getFloat("Yaw"), origin.getFloat("Pitch"));
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        removeRun(player);
        data.remove(RETURN);
        deliverReward(player, true);
    }

    private static CompoundTag completion(ServerPlayer player) {
        var persistent = player.getPersistentData();
        if (!persistent.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            persistent.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return persistent.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static boolean firstCleared(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(CLEARED);
    }

    public static boolean vaultCleared(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(VAULT_CLEARED);
    }

    public static boolean soulCleared(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(SOUL_CLEARED);
    }

    private static EquipmentTrial activeTrial(Player player) {
        var run = RUNS.get(player.getUUID());
        return player.level().dimension() == MissionStation.DIMENSION && run != null ? run.trial : null;
    }

    public static boolean expiredLoan(ServerPlayer player, ItemStack stack) {
        if (!MissionToolLoan.isLoan(stack)) return false;
        var trial = activeTrial(player);
        return trial == null || !stack.is(trial.loanItem()) || !MissionToolLoan.owns(player, stack);
    }

    public static boolean soulSense(ServerPlayer player, InteractionHand hand) {
        if (!(activeTrial(player) instanceof SoulPuppetTrial trial)) return false;
        if (hand == InteractionHand.MAIN_HAND && player.getMainHandItem().is(trial.loanItem())) trial.sense(player);
        return true;
    }

    @SubscribeEvent
    public static void trialAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var trial = activeTrial(player);
            if (trial == null || !trial.attack(player, event.getTarget())) return;
            event.setCanceled(true);
            if (trial instanceof SoulPuppetTrial && trial.released()) {
                boolean first = !soulCleared(player);
                completion(player).putBoolean(SOUL_CLEARED, true);
                SoulPuppetTrial.message(player, first ? "blueprint" : "cleared");
            }
        }
    }

    @SubscribeEvent
    public static void trialInteract(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var trial = activeTrial(player);
        if (trial == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (trial instanceof SealRecoveryTrial vault && event.getHand() == InteractionHand.MAIN_HAND
                && vault.unseal(player, event.getPos())) {
            boolean first = !vaultCleared(player);
            completion(player).putBoolean(VAULT_CLEARED, true);
            SealRecoveryTrial.message(player, first ? "blueprint" : "rescued");
        }
    }

    @SubscribeEvent
    public static void protectTrial(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && activeTrial(player) != null
                && event.getLevel() == player.level()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void protectLoan(ItemTossEvent event) {
        if (event.getPlayer() instanceof ServerPlayer && MissionToolLoan.isLoan(event.getEntity().getItem())) {
            event.setCanceled(true);
        }
    }

    private static void deliverReward(ServerPlayer player, boolean outside) {
        var data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!data.getBoolean(REWARD_PENDING)) return;
        var reward = new ItemStack(Items.ECHO_SHARD);
        if (player.addItem(reward)) data.remove(REWARD_PENDING);
        else if (outside && player.drop(reward, false) != null) data.remove(REWARD_PENDING);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || !player.isAlive()) return;
        Run run = RUNS.get(player.getUUID());
        if (player.level().dimension() != MissionStation.DIMENSION) {
            if (run != null) finish(player);
            return;
        }
        if (run == null || player.isSpectator()) {
            finish(player);
            return;
        }
        if (run.layout.level.getGameTime() - run.started >= TIME_LIMIT
                || !run.layout.bounds.inflate(2, 0, 2).contains(player.position())) {
            message(player, "failed");
            finish(player);
            return;
        }
        run.tick(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.level().dimension() != MissionStation.DIMENSION) return;
        event.setCanceled(true);
        player.setHealth(1);
        message(player, "failed");
        finish(player);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().dimension() == MissionStation.DIMENSION) finish(player);
        else {
            MissionToolLoan.remove(player);
            player.getPersistentData().remove(RETURN);
            deliverReward(player, true);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MissionToolLoan.remove(player);
            removeRun(player);
            player.getPersistentData().remove("uv_station_request");
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.level().dimension() == MissionStation.DIMENSION) finish(player);
        }
        RUNS.clear();
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("mission.unlimitedvoid.station." + key, args);
    }

    private static void message(ServerPlayer player, String key) {
        player.displayClientMessage(text(key), true);
    }

    private static void cue(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, player.blockPosition(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    private static final class Run {
        private final StationLayout layout;
        private final int slot;
        private final long started;
        private final ServerBossEvent bar = new ServerBossEvent(text("objective_investigate"),
                BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        private final EquipmentTrial trial;
        private Stage stage = Stage.INVESTIGATE;
        private boolean trainAnchor;
        private boolean maintenanceAnchor;
        private StationCurse curse;
        private Attack attack = Attack.WAIT;
        private long nextAttack;
        private int attackCount;
        private boolean rushHit;
        private Vec3 rushDirection = Vec3.ZERO;

        private Run(ServerLevel level, int slot, MissionAction action) {
            this.slot = slot;
            layout = new StationLayout(level, slot);
            started = level.getGameTime();
            bar.setProgress(0);
            trial = switch (action) {
                case VAULT -> new SealRecoveryTrial(layout, bar);
                case SOUL -> new SoulPuppetTrial(layout, bar);
                default -> null;
            };
        }

        private void tick(ServerPlayer player) {
            if (trial != null) {
                trial.tick(player);
                if (trial.released() && near(player, 0, StationLayout.ENTRANCE, 2.3)) finish(player);
                return;
            }
            long now = layout.level.getGameTime();
            switch (stage) {
                case INVESTIGATE -> investigate(player, now);
                case ANCHORS -> anchors(player, now);
                case EXORCISE -> exorcise(player, now);
                case COMPLETE -> {
                    if (near(player, 0, StationLayout.ENTRANCE, 2.3)) finish(player);
                }
            }
        }

        private void investigate(ServerPlayer player, long now) {
            if (now % 85 == 0 && player.getZ() < StationLayout.GATE){
                layout.level.playSound(null, BlockPos.containing(layout.at(1, 16)),
                        SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.AMBIENT, .55f, .55f);
            }
            if (now % 8 == 0) {
                trace(layout.at(0, 18), ParticleTypes.REVERSE_PORTAL);
                trace(layout.at(-3, StationLayout.BOARDING), ParticleTypes.REVERSE_PORTAL);
            }
            double x = player.getX() - layout.center;
            if (x < -4 && x > -10 && player.getZ() >= 34 && player.getZ() < 63
                    && player.getY() >= 65 && player.getY() < 69) {
                stage = Stage.ANCHORS;
                layout.curtain(true);
                bar.setName(text("objective_anchors", 0));
                message(player, "curtain");
                cue(player, SoundEvents.BEACON_DEACTIVATE, 1, .5f);
            }
        }

        private void anchors(ServerPlayer player, long now) {
            if (!trainAnchor) trainAnchor = findAnchor(player, now, -7, 49);
            if (!maintenanceAnchor) maintenanceAnchor = findAnchor(player, now, 11, 69);
            int count = (trainAnchor ? 1 : 0) + (maintenanceAnchor ? 1 : 0);
            bar.setName(text("objective_anchors", count));
            bar.setProgress(count / 2f);
            if (count < 2) return;

            curse = DomainEntities.STATION_CURSE.get().create(layout.level);
            if (curse == null) {
                message(player, "unavailable");
                finish(player);
                return;
            }
            Vec3 spawn = layout.at(1, 58);
            curse.moveTo(spawn.x, spawn.y, spawn.z, 0, 0);
            curse.setHealth(curse.getMaxHealth());
            if (!layout.level.addFreshEntity(curse)) {
                message(player, "unavailable");
                finish(player);
                return;
            }
            stage = Stage.EXORCISE;
            nextAttack = now + 40;
            bar.setName(text("objective_boss"));
            bar.setColor(BossEvent.BossBarColor.RED);
            bar.setProgress(1);
            message(player, "boss");
            cue(player, SoundEvents.ENDER_DRAGON_GROWL, .65f, 1.4f);
        }

        private boolean findAnchor(ServerPlayer player, long now, int x, int z) {
            if (now % 8 == 0) trace(layout.at(x, z).add(0, 2, 0), ParticleTypes.WITCH);
            if (!near(player, x, z, 2.1)) return false;
            layout.activateAnchor(x, z);
            cue(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1, .7f);
            message(player, "anchor");
            return true;
        }

        private boolean near(ServerPlayer player, int x, int z, double distance) {
            return player.position().distanceToSqr(layout.at(x, z)) <= distance * distance;
        }

        private void exorcise(ServerPlayer player, long now) {
            if (curse.isDeadOrDying()) {
                complete(player);
                return;
            }
            if (curse.isRemoved()) {
                message(player, "failed");
                finish(player);
                return;
            }
            bar.setProgress(curse.getHealth() / curse.getMaxHealth());
            if (now % 6 == 0) trace(curse.getEyePosition(), ParticleTypes.SQUID_INK);
            if (curse.getY() < 61 || !layout.bounds.contains(curse.position())) {
                Vec3 spawn = layout.at(1, 58);
                curse.teleportTo(spawn.x, spawn.y, spawn.z);
                curse.setDeltaMovement(Vec3.ZERO);
            }
            if (DomainService.isCaptive(curse.getUUID()) || CombatArtsService.hitStopped(curse)) {
                nextAttack++;
                return;
            }

            Vec3 forward = player.position().subtract(curse.position()).multiply(1, 0, 1).normalize();
            switch (attack) {
                case WAIT -> {
                    face(forward);
                    if (now >= nextAttack) {
                        if (++attackCount % 3 == 0) {
                            attack = Attack.PULSE_WARNING;
                            nextAttack = now + 42;
                            message(player, "pulse_warning");
                            cue(player, SoundEvents.BELL_BLOCK, 1, .7f);
                        } else {
                            attack = Attack.RUSH_WARNING;
                            rushDirection = forward.lengthSqr() == 0 ? new Vec3(0, 0, -1) : forward;
                            nextAttack = now + 24;
                            message(player, "rush_warning");
                            cue(player, SoundEvents.RAVAGER_ROAR, .65f, 1.45f);
                        }
                    } else if (curse.distanceToSqr(player) > 16) {
                        curse.move(MoverType.SELF, forward.scale(.13));
                    }
                }
                case RUSH_WARNING -> {
                    if (now % 3 == 0) {
                        for (int distance = 1; distance <= 12; distance++) {
                            trace(curse.position().add(rushDirection.scale(distance)).add(0, .2, 0), ParticleTypes.CRIT);
                        }
                    }
                    if (now >= nextAttack) {
                        attack = Attack.RUSH;
                        nextAttack = now + 13;
                        rushHit = false;
                    }
                }
                case RUSH -> {
                    curse.move(MoverType.SELF, rushDirection.scale(.83));
                    if (!rushHit && curse.getBoundingBox().inflate(.8).intersects(player.getBoundingBox())
                            && curse.hasLineOfSight(player)) {
                        rushHit = true;
                        var damage = layout.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                                .getHolderOrThrow(MissionStation.RUSH);
                        if (player.hurt(new net.minecraft.world.damagesource.DamageSource(damage, curse), 10)) {
                            player.knockback(.85, -rushDirection.x, -rushDirection.z);
                        }
                    }
                    if (curse.horizontalCollision || now >= nextAttack) waitForNext(now);
                }
                case PULSE_WARNING -> {
                    if (now % 4 == 0) trace(player.position().add(0, .3, 0), ParticleTypes.SOUL_FIRE_FLAME);
                    if (now >= nextAttack) {
                        if (player.getZ() > StationLayout.GATE && curse.distanceToSqr(player) <= 24 * 24
                                && !CombatArtsService.absorb(player, 7)) {
                            player.hurt(layout.level.damageSources().magic(), 7);
                        }
                        cue(player, SoundEvents.WARDEN_SONIC_BOOM, .65f, 1.4f);
                        waitForNext(now);
                    }
                }
            }
        }

        private void waitForNext(long now) {
            attack = Attack.WAIT;
            nextAttack = now + 52;
        }

        private void face(Vec3 direction) {
            if (direction.lengthSqr() == 0) return;
            float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
            curse.setYRot(yaw);
            curse.setYHeadRot(yaw);
            curse.setYBodyRot(yaw);
        }

        private void trace(Vec3 point, net.minecraft.core.particles.SimpleParticleType particle) {
            layout.level.sendParticles(particle, point.x, point.y, point.z, 3, .18, .13, .18, .01);
        }

        private void complete(ServerPlayer player) {
            stage = Stage.COMPLETE;
            layout.curtain(false);
            bar.setColor(BossEvent.BossBarColor.GREEN);
            bar.setName(text("objective_exit"));
            bar.setProgress(1);
            var data = completion(player);
            if (!data.getBoolean(CLEARED)) {
                data.putBoolean(CLEARED, true);
                data.putBoolean(REWARD_PENDING, true);
                ProgressionService.data(player).putInt("Xp", Math.min(100000, ProgressionService.xp(player) + 60));
                ProgressionService.sync(player, false);
                deliverReward(player, false);
                message(player, "first_clear");
            } else {
                message(player, "clear");
            }
            cue(player, SoundEvents.PLAYER_LEVELUP, .85f, 1);
        }
    }

    private StationMissionService() {}
}
