package dev.unlimitedvoid.client;

import dev.unlimitedvoid.BindingVowRules;
import dev.unlimitedvoid.network.CombatArtsNetwork;
import dev.unlimitedvoid.network.WorldSlashNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class BindingVowScreen extends Screen {
    private static int kind,prepare,window,burnout,cooldown;private static long received;
    public BindingVowScreen(){super(Component.literal("束缚 · 代价与强化"));}
    public static void receive(int k,int p,int w,int b,int c){kind=k;prepare=p;window=w;burnout=b;cooldown=c;received=Minecraft.getInstance().level==null?0:Minecraft.getInstance().level.getGameTime();}
    private static int remaining(int ticks){var l=Minecraft.getInstance().level;return Math.max(0,ticks-(int)(l==null?0:l.getGameTime()-received));}
    public static void clear(){kind=prepare=window=burnout=cooldown=0;}
    public static String status(){if(remaining(burnout)>0)return "束缚 · 术式熔断 "+(remaining(burnout)+19)/20+"秒";if(remaining(prepare)>0)return "公开术式 · 站定准备 "+(remaining(prepare)+19)/20+"秒（受击中断）";if(kind>0&&remaining(window)>0)return BindingVowRules.name(kind)+" · 下一招强化 · "+(remaining(window)+19)/20+"秒";return "束缚"+(remaining(cooldown)>0?" · 冷却 "+(remaining(cooldown)+19)/20+"秒":" · 可订立");}
    @Override protected void init(){
        int x=width/2-158,y=Math.max(28,height/2-90);
        String[] labels={"公开术式","缩小领域","孤注一掷"};
        for(int i=0;i<3;i++){final int op=i+2;addRenderableWidget(Button.builder(Component.literal(labels[i]),b->{CombatArtsNetwork.art(op);onClose();}).bounds(x,y+i*34,104,20).build());}
        var loan = Button.builder(Component.translatable(WorldSlashClient.loanArmed()
                        ? "screen.unlimitedvoid.world_slash_loan_cancel" : "screen.unlimitedvoid.world_slash_loan"),
                b->{WorldSlashNetwork.input(WorldSlashNetwork.Action.TOGGLE_LOAN);onClose();}).bounds(x,y+102,104,20).build();
        loan.active=TechniqueLoadoutClient.sukuna()&&(WorldSlashClient.loanAvailable()||WorldSlashClient.loanArmed());
        addRenderableWidget(loan);
        addRenderableWidget(Button.builder(Component.literal("取消待用束缚"),b->CombatArtsNetwork.art(5)).bounds(x,y+150,152,20).build());
        addRenderableWidget(Button.builder(Component.literal("关闭"),b->onClose()).bounds(x+164,y+150,152,20).build());
        CombatArtsNetwork.art(6);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);int x=width/2-158,y=Math.max(28,height/2-90);
        g.drawCenteredString(font,title,width/2,y-24,0xffebca8e);
        String[][] text={{"站定准备2秒，受击中断","下一发苍/赫/茈、斩击或灶·开：伤害×1.30"},{"下一次领域半径×0.60","御厨子伤害×1.50；无量空处结界耐久×1.50"},{"至少30咒力，耗尽剩余咒力","下一发术式伤害×1.50–2.00，随后熔断30秒"}};
        for(int i=0;i<3;i++)for(int j=0;j<2;j++)g.drawString(font,text[i][j],x+112,y+i*34+j*12,0xffd3dce6);
        g.drawString(font,Component.translatable(WorldSlashClient.loanUsed()?"hud.unlimitedvoid.world_slash_loan_spent":"hud.unlimitedvoid.world_slash_loan_cost"),x+112,y+103,0xffd3dce6);
        g.drawString(font,status(),x,y+185,0xffefbd74);
        g.drawString(font,"一次只能订立一种 · 待用10秒 · 冷却30秒",x,y+199,0xff9ca9bc);
        super.render(g,mx,my,partial);
    }
    @Override public boolean isPauseScreen(){return false;}
}
