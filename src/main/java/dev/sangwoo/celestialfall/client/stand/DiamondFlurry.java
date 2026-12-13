package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.Beat;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.Vec3d;

/**
 * Crazy Diamond's beatdown's rush from its own eyes (2.181.0, user request: "팔을 더 작게하고 주먹이 2개 밖에 없잖아 러시
 * 날린다는 느낌으로 엄청 빠르게 많은 주먹이 나가야해 1인칭으로", "화면에서 쏜다는 느낌으로"): not its own two arms but a
 * flurry of its fists, each smaller than its own (SIZE), shot one after another out of the screen at them pinned to the
 * rock, one every STEP (about sixty a second), from all round the frame (the user: "다 각도에서 쏘게 바꿔봐").
 * <ul>
 * <li>Each leaves from just in front of the lens (DEPTH), growing out of nothing as it goes (GROW): shot out of the
 * screen.</li>
 * <li>It flies straight onto them, quicker and quicker (THRUST: fastest as it lands), drives a little further in, holds
 * a moment (a heavy one longer: its hit-stop) and is drawn back a little as it fades (BACK).</li>
 * <li>It lands on them on the side it comes from (their head from above, their belly from below), now and then at
 * their middle; one in HEAVY is a heavy one.</li>
 * </ul>
 * Its forearm alone is drawn (the stand's own arm, smaller; DiamondPresence), solid and khaki in the clip's light
 * (CrazyDiamondModel.khaki), a warm yellow afterimage or two behind it as it flies, its arm behind it back to the frame's
 * edge it was shot from (DiamondBeatdownFx.arms: the clip's anime arm, an olive and pale yellow cel-shaded stroke as
 * wide as its forearm, FxTex.Shape.LIMB). They jolt the one struck as they land (DiamondBeatdown.victim, on this client's cutscene camera
 * only, where they are seen) and burst on them (DiamondBeatdownFx). Everything a function of the beatdown's clock and
 * seed and of the camera: every frame the same for the same moment.
 */
final class DiamondFlurry {
    private DiamondFlurry(){}

    // ───────────────────────────── when ─────────────────────────────

    /**
     * The first lands at FROM, then one every STEP (nearly sixty a second: the clip's thicket of arms) until TO, as it
     * has its last blow loaded (the clip's rush runs on until its last blow).
     */
    static final float FROM=DiamondBeatdown.POV_FROM+.05f,TO=DiamondBeatdown.LOADED-.01f,STEP=.017f;
    static final int COUNT=(int)Math.floor((TO-FROM)/STEP)+1;
    /**
     * (2.181.0) Its last blow from its own eyes: one more fist, fist COUNT, out of the bottom of the frame (its right, drawn
     * back by its head: from under the lens), bigger (LAST_SIZE), thrown from LOADED onto their face to land at FINAL and
     * held there through the last blow's hit-stop. Not one of the flurry's blows (the last blow has its own).
     */
    static final int LAST=COUNT;
    static final float LAST_SIZE=1.05f;
    static final double MOST_LAST=.8;
    /** How long fist {@code p} takes to fly onto them (the last blow: from LOADED to FINAL). */
    static float thrust(int p){return p>=LAST?DiamondBeatdown.FINAL-DiamondBeatdown.LOADED:THRUST;}
    /** How long fist {@code p} holds as it lands (a heavy one longer, the last blow through its hit-stop). */
    static float hold(Beat b,int p){return p>=LAST?DiamondBeatdown.FINAL_STOP:heavy(b,p)?HEAVY_HOLD:HOLD;}
    /** How long a fist takes to fly onto them, how long it holds as it lands (a heavy one longer), how long it takes to draw back and fade (seconds). */
    static final float THRUST=.055f,HOLD=.028f,HEAVY_HOLD=.06f,BACK=.06f;
    /** How long after it lands a fist is seen at the most (seconds). */
    static final float SEEN=HEAVY_HOLD+BACK;
    /** How much further in it drives as it lands (of its flight; a heavy one more), and how far back it is drawn as it fades. */
    static final float DRIVE=.05f,DRAWN=.35f;
    /** How much of its flight it takes to grow out of nothing at the lens. */
    static final float GROW=.5f;
    /** How big its arm is (of the stand's own): smaller than its own (the user: "팔을 더 작게"). */
    static final float SIZE=.55f;
    /** How far in front of the lens it leaves from (blocks, a little more or less each). */
    static final double DEPTH=.4;
    /** How often a fist is a heavy one (not the first few). */
    static final double HEAVY=.13;
    /**
     * The longest a fist (its forearm and fist) may look on the frame, of the frame's half-height, and how long its
     * forearm and fist are at the stand's own size (blocks): close to the lens it is drawn no bigger than that (else, just
     * shot out of the screen, its armour was a slab across the frame).
     */
    static final double MOST=.4,ARM=.6;
    /** Its size (of the stand's own) where it is {@code depth} blocks in front of the lens, the frame {@code tan} high a block: {@code size}, no bigger than MOST of the frame. */
    static float capped(float size,double depth,double tan){return capped(size,depth,tan,MOST);}
    static float capped(float size,double depth,double tan,double most){return (float)Math.min(size,most*Math.max(.02,depth)*tan/ARM);}
    /** The same for fist {@code f} (the last blow may fill more of the frame). */
    static float capped(Fist f,double depth,double tan){return capped(f.size(),depth,tan,f.k()>=LAST?MOST_LAST:MOST);}

