package dev.unlimitedvoid;

import dev.unlimitedvoid.server.StationMissionService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class CursedToolWorkshop {
    private static final String BLUEPRINT = "uv_playful_cloud_blueprint";

    public record Material(Item item, int amount) {}
    public static final Material RESEARCH = new Material(Items.ECHO_SHARD, 1);
    public enum Blueprint {
        CLOUD(DomainItems.PLAYFUL_CLOUD, List.of(new Material(Items.BLAZE_ROD, 3),
                new Material(Items.CHAIN, 2), new Material(Items.NETHERITE_SCRAP, 1))),
        SPEAR(DomainItems.INVERTED_SPEAR, List.of(new Material(Items.OBSIDIAN, 4),
                new Material(Items.CHAIN, 1), new Material(Items.NETHERITE_SCRAP, 2))),
        SOUL(DomainItems.SPLIT_SOUL_KATANA, List.of(new Material(Items.ENDER_EYE, 1),
                new Material(Items.STRING, 2), new Material(Items.NETHERITE_SCRAP, 2)));

        public final Supplier<Item> tool;
        public final List<Material> materials;

        Blueprint(Supplier<Item> tool, List<Material> materials) {
            this.tool = tool;
            this.materials = materials;
        }
    }

    public enum Action { STATUS, UNLOCK, FORGE }
    public enum Status { UNAVAILABLE, COMPLETE_MISSION, COMPLETE_VAULT, COMPLETE_SOUL, NEED_SHARD, READY_TO_UNLOCK, NEED_MATERIALS, NEED_SPACE, READY_TO_FORGE }
    public enum Result { NONE, UNLOCKED, FORGED }
    public record View(Blueprint blueprint, Status status, Result result) {}

    public static int count(Inventory inventory, Item material) {
        return inventory.items.stream().filter(stack -> stack.is(material)).mapToInt(ItemStack::getCount).sum();
    }

    public static View request(ServerPlayer player, Action action) {
        return request(player, Blueprint.CLOUD, action);
    }

    public static View request(ServerPlayer player, Blueprint blueprint, Action action) {
        Status status = status(player, blueprint);
        Result result = Result.NONE;
        if (action == Action.UNLOCK && status == Status.READY_TO_UNLOCK) {
            consume(player.getInventory().items, RESEARCH);
            player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).putBoolean(BLUEPRINT, true);
            result = Result.UNLOCKED;
        } else if (action == Action.FORGE && status == Status.READY_TO_FORGE) {
            List<ItemStack> after = materialsAfterForging(player.getInventory(), blueprint);
            int output = emptySlot(after);
            after.set(output, blueprint.tool.get().getDefaultInstance());
            var inventory = player.getInventory();
            for (int slot = 0; slot < after.size(); slot++) {
                if (inventory.items.get(slot) != after.get(slot)) inventory.setItem(slot, after.get(slot));
            }
            result = Result.FORGED;
        }
        if (result != Result.NONE) {
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            status = status(player, blueprint);
        }
        return new View(blueprint, status, result);
    }

    private static Status status(ServerPlayer player, Blueprint blueprint) {
        if (!player.isAlive() || player.isSpectator() || player.level().dimension() == MissionStation.DIMENSION) {
            return Status.UNAVAILABLE;
        }
        if (blueprint == Blueprint.SPEAR && !StationMissionService.vaultCleared(player)) return Status.COMPLETE_VAULT;
        if (blueprint == Blueprint.SOUL && !StationMissionService.soulCleared(player)) return Status.COMPLETE_SOUL;
        if (blueprint == Blueprint.CLOUD && !StationMissionService.firstCleared(player)) return Status.COMPLETE_MISSION;
        var inventory = player.getInventory();
        if (blueprint == Blueprint.CLOUD && !player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(BLUEPRINT)) {
            return count(inventory, RESEARCH.item()) >= RESEARCH.amount() ? Status.READY_TO_UNLOCK : Status.NEED_SHARD;
        }
        List<ItemStack> after = materialsAfterForging(inventory, blueprint);
        if (after == null) return Status.NEED_MATERIALS;
        return emptySlot(after) >= 0 ? Status.READY_TO_FORGE : Status.NEED_SPACE;
    }

    // A complete plan lets the output use any slot emptied by the payment.
    private static List<ItemStack> materialsAfterForging(Inventory inventory, Blueprint blueprint) {
        var after = new ArrayList<>(inventory.items);
        for (Material material : blueprint.materials) {
            if (!consume(after, material)) return null;
        }
        return after;
    }

    private static boolean consume(List<ItemStack> slots, Material material) {
        int remaining = material.amount();
        for (int slot = 0; slot < slots.size() && remaining > 0; slot++) {
            var stack = slots.get(slot);
            if (!stack.is(material.item())) continue;
            int taken = Math.min(remaining, stack.getCount());
            slots.set(slot, stack.copyWithCount(stack.getCount() - taken));
            remaining -= taken;
        }
        return remaining == 0;
    }

    private static int emptySlot(List<ItemStack> slots) {
        for (int slot = 0; slot < slots.size(); slot++) {
            if (slots.get(slot).isEmpty()) return slot;
        }
        return -1;
    }

    private CursedToolWorkshop() {}
}
