package dev.unlimitedvoid.client;

import dev.unlimitedvoid.network.CombatArtsNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Explicit selection and permanent-terrain toggle; does not pause ongoing matches. */
public final class ArenaSetupScreen extends Screen {
    public static String status="";
    private int red=2,blue=4,redCount=1,blueCount=1,scroll;private boolean terrain;
    private Button fullMusic;
    @Override public void tick(){if(fullMusic!=null)fullMusic.setMessage(fullMusicLabel());}
    private static final String[] IDS={"student_gojo","awakened_gojo","shinjuku_gojo","sukuna_16","megumi_sukuna","true_sukuna","toji","rampaging_toji","mahoraga"};
    public ArenaSetupScreen(){super(Component.translatable("screen.unlimitedvoid.arena"));}
    public static void receive(String text){status=text;}
    private Component fighter(int index){return Component.translatable("entity.unlimitedvoid."+IDS[index]);}
    private void request(int operation){CombatArtsNetwork.arena(operation,red,blue,redCount,blueCount,terrain);}
    private static Component fullMusicLabel(){
        return Component.translatable(ShinjukuMusic.manualPlaying()
                ? "screen.unlimitedvoid.rain_love_stop" : "screen.unlimitedvoid.rain_love_play");
    }
    private static Component autoMusicLabel(){
        return Component.translatable("screen.unlimitedvoid.rain_love_auto",
                Component.translatable(ClientQuality.shinjukuMusic()?"options.on":"options.off"));
    }
    @Override protected void init(){int x=width/2,y=30;
        addRenderableWidget(Button.builder(fighter(red),b->{red=(red+1)%IDS.length;b.setMessage(fighter(red));}).bounds(x-170,y,165,20).build());
        addRenderableWidget(Button.builder(fighter(blue),b->{blue=(blue+1)%IDS.length;b.setMessage(fighter(blue));}).bounds(x+5,y,165,20).build());
        addRenderableWidget(Button.builder(Component.literal("红方人数: "+redCount),b->{redCount=redCount%6+1;b.setMessage(Component.literal("红方人数: "+redCount));}).bounds(x-170,y+25,165,20).build());
        addRenderableWidget(Button.builder(Component.literal("蓝方人数: "+blueCount),b->{blueCount=blueCount%6+1;b.setMessage(Component.literal("蓝方人数: "+blueCount));}).bounds(x+5,y+25,165,20).build());
        addRenderableWidget(Button.builder(Component.literal("地形破坏: 关闭"),b->{terrain=!terrain;b.setMessage(Component.literal(terrain?"地形破坏: 开启（不恢复）":"地形破坏: 关闭"));}).bounds(x-170,y+50,340,20).build());
        addRenderableWidget(Button.builder(Component.literal("生成并开战"),b->request(0)).bounds(x-170,y+75,165,20).build());
        addRenderableWidget(Button.builder(Component.literal("清理本场角色"),b->request(1)).bounds(x+5,y+75,165,20).build());
        var full=addRenderableWidget(Button.builder(fullMusicLabel(),b->ShinjukuMusic.toggleFull()).bounds(x-170,y+100,165,20).build());
        fullMusic=full;
        addRenderableWidget(Button.builder(autoMusicLabel(),b->{
            ClientQuality.toggleShinjukuMusic();
            ShinjukuMusic.preferenceChanged();
            b.setMessage(autoMusicLabel());
        }).bounds(x+5,y+100,165,20).build());
        addRenderableWidget(Button.builder(Component.literal("关闭并观看"),b->onClose()).bounds(x-65,height-28,130,20).build());
        request(2);
    }
    @Override public boolean mouseScrolled(double x,double y,double amount){scroll=Math.max(0,scroll-(int)Math.signum(amount));return true;}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){renderBackground(g);g.drawCenteredString(font,title,width/2,12,0xffffff);String[] lines=status.split("\n");int visible=Math.max(1,(height-209)/11);scroll=Math.min(scroll,Math.max(0,lines.length-1-visible));g.drawString(font,lines[0],width/2-170,159,0xffe2e6eb);int y=172;for(int i=1+scroll;i<lines.length&&i<1+scroll+visible;i++){g.drawString(font,lines[i],width/2-170,y,0xffc3d7e7);y+=11;}if(lines.length>visible+1)g.drawCenteredString(font,"滚轮查看其余角色",width/2,height-42,0xff9eaabb);super.render(g,mx,my,partial);}
    @Override public boolean isPauseScreen(){return false;}
}
