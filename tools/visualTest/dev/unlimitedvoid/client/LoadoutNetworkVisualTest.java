package dev.unlimitedvoid.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.unlimitedvoid.TechniqueForm;
import dev.unlimitedvoid.entity.MahoragaEntity;
import dev.unlimitedvoid.server.PlayerSummonService;
import dev.unlimitedvoid.server.TechniqueLoadoutService;
import dev.unlimitedvoid.server.WorldSlashService;
import dev.unlimitedvoid.server.ProgressionService;
import dev.unlimitedvoid.server.PlayerTechniquePassives;
import dev.unlimitedvoid.network.WorldSlashNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import dev.unlimitedvoid.UnlimitedVoid;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Two independent clients exchange gameplay over TCP. Marker files only order QA actions. */
@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID, value = Dist.CLIENT)
public final class LoadoutNetworkVisualTest {
    private static final Path ready = Path.of(System.getProperty("uv.readyFile", "loadout-network-ready"));
    private static int stage, checks;
    private static long stageStart = System.nanoTime();
    private static boolean started, failed, sawFade;
    private static UUID summon;
    private static final AtomicInteger voices = new AtomicInteger();
    private static final AtomicInteger gojoVoices = new AtomicInteger();
    private static final AtomicInteger slashPlayerDeaths = new AtomicInteger();

