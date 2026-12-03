package dev.unlimitedvoid.server;

import dev.unlimitedvoid.UnlimitedVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Files;

@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID)
public final class StationTestEntrance {
    public static final String MARKER = "unlimitedvoid-station-entry.enabled";
    public static final String TAG = "uv_station_test_entrance";
    private static final String NAME = "mission.unlimitedvoid.station.test_entrance";
    private static final LevelResource ENABLED = new LevelResource(MARKER);

    private static boolean enabled(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD && level.getServer().isSingleplayer()
                && Files.isRegularFile(level.getServer().getWorldPath(ENABLED));
    }

    @SubscribeEvent
    public static void placeOnLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.server.overworld();
        if (!enabled(level)) return;

        BlockPos spawn = level.getSharedSpawnPos();
        for (int x = (spawn.getX() - 12) >> 4; x <= (spawn.getX() + 12) >> 4; x++) {
            for (int z = (spawn.getZ() - 12) >> 4; z <= (spawn.getZ() + 12) >> 4; z++) level.getChunk(x, z);
        }
        var range = new AABB(spawn.getX() - 12, level.getMinBuildHeight(), spawn.getZ() - 12,
                spawn.getX() + 13, level.getMaxBuildHeight(), spawn.getZ() + 13);
        if (!level.getEntitiesOfClass(ArmorStand.class, range, stand -> stand.getTags().contains(TAG)).isEmpty()) return;

        var stand = EntityType.ARMOR_STAND.create(level);
        if (stand == null) return;
        for (var candidate : BlockPos.spiralAround(spawn.south(5), 3, Direction.EAST, Direction.SOUTH)) {
            BlockPos foot = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, candidate);
            if (!level.getBlockState(foot.below()).isFaceSturdy(level, foot.below(), Direction.UP)
                    || !level.getFluidState(foot).isEmpty()) continue;
            Vec3 position = Vec3.atBottomCenterOf(foot);
            stand.moveTo(position.x, position.y, position.z, 180, 0);
            if (!level.noCollision(stand) || !level.getEntitiesOfClass(ArmorStand.class, stand.getBoundingBox()).isEmpty()) continue;

            stand.addTag(TAG);
            stand.setCustomName(Component.translatable(NAME));
            stand.setCustomNameVisible(true);
            stand.setInvulnerable(true);
            stand.setNoGravity(true);
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.AMETHYST_BLOCK));
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            level.addFreshEntity(stand);
            return;
        }
    }

    @SubscribeEvent
    public static void protect(net.minecraftforge.event.entity.player.AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget().getTags().contains(TAG)
                && enabled(player.serverLevel())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void use(PlayerInteractEvent.EntityInteractSpecific event) {
        if (tryUse(event.getEntity(), event.getTarget(), event.getHand())) {
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void use(PlayerInteractEvent.EntityInteract event) {
        if (tryUse(event.getEntity(), event.getTarget(), event.getHand())) {
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }

    private static boolean tryUse(net.minecraft.world.entity.player.Player player,
                                  net.minecraft.world.entity.Entity target, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(target instanceof ArmorStand)
                || !target.getTags().contains(TAG) || !enabled(serverPlayer.serverLevel())) return false;
        if (hand == InteractionHand.MAIN_HAND) StationMissionService.request(serverPlayer, true);
        return true;
    }

    private StationTestEntrance() {}
}
