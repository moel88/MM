package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.CrazyDiamondBreak;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.BREAK;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.CATCH;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.COCKED;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.COCKED_UNTIL;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.DOWN_UNTIL;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.LOADED;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.RESTORE;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.SLAM;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;

/**
 * The light and the broken ground of Crazy Diamond's H, break and restore (2.182.0; CrazyDiamondRules has the user's
 * words), drawn with the textured effects (a new character's skills are: "새 방식") in the pink of its body and the
 * restoring light's yellow. Not over the whole screen. Every piece is a function of its smash's clock
 * ({@link DiamondBreak.Smash}), so it plays the same on every client and at any frame rate; the world's blocks never
 * change (FxSolids: only a picture).
 * <ul>
 * <li>Raised: light gathering in both its fists.</li>
 * <li>Hammered down: a smear after each fist and air past its arms.</li>
 * <li>The ground breaks round its fists: a pink burst where they land; a crest running out through the ground to its
 * reach ({@link CrazyDiamondRules#BREAK_RADIUS}) heaving the blocks it passes and leaving them broken, tipped and a
 * little raised (none under its user's feet); cracks torn out from where the fists landed, glowing pink and cooling;
 * pieces of the ground torn out as the crest reaches them and thrown up spinning; a ring and a ring of speed lines on
 * the ground with the crest, dust thrown out along it, sparks out of the middle, a burst under each one it threw up (a
 * guard's blue on one a guard took).</li>
 * <li>(the restoring light, yellow: {@link DiamondBreak#CATCH}) The pieces are caught where they fly, held in the air
 * trembling with a glowing rim round each (FxSolids.rim) and a glint on it; the cracks turn yellow; the light gathers
 * in its right fist as it winds up, and the pieces rise a little as it does.</li>
 * <li>Mended ({@link DiamondBreak#RESTORE}): every piece flies back down into its place faster and faster, set straight
 * as it goes, a streak of the light after it; the broken blocks set back; home ({@link DiamondBreak#SLAM}) a flash, rings
 * of the light out along the ground, a column of it, the cracks white-hot and closing, glints rising all over the
 * ground; whom it slams struck down with a burst under them.</li>
 * <li>Never mended (the stand gone before): the pieces fall where they were going, bounce and are gone; the ground
 * settles.</li>
 * </ul>
 * Should the textured effects not be drawable, a plain version of its bursts is drawn flat.
 */
final class DiamondBreakFx {
    private DiamondBreakFx(){}
    static final FxTex.Palette PINK=FxTex.Palette.DIAMOND,RESTORE_LIGHT=FxTex.Palette.RESTORE,GUARD_BLUE=FxTex.Palette.GUARD;
    static final int RIM=DiamondPunchFx.RIM;static final float RIM_TINT=DiamondPunchFx.RIM_TINT;
    /** The ground it breaks: how far out from where its fists land (blocks). */
    static final double RADIUS=CrazyDiamondRules.BREAK_RADIUS;
    /**
     * The crest: how fast it runs out through the ground (blocks a second), how high it heaves what it passes, how wide it
     * is (blocks). (2.182.0: 30, so it reaches the edge 0.2 s on, a few ticks from when the server's blow throws everyone
     * it reaches at once: at 18 one at its edge went up a third of a second before it came.)
     */
    static final double CREST=30,CREST_AMP=.55,CREST_WIDTH=.85;
    /** The ground under its user's feet is left whole (blocks from them). */
    static final double SPARE=1.35;
    /** Its fists drove the ground right under them down (blocks): nothing heaves there. */
    static final double PIT=.7;
    /** How many pieces it tears out of the ground, how big (blocks, least and most), how fast up and out (blocks a second, least and most). */
    static final int PIECES=30;static final double SIZE0=.26,SIZE1=.6,UP0=6.4,UP1=9.6,OUT0=.5,OUT1=1.7;
    /** The restoring light stops the pieces where they fly (its time constant, seconds); they rise this much as its fist winds up (blocks). */
    static final float HOLD_TAU=.08f;static final double WIND_RISE=.14;
    /** How fast the pieces fly home (the power of their way there, faster and faster). */
    static final float HOME_POW=1.8f;
    /** The cracks out from where its fists land: how many. */
    static final int CRACKS=6;
    /** How long its burst plays, its slam's light, the sparks at most, and the cracks take to close (seconds). */
    static final float BURST=.5f,SNAP=.7f,SPARKS=.9f,CLOSE=.3f;
    /** Never mended: how long after the stand was gone the pieces fall on, and the broken ground settles (seconds). */
    static final float FALL=1.6f,SETTLE=.8f;
    /** Flat colours for the plain version. */
    static final int INK=0x2c0624,PINKC=0xff79c8,PALE=0xffd4ee,GOLD=0xffd84a,LEMON=0xfff6b0;

    /** A smash this frame: its user, it, how far in (seconds), the stand's body where it was drawn (null if it was not), and the top of the ground where its fists land. */
    record Shown(UUID user,DiamondBreak.Smash s,float t,StandPresence.Body body,double floor){
        int seed(){return s.seed();}
        Vec3d c(){return s.center();}
        Vec3d go(){return way(s.yaw());}
        /** Where its fists land on the ground (the top of it). */
        Vec3d ground(){return new Vec3d(c().x,floor,c().z);}
        /** Where its user stood (BREAK_AHEAD behind where its fists land). */
        Vec3d feet(){return c().subtract(go().multiply(CrazyDiamondRules.BREAK_AHEAD));}
        /** Fist {@code side} (0 its left, 1 its right) {@code at} seconds into it, where the stand stands now. */
        Vec3d fistAt(float at,int side){return body==null?null:on(DiamondBreak.fist(s,at,side),body);}
        /** Whether the ground is mended, and when the stand was gone or stopped (seconds on its clock, NaN: it was not). */
        boolean mends(){return s.mends();}
        float gone(){float a=s.lost,b=s.stopped;return Float.isNaN(a)?b:Float.isNaN(b)?a:Math.min(a,b);}
    }
    /** Piece k of a smash: where it was torn from (its middle at rest on the ground), when it went (seconds on the clock), how it was thrown, its size and turns. */
    record Piece(Vec3d home,float went,Vec3d v,double size,float yaw,float pitch,float roll,float spinY,float spinX,float spinZ,int seed){}
    /** Where a piece is drawn this frame: where, its turns, its size, how strongly the restoring light rims it, and its glint. */
    record Placed(Vec3d at,float yaw,float pitch,float roll,double size,float rim,float glint){}