    @SubscribeEvent
    public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (Boolean.getBoolean("uv.fugaNetwork") && event.getEntity() instanceof ServerPlayer
                && event.getSource().is(WorldSlashService.DAMAGE)) slashPlayerDeaths.incrementAndGet();
    }

    @SubscribeEvent
    public static void sound(PlaySoundSourceEvent event) {
        if (!Boolean.getBoolean("uv.loadoutTest")) return;
        switch (event.getSound().getLocation().toString()) {
            case "unlimitedvoid:sukuna_transform_voice" -> voices.incrementAndGet();
            case "unlimitedvoid:gojo_transform_voice" -> gojoVoices.incrementAndGet();
        }
    }

    static void tick(Minecraft mc) {
        if (failed) return;
        try {
            boolean observer = Boolean.getBoolean("uv.fugaObserver");
            if (!started && mc.screen instanceof TitleScreen) {
                started = true;
                if (observer) {
                    var address = "127.0.0.1:" + Files.readString(ready).trim();
                    ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(address),
                            new ServerData("Loadout QA", address, false), false);
                } else {
                    mc.createWorldOpenFlows().createFreshLevel("Loadout-Network-QA",
                            new LevelSettings("Loadout Network QA", GameType.CREATIVE, false,
                                    Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                            new WorldOptions(12345, false, false),
                            access -> access.registryOrThrow(Registries.WORLD_PRESET)
                                    .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                }
            }
            if (mc.screen instanceof DisconnectedScreen)
                throw new AssertionError("Client disconnected at stage " + stage + ": " + mc.screen.getNarrationMessage().getString());
            if (Files.exists(marker("failed"))) throw new AssertionError("Peer failed at stage " + stage);
            if (System.nanoTime() - stageStart > 110_000_000_000L)
                throw new AssertionError("Timed out at stage " + stage);
            if (mc.level == null || mc.player == null) return;
            if (mc.screen instanceof TechniqueLoadoutClient.FormScreen formScreen) {
                int choice = observer && !signaled("observer-gojo") ? GLFW.GLFW_KEY_1 : GLFW.GLFW_KEY_2;
                formScreen.keyPressed(choice, 0, 0);
                return;
            }
            if (mc.screen != null) return;
            if (observer) observer(mc);
            else host(mc);
        } catch (Exception | AssertionError e) {
            fail(mc, e);
        }
    }

    private static void host(Minecraft mc) {
        switch (stage) {
            case 0 -> {
                server(mc, p -> {
                    var level = p.serverLevel();
                    level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.server);
                    level.setDefaultSpawnPos(new BlockPos(0, -60, 0), 0);
                    p.teleportTo(level, .5, -60, .5, 0, 0);
                    p.setGameMode(GameType.SPECTATOR);
                    check(!TechniqueLoadoutService.change(p, TechniqueForm.SUKUNA), "server rejects a spectator transformation");
                    p.setGameMode(GameType.CREATIVE);
                    signal("setup");
                });
                next();
            }
            case 1 -> {
                if (!signaled("setup") || mc.player.tickCount < 45) return;
                tap(GLFW.GLFW_KEY_J);
                next();
            }
            case 2 -> {
                if (!TechniqueLoadoutClient.sukuna() || SukunaMarkings.weight(mc.player.getUUID(), 12, 0) < .99f) return;
                check(voices.get() == 1, "host plays one voice for its successful switch and none for the rejected switch");
                server(mc, p -> {
                    check(TechniqueLoadoutService.sukuna(p), "host switched to Sukuna before the second player connected");
                    try {
                        int port = HttpUtil.getAvailablePort();
                        p.server.setUsesAuthentication(false);
                        p.server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), port);
                        Files.writeString(ready, Integer.toString(port));
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
                next();
            }
            case 3 -> {
                if (!signaled("joined")) return;
                server(mc, p -> {
                    var viewer = p.server.getPlayerList().getPlayerByName("FugaObserver");
                    check(viewer != null && viewer != p && p.server.getPlayerList().getPlayerCount() == 2,
                            "two distinct players connected to the server");
                    check(TechniqueLoadoutService.form(viewer)==TechniqueForm.SELF, "new player has an independent self form");
                    viewer.teleportTo(p.serverLevel(), .5, -60, 5.5, 180, 0);
                    signal("positioned");
                });
                next();
            }
            case 4 -> {
                if (!signaled("saw-form")) return;
                mc.options.keyShift.setDown(true);
                next();
            }
            case 5 -> {
                if (!mc.player.isShiftKeyDown()) return;
                tap(GLFW.GLFW_KEY_C);
                next();
            }
            case 6 -> {
                if (!signaled("saw-pet")) return;
                mc.options.keyShift.setDown(false);
                server(mc, p -> {
                    var viewer = p.server.getPlayerList().getPlayerByName("FugaObserver");
                    var entity = p.serverLevel().getEntity(p.getPersistentData().getUUID("uv_player_mahoraga"));
                    check(entity instanceof MahoragaEntity pet && pet.owner() == p, "summon belongs to the player who cast it");
                    check(PlayerSummonService.cooldown(p) > 0 && PlayerSummonService.cooldown(viewer) == 0,
                            "summoning only spends the caster's cooldown");
                    signal("verified-pet");
                });
                next();
            }
            case 7 -> {
                if (!signaled("verified-pet")) return;
                tap(GLFW.GLFW_KEY_J);
                next();
            }
            case 8 -> {
                if (!signaled("switched")) return;
                var viewer = mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElse(null);
                if (viewer == null || SukunaMarkings.weight(viewer.getUUID(), 12, 0) < .99f) return;
                check(TechniqueLoadoutClient.self(), "observer changing form leaves the host HUD on self");
                check(SukunaMarkings.weight(mc.player.getUUID(), 0, 0) == 0, "host and observer have separate marking states");
                check(voices.get() == 2, "host plays the nearby observer's transformation voice exactly once");
                check(gojoVoices.get() == 1, "host plays the nearby observer's Gojo voice exactly once");
                server(mc, p -> {
                    var remote = p.server.getPlayerList().getPlayerByName("FugaObserver");
                    check(TechniqueLoadoutService.form(p)==TechniqueForm.SELF && TechniqueLoadoutService.sukuna(remote),
                            "server received the observer's own switch over TCP");
                    p.serverLevel().getGameRules().getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(true,p.server);
                    p.teleportTo(p.serverLevel(),.5,-60,10.5,180,0);
                    p.setNoGravity(true);
                    remote.teleportTo(p.serverLevel(),.5,-60,.5,0,0);
                    remote.setNoGravity(true);
                    signal("slash-positioned");
                });
                next();
            }
            case 9 -> {
                if (!signaled("creative-slashed")) return;
                server(mc,p -> {
                    var remote = p.server.getPlayerList().getPlayerByName("FugaObserver");
                    check(WorldSlashService.cooldown(remote)>0 && p.isAlive() && p.getHealth()==p.getMaxHealth(),
                            "actual charged slash preserves creative target protection");
                    remote.getPersistentData().remove("uv_world_slash_ready");
                    p.setGameMode(GameType.SURVIVAL);
                    ProgressionService.data(p).putInt("Path",1);
                    check(TechniqueLoadoutService.change(p,TechniqueForm.GOJO)&&PlayerTechniquePassives.infinity(p),
                            "target is a full-health survival player with Infinity");
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,200,4));
                    p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
                    signal("survival-positioned");
                });
                next();
            }
            case 10 -> {
                if(slashPlayerDeaths.get()==0) return;
                check(slashPlayerDeaths.get()==1,"instant World Slash kills the full-health Infinity player despite resistance and totem");
                signal("host-finished");
                next();
            }
            case 11 -> {
                if (!signaled("observer-finished")) return;
                LogUtils.getLogger().info("LOADOUT_TEST_COMPLETE network=true checks={}", checks);
                next();
                mc.stop();
            }
        }
    }

    private static void observer(Minecraft mc) {
        if (stage == 0) {
            check(mc.getSingleplayerServer() == null, "observer runs a separate remote client");
            signal("joined");
            next();
        }
        var host = mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElse(null);
        if (host == null) return;
        float weight = SukunaMarkings.weight(host.getUUID(), 0, 0);
        switch (stage) {
            case 1 -> {
                if (!signaled("positioned") || mc.player.distanceTo(host) > 6 || weight < .99f
                        || SukunaMarkings.faceQuads == 0) return;
                check(TechniqueLoadoutClient.self(), "remote Sukuna does not change the observer HUD");
                check(voices.get() == 0, "joining after a transformation does not replay its voice");
                check(SukunaMarkings.weight(mc.player.getUUID(), 0, 0) == 0, "new observer has no local markings");
                check(SukunaMarkings.weight(host.getUUID(), 12, 0) > .99f && SukunaMarkings.armQuads > 0,
                        "late tracking restores and renders the host's full face and arm markings");
                Screenshot.grab(mc.gameDirectory, "loadout-remote-sukuna.png", mc.getMainRenderTarget(), c -> {});
                signal("saw-form");
                next();
            }
            case 2 -> {
                var pets = mc.level.getEntitiesOfClass(MahoragaEntity.class, mc.player.getBoundingBox().inflate(24));
                if (pets.isEmpty() || pets.get(0).ownerId().isEmpty()) return;
                var pet = pets.get(0);
                check(pets.size() == 1 && pet.ownerId().orElseThrow().equals(host.getUUID()),
                        "observer sees exactly one summon with the remote owner's UUID");
                summon = pet.getUUID();
                signal("saw-pet");
                next();
            }
            case 3 -> {
                if (weight > 0 && weight < 1) sawFade = true;
                if (weight != 0) return;
                if (mc.level.getEntitiesOfClass(MahoragaEntity.class, mc.player.getBoundingBox().inflate(48))
                        .stream().anyMatch(p -> p.getUUID().equals(summon))) return;
                check(sawFade, "observer sees intermediate frames of the host's reverse transformation");
                check(voices.get() == 0 && gojoVoices.get() == 0, "returning to self is silent for nearby players");
                check(TechniqueLoadoutClient.self(), "observer retained its form when the host dismissed the summon");
                check(SukunaMarkings.weight(host.getUUID(), 12, 0) == 0, "remote arm markings disappear with the dismissed summon");
                tap(GLFW.GLFW_KEY_J);
                next();
            }
            case 4 -> {
                if (!TechniqueLoadoutClient.gojo() || gojoVoices.get() == 0) return;
                check(gojoVoices.get() == 1 && SukunaMarkings.weight(mc.player.getUUID(), 0, 0) == 0,
                        "observer's Gojo transformation plays one voice with no Sukuna markings");
                signal("observer-gojo");
                gojoAt = mc.level.getGameTime();
                next();
            }
            case 5 -> {
                if (mc.level.getGameTime() - gojoAt < 35) return;
                tap(GLFW.GLFW_KEY_J);
                next();
            }
            case 6 -> {
                if (!TechniqueLoadoutClient.self()) return;
                tap(GLFW.GLFW_KEY_J);
                next();
            }
            case 7 -> {
                if (!TechniqueLoadoutClient.sukuna() || SukunaMarkings.weight(mc.player.getUUID(), 12, 0) < .99f) return;
                check(SukunaMarkings.weight(host.getUUID(), 0, 0) == 0, "observer's own J key changes only its form");
                check(voices.get() == 1, "observer's own successful transformation plays exactly one voice");
                signal("switched");
                next();
            }
            case 8 -> {
                if (!signaled("slash-positioned") || mc.player.distanceToSqr(.5,-60,.5)>.1) return;
                var key = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Z);
                KeyMapping.set(key,true);
                KeyMapping.click(key);
                slashAt = mc.level.getGameTime();
                next();
            }
            case 9 -> {
                if (mc.level.getGameTime() - slashAt < 64) return;
                KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Z),false);
                slashAt = mc.level.getGameTime();
                next();
            }
            case 10 -> {
                if (mc.level.getGameTime() - slashAt < 10) return;
                signal("creative-slashed");
                next();
            }
            case 11 -> {
                if (!signaled("survival-positioned")) return;
                WorldSlashNetwork.input(WorldSlashNetwork.Action.TOGGLE_LOAN);
                next();
            }
            case 12 -> {
                if (!WorldSlashClient.loanArmed()) return;
                tap(GLFW.GLFW_KEY_Z);
                next();
            }
            case 13 -> {
                if (!signaled("host-finished")) return;
                check(WorldSlashClient.loanUsed(),"instant vow is consumed over TCP");
                LogUtils.getLogger().info("LOADOUT_OBSERVER_COMPLETE checks={}", checks);
                signal("observer-finished");
                next();
                mc.stop();
            }
        }
    }

    private static long gojoAt, slashAt;

    private static void server(Minecraft mc, Consumer<ServerPlayer> task) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                task.accept(server.getPlayerList().getPlayerByName("FugaHost"));
            } catch (Exception | AssertionError e) {
                mc.execute(() -> fail(mc, e));
            }
        });
    }

    private static void tap(int code) {
        KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(code));
    }

    private static void next() {
        stage++;
        stageStart = System.nanoTime();
    }

    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
        checks++;
        LogUtils.getLogger().info("LOADOUT_NETWORK_PASS {}", description);
    }

    private static Path marker(String name) { return ready.resolveSibling("loadout-" + name); }
    private static boolean signaled(String name) { return Files.exists(marker(name)); }
    private static void signal(String name) {
        try {
            Files.createFile(marker(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void fail(Minecraft mc, Throwable error) {
        failed = true;
        LogUtils.getLogger().error("LOADOUT_FAIL network stage " + stage, error);
        if (!signaled("failed")) signal("failed");
        mc.stop();
    }
}
