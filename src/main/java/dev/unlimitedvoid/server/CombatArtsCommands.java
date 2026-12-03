package dev.unlimitedvoid.server;

import dev.unlimitedvoid.UnlimitedVoid;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID)
public final class CombatArtsCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("jujutsu")
            .then(Commands.literal("amplification").executes(c->{var p=c.getSource().getPlayerOrException();if(CombatArtsService.amplification(p)){CombatArtsService.stopAmplification(p);return 1;}return CombatArtsService.amplify(p)?1:0;}))
            .then(Commands.literal("simple").executes(c->{var p=c.getSource().getPlayerOrException();if(p.hasEffect(dev.unlimitedvoid.CursedToolEffects.SIMPLE_DOMAIN.get())){CombatArtsService.stopSimple(p);return 1;}return CombatArtsService.simple(p)?1:0;}))
            .then(Commands.literal("blackflash").requires(s->s.hasPermission(2)).executes(c->{var p=c.getSource().getPlayerOrException();p.getPersistentData().putLong("uv_flash_demo",p.level().getGameTime()+200);c.getSource().sendSuccess(()->Component.literal("10秒内下一次近战命中演示黑闪。"),false);return 1;}))
            .then(Commands.literal("arena").requires(s->s.hasPermission(2))
                .then(Commands.literal("status").executes(c->{ArenaService.status(c.getSource().getPlayerOrException());return 1;}))
                .then(Commands.literal("clear").executes(c->{ArenaService.clear(c.getSource().getPlayerOrException());return 1;}))));
    }
}
