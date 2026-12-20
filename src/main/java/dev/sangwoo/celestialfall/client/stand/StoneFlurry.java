package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.client.stand.StoneBeatdown.Beat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.Vec3d;

/**
 * Stone Free's beatdown's rush seen from right in front of the face of the one struck (2.213.0, user requests: "불 이펙트는
 * 넣지말고 저것도 크레이지 다이아몬드처럼 1인칭으로 때리게 만들자", "그대신 타격감 더 좋게", then "그 전부 1인칭으로
 * 만들지말고 영상처럼 만들어" and "너가 본대로 만드는데 너 저렇게 만들 수 있어? 타격감 좋게? 구도도 좋게?": of the rush only
 * the clip's own shot of their face, the storyboard's ⑤′, from its own side). A flurry of its fists, each its forearm alone
 * (SIZE of its own), shot one after another out of the frame's edges into their face, one every STEP ((2.216.0) about
 * twenty a second, from its top corners by turns: the clip's; before, sixty a second from all round the frame, as
 * Crazy Diamond's from its own eyes, DiamondFlurry).
 * <ul>
 * <li>Each leaves from just past the frame's edge (DEPTH of the way to their face: (2.217.0) before, just inside it,
 * growing out of nothing), growing to its size as it goes (GROW), its arm behind it back out past the frame's edge
 * (StoneBeatdownFx.arms: the clip's blue arm, stitched with its thread).</li>
 * <li>It flies straight onto their face, quicker and quicker (THRUST: fastest as it lands), drives a little further in,
 * holds a moment (a heavy one longer: its hit-stop) and is drawn back out as it thins to a ghost (BACK); (2.217.0) the
 * next leaves only as it is drawn back (GAP): one on their face at a time.</li>
 * <li>It lands on their face on the side it comes from (their brow from above, their jaw from below), now and then on its
 * middle or on their jaw; one in about eight is a heavy one, and the last (BUTTON) is the heaviest and biggest, from the
 * left a little low (the clip's big arm), held on them until the cut.</li>
 * </ul>
 * They snap their head (StoneBeatdown.victim and struck, on this client's cutscene camera only, where they are seen), shake
 * the camera (StoneBeatdown.jolt), flash them white (a heavy one), light the painted backdrop (StoneStage) and burst on
 * them (StoneBeatdownFx). Everything a function of the beatdown's clock and seed and of the camera: every frame the same
 * for the same moment.
 */
final class StoneFlurry {
    private StoneFlurry(){}

    // ───────────────────────────── when ─────────────────────────────

