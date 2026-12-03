package dev.unlimitedvoid.network;

import dev.unlimitedvoid.CursedToolWorkshop;
import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.client.WorkshopScreen;
import dev.unlimitedvoid.server.StationMissionService;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class MissionNetwork {
    private static final String VERSION = "4";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(UnlimitedVoid.ID, "missions"), () -> VERSION, VERSION::equals, VERSION::equals);

    public enum MissionAction { STATION, VAULT, SOUL, LEAVE }
    private record Request(MissionAction action) {}
    private record WorkshopRequest(CursedToolWorkshop.Blueprint blueprint, CursedToolWorkshop.Action action) {}

    public static void register() {
        CHANNEL.messageBuilder(Request.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeEnum(message.action()))
                .decoder(buffer -> new Request(buffer.readEnum(MissionAction.class)))
                .consumerMainThread((message, context) -> {
                    var player = context.get().getSender();
                    if (player != null) StationMissionService.request(player, message.action());
                }).add();
        CHANNEL.messageBuilder(WorkshopRequest.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeEnum(message.blueprint());
                    buffer.writeEnum(message.action());
                })
                .decoder(buffer -> new WorkshopRequest(buffer.readEnum(CursedToolWorkshop.Blueprint.class),
                        buffer.readEnum(CursedToolWorkshop.Action.class)))
                .consumerMainThread((message, context) -> {
                    var player = context.get().getSender();
                    if (player != null) {
                        var view = CursedToolWorkshop.request(player, message.blueprint(), message.action());
                        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
                    }
                }).add();
        CHANNEL.messageBuilder(CursedToolWorkshop.View.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeEnum(message.blueprint());
                    buffer.writeEnum(message.status());
                    buffer.writeEnum(message.result());
                })
                .decoder(buffer -> new CursedToolWorkshop.View(buffer.readEnum(CursedToolWorkshop.Blueprint.class), buffer.readEnum(CursedToolWorkshop.Status.class),
                        buffer.readEnum(CursedToolWorkshop.Result.class)))
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> WorkshopScreen.receive(message))).add();
    }

    public static void request(boolean enter) {
        request(enter ? MissionAction.STATION : MissionAction.LEAVE);
    }

    public static void request(MissionAction action) {
        CHANNEL.sendToServer(new Request(action));
    }

    public static void workshop(CursedToolWorkshop.Action action) {
        workshop(CursedToolWorkshop.Blueprint.CLOUD, action);
    }

    public static void workshop(CursedToolWorkshop.Blueprint blueprint, CursedToolWorkshop.Action action) {
        CHANNEL.sendToServer(new WorkshopRequest(blueprint, action));
    }

    private MissionNetwork() {}
}
