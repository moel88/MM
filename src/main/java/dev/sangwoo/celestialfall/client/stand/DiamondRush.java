package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.util.math.MathHelper;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;

/**
 * Crazy Diamond's rush as it is drawn (2.170.0, user request: "E스킬 러쉬부터 만들어줘", with the recording of its
 * "도라라라…"; asked and answered: "스타플래티나 보다는 조금 약하게 골익보다는 세게"). The rush itself is heard by StandRush
 * (the server's one rush runs Star Platinum's, Gold Experience's and this one: its clock, its blows, where it faces and
 * how far in front of its user it stands); here is what Crazy Diamond does through it, the way Gold Experience does through
 * its own ({@link GoldRush}), between the other two in speed: it comes round to the front of its user and, from its guard,
 * drives its fists out left and right in turn, each at the middle, high or low (the generator's rush stances), a fist
 * every HALF seconds, each snapping out quicker and quicker and stopping dead as it lands (2.170.1, DiamondRushHits: held
 * there a moment, every few fists a heavier one) while the other is torn back; its arms a little
 * bigger through it and bigger still as each stretches out; afterimages of its arms alone, pink and see-through, fly with
 * it a little out of step and to every side. Let go, its fists go back to the guard and it goes back to its place at its
 * user's shoulder. Everything is a function of the rush's clock.
 */
public final class DiamondRush {
    /** A fist every HALF seconds: between Star Platinum's (.08) and Gold Experience's (.088), as its blows are. */
    public static final float HALF=.084f;
    /** Seconds: it comes round to the front; once the rush ends its fists go back to the guard, it stays a moment and goes back (Star Platinum's). */
    static final float RISE=StandRush.RISE,SETTLE=StandRush.SETTLE,LINGER=StandRush.LINGER,RETURN=StandRush.RETURN;
    /** How much higher than at its user's shoulder it floats in front (blocks): lower, so that its fists land on a body's face, chest and belly (as Gold Experience's). */
    static final float RAISE=-.15f;
    /** How big its arms are through the rush, and how much bigger still an arm grows as it stretches out to its fist. */
    static final float ARMS=1.15f,STRETCH=.12f;
    /** Seconds its stances take to take over from the pose it had beside its user. */
    static final float TAKE=.1f;
    /** The stances it throws a fist in, by side and by height (the middle twice as often as high or low). */
    static final int[] LEFT={RUSH_L,RUSH_L_HI,RUSH_L_LO},RIGHT={RUSH_R,RUSH_R_HI,RUSH_R_LO};
    /** The afterimages of its flying arms (Star Platinum's ten: how far behind, where beside the body, how turned, how strong). */
    static final float[][] PHANTOMS=StandRush.PHANTOMS;
    /** The afterimages' colour: the pink of its body, pale (they are drawn lit by themselves over its dark steel). */
    static final float RED=1f,GREEN=.7f,BLUE=.9f;
    private static float[][][] fistsAt,shouldersAt;
    private DiamondRush(){}

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    /** The stance of the rush's {@code k}-th fist (from 0): left and right in turn, each at the middle, high or low as its seed picks. */
    static int fist(int k,int seed){
        int[] side=(k&1)==0?LEFT:RIGHT;double h=Ease.hash(seed*7919+k*104729);
        return side[h<.5?0:h<.75?1:2];
    }
    /**
     * Adds the barrage's stances {@code t} seconds into it into {@code w} ({@code share} of them): from the guard the
     * first fist goes out, then each next fist goes out as the one before comes back, eased to a dead stop at each end.
     */
    public static void barrage(float t,int seed,float[] w,float share){barrage(t,seed,w,share,k->fist(k,seed));}
    /** The barrage with each fist's stance picked by {@code stance} (2.177.0: the beatdown's, its third shot's fists at the face). */
    static void barrage(float t,int seed,float[] w,float share,java.util.function.IntUnaryOperator stance){
        if(t<=0){w[GUARD]+=share;return;}
        // (2.170.1) each fist snaps out, quicker and quicker, and stops dead as it lands, held there the rest of its time
        // (DiamondRushHits.out: in 2.170.0 it eased to a stop at full stretch and went straight on into the next)
        float u=t/HALF;int k=(int)Math.floor(u);float s=DiamondRushHits.out(u-k,DiamondRushHits.impact(k,seed));
        int from=k==0?GUARD:stance.applyAsInt(k-1),to=stance.applyAsInt(k);
        w[from]+=share*(1-s);w[to]+=share*s;
    }
    /** How big its arms are {@code t} seconds into rush {@code r} before either stretches out. */
    static float armSize(StandRush.Rush r,float t){return 1+(ARMS-1)*smooth(t/RISE)*(1-smooth((t-r.ends())/(SETTLE+LINGER)));}
    /** How far out arm {@code side} (the stances that throw its fist) is in these stances (0 to 1). */
    static float out(float[] w,int[] side){float s=0;for(int i:side)s+=w[i];return s;}
    /** Whether rush {@code r} shows {@code t} seconds into it (never, if it was let go before it began). */
    static boolean shows(StandRush.Rush r,float t){float end=r.ends();return t>=0&&end>0&&t<=end+LINGER+RETURN;}
    /** How far round to the front of its user it is {@code t} seconds in (0 at their shoulder, 1 in front). */
    static float engage(StandRush.Rush r,float t){return StandPunch.burst(t/RISE)*(1-smooth((t-r.ends()-LINGER)/RETURN));}
    /** How much the barrage is on (0 to 1): in once it has come round, out as it ends. */
    static float on(StandRush.Rush r,float t){return Ease.smooth(t,RISE*.6f,RISE)*(1-Ease.smooth(t,r.ends(),r.ends()+.08f));}

