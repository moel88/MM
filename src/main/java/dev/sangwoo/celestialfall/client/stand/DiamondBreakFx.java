package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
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
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.BREAK;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.CATCH;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.COCKED;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.COCKED_UNTIL;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.LOADED;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.REARED;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.RESTORE;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.SLAM;
import static dev.sangwoo.celestialfall.client.stand.DiamondBreak.WIND_FROM;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;

/**
 * The light and the broken ground of Crazy Diamond's H, break and restore (2.182.0; 2.183.0 the Full-Grown Fallingstar
 * Beast's Reverse Gravity in its pink and the restoring light's yellow: CrazyDiamondRules has the user's words), drawn
 * with the textured effects (a new character's skills are: "새 방식"). Not over the whole screen. Every piece is a
 * function of its smash's clock ({@link DiamondBreak.Smash}), so it plays the same on every client and at any frame rate;
 * the world's blocks never change (FxSolids: only a picture).
 * <ul>
 * <li>Raised (the beast's windup): light gathering in both its fists; the ground in its reach
 * ({@link CrazyDiamondRules#BREAK_RADIUS}) going pale pink, a ring of the light running round its edge.</li>
 * <li>Hammered down: a smear after each fist and air past its arms.</li>
 * <li>The ground breaks round its fists and takes hold of everything in its reach (the lift): a pink burst where they land
 * and the whole ground flashing; a crest running out through the ground heaving the blocks it passes and leaving them
 * broken (none under its user's feet); cracks torn out glowing pink; streaks of the light shooting up all over the ground;
 * the ground's boulders ({@link #BOULDERS}, big, each a few lumps of the ground's block) and chips torn out as the crest
 * reaches them and rising, each wrapped in the restoring light's yellow from the moment it leaves the ground (2.186.0,
 * {@link #WRAP}: a glowing rim round it, a glint on it), bolts of pink lightning from the ground to the boulders; dust
 * thrown out along the crest; under each one it lifts a burst and light streaking up after them (a guard's blue on one a
 * guard took).</li>
 * <li>Held up ({@link DiamondBreak#REARED} on): the boulders and chips hang turning slowly, drifting, bobbing; pink
 * columns of light rising out of the ground ({@link #COLUMNS}), their light running up them; motes of light falling
 * upward; bolts leaping between the boulders; a pale low mist over the ground; rings of the light running out over it
 * again and again; the broken ground itself held a little up; under each one it holds a beam of the light up to their
 * feet, a glow round them.</li>
 * <li>(the restoring light, yellow: {@link DiamondBreak#CATCH}) Everything is caught where it hangs, trembling, the
 * glowing rim round each boulder and chip (FxSolids.rim) and the glint on it brighter; the columns give way, the field and the cracks turn
 * yellow; the light gathers in both its fists as they come together over its head, drawn in from the pieces.</li>
 * <li>Mended ({@link DiamondBreak#RESTORE}): streaks of the light pouring down over the whole ground; every piece flying
 * back down into its place faster and faster, set straight as it goes, a streak of the light after it; the broken blocks
 * slammed back; home ({@link DiamondBreak#SLAM}) a flash, rings of the light out along the ground, a column of it, the
 * cracks white-hot and closing, glints rising all over the ground, dust blown out along it; whom it slams struck down with
 * a burst under them.</li>
 * <li>Never mended (the stand gone before): the pieces fall where they hang, bounce and are gone; the ground settles.</li>
 * </ul>
 * Should the textured effects not be drawable, a plain version of its bursts is drawn flat.
 */
