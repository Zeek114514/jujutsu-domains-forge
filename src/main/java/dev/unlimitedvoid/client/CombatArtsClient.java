package dev.unlimitedvoid.client;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.network.CombatArtsNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class CombatArtsClient {
    static int arcsRendered;
    private static final KeyMapping AMP=key("amplification",GLFW.GLFW_KEY_G),SIMPLE=key("simple_domain",GLFW.GLFW_KEY_B),ARENA=key("arena",GLFW.GLFW_KEY_R);
    private static Object world;
    private static final KeyMapping VOW=key("binding_vow",GLFW.GLFW_KEY_N);
    private static KeyMapping key(String name,int code){return new KeyMapping("key.unlimitedvoid."+name,InputConstants.Type.KEYSYM,code,"category.unlimitedvoid");}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();if(world!=mc.level){world=mc.level;ArenaSetupScreen.status="";BindingVowScreen.clear();BlackFlashRenderer.clear();}if(mc.player==null||mc.level==null)return;
        while(AMP.consumeClick())if(mc.screen==null&&!mc.isPaused())CombatArtsNetwork.art(0);
        while(SIMPLE.consumeClick())if(mc.screen==null&&!mc.isPaused())CombatArtsNetwork.art(1);
        while(ARENA.consumeClick())if(mc.screen==null&&(mc.player.isCreative()||mc.player.hasPermissions(2)))mc.setScreen(new ArenaSetupScreen());
        while(VOW.consumeClick())if(mc.screen==null&&!mc.isPaused())mc.setScreen(new BindingVowScreen());
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){var mc=Minecraft.getInstance();if(mc.player==null||mc.options.hideGui||mc.screen!=null)return;var p=mc.player;
        String state=(p.hasEffect(CursedToolEffects.AMPLIFICATION.get())?"展延中 · 生得术式暂停":"展延 ["+AMP.getTranslatedKeyMessage().getString()+"]")+"  "+(p.hasEffect(CursedToolEffects.SIMPLE_DOMAIN.get())?"简易领域 · 勿离开阵心":"简易领域 ["+SIMPLE.getTranslatedKeyMessage().getString()+"]");
        e.getGuiGraphics().drawString(mc.font,state,8,152,0xc4daf0,true);
        int focus=BlackFlashRules.stage(p);if(focus>0)e.getGuiGraphics().drawString(mc.font,Component.translatable("hud.unlimitedvoid.black_flash_focus",focus,Math.round((1-BlackFlashRules.cost(1,focus))*100)),8,164,0xff606d,true);
        e.getGuiGraphics().drawString(mc.font,BindingVowScreen.status()+" ["+VOW.getTranslatedKeyMessage().getString()+"]",8,176,0xebca8e,true);
    }
    @SubscribeEvent public static void arcs(RenderLevelStageEvent e){if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;BlackFlashRenderer.render(e);arcsRendered=BlackFlashRenderer.rays;}
    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles e){var mc=Minecraft.getInstance();if(mc.level==null||mc.isPaused())return;float weight=BlackFlashRenderer.shake()*mc.options.screenEffectScale().get().floatValue(),t=mc.level.getGameTime()+mc.getFrameTime();e.setPitch(e.getPitch()+(float)Math.sin(t*2.3)*weight*.45f);e.setRoll(e.getRoll()+(float)Math.cos(t*1.8)*weight*.35f);}
    @Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class CombatArtsClientRegistration {@SubscribeEvent public static void registerCombatArtsClientKeys(RegisterKeyMappingsEvent e){e.register(AMP);e.register(SIMPLE);e.register(ARENA);e.register(VOW);}}
}
