package dev.unlimitedvoid.client;
import dev.unlimitedvoid.*;
import dev.unlimitedvoid.network.ProgressionNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class ProgressionClient {
    private static final KeyMapping KEY=new KeyMapping("key.unlimitedvoid.progression",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_P,"category.unlimitedvoid");
    private static ProgressionNetwork.State state;private static Object world;
    public static void receive(ProgressionNetwork.State next){world=Minecraft.getInstance().level;state=next;if(next.open())Minecraft.getInstance().setScreen(new ProgressScreen());}
    static int fingers() { return state == null ? 0 : state.fingers(); }
    static boolean locked(SukunaProgression ability) {
        return state != null && state.enabled() && !state.creative() && !ability.unlocked(state.fingers());
    }
    static Component fingerLock(SukunaProgression ability) {
        return Component.translatable("hud.unlimitedvoid.fingers_locked", ability.fingers());
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();if(mc.level!=world){world=mc.level;state=null;}while(KEY.consumeClick())if(mc.player!=null&&mc.screen==null)ProgressionNetwork.request(true);}
    public static void hud(GuiGraphics g,int height){var mc=Minecraft.getInstance();if(state==null||mc.player==null||mc.options.hideGui||mc.screen!=null||!state.enabled()||state.creative())return;int max=ProgressionRules.maximum(state.xp());g.fill(7,height-57,188,height-21,0xb0181b25);g.drawString(mc.font,"咒力 "+(int)state.energy()+"/"+max+" · Lv"+ProgressionRules.level(state.xp()),12,height-53,0xff91d9f2);g.fill(12,height-41,182,height-36,0xff303947);g.fill(12,height-41,12+(int)(170*state.energy()/max),height-36,0xff65b8e4);
        Component status = TechniqueLoadoutClient.sukuna()
                ? Component.translatable("message.unlimitedvoid.fingers_count", state.fingers(), SukunaProgression.MAX_FINGERS)
                : Component.literal(state.path()==1?"五条已觉醒":"本体");
        g.drawString(mc.font,status.copy().append(" · [P] 成长"+(state.burnout()>0?" · 熔断":"")),12,height-33,0xffd1d5dc);}
    public static final class ProgressScreen extends Screen {
        ProgressScreen(){super(Component.literal("术式成长"));}
        @Override protected void init(){addRenderableWidget(Button.builder(Component.literal("火焰特效："+ClientQuality.label()),b->{ClientQuality.cycle();b.setMessage(Component.literal("火焰特效："+ClientQuality.label()));}).bounds(width/2-137,height/2+86,160,20).build());addRenderableWidget(Button.builder(Component.literal("返回"),b->onClose()).bounds(width/2+35,height/2+86,90,20).build());}
        @Override public boolean isPauseScreen(){return false;}
        @Override public void render(GuiGraphics g,int x,int y,float partial){
            renderBackground(g);
            int center = width / 2, top = height / 2;
            g.fill(center-155,top-110,center+155,top+114,0xee18202c);
            g.drawCenteredString(font,title,center,top-98,0xffffff);
            if(state!=null){
                g.drawString(font,"五条 · Lv"+ProgressionRules.level(state.xp()),center-139,top-73,0xff91d9f2);
                g.drawString(font,Component.translatable("message.unlimitedvoid.fingers_count",state.fingers(),SukunaProgression.MAX_FINGERS),center+4,top-73,0xffffa0a0);
                String[] gojoNames={"苍","赫","虚式·茈","无量空处"};
                int[] gojoAbilities={0,1,2,4};
                for(int i=0;i<gojoAbilities.length;i++){
                    int ability=gojoAbilities[i];
                    boolean unlocked=state.creative()||!state.enabled()||ProgressionRules.unlocked(state.path(),state.xp(),state.fingers(),ability);
                    g.drawString(font,gojoNames[i]+" · "+(unlocked?"已解锁":"Lv"+ProgressionRules.required(ability)),center-139,top-54+i*13,unlocked?0xffd5f1d6:0xff9299a6);
                }
                int row=top-54;
                for(var ability:SukunaProgression.values()){
                    boolean locked=locked(ability);
                    var label=Component.translatable(ability.translation()).append(" · ")
                            .append(locked?fingerLock(ability):Component.translatable("hud.unlimitedvoid.fingers_unlocked"));
                    g.drawString(font,label,center+4,row,locked?0xff9299a6:0xffd5f1d6);
                    row+=13;
                }
            }
            g.drawCenteredString(font,Component.translatable("hud.unlimitedvoid.fingers_hint"),center,top+56,0xffc0c6cf);
            super.render(g,x,y,partial);
        }
    }
    @Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class ProgressionClientRegistration{
        @SubscribeEvent public static void registerProgressionClientKeys(RegisterKeyMappingsEvent event){event.register(KEY);}
        @SubscribeEvent public static void overlay(RegisterGuiOverlaysEvent event){event.registerAboveAll("progression",(gui,g,partial,width,height)->hud(g,height));}
    }
}
