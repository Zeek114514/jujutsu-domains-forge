package dev.unlimitedvoid.client;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.network.DomainNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class ShrineControls {
    private static KeyMapping key(String name,int code){return new KeyMapping("key.unlimitedvoid."+name,InputConstants.Type.KEYSYM,code,"category.unlimitedvoid");}
    private static final KeyMapping FOCUS=key("shrine_focus",GLFW.GLFW_KEY_V),FASTER=key("shrine_faster",GLFW.GLFW_KEY_RIGHT_BRACKET),SLOWER=key("shrine_slower",GLFW.GLFW_KEY_LEFT_BRACKET);
    @Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class ShrineControlsRegistration{@SubscribeEvent public static void registerShrineControlsKeys(RegisterKeyMappingsEvent e){e.register(FOCUS);e.register(FASTER);e.register(SLOWER);}}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();boolean usable=mc.player!=null&&mc.screen==null;
        while(FOCUS.consumeClick())if(usable)DomainNetwork.shrineControl(mc.player.isShiftKeyDown()?3:0);
        while(FASTER.consumeClick())if(usable)DomainNetwork.shrineControl(1);
        while(SLOWER.consumeClick())if(usable)DomainNetwork.shrineControl(2);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||mc.options.hideGui)return;
        for(var d:VoidClient.renderStates())if(d.owner().equals(mc.player.getUUID())&&d.kind()==DomainKind.SHRINE&&d.closing()<0){
            var target=mc.level.getEntity(d.focus());String name=target==null?"无":target.getName().getString();
            e.getGuiGraphics().drawString(mc.font,String.format(java.util.Locale.ROOT,"斩击 %.2fx  [ / ] 调速 · V 集火 %s · Shift+V 倍率 %.0fx",d.slashSpeed(),name,d.focusMultiplier()),8,188,0xffb2b9,true);break;
        }
    }
}
