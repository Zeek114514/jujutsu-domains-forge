package dev.unlimitedvoid.network;

import dev.unlimitedvoid.TechniqueForm;
import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.client.SukunaMarkings;
import dev.unlimitedvoid.client.TechniqueLoadoutClient;
import dev.unlimitedvoid.server.TechniqueLoadoutService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;

public final class TechniqueLoadoutNetwork {
    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(UnlimitedVoid.ID, "technique_loadout"), () -> VERSION, VERSION::equals, VERSION::equals);
    private record Request(int slot, boolean alternate) {}
    private record State(TechniqueForm form, int slash, int cleave, int summon, int flags) {}
    private record Markings(UUID owner, boolean sukuna, long start) {}
    private record Select(TechniqueForm form) {}
    private record Refresh() {}

    public static void register() {
        CHANNEL.messageBuilder(Request.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> { b.writeVarInt(m.slot()); b.writeBoolean(m.alternate()); })
                .decoder(b -> {
                    int slot = b.readVarInt();
                    if (slot < 0 || slot > 2) throw new IllegalArgumentException("Invalid technique slot");
                    return new Request(slot, b.readBoolean());
                })
                .consumerMainThread((m, c) -> {
                    var player = c.get().getSender();
                    if (allowRequest(player)) TechniqueLoadoutService.skill(player, m.slot(), m.alternate());
                }).add();
        CHANNEL.messageBuilder(State.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> {
                    b.writeEnum(m.form());
                    b.writeVarInt(m.slash());
                    b.writeVarInt(m.cleave());
                    b.writeVarInt(m.summon());
                    b.writeVarInt(m.flags());
                })
                .decoder(b -> {
                    var form = b.readEnum(TechniqueForm.class);
                    int slash = b.readVarInt(), cleave = b.readVarInt(), summon = b.readVarInt(), flags = b.readVarInt();
                    if (slash < 0 || slash > 20 || cleave < 0 || cleave > 40 || summon < 0 || summon > 1200
                            || flags < 0 || flags > 15) throw new IllegalArgumentException("Invalid loadout state");
                    return new State(form, slash, cleave, summon, flags);
                })
                .consumerMainThread((m, c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        TechniqueLoadoutClient.receive(m.form(), m.slash(), m.cleave(), m.summon(), m.flags()))).add();
        CHANNEL.messageBuilder(Markings.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> { b.writeUUID(m.owner()); b.writeBoolean(m.sukuna()); b.writeLong(m.start()); })
                .decoder(b -> new Markings(b.readUUID(), b.readBoolean(), b.readLong()))
                .consumerMainThread((m, c) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        SukunaMarkings.receive(m.owner(), m.sukuna() ? 1 : 0, m.start()))).add();
        CHANNEL.messageBuilder(Select.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> b.writeEnum(m.form()))
                .decoder(b -> new Select(b.readEnum(TechniqueForm.class)))
                .consumerMainThread((m, c) -> {
                    var player = c.get().getSender();
                    if (allowRequest(player)) TechniqueLoadoutService.change(player, m.form());
                }).add();
        CHANNEL.messageBuilder(Refresh.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> {})
                .decoder(b -> new Refresh())
                .consumerMainThread((m, c) -> {
                    var player = c.get().getSender();
                    if (allowRequest(player)) TechniqueLoadoutService.syncSelf(player);
                }).add();
    }

    private static boolean allowRequest(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) return false;
        long now = player.level().getGameTime();
        if (now < player.getPersistentData().getLong("uv_loadout_packet")) return false;
        player.getPersistentData().putLong("uv_loadout_packet", now + 2);
        return true;
    }

    private static Markings markings(ServerPlayer player) {
        return new Markings(player.getUUID(), TechniqueLoadoutService.sukuna(player),
                player.getPersistentData().getLong("uv_sukuna_marks_started"));
    }

    public static void form(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), markings(player));
    }

    public static void formTo(ServerPlayer viewer, ServerPlayer owner) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), markings(owner));
    }

    public static void request(int slot, boolean alternate) { CHANNEL.sendToServer(new Request(slot, alternate)); }
    public static void select(TechniqueForm form) { CHANNEL.sendToServer(new Select(form)); }
    public static void refresh() { CHANNEL.sendToServer(new Refresh()); }

    public static void sync(ServerPlayer player, TechniqueForm form, int slash, int cleave, int summon, int flags) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new State(form, slash, cleave, summon, flags));
    }
}