    /**
     * The first lands at FROM ((2.217.0) leaving the frame's edge as the shot cuts in), then one every STEP until TO, the
     * last (BUTTON) just before the shot cuts away. (2.216.0, the user: "주먹 효과도 너무 별로야 타격감도", the clip's: a few big arms
     * crossing the frame, each one felt; before, one every .017 s: a thicket of small ones, none of them felt.)
     */
    static final float FROM=StoneBeatdown.POV_FROM+.03f,TO=StoneBeatdown.POV_TO-.06f,STEP=.048f;
    static final int COUNT=(int)Math.floor((TO-FROM)/STEP+1e-4)+1;
    /**
     * (2.217.0, the user's notes on the clip's B: "양쪽에서 온 주먹이 이마 한가운데에 동시에 붙어 두 뿔처럼 보여", "한 번에
     * 한쪽 주먹이 접촉 지점을 지배하게 해. 반대쪽은 화면 밖으로 빼거나 한 박자 전의 얇은 잔상으로만 남겨") From one fist
     * landing to the next (seconds: even, and no shorter than one's flight and the hold of the one before, so each leaves
     * the frame's edge only once the one before has been held: one on its way in or on them at a time, the one before a
     * faint ghost by the time it lands), and how much later the one after a heavy one comes (its hit-stop held first).
     * The last still lands on TO.
     */
    static final float GAP=.044f,AFTER_HEAVY=.036f;
    /**
     * The last fist (its number): the heaviest, bigger (BUTTON_SIZE of SIZE), thrown a little longer (BUTTON_THRUST: (2.217.0)
     * leaving once the one before has been held), from the left a little low (the clip's big arm), held on them through
     * its hit-stop until the cut (BUTTON_HOLD).
     */
    static final int BUTTON=COUNT-1;
    static final float BUTTON_SIZE=1.3f,BUTTON_THRUST=.04f,BUTTON_HOLD=.07f;
    /**
     * How long a fist takes to fly onto them, how long it holds as it lands (a heavy one longer: its hit-stop), how long it
     * takes to draw back and fade (seconds). (2.217.0, the user's notes: "한쪽 주먹이 닿을 때 반대쪽은 빠지고", "강타에서만
     * 접촉을 1~2프레임 붙잡고", "일반 러시의 모든 타에 정지를 넣으면 흐름이 끊겨") Quicker, one fist on them at a time:
     * thrown in half the time (from just past the frame's edge: the other side out of the frame until its turn), a plain
     * one barely held (under a frame of sixty), a heavy one a frame and a half of thirty (before, thrown .06 and held .03
     * or .085, the next already halfway in from the other side as one landed, the one before still nearly whole: two met
     * on their brow).
     */
    static final float THRUST=.03f,HOLD=.014f,HEAVY_HOLD=.05f,BACK=.045f;
    /** How long after it lands a fist is seen at the most (seconds). */
    static final float SEEN=BUTTON_HOLD+BACK;
    /**
     * How much further in it drives as it lands (of its flight; a heavy one more); (2.217.0) drawn all the way back out to
     * the frame's edge, quickest at first, and thinned evenly to a ghost (GHOST of it) over THIN of the way, as quick as
     * it can without a jump (before, drawn back a third of the way, fading slowly).
     */
    static final float DRIVE=.05f,GHOST=.15f,THIN=.42f;
    /** How much of its flight it takes to grow from half its size (out of the frame: (2.217.0) before, out of nothing at its edge). */
    static final float GROW=.6f;
    /** How big its arm is (of the stand's own): (2.216.0) nearly its own, the clip's big arms (before, .5). */
    static final float SIZE=.85f;
    /**
     * How far in front of the lens it leaves from, of the way to where it lands (a little more or less each): (2.217.0)
     * the lens right in front of their face, of the way and not blocks (before, a third of a block: their face some 0.6
     * away).
     */
    static final double DEPTH=.6;
    /** The first heavy fist (the first two are plain), and how many fists from one heavy one's beat to the next. */
    static final int FIRST_HEAVY=2,BEAT=4;
    /**
     * The longest a fist (its forearm and fist) may look on the frame, of the frame's half-height (the last a little
     * more), and how long its forearm and fist are at the stand's own size (blocks): close to the lens it is drawn no
     * bigger than that.
     */
    static final double MOST=.8,MOST_BUTTON=1.05,ARM=.45;
    /** Its size (of the stand's own) where it is {@code depth} blocks in front of the lens, the frame {@code tan} high a block: {@code size}, no bigger than {@code most} of the frame. */
    static float capped(float size,double depth,double tan,double most){return (float)Math.min(size,most*Math.max(.02,depth)*tan/ARM);}
    /** The same for fist {@code f}. */
    static float capped(Fist f,double depth,double tan){return capped(f.size(),depth,tan,f.k()>=BUTTON?MOST_BUTTON:MOST);}

