package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.combat.MotionPose.*;

/**
 * Crazy Diamond's R as the floor is restored and the piece of it drags whom it struck home (2.171.1, user request:
 * "너무 슴슴한데 원작은 복원할때 노란색 이펙트가 둘러지거든 바위에 노란색 이펙트 둘러줘 원작처럼 그리고 뭔가 끌려오는게 슴슴해 너무"),
 * on the clock of the one struck: seconds since their blow as heard here, (2.172.0) shifted to its call (R in the
 * restoration mode: DiamondPunch.Flung.rt, so the light comes at {@link #CALL} on it, the floor mended {@link #PULL_AFTER}
 * on it, as 2.171.1's at the soonest), the pull {@link #PULL} long along CrazyDiamondRules.pullAt. This is how it is
 * drawn, every part a function of that clock (smooth at any frame rate):
 * <ul>
 * <li>From {@link #CALL}: the restoring light comes, yellow, wrapped round the piece in them (and the broken floor and
 * its chips): all there as the pull begins ({@link #light}); the piece trembles in them ({@link #tremble}).</li>
 * <li>At {@link #TUGS}: it tugs at them twice, the body jerked a little toward home each time ({@link #tug}).</li>
 * <li>At the pull: they are yanked by the piece in their belly, thrown at once into being dragged ({@link #yanked}):
 * turned to face home ({@link #facing}), the belly first, the head thrown back, the arms and legs flung out behind,
 * flailing ({@link #dragged}), the body tipped on toward home with the feet trailing ({@link #lean}).</li>
 * <li>Home: set down dead; what trailed swings on through (the whiplash, {@link #whip}) as the knees give (the
 * crouch, {@link #crouch}), and they are themselves again by {@link #SETTLE} after.</li>
 * </ul>
 */
public final class DiamondRestore {
    private DiamondRestore(){}
    /** The server's: the floor mended (the pull begun) this long after the blow, the pull this long; home then (seconds). */
    public static final float PULL_AFTER=CrazyDiamondRules.PULL_AFTER/20f,PULL=CrazyDiamondRules.PULL_TICKS/20f,HOME=PULL_AFTER+PULL;
    /** When the restoring light begins to come (seconds after the blow): all there as the pull begins. */
    public static final float CALL=.5f;
    /** The piece's two tugs before the pull (seconds after the blow), and how long each takes to die away. */
    static final float[] TUGS={.64f,.73f};
    static final float TUG_TAU=.05f;
    /** How long the yank takes to throw them into being dragged, and to turn them to face home (seconds: fast, but no joint turns more than 30 degrees a frame at 60 fps). */
    static final float SNAP_IN=.09f,TURN=.14f;
    /** How quickly the whiplash comes in as they are set down (seconds). */
    static final float WHIP_IN=.05f;
    /** Home: how long being dragged takes to let go of them; the whiplash's dying away and its swing; the crouch's dying away (seconds). */
    static final float LET=.1f,WHIP_TAU=.14f,WHIP_PERIOD=.45f,CROUCH_TAU=.2f;
    /** By this long after home they are themselves again (seconds). */
    public static final float SETTLE=.7f;
    /** How far the body tips toward home (degrees, about its feet): at each tug, while dragged, swung on as it is set down. */
    static final float TUG_LEAN=-7,DRAG_LEAN=-12,WHIP_LEAN=-26;

    /** A bump: in over a frame or two at {@code at}, dying away over {@code tau}. */
    static float bump(float t,float at,float tau){return t<at-.015f?0:Ease.smooth(t,at-.015f,at+.01f)*(float)Math.exp(-Math.max(0,t-at-.01f)/tau);}

    // ───────────────────────────── the light ─────────────────────────────

