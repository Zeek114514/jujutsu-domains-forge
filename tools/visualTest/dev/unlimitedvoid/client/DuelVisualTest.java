package dev.unlimitedvoid.client;

import com.mojang.logging.LogUtils;
import dev.unlimitedvoid.DomainEntities;
import dev.unlimitedvoid.LimitlessKind;
import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.entity.JujutsuNpc;
import dev.unlimitedvoid.server.CombatArtsService;
import dev.unlimitedvoid.server.NpcControlService;
import dev.unlimitedvoid.server.NpcTechniqueService;
import dev.unlimitedvoid.server.WorldSlashService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

/** Exercises the registered goals through living NPCs and counts damage at contact. */
@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID, value = Dist.CLIENT)
public final class DuelVisualTest {
    private static final int FLOOR = -60;
    private static boolean opened, finished, rushed, withdrew, amplifiedPunch, counterSlash;
    private static int tick, checks, firstGojoPunch, gojoHits, sukunaHits, distantSlashes;
    private static double furthest;
    private static JujutsuNpc gojo, sukuna;
    private static Husk dummy;
    private static StrikeSample sample, duelSample, rangedSample;

    @SubscribeEvent
    public static void open(TickEvent.ClientTickEvent event) {
        if (!Boolean.getBoolean("uv.duelTest") || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        GLFW.glfwHideWindow(mc.getWindow().getWindow());
        if (opened || !(mc.screen instanceof TitleScreen)) return;
        opened = true;
        mc.createWorldOpenFlows().createFreshLevel("Duel-QA", new LevelSettings("Duel QA", GameType.CREATIVE,
                false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                new WorldOptions(1223, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    @SubscribeEvent
    public static void damage(LivingDamageEvent event) {
        if (!Boolean.getBoolean("uv.duelTest") || event.getAmount() <= 0) return;
        if (event.getEntity() == sukuna && event.getSource().getEntity() == gojo) gojoHits++;
        if (event.getEntity() == gojo && event.getSource().getEntity() == sukuna) sukunaHits++;
        if (sample != null && event.getEntity() == sample.target && event.getSource().getEntity() == sukuna
                && event.getSource().is(DamageTypes.MOB_ATTACK)) {
            if (sukuna.getPersistentData().getBoolean("uv_slash_damage")) sample.slashHits++;
            else if (sukuna.punchKind() == 2) sample.punchHits++;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void blockedSlash(LivingAttackEvent event) {
        if (sample != null && event.isCanceled() && event.getEntity() == sample.target
                && event.getSource().getEntity() == sukuna && sukuna.getPersistentData().getBoolean("uv_slash_damage")
                && sample.target instanceof JujutsuNpc caster && WorldSlashService.activeInfinity(caster)
                && !NpcTechniqueService.protectedLastResort(caster)) {
            sample.blockedSlashes++;
        }
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event) {
        if (!Boolean.getBoolean("uv.duelTest") || finished || event.phase != TickEvent.Phase.END) return;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getPlayerList().getPlayers().isEmpty()) return;
        try {
            run(server.getPlayerList().getPlayers().get(0));
        } catch (Throwable failure) {
            finished = true;
            LogUtils.getLogger().error("DUEL_FAIL tick=" + tick, failure);
            Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }
    }

    private static void run(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        tick++;
        if (tick == 1) {
            player.setGameMode(GameType.SPECTATOR);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, player.server);
            player.teleportTo(level, 6, FLOOR + 2, -7, 35, 12);
        }
        if (tick == 60) {
            for (var pos : BlockPos.betweenClosed(-15, FLOOR - 1, -15, 15, FLOOR - 1, 15)) {
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
            pair(level, DomainEntities.AWAKENED_GOJO.get(), true, false, 1.8);
            check(CombatArtsService.amplify(sukuna), "visible stationary Sukuna has Domain Amplification");
        }
        if (gojo != null) observe();
        if (sample != null) sample.observe();
        if (tick == 84) {
            check(firstGojoPunch == 1 && gojoHits > 0, "awakened Gojo opens with a landed Red fist against amplification");
            pair(level, DomainEntities.STUDENT_GOJO.get(), true, false, 1.8);
            check(CombatArtsService.amplify(sukuna), "student comparison uses the same amplification");
        }
        if (tick == 108) {
            check(firstGojoPunch == 0 && gojoHits > 0, "student Gojo retains Blue fists against the same opponent");
            pair(level, DomainEntities.STUDENT_GOJO.get(), true, false, 5);
            wall(level, true);
            sukuna.beginMahoragaSummon(UUID.randomUUID());
        }
        if (tick == 120) {
            check(!gojo.hasLineOfSight(sukuna) && !rushed && gojoHits == 0, "Gojo cannot read a summon through a wall");
            wall(level, false);
        }
        if (tick == 161) {
            check(rushed && gojoHits > 0 && firstGojoPunch == 0, "visible summon prompts Gojo to rush in and land a Blue fist");
            pair(level, DomainEntities.AWAKENED_GOJO.get(), false, true, 8);
        }
        if (tick == 202) {
            check(distantSlashes == 0 && amplifiedPunch && sukunaHits > 0,
                    "Sukuna closes on Infinity and lands an amplified punch without wasting a distant slash");
            pair(level, DomainEntities.AWAKENED_GOJO.get(), false, true, 6);
            check(CombatArtsService.amplify(gojo), "Gojo's amplification suspends Infinity during the punish fixture");
            gojo.stagger(true);
        }
        if (tick == 224) {
            check(counterSlash && sukunaHits > 0, "Sukuna punishes an exposed Gojo with a ranged slash that lands");
            pair(level, DomainEntities.STUDENT_GOJO.get(), true, true, 7);
            check(NpcTechniqueService.start(gojo, LimitlessKind.PURPLE, null, true), "visible self-detonation enters its rise");
        }
        if (tick == 258) {
            check(withdrew && furthest > 8.5, "Sukuna retreats across actual ground from the rising Purple, distance=" + furthest);
        }
        if (tick == 450) {
            check(!NpcTechniqueService.protectedLastResort(gojo) && furthest >= 64 && sukuna.isAlive(),
                    "Sukuna escapes the full blast on open ground, maximum distance=" + furthest);
        }
        if (tick == 640) {
            check(amplifiedPunch && sukunaHits > 0, "Sukuna closes again and lands a punch after evacuating beyond scan range"
                    + ", Gojo=" + gojo.position() + ", Sukuna=" + sukuna.position() + ", hits=" + sukunaHits);
            pair(level, DomainEntities.AWAKENED_GOJO.get(), false, true, 4);
            wall(level, true);
        }
        if (tick == 660) {
            check(!sukuna.hasLineOfSight(gojo) && !CombatArtsService.amplification(sukuna)
                            && !sukuna.getPersistentData().contains("uv_amp_ready"),
                    "Sukuna does not spend amplification against a concealed Gojo");
            wall(level, false);
            pair(level, DomainEntities.SHINJUKU_GOJO.get(), true, true, 8);
            sample = new StrikeSample("Shinjuku duel", gojo);
        }
        if (tick == 840) {
            check(gojoHits > 0 && sukunaHits > 0, "autonomous Shinjuku duel deals damage both ways, Gojo=" + gojoHits + " Sukuna=" + sukunaHits);
        }
        if (tick == 1060) {
            sample.report();
            duelSample = sample;
            NpcControlService.stop(gojo);
            NpcControlService.stop(sukuna);
            gojo.discard();
            sukuna.discard();
            gojo = null;
            dummy = new Husk(EntityType.HUSK, level);
            dummy.moveTo(.5, FLOOR, 10.5, 0, 0);
            dummy.setNoAi(true);
            dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            dummy.setHealth(dummy.getMaxHealth());
            dummy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            level.addFreshEntity(dummy);
            sukuna = spawn(level, DomainEntities.SUKUNA_16.get(), true, .5);
            // Hold distance to measure the ranged decision without closing into a melee fixture.
            sukuna.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            sample = new StrikeSample("ordinary ranged", dummy);
        }
        if (tick == 1220) {
            sample.report();
            rangedSample = sample;
            sukuna.discard();
            sukuna = spawn(level, DomainEntities.SUKUNA_16.get(), true, 8.8);
            dummy.setHealth(dummy.getMaxHealth());
            sample = new StrikeSample("ordinary melee", dummy);
        }
        if (tick == 1380) {
            sample.report();
            check(duelSample.slashes() >= 2 && duelSample.punches > 0 && duelSample.blockedSlashes > 0
                            && duelSample.amplifiedSlashes == 0,
                    "autonomous 20-second duel mixes punches and slashes, with Infinity blocking ordinary slashes");
            check(rangedSample.dismantles >= 4 && rangedSample.slashHits >= 3 && rangedSample.cleaves == 0,
                    "Sukuna repeatedly uses Dismantle on a visible ordinary target at ten blocks");
            check(sample.cleaves >= 3 && sample.slashHits >= 3 && sample.punches > 0,
                    "close ordinary combat includes repeated landed Cleaves and punches");
            finished = true;
            LogUtils.getLogger().info("DUEL_TEST_COMPLETE checks={}", checks);
            Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }
    }

    private static final class StrikeSample {
        private final String label;
        private final LivingEntity target;
        private final int started = tick;
        private final float startHealth;
        private long lastStrike = Long.MIN_VALUE;
        private int punches, dismantles, cleaves, punchHits, slashHits, blockedSlashes, amplifiedSlashes;

        StrikeSample(String label, LivingEntity target) {
            this.label = label;
            this.target = target;
            this.startHealth = target.getHealth();
        }

        void observe() {
            int kind = sukuna.punchKind();
            long strikeStart = sukuna.level().getGameTime() - (int) sukuna.punchAge(0);
            if (kind < 2 || strikeStart == lastStrike) return;
            lastStrike = strikeStart;
            switch (kind) {
                case 2 -> punches++;
                case 3 -> dismantles++;
                case 4 -> cleaves++;
            }
            if (kind >= 3 && CombatArtsService.amplification(sukuna)) amplifiedSlashes++;
        }

        int slashes() { return dismantles + cleaves; }

        void report() {
            LogUtils.getLogger().info("DUEL_STRIKES {} ticks={} punches={} dismantles={} cleaves={} punchHits={} slashHits={} infinityBlocks={} amplifiedSlashes={} targetHP={}->{}",
                    label, tick - started, punches, dismantles, cleaves, punchHits, slashHits, blockedSlashes,
                    amplifiedSlashes, startHealth, target.getHealth());
        }
    }

    private static void observe() {
        if (firstGojoPunch < 0 && gojo.punchKind() >= 0) firstGojoPunch = gojo.punchKind();
        rushed |= gojo.tactic() == 3;
        withdrew |= sukuna.tactic() == JujutsuNpc.EVADE_PURPLE;
        amplifiedPunch |= sukuna.punchKind() == 2 && CombatArtsService.amplification(sukuna);
        if (sukuna.punchKind() == 3) distantSlashes++;
        counterSlash |= sukuna.punchKind() == 3 && sukuna.tactic() == 3;
        furthest = Math.max(furthest, Math.hypot(sukuna.getX() - .5, sukuna.getZ() - .5));
    }

    private static void pair(ServerLevel level, EntityType<JujutsuNpc> gojoType,
                             boolean gojoAi, boolean sukunaAi, double distance) {
        if (gojo != null) {
            NpcTechniqueService.clearArenaActor(gojo);
            gojo.discard();
            sukuna.discard();
        }
        gojo = spawn(level, gojoType, gojoAi, .5);
        sukuna = spawn(level, DomainEntities.MEGUMI_SUKUNA.get(), sukunaAi, .5 + distance);
        firstGojoPunch = -1;
        gojoHits = sukunaHits = distantSlashes = 0;
        rushed = withdrew = amplifiedPunch = counterSlash = false;
        furthest = distance;
    }

    private static JujutsuNpc spawn(ServerLevel level, EntityType<JujutsuNpc> type, boolean ai, double z) {
        JujutsuNpc actor = type.create(level);
        actor.moveTo(.5, FLOOR, z, 0, 0);
        actor.setOnGround(true);
        actor.setNoAi(!ai);
        actor.getRandom().setSeed(10433);
        // Keep chance-based vows separate from the specific openings under test.
        actor.getPersistentData().putLong("uv_vow_roll", level.getGameTime() + 220);
        level.addFreshEntity(actor);
        return actor;
    }

    private static void wall(ServerLevel level, boolean present) {
        for (var pos : BlockPos.betweenClosed(-8, FLOOR, 2, 8, FLOOR + 3, 2)) {
            level.setBlockAndUpdate(pos, (present ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        }
    }

    private static void check(boolean result, String label) {
        if (!result) throw new AssertionError(label);
        checks++;
        LogUtils.getLogger().info("DUEL_PASS {}", label);
    }
}