    private static final List<Shown> FRAME=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's smashes (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();delta=tickDelta;
        if(mc.world==null)return false;
        for(var e:DiamondBreak.all().entrySet()){
            var s=e.getValue();float t=s.age(tickDelta);
            if(t<0||t>SLAM+2.4f)continue;
            if(s.center().squaredDistanceTo(camera)>96*96)continue;
            double floor=FxSolids.groundY(mc.world,s.center().add(0,.3,0));
            FRAME.add(new Shown(e.getKey(),s,t,DiamondPresence.body(e.getKey()),floor));
        }
        return !FRAME.isEmpty();
    }

    static Paint light(FxTex.Palette pal,float alpha,float heat){return Paint.light(pal,alpha,heat);}
    static Paint ink(FxTex.Palette pal,float alpha){return Paint.ink(pal,alpha);}
    /** 0 within a block of the camera, 1 from 2.6 blocks: what passes by the lens is not laid over the screen. */
    /** How far back the strike's smear reaches (seconds of its fists' way). */
    static final float SMEAR_LAG=.07f;
    static float near(FxTex.Mesh m,Vec3d p){return Ease.smooth((float)p.distanceTo(m.camera()),1f,2.6f);}

    // ───────────────────────────── where things are ─────────────────────────────

    /** When the crest reaches {@code d} blocks out (seconds on the smash's clock). */
    static float reaches(double d){return BREAK+(float)(d/CREST);}
    /** How broken the ground {@code d} blocks out is at {@code t} (0 whole, 1 broken): once the crest has passed it, until it is mended or settles. */
    static float broken(Shown sh,double d,float t){
        if(!sh.s.broke())return 0;
        float b=Ease.smooth(t,reaches(d),reaches(d)+.08f);
        if(sh.mends())return b*(1-Ease.in(t,RESTORE,SLAM));
        float gone=sh.gone(),from=Float.isNaN(gone)?BREAK+1:Math.max(gone,reaches(d))+.2f;
        return b*(1-Ease.smooth(t,from,from+SETTLE));
    }
    /** Piece {@code k} of smash {@code sh} (null: it found no ground to be torn from that is not under its user). */
    static Piece piece(Shown sh,int k){
        int sd=sh.seed()*31+k*97;Vec3d c=sh.c(),feet=sh.feet(),go=sh.go();
        for(int tries=0;tries<4;tries++){
            int h=sd+tries*131;
            double ang=Ease.hash(h+7)*Math.PI*2,r=PIT+.1+(RADIUS-.5-PIT-.1)*Math.sqrt(Ease.hash(h+11));
            double x=c.x+Math.cos(ang)*r,z=c.z+Math.sin(ang)*r;
            if(Math.hypot(x-feet.x,z-feet.z)<SPARE+.25)continue;
            double size=(SIZE0+(SIZE1-SIZE0)*Ease.hash(h+13))*(r<2?1.15:1);
            double ground=sh.floor;
            Vec3d away=new Vec3d(Math.cos(ang),0,Math.sin(ang)),side=new Vec3d(-away.z,0,away.x);
            double up=(UP0+(UP1-UP0)*Ease.hash(h+17))*(r<2?1.08:1),out=OUT0+(OUT1-OUT0)*Ease.hash(h+19);
            Vec3d v=away.multiply(out).add(side.multiply((Ease.hash(h+23)-.5)*.8)).add(0,up,0);
            float went=reaches(r)+.015f*(float)Ease.hash(h+29);
            float sy=(float)((Ease.hash(h+31)-.5)*900),sx=(float)((Ease.hash(h+37)-.5)*700),sz=(float)((Ease.hash(h+41)-.5)*500);
            return new Piece(new Vec3d(x,ground+size*.5,z),went,v,size,(float)(Ease.hash(h+43)*360),(float)(Ease.hash(h+47)*40-20),(float)(Ease.hash(h+53)*40-20),sy,sx,sz,h);
        }
        return null;
    }
    /** Where piece {@code p} flies free {@code age} seconds after it went (bouncing on the ground, resting). */
    static Vec3d flown(Piece p,double age){return FxSolids.flight(p.home,p.v,p.home.y,age);}
    /** How a piece's turns go as it flies free: spinning down as the air takes it. */
    static float spun(float rate,float age){return rate*.5f*(1-(float)Math.exp(-age/.5f));}
    /**
     * Whether the restoring light comes over the pieces of smash {@code sh} ({@link DiamondBreak#CATCH}): unless the stand
     * was gone (or stopped short) before it.
     */
    static boolean caught(Shown sh){float gone=sh.gone();return sh.s.broke()&&(Float.isNaN(gone)||gone>=CATCH);}
    /**
     * How strongly the restoring light holds the pieces {@code t} seconds in (0 to 1): coming over them at CATCH; let go
     * (fading) as the stand was gone before the ground was mended.
     */
    static float holdLight(Shown sh,float t){
        if(!caught(sh))return 0;
        float a=Ease.smooth(t,CATCH,CATCH+.1f);
        if(!sh.mends())a*=1-Ease.smooth(t,sh.gone(),sh.gone()+.15f);
        return a;
    }
    /** Where piece {@code p} is held by the restoring light at {@code t} (from CATCH on): stopping where it flies, trembling, rising a little as the fist winds up. */
    static Placed hold(Piece p,float t){
        // caught at CATCH, stopping where it flies (its way there by a time constant)
        float q=CATCH-p.went;
        Vec3d p0=flown(p,q),v0=flown(p,q+.002).subtract(p0).multiply(1/.002);
        float held=Math.min(t,RESTORE)-CATCH,stop=1-(float)Math.exp(-held/HOLD_TAU);
        Vec3d at=p0.add(v0.multiply(HOLD_TAU*stop));
        float carry=.5f*(float)Math.exp(-q/.5f)*HOLD_TAU*stop;
        float yaw=p.yaw+spun(p.spinY,q)+p.spinY*carry,pitch=p.pitch+spun(p.spinX,q)+p.spinX*carry,roll=p.roll+spun(p.spinZ,q)+p.spinZ*carry;
        // trembling, harder as it waits (coming in as the light does), rising a little as the fist winds up
        float in=Ease.smooth(t,CATCH,CATCH+.12f),wait=Ease.unit(Math.min(t,RESTORE),CATCH,RESTORE),tr=(.012f+.03f*wait)*in;
        double rise=WIND_RISE*Ease.smooth(Math.min(t,RESTORE),COCKED-.12f,COCKED+.04f);
        float ph=(float)Ease.hash(p.seed+59)*6.28f;
        Vec3d shake=new Vec3d(tr*Math.sin(t*61+ph),tr*.8*Math.sin(t*53+ph*1.3)+.03*in*Math.sin(t*5.5+ph)+rise,tr*Math.sin(t*67+ph*.7));
        float jit=tr*200*(float)Math.sin(t*59+ph);
        float rim=in*(.85f+.15f*wait),glint=Ease.smooth(t,CATCH,CATCH+.05f);
        return new Placed(at.add(shake),yaw+jit,pitch+jit*.6f,roll-jit*.4f,p.size,rim,glint);
    }
    /** Where piece {@code p} is drawn {@code t} seconds into its smash (null: in the ground, gone back into it, or gone). */
    static Placed placed(Shown sh,Piece p,float t){
        if(p==null||t<p.went)return null;
        float age=t-p.went,gone=sh.gone();
        boolean caught=caught(sh);
        if(!caught||t<CATCH){
            // free: thrown up spinning, falling, bouncing; (never caught) shrinking away once it has lain a while
            float end=Math.max(Float.isNaN(gone)?CATCH:gone,CATCH)+FALL;
            if(!caught&&t>=end+.35f)return null;
            double size=p.size*(caught?1:1-Ease.smooth(t,end,end+.35f));
            Vec3d at=flown(p,age).add(0,size*.5-p.size*.5,0);
            return new Placed(at,p.yaw+spun(p.spinY,age),p.pitch+spun(p.spinX,age),p.roll+spun(p.spinZ,age),size,0,0);
        }
        if(!sh.mends()){
            // caught, then let go as the stand was gone: it falls from where it was held, bounces, shrinks away
            if(t<gone)return hold(p,t);
            var held=hold(p,gone);
            float fall=t-gone,end=gone+FALL;
            if(t>=end+.35f)return null;
            double size=p.size*(1-Ease.smooth(t,end,end+.35f));
            Vec3d at=FxSolids.flight(held.at(),Vec3d.ZERO,p.home.y,fall).add(0,size*.5-p.size*.5,0);
            float let=Ease.smooth(t,gone,gone+.15f),tumble=spun(p.spinY*.4f,fall);
            return new Placed(at,held.yaw()+tumble,held.pitch()+tumble*.5f,held.roll()-tumble*.3f,size,held.rim()*(1-let),held.glint()*(1-let));
        }
        if(t<RESTORE)return hold(p,t);
        // mended: back down into its place from where it was held, faster and faster, set straight as it goes; gone into the ground at SLAM
        float u=Ease.unit(t,RESTORE,SLAM);if(u>=1)return null;
        var held=hold(p,RESTORE);
        float w=(float)Math.pow(u,HOME_POW);
        Vec3d at=held.at().lerp(p.home.add(0,-p.size*.15,0),w);
        float k=1-w;
        return new Placed(at,held.yaw()*k,held.pitch()*k,held.roll()*k,p.size*(1-.25*w),1,1);
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's smashes, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var sh:FRAME){
            if(sh.body!=null){charge(m,sh);strike(m,sh);mendCharge(m,sh);mendStrike(m,sh);}
            if(!sh.s.broke())continue;
            burst(m,sh);
            if(!m.light())dust(m,sh);
            sparks(m,sh);
            thrown(m,sh);
            pieceLight(m,sh);
            home(m,sh);
            slammed(m,sh);
        }
    }
    /** While its fists rise and are held loaded: light gathering in both, swelling. */
    static void charge(FxTex.Mesh m,Shown sh){
        float t=sh.t;if(t>=BREAK+.01f)return;
        float a=DiamondBreak.charge(sh.s,t);if(a<=.002f)return;
        double sc=sh.body.scale();int seed=sh.seed();
        float build=Ease.smooth(t,.06f,BREAK-.06f),pulse=.5f+.5f*(float)Math.sin(t*44);
        for(int side=0;side<2;side++){
            Vec3d p=sh.fistAt(t,side);if(p==null)continue;
            m.sprite(p,(.36+.24*build+.04*pulse)*sc,(side==0?-1:1)*t*1.5,Book.SWIRL,(t-.06f)*2.6f,light(PINK,.62f*a,1.1f+.3f*build).seed(seed+61+side));
            m.sprite(p,(.28+.18*build+.05*pulse)*sc,0,Shape.GLOW,light(PINK,.32f*a,1.05f));
            m.sprite(p,(.2+.22*build+.05*pulse)*sc,t*1.4+side,Shape.FLARE,light(PINK,.75f*a,1.45f).seed(seed+side));
            // motes of light drawn in to each fist
            for(int k=0;k<8;k++){
                int sd=seed+side*53+k*3;
                float born=.06f+(BREAK-.3f)*(float)Ease.hash(sd),u=(t-born)/.22f;if(u<0||u>=1)continue;
                double az=Ease.hash(sd+5)*Math.PI*2+u*1.4,el=(Ease.hash(sd+7)-.5)*2.2,r=(1.3*(1-u)*(1-u)*(.5+.5*Ease.hash(sd+11))+.1)*sc;
                Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
                Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+(.12+.36*u)*sc));
                m.stretch(tail,head,(.035+.02*u)*sc,Shape.SPARK,light(PINK,a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15)),1.35f).seed(sd));
            }
        }
    }
    /**
     * As its fists hammer down: a smear after each (its edge inked lightly) and air past its arms. The smear is the fist's
     * last SMEAR_LAG seconds of way, so it trails the fist down and, as the fist lands, runs in after it to where it hit
     * (2.182.0: from where the fists were loaded to where they are, it stood as a pink blade upright by the stand after
     * they landed).
     */
    static void strike(FxTex.Mesh m,Shown sh){
        float t=sh.t,from=LOADED+.02f;if(t<from||t>=BREAK+SMEAR_LAG)return;
        if(!Float.isNaN(sh.s.stopped)&&sh.s.stopped<BREAK)return;
        float a=Ease.smooth(t,from,from+.04f),wear=Ease.smooth(t,BREAK-.005f,BREAK+SMEAR_LAG);if(wear>=1||a<=0)return;
        double sc=sh.body.scale();int seed=sh.seed();
        float headAt=Math.min(t,BREAK),tailAt=Math.max(LOADED,Math.min(t,BREAK+SMEAR_LAG)-SMEAR_LAG);
        for(int side=0;side<2;side++){
            Vec3d start=sh.fistAt(tailAt,side),end=sh.fistAt(headAt,side);if(start==null||end==null)continue;
            Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4)continue;
            Vec3d dir=along.normalize(),tail=start.add(along.multiply(.08)),head=end.add(dir.multiply(.1));
            m.stretch(tail,head,.3*sc,Shape.SMEAR,ink(PINK,.22f*a).worn(wear,.25f).seed(seed+3+side));
            m.stretch(tail,head,.3*sc,Shape.SMEAR,light(PINK,.8f*a,1.2f).worn(wear,.25f).seed(seed+3+side));
            Vec3d sd=right(dir),upv=up(dir,sd);
            for(int k=0;k<3;k++){
                double ang=k*Math.PI*.66+Ease.hash(seed+side*7+k*13)*.6,rad=(.16+.12*Ease.hash(seed+k*17+side))*sc;
                Vec3d off=sd.multiply(Math.cos(ang)*rad).add(upv.multiply(Math.sin(ang)*rad));
                m.stretch(tail.add(off).add(along.multiply(.2)),head.add(off),.03*sc,k%2==0?Shape.STREAK:Shape.STREAK_B,light(PINK,.5f*a,1.25f).worn(wear,.2f).seed(seed+k*5+side));
            }
        }
    }
    /** As it winds up its right fist (yellow): the restoring light gathering in it, swelling, drawn in from the pieces it holds. */
    static void mendCharge(FxTex.Mesh m,Shown sh){
        float t=sh.t;if(t<DOWN_UNTIL||t>=RESTORE+.01f)return;
        float a=DiamondBreak.mendCharge(sh.s,t);if(a<=.002f)return;
        Vec3d p=sh.fistAt(t,1);if(p==null)return;
        double sc=sh.body.scale();int seed=sh.seed()+401;
        float build=Ease.smooth(t,DOWN_UNTIL,COCKED_UNTIL),pulse=.5f+.5f*(float)Math.sin(t*40);
        m.sprite(p,(.4+.3*build+.04*pulse)*sc,-t*1.6,Book.SWIRL,(t-DOWN_UNTIL)*2.4f,light(RESTORE_LIGHT,.7f*a,1.1f+.35f*build).seed(seed));
        m.sprite(p,(.3+.2*build+.05*pulse)*sc,0,Shape.GLOW,light(RESTORE_LIGHT,.36f*a,1.05f));
        m.sprite(p,(.24+.26*build+.05*pulse)*sc,t*1.3,Shape.FLARE,light(RESTORE_LIGHT,.85f*a,1.5f).seed(seed+1));
        // threads of the light drawn in from the pieces it holds to the fist
        for(int k=0;k<PIECES;k+=3){
            var pc=piece(sh,k);var pl=placed(sh,pc,t);if(pl==null)continue;
            float born=CATCH+.03f+.2f*(float)Ease.hash(seed+k*7),u=(t-born)/.24f;if(u<0||u>=1)continue;
            Vec3d from=pl.at,head=from.lerp(p,Ease.in(u,0,1)),tail=from.lerp(p,Math.max(0,Ease.in(u,0,1)-.18f));
            m.stretch(tail,head,.045*sc,Shape.SPARK,light(RESTORE_LIGHT,a*(float)Math.sin(Math.PI*u),1.4f).seed(seed+k));
        }
    }
    /** As it drives its right fist down again: a yellow smear after it, worn away as it lands. */
    static void mendStrike(FxTex.Mesh m,Shown sh){
        float t=sh.t,from=COCKED_UNTIL+.02f;if(t<from||t>RESTORE+.2f||!sh.mends())return;
        float a=Ease.smooth(t,from,from+.03f),wear=Ease.smooth(t,RESTORE-.005f,RESTORE+.17f);if(wear>=1||a<=0)return;
        Vec3d start=sh.fistAt(COCKED_UNTIL,1),end=sh.fistAt(Math.min(t,RESTORE),1);if(start==null||end==null)return;
        Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4)return;
        Vec3d dir=along.normalize(),tail=start.add(along.multiply(.08)),head=end.add(dir.multiply(.1));
        double sc=sh.body.scale();int seed=sh.seed()+433;
        m.stretch(tail,head,.32*sc,Shape.SMEAR,ink(RESTORE_LIGHT,.35f*a).worn(wear,.25f).seed(seed));
        m.stretch(tail,head,.32*sc,Shape.SMEAR,light(RESTORE_LIGHT,.85f*a,1.25f).worn(wear,.25f).seed(seed));
    }
    /**
     * Where its fists land: a big burst playing out (inked), glints, a ring and a ring of speed lines out along the ground
     * with the crest, light streaks thrown up along the cracks as the crest reaches them.
     */
    static void burst(FxTex.Mesh m,Shown sh){
        float t=sh.t,age=t-BREAK;if(age<-.01f||age>=1.1f)return;
        Vec3d g=sh.ground(),at=g.add(0,.35,0);int seed=sh.seed()+7;
        float la=Ease.smooth(age,-.006f,.012f);
        if(age<BURST){
            float life=Math.max(0,age)/BURST;double turn=Ease.hash(seed+5)*Math.PI*2;
            m.sprite(at,1.35,turn,Book.BURST,life,ink(PINK,.7f*la*near(m,at)).seed(seed));
            m.sprite(at,1.35,turn,Book.BURST,life,light(PINK,.92f*la*near(m,at),1.15f).seed(seed));
            float kick=la*(1-life)*(1-life)*near(m,at);
            m.sprite(at,.9,turn*.3,Shape.FLARE,light(PINK,kick,1.6f).seed(seed+1));
            m.sprite(at,.5,turn*1.3+.7,Shape.FLARE_B,light(PINK,kick,1.8f).seed(seed+2));
            m.sprite(at,1.6,0,Shape.GLOW,light(PINK,.4f*la*(1-life),1.05f));
        }
        // a ring out along the ground with the crest, a softer one after it, a ring of speed lines
        float crest=Ease.unit(age,0,(float)(RADIUS/CREST));
        double R=(.3+(RADIUS-.3)*crest)/DiamondPunchFx.RING_B_FRONT;
        float fade=1-Ease.smooth(age,(float)(RADIUS/CREST)*.7f,(float)(RADIUS/CREST)+.2f);
        if(fade>0){
            m.plane(g.add(0,.06,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(PINK,.7f*la*fade,.95f).worn(Ease.smooth(crest,.5f,1),.2f).seed(seed+3));
            double R2=R*.8;
            m.plane(g.add(0,.05,0),new Vec3d(R2,0,0),new Vec3d(0,0,R2),Shape.RING_SOFT,light(PINK,.4f*la*fade,.9f).seed(seed+4));
        }
        float ll=Math.min(1,Math.max(0,age)/.35f);double RL=1.2+(RADIUS-.6)*Ease.out(ll,0,1);
        if(ll<1)m.plane(g.add(0,.07,0),new Vec3d(RL,0,0),new Vec3d(0,0,RL),Shape.RING_LINES,light(PINK,.55f*la*(1-ll),.9f).seed(seed+6));
        // streaks of light thrown up along each crack as the crest runs out over it
        Vec3d go=sh.go();
        for(int k=0;k<CRACKS;k++){
            Vec3d dir=crackWay(sh,k);double len=crackLength(sh,k);
            for(int j=0;j<3;j++){
                double d=.8+(len-.8)*(j+.5)/3;float at2=reaches(d),u=(t-at2)/.35f;if(u<0||u>=1)continue;
                Vec3d q=g.add(dir.multiply(d)).add(0,.1,0);
                double h=(.6+1.1*Ease.hash(seed+k*11+j))*Ease.out(u,0,.6f);
                m.stretch(q,q.add(0,h,0),.05,j%2==0?Shape.STREAK:Shape.STREAK_B,light(PINK,.7f*(1-u)*near(m,q),1.35f).seed(seed+k*7+j));
            }
        }
    }
    /**
     * Dust thrown out over the ground with the crest (flipbooks on three crossed upright planes, lit by the day), in the
     * warm greys of broken stone (Palette.DUST: the heavy punch's pale lilac MIST read, by the yellow pieces, as flowers).
     */
    static void dust(FxTex.Mesh m,Shown sh){
        float age=sh.t-BREAK;if(age<0||age>1.6f)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        FxLib.dustRing(sh.ground(),sh.t,BREAK,1.2,RADIUS+.4,14,.85,at,cells,sh.seed()+71);
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=HeavyPunchFx.grey(day);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];
            double size=c[0]/(.3+.35*Ease.out(u,0,.5f)),half=size*.82;
            Vec3d q=at.get(i);
            if(Math.hypot(q.x-sh.feet().x,q.z-sh.feet().z)<SPARE)continue;
            float alpha=.7f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1));
            HeavyPunchFx.puff(m,q.add(0,half*.3-.15,0),half,alpha,Math.min(1,u*1.2f),(int)c[4],tint,1,FxTex.Palette.DUST);
        }
    }
    /** Sparks out of where its fists land, thrown up and out, slowed by the air, falling, bouncing on the ground. */
    static void sparks(FxTex.Mesh m,Shown sh){
        if(!m.light())return;
        float age=sh.t-BREAK;if(age<0||age>=SPARKS)return;
        Vec3d g=sh.ground(),at=g.add(0,.3,0);int seed=sh.seed()+57;
        for(int k=0;k<18;k++){
            int sd=seed+k*17;float life=.45f+.4f*(float)Ease.hash(sd+51);if(age>=life)continue;
            double az=Ease.hash(sd+53)*Math.PI*2,el=.5+.9*Ease.hash(sd+57),speed=3.2+4.2*Ease.hash(sd+59);
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            HeavyPunchFx.spark(m,FxToss.over(at,d.multiply(speed),3.0,17,g.y+.03,.36,.6),age,life,PINK,Ease.smooth(age,0,.01f),sd,.045);
        }
    }
    /** Under each one the blow threw up, as the ground throws them: a burst out of the ground and light streaking up after them (a guard's blue and a flare on one a guard took). */
    static void thrown(FxTex.Mesh m,Shown sh){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        float from=sh.s.thrownAt(sh.t);if(Float.isNaN(from))return;
        float age=sh.t-from;if(age<0||age>=.6f)return;
        for(int i=0;i<sh.s.reached.length;i++){
            var e=mc.world.getEntityById(sh.s.reached[i]) instanceof LivingEntity l?l:null;if(e==null)continue;
            boolean guard=sh.s.did[i]!=CrazyDiamondBreak.STRUCK;var pal=guard?GUARD_BLUE:PINK;
            // (where their body is drawn: the game has others' bodies some ticks behind, DiamondBreak.offset)
            Vec3d feet=DiamondBreak.drawn(e,delta);int seed=sh.seed()+e.getId()*13;
            float life=age/.6f,la=Ease.smooth(age,0,.015f),kick=la*(1-life)*(1-life);
            if(guard){
                Vec3d mid=feet.add(0,e.getHeight()*.55,0).add(sh.c().subtract(feet).multiply(1,0,1).normalize().multiply(.3));
                // (the guard's blue burst where the blow met it, the size of the struck's and sparks off to the sides: at the
                // first film the flare alone, 0.6 across under the break's pink, all but vanished)
                float n=near(m,mid);
                m.sprite(mid,1.0,Ease.hash(seed+2)*6,Book.BURST,life,light(pal,.85f*la*n,1.2f).seed(seed+2));
                m.sprite(mid,.85,Ease.hash(seed)*6,Shape.FLARE,light(pal,kick*n,1.6f).seed(seed));
                m.sprite(mid,1.0,0,Shape.GLOW,light(pal,.45f*kick*n,1.05f));
                if(m.light()){
                    Vec3d out=mid.subtract(sh.c()).multiply(1,0,1);out=out.lengthSquared()<1e-6?new Vec3d(1,0,0):out.normalize();
                    Vec3d side=new Vec3d(-out.z,0,out.x);double floor=FxSolids.groundY(mc.world,feet.add(0,.3,0));
                    for(int k=0;k<8;k++){
                        int sd=seed+k*23;float sl=.3f+.25f*(float)Ease.hash(sd+5);if(age>=sl)continue;
                        double sign=k%2==0?1:-1,up=.15+.45*Ease.hash(sd+7),speed=3+3*Ease.hash(sd+9);
                        Vec3d d=side.multiply(sign).add(out.multiply(.35*(Ease.hash(sd+11)-.3))).add(0,up,0).normalize();
                        HeavyPunchFx.spark(m,FxToss.over(mid,d.multiply(speed),3.0,17,floor+.03,.36,.6),age,sl,pal,la,sd,.04);
                    }
                }
                continue;
            }
            double floor=FxSolids.groundY(mc.world,feet.add(0,.3,0));
            Vec3d under=new Vec3d(feet.x,Math.min(floor,feet.y),feet.z).add(0,.15,0);
            m.sprite(under,.85,Ease.hash(seed)*6,Book.BURST,life,light(pal,.85f*la*near(m,under),1.15f).seed(seed));
            m.sprite(under,.6,Ease.hash(seed+1)*6,Shape.FLARE,light(pal,kick*near(m,under),1.6f).seed(seed+1));
            // light streaking up after them
            Vec3d body=feet.add(0,e.getHeight()*.3,0);
            for(int k=0;k<4;k++){
                double ang=k*Math.PI*.5+Ease.hash(seed+k*5)*.8,rad=e.getWidth()*.5+.1;
                Vec3d q=new Vec3d(under.x+Math.cos(ang)*rad,under.y,under.z+Math.sin(ang)*rad);
                Vec3d top=new Vec3d(q.x,Math.max(q.y+.3,body.y),q.z);
                m.stretch(q,top,.05,k%2==0?Shape.STREAK:Shape.STREAK_B,light(pal,.75f*la*(1-life)*near(m,top),1.3f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+k*9));
            }
        }
    }
    /** The restoring light on the pieces it holds: a glint on each, a glow over the ground under them; as each flies home a streak of the light after it. */
    static void pieceLight(FxTex.Mesh m,Shown sh){
        float t=sh.t,lit=holdLight(sh,t);if(lit<=.003f||t>=SLAM+.05f)return;
        int seed=sh.seed()+211;
        for(int k=0;k<PIECES;k++){
            var pc=piece(sh,k);var pl=placed(sh,pc,t);if(pl==null)continue;
            float tw=.6f+.4f*(float)Math.sin(t*29+k*1.7f);
            float a=lit*near(m,pl.at);if(a<=.003f)continue;
            m.sprite(pl.at,pl.size*.9,t*1.6+k,Shape.FLARE_B,light(RESTORE_LIGHT,.55f*a*tw,1.6f).seed(seed+k));
            if(k%3==0)m.sprite(pl.at,pl.size*1.6,0,Shape.GLOW,light(RESTORE_LIGHT,.18f*a,1.05f));
            if(sh.mends()&&t>=RESTORE){
                // flying home: a streak of the light from where it was held
                var held=placed(sh,pc,RESTORE-.001f);if(held==null)continue;
                Vec3d tail=held.at.lerp(pl.at,.35);
                if(tail.squaredDistanceTo(pl.at)>.01)m.stretch(tail,pl.at,pl.size*.32,Shape.STREAK,light(RESTORE_LIGHT,.85f*a,1.4f).seed(seed+k*3));
            }
        }
        // the ground under them glowing in the light
        Vec3d g=sh.ground();double R=(RADIUS+.3)/DiamondPunchFx.RING_B_FRONT;
        float breath=.85f+.15f*(float)Math.sin(t*14);
        m.plane(g.add(0,.04,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,light(RESTORE_LIGHT,.22f*lit*breath*(1-Ease.smooth(t,SLAM,SLAM+.05f)),.9f).seed(seed+97));
    }
    /** Mended, home: a flash where its fist lands, rings of the light out along the ground, a ring of speed lines, a column of it, glints rising all over the ground. */
    static void home(FxTex.Mesh m,Shown sh){
        if(!sh.mends())return;
        float age=sh.t-SLAM;if(age<-.02f||age>=SNAP)return;
        float a0=Math.max(0,age),life=a0/SNAP,la=Ease.smooth(age,-.015f,.01f),kick=la*(1-life)*(1-life);
        Vec3d g=sh.ground(),at=g.add(0,.08,0);int seed=sh.seed()+91;
        m.sprite(at.add(0,.5,0),1.4,Ease.hash(seed)*6,Shape.FLARE,light(RESTORE_LIGHT,kick*near(m,at.add(0,.5,0)),1.75f).seed(seed));
        m.sprite(at.add(0,.5,0),.8,Ease.hash(seed+1)*6+.4,Shape.FLARE_B,light(RESTORE_LIGHT,kick*near(m,at.add(0,.5,0)),1.9f).seed(seed+1));
        m.sprite(at.add(0,.6,0),2.2,0,Shape.GLOW,light(RESTORE_LIGHT,.45f*la*(1-life),1.1f));
        double R=(.4+(RADIUS+.6)*Ease.out(life,0,.7f))/DiamondPunchFx.RING_B_FRONT;
        m.plane(at,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(RESTORE_LIGHT,.65f*la*(1-life),.85f).worn(Ease.smooth(life,.35f,1),.2f).seed(seed+2));
        float lq=Math.min(1,life*1.6f);double R2=(.3+RADIUS*.8*Ease.out(lq,0,1))/DiamondPunchFx.RING_B_FRONT;
        m.plane(at.add(0,.02,0),new Vec3d(R2,0,0),new Vec3d(0,0,R2),Shape.RING,light(RESTORE_LIGHT,.45f*la*(1-lq),.85f).seed(seed+4));
        float ll=Math.min(1,life*2.2f);double RL=1.2+(RADIUS-.2)*Ease.out(ll,0,1);
        m.plane(at.add(0,.03,0),new Vec3d(RL,0,0),new Vec3d(0,0,RL),Shape.RING_LINES,light(RESTORE_LIGHT,.5f*la*(1-ll),.85f).seed(seed+6));
        float cl=Math.min(1,a0/.32f);
        if(cl<1)m.stretch(at,at.add(0,.5+3.2*Ease.out(cl,0,1),0),.3*(1-cl*.6),Shape.STREAK,light(RESTORE_LIGHT,.85f*la*(1-cl)*(1-cl),1.3f).seed(seed+8));
        // glints rising all over the mended ground
        for(int k=0;k<26;k++){
            float born=.012f*k,u=(age-born)/(.5f+.22f*(float)Ease.hash(seed+k*3));if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2,r=.4+(RADIUS-.6)*Math.sqrt(Ease.hash(seed+k*7));
            Vec3d q=at.add(Math.cos(az)*r,.1+1.6*Ease.out(u,0,1),Math.sin(az)*r);
            m.sprite(q,.1+.05*(1-u),u*3+k,Shape.FLARE_B,light(RESTORE_LIGHT,(1-u)*(1-u)*la*near(m,q),1.6f).seed(seed+k*11));
        }
    }
    /** Whom the mending slams: a burst of the light under them as they strike the ground, and the light streaking down after them as they are yanked. */
    static void slammed(FxTex.Mesh m,Shown sh){
        var mc=MinecraftClient.getInstance();if(mc.world==null||!sh.mends())return;
        // (as their bodies are seen: from the mending's word)
        float t=sh.t,yank=sh.s.yankAt(t);if(Float.isNaN(yank))return;
        float strike=sh.s.strikeAt(t);if(t<yank||t>=strike+.6f)return;
        for(int id:sh.s.slammed){
            var e=mc.world.getEntityById(id) instanceof LivingEntity l?l:null;if(e==null)continue;
            Vec3d feet=DiamondBreak.drawn(e,delta);int seed=sh.seed()+id*29;
            if(t<strike+.04f){
                // yanked down: the light streaking down after them
                float a=Ease.smooth(t,yank,yank+.02f);
                Vec3d top=feet.add(0,e.getHeight()+.9,0),bot=feet.add(0,e.getHeight()*.4,0);
                m.stretch(top,bot,.16,Shape.STREAK,light(RESTORE_LIGHT,.8f*a*near(m,bot),1.35f).seed(seed));
                continue;
            }
            float age=t-strike-.04f,life=age/.56f,la=Ease.smooth(age,0,.015f),kick=la*(1-life)*(1-life);
            double floor=FxSolids.groundY(mc.world,feet.add(0,.3,0));
            Vec3d under=new Vec3d(feet.x,Math.min(floor,feet.y),feet.z).add(0,.12,0);
            m.sprite(under,.9,Ease.hash(seed)*6,Book.BURST,life,light(RESTORE_LIGHT,.85f*la*near(m,under),1.2f).seed(seed));
            m.sprite(under.add(0,.3,0),.6,Ease.hash(seed+1)*6,Shape.FLARE,light(RESTORE_LIGHT,kick*near(m,under),1.7f).seed(seed+1));
            double R=(.3+1.6*Ease.out(life,0,.7f))/DiamondPunchFx.RING_B_FRONT;
            m.plane(under,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(RESTORE_LIGHT,.55f*la*(1-life),.85f).seed(seed+2));
        }
    }

    // ───────────────────────────── the cracks ─────────────────────────────

    /** How wide the ground toward its user is left without cracks (degrees each way of the way back to them). */
    static final double CRACK_SPARE=45;
    /** Which way crack {@code k} runs out from where its fists land (flat, unit): spread over the ground away from its user, none within CRACK_SPARE of the way back to them. */
    static Vec3d crackWay(Shown sh,int k){
        // (Minecraft's yaw: 0 faces +z) the way its user faces is (-sin yaw, cos yaw), at the angle yaw+90 degrees from +x
        double fan=Math.toRadians(360-2*CRACK_SPARE),step=fan/CRACKS;
        double ang=Math.toRadians(sh.s.yaw())+Math.PI*.5-fan*.5+step*(k+.5)+(Ease.hash(sh.seed()+k*41)-.5)*step*.5;
        return new Vec3d(Math.cos(ang),0,Math.sin(ang));
    }
    /** How long crack {@code k} runs (blocks). */
    static double crackLength(Shown sh,int k){return 2.6+(RADIUS-.8-2.6)*Ease.hash(sh.seed()+k*43);}

    // ───────────────────────────── the solids ─────────────────────────────

    /**
     * The broken ground: the crest heaving the blocks it passes, the blocks it leaves broken (tipped, a little raised),
     * set back as it is mended; the pieces torn out of it, thrown, caught, flown home (their rims in the restoring light).
     */
    static void solids(FxSolids s){
        for(var sh:FRAME){
            if(!sh.s.broke())continue;
            float t=sh.t;
            ground(s,sh,t);
            for(int k=0;k<PIECES;k++){
                var pc=piece(sh,k);var pl=placed(sh,pc,t);if(pl==null)continue;
                var block=s.ground(pc.home.add(0,-pc.size*.5-.3,0));if(block==null)continue;
                s.chunk(block,pl.at,pl.size,pl.yaw,pl.pitch,pl.roll);
                if(pl.rim>.004f)s.rim(pl.at,pl.size,pl.yaw,pl.pitch,pl.roll,RIM,.85f*pl.rim,RIM_TINT);
            }
        }
    }
    /** The ground's blocks within reach this frame: heaved by the crest, broken where it has passed, set back as it is mended. */
    static void ground(FxSolids s,Shown sh,float t){
        if(t<BREAK)return;
        float latest=sh.mends()?SLAM+.02f:Float.isNaN(sh.gone())?BREAK+1+SETTLE:Math.max(sh.gone(),BREAK+(float)(RADIUS/CREST))+.2f+SETTLE;
        if(t>latest)return;
        Vec3d c=sh.c(),feet=sh.feet();
        BlockPos base=BlockPos.ofFloored(c.x,sh.floor-.5,c.z);int r=(int)Math.ceil(RADIUS);int seed=sh.seed()+501;
        for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            double ox=base.getX()+dx+.5-c.x,oz=base.getZ()+dz+.5-c.z,d=Math.hypot(ox,oz);if(d>RADIUS||d<PIT)continue;
            if(Math.hypot(base.getX()+dx+.5-feet.x,base.getZ()+dz+.5-feet.z)<SPARE)continue;
            // the top of the ground in this column, a block up or down from where its fists landed
            BlockPos pos=null;net.minecraft.block.BlockState state=null;
            for(int dy:new int[]{0,1,-1}){var at=base.add(dx,dy,dz);var st=s.surface(at);if(st!=null){pos=at;state=st;break;}}
            if(state==null)continue;
            int h=seed+(dx*73856093^dz*19349663);
            double crest=FxSolids.wave(d,t-BREAK,CREST_AMP,CREST,CREST_WIDTH);
            float b=broken(sh,d,t);
            double rest=(.05+.12*Ease.hash(h))*b;
            float sign=Ease.hash(h+3)<.75?1:-.6f,tilt=(float)((crest*28+(4+9*Ease.hash(h+5))*b)*sign);
            double lift=crest+rest;
            if(lift<=.021)continue;
            Vec3d away=new Vec3d(ox/d,0,oz/d);
            s.lifted(pos,state,lift,tilt,new Vec3d(-away.z,0,away.x));
        }
    }

    // ───────────────────────────── the plain version (no textured effects) ─────────────────────────────

    /** Dark ink under the light (only when the textured effects cannot be drawn): its burst. */
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        for(var sh:FRAME){
            float age=sh.t-BREAK;if(!sh.s.broke()||age<0||age>=BURST)continue;
            float a=(float)Math.pow(1-age/BURST,.7);
            StandPunchFx.burst(m,sh.ground().add(0,.35,0),1.1,.36,12,sh.seed(),INK,INK,.6f*a,.6f*a);
        }
    }
    /** The light (only when the textured effects cannot be drawn): its burst, the light on the pieces, its slam. */
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        for(var sh:FRAME){
            if(!sh.s.broke())continue;
            float age=sh.t-BREAK;
            if(age>=0&&age<BURST){
                float a=(float)Math.pow(1-age/BURST,.7);
                StandPunchFx.burst(m,sh.ground().add(0,.35,0),1.0,.36,12,sh.seed(),PALE,PINKC,.85f*a,.75f*a);
                FxLib.ringPlane(m,sh.ground().add(0,.06,0),new Vec3d(1,0,0),new Vec3d(0,0,1),.3+(RADIUS-.3)*Ease.unit(age,0,(float)(RADIUS/CREST)),.12,PINKC,.7f*a);
            }
            float hl=holdLight(sh,sh.t);
            if(hl>.01f&&sh.t<SLAM)for(int k=0;k<PIECES;k+=2){var pl=placed(sh,piece(sh,k),sh.t);if(pl!=null)m.softDisc(pl.at,pl.size*.7,GOLD,.45f*hl);}
            float home=sh.t-SLAM;
            if(sh.mends()&&home>=0&&home<SNAP){
                float k=1-home/SNAP;
                FxLib.ringPlane(m,sh.ground().add(0,.08,0),new Vec3d(1,0,0),new Vec3d(0,0,1),.4+(RADIUS+.6)*Ease.out(home/SNAP,0,.7f),.12,GOLD,.75f*k);
                m.softDisc(sh.ground().add(0,.5,0),1,LEMON,.65f*k*k);
            }
        }
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /**
     * The effect layer: the world lit round its fists as they gather and where they land; the cracks out from there,
     * glowing pink and cooling, turning yellow in the restoring light, white-hot as it is mended and closing; the
     * restoring light over the ground while it holds the pieces, in its fist, and burst out as it is mended.
     */
    static void frame(FxFrame f,Vec3d camera){
        for(var sh:FRAME){
            float t=sh.t;Vec3d g=sh.ground();
            if(sh.body!=null){
                float c=DiamondBreak.charge(sh.s,t);
                if(c>.01f&&t<BREAK)for(int side=0;side<2;side++){var p=sh.fistAt(t,side);if(p!=null)f.light(p,0xff8ad0,3,1.1f*c);}
                float mc=DiamondBreak.mendCharge(sh.s,t);
                if(mc>.01f&&t<RESTORE){var p=sh.fistAt(t,1);if(p!=null)f.light(p,0xffd84a,3,1.2f*mc);}
            }
            if(!sh.s.broke())continue;
            if(t>=BREAK&&t<BREAK+.6f)f.light(g.add(0,.6,0),0xffa0dc,9,3f*Ease.smooth(t,BREAK-.01f,BREAK+.01f)*(float)Math.exp(-(t-BREAK)/.15f));
            float hl=holdLight(sh,t);
            if(hl>.01f&&t<SLAM)f.light(g.add(0,1.2,0),0xffd24a,7.5,.9f*hl*(.85f+.15f*(float)Math.sin(t*14)));
            if(sh.mends()&&t>=SLAM&&t<SLAM+.7f)f.light(g.add(0,.6,0),0xffe070,10,3.2f*Ease.smooth(t,SLAM-.01f,SLAM+.01f)*(float)Math.exp(-(t-SLAM)/.18f));
            // the cracks, torn out from where its fists landed as the crest runs out
            if(t>BREAK&&(sh.mends()?t<SLAM+CLOSE:true)){
                float gone=sh.gone(),fadeFrom=sh.mends()?SLAM:Float.isNaN(gone)?BREAK+1.4f:Math.max(gone,BREAK+.4f)+.4f;
                float alpha=Ease.smooth(t,BREAK,BREAK+.03f)*(1-Ease.smooth(t,fadeFrom,fadeFrom+(sh.mends()?CLOSE:1.2f)));
                if(alpha<=.01f)continue;
                float heat=1-.75f*Ease.smooth(t,BREAK+.05f,BREAK+.5f);
                // yellow in the restoring light (back to pink, cooling, should it let go), white-hot as it is mended
                float tone=caught(sh)?Ease.smooth(t,CATCH-.02f,CATCH+.12f)*(sh.mends()?1:1-Ease.smooth(t,sh.gone(),sh.gone()+.2f)):0;
                heat=Math.max(heat,.35f*tone+(sh.mends()?.65f*Ease.smooth(t,RESTORE-.05f,SLAM):0));
                for(int k=0;k<CRACKS;k++){
                    Vec3d dir=crackWay(sh,k);double len=crackLength(sh,k)*Ease.out(Ease.unit(t,BREAK,BREAK+(float)(crackLength(sh,k)/CREST)+.05f),0,1);
                    if(len<.2)continue;
                    double half=len*.5;
                    f.decal(g.add(dir.multiply(.35+half)).add(0,.02,0),dir,half,.32+.14*Ease.hash(sh.seed()+k*47),heat,alpha,(sh.seed()+k*13)*.37f%97,tone);
                }
            }
            // fast pieces and a fast crest: a short afterglow, so they do not smear
            if(t>=BREAK&&t<BREAK+.45f||sh.mends()&&t>=RESTORE&&t<SLAM+.1f)f.afterglow(.2f);
        }
    }
}
