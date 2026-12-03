package dev.unlimitedvoid.client;

import dev.unlimitedvoid.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import java.util.*;

/** Contact-space burst. Lifetime and geometry do not depend on a victim's effect map. */
public final class BlackFlashRenderer {
    private record Burst(int target,Vec3 contact,Vec3 direction,long seed,int stage,long born){}
    private static final ArrayDeque<Burst> BURSTS=new ArrayDeque<>();
    static int rays;
    static void clear(){BURSTS.clear();rays=0;}
    public static void receive(int target,Vec3 point,Vec3 direction,long seed,int stage){var mc=Minecraft.getInstance();if(mc.level==null)return;while(BURSTS.size()>=32)BURSTS.removeFirst();BURSTS.add(new Burst(target,point,direction,seed,stage,mc.level.getGameTime()));}
    static float shake(){var mc=Minecraft.getInstance();if(mc.level==null)return 0;float strength=0;for(var b:BURSTS){float age=mc.level.getGameTime()+mc.getFrameTime()-b.born;strength=Math.max(strength,(float)(Math.max(0,1-age/4)*Math.max(0,1-b.contact.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())/256)));}return strength;}
    static void render(RenderLevelStageEvent event){
        rays=0;var mc=Minecraft.getInstance();if(mc.level==null){clear();return;}long now=mc.level.getGameTime();BURSTS.removeIf(b->now-b.born>=BlackFlashRules.IMPACT);
        if(BURSTS.isEmpty())return;Vec3 camera=event.getCamera().getPosition();var source=mc.renderBuffers().bufferSource();var vertices=source.getBuffer(RenderType.debugQuads());Matrix4f matrix=event.getPoseStack().last().pose();
        for(var b:BURSTS){
            if(b.contact.distanceToSqr(camera)>64*64)continue;float age=now+(mc.isPaused()?0:event.getPartialTick())-b.born,fade=1-LimitlessKind.smooth((age-2)/6);
            var random=new Random(b.seed);Vec3 forward=b.direction,right=forward.cross(new Vec3(0,1,0)).normalize();if(right.lengthSqr()<.5)right=new Vec3(1,0,0);Vec3 up=right.cross(forward).normalize();
            float growth=.2f+.8f*LimitlessKind.smooth((age-.4f)/1.8f);
            // Small ragged black contact core; the white lighting belongs to the hit, not a glowing rope.
            Vec3 view=camera.subtract(b.contact).normalize(),cx=view.cross(new Vec3(0,1,0)).normalize();if(cx.lengthSqr()<.5)cx=right;Vec3 cy=cx.cross(view).normalize();
            float core=(.10f+.10f*growth)*fade;for(int i=0;i<18;i++){
                double a=i*Math.PI/9,an=(i+1)*Math.PI/9;double r=core*(.8+random.nextDouble()*.5),rn=core*(.8+random.nextDouble()*.5);
                Vec3 first=b.contact.add(cx.scale(Math.cos(a)*r)).add(cy.scale(Math.sin(a)*r)),next=b.contact.add(cx.scale(Math.cos(an)*rn)).add(cy.scale(Math.sin(an)*rn));
                quad(vertices,matrix,camera,b.contact,first,next,b.contact,6,3,8,(int)(235*fade));
            }
            for(int ray=0;ray<7;ray++){
                double angle=(ray+random.nextDouble()*.5)*Math.PI*2/7,length=(.75+random.nextDouble()*.85)*(1+(b.stage-1)*.06)*growth;
                Vec3 radial=right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))),end=b.contact.add(radial.scale(length)).add(forward.scale(random.nextDouble()*.42));
                Vec3 previous=b.contact;
                for(int part=1;part<=6;part++){
                    double t=part/6.;Vec3 next=b.contact.lerp(end,t);if(part<6)next=next.add(right.scale((random.nextDouble()-.5)*.17)).add(up.scale((random.nextDouble()-.5)*.17));
                    float width=(float)(.033*Math.pow(1-(part-1)/6.,1.25)*fade*(.65+random.nextDouble()*.7));
                    ribbon(vertices,matrix,camera,previous,next,width,(int)(230*fade));previous=next;rays++;
                    if(part==3&&ray%2==0){Vec3 branch=next.add(radial.scale(.30*growth)).add(up.scale((random.nextDouble()-.5)*.5));ribbon(vertices,matrix,camera,next,branch,width*.55f,(int)(190*fade));rays++;}
                }
            }
            if(age<4){float ring=.13f+.75f*LimitlessKind.smooth(age/4),alpha=1-LimitlessKind.smooth(age/4);for(int i=0;i<24;i++){
                double a=i*Math.PI/12,an=(i+1)*Math.PI/12;Vec3 x=right.scale(Math.cos(a)).add(up.scale(Math.sin(a))),y=right.scale(Math.cos(an)).add(up.scale(Math.sin(an)));
                quad(vertices,matrix,camera,b.contact.add(x.scale(ring)),b.contact.add(x.scale(ring+.018)),b.contact.add(y.scale(ring+.018)),b.contact.add(y.scale(ring)),35,2,9,(int)(155*alpha));
            }}
            if(age>2)for(int i=0;i<9;i++){double a=random.nextDouble()*Math.PI*2,d=.3+(age-2)*.11;Vec3 drift=right.scale(Math.cos(a)).add(up.scale(Math.sin(a))),p=b.contact.add(drift.scale(d)),side=up.scale(.015*fade);quad(vertices,matrix,camera,p.subtract(side),p.add(side),p.add(drift.scale(.09*fade)),p.subtract(side),8,3,9,(int)(220*fade));}
        }
        source.endBatch(RenderType.debugQuads());
    }
    private static void ribbon(VertexConsumer b,Matrix4f matrix,Vec3 camera,Vec3 from,Vec3 to,float width,int alpha){
        Vec3 side=to.subtract(from).cross(camera.subtract(from)).normalize().scale(width),toward=camera.subtract(from).normalize().scale(.003);
        quad(b,matrix,camera,from.subtract(side),from.add(side),to.add(side.scale(.65)),to.subtract(side.scale(.65)),5,2,7,alpha);
        side=side.scale(.21);quad(b,matrix,camera,from.subtract(side).add(toward),from.add(side).add(toward),to.add(side.scale(.65)).add(toward),to.subtract(side.scale(.65)).add(toward),167,5,25,(int)(alpha*.85));
    }
    private static void quad(VertexConsumer b,Matrix4f matrix,Vec3 camera,Vec3 a,Vec3 c,Vec3 d,Vec3 e,int red,int green,int blue,int alpha){for(var p:new Vec3[]{a,c,d,e}){var q=p.subtract(camera);b.vertex(matrix,(float)q.x,(float)q.y,(float)q.z).color(red,green,blue,alpha).endVertex();}}
}
