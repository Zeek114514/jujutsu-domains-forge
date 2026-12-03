package dev.unlimitedvoid.client;

import com.mojang.blaze3d.audio.OggAudioStream;
import dev.unlimitedvoid.UnlimitedVoid;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.LoopingAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID, value = Dist.CLIENT)
public final class ShinjukuMusic {
    private static final ResourceLocation ID = new ResourceLocation(UnlimitedVoid.ID, "shinjuku_local_music");
    private static final float VOLUME = .55f;
    private static ClientLevel level;
    private static Track track;
    private static boolean battle;
    private static boolean attemptedChorus;

    enum Recording {
        FULL("rain-love-full.ogg"), CHORUS("rain-love-chorus.ogg");
        final String name;
        Recording(String name) { this.name = name; }

        Path localFile() {
            return Minecraft.getInstance().gameDirectory.toPath().resolve("jujutsu-music").resolve(name);
        }
    }

    public static void battle(boolean active) {
        updateLevel();
        if (battle == active) return;
        battle = active;
        attemptedChorus = false;
        if (!active && track != null && track.recording == Recording.CHORUS) track.fading = true;
        if (active) playChorus();
    }

    static boolean manualPlaying() { return track != null && track.recording == Recording.FULL; }

    static void toggleFull() {
        updateLevel();
        if (manualPlaying()) {
            stopImmediate();
            attemptedChorus = false;
            playChorus();
            return;
        }
        if (!Files.isRegularFile(Recording.FULL.localFile())) {
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.displayClientMessage(
                    Component.translatable("message.unlimitedvoid.rain_love_missing", Recording.FULL.name), true);
            return;
        }
        play(Recording.FULL);
    }

    static void preferenceChanged() {
        updateLevel();
        attemptedChorus = false;
        if (!ClientQuality.shinjukuMusic() && track != null && track.recording == Recording.CHORUS) {
            track.fading = true;
        } else playChorus();
    }

    private static void playChorus() {
        if (!battle || manualPlaying() || attemptedChorus || !ClientQuality.shinjukuMusic()) return;
        attemptedChorus = true;
        if (Files.isRegularFile(Recording.CHORUS.localFile())) play(Recording.CHORUS);
        else if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.displayClientMessage(
                Component.translatable("message.unlimitedvoid.rain_love_missing", Recording.CHORUS.name), true);
    }

    private static void play(Recording recording) {
        stopImmediate();
        Minecraft.getInstance().getMusicManager().stopPlaying();
        track = new Track(recording);
        Minecraft.getInstance().getSoundManager().play(track);
    }

    private static void stopImmediate() {
        if (track != null) {
            Minecraft.getInstance().getSoundManager().stop(track);
            track = null;
        }
    }

    private static void updateLevel() {
        var current = Minecraft.getInstance().level;
        if (level == current) return;
        level = current;
        stopImmediate();
        battle = attemptedChorus = false;
    }

    @SubscribeEvent
    public static void suppressVanillaMusic(net.minecraftforge.client.event.sound.PlaySoundEvent event) {
        var sound = event.getSound();
        if (track != null && sound != null && sound.getSource() == SoundSource.MUSIC
                && sound.getLocation().getNamespace().equals("minecraft")) event.setSound(null);
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        updateLevel();
        if (track == null || Minecraft.getInstance().isPaused()) return;
        if (track.isStopped() || (++track.age > 20 && !Minecraft.getInstance().getSoundManager().isActive(track))) {
            boolean wasManual = manualPlaying();
            track = null;
            if (wasManual) {
                attemptedChorus = false;
                playChorus();
            }
        }
    }

    static final class Track extends AbstractTickableSoundInstance {
        private static final WeighedSoundEvents EVENT = new WeighedSoundEvents(ID, null);
        static {
            EVENT.addSound(new Sound(ID.toString(), ConstantFloat.of(1), ConstantFloat.of(1), 1,
                    Sound.Type.FILE, true, false, 0));
        }

        final Recording recording;
        boolean fading;
        int age;

        Track(Recording recording) {
            super(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(ID), SoundSource.MUSIC, RandomSource.create());
            this.recording = recording;
            relative = true;
            attenuation = Attenuation.NONE;
            looping = recording == Recording.CHORUS;
            volume = VOLUME;
        }

        @Override public WeighedSoundEvents resolve(SoundManager manager) {
            sound = EVENT.getSound(random);
            return EVENT;
        }

        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, Sound sample, boolean loop) {
            Path local = recording.localFile();
            return CompletableFuture.supplyAsync(() -> {
                try {
                    var input = Files.newInputStream(local);
                    try {
                        return recording == Recording.CHORUS
                                ? new LoopingAudioStream(OggAudioStream::new, input) : new OggAudioStream(input);
                    } catch (IOException | RuntimeException error) {
                        input.close();
                        throw error;
                    }
                } catch (IOException | RuntimeException error) {
                    com.mojang.logging.LogUtils.getLogger().warn("Cannot open local Jujutsu track {}", local, error);
                    return new EmptyStream();
                }
            }, Util.backgroundExecutor());
        }

        @Override public void tick() {
            if (!fading) return;
            volume = Math.max(0, volume - .035f);
            if (volume == 0) stop();
        }
    }

    private static final class EmptyStream implements AudioStream {
        public javax.sound.sampled.AudioFormat getFormat() { return new javax.sound.sampled.AudioFormat(44100, 16, 1, true, false); }
        public java.nio.ByteBuffer read(int size) { return org.lwjgl.BufferUtils.createByteBuffer(0); }
        public void close() {}
    }

    private ShinjukuMusic() {}
}