    static double hash(int k){return Ease.hash(k);}
    /** When fist {@code p} lands (seconds on the beatdown's clock): a little off the even beat either way, never past its neighbours. */
    static float lands(Beat b,int p){
        if(p>=LAST)return DiamondBeatdown.FINAL;
        return FROM+STEP*(p+.42f*(float)(hash(b.seed*31+p*7919+3)-.5));
    }
    /** Whether fist {@code p} is a heavy one (the last blow is). */
    static boolean heavy(Beat b,int p){return p>=LAST||p>=5&&hash(b.seed*17+p*104729+5)<HEAVY;}
    /**
     * (2.181.0, the user: "다 각도에서 쏘게 바꿔봐") The way round the frame fist {@code p} comes from (radians: 0 from the
     * right, a quarter turn from the top): round it by the golden angle, so that each comes from far round from the last.
     */
    static double angle(Beat b,int p){
        if(p>=LAST)return -Math.PI/2+.12;
        return p*2.39996323+(b.seed&1023)*.0061+.5*(hash(b.seed*13+p*7+11)-.5);
    }
    /** Which side of the frame fist {@code p} comes from: -1 the left, 1 the right (which of its arms it is). */
    static int side(Beat b,int p){return Math.cos(angle(b,p))>=0?1:-1;}
    /** How many fists have landed by {@code t}. */
    static int landed(Beat b,float t){
        if(t<FROM-.1f)return 0;
        int n=Math.max(0,Math.min(COUNT,(int)Math.floor((t-FROM)/STEP)+2));
        while(n>0&&lands(b,n-1)>t)n--;
        return n;
    }

    // ───────────────────────────── where ─────────────────────────────

    /** Where fist {@code p} lands on them: how far across (along {@code b.r}), how high over their feet, how far out of their front toward the stand. */
    static double[] spot(Beat b,int p){
        // the last blow: their face
        if(p>=LAST)return new double[]{0,1.62,.25};
        int s=b.seed*29+p*131;
        // on the side it comes from (their head from above, their belly from below, a flank from the side), one in five
        // at their middle
        double a=angle(b,p),k=.35+.65*hash(s+1);
        if(hash(s+3)<.2)k=.08+.15*hash(s+4);
        double across=Math.cos(a)*.24*k,up=1.3+Math.sin(a)*.44*k;
        return new double[]{across,Math.max(.9,Math.min(1.75,up)),.25};
    }
    /** Where fist {@code p} lands on them as they are shown ({@code v}: without its own jolt), in the world. */
    static Vec3d hit(Beat b,Body v,int p){
        double[] s=spot(b,p);
        return DiamondBeatdown.point(b,v,-s[2],s[1]).add(b.r.multiply(s[0]));
    }
    /** How high on them fist {@code p} lands: 0 the chest, 1 the face, 2 the belly (DiamondRushHits.height's). */
    static int height(Beat b,int p){double up=spot(b,p)[1];return up>=1.45?1:up<1.08?2:0;}
    /**
     * Where fist {@code p} leaves from: just in front of the lens ({@code eye} looking along {@code z}, {@code x} its
     * right and {@code y} its up, the frame {@code tan} high and {@code aspect} wide at a block), out toward the frame's
     * edge the way round it comes from.
     */
    static Vec3d from(Beat b,int p,Vec3d eye,Vec3d x,Vec3d y,Vec3d z,double tan,double aspect){
        int s=b.seed*53+p*17;double a=angle(b,p),r=p>=LAST?.78:.62+.33*hash(s);
        double nx=Math.cos(a)*r,ny=Math.sin(a)*r;
        double d=DEPTH*(.9+.25*hash(s+4));
        return eye.add(z.multiply(d)).add(x.multiply(nx*tan*aspect*d)).add(y.multiply(ny*tan*d));
    }

    // ───────────────────────────── a fist this frame ─────────────────────────────

