package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.Beat;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Crazy Diamond's beatdown's rush as its cutscene's camera sees it in the clip's third and fourth shots (2.178.0, user
 * request: "원본은 1인칭으로 러시를 날려 때리는 타격감이 사는데 너가 만든건 그냥 기괴하고 뭔지도 모르겠어 4컷은 1인칭으로
 * 겁나빠른 러시를 꽂는거야", "그리고 내가 말한거 빼도 전부 다 이상하니까 멋있게 바꿔"): not the stand's own rush (E's, a
 * fist every 0.084 s: what everyone else sees it throw), its fists alone, each a punch of its own, far faster.
 * <ul>
 * <li>The third shot (their face from beside them): a fist every SIDE_STEP in from the stand's side of the frame, into
 * their face and jaw, a heavy one every few.</li>
 * <li>The fourth (from the stand's own eyes, first person): a fist every FRONT_STEP (forty a second) in from just out of
 * the frame, each from its own place round its edges (round by the golden angle, so that the next is far from the last),
 * landing round their outline on the side it comes from (their middle left mostly clear), a heavy one now and then; then
 * all of them in at once at their chest as its last blow comes (ALL), held there until its blast has the frame.</li>
 * </ul>
 * Each fist is the stand's arm as big as it is (DiamondPresence draws it: solid, never see-through), its shoulder out of
 * the frame: it snaps in along its line (THRUST: quicker and quicker, fastest as it lands), holds a moment (a heavy one
 * longer: its hit-stop) and draws back out of the frame along it (BACK). They jolt the one struck as they land
 * (DiamondBeatdown.victim, struck: on this client's cutscene camera only, where they are seen), burst on them
 * (DiamondBeatdownFx) and shake the camera a little. Everything is a function of the beatdown's clock and seed: every
 * frame the same for the same moment.
 */
final class DiamondBarrage {
    private DiamondBarrage(){}

    // ───────────────────────────── when ─────────────────────────────

    /** The third shot's fists: the first lands at SIDE_FROM, then one every SIDE_STEP until its cut. */
    static final float SIDE_FROM=DiamondBeatdown.SIDE+.05f,SIDE_STEP=.062f;
    /** The fourth shot's: the first at FRONT_FROM, then one every FRONT_STEP until they all come in at once. */
    static final float FRONT_FROM=DiamondBeatdown.FRONT+.02f,FRONT_STEP=.025f;
    /** All of them in at once at their chest (from ALL, over ALL_TIME) as its last blow comes, held until the blast has the frame. */
    static final float ALL=DiamondBeatdown.RING_ALL,ALL_TIME=DiamondBeatdown.RING_ALL_TIME;
    static final int SIDE_COUNT=(int)Math.floor((DiamondBeatdown.FRONT-.03f-SIDE_FROM)/SIDE_STEP)+1;
    static final int FRONT_COUNT=(int)Math.floor((ALL-.06f-FRONT_FROM)/FRONT_STEP)+1;
    /** Every fist (the third shot's first, then the fourth's), and how many come in at once at the last. */
    static final int COUNT=SIDE_COUNT+FRONT_COUNT,CONVERGE=8;
    /** How long a fist takes to snap in, how long it holds as it lands (a heavy one longer), how long it takes to draw back out of the frame (seconds). */
    static final float THRUST=.04f,HOLD=.035f,HEAVY_HOLD=.07f,BACK=.05f;
    /** The third shot's: how far back along its line it is drawn when out of sight (of the way from its shoulder to its fist: past its shoulder, out of the frame). */
    static final float RETRACT=1.15f;
    /** The fourth shot's: how far it slides out across the frame (square to the lens, outward the way it comes from) when out of sight (blocks): out of the frame, never back past the lens. */
    static final double SLIDE=1.5;
    /** How much further in it drives as it lands, and back (of its reach). */
    static final float DRIVE=.06f;
    /** How often a fist is a heavy one: the third shot's, the fourth's. */
    static final double SIDE_HEAVY=.3,FRONT_HEAVY=.12;
    /** How long after its blow lands a fist is seen at the most (seconds). */
    static final float SEEN=HEAVY_HOLD+BACK;

    static double hash(int k){return Ease.hash(k);}
    /** When fist {@code p} lands (seconds on the beatdown's clock): its time a little off the even beat either way, never past its neighbours. */
    static float lands(Beat b,int p){
        boolean front=p>=SIDE_COUNT;int q=front?p-SIDE_COUNT:p;float step=front?FRONT_STEP:SIDE_STEP;
        return (front?FRONT_FROM:SIDE_FROM)+step*(q+.42f*(float)(hash(b.seed*31+p*7919+3)-.5));
    }
    /** Whether fist {@code p} is a heavy one (not the first few of either shot). */
    static boolean heavy(Beat b,int p){
        boolean front=p>=SIDE_COUNT;int q=front?p-SIDE_COUNT:p;
        if(q<(front?4:1))return false;
        return hash(b.seed*17+p*104729+5)<(front?FRONT_HEAVY:SIDE_HEAVY);
    }
    /** How many fists have landed by {@code t}. */
    static int landed(Beat b,float t){
        if(t<SIDE_FROM-.1f)return 0;
        int n;
        if(t<FRONT_FROM-.1f)n=Math.min(SIDE_COUNT,(int)Math.floor((t-SIDE_FROM)/SIDE_STEP)+2);
        else n=SIDE_COUNT+Math.min(FRONT_COUNT,(int)Math.floor((t-FRONT_FROM)/FRONT_STEP)+2);
        n=Math.max(0,Math.min(COUNT,n));
        while(n>0&&lands(b,n-1)>t)n--;
        return n;
    }
    /** The way round the frame fist {@code p} of the fourth shot comes from (radians: 0 from the right, a quarter turn from the top). */
    static double angle(Beat b,int p){
        int q=p-SIDE_COUNT;
        return q*2.39996323+(b.seed&1023)*.0061+.55*(hash(b.seed*13+p*7+11)-.5);
    }

    // ───────────────────────────── where ─────────────────────────────

    /**
     * Where fist {@code p} lands on them, in their frame: how far across (blocks along its user's right, {@code b.r}), how
     * high over their feet, and how far out of their front toward the stand. The third shot's: their face and jaw; the
     * fourth's: round their outline on the side it comes from (their head, a shoulder, a flank), some on their face and
     * chest.
     */
    static double[] spot(Beat b,int p){
        int s=b.seed*29+p*131;
        if(p<SIDE_COUNT){
            double up=1.4+.36*hash(s+1),across=(hash(s+2)-.5)*.2;
            return new double[]{across,up,.26};
        }
        double a=angle(b,p),k=.45+.55*hash(s+3);
        // one in six straight at their middle (their face or chest), the rest round their outline
        if(hash(s+4)<.16)k=.12+.2*hash(s+5);
        double across=Math.cos(a)*.34*k,up=1.26+Math.sin(a)*.56*k;
        return new double[]{across,MathHelper.clamp(up,.75,1.9),.24};
    }
    /** Fist {@code p}'s blow on them as they are shown ({@code v}: without its own jolt), in the world. */
    static Vec3d hit(Beat b,Body v,int p){
        double[] s=spot(b,p);
        return DiamondBeatdown.point(b,v,-s[2],s[1]).add(b.r.multiply(s[0]));
    }
    /** How high on them fist {@code p} lands: 0 the chest, 1 the face, 2 the belly (as the stand's own fists, DiamondRushHits.height). */
    static int height(Beat b,int p){double up=spot(b,p)[1];return up>=1.45?1:up<.98?2:0;}
    /**
     * The way fist {@code p} goes as it lands, in the world (as its arm runs, roughly: for its jolt, where nothing of the
     * camera is known): the third shot's in from the stand's side, the fourth's in from round the frame toward their middle.
     */
    static Vec3d way(Beat b,int p){
        Vec3d up=new Vec3d(0,1,0);
        if(p<SIDE_COUNT){int s=b.seed*37+p*53;return b.f.add(b.r.multiply((hash(s)-.5)*.5)).add(up.multiply((hash(s+1)-.4)*.4)).normalize();}
        // (its shoulders, roughly: the fourth shot's eye where the stand's are, round the frame a block in front of it)
        double a=angle(b,p);double[] s=spot(b,p);
        return b.f.multiply(1.1).add(b.r.multiply(s[0]-Math.cos(a)*1.0)).add(up.multiply(s[1]-1.62-Math.sin(a)*.6)).normalize();
    }

    // ───────────────────────────── a blow, for the jolts ─────────────────────────────

    /** A fist landed: when, which, how high on them (DiamondRushHits.height's), which way across it goes (+1 toward {@code b.r}), heavy, its seed and its way. */
    record Blow(float at,int k,int height,int side,boolean heavy,int seed,Vec3d way){}
    /** The last {@code n} fists landed by {@code t} (latest first), with all of them in at once as one heavy blow. */
    static List<Blow> blows(Beat b,float t,int n){
        var out=new ArrayList<Blow>(n);
        float all=ALL+ALL_TIME;
        if(t>=all)out.add(new Blow(all,COUNT,0,1,true,b.seed*41+7,b.f));
        int m=landed(b,t);
        for(int p=m-1;p>=0&&out.size()<n;p--){
            Vec3d w=way(b,p);double across=w.dotProduct(b.r);
            out.add(new Blow(lands(b,p),p,height(b,p),across>=0?1:-1,heavy(b,p),b.seed+p*131,w));
        }
        return out;
    }

    // ───────────────────────────── the arms, as drawn ─────────────────────────────

    /**
     * Where the fourth shot's arms' shoulders are: on a rectangle EDGE times the frame's own round its middle (just out of
     * it), DEPTH blocks in front of the lens (a little more or less each); so its arms come in from just out of every edge
     * of the frame, as big as they are, onto them.
     */
    static double EDGE=1.1,DEPTH=.7;
    /** How big its arms are drawn at the most and the least (of the stand's own): as big as they must be to reach, so far as these let; stretched along themselves alone the rest of the way. */
    static float BIG=.8f,SMALL=.7f;
    /** The third shot's arms: how far back from where they land their shoulders are, out on the stand's side of the frame (blocks), and how far they vary up and in depth. */
    static double SIDE_REACH=.8,SIDE_UP=.14,SIDE_DEEP=.22;
    /** (For the capture tools) "EDGE/DEPTH/BIG/SIDE_REACH": the arms placed so in this entry, to try a placing before it goes in. */
    static volatile float[] tuned;
    static double edge(){var t=tuned;return t!=null&&t.length>0?t[0]:EDGE;}
    static double depth(){var t=tuned;return t!=null&&t.length>1?t[1]:DEPTH;}
    static float big(){var t=tuned;return t!=null&&t.length>2?t[2]:BIG;}
    static double sideReach(){var t=tuned;return t!=null&&t.length>3?t[3]:SIDE_REACH;}

    /** An arm this frame: its shoulder and its fist (where they are now, along its line), which arm it is (0 left, 1 right), which fist (COUNT: one of those all coming in at the last), how far in (0 out of sight, 1 landed). */
    record Arm(Vec3d shoulder,Vec3d fist,int side,int k,float in){}
    /** How far in fist {@code p} is at {@code t} (0 out of sight, 1 landed; a little more as it drives in); NaN while it is not seen. */
    static float reach(Beat b,int p,float t){
        float at=lands(b,p),hold=heavy(b,p)?HEAVY_HOLD:HOLD;
        if(t<at-THRUST||t>=at+hold+BACK)return Float.NaN;
        // quicker and quicker in, fastest as it lands
        if(t<at)return (float)Math.pow((t-(at-THRUST))/THRUST,1.7);
        float d=DRIVE*(float)Math.sin(Math.PI*Math.min(1,(t-at)/Math.max(.02f,hold)));
        if(t<at+hold)return 1+d;
        return 1-Ease.smooth((t-at-hold)/BACK,0,1);
    }
    /**
     * The arms drawn this frame at {@code t} on this client's cutscene camera ({@code eye} looking along {@code look},
     * its lens {@code fov} high, the frame {@code aspect} wide), the one struck shown at {@code v}: every fist seen now;
     * at the last, all of them in at once. Solid, each sliding in along its line from out of the frame.
     */
    static List<Arm> arms(Beat b,float t,Body v,Vec3d eye,Vec3d look,double fov,double aspect){
        var out=new ArrayList<Arm>();
        if(!b.scene||t<DiamondBeatdown.SIDE||t>=DiamondBeatdown.FINAL+.12f)return out;
        Vec3d z=look.subtract(eye);if(z.lengthSquared()<1e-8)return out;z=z.normalize();
        Vec3d x=z.crossProduct(new Vec3d(0,1,0));if(x.lengthSquared()<1e-8)return out;x=x.normalize();
        Vec3d y=x.crossProduct(z);
        double tan=Math.tan(Math.toRadians(fov)/2);
        int m=landed(b,t+THRUST+.01f);boolean front=t>=DiamondBeatdown.FRONT;
        for(int p=Math.max(0,m-14);p<m;p++){
            // each shot its own fists (its camera's: the third's are gone at its cut, the fourth's come in from it)
            if(p>=SIDE_COUNT!=front)continue;
            float in=reach(b,p,t);if(Float.isNaN(in))continue;
            Vec3d fist=hit(b,v,p),shoulder=shoulder(b,p,fist,eye,x,y,z,tan,aspect);
            // the fourth shot's driving in as it lands: its fist further along its line, its shoulder where it is (out of the frame)
            if(front&&in>1){out.add(new Arm(shoulder,fist.add(fist.subtract(shoulder).multiply(in-1)),side(b,p,x,shoulder,fist),p,in));continue;}
            Vec3d back=front?slide(b,p,x,y,in):fist.subtract(shoulder).multiply(-RETRACT*(1-in));
            out.add(new Arm(shoulder.add(back),fist.add(back),side(b,p,x,shoulder,fist),p,in));
        }
        // all of them in at once at their chest as its last blow comes, from all round the frame
        float all=Ease.smooth(t,ALL,ALL+ALL_TIME);
        if(all>0&&front){
            Vec3d chest=DiamondBeatdown.point(b,v,-.3,1.25);
            float in=(float)Math.pow(all,1.7);
            for(int i=0;i<CONVERGE;i++){
                double a=(i+.5)*Math.PI*2/CONVERGE+.2*(hash(b.seed*43+i)-.5);
                Vec3d to=chest.add(b.r.multiply(Math.cos(a)*.17)).add(0,Math.sin(a)*.26,0);
                Vec3d from=round(eye,x,y,z,tan,aspect,a,depth(),1);
                Vec3d back=x.multiply(Math.cos(a)).add(y.multiply(Math.sin(a))).multiply(SLIDE*(1-in));
                out.add(new Arm(from.add(back),to.add(back),Math.cos(a)>=0?1:0,COUNT,in));
            }
        }
        return out;
    }
    /**
     * How far fist {@code p}'s arm of the fourth shot is moved off where it lands, {@code in} (to 1) of the way in: out
     * across the frame the way it comes from (square to the lens: never back past it, where an arm would fill the frame)
     * while it is out of sight.
     */
    static Vec3d slide(Beat b,int p,Vec3d x,Vec3d y,float in){
        double a=angle(b,p);
        return x.multiply(Math.cos(a)).add(y.multiply(Math.sin(a))).multiply(SLIDE*(1-in));
    }
    /** The arms as this client's camera draws them now (its eye, the way it looks, its lens, the window's shape). */
    static List<Arm> seen(Beat b,float t,float delta){
        var mc=net.minecraft.client.MinecraftClient.getInstance();var cam=mc.gameRenderer.getCamera();
        Vec3d eye=cam.getPos();var f=cam.getHorizontalPlane();
        var window=mc.getWindow();double aspect=window.getFramebufferWidth()/(double)Math.max(1,window.getFramebufferHeight());
        return arms(b,t,DiamondBeatdown.victim(b,t),eye,eye.add(f.x(),f.y(),f.z()),DiamondBeatdown.lens(b,delta),aspect);
    }
    /** The point {@code d} blocks in front of the lens on the rectangle EDGE times the frame's own round its middle, the way {@code a} round it (0 the right, a quarter turn the top), {@code j} times further out. */
    static Vec3d round(Vec3d eye,Vec3d x,Vec3d y,Vec3d z,double tan,double aspect,double a,double d,double j){
        double c=Math.cos(a),s=Math.sin(a),k=edge()*j/Math.max(Math.abs(c),Math.abs(s)),half=tan*d;
        return eye.add(x.multiply(c*k*half*aspect)).add(y.multiply(s*k*half)).add(z.multiply(d));
    }
    /** Fist {@code p}'s shoulder: the fourth shot's just out of the frame (round its edges), the third's out on the stand's side of it. */
    static Vec3d shoulder(Beat b,int p,Vec3d fist,Vec3d eye,Vec3d x,Vec3d y,Vec3d z,double tan,double aspect){
        if(p>=SIDE_COUNT){
            double d=depth()*(.85+.3*hash(b.seed*53+p));
            return round(eye,x,y,z,tan,aspect,angle(b,p),d,1+.08*hash(b.seed*47+p*3));
        }
        int s=b.seed*59+p*17;
        // the stand's side of the frame: toward its user from the one struck, as the third shot sees it
        Vec3d out=x.dotProduct(b.f)<0?x:x.multiply(-1);
        return fist.add(out.multiply(sideReach()*(.92+.2*hash(s)))).add(y.multiply(SIDE_UP*(2*hash(s+1)-1)+.04)).add(z.multiply(SIDE_DEEP*(2*hash(s+2)-1)));
    }
    /** Which of the stand's arms fist {@code p} is (0 its left, 1 its right): as it is on the frame from where its eyes are, or by turns. */
    static int side(Beat b,int p,Vec3d x,Vec3d shoulder,Vec3d fist){
        if(p<SIDE_COUNT)return p&1;
        return shoulder.subtract(fist).dotProduct(x)>=0?1:0;
    }
}
