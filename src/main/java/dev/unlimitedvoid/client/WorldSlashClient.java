package dev.unlimitedvoid.client;

import dev.unlimitedvoid.DomainTimeline;
import dev.unlimitedvoid.WorldSlashRules;
import dev.unlimitedvoid.network.WorldSlashNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class WorldSlashClient {
    private static final Map<UUID,Long> CHANTS = new HashMap<>();
    private static ClientLevel level;
    private static WorldSlashNetwork.Status status;
    private static long received;

    private static ClientLevel currentLevel() {
        var current = Minecraft.getInstance().level;
        if (current != level) {
            level = current;
            CHANTS.clear();
            status = null;
        }
        return current;
    }

    public static void status(WorldSlashNetwork.Status value) {
        var current = currentLevel();
        if (current == null) return;
        status = value;
        received = current.getGameTime();
    }

    public static void pose(UUID owner, long start) {
        var current = currentLevel();
        if (current == null) return;
        CHANTS.values().removeIf(time -> current.getGameTime() - time >= WorldSlashRules.HOLD_TIMEOUT);
        if (start < 0) CHANTS.remove(owner);
        else CHANTS.put(owner,start);
    }

    public static float sealWeight(UUID owner, float partial) {
        var current = currentLevel();
        var start = CHANTS.get(owner);
        if (current == null || start == null) return 0;
        float age = current.getGameTime() + partial - start;
        return age >= WorldSlashRules.HOLD_TIMEOUT ? 0 : DomainTimeline.smooth(age / 5f);
    }

    public static void impact(Vec3 from, Vec3 to, long start) { NpcSlashes.receiveWorld(from,to,start); }

    static boolean loanArmed() { currentLevel(); return status != null && status.armed(); }
    static boolean loanAvailable() { currentLevel(); return status != null && status.learned() && !status.used(); }
    static boolean loanUsed() { currentLevel(); return status != null && status.used(); }

    static Component hud(UUID owner) {
        var current = currentLevel();
        if (current == null || status == null) return Component.empty();
        var start = CHANTS.get(owner);
        if (start != null && current.getGameTime() - start < WorldSlashRules.HOLD_TIMEOUT) {
            int remaining = (int)(start + WorldSlashRules.CHANT_TICKS - current.getGameTime());
            if (remaining <= 0) return Component.translatable("message.unlimitedvoid.world_slash_release");
            return Component.translatable("hud.unlimitedvoid.world_slash_chant", (remaining + 19) / 20);
        }
        if (status.armed()) return Component.translatable("hud.unlimitedvoid.world_slash_armed", LimitlessClient.slotKey(0));
        int cooldown = Math.max(0, status.cooldown() - (int)(current.getGameTime() - received));
        if (cooldown != 0) return Component.translatable("hud.unlimitedvoid.world_slash_cooldown", (cooldown + 19) / 20);
        return status.learned() ? Component.translatable("hud.unlimitedvoid.world_slash_hold", LimitlessClient.slotKey(0))
                : Component.translatable("message.unlimitedvoid.world_slash_locked");
    }

    private WorldSlashClient() {}
}