    static double hash(int k){return Ease.hash(k);}
    /** How long fist {@code p} takes to fly onto them. */
    static float thrust(int p){return p>=BUTTON?BUTTON_THRUST:THRUST;}
    /** How long fist {@code p} holds as it lands (a heavy one longer, the last until the cut). */
    static float hold(Beat b,int p){return p>=BUTTON?BUTTON_HOLD:heavy(b,p)?HEAVY_HOLD:HOLD;}
    /** When fist {@code p} lands (seconds on the beatdown's clock): (2.217.0) GAP after the one before, AFTER_HEAVY more after a heavy one; the last right on TO. */
    static float lands(Beat b,int p){
        if(p>=BUTTON)return TO;
        int heavies=0;for(int q=FIRST_HEAVY;q<p;q++)if(heavy(b,q))heavies++;
        return FROM+GAP*p+AFTER_HEAVY*heavies;
    }
    /**
     * Whether fist {@code p} is a heavy one (the last is): on a beat, one every BEAT fists from FIRST_HEAVY (a fist late
     * now and then), each far enough from the last that their head has come back from it before the next throws it back
     * again; none of the last two before the last (the last its own, not lost in one just before it).
     */
    static boolean heavy(Beat b,int p){
        if(p>=BUTTON)return true;
        if(p<FIRST_HEAVY||p>=BUTTON-2)return false;
        int k=(p-FIRST_HEAVY)/BEAT;
        return p==FIRST_HEAVY+BEAT*k+(int)(2*hash(b.seed()*17+k*104729+5));
    }
    /**
     * The way round the frame fist {@code p} comes from (radians on the screen: 0 from the right, a quarter turn from the
     * top): (2.216.0, the clip's) from the right and the left by turns, (2.217.0, the user's notes: "두 주먹이 이마 가운데서
     * 뿔처럼 만나지 않게") from the side a little above it (before, from above on the slant, its top corners: two arms met
     * on their brow), one in four from the side a little low (a hook: onto their jaw, {@link #spot}); the last from the
     * left, a little low. (Before 2.216.0, round the frame by the golden angle.)
     */
    static double angle(Beat b,int p){
        if(p>=BUTTON)return Math.PI+.25;
        int s=b.seed()*13+p*7;
        boolean right=((p+(b.seed()&1))&1)==0;
        double up=hook(b,p)?-.15+.2*hash(s+12):.12+.45*hash(s+13);
        return right?up:Math.PI-up;
    }
    /** (2.216.0) Whether fist {@code p} is a hook from the side, a little low, onto their jaw (one in four; never the last). */
    static boolean hook(Beat b,int p){return p<BUTTON&&(p+(b.seed()>>1&3))%4==3;}
    /** Which side of the frame fist {@code p} comes from: -1 the left, 1 the right (which of its arms it is). */
    static int side(Beat b,int p){return Math.cos(angle(b,p))>=0?1:-1;}
    /** How many fists have landed by {@code t}. */
    static int landed(Beat b,float t){
        if(t<FROM-.1f)return 0;
        int n=COUNT;
        while(n>0&&lands(b,n-1)>t)n--;
        return n;
    }

    // ───────────────────────────── where ─────────────────────────────