    /** How far along its flight fist {@code p} is at {@code t} (0 leaving, 1 landed, a little more as it drives in, less as it is drawn back); NaN while it is not seen. */
    static float reach(Beat b,int p,float t){
        float at=lands(b,p),th=thrust(p),hold=hold(b,p);boolean heavy=heavy(b,p);
        if(t<at-th||t>=at+hold+BACK)return Float.NaN;
        // quicker and quicker, fastest as it lands
        if(t<at)return (float)Math.pow((t-(at-th))/th,1.6);
        float drive=DRIVE*(heavy?1.6f:1);
        if(t<at+hold)return 1+drive*(float)Math.sin(Math.PI*Math.min(1,(t-at)/hold));
        return 1-DRAWN*Ease.smooth((t-at-hold)/BACK,0,1);
    }
    /** How solid fist {@code p} is at {@code t} (fading as it is drawn back). */
    static float shows(Beat b,int p,float t){
        float at=lands(b,p),hold=hold(b,p);
        return 1-Ease.smooth((t-at-hold)/BACK,.15f,1);
    }
    /** How big fist {@code p} is at {@code t} (of SIZE): out of nothing at the lens as it leaves. */
    static float grown(Beat b,int p,float t){
        float th=thrust(p),at=lands(b,p),u=(t-(at-th))/th;
        float g=.15f+.85f*Ease.smooth(u/GROW,0,1);
        return p>=LAST?g*LAST_SIZE/SIZE:g;
    }
    /** A fist this frame: where it left from, where it lands, which side, which, how far along (reach), how big (of SIZE), how solid, heavy. */
    record Fist(Vec3d from,Vec3d to,int side,int k,float in,float size,float alpha,boolean heavy){
        /** Where it is now. */
        Vec3d at(){return from.add(to.subtract(from).multiply(in));}
        /** Where it was {@code back} of its flight ago (an afterimage of it). */
        Vec3d at(float in){return from.add(to.subtract(from).multiply(in));}
    }
    /** Every fist seen at {@code t} on a camera at {@code eye} looking at {@code look}, its lens {@code fov} high, the frame {@code aspect} wide; the one struck shown at {@code v}. */
    static List<Fist> fists(Beat b,float t,Body v,Vec3d eye,Vec3d look,double fov,double aspect){
        var out=new ArrayList<Fist>();
        if(!DiamondBeatdown.pov(b,t))return out;
        Vec3d z=look.subtract(eye);if(z.lengthSquared()<1e-8)return out;z=z.normalize();
        Vec3d x=z.crossProduct(new Vec3d(0,1,0));if(x.lengthSquared()<1e-8)return out;x=x.normalize();
        Vec3d y=x.crossProduct(z);
        double tan=Math.tan(Math.toRadians(fov)/2);
        int m=landed(b,t+THRUST+.01f);
        for(int p=Math.max(0,m-18);p<m;p++){
            float in=reach(b,p,t);if(Float.isNaN(in))continue;
            out.add(new Fist(from(b,p,eye,x,y,z,tan,aspect),hit(b,v,p),side(b,p),p,in,SIZE*grown(b,p,t),shows(b,p,t),heavy(b,p)));
        }
        // its last blow, out of the bottom of the frame
        float in=reach(b,LAST,t);
        if(!Float.isNaN(in))out.add(new Fist(from(b,LAST,eye,x,y,z,tan,aspect),hit(b,v,LAST),1,LAST,in,SIZE*grown(b,LAST,t),shows(b,LAST,t),true));
        return out;
    }
    /** The fists as this client's camera sees them now (its eye, the way it looks, its lens, the window's shape). */
    static List<Fist> seen(Beat b,float t,float delta){
        var mc=net.minecraft.client.MinecraftClient.getInstance();var cam=mc.gameRenderer.getCamera();
        Vec3d eye=cam.getPos();var f=cam.getHorizontalPlane();
        var window=mc.getWindow();double aspect=window.getFramebufferWidth()/(double)Math.max(1,window.getFramebufferHeight());
        return fists(b,t,DiamondBeatdown.victim(b,t,false),eye,eye.add(f.x(),f.y(),f.z()),DiamondBeatdown.lens(b,delta),aspect);
    }

    // ───────────────────────────── the blows, for the jolts and the bursts ─────────────────────────────

    /** A fist landed: when, which, how high on them, which side it comes from (+1 toward {@code b.r}), heavy. */
    record Blow(float at,int k,int height,int side,boolean heavy){}
    /** The last {@code n} fists landed by {@code t} (latest first). */
    static List<Blow> blows(Beat b,float t,int n){
        var out=new ArrayList<Blow>(n);
        for(int p=landed(b,t)-1;p>=0&&out.size()<n;p--)out.add(new Blow(lands(b,p),p,height(b,p),side(b,p),heavy(b,p)));
        return out;
    }
}