final class DiamondBreakFx {
    private DiamondBreakFx(){}
    static final FxTex.Palette PINK=FxTex.Palette.DIAMOND,RESTORE_LIGHT=FxTex.Palette.RESTORE,GUARD_BLUE=FxTex.Palette.GUARD;
    static final int RIM=DiamondPunchFx.RIM;static final float RIM_TINT=DiamondPunchFx.RIM_TINT;
    /** The ground it breaks and takes hold of: how far out from where its fists land (blocks). */
    static final double RADIUS=CrazyDiamondRules.BREAK_RADIUS;
    /**
     * The crest: how fast it runs out through the ground (blocks a second), how high it heaves what it passes, how wide it
     * is (blocks). (2.183.0: 60, so it reaches the edge a sixth of a second on: the server's blow lifts everyone it reaches
     * at once, and one at the edge is on their way up by then.)
     */
    static final double CREST=60,CREST_AMP=.6,CREST_WIDTH=1.1;
    /** The ground under its user's feet is left whole (blocks from them). */
    static final double SPARE=1.35;
    /** Its fists drove the ground right under them down (blocks): nothing heaves there. */
    static final double PIT=.7;
    /**
     * Big things are kept out of the box behind its user that the camera at their back looks through (blocks behind them,
     * from and to, and to either side): a boulder hanging there was before the lens.
     */
    static final double CLEAR_BACK0=1,CLEAR_BACK1=8.5,CLEAR_SIDE=3.4;
    /**
     * How many boulders it tears out of the ground and how many chips (2.186.0, its reach 5 blocks: 9 and 16, as thick over
     * the smaller ground as 2.183.0's 14 and 34 were over 10 blocks).
     */
    static final int BOULDERS=9,CHIPS=16,PIECES=BOULDERS+CHIPS;
    /**
     * Their sizes (blocks, a boulder's middle lump; least and most; 2.186.0: .75 to 1.15, 2.183.0's .95 to 1.45 stood
     * shoulder to shoulder in the smaller reach) and how high they hang (blocks over the ground: as ever, whom it lifts
     * hang as high as they did).
     */
    static final double BIG0=.75,BIG1=1.15,HIGH0=2.6,HIGH1=5.6,SMALL0=.17,SMALL1=.42,LOW0=.9,LOW1=4.8;
    /** A boulder is torn out this far from where its fists land (blocks, least; most, short of the edge by BIG_EDGE) and no nearer its user's feet than SPARE and BIG_SPARE. */
    static final double BIG_NEAR=2.5,BIG_EDGE=1.3,BIG_SPARE=1.4;
    /**
     * (2.186.0, user request: "공중에 떠 있는 블록은 떠있을때부터 노란색 이펙트가 둘러져있게", then "그냥 처음부터 끝까지
     * 노란이펙트로", and of the two readings put to the user, "뜬 블록에만") The restoring light's yellow wraps every boulder
     * and chip from the moment it is torn out of the ground until it is home, as strongly before it is caught (CATCH) as
     * it is as it is caught: how strong its rim is until then (the rim it is caught with), over how long it comes on as
     * the piece leaves the ground (seconds), how far it breathes, how strong the glint on it is until then, and how much
     * of the caught pieces' light they cast on the world until then (the field, the columns and the lightning stay pink).
     */
    static final float WRAP=.85f,WRAP_IN=.14f,WRAP_BREATH=.05f,WRAP_GLINT=.8f,WRAP_LIGHT=.4f;
    /** A boulder's lumps round its middle one: {across, up, along, size}, in its sizes, turned with it. */
    static final double[][] LUMPS={{.36,.14,.16,.64},{-.3,.22,-.22,.58},{.06,-.2,-.38,.5}};
    /** How long a piece takes to rise to where it hangs (seconds, least and most). */
    static final float RISE0=.36f,RISE1=.58f;
    /** How much higher each drifts as they hang (blocks), how far it bobs, and how long a bob takes (seconds). */
    static final double DRIFT=.5,BOB=.09;static final float BOB_PERIOD=1.8f;
    /** The restoring light grips the pieces where they hang (its time constant, seconds); they rise this much as its fists come together (blocks). */
    static final float HOLD_TAU=.12f;static final double WIND_RISE=.22;
    /** How fast the pieces fly home (the power of their way there, faster and faster). */
    static final float HOME_POW=1.8f;
    /** The cracks out from where its fists land: how many. */
    static final int CRACKS=8;
    /** How many streaks shoot up as it takes hold, motes fall upward as it holds, columns rise, puffs of mist lie, streaks pour down as it is mended. */
    static final int STREAKS=22,MOTES=20,COLUMNS=5,MISTS=8,POUR=20;
    /** How high the columns rise (blocks, least and most), and how far from where its fists land they stand (least; most, short of the edge by COLUMN_EDGE). */
    static final double COLUMN_HIGH0=6.5,COLUMN_HIGH1=9,COLUMN_NEAR=2.9,COLUMN_EDGE=1.3;
    /** Puffs of dust thrown out with the crest, and blown out as everything comes home; glints rising over the mended ground. */
    static final int DUST=12,HOME_DUST=14,GLINTS=18;
    /** How long its burst plays, its slam's light, the sparks at most, and the cracks take to close (seconds). */
    static final float BURST=.5f,SNAP=.8f,SPARKS=.9f,CLOSE=.3f;
    /** Never mended: how long after the stand was gone the pieces fall on, and the broken ground settles (seconds). */
    static final float FALL=1.6f,SETTLE=.8f;
    /** How long a puff of the mist lies (seconds, about). */
    static final float MIST_LIFE=2.2f;
    /** Flat colours for the plain version. */
    static final int INK=0x2c0624,PINKC=0xff79c8,PALE=0xffd4ee,GOLD=0xffd84a,LEMON=0xfff6b0;
    static final Shape[] BOLTS={Shape.BOLT_A,Shape.BOLT_B,Shape.BOLT_C};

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
        /** Whether ({@code x}, {@code z}) is out of the box behind its user that the camera at their back looks through ({@code side} blocks to either side). */
        boolean clearOf(double x,double z,double side){
            Vec3d f=feet(),g=go(),r=right(g);double dx=x-f.x,dz=z-f.z;
            double back=-(dx*g.x+dz*g.z),across=Math.abs(dx*r.x+dz*r.z);
            return !(back>CLEAR_BACK0&&back<CLEAR_BACK1&&across<side);
        }
    }
    /**
     * Piece k of a smash: where it was torn from (its middle at rest on the ground), when it went (seconds on the clock),
     * how long it takes to rise, how high it hangs (blocks over where it was), which way it drifts as it hangs, its size,
     * whether it is a boulder, its turns and how fast they go (degrees a second).
     */
    record Piece(Vec3d home,float went,float rise,double high,Vec3d drift,double size,boolean big,float yaw,float pitch,float roll,float spinY,float spinX,float spinZ,int seed){}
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
    /** How far back the strike's smear reaches (seconds of its fists' way). */
    static final float SMEAR_LAG=.07f;
    /** 0 within a block of the camera, 1 from 2.6 blocks: what passes by the lens is not laid over the screen. */
    static float near(FxTex.Mesh m,Vec3d p){return Ease.smooth((float)p.distanceTo(m.camera()),1f,2.6f);}
    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}

    // ───────────────────────────── where things are ─────────────────────────────

    /** When the crest reaches {@code d} blocks out (seconds on the smash's clock). */
    static float reaches(double d){return BREAK+(float)(d/CREST);}
    /**
     * How strongly its field holds the ground in its reach {@code t} seconds in (0 to 1, either colour): a little as its
     * fists rise (the windup), all of it from the break; gone as it is mended (or the stand gone, or it stopped short).
     */
    static float field(Shown sh,float t){
        float a=.4f*Ease.smooth(t,.08f,BREAK-.05f)+.6f*Ease.smooth(t,BREAK,BREAK+.15f);
        if(!sh.s.broke()){float st=sh.s.stopped;return Float.isNaN(st)?a:a*(1-Ease.smooth(t,st,st+.15f));}
        if(sh.mends())return a*(1-Ease.smooth(t,RESTORE-.02f,SLAM+.05f));
        float gone=sh.gone();return Float.isNaN(gone)?a:a*(1-Ease.smooth(t,gone,gone+.3f));
    }
    /** How much of it is the restoring light's yellow {@code t} seconds in (0 the pink, 1 the yellow): from CATCH, if it comes. */
    static float tone(Shown sh,float t){return caught(sh)?Ease.smooth(t,CATCH-.02f,CATCH+.25f):0;}
    /** How broken the ground {@code d} blocks out is at {@code t} (0 whole, 1 broken): once the crest has passed it, until it is mended or settles. */
    static float broken(Shown sh,double d,float t){
        if(!sh.s.broke())return 0;
        float b=Ease.smooth(t,reaches(d),reaches(d)+.08f);
        if(sh.mends())return b*(1-Ease.in(t,RESTORE,SLAM));
        float gone=sh.gone(),from=Float.isNaN(gone)?BREAK+1:Math.max(gone,reaches(d))+.2f;
        return b*(1-Ease.smooth(t,from,from+SETTLE));
    }
    /** How far the field holds the broken ground up {@code t} seconds in (0 to 1): as everything hangs; slammed back as it is mended. */
    static float afloat(Shown sh,float t){
        float a=Ease.smooth(t,BREAK+.2f,BREAK+.9f);
        if(sh.mends())return a*(1-Ease.in(t,RESTORE,SLAM));
        float gone=sh.gone();return Float.isNaN(gone)?a:a*(1-Ease.smooth(t,gone,gone+.25f));
    }
    /**
     * Piece {@code k} of smash {@code sh} (null: it found no ground to be torn from that is not under its user; a boulder
     * not yet: one is torn out once the blow's word is here, and kept off whom it lifts, who would hang inside it).
     */
    static Piece piece(Shown sh,int k){
        boolean big=k<BOULDERS;
        float word=Float.NaN;
        if(big){word=sh.s.thrownAt(sh.t);if(Float.isNaN(word))return null;}
        int sd=sh.seed()*31+k*97;Vec3d c=sh.c(),feet=sh.feet();
        for(int tries=0;tries<6;tries++){
            int h=sd+tries*131;double ang,r;
            if(big){
                // spread round evenly, a little jittered
                ang=(k+.5+(Ease.hash(h+7)-.5)*.7)*Math.PI*2/BOULDERS+Ease.hash(sh.seed()+3)*Math.PI*2;
                r=BIG_NEAR+(RADIUS-BIG_EDGE-BIG_NEAR)*Math.sqrt(Ease.hash(h+11));
            }else{ang=Ease.hash(h+7)*Math.PI*2;r=PIT+.3+(RADIUS-.4-PIT-.3)*Math.sqrt(Ease.hash(h+11));}
            double x=c.x+Math.cos(ang)*r,z=c.z+Math.sin(ang)*r;
            if(Math.hypot(x-feet.x,z-feet.z)<SPARE+(big?BIG_SPARE:.3))continue;
            double size=big?BIG0+(BIG1-BIG0)*Ease.hash(h+13):SMALL0+(SMALL1-SMALL0)*Ease.hash(h+13);
            Vec3d away=new Vec3d(Math.cos(ang),0,Math.sin(ang)),side=new Vec3d(-away.z,0,away.x);
            double out=big?.25+.35*Ease.hash(h+19):.4+.7*Ease.hash(h+19);
            Vec3d drift=away.multiply(out).add(side.multiply((Ease.hash(h+23)-.5)*.6));
            if(big){
                if(!sh.clearOf(x+drift.x,z+drift.z,CLEAR_SIDE))continue;
                if(nearVictim(sh,x+drift.x,z+drift.z,size*.8+.9))continue;
            }
            double high=big?HIGH0+(HIGH1-HIGH0)*Ease.hash(h+17):LOW0+(LOW1-LOW0)*Ease.hash(h+17);
            float went=reaches(r)+.03f*(float)Ease.hash(h+29);if(big)went=Math.max(went,word);
            float rise=RISE0+(RISE1-RISE0)*(float)Ease.hash(h+31)+(big?.08f:0);
            float spin=big?30:150;
            float sy=(float)((Ease.hash(h+37)-.5)*2*spin),sx=(float)((Ease.hash(h+41)-.5)*1.4*spin),sz=(float)((Ease.hash(h+43)-.5)*spin);
            return new Piece(new Vec3d(x,sh.floor+size*.5,z),went,rise,high,drift,size,big,(float)(Ease.hash(h+47)*360),(float)(Ease.hash(h+53)*50-25),(float)(Ease.hash(h+59)*50-25),sy,sx,sz,h);
        }
        return null;
    }
    /** Whether one smash {@code sh} lifted stood within {@code reach} blocks (flat) of ({@code x}, {@code z}). */
    static boolean nearVictim(Shown sh,double x,double z,double reach){
        for(var v:DiamondBreak.victims().values())if(v.s==sh.s&&Math.hypot(v.x-x,v.z-z)<reach)return true;
        return false;
    }
    /**
     * The hanging's own clock for piece {@code p} at {@code t} (seconds since it went): slowing to a stop as the restoring
     * light grips it (CATCH), so it is caught where it hangs.
     */
    static float clock(Shown sh,Piece p,float t){
        if(caught(sh)&&t>CATCH)return CATCH-p.went+HOLD_TAU*(1-(float)Math.exp(-(t-CATCH)/HOLD_TAU));
        return t-p.went;
    }
    /** Where piece {@code p} hangs {@code a} seconds on its own clock: risen out of the ground, drifting a little higher and out, bobbing. */
    static Vec3d hung(Piece p,float a){
        float u=Math.max(0,Math.min(1,a/p.rise));
        double rose=1-Math.pow(1-u,3);
        double up=-p.size*.6+(p.high+p.size*.6)*rose;
        float hang=Math.max(0,a-p.rise);
        double higher=DRIFT*smooth(hang/2.4f);
        double bob=BOB*(p.big?1:1.6)*Math.sin(hang*Math.PI*2/BOB_PERIOD+Ease.hash(p.seed+61)*6.28)*smooth(hang/.6f);
        double out=.35*rose+.65*smooth(hang/2.6f);
        return p.home.add(p.drift.multiply(out)).add(0,up+higher+bob,0);
    }
    /** How a piece turns {@code a} seconds on its own clock at {@code rate} degrees a second: a little faster as it is torn out. */
    static float turned(float rate,float a){return rate*(a+.6f*(1-(float)Math.exp(-Math.max(0,a)/.18f)));}
    /** How a piece's turns go as it falls free: spinning down as the air takes it. */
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
    /**
     * (2.186.0) How strongly the restoring light wraps piece {@code p} {@code t} seconds in, before it is caught: none in
     * the ground, all of WRAP (the rim it is caught with) within WRAP_IN of leaving it, breathing a little after.
     */
    static float wrap(Piece p,float t){
        float in=Ease.smooth(t,p.went,p.went+WRAP_IN);
        return WRAP*in*(1-WRAP_BREATH*(.5f+.5f*(float)Math.sin(t*4.4f+Ease.hash(p.seed+67)*6.28)));
    }
    /**
     * How strongly the pieces' yellow lights the world round them {@code t} seconds in (0 to 1): a little (WRAP_LIGHT) as
     * they are torn out wrapped in it, all of it as they are caught ({@link #holdLight}); gone as the stand is, before the
     * ground was mended.
     */
    static float pieceGlow(Shown sh,float t){
        if(!sh.s.broke())return 0;
        float a=WRAP_LIGHT*Ease.smooth(t,BREAK+.05f,BREAK+.4f),gone=sh.gone();
        if(!sh.mends()&&!Float.isNaN(gone))a*=1-Ease.smooth(t,gone,gone+.15f);
        return Math.max(a,holdLight(sh,t));
    }
    /**
     * Where piece {@code p} hangs at {@code t}: rising, hanging, wrapped in the restoring light from the moment it is torn
     * out (2.186.0); caught by it (from CATCH on), its light brighter, trembling, rising a little as its fists come together.
     */
    static Placed at(Shown sh,Piece p,float t){
        float a=clock(sh,p,t);
        Vec3d pos=hung(p,a);
        float yaw=p.yaw+turned(p.spinY,a),pitch=p.pitch+turned(p.spinX,a),roll=p.roll+turned(p.spinZ,a);
        float rim=wrap(p,t),glint=WRAP_GLINT*Ease.smooth(t,p.went,p.went+WRAP_IN);
        if(caught(sh)&&t>=CATCH){
            float in=Ease.smooth(t,CATCH,CATCH+.12f),wait=Ease.unit(Math.min(t,RESTORE),CATCH,RESTORE);
            float tr=(.01f+.028f*wait)*in*(p.big?1.4f:1);
            double rise=WIND_RISE*Ease.smooth(Math.min(t,RESTORE),COCKED-.12f,COCKED+.04f);
            float ph=(float)Ease.hash(p.seed+59)*6.28f;
            pos=pos.add(tr*Math.sin(t*61+ph),tr*.8*Math.sin(t*53+ph*1.3)+rise,tr*Math.sin(t*67+ph*.7));
            float jit=tr*150*(float)Math.sin(t*59+ph);
            yaw+=jit;pitch+=jit*.6f;roll-=jit*.4f;
            rim+=(.85f+.15f*wait-rim)*in;glint+=(1-glint)*Ease.smooth(t,CATCH,CATCH+.05f);
        }
        return new Placed(pos,yaw,pitch,roll,p.size,rim,glint);
    }
    /** Where piece {@code p} is drawn {@code t} seconds into its smash (null: in the ground, gone back into it, or gone). */
    static Placed placed(Shown sh,Piece p,float t){
        if(p==null||t<p.went)return null;
        float gone=sh.gone();
        if(sh.mends()){
            if(t<RESTORE)return at(sh,p,t);
            // mended: back down into its place from where it hung, faster and faster, set straight as it goes; gone into the ground at SLAM
            float u=Ease.unit(t,RESTORE,SLAM);if(u>=1)return null;
            var held=at(sh,p,RESTORE);
            float w=(float)Math.pow(u,HOME_POW),k=1-w;
            Vec3d pos=held.at().lerp(p.home.add(0,-p.size*.15,0),w);
            return new Placed(pos,MathHelper.wrapDegrees(held.yaw())*k,MathHelper.wrapDegrees(held.pitch())*k,MathHelper.wrapDegrees(held.roll())*k,p.size*(1-.25*w),1,1);
        }
        if(Float.isNaN(gone)||t<gone)return at(sh,p,t);
        // (the stand gone before the crest reached it: never torn out)
        if(gone<p.went)return null;
        // never mended: it falls from where it hung as the stand was gone, bounces, shrinks away
        var held=at(sh,p,gone);
        float fall=t-gone,end=gone+FALL;
        if(t>=end+.35f)return null;
        double size=p.size*(1-Ease.smooth(t,end,end+.35f));
        Vec3d pos=FxSolids.flight(held.at(),Vec3d.ZERO,p.home.y,fall).add(0,size*.5-p.size*.5,0);
        float let=Ease.smooth(t,gone,gone+.15f),tumble=spun(p.spinY*.4f,fall);
        return new Placed(pos,held.yaw()+tumble,held.pitch()+tumble*.5f,held.roll()-tumble*.3f,size,held.rim()*(1-let),held.glint()*(1-let));
    }
    /** Where column {@code k} of smash {@code sh} rises from (null: no room for it out of its user's way). */
    static Vec3d column(Shown sh,int k){
        Vec3d c=sh.c(),feet=sh.feet();int seed=sh.seed()+520;
        for(int tries=0;tries<5;tries++){
            int h=seed+k*37+tries*101;
            double ang=(k+.5+(Ease.hash(h)-.5)*.6)*Math.PI*2/COLUMNS+Ease.hash(seed)*Math.PI*2,r=COLUMN_NEAR+(RADIUS-COLUMN_EDGE-COLUMN_NEAR)*Ease.hash(h+1);
            double x=c.x+Math.cos(ang)*r,z=c.z+Math.sin(ang)*r;
            if(Math.hypot(x-feet.x,z-feet.z)<3||!sh.clearOf(x,z,2.2))continue;
            return new Vec3d(x,sh.floor+.02,z);
        }
        return null;
    }
    /** When column {@code k} rises (seconds on the smash's clock). */
    static float columnAt(int k){return BREAK+.06f+.05f*k;}
    /** How strongly the columns show {@code t} seconds in: risen with the field, giving way as the restoring light comes. */
    static float columns(Shown sh,float t){return field(sh,t)*(1-Ease.smooth(t,CATCH-.15f,CATCH+.3f));}

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's smashes, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var sh:FRAME){
            field(m,sh);
            if(sh.body!=null){charge(m,sh);strike(m,sh);liftCharge(m,sh);mendCharge(m,sh);mendStrike(m,sh);}
            if(!sh.s.broke())continue;
            burst(m,sh);
            if(!m.light()){dust(m,sh);mist(m,sh);homeDust(m,sh);}
            sparks(m,sh);
            liftStreaks(m,sh);
            motes(m,sh);
            columns(m,sh);
            lightning(m,sh);
            victims(m,sh);
            pieceLight(m,sh);
            downpour(m,sh);
            home(m,sh);
            slammed(m,sh);
        }
    }
    /**
     * The field over its reach: the ground pale with it (pink, yellow in the restoring light), a ring of its light running
     * round its edge; while everything hangs, rings of its light running out over the ground again and again.
     */
    static void field(FxTex.Mesh m,Shown sh){
        float t=sh.t,f=field(sh,t);if(f<=.004f)return;
        float tn=tone(sh,t),breath=.85f+.15f*(float)Math.sin(t*5.2f);
        Vec3d g=sh.ground();int seed=sh.seed()+700;
        for(int c=0;c<2;c++){
            float w=c==0?1-tn:tn;if(w<=.01f)continue;var pal=c==0?PINK:RESTORE_LIGHT;
            FxMeshes.ring(m,g.add(0,.07,0),new Vec3d(1,0,0),new Vec3d(0,0,1),RADIUS-.45,RADIUS+.12,t*.5f,26,.55f*f*w*breath,Paint.flow(pal,1,1.15f).seed(seed+c),96);
            m.plane(g.add(0,.05,0),new Vec3d(RADIUS*1.08,0,0),new Vec3d(0,0,RADIUS*1.08),Shape.GLOW,light(pal,.16f*f*w*breath,1f));
        }
        if(!sh.s.broke())return;
        float hold=Ease.smooth(t,REARED-.2f,REARED+.2f);if(hold<=0)return;
        for(int k=0;k<3;k++){
            float u=((t-REARED+.2f)/1.1f+k/3f)%1f;
            double R=(1+(RADIUS-1)*Ease.out(u,0,1))/DiamondPunchFx.RING_B_FRONT;
            float a=.3f*f*hold*(1-u)*Ease.smooth(u,0,.08f);if(a<=.004f)continue;
            m.plane(g.add(0,.06,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,light(tn>.5f?RESTORE_LIGHT:PINK,a,.95f).seed(seed+5+k));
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
    /** While it holds everything up, reared up: the lifting light held in both its fists, throbbing. */
    static void liftCharge(FxTex.Mesh m,Shown sh){
        float t=sh.t,a=DiamondBreak.liftCharge(sh.s,t);if(a<=.004f)return;
        double sc=sh.body.scale();int seed=sh.seed()+451;
        for(int side=0;side<2;side++){
            Vec3d p=sh.fistAt(t,side);if(p==null)continue;
            float pulse=.5f+.5f*(float)Math.sin(t*11+side*2);
            m.sprite(p,(.3+.05*pulse)*sc,(side==0?-1:1)*t*1.4,Book.SWIRL,t*1.6f,light(PINK,.45f*a,1.15f).seed(seed+side));
            m.sprite(p,(.34+.06*pulse)*sc,0,Shape.GLOW,light(PINK,.36f*a,1.05f));
            m.sprite(p,(.22+.05*pulse)*sc,t*1.1+side,Shape.FLARE,light(PINK,.55f*a,1.4f).seed(seed+3+side));
        }
    }
    /** As its fists come together over its head again (yellow): the restoring light gathering in both, swelling, drawn in from the pieces it holds. */
    static void mendCharge(FxTex.Mesh m,Shown sh){
        float t=sh.t;if(t<WIND_FROM||t>=RESTORE+.01f)return;
        float a=DiamondBreak.mendCharge(sh.s,t);if(a<=.002f)return;
        double sc=sh.body.scale();int seed=sh.seed()+401;
        float build=Ease.smooth(t,WIND_FROM,COCKED_UNTIL),pulse=.5f+.5f*(float)Math.sin(t*40);
        Vec3d[] fists=new Vec3d[2];
        for(int side=0;side<2;side++){
            Vec3d p=sh.fistAt(t,side);fists[side]=p;if(p==null)continue;
            m.sprite(p,(.36+.26*build+.04*pulse)*sc,(side==0?-1:1)*t*1.6,Book.SWIRL,(t-WIND_FROM)*2.4f,light(RESTORE_LIGHT,.65f*a,1.1f+.35f*build).seed(seed+side));
            m.sprite(p,(.28+.18*build+.05*pulse)*sc,0,Shape.GLOW,light(RESTORE_LIGHT,.34f*a,1.05f));
            m.sprite(p,(.22+.24*build+.05*pulse)*sc,t*1.3+side,Shape.FLARE,light(RESTORE_LIGHT,.8f*a,1.5f).seed(seed+3+side));
        }
        // threads of the light drawn in from the pieces it holds to its fists
        for(int k=0;k<PIECES;k+=2){
            Vec3d to=fists[(k/2)%2];if(to==null)to=fists[0]==null?fists[1]:fists[0];if(to==null)break;
            var pc=piece(sh,k);var pl=placed(sh,pc,t);if(pl==null)continue;
            float born=CATCH+.03f+.3f*(float)Ease.hash(seed+k*7),u=(t-born)/.26f;if(u<0||u>=1)continue;
            Vec3d from=pl.at(),head=from.lerp(to,Ease.in(u,0,1)),tail=from.lerp(to,Math.max(0,Ease.in(u,0,1)-.2f));
            m.stretch(tail,head,.05*sc,Shape.SPARK,light(RESTORE_LIGHT,a*(float)Math.sin(Math.PI*u),1.4f).seed(seed+k));
        }
    }
    /** As it drives both fists down again: a yellow smear after each, worn away as they land. */
    static void mendStrike(FxTex.Mesh m,Shown sh){
        float t=sh.t,from=COCKED_UNTIL+.02f;if(t<from||t>RESTORE+.2f||!sh.mends())return;
        float a=Ease.smooth(t,from,from+.03f),wear=Ease.smooth(t,RESTORE-.005f,RESTORE+.17f);if(wear>=1||a<=0)return;
        double sc=sh.body.scale();int seed=sh.seed()+433;
        for(int side=0;side<2;side++){
            Vec3d start=sh.fistAt(COCKED_UNTIL,side),end=sh.fistAt(Math.min(t,RESTORE),side);if(start==null||end==null)continue;
            Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4)continue;
            Vec3d dir=along.normalize(),tail=start.add(along.multiply(.08)),head=end.add(dir.multiply(.1));
            m.stretch(tail,head,.32*sc,Shape.SMEAR,ink(RESTORE_LIGHT,.35f*a).worn(wear,.25f).seed(seed+side));
            m.stretch(tail,head,.32*sc,Shape.SMEAR,light(RESTORE_LIGHT,.85f*a,1.25f).worn(wear,.25f).seed(seed+side));
        }
    }
    /**
     * Where its fists land: a big burst playing out (inked), glints; the whole ground in its reach flashing as the field
     * takes hold; a ring and a ring of speed lines out along the ground with the crest, light streaks thrown up along the
     * cracks as the crest reaches them.
     */
    static void burst(FxTex.Mesh m,Shown sh){
        float t=sh.t,age=t-BREAK;if(age<-.01f||age>=1.2f)return;
        Vec3d g=sh.ground(),at=g.add(0,.35,0);int seed=sh.seed()+7;
        float la=Ease.smooth(age,-.006f,.012f);
        if(age<BURST){
            float life=Math.max(0,age)/BURST;double turn=Ease.hash(seed+5)*Math.PI*2;
            m.sprite(at,1.6,turn,Book.BURST,life,ink(PINK,.7f*la*near(m,at)).seed(seed));
            m.sprite(at,1.6,turn,Book.BURST,life,light(PINK,.92f*la*near(m,at),1.15f).seed(seed));
            float kick=la*(1-life)*(1-life)*near(m,at);
            m.sprite(at,1.1,turn*.3,Shape.FLARE,light(PINK,kick,1.6f).seed(seed+1));
            m.sprite(at,.6,turn*1.3+.7,Shape.FLARE_B,light(PINK,kick,1.8f).seed(seed+2));
            m.sprite(at,2.0,0,Shape.GLOW,light(PINK,.42f*la*(1-life),1.05f));
        }
        // the field taking hold: the whole ground in its reach flashing, a glow over it
        float flash=Ease.smooth(age,0,.04f)*(float)Math.exp(-Math.max(0,age-.04f)/.22f);
        if(flash>.01f){
            double R=RADIUS*1.1;
            m.plane(g.add(0,.08,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.GLOW,light(PINK,.4f*flash,1.25f));
            Vec3d mid=g.add(0,2.2,0);
            m.sprite(mid,4.2,0,Shape.GLOW,light(PINK,.28f*flash*near(m,mid),1.1f));
        }
        // a ring out along the ground with the crest, a softer one after it, a ring of speed lines
        float run=(float)(RADIUS/CREST),crest=Ease.unit(age,0,run);
        double R=(.3+(RADIUS-.3)*crest)/DiamondPunchFx.RING_B_FRONT;
        float fade=1-Ease.smooth(age,run*.7f,run+.25f);
        if(fade>0){
            m.plane(g.add(0,.06,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(PINK,.7f*la*fade,.95f).worn(Ease.smooth(crest,.5f,1),.2f).seed(seed+3));
            double R2=R*.8;
            m.plane(g.add(0,.05,0),new Vec3d(R2,0,0),new Vec3d(0,0,R2),Shape.RING_SOFT,light(PINK,.4f*la*fade,.9f).seed(seed+4));
        }
        float ll=Math.min(1,Math.max(0,age)/.35f);double RL=1.2+(RADIUS-.6)*Ease.out(ll,0,1);
        if(ll<1)m.plane(g.add(0,.07,0),new Vec3d(RL,0,0),new Vec3d(0,0,RL),Shape.RING_LINES,light(PINK,.55f*la*(1-ll),.9f).seed(seed+6));
        // streaks of light thrown up along each crack as the crest runs out over it
        for(int k=0;k<CRACKS;k++){
            Vec3d dir=crackWay(sh,k);double len=crackLength(sh,k);
            for(int j=0;j<4;j++){
                double d=.8+(len-.8)*(j+.5)/4;float at2=reaches(d),u=(t-at2)/.35f;if(u<0||u>=1)continue;
                Vec3d q=g.add(dir.multiply(d)).add(0,.1,0);
                double h=(.6+1.2*Ease.hash(seed+k*11+j))*Ease.out(u,0,.6f);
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
        puffs(m,sh,BREAK,1.2,RADIUS+.4,DUST,.9,sh.seed()+71,.62f);
    }
    /** Home: dust blown out along the ground as everything crashes down into it. */
    static void homeDust(FxTex.Mesh m,Shown sh){
        if(!sh.mends())return;
        float age=sh.t-SLAM;if(age<0||age>1.6f)return;
        puffs(m,sh,SLAM,1.5,RADIUS+1.2,HOME_DUST,1.1,sh.seed()+83,.72f);
    }
    /** A ring of dust out over the ground from {@code at} seconds on its clock, from {@code r0} to {@code r1} blocks out. */
    static void puffs(FxTex.Mesh m,Shown sh,float at0,double r0,double r1,int n,double size,int seed,float alpha){
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        FxLib.dustRing(sh.ground(),sh.t,at0,r0,r1,n,size,at,cells,seed);
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=HeavyPunchFx.grey(day);Vec3d feet=sh.feet();
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];
            double half=c[0]/(.3+.35*Ease.out(u,0,.5f))*.82;
            Vec3d q=at.get(i);
            if(Math.hypot(q.x-feet.x,q.z-feet.z)<SPARE)continue;
            float a=alpha*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1))*near(m,q);
            HeavyPunchFx.puff(m,q.add(0,half*.3-.15,0),half,a,Math.min(1,u*1.2f),(int)c[4],tint,1,FxTex.Palette.DUST);
        }
    }
    /**
     * While everything hangs: a pale low mist over the ground, puffs lying and breaking up, born again and again (in the
     * pale lilac of MIST, a little pink; a little yellow in the restoring light), lit by the day.
     */
    static void mist(FxTex.Mesh m,Shown sh){
        float t=sh.t,f=field(sh,t);if(f<=.01f||t<BREAK)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        float day=(float)(.35+.65*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8))),tn=tone(sh,t);
        int r=Math.round(255*day),gr=Math.round((222+(242-222)*tn)*day),b=Math.round((240+(196-240)*tn)*day);
        int tint=r<<16|gr<<8|b;
        Vec3d c=sh.c(),feet=sh.feet();int seed=sh.seed()+800;
        float in=Ease.smooth(t,BREAK+.05f,BREAK+.6f);
        for(int k=0;k<MISTS;k++){
            int sd=seed+k*41;float period=MIST_LIFE*(.85f+.3f*(float)Ease.hash(sd));
            float since=t-BREAK+period*(float)Ease.hash(sd+1);int cycle=(int)Math.floor(since/period);float u=since/period-cycle;
            int cs=sd+cycle*977;
            double ang=Ease.hash(cs+3)*Math.PI*2,rad=1.8+(RADIUS+.2-1.8)*Math.sqrt(Ease.hash(cs+5));
            double x=c.x+Math.cos(ang)*rad,z=c.z+Math.sin(ang)*rad;
            if(Math.hypot(x-feet.x,z-feet.z)<2.2)continue;
            double half=1.0+.6*Ease.hash(cs+7);
            Vec3d q=new Vec3d(x,sh.floor+half*.35+.25*u,z);
            float a=.34f*f*in*near(m,q);if(a<=.004f)continue;
            HeavyPunchFx.puff(m,q,half,a,u,cs,tint,1,FxTex.Palette.MIST);
        }
    }
    /** Sparks out of where its fists land, thrown up and out, slowed by the air, falling, bouncing on the ground. */
    static void sparks(FxTex.Mesh m,Shown sh){
        if(!m.light())return;
        float age=sh.t-BREAK;if(age<0||age>=SPARKS)return;
        Vec3d g=sh.ground(),at=g.add(0,.3,0);int seed=sh.seed()+57;
        for(int k=0;k<24;k++){
            int sd=seed+k*17;float life=.45f+.4f*(float)Ease.hash(sd+51);if(age>=life)continue;
            double az=Ease.hash(sd+53)*Math.PI*2,el=.5+.9*Ease.hash(sd+57),speed=3.4+4.6*Ease.hash(sd+59);
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            HeavyPunchFx.spark(m,FxToss.over(at,d.multiply(speed),3.0,17,g.y+.03,.36,.6),age,life,PINK,Ease.smooth(age,0,.01f),sd,.045);
        }
    }
    /** As the field takes hold: streaks of the light shooting up out of the ground all over its reach as the crest passes. */
    static void liftStreaks(FxTex.Mesh m,Shown sh){
        if(!m.light())return;
        float t=sh.t;if(t<BREAK||t>BREAK+1.2f)return;
        Vec3d c=sh.c();int seed=sh.seed()+300;
        for(int k=0;k<STREAKS;k++){
            int sd=seed+k*19;
            double ang=Ease.hash(sd)*Math.PI*2,r=.8+(RADIUS-.4-.8)*Math.sqrt(Ease.hash(sd+1));
            float born=reaches(r)+.14f*(float)Ease.hash(sd+2),life=.42f+.28f*(float)Ease.hash(sd+3),u=(t-born)/life;if(u<0||u>=1)continue;
            Vec3d foot=new Vec3d(c.x+Math.cos(ang)*r,sh.floor+.05,c.z+Math.sin(ang)*r);
            double top=4.5+6*Ease.hash(sd+4),head=top*Ease.out(u,0,.75f),len=(1.4+1.6*Ease.hash(sd+5))*(1-.5*u);
            Vec3d h=foot.add(0,head,0),tl=foot.add(0,Math.max(0,head-len),0);
            float a=.85f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.5f,1))*near(m,h)*near(m,tl);if(a<=.004f)continue;
            m.stretch(tl,h,.045+.04*Ease.hash(sd+6),k%2==0?Shape.STREAK:Shape.STREAK_B,light(PINK,a,1.4f).seed(sd));
        }
    }
    /** While everything hangs: motes of the light falling upward off the ground all over its reach, born again and again. */
    static void motes(FxTex.Mesh m,Shown sh){
        if(!m.light())return;
        float t=sh.t,f=field(sh,t);if(f<=.01f||t<BREAK+.1f)return;
        float tn=tone(sh,t),in=Ease.smooth(t,BREAK+.1f,BREAK+.5f);
        Vec3d c=sh.c();int seed=sh.seed()+333;
        for(int k=0;k<MOTES;k++){
            int sd=seed+k*23;float period=1.5f+1.1f*(float)Ease.hash(sd);
            float since=t-BREAK+period*(float)Ease.hash(sd+1);int cycle=(int)Math.floor(since/period);float u=since/period-cycle;
            int cs=sd+cycle*131;
            double ang=Ease.hash(cs+3)*Math.PI*2,r=.6+(RADIUS-.5)*Math.sqrt(Ease.hash(cs+5));
            double top=2+3.5*Ease.hash(cs+7),sway=.18*Math.sin(u*6+k);
            Vec3d q=new Vec3d(c.x+Math.cos(ang)*r+sway,sh.floor+.15+top*u,c.z+Math.sin(ang)*r);
            float a=.7f*f*in*(float)Math.sin(Math.PI*u)*near(m,q);if(a<=.004f)continue;
            double len=.22+.2*Ease.hash(cs+9);
            if(tn<1)m.stretch(q.add(0,-len,0),q,.035,Shape.SPARK,light(PINK,a*(1-tn),1.45f).seed(cs));
            if(tn>0)m.stretch(q.add(0,-len,0),q,.035,Shape.SPARK,light(RESTORE_LIGHT,a*tn,1.45f).seed(cs));
        }
    }
    /**
     * While everything hangs: pink columns of the light rising out of the ground round its reach, their light running up
     * them (a cone of flowing light, a core, a glow at the foot, light rising inside); they give way as the restoring
     * light comes.
     */
    static void columns(FxTex.Mesh m,Shown sh){
        if(!m.light())return;
        float t=sh.t,show=columns(sh,t);if(show<=.004f||t<BREAK)return;
        int seed=sh.seed()+520;
        for(int k=0;k<COLUMNS;k++){
            Vec3d foot=column(sh,k);if(foot==null)continue;
            float born=columnAt(k),grow=Ease.out(t,born,born+.32f);if(grow<=0)continue;
            double high=(COLUMN_HIGH0+(COLUMN_HIGH1-COLUMN_HIGH0)*Ease.hash(seed+k*5))*grow;
            float a=show*Ease.smooth(t,born,born+.12f)*(.85f+.15f*(float)Math.sin(t*6.3+k*1.7));if(a<=.004f)continue;
            FxMeshes.cone(m,foot,new Vec3d(0,1,0),high,.62,.38,t*1.5f+k*.37f,.9f*a,Paint.flow(PINK,1,1.15f).seed(seed+k),10,16);
            m.stretch(foot,foot.add(0,high,0),.2,Shape.STREAK,light(PINK,.42f*a*near(m,foot.add(0,1.6,0)),1.3f).seed(seed+k*3));
            m.plane(foot.add(0,.05,0),new Vec3d(1.3,0,0),new Vec3d(0,0,1.3),Shape.GLOW,light(PINK,.35f*a,1.05f));
            for(int j=0;j<4;j++){
                float u=(t*.85f+j*.25f+(float)Ease.hash(seed+k*11+j))%1f;
                Vec3d q=foot.add(0,high*u,0);
                m.stretch(q.add(0,-.7,0),q,.07,Shape.STREAK_B,light(PINK,.6f*a*(float)Math.sin(Math.PI*u)*near(m,q),1.45f).seed(seed+k*13+j));
            }
        }
    }
    /**
     * Pink lightning: from the ground up to each boulder as it is torn out; while they hang, bolts leaping between the
     * boulders and from the ground to them, each for a moment (a fifteenth of a second), flickering.
     */
    static void lightning(FxTex.Mesh m,Shown sh){
        if(!m.light())return;
        float t=sh.t;if(t<BREAK)return;
        int seed=sh.seed()+611,slot=(int)Math.floor(t*15);double floor=sh.floor;
        for(int k=0;k<BOULDERS;k++){
            var pc=piece(sh,k);if(pc==null)continue;
            float u=(t-pc.went())/.42f;if(u<0||u>=1)continue;
            var pl=placed(sh,pc,t);if(pl==null)continue;
            Vec3d foot=new Vec3d(pc.home().x+(Ease.hash(seed+k+slot*7)-.5)*1.2,floor+.05,pc.home().z+(Ease.hash(seed+k*3+slot*5)-.5)*1.2);
            float a=.9f*(1-u)*near(m,pl.at())*near(m,foot)*seenNow(sh,k);if(a<=.004f)continue;
            m.stretch(foot,pl.at(),.22,BOLTS[Math.floorMod(slot+k,3)],light(PINK,a,1.55f).seed(seed+k*31+slot));
        }
        float hang=field(sh,t)*(1-Ease.smooth(t,CATCH-.1f,CATCH+.2f))*Ease.smooth(t,REARED-.1f,REARED+.15f);
        if(hang<=.01f)return;
        float within=t*15-slot;
        for(int j=0;j<3;j++){
            int sd=seed+slot*53+j*17;if(Ease.hash(sd)>.55)continue;
            int a1=(int)(Ease.hash(sd+1)*BOULDERS),a2=(int)(Ease.hash(sd+2)*BOULDERS);
            var p1=placed(sh,piece(sh,a1),t);if(p1==null)continue;
            Vec3d to;float seen=seenNow(sh,a1);
            if(a2!=a1&&Ease.hash(sd+3)<.6){var p2=placed(sh,piece(sh,a2),t);if(p2==null||p2.at().distanceTo(p1.at())>7.5)continue;to=p2.at();seen=Math.min(seen,seenNow(sh,a2));}
            else to=new Vec3d(p1.at().x+(Ease.hash(sd+4)-.5)*2,floor+.05,p1.at().z+(Ease.hash(sd+5)-.5)*2);
            float a=.85f*hang*(1-within*.6f)*near(m,p1.at())*near(m,to)*seen;if(a<=.004f)continue;
            m.stretch(p1.at(),to,.16+.04*Ease.hash(sd+6),BOLTS[Math.floorMod(sd,3)],light(PINK,a,1.55f).seed(sd));
        }
    }
    /** Under each one it reached: as it lifts them (a guard's blue on one a guard took), and while it holds them up. */
    static void victims(FxTex.Mesh m,Shown sh){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        float t=sh.t,from=sh.s.thrownAt(t);if(Float.isNaN(from)||t<from)return;
        float age=t-from,tn=tone(sh,t);
        for(int i=0;i<sh.s.reached.length;i++){
            var e=mc.world.getEntityById(sh.s.reached[i]) instanceof LivingEntity l?l:null;if(e==null)continue;
            boolean guard=sh.s.did[i]!=CrazyDiamondBreak.STRUCK;
            // (where their body is drawn: the game has others' bodies some ticks behind, DiamondBreak.offset)
            Vec3d feet=DiamondBreak.drawn(e,delta);int seed=sh.seed()+e.getId()*13;
            if(guard){if(age<.6f)guarded(m,sh,e,feet,age,seed);continue;}
            var v=DiamondBreak.victims().get(e.getId());
            double floor=v!=null&&v.s==sh.s?v.y:FxSolids.groundY(mc.world,feet.add(0,.3,0));
            if(age<.6f)torn(m,sh,e,feet,floor,age,seed);
            held(m,sh,e,feet,floor,t,from,tn,seed);
        }
    }
    /** One a guard took: the guard's blue burst where the blow met it, the size of the struck's, and sparks off to the sides. */
    static void guarded(FxTex.Mesh m,Shown sh,LivingEntity e,Vec3d feet,float age,int seed){
        float life=age/.6f,la=Ease.smooth(age,0,.015f),kick=la*(1-life)*(1-life);
        Vec3d mid=feet.add(0,e.getHeight()*.55,0).add(sh.c().subtract(feet).multiply(1,0,1).normalize().multiply(.3));
        float n=near(m,mid);
        m.sprite(mid,1.0,Ease.hash(seed+2)*6,Book.BURST,life,light(GUARD_BLUE,.85f*la*n,1.2f).seed(seed+2));
        m.sprite(mid,.85,Ease.hash(seed)*6,Shape.FLARE,light(GUARD_BLUE,kick*n,1.6f).seed(seed));
        m.sprite(mid,1.0,0,Shape.GLOW,light(GUARD_BLUE,.45f*kick*n,1.05f));
        if(!m.light())return;
        var world=MinecraftClient.getInstance().world;
        Vec3d out=mid.subtract(sh.c()).multiply(1,0,1);out=out.lengthSquared()<1e-6?new Vec3d(1,0,0):out.normalize();
        Vec3d side=new Vec3d(-out.z,0,out.x);double floor=FxSolids.groundY(world,feet.add(0,.3,0));
        for(int k=0;k<8;k++){
            int sd=seed+k*23;float sl=.3f+.25f*(float)Ease.hash(sd+5);if(age>=sl)continue;
            double sign=k%2==0?1:-1,up=.15+.45*Ease.hash(sd+7),speed=3+3*Ease.hash(sd+9);
            Vec3d d=side.multiply(sign).add(out.multiply(.35*(Ease.hash(sd+11)-.3))).add(0,up,0).normalize();
            HeavyPunchFx.spark(m,FxToss.over(mid,d.multiply(speed),3.0,17,floor+.03,.36,.6),age,sl,GUARD_BLUE,la,sd,.04);
        }
    }
    /** One it lifts, as the ground takes hold of them: a burst out of the ground under them and light streaking up after them. */
    static void torn(FxTex.Mesh m,Shown sh,LivingEntity e,Vec3d feet,double floor,float age,int seed){
        float life=age/.6f,la=Ease.smooth(age,0,.015f),kick=la*(1-life)*(1-life);
        Vec3d under=new Vec3d(feet.x,floor,feet.z).add(0,.15,0);
        m.sprite(under,.95,Ease.hash(seed)*6,Book.BURST,life,light(PINK,.85f*la*near(m,under),1.15f).seed(seed));
        m.sprite(under,.65,Ease.hash(seed+1)*6,Shape.FLARE,light(PINK,kick*near(m,under),1.6f).seed(seed+1));
        Vec3d body=feet.add(0,e.getHeight()*.3,0);
        for(int k=0;k<5;k++){
            double ang=k*Math.PI*.4+Ease.hash(seed+k*5)*.8,rad=e.getWidth()*.5+.1;
            Vec3d q=new Vec3d(under.x+Math.cos(ang)*rad,under.y,under.z+Math.sin(ang)*rad);
            Vec3d top=new Vec3d(q.x,Math.max(q.y+.3,body.y),q.z);
            m.stretch(q,top,.05,k%2==0?Shape.STREAK:Shape.STREAK_B,light(PINK,.75f*la*(1-life)*near(m,top),1.3f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+k*9));
        }
    }
    /**
     * One it holds up: a beam of the light from the ground up to their feet, a glow round them and on the ground under
     * them, motes running up the beam (pink, yellow in the restoring light), until they are let go of or yanked down.
     */
    static void held(FxTex.Mesh m,Shown sh,LivingEntity e,Vec3d feet,double floor,float t,float from,float tn,int seed){
        float end=sh.s.easeFrom(e.getId(),t);
        float a=Ease.smooth(t,from+.08f,from+.35f)*(1-Ease.smooth(t,end,end+.15f));if(a<=.004f)return;
        double h=e.getHeight();float breath=.85f+.15f*(float)Math.sin(t*6+seed);
        Vec3d base=new Vec3d(feet.x,floor+.04,feet.z),mid=feet.add(0,h*.5,0);
        for(int c=0;c<2;c++){
            float w=c==0?1-tn:tn;if(w<=.01f)continue;var pal=c==0?PINK:RESTORE_LIGHT;
            if(feet.y-base.y>.4)m.stretch(base,feet.add(0,.15,0),.16,Shape.STREAK,light(pal,.38f*a*w*breath*near(m,feet),1.3f).seed(seed+c));
            m.sprite(mid,h*.75,0,Shape.GLOW,light(pal,.18f*a*w*breath*near(m,mid),1.05f));
            m.plane(base,new Vec3d(1.1,0,0),new Vec3d(0,0,1.1),Shape.GLOW,light(pal,.32f*a*w,1f));
        }
        if(!m.light()||feet.y-base.y<=.4)return;
        for(int j=0;j<3;j++){
            float u=(t*1.25f+j/3f+(float)Ease.hash(seed+j*7))%1f;
            Vec3d q=base.lerp(feet,u).add((Ease.hash(seed+j*11)-.5)*.5,0,(Ease.hash(seed+j*13)-.5)*.5);
            m.stretch(q.add(0,-.25,0),q,.04,Shape.SPARK,light(tn>.5f?RESTORE_LIGHT:PINK,.6f*a*(float)Math.sin(Math.PI*u)*near(m,q),1.45f).seed(seed+j*17));
        }
    }
    /**
     * The restoring light on the pieces: a glint on each and a glow round the boulders from the moment they are torn out
     * (2.186.0: until then only once they were caught), brighter as they are caught; as each flies home a streak of the
     * light after it.
     */
    static void pieceLight(FxTex.Mesh m,Shown sh){
        float t=sh.t;if(t>=SLAM+.05f)return;
        int seed=sh.seed()+211;
        for(int k=0;k<PIECES;k++){
            if(k>=BOULDERS&&k%2==1)continue;
            var pc=piece(sh,k);var pl=placed(sh,pc,t);if(pl==null)continue;
            // (2.183.0) none as the boulder is seen through, as its rim: a glowing glass box over the screen otherwise
            float tw=.6f+.4f*(float)Math.sin(t*29+k*1.7f),a=pl.glint()*near(m,pl.at())*glowing(seenNow(sh,k));if(a<=.003f)continue;
            m.sprite(pl.at(),pl.size()*.9,t*1.6+k,Shape.FLARE_B,light(RESTORE_LIGHT,.55f*a*tw,1.6f).seed(seed+k));
            if(pc.big())m.sprite(pl.at(),pl.size()*1.7,0,Shape.GLOW,light(RESTORE_LIGHT,.2f*a,1.05f));
            if(sh.mends()&&t>=RESTORE){
                // flying home: a streak of the light from where it hung
                var held=placed(sh,pc,RESTORE-.001f);if(held==null)continue;
                Vec3d tail=held.at().lerp(pl.at(),.35);
                if(tail.squaredDistanceTo(pl.at())>.01)m.stretch(tail,pl.at(),pl.size()*.32,Shape.STREAK,light(RESTORE_LIGHT,.85f*a,1.4f).seed(seed+k*3));
            }
        }
    }
    /** As it is mended: streaks of the restoring light pouring down out of the sky all over its reach, splashing where they meet the ground. */
    static void downpour(FxTex.Mesh m,Shown sh){
        if(!m.light()||!sh.mends())return;
        float t=sh.t;if(t<RESTORE-.08f||t>SLAM+.3f)return;
        Vec3d c=sh.c();int seed=sh.seed()+1201;
        for(int k=0;k<POUR;k++){
            int sd=seed+k*29;
            double ang=Ease.hash(sd)*Math.PI*2,r=.5+(RADIUS-.3-.5)*Math.sqrt(Ease.hash(sd+1));
            Vec3d foot=new Vec3d(c.x+Math.cos(ang)*r,sh.floor+.05,c.z+Math.sin(ang)*r);
            double top=7+5*Ease.hash(sd+2),speed=75+30*Ease.hash(sd+3),len=2.2+1.8*Ease.hash(sd+4);
            float born=RESTORE-.07f+.11f*(float)Ease.hash(sd+5),age=t-born;if(age<0)continue;
            double head=top-speed*age;float landed=(float)(-head/speed);
            if(landed>.14f)continue;
            double hy=Math.max(0,head),ty=Math.min(top,hy+len*(1-Ease.smooth(landed,0,.12f)));
            Vec3d h=foot.add(0,hy,0),tl=foot.add(0,ty,0);
            float a=.85f*Ease.smooth(age,0,.02f)*(1-Ease.smooth(landed,0,.12f))*near(m,h)*near(m,tl);
            if(a>.004f&&ty-hy>.05)m.stretch(tl,h,.05+.04*Ease.hash(sd+6),k%2==0?Shape.STREAK:Shape.STREAK_B,light(RESTORE_LIGHT,a,1.4f).seed(sd));
            if(landed>=0)m.sprite(foot.add(0,.12,0),.22*(1+landed*4),Ease.hash(sd+7)*6,Shape.FLARE_B,light(RESTORE_LIGHT,.7f*(1-landed/.14f)*near(m,foot),1.6f).seed(sd+1));
        }
    }
    /** Mended, home: a flash where its fists land, rings of the light out along the ground, a ring of speed lines, a column of it, glints rising all over the ground. */
    static void home(FxTex.Mesh m,Shown sh){
        if(!sh.mends())return;
        float age=sh.t-SLAM;if(age<-.02f||age>=SNAP)return;
        float a0=Math.max(0,age),life=a0/SNAP,la=Ease.smooth(age,-.015f,.01f),kick=la*(1-life)*(1-life);
        Vec3d g=sh.ground(),at=g.add(0,.08,0);int seed=sh.seed()+91;
        Vec3d up=at.add(0,.5,0);
        m.sprite(up,1.6,Ease.hash(seed)*6,Shape.FLARE,light(RESTORE_LIGHT,kick*near(m,up),1.75f).seed(seed));
        m.sprite(up,.9,Ease.hash(seed+1)*6+.4,Shape.FLARE_B,light(RESTORE_LIGHT,kick*near(m,up),1.9f).seed(seed+1));
        m.sprite(at.add(0,.6,0),2.6,0,Shape.GLOW,light(RESTORE_LIGHT,.45f*la*(1-life),1.1f));
        double R=(.4+(RADIUS+1)*Ease.out(life,0,.7f))/DiamondPunchFx.RING_B_FRONT;
        m.plane(at,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(RESTORE_LIGHT,.65f*la*(1-life),.85f).worn(Ease.smooth(life,.35f,1),.2f).seed(seed+2));
        float lq=Math.min(1,life*1.6f);double R2=(.3+RADIUS*.8*Ease.out(lq,0,1))/DiamondPunchFx.RING_B_FRONT;
        m.plane(at.add(0,.02,0),new Vec3d(R2,0,0),new Vec3d(0,0,R2),Shape.RING,light(RESTORE_LIGHT,.45f*la*(1-lq),.85f).seed(seed+4));
        float ll=Math.min(1,life*2.2f);double RL=1.2+(RADIUS-.2)*Ease.out(ll,0,1);
        m.plane(at.add(0,.03,0),new Vec3d(RL,0,0),new Vec3d(0,0,RL),Shape.RING_LINES,light(RESTORE_LIGHT,.5f*la*(1-ll),.85f).seed(seed+6));
        float cl=Math.min(1,a0/.32f);
        if(cl<1)m.stretch(at,at.add(0,.5+4.2*Ease.out(cl,0,1),0),.34*(1-cl*.6),Shape.STREAK,light(RESTORE_LIGHT,.85f*la*(1-cl)*(1-cl),1.3f).seed(seed+8));
        // glints rising all over the mended ground
        for(int k=0;k<GLINTS;k++){
            float born=.36f/GLINTS*k,u=(age-born)/(.5f+.22f*(float)Ease.hash(seed+k*3));if(u<0||u>=1)continue;
            double az=Ease.hash(seed+k*5)*Math.PI*2,r=.4+(RADIUS-.6)*Math.sqrt(Ease.hash(seed+k*7));
            Vec3d q=at.add(Math.cos(az)*r,.1+1.8*Ease.out(u,0,1),Math.sin(az)*r);
            m.sprite(q,.11+.05*(1-u),u*3+k,Shape.FLARE_B,light(RESTORE_LIGHT,(1-u)*(1-u)*la*near(m,q),1.6f).seed(seed+k*11));
        }
    }
    /** Whom the mending slams: the light streaking down after them as they are yanked, a burst of it under them as they strike the ground. */
    static void slammed(FxTex.Mesh m,Shown sh){
        var mc=MinecraftClient.getInstance();if(mc.world==null||!sh.mends())return;
        // (as their bodies are seen: from the mending's word)
        float t=sh.t,yank=sh.s.yankAt(t);if(Float.isNaN(yank))return;
        float strike=sh.s.strikeAt(t);if(t<yank||t>=strike+.6f)return;
        for(int id:sh.s.slammed){
            var e=mc.world.getEntityById(id) instanceof LivingEntity l?l:null;if(e==null)continue;
            Vec3d feet=DiamondBreak.drawn(e,delta);int seed=sh.seed()+id*29;
            if(t<strike+.04f){
                float a=Ease.smooth(t,yank,yank+.02f);
                Vec3d top=feet.add(0,e.getHeight()+1.2,0),bot=feet.add(0,e.getHeight()*.4,0);
                m.stretch(top,bot,.18,Shape.STREAK,light(RESTORE_LIGHT,.85f*a*near(m,bot),1.35f).seed(seed));
                continue;
            }
            float age=t-strike-.04f,life=age/.56f,la=Ease.smooth(age,0,.015f),kick=la*(1-life)*(1-life);
            double floor=FxSolids.groundY(mc.world,feet.add(0,.3,0));
            Vec3d under=new Vec3d(feet.x,Math.min(floor,feet.y),feet.z).add(0,.12,0);
            m.sprite(under,1.0,Ease.hash(seed)*6,Book.BURST,life,light(RESTORE_LIGHT,.85f*la*near(m,under),1.2f).seed(seed));
            m.sprite(under.add(0,.3,0),.65,Ease.hash(seed+1)*6,Shape.FLARE,light(RESTORE_LIGHT,kick*near(m,under),1.7f).seed(seed+1));
            double R=(.3+1.8*Ease.out(life,0,.7f))/DiamondPunchFx.RING_B_FRONT;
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
    static double crackLength(Shown sh,int k){return CRACK_SHORT+(RADIUS-.8-CRACK_SHORT)*Ease.hash(sh.seed()+k*43);}
    /** The shortest a crack runs (blocks; the longest, to .8 short of the edge). */
    static final double CRACK_SHORT=2.6;

    // ───────────────────────────── the solids ─────────────────────────────

    /**
     * The broken ground: the crest heaving the blocks it passes, the blocks it leaves broken (tipped, a little raised),
     * held a little up while everything hangs, slammed back as it is mended; the boulders and chips torn out of it,
     * hanging, caught, flown home (their rims in the restoring light).
     */
    static void solids(FxSolids s){
        var mc=MinecraftClient.getInstance();
        // (2.183.0) this client's camera and the body it follows (third person), for the boulders between them
        var camera=mc.gameRenderer.getCamera();Vec3d c=camera.getPos(),b=null;
        if(camera.isThirdPerson()&&camera.getFocusedEntity()!=null){var who=camera.getFocusedEntity();b=who.getLerpedPos(delta).add(0,who.getHeight()*.55,0);}
        double now=mc.world==null?0:mc.world.getTime()+delta;
        for(var sh:FRAME){
            if(!sh.s.broke())continue;
            float t=sh.t;
            ground(s,sh,t);
            for(int k=0;k<PIECES;k++){
                var pc=piece(sh,k);var pl=placed(sh,pc,t);if(pl==null)continue;
                var block=s.ground(pc.home().add(0,-pc.size()*.5-.3,0));if(block==null)continue;
                draw(s,block,pc,pl,pc.big()?shown(sh,k,pl,c,b,now):1);
            }
        }
        if(SEEN.size()>BOULDERS*6)SEEN.keySet().removeIf(key->FRAME.stream().noneMatch(sh->sh.s.start==Math.floorDiv(key,64)));
    }
    /**
     * Piece {@code p} where it is placed: a chunk of its block (a boulder a few lumps of it, turned with it), rimmed in the
     * restoring light; as solid as {@code seen} (below 1: seen through, its rim the fainter).
     */
    static void draw(FxSolids s,BlockState block,Piece p,Placed pl,float seen){
        float rim=rimOf(pl.rim(),seen),spread=p.big()?.45f:1f;
        s.chunk(block,pl.at(),pl.size(),pl.yaw(),pl.pitch(),pl.roll(),seen);
        if(rim>.004f)s.rim(pl.at(),pl.size(),pl.yaw(),pl.pitch(),pl.roll(),RIM,rim,RIM_TINT,spread);
        if(!p.big())return;
        Quaternionf q=new Quaternionf().rotateY((float)Math.toRadians(pl.yaw())).rotateX((float)Math.toRadians(pl.pitch())).rotateZ((float)Math.toRadians(pl.roll()));
        for(int i=0;i<LUMPS.length;i++){
            double[] l=LUMPS[i];
            Vector3f o=new Vector3f((float)(l[0]*pl.size()),(float)(l[1]*pl.size()),(float)(l[2]*pl.size()));q.transform(o);
            Vec3d at=pl.at().add(o.x,o.y,o.z);double size=pl.size()*l[3];
            float y=pl.yaw()+17*(i+1),pi=pl.pitch()-11*(i+1),r=pl.roll()+23*(i+1);
            s.chunk(block,at,size,y,pi,r,seen);
            if(rim>.004f)s.rim(at,size,y,pi,r,RIM,rim,RIM_TINT,spread);
        }
    }

    // ───────────────────────────── seen through ─────────────────────────────

    /**
     * How strong the rim of a piece drawn as solid as {@code seen} is, its light {@code rim} (0 to 1): none at all as seen
     * through as boulders go. A see-through chunk writes no depth, so its rim's far shells show through it whole, a
     * yellow wash the size of the boulder (the second film: one by a lifted one's lens filled a third of their screen),
     * where a solid one shows only their edge round it.
     */
    static float rimOf(float rim,float seen){return .85f*rim*glowing(seen);}
    /**
     * How much of the light on a boulder drawn as solid as {@code seen} shows (its rim, its glint and glow): all of it
     * solid, none as seen through as boulders go, the square of how solid it is between (so a half seen-through one
     * is faint): its glint by the lens otherwise a sun over the screen.
     */
    static float glowing(float seen){float solid=Math.max(0,Math.min(1,(seen-SEE_MIN)/(1-SEE_MIN)));return solid*solid;}

    /**
     * (2.183.0) A boulder hanging between this client's camera and the body it follows (third person), or close by the
     * lens, is drawn see-through, down to {@link #SEE_MIN} (as Gold Experience's tree is, GoldTreeGrowth.opacity): the
     * first film of one it lifted showed a boulder over half the screen, between their camera and them, all the while they
     * hung. A boulder (its middle lump and the lumps round it) reaches about {@link #SEE_BODY} of its size from its middle;
     * from the line between the camera and that body it is seen through within {@link #SEE_R} blocks more of it, all of it
     * again over {@link #SEE_EDGE} more, if it hangs at least {@link #SEE_AHEAD} blocks before that body (beyond it, it hides
     * nothing of it); from the lens itself within {@link #SEE_NEAR}, solid again over {@link #SEE_NEAR_EDGE} more.
     */
    static final float SEE_MIN=GoldTreeGrowth.SEE_MIN;
    static final double SEE_BODY=.85,SEE_R=.3,SEE_EDGE=1.0,SEE_AHEAD=.8,SEE_NEAR=.5,SEE_NEAR_EDGE=1.5;
    static double between(double v,double from,double to){double u=(v-from)/(to-from);u=u<0?0:u>1?1:u;return u*u*(3-2*u);}
    /**
     * How solid a boulder {@code size} blocks across hanging at {@code p} should be (1 all of it, down to SEE_MIN), seen
     * from a camera at {@code c} following a body whose middle is at {@code b} (null: first person, no body to hide). A
     * continuous function of all of them.
     */
    static float seeing(Vec3d p,double size,Vec3d c,Vec3d b){
        double r=size*SEE_BODY;
        double w=1-between(p.distanceTo(c),r+SEE_NEAR,r+SEE_NEAR+SEE_NEAR_EDGE);
        if(b!=null){
            Vec3d u=b.subtract(c);double len2=u.lengthSquared();
            if(len2>1e-6){
                double raw=p.subtract(c).dotProduct(u)/len2,on=Math.max(0,Math.min(1,raw));
                double d=c.add(u.multiply(on)).distanceTo(p),before=(1-raw)*Math.sqrt(len2);
                w=Math.max(w,(1-between(d,r+SEE_R,r+SEE_R+SEE_EDGE))*between(before,0,SEE_AHEAD));
            }
        }
        return (float)(1-(1-SEE_MIN)*w);
    }
    /** How solid boulder {@code k} of smash {@code sh} was drawn this frame (1: a chip, or not seen through): the light on it as faint. */
    static float seenNow(Shown sh,int k){
        if(k>=BOULDERS)return 1;
        var was=SEEN.get(sh.s.start*64+k);return was==null?1:(float)was[0];
    }
    /** What shows of each boulder (its smash's start times 64 and its number): its value and the client's time it was worked out (ticks). */
    private static final java.util.Map<Long,double[]> SEEN=new java.util.HashMap<>();
    /** How much of boulder {@code k} of smash {@code sh} placed at {@code pl} shows this frame, easing toward what should (GoldTreeGrowth.eased): never a jump from frame to frame. */
    static float shown(Shown sh,int k,Placed pl,Vec3d c,Vec3d b,double now){
        float should=seeing(pl.at(),pl.size(),c,b);
        long key=sh.s.start*64+k;var was=SEEN.get(key);
        if(was!=null&&was[1]==now)return (float)was[0];
        float shown=was==null?should:GoldTreeGrowth.eased((float)was[0],should,now-was[1]);
        SEEN.put(key,new double[]{shown,now});
        return shown;
    }
    /** The ground's blocks within reach this frame: heaved by the crest, broken where it has passed, held a little up, set back as it is mended. */
    static void ground(FxSolids s,Shown sh,float t){
        if(t<BREAK)return;
        float latest=sh.mends()?SLAM+.02f:Float.isNaN(sh.gone())?BREAK+1+SETTLE:Math.max(sh.gone(),reaches(RADIUS))+.2f+SETTLE;
        if(t>latest)return;
        float hold=afloat(sh,t);
        Vec3d c=sh.c(),feet=sh.feet();
        BlockPos base=BlockPos.ofFloored(c.x,sh.floor-.5,c.z);int r=(int)Math.ceil(RADIUS);int seed=sh.seed()+501;
        for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            double ox=base.getX()+dx+.5-c.x,oz=base.getZ()+dz+.5-c.z,d=Math.hypot(ox,oz);if(d>RADIUS||d<PIT)continue;
            if(Math.hypot(base.getX()+dx+.5-feet.x,base.getZ()+dz+.5-feet.z)<SPARE)continue;
            // the top of the ground in this column, a block up or down from where its fists landed
            BlockPos pos=null;BlockState state=null;
            for(int dy:new int[]{0,1,-1}){var at=base.add(dx,dy,dz);var st=s.surface(at);if(st!=null){pos=at;state=st;break;}}
            if(state==null)continue;
            int h=seed+(dx*73856093^dz*19349663);
            double crest=FxSolids.wave(d,t-BREAK,CREST_AMP,CREST,CREST_WIDTH);
            float b=broken(sh,d,t);
            double rest=(.05+.12*Ease.hash(h))*b;
            // held a little up while everything hangs, bobbing
            double up=hold*(.05+.17*Ease.hash(h+7))*(1+.3*Math.sin(t*2.4+Ease.hash(h+9)*6.28));
            float sign=Ease.hash(h+3)<.75?1:-.6f;
            float tilt=(float)((crest*28+(4+9*Ease.hash(h+5))*b+hold*6*Math.sin(t*1.7+Ease.hash(h+11)*6.28))*sign);
            double lift=crest+rest+up;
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
            StandPunchFx.burst(m,sh.ground().add(0,.35,0),1.2,.36,12,sh.seed(),INK,INK,.6f*a,.6f*a);
        }
    }
    /** The light (only when the textured effects cannot be drawn): its burst, the field's edge, the light on the pieces, its slam. */
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        for(var sh:FRAME){
            float f=field(sh,sh.t);
            if(f>.01f)FxLib.ringPlane(m,sh.ground().add(0,.06,0),new Vec3d(1,0,0),new Vec3d(0,0,1),RADIUS,.14,tone(sh,sh.t)>.5f?GOLD:PINKC,.45f*f);
            if(!sh.s.broke())continue;
            float age=sh.t-BREAK;
            if(age>=0&&age<BURST){
                float a=(float)Math.pow(1-age/BURST,.7);
                StandPunchFx.burst(m,sh.ground().add(0,.35,0),1.1,.36,12,sh.seed(),PALE,PINKC,.85f*a,.75f*a);
                FxLib.ringPlane(m,sh.ground().add(0,.06,0),new Vec3d(1,0,0),new Vec3d(0,0,1),.3+(RADIUS-.3)*Ease.unit(age,0,(float)(RADIUS/CREST)),.12,PINKC,.7f*a);
            }
            if(sh.t<SLAM)for(int k=0;k<PIECES;k+=2){var pl=placed(sh,piece(sh,k),sh.t);if(pl!=null&&pl.glint()>.01f)m.softDisc(pl.at(),pl.size()*.7,GOLD,.45f*pl.glint());}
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
     * The effect layer: the world lit round its fists as they gather, while they hold everything up and as they mend; the
     * field's light over its reach (pink, yellow in the restoring light), round its columns, where its fists land; the
     * cracks out from there, glowing pink, turning yellow in the restoring light, white-hot as it is mended and closing;
     * its slam's light.
     */
    static void frame(FxFrame f,Vec3d camera){
        for(var sh:FRAME){
            float t=sh.t;Vec3d g=sh.ground();
            if(sh.body!=null){
                float c=DiamondBreak.charge(sh.s,t);
                if(c>.01f&&t<BREAK)for(int side=0;side<2;side++){var p=sh.fistAt(t,side);if(p!=null)f.light(p,0xff8ad0,3,1.1f*c);}
                float lc=DiamondBreak.liftCharge(sh.s,t);
                if(lc>.01f){var p=sh.fistAt(t,1);if(p!=null)f.light(p,0xff8ad0,4,.8f*lc);}
                float mc=DiamondBreak.mendCharge(sh.s,t);
                if(mc>.01f&&t<RESTORE)for(int side=0;side<2;side++){var p=sh.fistAt(t,side);if(p!=null)f.light(p,0xffd84a,3.2,1.1f*mc);}
            }
            float fl=field(sh,t),tn=tone(sh,t);
            if(fl>.01f){
                float pulse=.85f+.15f*(float)Math.sin(t*5.2f);
                if(tn<1)f.light(g.add(0,2,0),0xff7ccc,RADIUS+3,.8f*fl*(1-tn)*pulse);
                if(tn>0)f.light(g.add(0,2,0),0xffd24a,RADIUS+3,.9f*fl*tn*pulse);
            }
            if(!sh.s.broke())continue;
            if(t>=BREAK&&t<BREAK+.6f)f.light(g.add(0,.8,0),0xffa0dc,RADIUS+4,3.2f*Ease.smooth(t,BREAK-.01f,BREAK+.01f)*(float)Math.exp(-(t-BREAK)/.16f));
            float col=columns(sh,t);
            if(col>.01f)for(int k=0;k<COLUMNS;k+=2){Vec3d foot=column(sh,k);if(foot!=null)f.light(foot.add(0,1.5,0),0xff8ad0,5,.5f*col*Ease.smooth(t,columnAt(k),columnAt(k)+.25f));}
            float hl=pieceGlow(sh,t);
            if(hl>.01f&&t<SLAM)f.light(g.add(0,2.6,0),0xffd24a,RADIUS+1,.7f*hl*(.85f+.15f*(float)Math.sin(t*14)));
            if(sh.mends()&&t>=SLAM&&t<SLAM+.8f)f.light(g.add(0,.8,0),0xffe070,RADIUS+5,3.4f*Ease.smooth(t,SLAM-.01f,SLAM+.01f)*(float)Math.exp(-(t-SLAM)/.2f));
            // the cracks, torn out from where its fists landed as the crest runs out
            if(t>BREAK&&(sh.mends()?t<SLAM+CLOSE:true)){
                float gone=sh.gone(),fadeFrom=sh.mends()?SLAM:Float.isNaN(gone)?BREAK+1.4f:Math.max(gone,BREAK+.4f)+.4f;
                float alpha=Ease.smooth(t,BREAK,BREAK+.03f)*(1-Ease.smooth(t,fadeFrom,fadeFrom+(sh.mends()?CLOSE:1.2f)));
                if(alpha>.01f){
                    float heat=1-.75f*Ease.smooth(t,BREAK+.05f,BREAK+.5f);
                    // yellow in the restoring light (back to pink, cooling, should it let go), white-hot as it is mended
                    float tone=caught(sh)?Ease.smooth(t,CATCH-.02f,CATCH+.12f)*(sh.mends()?1:1-Ease.smooth(t,sh.gone(),sh.gone()+.2f)):0;
                    heat=Math.max(heat,.35f*tone+(sh.mends()?.65f*Ease.smooth(t,RESTORE-.05f,SLAM):0));
                    // throbbing a little while the field holds everything up
                    heat=Math.max(heat,.3f*afloat(sh,t)*(.75f+.25f*(float)Math.sin(t*5.2f)));
                    for(int k=0;k<CRACKS;k++){
                        Vec3d dir=crackWay(sh,k);double len=crackLength(sh,k)*Ease.out(Ease.unit(t,BREAK,BREAK+(float)(crackLength(sh,k)/CREST)+.05f),0,1);
                        if(len<.2)continue;
                        double half=len*.5;
                        f.decal(g.add(dir.multiply(.35+half)).add(0,.02,0),dir,half,.34+.16*Ease.hash(sh.seed()+k*47),heat,alpha,(sh.seed()+k*13)*.37f%97,tone);
                    }
                }
            }
            // fast things (the crest, the streaks shooting up, the pieces flying home, the downpour): a short afterglow, so they do not smear
            if(t>=BREAK&&t<BREAK+.7f||sh.mends()&&t>=RESTORE-.08f&&t<SLAM+.2f)f.afterglow(.2f);
        }
    }
}