    /**
     * Their face: how high its middle is over their feet (blocks: a player's head is from 1.5 to 2), how far out of their
     * front a fist's knuckles land (the face is a quarter of a block out of their middle), how far across and up or down
     * from its middle the fists land at the most, and how high their jaw is. (2.217.0) No further across than their cheek
     * and eye (before, .19: with the lens closer, on the edge of their head, a fist seen glancing off its side).
     */
    static final double FACE=1.74,OUT=.28,ACROSS=.15,UP_DOWN=.19,JAW=1.55;
    /** Where fist {@code p} lands on their face: how far across (along {@code b.r}, the frame's right: their left), how high over their feet, how far out of their front. */
    static double[] spot(Beat b,int p){
        // the last: the middle of their face, a little low
        if(p>=BUTTON)return new double[]{-.03,FACE-.03,OUT};
        int s=b.seed()*29+p*131;
        // on the side it comes from (their brow from above, their jaw from below, a cheek from the side), one in six
        // near the middle; (2.216.0) a hook on their jaw
        double a=angle(b,p),k=.35+.65*hash(s+1);
        if(hash(s+3)<.17)k=.05+.15*hash(s+4);
        double across=Math.cos(a)*ACROSS*k,up=FACE+Math.sin(a)*UP_DOWN*k;
        if(hook(b,p))up=JAW+.05*hash(s+6);
        return new double[]{across,Math.max(JAW-.02,Math.min(FACE+.2,up)),OUT};
    }
    /** Where fist {@code p} lands on them as they are shown ({@code v}: without its own jolt, facing {@code facing}), in the world. */
    static Vec3d hit(Beat b,Body v,float facing,int p){
        double[] s=spot(b,p);
        return StoneBeatdown.onBody(v,facing,-s[0],s[1],s[2]);
    }
    /** How high on their face fist {@code p} lands: -1 their jaw, 0 its middle, 1 their brow. */
    static float high(Beat b,int p){return (float)Math.max(-1,Math.min(1,(spot(b,p)[1]-FACE)/UP_DOWN));}
    /**
     * Where fist {@code p} leaves from: in front of the lens ({@code eye} looking along {@code z}, {@code x} its right and
     * {@code y} its up, unturned; the frame {@code tan} high and {@code aspect} wide at a block, turned {@code roll}
     * radians on the screen; where it lands {@code far} in front of it), (2.217.0) just past the frame's edge the way round
     * it comes from (on the turned frame: where it is on the screen, turned back by the roll into the unturned view;
     * before, just inside it).
     */
    static Vec3d from(Beat b,int p,Vec3d eye,Vec3d x,Vec3d y,Vec3d z,double tan,double aspect,double roll,double far){
        int s=b.seed()*53+p*17;double a=angle(b,p),r=p>=BUTTON?1.06:1.03+.17*hash(s);
        double d=DEPTH*far*(.85+.3*hash(s+4));
        // on the screen (blocks across and up at its depth), then turned back by the roll
        double sx=Math.cos(a)*r*tan*aspect*d,sy=Math.sin(a)*r*tan*d,c=Math.cos(roll),n=Math.sin(roll);
        return eye.add(z.multiply(d)).add(x.multiply(sx*c+sy*n)).add(y.multiply(sy*c-sx*n));
    }
    /** Where {@code p} is on the frame (-1 to 1 across and up: past 1 off it), seen from {@code eye} as {@link #from} has it; NaN behind the lens. */
    static double[] onFrame(Vec3d p,Vec3d eye,Vec3d x,Vec3d y,Vec3d z,double tan,double aspect,double roll){
        Vec3d o=p.subtract(eye);double d=o.dotProduct(z);
        if(d<=1e-6)return new double[]{Double.NaN,Double.NaN};
        double vx=o.dotProduct(x),vy=o.dotProduct(y),c=Math.cos(roll),n=Math.sin(roll);
        return new double[]{(vx*c-vy*n)/(d*tan*aspect),(vx*n+vy*c)/(d*tan)};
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
        float u=Math.min(1,(t-at-hold)/BACK);
        return (1-u)*(1-u);
    }
    /** How solid fist {@code p} is at {@code t}: (2.217.0) thinned to a ghost as it is drawn out, then gone. */
    static float shows(Beat b,int p,float t){
        float at=lands(b,p),hold=hold(b,p),u=(t-at-hold)/BACK;
        if(u<=0)return 1;
        return (1-(1-GHOST)*Math.min(1,u/THIN))*(1-Ease.smooth(u,.5f,1));
    }
    /** How big fist {@code p} is at {@code t} (of SIZE): (2.217.0) from half its size out past the frame's edge as it leaves. */
    static float grown(Beat b,int p,float t){
        float th=thrust(p),at=lands(b,p),u=(t-(at-th))/th;
        float g=.5f+.5f*Ease.smooth(u/GROW,0,1);
        return p>=BUTTON?g*BUTTON_SIZE:g;
    }
    /** A fist this frame: where it left from, where it lands, which side, which, how far along (reach), how big (of the stand's own), how solid, heavy. */
    record Fist(Vec3d from,Vec3d to,int side,int k,float in,float size,float alpha,boolean heavy){
        /** Where it is now. */
        Vec3d at(){return from.add(to.subtract(from).multiply(in));}
        /** Where it was when it was {@code in} of its flight along (an afterimage of it). */
        Vec3d at(float in){return from.add(to.subtract(from).multiply(in));}
    }
    /**
     * Every fist seen at {@code t} on a camera at {@code eye} looking at {@code look}, its lens {@code fov} high, the frame
     * {@code aspect} wide and turned {@code roll} radians; the one struck shown at {@code v} facing {@code facing}.
     */
    static List<Fist> fists(Beat b,float t,Body v,float facing,Vec3d eye,Vec3d look,double fov,double aspect,double roll){
        var out=new ArrayList<Fist>();
        if(!StoneBeatdown.pov(b,t))return out;
        Vec3d z=look.subtract(eye);if(z.lengthSquared()<1e-8)return out;z=z.normalize();
        Vec3d x=z.crossProduct(new Vec3d(0,1,0));if(x.lengthSquared()<1e-8)return out;x=x.normalize();
        Vec3d y=x.crossProduct(z);
        double tan=Math.tan(Math.toRadians(fov)/2);
        int m=landed(b,t+BUTTON_THRUST+.01f);
        for(int p=Math.max(0,m-18);p<m;p++){
            float in=reach(b,p,t);if(Float.isNaN(in))continue;
            Vec3d to=hit(b,v,facing,p);
            out.add(new Fist(from(b,p,eye,x,y,z,tan,aspect,roll,Math.max(.2,to.subtract(eye).dotProduct(z))),to,side(b,p),p,in,SIZE*grown(b,p,t),shows(b,p,t),heavy(b,p)));
        }
        return out;
    }
    /**
     * The fists as this client's camera sees them now (its eye, the way it looks, its lens and its tilt, the window's
     * shape), onto them as they are drawn, snapped by the fists: (2.217.0) each stays on their face as it throws their
     * head (before, onto them as they were held: a heavy one's fist was left in the air as their head was thrown from it).
     */
    static List<Fist> seen(Beat b,float t,float delta){
        var mc=net.minecraft.client.MinecraftClient.getInstance();var cam=mc.gameRenderer.getCamera();
        Vec3d eye=cam.getPos();var f=cam.getHorizontalPlane();
        var window=mc.getWindow();double aspect=window.getFramebufferWidth()/(double)Math.max(1,window.getFramebufferHeight());
        return fists(b,t,StoneBeatdown.victim(b,t,true),StoneBeatdown.facing(b,t),eye,eye.add(f.x(),f.y(),f.z()),StoneBeatdown.lens(b,delta),aspect,Math.toRadians(StoneBeatdown.tilt(b,t)));
    }

