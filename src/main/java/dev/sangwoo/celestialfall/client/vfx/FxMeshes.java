package dev.sangwoo.celestialfall.client.vfx;

import net.minecraft.util.math.Vec3d;

/**
 * Meshes of flowing light (2.167.0): shapes in the round that the textured effects' flowing paint (FxTex, mode FLOW)
 * runs along, streaks moving on them by the caller's clock: a ribbon wound round an axis (wind round an arm), a cone
 * opening along an axis (a blast of air), a cap of a sphere facing a way (a shock dome) and a flat ring (a shock wave,
 * its light running round it). The closed ones fade where they turn edge on to the camera less than where they face it
 * (a shell of air is seen at its rims), and every one fades at its ends.
 */
public final class FxMeshes {
    private FxMeshes(){}

    /** Two unit vectors square to unit {@code d} and to each other. */
    public static Vec3d[] across(Vec3d d){
        Vec3d a=Math.abs(d.y)<.9?new Vec3d(0,1,0):new Vec3d(1,0,0);
        Vec3d e1=d.crossProduct(a).normalize();
        return new Vec3d[]{e1,d.crossProduct(e1).normalize()};
    }
    static float smooth(double x){x=Math.max(0,Math.min(1,x));return (float)(x*x*(3-2*x));}
    /**
     * How much a surface shows from the camera: {@code rim} at its rims (edge on), {@code face} where it faces it; and
     * nothing within a block and a half of the camera, coming in by four (a camera inside a shell of air does not see
     * a wall of light).
     */
    static float shell(Vec3d at,Vec3d normal,Vec3d camera,float face,float rim){
        Vec3d to=camera.subtract(at);double l=to.length();if(l<1e-6)return 0;
        double c=Math.abs(normal.dotProduct(to)/l);
        return (float)((face+(rim-face)*Math.pow(1-c,2.2))*smooth((l-1.5)/2.5));
    }

    /**
     * A ribbon wound round the line from {@code a} to {@code b}: {@code turns} times, its radius from {@code r0} at a to
     * {@code r1} at b, turned on by {@code phase} (radians), {@code width} wide (along the line) narrowing to a third at
     * b, its light running from a to b ({@code scroll}: how far the streaks have gone, in their own lengths), fading
     * at both ends; {@code alpha} its strength.
     */
    public static void helix(FxTex.Mesh m,Vec3d a,Vec3d b,double r0,double r1,double turns,double phase,double width,float scroll,float alpha,FxTex.Paint p,int steps){
        Vec3d axis=b.subtract(a);double len=axis.length();if(len<1e-4||alpha<=.002f)return;
        Vec3d d=axis.multiply(1/len);Vec3d[] e=across(d);
        Vec3d[][] pts=new Vec3d[steps+1][2];float[] u=new float[steps+1];float[][] al=new float[steps+1][2];
        for(int i=0;i<=steps;i++){
            double s=i/(double)steps,th=phase+turns*Math.PI*2*s,r=r0+(r1-r0)*s,w=width*(1-.66*s)*.5;
            Vec3d c=a.add(d.multiply(len*s)).add(e[0].multiply(Math.cos(th)*r)).add(e[1].multiply(Math.sin(th)*r));
            pts[i][0]=c.subtract(d.multiply(w));pts[i][1]=c.add(d.multiply(w));
            // its own length along it, in streaks of about a block and a half
            double arc=Math.sqrt(len*len+Math.pow(turns*Math.PI*2*(r0+r1)*.5,2));
            u[i]=(float)(s*arc/1.5)-scroll;
            float end=smooth(s/.18)*smooth((1-s)/.12);
            al[i][0]=al[i][1]=alpha*end;
        }
        m.grid(pts,u,new float[]{0,1},al,1,p);
    }

