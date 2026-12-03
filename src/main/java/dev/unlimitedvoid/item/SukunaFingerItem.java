package dev.unlimitedvoid.item;

import dev.unlimitedvoid.SukunaProgression;
import dev.unlimitedvoid.server.ProgressionService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class SukunaFingerItem extends Item {
    public SukunaFingerItem() {
        super(new Properties().stacksTo(20).food(new FoodProperties.Builder().alwaysEat().build()));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer && ProgressionService.fingers(serverPlayer) >= SukunaProgression.MAX_FINGERS) {
            player.displayClientMessage(Component.translatable("message.unlimitedvoid.fingers_full"), true);
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        if (!(eater instanceof Player player)) return stack;
        if (player instanceof ServerPlayer serverPlayer && !ProgressionService.swallowFinger(serverPlayer)) return stack;
        return super.finishUsingItem(stack, level, eater);
    }
}
