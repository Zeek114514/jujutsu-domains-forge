package dev.unlimitedvoid;

public final class ShrineSlashFieldCheck {
    private static int checks;
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        int[] bands=new int[5],octants=new int[8];int high=0,low=0,total=0;
        for(double t=0;t<120;t+=1.25)for(int x=-9;x<=9;x++)for(int y=-9;y<=9;y++)for(int z=-9;z<=9;z++){
            var c=ShrineSlashField.sample(x,y,z,24,200,t,1,13579);
            if(c==null)continue;
            total++;double r=Math.sqrt(c.x()*c.x()+c.y()*c.y()+c.z()*c.z());
            bands[Math.min(4,(int)(r/40))]++;octants[(c.x()>0?1:0)|(c.y()>0?2:0)|(c.z()>0?4:0)]++;
            if(c.y()>140)high++;if(c.y()<-140)low++;
            for(int side:new int[]{-1,1}){
                double a=side*c.length()/2,xx=c.x()+c.dx()*a,yy=c.y()+c.dy()*a,zz=c.z()+c.dz()*a;
                check(xx*xx+yy*yy+zz*zz<=200*200,"cut endpoints stay inside authoritative sphere");
            }
            check(c.alpha()>0&&c.alpha()<=1&&c.width()>0&&c.length()>=.8,"bounded visible pulse");
            check(c.equals(ShrineSlashField.sample(x,y,z,24,200,t,1,13579)),"same cell/time gives identical world-space cut for every viewer");
        }
        for(int n:bands)check(n>100,"all radial bands covered, including 160-200 blocks");
        for(int n:octants)check(n>100,"all eight sphere octants covered");
        check(high>100&&low>100&&total>10000,"full vertical and horizontal coverage");
        for(double speed:new double[]{.25,1,4}){
            int active=0;for(double t=0;t<80;t+=.25)if(ShrineSlashField.sample(0,0,0,12,16,t,speed,24)!=null)active++;
            check(active>10,"small domains retain close slashes at every speed");
        }
        check(ShrineSlashField.sample(0,0,0,24,200,Double.NaN,1,0)==null,"invalid age rejected");
        check(ShrineSlashField.sample(0,0,0,24,200,1,Double.NaN,0)==null,"invalid speed rejected");
        check(ShrineSlashField.NEAR_BUDGET+ShrineSlashField.FAR_BUDGET==240,"bounded per-domain field geometry");
        System.out.println("Shrine slash field: "+checks+" checks PASS; pulses="+total+" bands="+java.util.Arrays.toString(bands));
    }
}
