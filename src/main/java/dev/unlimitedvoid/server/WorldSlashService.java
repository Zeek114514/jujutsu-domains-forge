package dev.unlimitedvoid.server;

import dev.unlimitedvoid.MahoragaRules;
import dev.unlimitedvoid.ProgressionRules;
import dev.unlimitedvoid.SukunaProgression;
import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.WorldSlashRules;
import dev.unlimitedvoid.DomainSounds;
import dev.unlimitedvoid.entity.JujutsuNpc;
import dev.unlimitedvoid.entity.MahoragaEntity;
import dev.unlimitedvoid.network.WorldSlashNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID)
public final class WorldSlashService {
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            new ResourceLocation(UnlimitedVoid.ID, "world_slash"));
    private static final String LEARNED = "uv_world_slash_learned";
    private static final String LOAN_ARMED = "uv_world_slash_loan_armed";
    private static final String LOAN_USED = "uv_world_slash_loan_used";
    private static final String READY_AT = "uv_world_slash_ready";
    private static final Map<UUID, Hold> HOLDS = new HashMap<>();

    private static final class Hold {
        final ServerLevel level;
        final Vec3 anchor;
        final long pressed;
        long chant = -1;
        float outstandingCost;

        Hold(ServerPlayer player) {
            level = player.serverLevel();
            anchor = player.position();
            pressed = level.getGameTime();
        }
    }

    public static boolean preparing(ServerPlayer player) { return HOLDS.containsKey(player.getUUID()); }
    public static boolean learned(ServerPlayer player) {
        return ProgressionService.unrestricted(player) || (player.getPersistentData().getBoolean(LEARNED)
                && SukunaProgression.MAHORAGA.unlocked(ProgressionService.fingers(player)));
    }
    private static boolean armed(ServerPlayer player) {
        return player.getPersistentData().getBoolean(LOAN_ARMED) && !player.getPersistentData().getBoolean(LOAN_USED);
    }
    public static int cooldown(ServerPlayer player) {
        return (int)Math.max(0, Math.min(WorldSlashRules.COOLDOWN,
                player.getPersistentData().getLong(READY_AT) - player.level().getGameTime()));
    }
    public static void sync(ServerPlayer player) {
        WorldSlashNetwork.status(player, learned(player), armed(player),
                player.getPersistentData().getBoolean(LOAN_USED), cooldown(player));
    }

    public static void witness(MahoragaEntity attacker, LivingEntity target) {
        if (!(attacker.owner() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator() || !TechniqueLoadoutService.sukuna(player)
                || player.getPersistentData().getBoolean(LEARNED)
                || !SukunaProgression.MAHORAGA.unlocked(ProgressionService.fingers(player))
                || attacker.adaptation(MahoragaRules.Kind.INFINITY) < 4 || player.level() != target.level()
                || player.distanceToSqr(target) > 48 * 48 || !player.hasLineOfSight(target) || !player.hasLineOfSight(attacker)) return;
        Vec3 direction = target.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
        if (player.getLookAngle().dot(direction) < .5) return;
        player.getPersistentData().putBoolean(LEARNED, true);
        tell(player, "world_slash_learned");
        sync(player);
    }

    public static boolean activeInfinity(LivingEntity entity) {
        return entity instanceof JujutsuNpc npc && NpcInfinity.active(npc)
                || entity instanceof ServerPlayer player && PlayerTechniquePassives.infinity(player);
    }

    public static void toggleLoan(ServerPlayer player) {
        if (armed(player)) {
            player.getPersistentData().remove(LOAN_ARMED);
            tell(player, "world_slash_loan_cancel");
        } else if (!learned(player) || player.getPersistentData().getBoolean(LOAN_USED)
                || !canAct(player) || TechniqueLoadoutService.busy(player)
                || BindingVowService.kind(player) != 0 || cooldown(player) != 0 || BindingVowService.energy(player) <= 0) {
            tell(player, "world_slash_loan_unavailable");
        } else {
            player.getPersistentData().putBoolean(LOAN_ARMED, true);
            tell(player, "world_slash_loan_armed");
        }
        sync(player);
    }

    public static void press(ServerPlayer player) {
        if (!canAct(player) || preparing(player)) return;
        if (armed(player)) {
            if (TechniqueLoadoutService.busy(player) || !learned(player) || cooldown(player) != 0
                    || BindingVowService.kind(player) != 0 || BindingVowService.energy(player) <= 0) {
                tell(player, "world_slash_unavailable");
                return;
            }
            player.getPersistentData().remove(LOAN_ARMED);
            player.getPersistentData().putBoolean(LOAN_USED, true);
            BindingVowService.worldSlashBurnout(player);
            cast(player);
            return;
        }
        HOLDS.put(player.getUUID(), new Hold(player));
    }

    public static void release(ServerPlayer player) {
        var hold = HOLDS.get(player.getUUID());
        if (hold == null) return;
        if (!valid(player, hold)) { cancel(player); return; }
        long now = hold.level.getGameTime();
        if (hold.chant < 0 && now - hold.pressed < WorldSlashRules.TAP_TICKS) {
            HOLDS.remove(player.getUUID());
            PlayerSlashService.request(player, false);
            return;
        }
        cancel(player);
        if (hold.chant < 0 || now - hold.chant < WorldSlashRules.CHANT_TICKS) return;
        if (!ProgressionService.spendExact(player, hold.outstandingCost)) return;
        cast(player);
    }

    public static void cancel(ServerPlayer player) {
        var hold = HOLDS.remove(player.getUUID());
        if (hold != null && hold.chant >= 0)
            WorldSlashNetwork.pose(hold.level, player, -1);
    }

    private static boolean canAct(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator() && TechniqueLoadoutService.sukuna(player)
                && !BindingVowService.blocked(player) && !CombatArtsService.amplification(player)
                && !CursedToolCombat.nullified(player) && !DomainService.isCaptive(player.getUUID());
    }

    private static boolean valid(ServerPlayer player, Hold hold) {
        return canAct(player) && player.level() == hold.level && (hold.chant < 0
                || player.position().distanceToSqr(hold.anchor) <= WorldSlashRules.MAX_MOVEMENT_SQUARED);
    }

    private static void startChant(ServerPlayer player, Hold hold, long now) {
        if (!learned(player) || cooldown(player) != 0 || BindingVowService.kind(player) != 0
                || DomainService.ownsDomain(player) || PlayerSlashService.casting(player)
                || FugaService.casting(player.getUUID()) || LimitlessService.hasActive(player.getUUID())) {
            tell(player, learned(player) ? "world_slash_unavailable" : "world_slash_locked");
            cancel(player);
            return;
        }
        float maximum = ProgressionRules.maximum(ProgressionService.xp(player));
        float cost = WorldSlashRules.cost(maximum);
        if (!ProgressionService.unrestricted(player) && BindingVowService.energy(player) < cost) {
            tell(player, "world_slash_energy");
            cancel(player);
            return;
        }
        float deposit = WorldSlashRules.deposit(maximum);
        if (!ProgressionService.spendExact(player, deposit)) { cancel(player); return; }
        hold.outstandingCost = cost - deposit;
        hold.chant = now;
        WorldSlashNetwork.pose(hold.level, player, now);
        hold.level.playSound(null, player, DomainSounds.SLASH_WIND.get(), SoundSource.PLAYERS, DomainSounds.gain(.8f), .55f);
        tell(player, "world_slash_chant");
    }

    private static void cast(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        player.getPersistentData().putLong(READY_AT, level.getGameTime() + WorldSlashRules.COOLDOWN);
        Vec3 from = player.getEyePosition();
        Vec3 direction = player.getLookAngle();
        Vec3 to = from;
        for (double distance = .5; distance <= WorldSlashRules.RANGE; distance += .5) {
            Vec3 sample = from.add(direction.scale(distance));
            if (!level.hasChunkAt(BlockPos.containing(sample))) break;
            to = sample;
        }
        Vec3 end = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        WorldSlashNetwork.impact(level, from, end);
        player.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, player, DomainSounds.SLASH_HIT.get(), SoundSource.PLAYERS, DomainSounds.gain(1.2f), .5f);
        var source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE), player);
        double margin = WorldSlashRules.REACH_MARGIN;
        for (var target : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(margin),
                entity -> DomainService.fugaEligible(entity, player))) {
            AABB hitbox = target.getBoundingBox().inflate(margin);
            if ((hitbox.contains(from) || hitbox.clip(from, end).isPresent()) && player.hasLineOfSight(target))
                target.hurt(source, target.getHealth() + target.getAbsorptionAmount() + 1);
        }
        sync(player);
    }

    private static void tell(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.unlimitedvoid." + key), true);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (player.tickCount % 20 == 0) sync(player);
        var hold = HOLDS.get(player.getUUID());
        if (hold == null) return;
        long now = hold.level.getGameTime();
        if (!valid(player, hold) || now - hold.pressed >= WorldSlashRules.HOLD_TIMEOUT) {
            cancel(player);
            return;
        }
        if (hold.chant < 0 && now - hold.pressed >= WorldSlashRules.TAP_TICKS) {
            if (player.position().distanceToSqr(hold.anchor) <= WorldSlashRules.MAX_MOVEMENT_SQUARED) startChant(player, hold, now);
            else cancel(player);
        } else if (hold.chant >= 0) {
            long age = now - hold.chant;
            if(now % 5 == 0) {
                Vec3 eye = player.getEyePosition().add(player.getLookAngle().scale(.6));
                hold.level.sendParticles(ParticleTypes.CRIT, eye.x, eye.y - .45, eye.z, 4, .2, .15, .2, .03);
            }
            if (age == 16) tell(player, "world_slash_chant_middle");
            if (age == 33) tell(player, "world_slash_chant_end");
            if (age == WorldSlashRules.CHANT_TICKS) tell(player, "world_slash_release");
        }
    }

    @SubscribeEvent public static void damaged(LivingDamageEvent event) {
        if (event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) cancel(player);
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            var hold = HOLDS.get(target.getUUID());
            if (hold != null && hold.chant >= 0) WorldSlashNetwork.poseTo(viewer, target, hold.chant);
        }
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        var old = event.getOriginal().getPersistentData();
        var data = event.getEntity().getPersistentData();
        for (String key : new String[]{LEARNED, LOAN_ARMED, LOAN_USED, READY_AT})
            if (old.contains(key)) data.put(key, old.get(key).copy());
    }
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppingEvent event) { HOLDS.clear(); }

    private WorldSlashService() {}
}
