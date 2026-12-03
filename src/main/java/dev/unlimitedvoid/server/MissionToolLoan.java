package dev.unlimitedvoid.server;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class MissionToolLoan {
    private static final String LOAN = "uv_vault_loan";

    static boolean isLoan(ItemStack item) { return item.hasTag() && item.getTag().hasUUID(LOAN); }

    static boolean owns(ServerPlayer player, ItemStack item) {
        return isLoan(item) && player.getUUID().equals(item.getTag().getUUID(LOAN));
    }

    static boolean has(ServerPlayer player, Item tool) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var item = inventory.getItem(slot);
            if (item.is(tool) && owns(player, item)) return true;
        }
        var carried = player.containerMenu.getCarried();
        return carried.is(tool) && owns(player, carried);
    }

    static void give(ServerPlayer player, Item tool, Component name) {
        int slot = player.getInventory().getFreeSlot();
        if (slot < 0) return;
        var loan = new ItemStack(tool);
        loan.getOrCreateTag().putUUID(LOAN, player.getUUID());
        loan.getOrCreateTag().putBoolean("Unbreakable", true);
        loan.setHoverName(name);
        player.getInventory().setItem(slot, loan);
        player.containerMenu.broadcastChanges();
    }

    static void remove(ServerPlayer player) {
        var inventory = player.getInventory();
        boolean removed = false;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (isLoan(inventory.getItem(slot))) {
                inventory.setItem(slot, ItemStack.EMPTY);
                removed = true;
            }
        }
        if (isLoan(player.containerMenu.getCarried())) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
            removed = true;
        }
        if (removed) player.containerMenu.broadcastChanges();
    }

    private MissionToolLoan() {}
}