    /**
     * Rush {@code r} this frame on a look that already holds the stand's pose beside its user: the rush's stances take
     * over from it (and give way to it again as it goes back), its arms grow, and {@code shape} says where it stands.
     * Returns whether the rush shows.
     */
    static boolean pose(StandRush.Rush r,float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch){
        float t=r.age(delta);if(!shows(r,t))return false;
        float end=r.ends();
        java.util.Arrays.fill(scratch,0);
        if(t<=end)barrage(t,r.seed(),scratch,1);
        else{float k=smooth((t-end)/SETTLE);barrage(end,r.seed(),scratch,1-k);scratch[GUARD]+=k;}
        float in=smooth(t/TAKE)*(1-smooth((t-end-LINGER)/RETURN));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        float size=armSize(r,t);
        // (2.170.1) and each arm drives in a little further as its fist lands (DiamondRushHits.drive)
        look.armL=size*(1+STRETCH*out(scratch,LEFT)+DiamondRushHits.drive(0,t,r.seed(),end));
        look.armR=size*(1+STRETCH*out(scratch,RIGHT)+DiamondRushHits.drive(1,t,r.seed(),end));
        shape.engage=engage(r,t);
        shape.yaw=r.yaw(delta);
        shape.ahead=r.prevPlace+(r.place-r.prevPlace)*MathHelper.clamp(delta,0,1);
        shape.raise=RAISE;shape.side=0;shape.inward=0;
        return true;
    }
    /**
     * Afterimage {@code i} of its flying arms this frame: its stances and its arms' sizes into {@code into}, and how
     * strongly it shows (0 when it does not). It throws its own fists a little behind the body's.
     */
    static float phantom(StandRush.Rush r,int i,float delta,CrazyDiamondLook into){
        if(i>=PHANTOMS.length)return 0;
        float t=r.age(delta),show=phantomAlpha(r,i,t);if(show<=0)return 0;
        var w=into.weights;java.util.Arrays.fill(w,0);
        barrage(t-PHANTOMS[i][0],phantomSeed(r,i),w,1);
        float size=armSize(r,t),left=out(w,LEFT),right=out(w,RIGHT);
        into.armL=size*(1+STRETCH*left);into.armR=size*(1+STRETCH*right);
        into.showL=smooth(left);into.showR=smooth(right);
        return show;
    }
    /** How strongly afterimage {@code i} shows (Gold Experience's: a little fainter than Star Platinum's). */
    static float phantomAlpha(StandRush.Rush r,int i,float t){return smooth((t-RISE)/.08f)*(1-smooth((t-r.ends())/.08f))*PHANTOMS[i][4]*.8f;}
    static int phantomSeed(StandRush.Rush r,int i){return r.seed()+101*(i+1);}
    static float phantomLag(int i){return PHANTOMS[i][0];}
    /** Afterimage {@code i}'s place: beside the body where it stands (to its right and up, blocks) and turned a little. */
    static StandPresence.Body phantomBody(StandPresence.Body body,int i){
        double r=Math.toRadians(body.yaw()),fx=-Math.sin(r),fz=Math.cos(r),right=PHANTOMS[i][1];
        return new StandPresence.Body(body.at().add(-fz*right,PHANTOMS[i][2],fx*right),body.yaw()+PHANTOMS[i][3],body.scale());
    }

    /** Where its fists' knuckles are in each stance (blocks ahead, to its right and up from its feet, at its size 1; [stance][side]). */
    static float[][][] fists(){if(fistsAt==null)fistsAt=points("");return fistsAt;}
    /** Where its shoulders' joints are in each stance (the same way). */
    static float[][][] shoulders(){if(shouldersAt==null)shouldersAt=points("_shoulder");return shouldersAt;}
    /**
     * Where fist {@code side} (0 left, 1 right) is in stance {@code stance} with its arm drawn {@code size} times its size,
     * out from its shoulder that much further (blocks ahead, to its right and up from its feet, at its size 1).
     */
    static float[] grown(int stance,int side,float size){
        float[] f=fists()[stance][side],s=shoulders()[stance][side];
        return new float[]{s[0]+(f[0]-s[0])*size,s[1]+(f[1]-s[1])*size,s[2]+(f[2]-s[2])*size};
    }
    /** How far ahead of the stand's feet its fists reach at full stretch through the rush (blocks, at its size 1). */
    static float fistReach(){return grown(RUSH_L,0,ARMS*(1+STRETCH))[0];}
    /** The knuckles or (with {@code "_shoulder"}) the shoulders' joints, from the file its generator writes with its stances. */
    private static float[][][] points(String what){
        var names=CrazyDiamondStance.NAMES;float[][][] out=new float[names.size()][2][3];float unit=CrazyDiamondRenderer.SCALE/16f;
        try(var in=DiamondRush.class.getResourceAsStream("/assets/celestialfall/stands/crazy_diamond_fists.json")){
            var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"fists"),StandardCharsets.UTF_8)).getAsJsonObject();
            for(int s=0;s<names.size();s++){
                var stance=root.getAsJsonObject(names.get(s));if(stance==null)continue;
                for(int side=0;side<2;side++){
                    var p=stance.getAsJsonArray((side==0?"left":"right")+what);if(p==null)continue;
                    // model units (front -z, its right -x, up +y) to blocks ahead, to its right and up
                    out[s][side][0]=-p.get(2).getAsFloat()*unit;out[s][side][1]=-p.get(0).getAsFloat()*unit;out[s][side][2]=p.get(1).getAsFloat()*unit;
                }
            }
        }catch(Exception e){
            CelestialFall.LOGGER.error("Crazy Diamond's fists could not be read",e);
        }
        return out;
    }
}
