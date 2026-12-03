package dev.unlimitedvoid.network;

import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.WorldSlashRules;
import dev.unlimitedvoid.client.WorldSlashClient;
import dev.unlimitedvoid.server.WorldSlashService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;

import java.util.UUID;

public final class WorldSlashNetwork {
    private static final String VERSION = "1";
    private static final net.minecraftforge.network.simple.SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(UnlimitedVoid.ID, "world_slash"), () -> VERSION, VERSION::equals, VERSION::equals);

    public enum Action { PRESS, RELEASE, CANCEL, TOGGLE_LOAN }
    private record Input(Action action) {}
    public record Status(boolean learned, boolean armed, boolean used, int cooldown) {}
    private record Pose(UUID owner, long start) {}
    private record Impact(Vec3 from, Vec3 to, long start) {}

    public static void register() {
        CHANNEL.messageBuilder(Input.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m,b) -> b.writeEnum(m.action())).decoder(b -> new Input(b.readEnum(Action.class)))
                .consumerMainThread((m,c) -> {
                    var player = c.get().getSender();
                    if (player == null || !player.isAlive() || player.isSpectator()) return;
                    switch (m.action()) {
                        case PRESS -> WorldSlashService.press(player);
                        case RELEASE -> WorldSlashService.release(player);
                        case CANCEL -> WorldSlashService.cancel(player);
                        case TOGGLE_LOAN -> WorldSlashService.toggleLoan(player);
                    }
                }).add();
        CHANNEL.messageBuilder(Status.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m,b) -> { b.writeBoolean(m.learned()); b.writeBoolean(m.armed()); b.writeBoolean(m.used()); b.writeVarInt(m.cooldown()); })
                .decoder(b -> {
                    var m = new Status(b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readVarInt());
                    if (m.cooldown() < 0 || m.cooldown() > WorldSlashRules.COOLDOWN)
                        throw new IllegalArgumentException("Invalid world slash cooldown");
                    return m;
                })
                .consumerMainThread((m,c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WorldSlashClient.status(m))).add();
        CHANNEL.messageBuilder(Pose.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m,b) -> { b.writeUUID(m.owner()); b.writeLong(m.start()); })
                .decoder(b -> new Pose(b.readUUID(), b.readLong()))
                .consumerMainThread((m,c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WorldSlashClient.pose(m.owner(), m.start()))).add();
        CHANNEL.messageBuilder(Impact.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m,b) -> { vector(b,m.from()); vector(b,m.to()); b.writeLong(m.start()); })
                .decoder(b -> {
                    var m = new Impact(vector(b), vector(b), b.readLong());
                    double distance = m.from().distanceToSqr(m.to());
                    if (!Double.isFinite(distance) || distance > (WorldSlashRules.RANGE+1)*(WorldSlashRules.RANGE+1))
                        throw new IllegalArgumentException("Invalid world slash segment");
                    return m;
                })
                .consumerMainThread((m,c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WorldSlashClient.impact(m.from(),m.to(),m.start()))).add();
    }

    private static void vector(FriendlyByteBuf b, Vec3 p) { b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); }
    private static Vec3 vector(FriendlyByteBuf b) { return new Vec3(b.readDouble(),b.readDouble(),b.readDouble()); }
    public static void input(Action action) { CHANNEL.sendToServer(new Input(action)); }
    public static void status(ServerPlayer player, boolean learned, boolean armed, boolean used, int cooldown) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Status(learned,armed,used,cooldown));
    }
    public static void pose(ServerLevel level, ServerPlayer player, long start) {
        for (var viewer : level.players()) if (viewer.distanceToSqr(player) < 128 * 128) poseTo(viewer,player,start);
    }
    public static void poseTo(ServerPlayer viewer, ServerPlayer player, long start) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), new Pose(player.getUUID(),start));
    }
    public static void impact(ServerLevel level, Vec3 from, Vec3 to) {
        var message = new Impact(from,to,level.getGameTime());
        for (var player : level.players()) if (player.distanceToSqr(from) < 128 * 128)
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
    private WorldSlashNetwork() {}
}