    /**
     * How strongly the restoring light wraps the piece in them {@code t} seconds after the blow (0 to 1): coming from
     * {@link #CALL}, all there as the pull begins and while it drags them, going out as the piece goes back into its
     * floor; a flash over it as it yanks them ({@link #snapFlash}).
     */
    public static float light(float t){
        if(t<CALL)return 0;
        return Ease.smooth(t,CALL,PULL_AFTER-.04f)*(1-Ease.smooth(t,HOME,HOME+.14f));
    }
    /** The flash of the yank (0 to 1, as the pull begins). */
    public static float snapFlash(float t){return bump(t,PULL_AFTER,.09f);}
    /** The flash as the piece goes back into its floor (0 to 1, home). */
    public static float homeFlash(float t){return bump(t,HOME,.13f);}
    /**
     * How strongly the floor it came from glows with the restoring light (0 to 1): coming with the piece's, full as it
     * comes home, then going out as the floor is whole again.
     */
    public static float floorLight(float t){
        if(t<CALL)return 0;
        return Math.min(1,.55f*Ease.smooth(t,CALL,PULL_AFTER)+.45f*Ease.smooth(t,PULL_AFTER,HOME))*(1-Ease.smooth(t,HOME+.05f,HOME+.6f));
    }
    /** How hard the piece trembles in them (0 to 1): more and more as it is called, none once it pulls (it leads them then). */
    public static float tremble(float t){return Ease.smooth(t,CALL,PULL_AFTER-.02f)*(1-Ease.smooth(t,PULL_AFTER-.02f,PULL_AFTER+.06f));}

    // ───────────────────────────── the body ─────────────────────────────

    /** The piece's tugs before the pull (0 to about 1). */
    public static float tug(float t){
        float s=0;for(float at:TUGS)s+=bump(t,at,TUG_TAU);
        return s;
    }
    /** How far they are thrown into being dragged (0 to 1): at once as the pull begins, let go as they are home. */
    public static float yanked(float t){return Ease.smooth(t,PULL_AFTER,PULL_AFTER+SNAP_IN)*(1-Ease.smooth(t,HOME,HOME+LET));}
    /** How far they are turned to face home (0 to 1): as the pull begins, back to their own way after they are home. */
    public static float facing(float t){return Ease.smooth(t,PULL_AFTER-.01f,PULL_AFTER+TURN)*(1-Ease.smooth(t,HOME+.12f,HOME+.5f));}
    /**
     * The whiplash as they are set down home (-1 to 1, 0 before): what trailed swings on through toward home and back,
     * dying away; nothing of it the moment they arrive, so it comes in without a jump.
     */
    public static float whip(float t){
        float a=t-HOME;if(a<=0)return 0;
        return (float)((1-Math.exp(-a/WHIP_IN))*Math.exp(-a/WHIP_TAU)*Math.cos(2*Math.PI*a/WHIP_PERIOD))*settled(t);
    }
    /** How far the knees give as they are set down home (0 to 1). */
    public static float crouch(float t){return Ease.smooth(t,HOME-.005f,HOME+.065f)*(float)Math.exp(-Math.max(0,t-HOME-.065f)/CROUCH_TAU)*settled(t);}
    /** What is left of their landing's swing and crouch (1, to nothing by {@link #SETTLE} after home: none of it is cut off). */
    static float settled(float t){return 1-Ease.smooth(t,HOME+.45f,HOME+SETTLE);}
    /** How far the body tips toward home about its feet (degrees, negative toward home): a little at each tug, on toward it while dragged (the feet trailing), swung on through as it is set down. */
    public static float lean(float t){return TUG_LEAN*tug(t)+DRAG_LEAN*yanked(t)+WHIP_LEAN*whip(t);}

    /**
     * The body being dragged (as it faces home, the pull straight ahead): the belly first, the torso and the head thrown
     * back, the arms flung out and back behind, the legs trailing with the knees bent, all flailing a little.
     * {@code time} is the body's own clock (seconds) the flailing runs on.
     */
    public static MotionPose dragged(float time){
        float f1=(float)Math.sin(time*31),f2=(float)Math.sin(time*23+1.3f),f3=(float)Math.sin(time*37+2.1f);
        MotionPose p=new MotionPose();
        p.rot(HEAD,-30+4*f2,6*f1,4*f3);
        p.rot(BODY,-13+2*f1,3*f3,2*f2);
        p.rot(RIGHT_ARM,64+9*f1,14+4*f2,32+6*f3).rot(LEFT_ARM,56+9*f3,-14-4*f1,-36-6*f2);
        p.elbow[0]=-22+6*f2;p.elbow[1]=-30+6*f1;
        p.rot(RIGHT_LEG,36+4*f2,4,6).rot(LEFT_LEG,20+4*f3,-4,-6);
        p.knee[0]=40+6*f1;p.knee[1]=62+6*f3;
        p.lean=-1.5f;
        return p;
    }
    /**
     * {@code base} (the body's own pose) as the piece has them {@code t} seconds after their blow, {@code on} of it (1;
     * less once it fell out of them before it pulled): jerked at its tugs, thrown into being dragged, swung through and
     * crouched as they are set down home. {@code time} is the body's own clock (seconds). The same pose when nothing of it
     * is on them.
     */
    public static MotionPose limbs(MotionPose base,float t,float on,float time){
        if(on<=0||t<TUGS[0]-.05f||t>HOME+SETTLE)return base;
        float g=tug(t)*on,y=yanked(t)*on,w=whip(t)*on,c=crouch(t)*on;
        if(g<.001f&&y<.001f&&Math.abs(w)<.001f&&c<.001f)return base;
        MotionPose p=y>0?MotionPose.blend(base,dragged(time),y):base.copy();
        // a tug: the belly jerked on toward home, the head and the arms left behind
        p.joint[BODY][0]-=7*g;p.joint[HEAD][0]-=9*g;
        p.joint[RIGHT_ARM][0]+=12*g;p.joint[LEFT_ARM][0]+=12*g;
        // set down: what trailed swings on through toward home (the torso bowed, the head down, the arms forward)
        p.joint[BODY][0]+=30*w;p.joint[HEAD][0]+=26*w;
        p.joint[RIGHT_ARM][0]-=65*w;p.joint[LEFT_ARM][0]-=65*w;
        p.elbow[0]-=20*Math.abs(w);p.elbow[1]-=20*Math.abs(w);
        p.joint[RIGHT_LEG][0]-=18*w;p.joint[LEFT_LEG][0]-=18*w;
        // and the knees give
        MotionClips.land(p,c);
        return p;
    }