    /**
     * A cone from its tip at {@code a} along unit {@code d}, {@code length} long, its radius from {@code r0} to
     * {@code r1}: its light running out along it ({@code scroll}), faint at its tip and its mouth, seen at its rims,
     * faint seen down its axis.
     */
    public static void cone(FxTex.Mesh m,Vec3d a,Vec3d d,double length,double r0,double r1,float scroll,float alpha,FxTex.Paint p,int along,int round){
        if(length<1e-3||alpha<=.002f)return;
        // seen down its axis it is all rim (a disc of light): it fades there, to a sixth
        Vec3d mid=a.add(d.multiply(length*.5)),look=m.camera().subtract(mid);
        double ll=look.length();
        if(ll>1e-6)alpha*=1-.84f*smooth((Math.abs(d.dotProduct(look)/ll)-.55)/.35);
        if(alpha<=.002f)return;
        Vec3d[] e=across(d);
        Vec3d[][] pts=new Vec3d[along+1][round+1];float[] u=new float[along+1],v=new float[round+1];float[][] al=new float[along+1][round+1];
        double slope=(r1-r0)/length;
        for(int j=0;j<=round;j++)v[j]=2f*j/round;
        for(int i=0;i<=along;i++){
            double s=i/(double)along,r=r0+(r1-r0)*s;
            u[i]=(float)(s*length/1.6)-scroll;
            float end=smooth(s/.2)*smooth((1-s)/.3);
            for(int j=0;j<=round;j++){
                double th=Math.PI*2*j/round;
                Vec3d out=e[0].multiply(Math.cos(th)).add(e[1].multiply(Math.sin(th)));
                Vec3d q=a.add(d.multiply(length*s)).add(out.multiply(r));
                pts[i][j]=q;
                Vec3d n=out.subtract(d.multiply(slope)).normalize();
                al[i][j]=alpha*end*shell(q,n,m.camera(),.1f,1);
            }
        }
        m.grid(pts,u,v,al,0,p);
    }

    /**
     * A cap of a sphere round {@code c}, {@code radius} across, facing unit {@code d}: from its pole on d to
     * {@code reach} radians from it; its light running out from the pole ({@code scroll}), seen at its rims, fading at
     * its pole and its edge.
     */
    public static void cap(FxTex.Mesh m,Vec3d c,Vec3d d,double radius,double reach,float scroll,float alpha,FxTex.Paint p,int rings,int round){
        if(radius<1e-3||alpha<=.002f)return;
        Vec3d[] e=across(d);
        Vec3d[][] pts=new Vec3d[rings+1][round+1];float[] u=new float[rings+1],v=new float[round+1];float[][] al=new float[rings+1][round+1];
        for(int j=0;j<=round;j++)v[j]=2f*j/round;
        for(int i=0;i<=rings;i++){
            double s=i/(double)rings,ph=reach*s;
            u[i]=(float)(ph*radius/1.4)-scroll;
            float end=smooth(s/.25)*smooth((1-s)/.3);
            for(int j=0;j<=round;j++){
                double th=Math.PI*2*j/round;
                Vec3d n=d.multiply(Math.cos(ph)).add(e[0].multiply(Math.sin(ph)*Math.cos(th))).add(e[1].multiply(Math.sin(ph)*Math.sin(th)));
                Vec3d q=c.add(n.multiply(radius));
                pts[i][j]=q;
                al[i][j]=alpha*end*shell(q,n,m.camera(),.04f,1);
            }
        }
        m.grid(pts,u,v,al,0,p);
    }

    /**
     * A flat ring round {@code c} in the plane of unit {@code e1} and {@code e2}, from {@code r0} to {@code r1}: its
     * light running round it ({@code scroll}, in turns times its own count of streaks), brightest midway across it.
     */
    public static void ring(FxTex.Mesh m,Vec3d c,Vec3d e1,Vec3d e2,double r0,double r1,float scroll,int streaks,float alpha,FxTex.Paint p,int round){
        if(r1<=r0||alpha<=.002f)return;
        Vec3d[][] pts=new Vec3d[round+1][2];float[] u=new float[round+1];float[][] al=new float[round+1][2];
        for(int i=0;i<=round;i++){
            double th=Math.PI*2*i/round;
            Vec3d out=e1.multiply(Math.cos(th)).add(e2.multiply(Math.sin(th)));
            pts[i][0]=c.add(out.multiply(r0));pts[i][1]=c.add(out.multiply(r1));
            // round the ring a whole count of the noise's lengths (two units each), so it meets itself
            u[i]=(float)(2.0*streaks*i/round)-scroll;
            al[i][0]=al[i][1]=alpha;
        }
        m.grid(pts,u,new float[]{0,1},al,1,p);
    }
}