    // ───────────────────────────── the blows, for the jolts and the bursts ─────────────────────────────

    /** A fist landed: when, which, how high on their face (-1 the jaw to 1 the brow), which side it comes from (+1 toward {@code b.r}), heavy. */
    record Blow(float at,int k,float high,int side,boolean heavy){}
    /** The last {@code n} fists landed by {@code t} (latest first). */
    static List<Blow> blows(Beat b,float t,int n){
        var out=new ArrayList<Blow>(n);
        for(int p=landed(b,t)-1;p>=0&&out.size()<n;p--)out.add(new Blow(lands(b,p),p,high(b,p),side(b,p),heavy(b,p)));
        return out;
    }
    /** How long before a fist lands its kick comes in (FxLib.kick: from just before it lands), and how long after it lands it is felt at the most (seconds: its kick and its snap long gone by then). */
    static final float LEAD=.011f,FELT=.8f;
    /**
     * The fists felt at {@code t} (latest first): landed, or about to (a kick comes in from just before its fist lands),
     * and not long gone; every one whose kick or snap is not yet nothing, so that none comes in nor drops out with a jump.
     */
    static List<Blow> felt(Beat b,float t){
        var out=new ArrayList<Blow>();
        for(int p=landed(b,t+LEAD)-1;p>=0;p--){
            float at=lands(b,p);if(at<t-FELT)break;
            out.add(new Blow(at,p,high(b,p),side(b,p),heavy(b,p)));
        }
        return out;
    }
    /**
     * A fist's snap on them at {@code t}, landing at {@code at}: in over a frame or two as it lands (as FxLib.kick), held
     * {@code hold} (its hit-stop), then back past where they were and settled ((1-cu)e^-u, u its time over {@code tau},
     * c such that it is nothing in all), so that a flurry of them jerks them about without bending them ever further one
     * way: a heavy one, held, rebounds the more.
     */
    static float snap(float t,float at,float tau,float hold){
        if(t<at-.01f)return 0;
        float peak=at+.015f;
        if(t<peak)return Ease.smooth(t,at-.01f,peak);
        if(t<peak+hold)return 1;
        // (its rise, half its width, and its hold, given back)
        float u=(t-peak-hold)/tau,c=1+(.0125f+hold)/tau;
        return (1-c*u)*(float)Math.exp(-u);
    }
}