    // ───────────────────────────── the floor's chips ─────────────────────────────

    /** How many chips of the floor the blow throws up round where it struck them; how big, how fast out and up (blocks; FxLib.chunks' of 2.171.0). */
    public static final int CHIPS=9;
    static final double CHIP=.15,CHIP_OUT=2.1,CHIP_UP=5.2;
    /** Chips no piece calls back shrink away from this long after the blow at the soonest, over this long (seconds). */
    static final float CHIP_SHRINK=.55f,CHIP_FADE=.3f;
    /** Their spin stops as they come to rest this long after the blow (seconds: they are down by then, and it is still before they are called upright). */
    static final float CHIP_REST=.54f;
    /** Called: how high they rise off the floor (blocks), from when (seconds after the blow, to the pull). */
    static final double CHIP_LIFT=.3;static final float CHIP_RISE=CALL+.06f;
    /** Back into the floor: from the pull on, one after another within this long (seconds), each taking this long and up to this much longer. */
    static final float CHIP_STAGGER=.07f,CHIP_BACK=.2f,CHIP_BACK_MORE=.06f;
    /** How high they arc on their way back (of how far they go, at most CHIP_ARC_MOST blocks). */
    static final double CHIP_ARC=.35,CHIP_ARC_MOST=.6;

    /** A chip of the floor this frame: where it is, how big (blocks), turned how (degrees, as FxSolids.chunk turns), and how strongly the restoring light wraps it (0 to 1). */
    public record Chip(Vec3d at,double size,float yaw,float pitch,float roll,float glow){}
    /** When chip {@code k} begins back into the floor (seconds after the blow). */
    static float chipBack(int k,int seed){return PULL_AFTER+.01f+CHIP_STAGGER*(float)Ease.hash(k*37+seed);}
    /** How long chip {@code k} takes back (seconds). */
    static float chipTake(int k,int seed){return CHIP_BACK+CHIP_BACK_MORE*(float)Ease.hash(k*41+seed);}
    /** When chip {@code k} is down in the floor again (seconds after the blow): all of them before the piece brings whom it struck home. */
    public static float chipHome(int k,int seed){return chipBack(k,seed)+chipTake(k,seed);}
    /** Where chip {@code k} goes back down into the floor: in the gash its blow tore in it (along {@code go} round {@code home}, a little under the floor's top {@code floorY}). */
    public static Vec3d chipTarget(Vec3d home,double floorY,Vec3d go,int k,int seed){
        double a=(Ease.hash(k*29+seed)-.5)*1.3,b=(Ease.hash(k*31+seed)-.5)*.6;
        return new Vec3d(home.x+go.x*a-go.z*b,floorY-.08,home.z+go.z*a+go.x*b);
    }
    /**
     * Chip {@code k} of the floor's (seed {@code seed}) {@code t} seconds after the blow (null: none now): thrown up out of
     * the floor at {@code home} (its top at {@code floorY}) round it, spinning, bouncing and settling, as FxLib.chunks
     * threw them (2.171.0), and (2.172.0) resting there while the piece waits in whom it struck. Called back
     * ({@code calledAt}: when the restoring light came for it, seconds after the blow; NaN: not called), on the call's own
     * clock (2.171.1's, the light coming at {@link #CALL}): the restoring light wraps it, it rises off the floor trembling
     * and turns upright; with the pull it flies back into the gash ({@link #chipTarget}), faster and faster, down into the
     * floor, one after another, all of them before the piece brings whom it struck home. Fallen out ({@code dropped}: when
     * the piece fell out of whom it struck before it pulled, seconds after the blow; NaN: it did not): they shrink away
     * (stopped where they were, sinking back, if they were called by then).
     */
    public static Chip chip(Vec3d home,double floorY,Vec3d go,int k,int seed,float t,float calledAt,float dropped){
        double late=.012*Ease.hash(k*3+seed);
        float age=(float)(t-late);if(age<0)return null;
        boolean kept=Float.isNaN(dropped),called=!Float.isNaN(calledAt);
        // the call's own clock (2.171.1's: the light coming at CALL), stopped where it was as the piece fell out; far
        // before anything of it while it is not called
        float c=called?(kept?t:Math.min(t,dropped))-calledAt+CALL:-1e6f,w=kept?1:1-Ease.smooth(t,dropped,dropped+.12f);
        float back=chipBack(k,seed),take=chipTake(k,seed),u=Ease.unit(c,back,back+take);
        if(kept&&u>=1)return null;
        double size=CHIP*(.75+.6*Ease.hash(k*19+seed));
        if(!kept){float from=Math.max(CHIP_SHRINK,dropped);size*=1-Ease.smooth(t,from,from+CHIP_FADE);if(size<=.004)return null;}
        // thrown out of the floor
        double az=Ease.hash(k*7+seed)*Math.PI*2,r=.25+.5*Ease.hash(k*5+seed),speed=CHIP_OUT*(.5+.5*Ease.hash(k*11+seed));
        Vec3d v=new Vec3d(Math.cos(az)*speed,CHIP_UP*(.7+.5*Ease.hash(k*13+seed)),Math.sin(az)*speed);
        Vec3d start=new Vec3d(home.x+Math.cos(az)*r,floorY+.12,home.z+Math.sin(az)*r);
        // risen off the floor as it is called (held as it was once it begins back; down again if the call is gone)
        double lift=CHIP_LIFT*Ease.smooth(Math.min(c,back),CHIP_RISE,PULL_AFTER)*w;
        Vec3d at;
        if(u<=0){
            at=dev.sangwoo.celestialfall.client.vfx.FxSolids.flight(start,v,floorY+size*.5,age).add(0,lift,0);
        }else{
            // back: from where it was as it began (on the blow's clock: when the call's clock reached its back), faster
            // and faster, arcing, down into the gash
            float began=back-CALL+calledAt;
            Vec3d from=dev.sangwoo.celestialfall.client.vfx.FxSolids.flight(start,v,floorY+CHIP*(.75+.6*Ease.hash(k*19+seed))*.5,(float)(began-late)).add(0,lift,0);
            Vec3d to=chipTarget(home,floorY,go,k,seed);
            double e=Math.pow(u,2.2),arc=Math.min(CHIP_ARC_MOST,CHIP_ARC*from.distanceTo(to));
            at=from.lerp(to,e).add(0,arc*Math.sin(Math.PI*e),0);
            size*=1-.5*Ease.smooth(u,.5f,1);
        }
        // trembling as it is called
        float tr=tremble(c)*w*(1-u);
        if(tr>.001f)at=at.add(.025*tr*Math.sin(t*53+k*1.7),.02*tr*Math.sin(t*47+k*2.9),.025*tr*Math.sin(t*59+k*.7));
        // spinning as it flies out, still once down; turned upright again as it is called (the nearest whole turns)
        float spin=(float)((300+500*Ease.hash(k*23+seed))*.5*(1-Math.exp(-Math.min(age,CHIP_REST)/.5)));
        float yaw=spin+k*41,pitch=spin*.8f+k*13,roll=spin*.5f;
        float q=Ease.smooth(c,CHIP_RISE,back+take*.7f);
        if(q>0){yaw-=(yaw-Math.round(yaw/90f)*90)*q;pitch-=(pitch-Math.round(pitch/360f)*360)*q;roll-=(roll-Math.round(roll/360f)*360)*q;}
        float glow=Ease.smooth(c,CALL,CALL+.25f)*w;
        return new Chip(at,size,yaw,pitch,roll,glow);
    }
}
