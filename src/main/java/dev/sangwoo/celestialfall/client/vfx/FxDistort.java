package dev.sangwoo.celestialfall.client.vfx;

import net.minecraft.client.render.BufferBuilder;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Refraction geometry for the effect layer: bands whose uv.y runs across them (0 inner edge, 1 outer edge).
 * The shader bends the world behind a band outward on its outer half and inward on its inner half; the
 * strength is in pixels at full strength 1. (2.243.0) Or it has the world slip along a band's middle line, the two sides of a
 * cut each its own way ({@link #slip}).
 */
public final class FxDistort {
    private final BufferBuilder buffer;
    private final Matrix4f matrix;
    private int quads;
    FxDistort(BufferBuilder buffer,Matrix4f matrix){this.buffer=buffer;this.matrix=matrix;}
    private void point(Vec3d p,float u,float v,float strength){
        buffer.vertex(matrix,(float)p.x,(float)p.y,(float)p.z).texture(u,v).color(255,255,255,Math.max(0,Math.min(255,Math.round(strength*255)))).next();
    }
    /** Arc band in the plane (u,v) (point = o + (u cos a + v sin a) r) from {@code startDeg} over {@code lengthDeg}. */
    public void arc(Vec3d o,Vec3d u,Vec3d v,double outer,double width,double startDeg,double lengthDeg,float strength){
        if(!(strength>0)||lengthDeg==0||!(width>0))return;
        double inner=Math.max(0,outer-width);int n=Math.max(8,(int)Math.ceil(Math.abs(lengthDeg)/4));
        for(int i=0;i<n;i++){
            double t0=i/(double)n,t1=(i+1)/(double)n,a0=Math.toRadians(startDeg+lengthDeg*t0),a1=Math.toRadians(startDeg+lengthDeg*t1);
            // Fade in and out along the arc so its ends do not cut the world with a straight edge.
            float s0=strength*(float)Math.sin(Math.PI*t0),s1=strength*(float)Math.sin(Math.PI*t1);
            Vec3d r0=u.multiply(Math.cos(a0)).add(v.multiply(Math.sin(a0))),r1=u.multiply(Math.cos(a1)).add(v.multiply(Math.sin(a1)));
            point(o.add(r0.multiply(inner)),(float)t0,0,s0);point(o.add(r1.multiply(inner)),(float)t1,0,s1);
            point(o.add(r1.multiply(outer)),(float)t1,1,s1);point(o.add(r0.multiply(outer)),(float)t0,1,s0);quads++;
        }
    }
    /** Whole ring of {@code radius} (its outer edge), {@code width} deep. */
    public void ring(Vec3d center,Vec3d u,Vec3d v,double radius,double width,float strength){
        if(!(strength>0))return;
        double inner=Math.max(0,radius-width);int n=96;
        for(int i=0;i<n;i++){
            double a0=i*Math.PI*2/n,a1=(i+1)*Math.PI*2/n;
            Vec3d r0=u.multiply(Math.cos(a0)).add(v.multiply(Math.sin(a0))),r1=u.multiply(Math.cos(a1)).add(v.multiply(Math.sin(a1)));
            point(center.add(r0.multiply(inner)),(float)(i/(double)n),0,strength);point(center.add(r1.multiply(inner)),(float)((i+1)/(double)n),0,strength);
            point(center.add(r1.multiply(radius)),(float)((i+1)/(double)n),1,strength);point(center.add(r0.multiply(radius)),(float)(i/(double)n),1,strength);quads++;
        }
    }
    /** Band along any swept path, {@code inner[i]}..{@code outer[i]} across it ({@code n} points), fading in and out along its length. */
    public void ribbon(Vec3d[] inner,Vec3d[] outer,int n,float strength){
        if(!(strength>0)||n<2)return;
        for(int i=0;i+1<n;i++){
            float t0=i/(float)(n-1),t1=(i+1)/(float)(n-1),s0=strength*(float)Math.sin(Math.PI*t0),s1=strength*(float)Math.sin(Math.PI*t1);
            point(inner[i],t0,0,s0);point(inner[i+1],t1,0,s1);point(outer[i+1],t1,1,s1);point(outer[i],t0,1,s0);quads++;
        }
    }
    /** How far a slip of strength 1 moves the world beside the line on its outer side, of the height of the screen (fx_distort.fsh: SLIP of Amount). */
    public static final float SLIP=.022f*2.4f;
    /**
     * (2.243.0) The world slips along a cut: {@code n} places along it, the band's two sides at each ({@code inner[i]}..{@code
     * outer[i]}, the cut in the middle between them). What is on its outer side is moved on along it, what is on its inner side
     * back a little, the most right beside the line, not at all at the band's sides and at its ends. What is nearer the camera
     * than the band is stays where it is.
     */
    public void slip(Vec3d[] inner,Vec3d[] outer,int n,float strength){
        if(!(strength>0)||n<2)return;
        for(int i=0;i+1<n;i++){
            float t0=i/(float)(n-1),t1=(i+1)/(float)(n-1),s0=strength*along(t0),s1=strength*along(t1);
            slipped(inner[i],t0,0,s0);slipped(inner[i+1],t1,0,s1);slipped(outer[i+1],t1,1,s1);slipped(outer[i],t0,1,s0);quads++;
        }
    }
    /** How much of it there is {@code t} of the way along the cut (0 to 1): all of it but near its ends. */
    static float along(float t){float a=Math.min(1,t/.3f),b=Math.min(1,(1-t)/.16f);return a*a*(3-2*a)*b*b*(3-2*b);}
    /** (no red in its colour is what tells the shader) */
    private void slipped(Vec3d p,float u,float v,float strength){
        buffer.vertex(matrix,(float)p.x,(float)p.y,(float)p.z).texture(u,v).color(0,255,255,Math.max(0,Math.min(255,Math.round(strength*255)))).next();
    }
    /** Straight band from a to b, {@code width} wide along {@code side}. */
    public void band(Vec3d a,Vec3d b,Vec3d side,double width,float strength){
        if(!(strength>0))return;Vec3d s=side.normalize().multiply(width*.5);
        point(a.subtract(s),0,0,strength);point(b.subtract(s),1,0,strength);point(b.add(s),1,1,strength);point(a.add(s),0,1,strength);quads++;
    }
    int quads(){return quads;}
    BufferBuilder buffer(){return buffer;}
}
