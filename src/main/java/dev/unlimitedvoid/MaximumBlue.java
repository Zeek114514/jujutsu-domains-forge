package dev.unlimitedvoid;

import net.minecraft.world.phys.Vec3;

/** Maximum output is held and steered, never a normal travelling projectile. */
public final class MaximumBlue {
    public static final int PREPARING=11,CHARGING=12,ACTIVE=13,FADING=14;
    public static final int DECIDE=8,CHARGE=102,DURATION=200,FADE=16;
    public static final double DISTANCE=12,SPEED=1.6,RADIUS=5,PULL_RADIUS=12,SAFE_RADIUS=4;
    public static final float DAMAGE=28;
    private MaximumBlue(){}
    public static boolean phase(int phase){return phase>=PREPARING&&phase<=FADING;}
    public static Vec3 chargePosition(Vec3 eye,Vec3 forward,Vec3 right){
        return eye.add(forward.scale(2.1)).add(right.scale(.65)).add(right.cross(forward).normalize().scale(-.26));
    }
    public static Vec3 advance(Vec3 from,Vec3 desired){
        Vec3 delta=desired.subtract(from);double length=delta.length();
        return length>SPEED?from.add(delta.scale(SPEED/length)):desired;
    }
    public static boolean protectedPoint(Vec3 point,Vec3 feet){
        double x=point.x-feet.x,z=point.z-feet.z;
        return point.distanceToSqr(feet.add(0,1,0))<SAFE_RADIUS*SAFE_RADIUS||
                x*x+z*z<SAFE_RADIUS*SAFE_RADIUS&&point.y<=feet.y+1&&point.y>=feet.y-3;
    }
}
