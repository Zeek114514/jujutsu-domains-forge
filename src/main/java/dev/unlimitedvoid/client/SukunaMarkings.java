package dev.unlimitedvoid.client;

import dev.unlimitedvoid.UnlimitedVoid;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** Procedural skin-surface marks; original player textures and equipment are untouched. */
public final class SukunaMarkings {
    private record Form(int family,long start,float initial){}
    private static final Map<UUID,Form> FORMS=new HashMap<>();private static Object level;
    private static final ResourceLocation WHITE=new ResourceLocation(UnlimitedVoid.ID,"dynamic/mark_white");private static boolean texture;
    static int faceQuads,armQuads,firstPersonQuads;
    public static void receive(UUID owner, int family, long start) {
        var currentLevel = Minecraft.getInstance().level;
        if (level != currentLevel) {
            FORMS.clear();
            level = currentLevel;
        }
        var old = FORMS.get(owner);
        if (old != null && old.family == family && old.start == start) return;
        float initial = old == null ? (start > 0 ? 1 - family : family) : weight(old, 0, 0);
        FORMS.put(owner, new Form(family, start, initial));
    }
    private static float weight(Form f,int delay,float partial){var l=Minecraft.getInstance().level;if(l==null||f==null)return 0;float age=l.getGameTime()+partial-f.start-delay,t=Math.max(0,Math.min(1,age/(30f-delay)));t=t*t*(3-2*t);return f.initial+((f.family==1?1:0)-f.initial)*t;}
    public static float weight(UUID id,int delay,float partial){var l=Minecraft.getInstance().level;if(level!=l){FORMS.clear();level=l;return 0;}return weight(FORMS.get(id),delay,partial);}
    private static VertexConsumer buffer(MultiBufferSource buffers){if(!texture){var image=new NativeImage(1,1,false);image.setPixelRGBA(0,0,-1);Minecraft.getInstance().getTextureManager().register(WHITE,new DynamicTexture(image));texture=true;}return buffers.getBuffer(RenderType.entityTranslucent(WHITE));}
    private static void quad(VertexConsumer b,PoseStack pose,int light,float alpha,float x1,float y1,float z1,float x2,float y2,float z2,float nx,float ny,float nz){
        var p=pose.last();float[][] corners;
        if(nx!=0)corners=new float[][]{{x1,y1,z1},{x1,y2,z1},{x2,y2,z2},{x2,y1,z2}};
        else corners=new float[][]{{x1,y1,z1},{x2,y1,z1},{x2,y2,z2},{x1,y2,z2}};
        for(var v:corners)b.vertex(p.pose(),v[0]/16,v[1]/16,v[2]/16).color(.018f,.009f,.015f,alpha).uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(p.normal(),nx,ny,nz).endVertex();
    }
    private static final int[][] FACE={
        {12,2,14,8},{18,2,20,8},{12,7,16,9},{16,7,20,9},{15,9,17,12},
        {3,17,7,18},{5,18,10,19},{25,17,29,18},{22,18,27,19},
        {14,17,18,18},{13,18,14,19},{18,18,19,19},
        {1,19,3,23},{3,22,5,25},{5,25,8,27},{8,27,13,29},
        {29,19,31,23},{27,22,29,25},{24,25,27,27},{19,27,24,29},
        {12,29,14,32},{16,30,18,32},{20,29,22,32}};
    private static void head(PoseStack pose,MultiBufferSource buffers,int light,ModelPart head,float alpha){if(alpha<.005f)return;pose.pushPose();try{head.translateAndRotate(pose);var b=buffer(buffers);for(var r:FACE){quad(b,pose,light,alpha,r[0]/4f-4,r[1]/4f-8,-4.27f,r[2]/4f-4,r[3]/4f-8,-4.27f,0,0,-1);faceQuads++;}}finally{pose.popPose();}}
    public static void arm(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer p,ModelPart part,boolean left,float partial,boolean firstPerson){
        float a=weight(p.getUUID(),12,partial);if(a<.005f||p.isInvisible())return;boolean slim=p.getModelName().equals("slim");float low=left?-1:slim?-2:-3,high=low+(slim?3:4);
        pose.pushPose();try{part.translateAndRotate(pose);var b=buffer(buffers);for(float y:new float[]{3.1f,7.6f,9.1f}){
            float thick=y<4?.38f:.55f;quad(b,pose,light,a,low-.26f,y,-2.26f,high+.26f,y+thick,-2.26f,0,0,-1);quad(b,pose,light,a,low-.26f,y,2.26f,high+.26f,y+thick,2.26f,0,0,1);
            quad(b,pose,light,a,low-.26f,y,-2.26f,low-.26f,y+thick,2.26f,-1,0,0);quad(b,pose,light,a,high+.26f,y,-2.26f,high+.26f,y+thick,2.26f,1,0,0);armQuads+=4;if(firstPerson)firstPersonQuads+=4;
        }}finally{pose.popPose();}
    }
    @Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class SukunaMarkingsRegistration{@SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers e){for(String skin:e.getSkins()){PlayerRenderer renderer=e.getSkin(skin);if(renderer!=null)renderer.addLayer(new Marks(renderer));}}}
    private static final class Marks extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>>{
        Marks(PlayerRenderer renderer){super(renderer);}
        @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer p,float limb,float amount,float partial,float age,float yaw,float pitch){
            if(p.isInvisible())return;var model=getParentModel();head(pose,buffers,light,model.head,weight(p.getUUID(),0,partial));arm(pose,buffers,light,p,model.rightArm,false,partial,false);arm(pose,buffers,light,p,model.leftArm,true,partial,false);
            float a=weight(p.getUUID(),7,partial);if(a>.005f){pose.pushPose();try{model.body.translateAndRotate(pose);quad(buffer(buffers),pose,light,a,-1.4f,.3f,-2.27f,1.4f,.65f,-2.27f,0,0,-1);}finally{pose.popPose();}}
        }
    }
    private SukunaMarkings(){}
}
