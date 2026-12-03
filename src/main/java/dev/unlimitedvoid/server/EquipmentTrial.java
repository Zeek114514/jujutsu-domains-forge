package dev.unlimitedvoid.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;

interface EquipmentTrial {
    void start(ServerPlayer player);
    void tick(ServerPlayer player);
    boolean attack(ServerPlayer player, Entity target);
    boolean released();
    Item loanItem();
}
