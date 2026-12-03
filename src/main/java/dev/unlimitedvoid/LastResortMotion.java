package dev.unlimitedvoid;

import net.minecraft.world.phys.Vec3;

/** Shared spiral orbit and overhead fusion anchor for the NPC last-resort performance. */
public final class LastResortMotion {
    public static final int PHASE=6,RISE=36,ORBIT=64,MERGE=30,TOTAL=RISE+ORBIT+MERGE;
    public static final double HEIGHT=8,FUSION_HEIGHT=3.2;
    public record Arm(float x,float y,Vec3 hand){}
    private LastResortMotion(){}
    public static float merge(float age){return LimitlessKind.smooth((age-RISE-ORBIT)/MERGE);}
    public static float visible(float age){return LimitlessKind.smooth((age-12)/18);}
    public static Arm arm(float age,boolean right){
        float lift=LimitlessKind.smooth((age-RISE)/(TOTAL-RISE)),sign=right?1:-1;
        return new Arm(-.6f-2.15f*lift,sign*-.25f*lift,Vec3.ZERO);
    }
    public static Vec3 worldOrb(Vec3 feet,Vec3 forward,float age,boolean blue){
        float join=merge(age),rise=LimitlessKind.smooth((age-12)/(TOTAL-12f));
        double angle=age*.16+(blue?0:Math.PI),radius=1.75*(1-join);
        Vec3 side=forward.cross(new Vec3(0,1,0)).normalize();
        return feet.add(side.scale(Math.cos(angle)*radius)).add(forward.scale(Math.sin(angle)*radius)).add(0,.85+(FUSION_HEIGHT-.85)*rise,0);
    }
}
