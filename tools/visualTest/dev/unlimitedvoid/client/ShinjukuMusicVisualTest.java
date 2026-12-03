package dev.unlimitedvoid.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.network.CombatArtsNetwork;
import dev.unlimitedvoid.server.ArenaService;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlayStreamingSourceEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID, value = Dist.CLIENT)
public final class ShinjukuMusicVisualTest {
    private static volatile ShinjukuMusic.Track full, chorus;
    private static volatile int fullStreams, chorusStreams;
    private static int age, checks;
    private static boolean starting;

    @SubscribeEvent public static void streaming(PlayStreamingSourceEvent event) {
        if (!Boolean.getBoolean("uv.musicTest") || !(event.getSound() instanceof ShinjukuMusic.Track track)) return;
        if (track.recording == ShinjukuMusic.Recording.FULL) { full = track; fullStreams++; }
        else { chorus = track; chorusStreams++; }
    }

    private static void check(boolean result, String label) {
        if (!result) throw new AssertionError("MUSIC_FAIL " + label);
        checks++;
        LogUtils.getLogger().info("MUSIC_PASS {}", label);
    }

    private static void button(Minecraft mc, String key) {
        ((Button)mc.screen.children().stream().filter(child -> child instanceof Button button
                && button.getMessage().getContents() instanceof TranslatableContents text && text.getKey().equals(key))
                .findFirst().orElseThrow()).onPress();
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (!Boolean.getBoolean("uv.musicTest") || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        GLFW.glfwHideWindow(mc.getWindow().getWindow());
        if (!starting && mc.screen instanceof TitleScreen) {
            starting = true;
            mc.createWorldOpenFlows().createFreshLevel("Shinjuku-Music-QA",
                    new LevelSettings("Music QA", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                            new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1222, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions());
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        var sound = mc.getSoundManager();
        switch (++age) {
            case 40 -> KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_R));
            case 55 -> {
                check(mc.screen instanceof ArenaSetupScreen, "actual R key opens arena music controls");
                button(mc, "screen.unlimitedvoid.rain_love_play");
            }
            case 78 -> {
                check(fullStreams == 1 && full != null && !full.isLooping() && sound.isActive(full),
                        "manual full track opens a native non-looping stream without an arena");
                button(mc, "screen.unlimitedvoid.rain_love_stop");
            }
            case 98 -> {
                check(!sound.isActive(full) && !ShinjukuMusic.manualPlaying(), "manual stop closes the stream");
                button(mc, "screen.unlimitedvoid.rain_love_auto");
                CombatArtsNetwork.arena(0,6,6,1,1,false);
            }
            case 130 -> {
                check(chorusStreams == 0, "unrelated match never starts the chorus");
                CombatArtsNetwork.arena(1,6,6,1,1,false);
            }
            case 155 -> CombatArtsNetwork.arena(0,2,4,1,1,false);
            case 200 -> {
                check(chorusStreams == 1 && chorus != null && chorus.isLooping() && sound.isActive(chorus),
                        "Shinjuku arena chorus remains active beyond multiple 0.6-second loops");
                button(mc, "screen.unlimitedvoid.rain_love_play");
            }
            case 225 -> check(fullStreams == 2 && sound.isActive(full) && !sound.isActive(chorus),
                    "manual full track replaces the ongoing chorus without overlap");
            case 316 -> {
                check(!sound.isActive(full) && chorusStreams == 2 && sound.isActive(chorus),
                        "natural full-track finish restores the still-active battle chorus");
                var server = mc.getSingleplayerServer();
                server.execute(() -> {
                    var player = server.getPlayerList().getPlayers().get(0);
                    var actors = ArenaService.actors(player);
                    if (actors.size() == 2) actors.get(1).discard();
                });
            }
            case 355 -> check(!sound.isActive(chorus), "arena finish notification fades and stops the chorus");
            case 370 -> {
                LogUtils.getLogger().info("MUSIC_TEST_COMPLETE checks={}", checks);
                mc.stop();
            }
        }
    }
}
