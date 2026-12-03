package dev.unlimitedvoid;

/** Deterministic world-space cuts. No viewer coordinate participates in sampling. */
public final class ShrineSlashField {
    public static final int NEAR_BUDGET=80,FAR_BUDGET=160;
    public record Cut(double x,double y,double z,double dx,double dy,double dz,double length,double width,float alpha,boolean black){}
    private static long mix(long x){x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;x=(x^(x>>>27))*0x94d049bb133111ebL;return x^(x>>>31);}
    private static double unit(long x){return (mix(x)>>>11)*0x1.0p-53;}
    private static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    public static Cut sample(int gx,int gy,int gz,double cell,double radius,double age,double speed,long owner){
        if(radius<1||!Double.isFinite(radius)||!Double.isFinite(age)||!Double.isFinite(speed))return null;
        long seed=mix(owner^Double.doubleToLongBits(cell)^gx*0x632be59bd9b4e019L^gy*0x9e3779b97f4a7c15L^gz*0x85157af5L);
        double clock=age*Math.max(.25,Math.min(4,speed))/6+unit(seed),life=clock-Math.floor(clock);
        if(life>.36)return null;
        float alpha=(float)(smooth(life/.055)*(1-smooth((life-.09)/.27)));
        if(alpha<.015)return null;
        long burst=mix(seed+(long)Math.floor(clock)*0x9e3779b97f4a7c15L);
        double x=(gx+(unit(burst+1)-.5)*.84)*cell,y=(gy+(unit(burst+2)-.5)*.84)*cell,z=(gz+(unit(burst+3)-.5)*.84)*cell;
        double r=radius-.65;if(x*x+y*y+z*z>=r*r)return null;
        double az=unit(burst+4)*Math.PI*2,dy=unit(burst+5)*1.8-.9,h=Math.sqrt(1-dy*dy),dx=Math.cos(az)*h,dz=Math.sin(az)*h;
        double length=cell*(.3+.7*unit(burst+6)),dot=x*dx+y*dy+z*dz,disc=Math.sqrt(dot*dot+r*r-x*x-y*y-z*z);
        double a=Math.max(-length/2,-dot-disc),b=Math.min(length/2,-dot+disc);
        if(b-a<.8)return null;
        double shift=(a+b)/2;
        return new Cut(x+dx*shift,y+dy*shift,z+dz*shift,dx,dy,dz,b-a,.08+cell*.004*unit(burst+7),alpha,unit(burst+8)<.35);
    }
}
