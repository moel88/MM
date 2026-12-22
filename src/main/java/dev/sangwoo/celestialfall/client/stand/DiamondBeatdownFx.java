package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.Beat;
import dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.Rock;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.on;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;

/**
 * The light and the rock of Crazy Diamond's G, its beatdown (2.180.0: the rock behind them, beaten against it, and
 * Angelo's rock at the end; CrazyDiamondRules has the user's words), drawn with the textured effects in the pink of its
 * body and the yellow of its restoring light, and the ground's own pieces (FxSolids) for the rock. Every piece is a
 * function of the beatdown's clock (DiamondBeatdown.Beat.age) and the rock's (Rock.age), so every client draws it the
 * same from the same word.
 * <ul>
 * <li>Its opening punch: light drawn in to its cocked fist, a smear after it as it is thrown, a burst where it lands (a
 * guard's blue on a guard it breaks), light sprayed out of the back of whom it struck.</li>
 * <li>The rock mended behind them (yellow): the restoring light in its fist and glints streaming from it through them to
 * the ground behind them; the ground breaking there, its chips thrown up; seventeen pieces of it coming up out of the
 * ground one after another, rimmed in the light, into a rock wall taller than them, its seams flashing as it is whole
 * and cooling.</li>
 * <li>Its fist drawn back by its head: light drawn in to it, quicker and quicker, lightning crackling round it.</li>
 * <li>Its great blow: a smear after the fist, a big burst where it lands (held with its hit-stop), light splashed out
 * along the rock's face behind them, rings, sparks bouncing back off it; the rock shudders, cracks further, sheds
 * pebbles. (2.181.0) Thrown by it, their back slammed against the rock: a burst on its face behind them, a ring out
 * along it, the rock shuddering, its first cracks, pebbles off it, dust.</li>
 * <li>(2.181.0) The clip's painted shots: their face beaten, each fist a big smear of yellow light from out of the frame's
 * side onto them and a purple light swelling where it lands; from its own eyes the flurry's fists (DiamondFlurry), each
 * with its arm back to the frame's edge it was shot from (olive and pale yellow, drawn before the effect layer as a
 * solid thing: {@link #under}), a white puff, violet, a crackle of purple lightning, a white star and yellow sparks
 * where it lands.</li>
 * <li>Its rush: every fist a smear of light; each one landing bursts on them, the heavy ones bigger, with a ring of
 * pressure and speed lines, light splashed along the rock behind them, sparks; the heavy ones crack it further and
 * shake pebbles off it; a faint cone of air ahead of it.</li>
 * <li>Its last blow: light gathered in the fist it draws back, the rock's cracks glowing pink, brighter and brighter, a
 * smear as it comes in, a big burst held with its hit-stop (a pink impact frame: the two of the cutscene's, less for
 * those near), the cracks blazing; then they and the rock burst: its pieces thrown up and back, a cone of shock and
 * rings racing on through where it stood, sparks, dust.</li>
 * <li>The mending (yellow): its light caught every piece where it is, stopped in the air, trembling, rimmed in its
 * yellow, glints from its fist to them and to every piece; the pieces drawn back round them, faster and faster, into a
 * rock to the shoulders: as the last goes in, a flash, rings along the ground, a column of light, glints rising.</li>
 * <li>The rock (everyone near sees it: the server's word, ROCK): its pieces where they fused, their seams glowing yellow
 * a moment and cooling; as it crumbles (FREED, or its time) they break off, fall, roll and are gone, dust round it.</li>
 * </ul>
 * Not over the whole screen but the last blow's impact frame. Should the textured effects not be drawable, a plain
 * version of its bursts and its light is drawn flat (the cracks are drawn flat always).
 */
final class DiamondBeatdownFx {
    private DiamondBeatdownFx(){}
    static final FxTex.Palette PINK=FxTex.Palette.DIAMOND,RESTORE=FxTex.Palette.RESTORE,GUARD_BLUE=FxTex.Palette.GUARD,XCHARA=FxTex.Palette.XCHARA,WHITE=FxTex.Palette.WHITE;
    /** The rims of the restoring light (the R's), and how faint their near side is. */
    static final int RIM=DiamondPunchFx.RIM;static final float RIM_TINT=DiamondPunchFx.RIM_TINT;
    /** How long a burst plays out (seconds): the opening punch's, a fist of the rush's, the great blow's, the last blow's. */
    static final float OPEN_BURST=.42f,BLOW=.26f,FIRST_BURST=.5f,FINAL_BURST=.62f;
    /** How big (blocks): a fist of the rush's burst (a heavy one's this many times), the great blow's half, the last blow's. */
    static final double BLOW_SIZE=.44,HEAVY_SIZE=1.55,FIRST_HALF=.95,FINAL_HALF=1.15;
    /**
     * (2.181.0) From its own eyes a burst a fist (about sixty a second): smaller and fainter, so that they are seen through.
     * (2.185.0) The user: "이펙트가 너무 약하고": nearly as big and bright as from outside, and a heavy one's star and
     * lightning bigger (POV_STAR, POV_ZAPS), more of its sparks (POV_RAYS).
     */
    static final double POV_BLOW_SIZE=.88,POV_STAR=.42;static final float POV_BLOW_SHOWN=.86f;static final int POV_ZAPS=5,POV_RAYS=12;
    /** (2.185.0) How many bolts of purple lightning crackle over them at once through the rush from its own eyes (some off each moment). */
    static final int POV_CRACKLE=9;
    /** Where the fronts of the ring shapes are, of their halves. */
    static final double RING_B_FRONT=.76,RING_SOFT_FRONT=.66;
    /** The last blow's impact frame, in its pink. */
    static final FxFrame.ImpactLook DIAMOND_FRAME=new FxFrame.ImpactLook(0x1c0414,0xffe6f4,0xfff0f8,0x12020c,0xb0186e);
    /** How long its rock takes to fall apart once it crumbles (seconds). */
    static final float CRUMBLE=1.3f;
    /** The plain version's colours; the cracks' dark, their glow. */
    static final int INK=0x2c0624,DEEP=0xd2338f,PINKC=0xff79c8,PALE=0xffd4ee,GOLD=0xffd84a,LEMON=0xfff6b0,CRACK=0x1a120e,CRACK_HOT=0xffe0f2;

    static double hash(int seed){return Ease.hash(seed);}

    // ───────────────────────────── the rock ─────────────────────────────

    /**
     * Its pieces in the rock round them at the end, Angelo's: rings round them (degrees round them: 0 away from its
     * user, 90 to its user's right; height over the ground; how far out; how big). Up to their chest all round; above
     * it only behind them and at their sides, rising behind their head like the back of a seat, so that their face (they
     * face its user: 180) looks out of the rock's front and their right arm (270) sticks out of it. Piece k is the same
     * piece all its life: in the wall behind them (WALL[k]), thrown up as it bursts, and home here.
     */
    static final double[][] SLOTS={
        {0,.2,.5,.92},{60,.2,.5,.92},{120,.2,.5,.92},{180,.2,.5,.92},{240,.2,.5,.92},{300,.2,.5,.92},
        {30,.62,.48,.8},{90,.62,.48,.8},{150,.62,.5,.78},{210,.62,.5,.78},{270,.6,.48,.78},{330,.62,.48,.8},
        {0,1.3,.42,.68},{48,1.12,.44,.64},{312,1.12,.44,.64},{96,.98,.46,.62},{128,.88,.48,.56}};
    static final int ROCK_PIECES=SLOTS.length;
    /**
     * Its pieces in the wall behind them (piece k the same size as SLOTS[k]): {across (blocks of its user's right), its
     * middle over the ground, its middle behind the rock's face, whether it is in the face}. The face: three rows (the big
     * ones at its foot, then the middle ones, the small ones on top), narrowing as it rises; behind it the rest, and a
     * crown on top: a rock a little taller than they are, its face flat where their back is.
     */
    static final double[][] WALL={
        {-.9,.46,0,1},{0,.46,0,1},{.9,.46,0,1},
        {-.48,.46,1.34,0},{.48,.46,1.34,0},{0,1.3,1.26,0},
        {-.84,1.28,0,1},{.02,1.28,0,1},{.86,1.27,0,1},
        {-.5,1.24,1.18,0},{.52,1.26,1.18,0},{0,2.04,1.06,0},
        {-.66,1.99,0,1},{0,2.0,0,1},{.68,1.97,0,1},
        {-.3,2.56,.82,0},{.32,2.58,.86,0}};
    /** Small chips: the ground's, thrown up as the rock comes up out of it, and the rubble of its burst (back into the ground). */
    static final int CHIPS=8;
    /** How quickly the restoring light stops the pieces in the air (seconds: their flight slows to a halt), how far it lifts them. */
    static final float HANG=DiamondBeatdown.HANG;static final double LIFT=.25;
    /** How far a piece in the rock round them may be tipped, turned off square (degrees, each way: half of it). */
    static final double TILT=24,SQUARE=26;
    /** The same for a piece in the wall's face (little: its face flat where their back is and its cracks run), and behind it. */
    static final double FACE_TURN=6,FACE_TILT=4,BACK_TURN=24,BACK_TILT=20;
    /** A piece now: where its middle is, how big, its turn (degrees), and how strongly the restoring light's rim is round it. */
    record Piece(Vec3d at,double size,float yaw,float pitch,float roll,float rim){}
    static Vec3d dir(Vec3d f,Vec3d r,double deg){double a=Math.toRadians(deg);return f.multiply(Math.cos(a)).add(r.multiply(Math.sin(a)));}
    static float square(Vec3d d){return (float)Math.toDegrees(Math.atan2(-d.z,d.x));}
    /** Piece {@code k}'s place in the rock round them (its foot {@code c} on the ground): its middle, its size and its turn. */
    static Piece slot(Vec3d c,Vec3d f,Vec3d r,int seed,int k){
        double[] s=SLOTS[k];int sd=seed+k*977;
        double deg=s[0]+(hash(sd)-.5)*16,up=s[1]+(hash(sd+1)-.5)*.08,out=s[2]+(hash(sd+2)-.5)*.08,size=s[3]+(hash(sd+3)-.5)*.12;
        Vec3d d=dir(f,r,deg),at=c.add(d.multiply(out)).add(0,up,0);
        // its faces square to the way out from them (a little off), so that the rock reads as one rounded mass, not a heap of cubes
        float yaw=square(d)+(float)((hash(sd+4)-.5)*SQUARE);
        return new Piece(at,size,yaw,(float)((hash(sd+5)-.5)*TILT),(float)((hash(sd+6)-.5)*TILT),0);
    }
    /** How big piece {@code k} is. */
    static double size(int seed,int k){return SLOTS[k][3]+(hash(seed+k*977+3)-.5)*.12;}
    static boolean inFace(int k){return WALL[k][3]>.5;}
    /** The foot of the rock's face behind them (on the ground where the rock stands): where their back is, along its way. */
    static Vec3d face(Beat b){return new Vec3d(b.pin.x+b.f.x*DiamondBeatdown.FACE_AT,b.wall.y,b.pin.z+b.f.z*DiamondBeatdown.FACE_AT);}
    /** The wall's middle on the ground. */
    static Vec3d wallMid(Beat b){return face(b).add(b.f.multiply(.85));}
    /** Piece {@code k}'s place in the wall behind them, before it shudders. */
    static Piece wallSlot(Beat b,int seed,int k){
        double[] w=WALL[k];int sd=seed+k*991;double size=size(seed,k);boolean front=inFace(k);
        // a piece in its face: its front on the face (its middle half its size behind), only a little turned
        double deep=front?size*.5:w[2]+(hash(sd)-.5)*.1;
        Vec3d at=face(b).add(b.r.multiply(w[0]+(hash(sd+1)-.5)*.05)).add(b.f.multiply(deep)).add(0,w[1]+(hash(sd+2)-.5)*.05,0);
        double turn=front?FACE_TURN:BACK_TURN,tilt=front?FACE_TILT:BACK_TILT;
        return new Piece(at,size,square(b.f)+(float)((hash(sd+3)-.5)*turn),(float)((hash(sd+4)-.5)*tilt),(float)((hash(sd+5)-.5)*tilt),0);
    }
    /**
     * When wall piece {@code k} starts up out of the ground (the low ones first), and when it is in its place (the high
     * ones, coming further, a little longer: none faster than about 25 blocks a second as it pops up).
     */
    static float risesAt(int seed,int k){return DiamondBeatdown.WALL_FROM+(float)(.2*WALL[k][1]/2.6+.04*hash(seed+k*41));}
    static float risenAt(int seed,int k){return risesAt(seed,k)+(float)(.3+.2*WALL[k][1]/2.6+.04*hash(seed+k*43));}
    /** How strongly a rim cools from its light {@code since} seconds after it settled (1 to 0). */
    static float rim(float since){return 1-Ease.smooth(since,.1f,.8f);}
    /**
     * Wall piece {@code k} at {@code t}: still under the ground (null); coming up out of it from under the wall's middle,
     * out and down, up through the ground into its place, a little past it and back (rimmed in the light); in its place,
     * its seam cooling (flashing again as the rock is whole), shuddering with every blow on them.
     */
    static Piece wallPiece(Beat b,int seed,int k,float t){
        float a=risesAt(seed,k),z=risenAt(seed,k);
        if(t<a)return null;
        Piece s=wallSlot(b,seed,k);int sd=seed+k*997;
        if(t<z){
            float u=Ease.unit(t,a,z);
            Vec3d mid=wallMid(b),out=new Vec3d(s.at().x-mid.x,0,s.at().z-mid.z);
            out=out.lengthSquared()<1e-4?b.f:out.normalize();
            Vec3d from=new Vec3d(s.at().x,b.wall.y-s.size()*.6-.15,s.at().z).add(out.multiply(.35+.45*hash(sd)));
            double eh=1-Math.pow(1-u,3),c1=1.0,ev=1+(c1+1)*Math.pow(u-1,3)+c1*Math.pow(u-1,2);
            Vec3d p=new Vec3d(from.x+(s.at().x-from.x)*eh,from.y+(s.at().y-from.y)*ev,from.z+(s.at().z-from.z)*eh);
            float y0=(float)(hash(sd+1)*360),p0=(float)((hash(sd+2)-.5)*160),r0=(float)((hash(sd+3)-.5)*160);
            float e=(float)eh;
            return new Piece(p,s.size(),y0+MathHelper.wrapDegrees(s.yaw()-y0)*e,p0+MathHelper.wrapDegrees(s.pitch()-p0)*e,r0+MathHelper.wrapDegrees(s.roll()-r0)*e,1);
        }
        float glow=Math.max(rim(t-z),.7f*(1-Ease.smooth(t,DiamondBeatdown.WALLED,DiamondBeatdown.WALLED+.7f))*Ease.smooth(t,DiamondBeatdown.WALLED-.05f,DiamondBeatdown.WALLED));
        Vec3d jolt=shudder(b,s,sd,t);float wob=wobble(b,sd,t);
        return new Piece(s.at().add(jolt),s.size(),s.yaw()+wob,s.pitch()-wob*.6f,s.roll()+wob*.4f,glow);
    }
    /** The blows that shake the rock at {@code t}: their back slammed against it, the great blow (held), the heavy fists (held), the last blow (it gives). */
    static float shake(Beat b,float t){
        float w=kick(t,DiamondBeatdown.SLAMMED,.09f)+1.4f*kick(DiamondBeatdown.held(t,DiamondBeatdown.FIRST,DiamondBeatdown.FIRST_STOP),DiamondBeatdown.FIRST,.12f);
        int n=DiamondBeatdown.fists(b,t);
        for(int k=Math.max(0,n-3);k<n;k++){
            if(!DiamondRushHits.heavy(k,b.seed))continue;
            float at=DiamondBeatdown.fistAt(b,k);w+=.45f*kick(DiamondBeatdown.held(t,at,DiamondBeatdown.HEAVY_HOLD),at,.08f);
        }
        return w;
    }
    static float kick(float t,float at,float tau){return FxLib.kick(t,at,tau);}
    /** How far the rock has given under its last blow (0 to 1: at once as it lands, held through its hit-stop). */
    static float give(float t){return Ease.smooth(t,DiamondBeatdown.FINAL,DiamondBeatdown.FINAL+.03f);}
    /** How far piece {@code s} is jolted at {@code t}: pushed back along the blow and shaken, the near ones to them more. */
    static Vec3d shudder(Beat b,Piece s,int sd,float t){
        float w=shake(b,t),g=give(t);if(w<.001f&&g<.001f)return Vec3d.ZERO;
        double near=1/(1+s.at().subtract(face(b).add(0,1.2,0)).length());
        double back=(.05*w+.1*g)*(.55+.9*near);
        double j=.022*w*(.5+near)+.03*g;
        return b.f.multiply(back).add(j*Math.sin(t*67+sd),j*Math.sin(t*59+sd*.7),j*Math.sin(t*71+sd*1.3));
    }
    /** How far piece {@code sd} is turned off its place at {@code t} (degrees): rocked by the blows, trembling as it gives. */
    static float wobble(Beat b,int sd,float t){return (2.2f*shake(b,t)+3.5f*give(t))*(float)Math.sin(t*61+sd);}

    /** How long piece {@code k} has flown by {@code t} (seconds): from the burst; once the restoring light comes (MEND), its flight slows to a halt over HANG. */
    static double flown(float t,boolean caught){
        float from=DiamondBeatdown.BREAK,mend=DiamondBeatdown.MEND;
        if(t<from)return 0;
        if(!caught||t<mend)return t-from;
        return (mend-from)+HANG*(1-Math.exp(-(t-mend)/HANG));
    }
    /** How piece {@code k} is thrown as the rock bursts (blocks a second): back along the blow, out to its side, up. */
    static Vec3d burstVelocity(Beat b,int seed,int k){
        double[] w=WALL[k];int sd=seed+k*613;
        double side=Math.abs(w[0])<.2?(hash(sd+1)-.5)*2.4:Math.signum(w[0])*(.6+1.7*hash(sd))+(hash(sd+1)-.5)*.8;
        double along=inFace(k)?1.2+2.2*hash(sd+2):2.0+2.4*hash(sd+2);
        double up=2.6+2.8*hash(sd+3)+.4*w[1];
        return b.f.multiply(along).add(b.r.multiply(side)).add(0,up,0);
    }
    /** The turn of piece {@code k} after flying {@code tau} seconds from {@code s}'s (tumbling as it flies). */
    static float[] tumble(Piece s,int seed,int k,double tau){
        int sd=seed+k*389;
        return new float[]{s.yaw()+(float)((hash(sd+1)-.5)*900*tau),s.pitch()+(float)((hash(sd+3)-.5)*1100*tau),s.roll()+(float)((hash(sd+5)-.5)*800*tau)};
    }
    /** When piece {@code k} sets off back round them (seconds on the beatdown's clock), and when it is home (the far side, which they come in by, last: as the rock closes). */
    static float goesBack(int seed,int k){return DiamondBeatdown.GATHER+.1f*(float)hash(seed+k*29);}
    static float home(int seed,int k){
        double deg=SLOTS[k][0];int ring=k<6?0:k<12?1:2;
        return DiamondBeatdown.CLOSED-.2f*(float)((1+Math.cos(Math.toRadians(deg+180)))/2)-.04f*(2-ring)*(float)hash(seed+k*31);
    }
    /**
     * Piece {@code k} at {@code t} on the beatdown's clock: in the wall behind them (wallPiece); burst out of it by the
     * last blow, thrown up and back, tumbling; caught by the restoring light (MEND), stopped in the air, trembling and
     * lifting, rimmed in its yellow; drawn back from goesBack (faster and faster, a little arc) into its place in the rock
     * round them, home as the rock closes. Cut short: the wall crumbles where it stood (before the burst), the pieces
     * fall and rest and shrink away (before the light caught them), or drop where they hung (after, before the rock
     * closed). Null when not there.
     */
    static Piece piece(Beat b,int seed,int k,float t,float cutAt){
        float BREAK=DiamondBeatdown.BREAK,MEND=DiamondBeatdown.MEND;
        boolean cut=!Float.isNaN(cutAt);
        if(cut&&cutAt<BREAK){
            // cut short with the wall standing: it crumbles from where it stood then
            if(t<cutAt)return wallPiece(b,seed,k,t);
            var s=wallPiece(b,seed,k,cutAt);if(s==null)return null;
            return crumble(s,face(b),b.f,b.r,seed,k,t-cutAt,WALL[k][0],WALL[k][1]>1.6);
        }
        if(t<BREAK)return wallPiece(b,seed,k,t);
        Piece s=wallPiece(b,seed,k,BREAK-.001f);if(s==null)s=wallSlot(b,seed,k);
        double size=s.size(),ground=b.wall.y+size*.5;
        Vec3d v=burstVelocity(b,seed,k);
        boolean caught=!cut||cutAt>=MEND,home=!cut||cutAt>=DiamondBeatdown.CLOSED;
        if(!caught){
            double tau=flown(t,false);Vec3d at=FxSolids.flight(s.at(),v,ground,tau);float[] turn=tumble(s,seed,k,tau);
            float gone=Ease.smooth(t,cutAt+.6f,cutAt+1.2f);if(gone>=1)return null;
            return new Piece(at.add(0,-size*.5*gone,0),size*(1-gone),turn[0],turn[1],turn[2],0);
        }
        float lit=Ease.smooth(t,MEND,MEND+.08f),lifted=Ease.smooth(t,MEND,DiamondBeatdown.GATHER);
        float go=goesBack(seed,k);
        if(!home){
            // the light failed before the rock closed: they drop from where they hung then, and shrink away
            float at=Math.min(cutAt,go);
            if(t<at)return hung(s,v,ground,seed,k,t,lit,lifted);
            var h=hung(s,v,ground,seed,k,at,0,Ease.smooth(at,MEND,DiamondBeatdown.GATHER));
            Vec3d p=FxSolids.flight(h.at(),Vec3d.ZERO,ground,t-at);
            float gone=Ease.smooth(t,at+.6f,at+1.2f);if(gone>=1)return null;
            return new Piece(p.add(0,-size*.5*gone,0),size*(1-gone),h.yaw(),h.pitch(),h.roll(),(1-Ease.smooth(t,at,at+.2f))*lit);
        }
        if(t<go)return hung(s,v,ground,seed,k,t,lit,lifted);
        // drawn back: from where it hung as it set off, home into the rock round them
        var from=hung(s,v,ground,seed,k,go,0,Ease.smooth(go,MEND,DiamondBeatdown.GATHER));
        float arrive=home(seed,k),u=Ease.unit(t,go,arrive),e=(float)Math.pow(u,1.5),sm=Ease.smooth(u,0,1);
        Piece end=slot(b.pin,b.f,b.r,seed,k);
        Vec3d p=from.at().lerp(end.at(),e).add(0,Math.sin(Math.PI*u)*.45,0);
        float yaw=from.yaw()+MathHelper.wrapDegrees(end.yaw()-from.yaw())*sm;
        float pitch=from.pitch()+MathHelper.wrapDegrees(end.pitch()-from.pitch())*sm;
        float roll=from.roll()+MathHelper.wrapDegrees(end.roll()-from.roll())*sm;
        // home: its seam glowing a moment longer and cooling (as the rock's own word draws it: rim(since))
        return new Piece(p,end.size(),yaw,pitch,roll,u>=1?rim(t-DiamondBeatdown.CLOSED):lit);
    }
    /** Piece {@code k} thrown from {@code s} at {@code v}, at {@code t}: flying, and (lit) held in the restoring light, lifted, trembling. */
    static Piece hung(Piece s,Vec3d v,double ground,int seed,int k,float t,float lit,float lifted){
        double tau=flown(t,true);
        Vec3d held=FxSolids.flight(s.at(),v,ground,tau).add(0,LIFT*lifted,0);
        float[] turn=tumble(s,seed,k,tau);
        float tr=lit*(1-Ease.smooth(t,goesBack(seed,k)-.04f,goesBack(seed,k)));int sd=seed+k*53;
        held=held.add(.035*tr*Math.sin(t*57+sd),.03*tr*Math.sin(t*49+sd*.7),.035*tr*Math.sin(t*63+sd*1.3));
        float jit=tr*(float)Math.sin(t*61+sd)*9;
        return new Piece(held,s.size(),turn[0]+jit+30*lifted,turn[1]+jit*.6f,turn[2]-jit*.4f,lit);
    }
    /**
     * Piece {@code s} crumbling off a rock {@code age} seconds after it does (its foot {@code c}): breaking off out of it,
     * falling, bouncing and rolling, shrinking away. Null once gone.
     */
    static Piece crumble(Piece s,Vec3d c,Vec3d f,Vec3d r,int seed,int k,float age,double across,boolean high){
        if(age>=CRUMBLE)return null;
        int sd=seed+k*211;
        Vec3d out=new Vec3d(s.at().x-c.x,0,s.at().z-c.z);out=out.lengthSquared()<1e-4?f:out.normalize();
        Vec3d v=out.multiply(1.0+1.5*hash(sd+1)).add(r.multiply(across*.4)).add(0,1.6+1.8*hash(sd+2)*(high?1:.5),0);
        // (the ground under it no higher than it sits: the low ones sit half in the ground already)
        Vec3d at=FxSolids.flight(s.at(),v,Math.min(c.y+s.size()*.5,s.at().y),age);
        double size=s.size()*(1-Ease.smooth(age,.75f,CRUMBLE));
        return new Piece(at,size,s.yaw()+(float)((hash(sd+3)-.5)*500*age),s.pitch()+(float)((hash(sd+4)-.5)*400*age),s.roll()+(float)((hash(sd+5)-.5)*300*age),0);
    }
    /**
     * Piece {@code k} of a rock round them {@code since} seconds after it closed, the rock's foot at {@code c}: in its
     * place; as it crumbles ({@code freed} seconds after it closed: NaN not yet) breaking off out of it and gone.
     */
    static Piece rockPiece(Vec3d c,Vec3d f,Vec3d r,int seed,int k,float since,float freed){
        var s=slot(c,f,r,seed,k);
        if(Float.isNaN(freed)||since<freed)return new Piece(s.at(),s.size(),s.yaw(),s.pitch(),s.roll(),rim(since));
        double deg=SLOTS[k][0];
        return crumble(s,c,f,r,seed,k,since-freed,Math.sin(Math.toRadians(deg)),SLOTS[k][1]>.5);
    }

    /** Chip {@code k} of the ground the rock comes up out of: thrown up out of it as it breaks, then drawn into the rock, shrinking (null before and after). */
    static Piece riseChip(Beat b,int seed,int k,float t){
        float from=DiamondBeatdown.WALL_FROM+.02f*k,fly=.28f,in=.3f;
        if(t<from||t>=from+fly+in)return null;
        int sd=seed+k*751;
        Vec3d o=face(b).add(b.r.multiply((hash(sd)-.5)*2.4)).add(b.f.multiply(.2+1.4*hash(sd+1))).add(0,.05,0);
        Vec3d v=b.r.multiply((hash(sd+2)-.5)*2.4).add(b.f.multiply((hash(sd+3)-.5)*1.6)).add(0,3.6+2*hash(sd+4),0);
        double size=.16+.12*hash(sd+5);
        Vec3d at=FxSolids.flight(o,v,b.wall.y+size*.5,Math.min(t-from,fly));
        float spin=(float)((hash(sd+6)-.5)*900*(t-from));
        if(t<from+fly)return new Piece(at,size,(float)hash(sd+7)*360+spin,spin*.7f,spin*.4f,1);
        // drawn into the rock as it comes up: to a piece's place, shrinking
        float u=Ease.unit(t,from+fly,from+fly+in);
        Vec3d to=wallSlot(b,seed,k%ROCK_PIECES*2%ROCK_PIECES).at();
        return new Piece(at.lerp(to,Math.pow(u,1.4)),size*(1-Ease.smooth(u,.4f,1)),(float)hash(sd+7)*360+spin,spin*.7f,spin*.4f,1);
    }
    /** Rubble chip {@code k} of the burst: thrown out with the pieces, caught by the light, back into the ground (null when not there). */
    static Piece rubble(Beat b,int seed,int k,float t,float cutAt){
        float BREAK=DiamondBeatdown.BREAK,MEND=DiamondBeatdown.MEND;
        if(t<BREAK||!Float.isNaN(cutAt)&&cutAt<BREAK)return null;
        int sd=seed+k*673;
        Vec3d o=face(b).add(b.r.multiply((hash(sd)-.5)*2.2)).add(b.f.multiply(.2+.8*hash(sd+1))).add(0,.4+1.6*hash(sd+2),0);
        Vec3d v=b.f.multiply(2+3*hash(sd+3)).add(b.r.multiply((hash(sd+4)-.5)*4.4)).add(0,2+3.4*hash(sd+5),0);
        double size=.18+.12*hash(sd+6),ground=b.wall.y+size*.5;
        boolean caught=Float.isNaN(cutAt)||cutAt>=MEND;
        double tau=flown(t,caught);
        Vec3d at=FxSolids.flight(o,v,ground,tau);
        float spin=(float)((hash(sd+7)-.5)*1000*tau);
        if(!caught){
            float gone=Ease.smooth(t,cutAt+.6f,cutAt+1.2f);if(gone>=1)return null;
            return new Piece(at,size*(1-gone),spin,spin*.7f,spin*.3f,0);
        }
        float lit=Ease.smooth(t,MEND,MEND+.08f);
        float go=DiamondBeatdown.GATHER+.04f*k;
        if(t<go)return new Piece(at.add(0,LIFT*Ease.smooth(t,MEND,DiamondBeatdown.GATHER),0),size,spin,spin*.7f,spin*.3f,lit);
        // back down into the ground where it came from, shrinking into it
        Vec3d from=FxSolids.flight(o,v,ground,flown(go,true)).add(0,LIFT*Ease.smooth(go,MEND,DiamondBeatdown.GATHER),0);
        float u=Ease.unit(t,go,go+.38f);if(u>=1)return null;
        Vec3d into=new Vec3d(o.x,b.wall.y-.3,o.z);
        return new Piece(from.lerp(into,Math.pow(u,1.5)).add(0,Math.sin(Math.PI*u)*.3,0),size*(1-Ease.smooth(u,.55f,1)),spin,spin*.7f,spin*.3f,lit);
    }
    /** The pebbles shaken off the rock's face at {@code t}: by their back slammed into it, by the great blow, by each heavy fist. */
    static void pebbles(Beat b,float t,float cutAt,List<Piece> into){
        float end=Float.isNaN(cutAt)?DiamondBeatdown.BREAK:Math.min(cutAt,DiamondBeatdown.BREAK);
        shed(b,t,DiamondBeatdown.SLAMMED,6,end,b.seed+1301,into);
        shed(b,t,DiamondBeatdown.FIRST,8,end,b.seed+1401,into);
        for(int k=0;k<DiamondBeatdown.FISTS;k++){
            float at=DiamondBeatdown.fistAt(b,k);if(at>t)break;
            if(DiamondRushHits.heavy(k,b.seed))shed(b,t,at,2,end,b.seed+1501+k*17,into);
        }
    }
    static void shed(Beat b,float t,float at,int n,float end,int seed,List<Piece> into){
        float age=t-at;if(age<0||age>=1f||at>end)return;
        for(int j=0;j<n;j++){
            int sd=seed+j*37;
            Vec3d o=face(b).add(b.r.multiply((hash(sd)-.5)*2)).add(0,1.1+1.1*hash(sd+1),0).subtract(b.f.multiply(.06));
            Vec3d v=b.f.multiply(-.5-.8*hash(sd+2)).add(b.r.multiply((hash(sd+3)-.5)*1.2)).add(0,.4+1.1*hash(sd+4),0);
            double size=.07+.07*hash(sd+5);
            Vec3d p=FxSolids.flight(o,v,Math.min(b.pin.y,b.wall.y)+size*.5,age);
            float spin=(float)((hash(sd+6)-.5)*900*age);
            into.add(new Piece(p,size*(1-Ease.smooth(age,.7f,1f)),spin,spin*.6f,spin*.3f,0));
        }
    }

    // ───────────────────────────── its cracks ─────────────────────────────

    /** How many cracks run through the rock's face, in how many pieces each; how far in front of the face they are drawn (blocks). */
    static final int CRACKS=9,SEGS=7;static final double CRACK_OUT=.055;
    /** Where the cracks start in the face (blocks over the rock's foot): behind their back. */
    static double origin(Beat b){return b.pin.y-b.wall.y+1.2;}
    /** How wide the rock's face is each way at {@code up} blocks over its foot (0: above it). */
    static double faceHalf(double up){return up<0?0:up<.92?1.32:up<1.68?1.2:up<2.31?.95:0;}
    /** The heavy fists of the rush (how many), the ones landed by {@code t}. */
    static int heavies(Beat b,float t){
        int n=0;
        for(int k=0;k<DiamondBeatdown.FISTS;k++){if(DiamondBeatdown.fistAt(b,k)>t)break;if(DiamondRushHits.heavy(k,b.seed))n++;}
        return n;
    }
    /** How far the rock is cracked at {@code t} (0 to 1): by the slam, the great blow, the rush's heavy fists one by one. */
    static float damage(Beat b,float t){
        int all=Math.max(1,heavies(b,DiamondBeatdown.DRAW));
        return .38f*Ease.smooth(t,DiamondBeatdown.SLAMMED,DiamondBeatdown.SLAMMED+.04f)+.32f*Ease.smooth(t,DiamondBeatdown.FIRST,DiamondBeatdown.FIRST+.04f)
            +.3f*Math.min(1,heavies(b,t)/(float)all)*Ease.smooth(t,DiamondBeatdown.FISTS_FROM,DiamondBeatdown.FISTS_FROM+.04f);
    }
    /**
     * Crack {@code k}'s points in the face (each {across, up}: blocks of its user's right, over the rock's foot), from
     * behind their back out toward its edge, jagged; its branch's from its fourth point. The first of each three shows
     * from the slam, the next from as far cracked as .3, the last from .62.
     */
    static double[][] crack(Beat b,int k,boolean branch){
        int sd=b.seed+3001+k*131;
        double ang=2*Math.PI*k/CRACKS+(hash(sd)-.5)*.5,oy=origin(b);
        if(branch){
            var main=crack(b,k,false);double[] p=main[3];
            ang+=(hash(sd+1)<.5?-1:1)*(.45+.3*hash(sd+2));
            return line(p[0],p[1],ang,(.35+.2*hash(sd+3))*length(b,k),4,sd+71);
        }
        return line(0,oy,ang,length(b,k),SEGS,sd);
    }
    static double length(Beat b,int k){
        int sd=b.seed+3001+k*131;
        double ang=2*Math.PI*k/CRACKS+(hash(sd)-.5)*.5,oy=origin(b),max=.9+.9*hash(sd+9);
        // no further than the face's edge (less a little)
        double l=0;
        while(l<max){double x=Math.cos(ang)*(l+.05),y=oy+Math.sin(ang)*(l+.05);if(Math.abs(x)>faceHalf(y)-.1||y<.06)break;l+=.05;}
        return Math.max(.1,l);
    }
    static double[][] line(double x0,double y0,double ang,double len,int n,int sd){
        double[][] out=new double[n+1][];
        double c=Math.cos(ang),s=Math.sin(ang);
        for(int i=0;i<=n;i++){
            double d=len*i/n,j=i==0?0:(hash(sd+i*7)-.5)*.22*len/n*2.2;
            out[i]=new double[]{x0+c*d-s*j,y0+s*d+c*j};
        }
        return out;
    }
    /** How far crack {@code k} has run (0 to 1) at {@code t}. */
    static float grown(Beat b,int k,float t){
        float th=k%3==0?0:k%3==1?.3f:.62f;
        return MathHelper.clamp((damage(b,t)-th)/(1-th)*1.3f,0,1);
    }
    /** Whether the cracks show at {@code t} (the rock standing, not cut short and crumbled). */
    static boolean cracked(Shown s){
        float t=s.t;if(t<DiamondBeatdown.SLAMMED-.01f||t>=DiamondBeatdown.BREAK)return false;
        float c=s.cutAt();return Float.isNaN(c)||t<c;
    }
    /** A point of the face {@code across}, {@code up} over the rock's foot, shuddering as its pieces do, CRACK_OUT out in front. */
    static Vec3d onFace(Beat b,double across,double up,float t){
        float w=shake(b,t),g=give(t);
        Vec3d jolt=b.f.multiply(.05*w*1.2+.1*g*1.2);
        return face(b).add(b.r.multiply(across)).add(0,up,0).subtract(b.f.multiply(CRACK_OUT)).add(jolt);
    }
    /** Draws the cracks: their dark ({@code glow} 0), or their light ({@code glow} its strength: wider, pink, a hot core). */
    static void cracks(EffectMesh m,Shown s,float glow){
        var b=s.b;float t=s.t;
        for(int k=0;k<CRACKS;k++){
            float g=grown(b,k,t);if(g<=0)continue;
            trace(m,b,crack(b,k,false),g,t,.075,glow);
            if(g>.5f)trace(m,b,crack(b,k,true),(g-.5f)*2,t,.045,glow);
        }
    }
    static void trace(EffectMesh m,Beat b,double[][] pts,float g,float t,double w0,float glow){
        int n=pts.length-1;double show=g*n;
        for(int i=0;i<n;i++){
            if(show<=i)break;
            double f=Math.min(1,show-i);
            double[] p=pts[i],q=pts[i+1];
            double qx=p[0]+(q[0]-p[0])*f,qy=p[1]+(q[1]-p[1])*f;
            Vec3d a=onFace(b,p[0],p[1],t),c=onFace(b,qx,qy,t);
            Vec3d d=c.subtract(a);if(d.lengthSquared()<1e-6)continue;
            Vec3d side=d.crossProduct(b.f);if(side.lengthSquared()<1e-8)continue;side=side.normalize();
            double w=w0*(1-.65*(i+.5)/n);
            // a little past each end, so the jagged pieces join
            Vec3d e=d.normalize().multiply(w*.4);
            if(glow<=0)m.needle(a.subtract(e),c.add(e),side,w,.5,CRACK,.88f);
            else{m.needle(a.subtract(e),c.add(e),side,w*2.6,.5,PINKC,.55f*glow);m.needle(a.subtract(e),c.add(e),side,w*.9,.5,CRACK_HOT,.9f*glow);}
        }
    }
    /** How strongly the cracks glow at {@code t}: as its last blow is loaded (light leaking out of them), blazing as it lands; a flicker at each heavy fist. */
    static float crackGlow(Beat b,float t){
        float load=.3f*Ease.smooth(t,DiamondBeatdown.DRAW,DiamondBeatdown.LOADED)+.6f*Ease.smooth(t,DiamondBeatdown.LOADED,DiamondBeatdown.FINAL);
        float blaze=1.1f*Ease.smooth(t,DiamondBeatdown.FINAL-.01f,DiamondBeatdown.FINAL+.02f)*(.85f+.15f*(float)Math.sin(t*90));
        float flick=0;int n=DiamondBeatdown.fists(b,t);
        for(int k=Math.max(0,n-3);k<n;k++)if(DiamondRushHits.heavy(k,b.seed))flick+=.45f*kick(t,DiamondBeatdown.fistAt(b,k),.07f);
        flick+=.4f*kick(DiamondBeatdown.held(t,DiamondBeatdown.FIRST,DiamondBeatdown.FIRST_STOP),DiamondBeatdown.FIRST,.1f);
        return Math.min(1.2f,Math.max(load,blaze)+flick)*(1-Ease.smooth(t,DiamondBeatdown.BREAK-.01f,DiamondBeatdown.BREAK+.01f));
    }

    // ───────────────────────────── this frame's ─────────────────────────────

    /** A beatdown this frame: it, how far in (seconds), its stand's body where it was drawn (null if not), the one struck (null when out of sight). */
    record Shown(Beat b,float t,StandPresence.Body body,LivingEntity victim){
        int seed(){return b.seed;}
        boolean scene(){return b.scene;}
        /** Whether a rock closes round them: not cut short before it does (killed by it closing, it falls apart at once). */
        boolean rock(){return b.scene&&!(b.cut&&!Float.isNaN(b.ended)&&b.ended<DiamondBeatdown.CLOSED);}
        /**
         * When its rock drawn from here falls apart (seconds since it closed: NaN not known yet): killed by it, KILLED_HOLD
         * after this client learned of it; alive and its own word never come, a little after the cutscene.
         */
        float freed(){
            if(b.killed)return b.crumbles()-DiamondBeatdown.CLOSED;
            return t>b.over()+.5f?untoldFreed(this):Float.NaN;
        }
        /** When it was cut short (NaN: not). */
        float cutAt(){return b.cut&&!Float.isNaN(b.ended)?b.ended:Float.NaN;}
        /** Whether it got as far as {@code at} (not cut short before it). */
        boolean reached(float at){float c=cutAt();return Float.isNaN(c)||c>=at;}
        int rockSeed(){return DiamondBeatdown.rockSeed(b.victim,b.fusedTick());}
    }
    /** A rock this frame: it and how long since it closed. */
    record Held(Rock r,float since){
        float freed(){return r.freed();}
        Vec3d f(){return way(r.yaw);}
    }
    private static final List<Shown> FRAME=new ArrayList<>();
    private static final List<Held> HELD=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's beatdowns and rocks (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();HELD.clear();delta=tickDelta;armsUnder=false;
        if(mc.world==null)return false;
        var on=DiamondBeatdown.onCamera();pov=on!=null&&DiamondBeatdown.povOnCamera(on,tickDelta);
        painted=DiamondStage.painting(tickDelta);
        for(var b:DiamondBeatdown.all()){
            float t=b.age(tickDelta);
            if(t<0||t>b.over()+4f)continue;
            var user=mc.world.getPlayerByUuid(b.user);
            Vec3d near=b.scene?b.hold:user==null?null:user.getPos();
            if(near==null||near.squaredDistanceTo(camera)>96*96)continue;
            LivingEntity v=b.scene&&mc.world.getEntityById(b.victim) instanceof LivingEntity l?l:null;
            FRAME.add(new Shown(b,t,DiamondPresence.body(b.user),v));
        }
        for(var r:DiamondBeatdown.rocks()){
            float since=r.age(tickDelta);
            if(since<0||since>r.freed()+CRUMBLE+.2f||r.at.squaredDistanceTo(camera)>96*96)continue;
            HELD.add(new Held(r,since));
        }
        return !FRAME.isEmpty()||!HELD.isEmpty();
    }
    /** Whether the rock's own word has come for {@code s}'s (the rock is drawn from it from then). */
    static boolean told(Shown s){
        long fused=s.b.fusedTick();
        for(var h:HELD)if(h.r.victim==s.b.victim&&h.r.fused==fused)return true;
        for(var r:DiamondBeatdown.rocks())if(r.victim==s.b.victim&&r.fused==fused)return true;
        return false;
    }
    /** When a rock drawn from its beatdown alone (its word never came) crumbles (seconds since it closed). */
    static float untoldFreed(Shown s){return s.b.over()+.5f-DiamondBeatdown.CLOSED;}

    static Paint light(FxTex.Palette pal,float alpha,float heat){return Paint.light(pal,alpha,heat);}
    static Paint ink(FxTex.Palette pal,float alpha){return Paint.ink(pal,alpha);}
    static Paint matte(FxTex.Palette pal,float alpha){return Paint.matte(pal,alpha);}
    /** 0 within a block of the camera, 1 from 2.6 blocks: what is at the lens is not laid over the screen. */
    static float near(FxTex.Mesh m,Vec3d p){
        // (2.181.0) from its own eyes the fists and their bursts are right before the lens: faded only as they come at it
        if(pov)return Ease.smooth((float)p.distanceTo(m.camera()),.45f,1f);
        return Ease.smooth((float)p.distanceTo(m.camera()),1f,2.6f);
    }
    /** (2.181.0) Whether this frame's camera is its beatdown's own eyes (set as the frame is prepared). */
    static boolean pov;
    /**
     * (2.181.0) The beatdown whose painted shot is this frame's camera (set as the frame is prepared; null if none): the
     * world is left out of it (the clip's shots have no rock in them), so its rock, its cracks, its dust and the ground's
     * light are too; its blows on their face are the clip's (big yellow smears, purple light: {@link #faced}).
     */
    static Beat painted;
    static boolean painted(Shown s){return painted!=null&&s.b==painted;}
    /** (2.181.0) Whether {@code s} is in its painted shots of their face beaten (the clip's third shot) on this frame's camera. */
    static boolean faced(Shown s){return painted(s)&&s.t>=DiamondBeatdown.FACE1&&s.t<DiamondBeatdown.POV_FROM;}
    /**
     * (2.180.0) How much of a line of light from {@code a} to {@code e} is shown: none where it passes within RAY_GONE of
     * the camera (all from RAY_CLEAR), nor where it would stretch over RAY_WIDE of the view (all under RAY_SPAN). A
     * cutscene's camera beside the rock stands where the light splashed off its face goes: a ray coming past the lens was
     * drawn across the whole screen, a beam from their chest to the edge of it.
     */
    static float ray(FxTex.Mesh m,Vec3d a,Vec3d e){return ray(m.camera(),a,e);}
    static float ray(Vec3d cam,Vec3d a,Vec3d e){
        float close=Ease.smooth((float)passes(cam,a,e),RAY_GONE,RAY_CLEAR);if(close<=0)return 0;
        return close*(1-Ease.smooth((float)span(cam,a,e),RAY_SPAN,RAY_WIDE));
    }
    static final float RAY_GONE=1.1f,RAY_CLEAR=2.2f,RAY_SPAN=38,RAY_WIDE=60;
    /** The angle (degrees) the line from {@code a} to {@code e} spans as seen from {@code c}. */
    static double span(Vec3d c,Vec3d a,Vec3d e){
        Vec3d x=a.subtract(c),y=e.subtract(c);double l=x.length()*y.length();if(l<1e-9)return 180;
        return Math.toDegrees(Math.acos(MathHelper.clamp(x.dotProduct(y)/l,-1,1)));
    }
    /** A spark tossed off a blow ({@link HeavyPunchFx#spark}), none of it where it comes past the camera. */
    static void spark(FxTex.Mesh m,FxToss toss,float age,float life,FxTex.Palette pal,float on,int seed,double width){
        if(age<0||age>=life)return;
        double[] q=toss.at(age);Vec3d at=new Vec3d(q[0],q[1],q[2]),v=new Vec3d(q[3],q[4],q[5]);
        double vl=v.length(),len=Math.max(.05,Math.min(.7,vl*.035));
        float shown=ray(m,vl>1e-3?at.subtract(v.multiply(len/vl)):at,at);if(shown<=.002f)return;
        HeavyPunchFx.spark(m,toss,age,life,pal,on*shown,seed,width);
    }
    /** How near the line from {@code a} to {@code e} comes to {@code c}. */
    static double passes(Vec3d c,Vec3d a,Vec3d e){
        Vec3d d=e.subtract(a);double l2=d.lengthSquared();if(l2<1e-8)return c.distanceTo(a);
        double u=MathHelper.clamp(c.subtract(a).dotProduct(d)/l2,0,1);
        return c.distanceTo(a.add(d.multiply(u)));
    }

    // ───────────────────────────── where things are ─────────────────────────────

    /** {@code f} (blocks ahead, right, up from the feet at its size 1) leaned {@code lean} degrees forward about its waist, as the renderer leans it. */
    static float[] leaned(float[] f,float lean){
        if(Math.abs(lean)<.01f)return f;
        double l=Math.toRadians(lean),w=CrazyDiamondRenderer.WAIST,h=f[2]-w;
        return new float[]{(float)(f[0]*Math.cos(l)+h*Math.sin(l)),f[1],(float)(w+h*Math.cos(l)-f[0]*Math.sin(l))};
    }
    /** The stances its fists are thrown from and into outside the rush: its guard, its grip, drawn back by its head, wound up, thrown, standing over them. */
    static final int[] ARMED={DiamondBeatdown.GUARD,DiamondBeatdown.GRIP,DiamondBeatdown.GRIP_COCK,DiamondBeatdown.DORA_WIND,DiamondBeatdown.DORA,DiamondBeatdown.HERO};
    /** Its fist {@code side} (0 left, 1 right) at {@code t}: its stances there, at its arms' size, leaned. Null if none of them is on. */
    static float[] fist(Beat b,float t,int side){
        float[] w=new float[CrazyDiamondStance.NAMES.size()];DiamondBeatdown.stances(b,t,w);
        float size=DiamondBeatdown.armSize(b,t),sum=0;float[] out=new float[3];
        for(int s:ARMED){
            if(w[s]<=0)continue;
            float[] f=DiamondRush.grown(b.skin,s,side,size);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[s];sum+=w[s];
        }
        if(sum<1e-3f)return null;
        for(int i=0;i<3;i++)out[i]/=sum;
        return leaned(out,DiamondBeatdown.lean(b,t));
    }
    /** Its right fist at {@code t} where the stand is drawn now. */
    static Vec3d fistOn(Shown s,float t){
        if(s.body==null)return null;
        float[] f=fist(s.b,t,1);return f==null?null:on(f,s.body);
    }
    /** Its fist {@code side} at {@code t} where the cutscene puts the stand then (not as drawn). */
    static Vec3d fistAt(Beat b,float t,int side,double scale){
        float[] f=fist(b,t,side);if(f==null)return null;
        return on(f,new StandPresence.Body(DiamondBeatdown.standFeet(b,t),b.yaw,(float)scale,null));
    }
    static double scale(Shown s){return s.body==null?1:s.body.scale();}
    /** Where a great blow lands on them (just out of their chest's front, as they are shown then, without the fists' jolts). */
    static Vec3d landsOn(Beat b,float at){return DiamondBeatdown.point(b,DiamondBeatdown.victim(b,at,false),-.3,DiamondBeatdown.CHEST);}
    /** Where on the one struck the rush's fist {@code k} lands: their face, chest or belly as it strikes, on the side it comes in on, as they are drawn now. */
    static Vec3d hitOn(Beat b,Body v,int k){
        int h=DiamondRushHits.height(DiamondBeatdown.fistStance(b,k));
        double up=h==1?1.5:h==0?1.18:.86;
        return DiamondBeatdown.point(b,v,-.3,up).add(b.r.multiply(DiamondRushHits.side(k)*.13));
    }
    /** A way out along the rock's face behind them, a little back toward its user (as a blow's light and sparks splash off it). */
    static Vec3d splash(Beat b,int sd,double back){
        double a=hash(sd)*Math.PI*2;
        return b.r.multiply(Math.cos(a)).add(0,Math.sin(a)*.85,0).subtract(b.f.multiply(back*(.6+.8*hash(sd+1)))).normalize();
    }

    // ───────────────────────────── the textured passes ─────────────────────────────

    /** Everything of this frame's beatdowns and rocks, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var s:FRAME){
            float t=s.t;
            if(t<DiamondBeatdown.LANDS+OPEN_BURST+.4f){charge(m,s);strike(m,s);opened(m,s);}
            if(!s.scene())continue;
            // (2.181.0) its painted shots have no rock nor ground in them, nor the pink light at its cocked fist (the clip's own)
            boolean bare=painted(s);
            if(!bare&&t>=DiamondBeatdown.LANDS&&t<DiamondBeatdown.WALLED+1f)raise(m,s);
            if(!bare&&t>=DiamondBeatdown.SLAMMED-.02f&&t<DiamondBeatdown.SLAMMED+.6f&&s.reached(DiamondBeatdown.SLAMMED))slam(m,s);
            if(!bare&&t>=DiamondBeatdown.COCK-.05f&&t<DiamondBeatdown.FIRST+.05f)cock(m,s);
            if(t>=DiamondBeatdown.COCKED&&t<DiamondBeatdown.FIRST+FIRST_BURST+.9f)first(m,s);
            if(t>=DiamondBeatdown.BARRAGE_FROM&&t<DiamondBeatdown.DRAW+1f){rush(m,s);blows(m,s);}
            if(t>=DiamondBeatdown.DRAW&&t<DiamondBeatdown.FINAL+.05f)load(m,s);
            if(t>=DiamondBeatdown.LOADED&&t<DiamondBeatdown.BREAK+FINAL_BURST+1f)last(m,s);
            if(t>=DiamondBeatdown.MEND-.05f&&t<DiamondBeatdown.CLOSED+.9f)mend(m,s);
            if(!bare&&!m.light())dust(m,s);
        }
        for(var h:HELD)crumbleDust(m,h);
    }
    /** The opening punch's charge: light drawn in to its cocked fist as it winds up, gone as it lands (or stops short). */
    static void charge(FxTex.Mesh m,Shown s){
        float t=s.t,LANDS=DiamondBeatdown.LANDS;if(t>=LANDS+.01f||s.body==null)return;
        float a=Ease.smooth(t,.05f,DiamondBeatdown.WOUND);
        if(!Float.isNaN(s.b.stopped))a*=1-Ease.smooth(t,s.b.stopped,s.b.stopped+.06f);
        if(a<=.002f)return;
        Vec3d p=fistOn(s,t);if(p==null)return;
        double sc=s.body.scale();int seed=s.seed();
        float build=Ease.smooth(t,.05f,LANDS-.06f),pulse=.5f+.5f*(float)Math.sin(t*46);
        m.sprite(p,(.42+.3*build+.04*pulse)*sc,-t*1.4,Book.SWIRL,(t-.05f)*2.4f,light(PINK,.72f*a,1.1f+.35f*build).seed(seed+61));
        m.sprite(p,(.3+.2*build+.05*pulse)*sc,0,Shape.GLOW,light(PINK,.34f*a,1.05f));
        m.sprite(p,(.22+.26*build+.05*pulse)*sc,t*1.4,Shape.FLARE,light(PINK,.8f*a,1.45f).seed(seed));
        motes(m,p,t,.06f,LANDS,a,sc,seed,PINK,1.4);
    }
    /** Motes of light drawn in to {@code p} from {@code from} to {@code to} (seconds), each a streak that runs faster as it nears. */
    static void motes(FxTex.Mesh m,Vec3d p,float t,float from,float to,float a,double sc,int seed,FxTex.Palette pal,double reach){
        for(int k=0;k<12;k++){
            float born=from+(to-from-.22f)*(float)hash(seed+k*3),u=(t-born)/.22f;if(u<0||u>=1)continue;
            double az=hash(seed+k*5)*Math.PI*2+u*1.4,el=(hash(seed+k*7)-.5)*2.2,r=(reach*(1-u)*(1-u)*(.5+.5*hash(seed+k*11))+.1)*sc;
            Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
            Vec3d head=p.add(d.multiply(r)),tail=p.add(d.multiply(r+(.14+.4*u)*sc));
            float al=a*(float)Math.sin(Math.PI*Math.min(1,u*1.15+.15));
            al*=ray(m,tail,head);if(al<=.002f)continue;
            m.stretch(tail,head,(.04+.02*u)*sc,Shape.SPARK,light(pal,al,1.35f).seed(seed+k));
        }
    }
    /** The opening punch thrown: a smear of light after the fist (inked round its edge), worn away from its tail as it lands. */
    static void strike(FxTex.Mesh m,Shown s){
        float t=s.t,LOAD=DiamondBeatdown.LOAD,LANDS=DiamondBeatdown.LANDS;
        if(s.body==null||t<LOAD+.02f||t>LANDS+.2f)return;
        float a=Ease.smooth(t,LOAD+.02f,LOAD+.06f);
        if(!Float.isNaN(s.b.stopped)&&s.b.stopped<LANDS)a*=1-Ease.smooth(t,s.b.stopped,s.b.stopped+.06f);
        if(a<=0)return;
        float wear=Ease.smooth(t,LANDS-.005f,LANDS+.17f);if(wear>=1)return;
        Vec3d start=fistOn(s,LOAD),end=fistOn(s,Math.min(t,LANDS));if(start==null||end==null)return;
        smear(m,start,end,.3*s.body.scale(),a,wear,s.seed()+3);
    }
    /** A streak of light over a great blow's last stretch, from {@code start} to {@code end} (light only), worn {@code wear} from its tail. */
    static void streak(FxTex.Mesh m,Vec3d start,Vec3d end,double half,float a,float wear,int seed){
        Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4||a<=0||wear>=1)return;
        Vec3d dir=along.normalize(),tail=start.lerp(end,.5),head=end.add(dir.multiply(.1));
        float shown=Math.min(near(m,end),near(m,tail));if(shown<=0)return;
        m.stretch(tail,head,half,Shape.SMEAR,light(PINK,.7f*a*shown,1.25f).worn(wear,.3f).seed(seed));
    }
    /** A smear of light from {@code start} to {@code end} (inked round its edge), worn {@code wear} from its tail. */
    static void smear(FxTex.Mesh m,Vec3d start,Vec3d end,double half,float a,float wear,int seed){
        Vec3d along=end.subtract(start);if(along.lengthSquared()<1e-4||a<=0||wear>=1)return;
        Vec3d dir=along.normalize(),tail=start.add(along.multiply(.06)),head=end.add(dir.multiply(.12));
        float shown=Math.min(near(m,end),near(m,start.lerp(end,.35)));if(shown<=0)return;
        m.stretch(tail,head,half,Shape.SMEAR,ink(PINK,.3f*a*shown).worn(wear,.25f).seed(seed));
        m.stretch(tail,head,half,Shape.SMEAR,light(PINK,.82f*a*shown,1.2f).worn(wear,.25f).seed(seed));
    }
    /**
     * Where the opening punch lands: a burst playing out (inked), a glint, a ring square to the punch (a guard's blue on
     * one it breaks; small, in the air, on no one); on whom it struck, light sprayed out of their back.
     */
    static void opened(FxTex.Mesh m,Shown s){
        var b=s.b;float LANDS=DiamondBeatdown.LANDS,at=b.scene?LANDS:b.landedAt;
        if(Float.isNaN(at)||!Float.isNaN(b.stopped)&&b.stopped<LANDS)return;
        float age=s.t-at;if(age<-.01f||age>=OPEN_BURST)return;
        Vec3d p=b.scene?DiamondBeatdown.point(b,DiamondBeatdown.victim(b,LANDS,false),-.32,1.25):fistOn(s,LANDS);
        if(p==null)return;
        boolean guard=!b.scene&&b.broke,none=!b.scene&&b.met<0;
        burst(m,b,p,b.f,age,OPEN_BURST,none?.55:.9,guard?GUARD_BLUE:PINK,s.seed()+5,b.scene?10:0,1,false);
    }
    /**
     * A burst's ray {@code k}, {@code len} blocks out: from and to. Splashed, off the rock's face behind them (out along it
     * from round them, a little back toward its user); else out the far side of the blow.
     */
    static Vec3d[] burstRay(Beat b,Vec3d p,Vec3d go,double len,int seed,int k,boolean splashed){
        Vec3d d,q;
        if(splashed){
            d=splash(b,seed+k*5,.35);
            q=p.add(go.multiply(.45)).add(d.multiply(.3+len*.5));
        }else{
            Vec3d side=b.r,upv=up(go,side);
            double ang=hash(seed+k*5)*Math.PI*2,spread=.12+.35*hash(seed+k*7);
            d=go.add(side.multiply(Math.cos(ang)*spread)).add(upv.multiply(Math.sin(ang)*spread)).normalize();
            q=p.add(go.multiply(.55)).add(d.multiply(.15+len*.5));
        }
        return new Vec3d[]{q,q.add(d.multiply(len*.6+.05))};
    }
    /** A rush blow's ray {@code k} off the rock behind them, {@code len} blocks out: from and to. */
    static Vec3d[] blowRay(Beat b,Vec3d at,Vec3d go,double len,int seed,int k){
        Vec3d d=splash(b,seed+k*5+3,.35),q=at.add(go.multiply(.4)).add(d.multiply(.25+len*.5));
        return new Vec3d[]{q,q.add(d.multiply(len*.6+.05))};
    }
    /**
     * A blow's burst at {@code p} going {@code go}, {@code age} into its {@code life}: the burst playing out (inked), a
     * glint, a ring square to the blow; {@code rays} lines of light sprayed out the far side, {@code far} times as long
     * (splashed out along the rock's face behind them, {@code splashed}).
     */
    static void burst(FxTex.Mesh m,Beat b,Vec3d p,Vec3d go,float age,float lifeTime,double half,FxTex.Palette pal,int seed,int rays,double far,boolean splashed){
        float life=Math.max(0,age)/lifeTime,la=Ease.smooth(age,-.006f,.012f)*near(m,p);
        if(life>=1||la<=0)return;
        Vec3d side=b.r,upv=up(go,side);double turn=hash(seed)*Math.PI*2;
        m.sprite(p,half,turn,Book.BURST,life,ink(pal,.72f*la).seed(seed+7));
        m.sprite(p,half,turn,Book.BURST,life,light(pal,.92f*la,1.15f).seed(seed+7));
        float kick=la*(1-life)*(1-life);
        m.sprite(p,half*.6,turn*.3,Shape.FLARE,light(pal,kick,1.6f).seed(seed+1));
        double R=(.1+.85*half*Ease.out(life,0,1))/RING_B_FRONT;
        m.plane(p.add(go.multiply(.1)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(pal,.6f*la*(1-life),1.05f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+3));
        float sp=la*(1-Ease.smooth(life,.3f,1));
        if(sp>0)for(int k=0;k<rays;k++){
            Vec3d[] r=burstRay(b,p,go,(.5+.9*hash(seed+k*11))*far*Ease.out(life,0,.6f),seed,k,splashed);
            float shown=ray(m,r[0],r[1]);if(shown<=.002f)continue;
            m.stretch(r[0],r[1],.05,Shape.STREAK,light(pal,sp*shown,k%4==0?1.5f:1.15f).worn(Ease.smooth(life,.4f,1),.2f).seed(seed+k*3));
        }
    }
    /**
     * The rock mended behind them, in the restoring light's yellow: in its fist and glints streaming from it through them
     * down to the ground behind them as it breaks; glints on every piece coming up out of it; as the rock is whole, a
     * flash on its face, a ring along the ground, glints rising off its top.
     */
    static void raise(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,from=DiamondBeatdown.WALL_FROM,to=DiamondBeatdown.WALLED;
        if(!s.reached(from))return;
        int seed=s.seed()+901,rs=s.rockSeed();
        float lit=Ease.smooth(t,from-.18f,from)*(1-Ease.smooth(t,to,to+.3f));
        Vec3d foot=wallMid(b).add(0,.15,0);
        Vec3d fist=fistOn(s,t);
        if(lit>.003f&&fist!=null){
            double sc=s.body.scale();float tw=.72f+.28f*(float)Math.sin(t*29+seed);
            m.sprite(fist,.38*sc,0,Shape.GLOW,light(RESTORE,.34f*lit*near(m,fist),1.05f));
            m.sprite(fist,.26*sc,t*1.9,Shape.FLARE_B,light(RESTORE,.75f*lit*tw*near(m,fist),1.55f).seed(seed+5));
            // glints streaming from the fist, through them, down into the ground behind them
            Vec3d via=DiamondBeatdown.chest(b,DiamondBeatdown.victim(b,t,false));
            for(int k=0;k<10;k++){
                float u=(float)(((t-from+.18)*1.6+k/10.0)%1.0);if(u<0)u+=1;
                Vec3d q=u<.5?fist.lerp(via,u*2):via.lerp(foot,u*2-1);
                q=q.add(0,Math.sin(Math.PI*u)*.18,0);
                m.sprite(q,.1+.05*Math.sin(Math.PI*u),t*3+k,Shape.FLARE_B,light(RESTORE,.85f*lit*(float)Math.sin(Math.PI*u)*near(m,q),1.6f).seed(seed+k*7));
            }
            m.sprite(foot,1.1,0,Shape.GLOW,light(RESTORE,.32f*lit*near(m,foot),1.05f));
        }
        // glints on every piece coming up
        for(int k=0;k<ROCK_PIECES;k++){
            var p=wallPiece(b,rs,k,t);if(p==null||p.rim()<=.003f)continue;
            float tw=.55f+.45f*(float)Math.sin(t*(21+3*k)+k*2.3);
            m.sprite(p.at(),Math.min(p.size()*1.1,.7),t*2+k,Shape.FLARE_B,light(RESTORE,.5f*p.rim()*tw*near(m,p.at()),1.6f).seed(seed+k*13));
        }
        // the rock whole: a flash on its face, a ring along the ground round it, glints rising off its top
        float age=t-to;if(age<-.02f||age>=.7f)return;
        float a0=Math.max(0,age),life=a0/.7f,la=Ease.smooth(age,-.015f,.01f),kick=la*(1-life)*(1-life);
        Vec3d at=face(b).add(0,1.4,0).subtract(b.f.multiply(.1)),g=wallMid(b).add(0,.06,0);
        float shown=near(m,at);
        m.sprite(at,1.0,hash(seed)*6,Shape.FLARE,light(RESTORE,.85f*kick*shown,1.7f).seed(seed+21));
        m.sprite(at,1.4,0,Shape.GLOW,light(RESTORE,.36f*la*(1-life)*shown,1.1f));
        double R=(.6+2.2*Ease.out(life,0,.7f))/RING_B_FRONT;
        m.plane(g,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(RESTORE,.5f*la*(1-life),.8f).worn(Ease.smooth(life,.35f,1),.2f).seed(seed+23));
        for(int k=0;k<12;k++){
            float born=.02f*k,u=(age-born)/(.45f+.2f*(float)hash(seed+k*3));if(u<0||u>=1)continue;
            Vec3d q=face(b).add(b.r.multiply((hash(seed+k*5)-.5)*2)).add(b.f.multiply(.3+.8*hash(seed+k*7))).add(0,2.3+1.2*Ease.out(u,0,1),0);
            m.sprite(q,.09+.05*(1-u),u*3+k,Shape.FLARE_B,light(RESTORE,(1-u)*(1-u)*la*near(m,q),1.6f).seed(seed+k*11));
        }
    }
    /** Their back slammed against the rock: a burst on its face behind them, a ring of speed lines and a soft ring of pressure out along it, light splashed off it. */
    static void slam(FxTex.Mesh m,Shown s){
        var b=s.b;float age=s.t-DiamondBeatdown.SLAMMED;if(age<-.02f||age>=.6f)return;
        int seed=s.seed()+251;
        Vec3d p=onFace(b,0,origin(b)+.15,DiamondBeatdown.SLAMMED).subtract(b.f.multiply(.05));
        burst(m,b,p,b.f.multiply(-1),age,.36f,.62,PINK,seed,8,.9,true);
        float a0=Math.max(0,age),la=Ease.smooth(age,-.01f,.01f)*near(m,p),life=a0/.5f;
        if(life<1&&la>0){
            Vec3d upv=new Vec3d(0,1,0);
            double L=.9+1.5*Ease.out(life,0,1);
            m.plane(p,b.r.multiply(L),upv.multiply(L),Shape.RING_LINES,light(PINK,.5f*la*(1-life),1.15f).worn(Ease.smooth(life,.3f,.85f),.2f).seed(seed+11));
            double P=(.3+1.2*Ease.out(life,0,1))/RING_SOFT_FRONT;
            m.plane(p.add(b.f.multiply(-.02)),b.r.multiply(P),upv.multiply(P),Shape.RING_SOFT,light(PINK,.4f*la*(1-life),1.05f).seed(seed+13));
        }
    }
    /** Its fist drawn back by its head: light drawn in to it, quicker and quicker, lightning crackling round it, gone as it is thrown. */
    static void cock(FxTex.Mesh m,Shown s){
        float t=s.t,from=DiamondBeatdown.COCK,to=DiamondBeatdown.FIRST;
        float a=Ease.smooth(t,from,from+.06f)*(1-Ease.smooth(t,to-.02f,to+.02f));if(a<=.002f)return;
        Vec3d p=fistOn(s,t);if(p==null)return;
        double sc=scale(s);int seed=s.seed()+301;
        float build=Ease.smooth(t,from,DiamondBeatdown.COCKED),pulse=.5f+.5f*(float)Math.sin(t*(50+40*build));
        m.sprite(p,(.46+.32*build+.05*pulse)*sc,-t*2.2,Book.SWIRL,(t-from)*3.2f,light(PINK,.8f*a,1.2f+.4f*build).seed(seed+61));
        m.sprite(p,(.34+.22*build+.06*pulse)*sc,0,Shape.GLOW,light(PINK,.42f*a,1.05f));
        m.sprite(p,(.26+.3*build+.06*pulse)*sc,t*1.8,Shape.FLARE,light(PINK,.9f*a,1.55f).seed(seed));
        motes(m,p,t,from-.04f,to,a,sc,seed,PINK,1.6);
        for(int k=0;k<3;k++){
            int sd=seed+k*13+(int)(t*24)*7;
            Vec3d d=new Vec3d(hash(sd)-.5,hash(sd+1)-.2,hash(sd+2)-.5);if(d.lengthSquared()<1e-4)continue;
            crackle(m,p,d.normalize(),(.3+.3*hash(sd+3))*sc,sd,.6f*a*build);
        }
    }
    /** A crackle of pink lightning from {@code p} out along {@code d}, {@code len} blocks: a jagged line of light, white at its heart. */
    static void crackle(FxTex.Mesh m,Vec3d p,Vec3d d,double len,int seed,float a){
        if(a<=.01f)return;
        Vec3d sd=d.crossProduct(new Vec3d(0,1,0));if(sd.lengthSquared()<1e-6)sd=new Vec3d(1,0,0);sd=sd.normalize();Vec3d upv=sd.crossProduct(d).normalize();
        Vec3d prev=p;int n=5;
        for(int i=1;i<=n;i++){
            double u=i/(double)n;
            Vec3d q=p.add(d.multiply(len*u));
            if(i<n)q=q.add(sd.multiply((hash(seed+i*7)-.5)*len*.32)).add(upv.multiply((hash(seed+i*11)-.5)*len*.32));
            float shown=ray(m,prev,q);
            if(shown>.002f)m.stretch(prev,q,.03,Shape.STREAK,light(PINK,a*shown,1.75f).seed(seed+i));
            prev=q;
        }
    }
    /**
     * (2.181.0) A crackle of lightning in {@code pal} from {@code p} out along {@code d}, {@code len} blocks, faded only
     * right at the lens (from its own eyes the hits are a block or two off it: the clip's purple lightning on them).
     */
    static void zap(FxTex.Mesh m,Vec3d p,Vec3d d,double len,int seed,float a,FxTex.Palette pal){zap(m,p,d,len,seed,a,pal,.022);}
    /** (2.185.0) The same lightning, of a given width (the crackle over them through the rush is thicker, to read on a phone). */
    static void zap(FxTex.Mesh m,Vec3d p,Vec3d d,double len,int seed,float a,FxTex.Palette pal,double w){
        if(a<=.01f)return;
        Vec3d sd=d.crossProduct(new Vec3d(0,1,0));if(sd.lengthSquared()<1e-6)sd=new Vec3d(1,0,0);sd=sd.normalize();Vec3d upv=sd.crossProduct(d).normalize();
        Vec3d prev=p;int n=5;
        for(int i=1;i<=n;i++){
            double u=i/(double)n;
            Vec3d q=p.add(d.multiply(len*u));
            if(i<n)q=q.add(sd.multiply((hash(seed+i*7)-.5)*len*.38)).add(upv.multiply((hash(seed+i*11)-.5)*len*.38));
            float shown=near(m,q);
            if(shown>.002f)m.stretch(prev,q,w,Shape.STREAK,light(pal,a*shown,1.8f).seed(seed+i));
            prev=q;
        }
    }
    /**
     * Its great blow: a smear after the fist; where it lands, a big burst (its life held through the hit-stop), light
     * splashed out along the rock's face behind them, a soft ring of pressure spreading over it, rings of speed lines,
     * sparks bouncing back off it, lightning.
     */
    static void first(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,from=DiamondBeatdown.COCKED,at=DiamondBeatdown.FIRST;
        double sc=scale(s);int seed=s.seed()+401;
        if(t<at+.25f){
            Vec3d start=fistAt(b,from,1,sc),head=fistAt(b,Math.min(t,at),1,sc);
            if(start!=null&&head!=null)streak(m,start,head,.2*sc,Ease.smooth(t,from,from+.03f),Ease.smooth(t,at+DiamondBeatdown.FIRST_STOP,at+DiamondBeatdown.FIRST_STOP+.12f),seed+3);
        }
        if(t<at-.01f)return;
        // its life held through the hit-stop
        float age=DiamondBeatdown.held(t,at,DiamondBeatdown.FIRST_STOP)-at;
        Vec3d p=landsOn(b,at),go=b.f;
        burst(m,b,p,go,age,FIRST_BURST,FIRST_HALF,PINK,seed+5,14,1.5,true);
        float life=Math.min(1,Math.max(0,age)/FIRST_BURST),la=Ease.smooth(age,-.006f,.012f)*near(m,p);
        Vec3d side=b.r,upv=up(go,side);
        if(life<1&&la>0){
            m.sprite(p,.55,hash(seed)*6,Shape.FLARE_B,light(PINK,.85f*la*(1-life)*(1-life),1.75f).seed(seed+9));
            m.sprite(p,.9,0,Shape.GLOW,light(PINK,.3f*la*(1-life),1.05f));
            double L=1.4+1.6*Ease.out(life,0,1);
            m.plane(p.add(go.multiply(.2)),side.multiply(L),upv.multiply(L),Shape.RING_LINES,light(PINK,.6f*la*(1-life),1.2f).worn(Ease.smooth(life,.3f,.85f),.2f).seed(seed+11));
        }
        // a soft ring of pressure spreading over the rock's face behind them
        float ring=Math.max(0,age)/.5f;
        Vec3d wallAt=onFace(b,0,origin(b),at).subtract(b.f.multiply(.03));
        if(ring<1&&la>0){double P=(.4+1.6*Ease.out(ring,0,1))/RING_SOFT_FRONT;m.plane(wallAt,side.multiply(P),new Vec3d(0,P,0),Shape.RING_SOFT,light(PINK,.5f*la*(1-ring),1.05f).seed(seed+15));}
        if(m.light()&&age>=0){
            double ground=Math.min(b.pin.y,b.wall.y)+.03;
            for(int k=0;k<14;k++){
                int sd=seed+k*17;float sl=.45f+.35f*(float)hash(sd+51);if(age>=sl)continue;
                Vec3d d=splash(b,sd+53,.7);double speed=2.6+3*hash(sd+59);
                spark(m,FxToss.over(wallAt.subtract(b.f.multiply(.1)),d.multiply(speed),3.0,17,ground,.36,.6),age,sl,PINK,Ease.smooth(age,0,.01f),sd,.04);
            }
            float zap=1-Ease.smooth(age,.05f,.3f);
            for(int k=0;k<3;k++){int sd=seed+k*29+(int)(t*20)*3;Vec3d d=splash(b,sd,.3);crackle(m,p,d,.5+.5*hash(sd+2),sd,.7f*zap*la);}
        }
    }
    /** The rush: its fists' smears (the body's, inked), a faint cone of air ahead of it. Their bursts are on whom they land ({@link #blows}). */
    static void rush(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,u=t-DiamondBeatdown.FISTS_FROM,end=DiamondBeatdown.DRAW-DiamondBeatdown.FISTS_FROM;
        // (2.181.0) from its own eyes: the flurry's fists shot out of the screen, not its own arms
        if(pov&&DiamondBeatdown.pov(b,t)){flurry(m,s);return;}
        if(s.body==null||u<0)return;
        float arms=DiamondBeatdown.armSize(b,t),half=DiamondRush.HALF;double sc=s.body.scale(),sz=DiamondRushFx.SIZE*arms*sc;
        int now=(int)Math.floor(u/half),seed=b.seed;
        for(int k=Math.max(0,now-2);k<=now;k++){
            float begins=k*half,impact=DiamondRushHits.impact(k,seed),lands=begins+impact*half;if(begins>=end)break;
            float[] from=DiamondRush.grown(b.skin,k==0?DiamondBeatdown.READY:DiamondBeatdown.fistStance(b,k-1),k&1,arms);
            float[] stop=DiamondRush.grown(b.skin,DiamondBeatdown.fistStance(b,k),k&1,arms*(1+DiamondRush.STRETCH));
            Vec3d f0=on(from,s.body),f1=on(stop,s.body),along=f1.subtract(f0);
            if(along.lengthSquared()<1e-4)continue;
            float struck=Math.min(u,Math.min(lands,end)),strike=(struck-begins)/half;
            float landed=lands<=end?u-lands:u-end;
            float a=Ease.smooth(strike/impact,.05f,.3f),wear=Ease.smooth(landed,-.01f,.07f);
            if(a<=0||wear>=1)continue;
            // (2.181.0) from its own eyes only the far end of each smear (it starts under the lens)
            Vec3d head=f0.lerp(f1,DiamondRushHits.out(strike,impact)),tail=f0.add(along.multiply(pov?.5:.12));
            if(head.subtract(tail).lengthSquared()<1e-4)continue;
            int sd=seed+k*7;
            if(faced(s)){faceSmear(m,f0,f1,head,a,wear,sd);continue;}
            a*=near(m,head);if(a<=.003f)continue;
            m.stretch(tail,head,.24*sz,Shape.SMEAR,ink(PINK,.42f*a).worn(wear,.25f).seed(sd));
            m.stretch(tail,head,.24*sz,Shape.SMEAR,light(PINK,.75f*a,1.15f).worn(wear,.25f).seed(sd));
        }
        float on=DiamondBeatdown.barrage(t);
        // (the cone of air ahead of it is round its eyes when they are the camera: not drawn then; nor in its painted shots)
        if(on>0&&!pov&&!painted(s)){
            Vec3d w=b.f,c=DiamondRushFx.front(b.skin,s.body,arms);
            float flicker=.78f+.22f*(float)Math.sin(t*Math.PI/half);
            FxMeshes.cone(m,c.subtract(w.multiply(.15*sc)),w,1.8*sc,.16*sc,.62*sc,t*7f,.18f*on*flicker*near(m,c.add(w.multiply(.9*sc))),Paint.flow(PINK,1,1.0f).seed(seed+91),12,24);
        }
    }
    /**
     * (2.181.0) Each fist on their face, as the clip's third shot has it: no fist to be seen in its light, a big smear of
     * yellow light from back along its way (out of the frame's side) to where it lands, a white-yellow core, an orange
     * edge; worn away from its tail as it lands. {@code f0} where the fist was thrown from, {@code f1} where it stops,
     * {@code head} where it is now.
     */
    static void faceSmear(FxTex.Mesh m,Vec3d f0,Vec3d f1,Vec3d head,float a,float wear,int sd){
        Vec3d along=f1.subtract(f0);double len=along.length();if(len<1e-4)return;
        Vec3d go=along.multiply(1/len),tail=head.subtract(go.multiply(FACE_SMEAR_BACK));
        float shown=a*(1-wear*wear);if(shown<=.003f)return;
        m.stretch(tail,head,FACE_SMEAR,Shape.SMEAR_B,light(RESTORE,.5f*shown,1.05f).worn(wear,.35f).seed(sd));
        m.stretch(tail,head,FACE_SMEAR*.62,Shape.SMEAR,light(RESTORE,.85f*shown,1.3f).worn(wear,.3f).seed(sd+1));
        m.stretch(tail.add(go.multiply(FACE_SMEAR_BACK*.35)),head,FACE_SMEAR*.22,Shape.STREAK,light(RESTORE,.9f*shown,1.65f).worn(wear,.3f).seed(sd+2));
    }
    /** How wide (blocks, half) the yellow smear of a fist on their face is; how far back along its way it reaches (out of the frame). */
    static final double FACE_SMEAR=.3,FACE_SMEAR_BACK=2.4;
    /**
     * (2.181.0) A fist landing on their face in the clip's third shot: no burst, but a purple light swelling where it
     * lands (a heavy one's more), a hot yellow flash at its heart, a few orange sparks off it.
     */
    static void faceBlow(FxTex.Mesh m,Shown s,Hit h){
        var b=s.b;float life=h.age/FACE_BLOW;if(life>=1)return;
        float a=Ease.smooth(h.age,0,.012f)*(1-life);if(a<=.003f)return;
        double size=(h.heavy?.62:.42)*(.85+.3*hash(h.seed+5));
        m.sprite(h.at,size*(1+.5*Ease.out(life,0,1)),0,Shape.GLOW,light(XCHARA,.75f*a*(1-life),1.1f));
        m.sprite(h.at,size*.85,hash(h.seed)*6,Shape.FLARE_B,light(XCHARA,.6f*a*(1-life),1.4f).seed(h.seed+1));
        float hot=a*(float)Math.pow(1-Math.min(1,h.age/.05f),2);
        if(hot>.003f)m.sprite(h.at,size*.45,hash(h.seed+2)*6,Shape.FLARE,light(RESTORE,hot,1.7f).seed(h.seed+2));
        if(!m.light())return;
        double ground=Math.min(b.pin.y,b.wall.y)+.03;
        for(int k=0;k<(h.heavy?7:3);k++){
            int sd=h.seed+k*17;float sl=.3f+.25f*(float)hash(sd+51);if(h.age>=sl)continue;
            Vec3d d=splash(b,sd+53,.2);double speed=1.6+2.4*hash(sd+59);
            spark(m,FxToss.over(h.at,d.multiply(speed),3.0,17,ground,.36,.6),h.age,sl,RESTORE,Ease.smooth(h.age,0,.01f),sd,.03);
        }
    }
    /** How long a fist's light on their face lasts (seconds). */
    static final float FACE_BLOW=.26f;
    /**
     * (2.181.0) The flurry's fists from its own eyes (DiamondFlurry), in the clip's yellow light: each one's arm behind
     * it back to the frame's edge it came from as it flies (the clip's anime arm: an olive and pale yellow cel-shaded
     * stroke as wide as its forearm all along with its ink round it, a faint streak of yellow light down a heavy one's;
     * worn away from its tail as it lands: {@link #arms}), and a small flash where it is fired from just in front of the
     * lens.
     */
    static void flurry(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;
        // its arms (the clip's: khaki arms from the frame's edges onto them), unless they are on the screen already
        // (drawn before the effect layer, {@link #under}: solid, not light)
        if(m.light()||!armsUnder)arms(m,s);
        aura(m,s);
        for(var f:DiamondFlurry.seen(b,t,delta)){
            int sd=b.seed+f.k()*131;
            float at=DiamondFlurry.lands(b,f.k());
            // fired: a small flash where it leaves (no ring of air: so near the lens it was a ring across the frame,
            // the clip has none)
            float fired=t-(at-DiamondFlurry.thrust(f.k()));
            if(fired>=0&&fired<.07f){
                float k=1-fired/.07f;
                m.sprite(f.at(.06f),.07+.06*(1-k),fired*20,Shape.FLARE,light(RESTORE,.6f*k*k,1.5f).seed(sd+3));
            }
        }
    }
    /**
     * (2.185.0) From its own eyes, the clip's: a violet aura round them as the flurry lands (behind them, so that it
     * rims them, brighter on a heavy fist), sparkles of it twinkling round them, a white glare over them flickering with
     * its fists (a heavy one's a flash). The user: "이펙트가 너무 약하고".
     */
    static final float POV_AURA=.75f,POV_GLARE=.4f;
    static void aura(FxTex.Mesh m,Shown s){
        if(!m.light())return;
        var b=s.b;float t=s.t;
        float in=Ease.smooth(t,DiamondFlurry.FROM,DiamondFlurry.FROM+.12f)*(1-Ease.smooth(t,DiamondBeatdown.FINAL-.06f,DiamondBeatdown.FINAL));
        if(in<=.003f)return;
        Body v=DiamondBeatdown.victim(b,Math.min(t,DiamondBeatdown.FINAL-.01f));
        Vec3d side=b.r;
        Vec3d back=DiamondBeatdown.point(b,v,.3,1.05),front=DiamondBeatdown.point(b,v,-.4,1.15);
        float pulse=.85f+.15f*(float)Math.sin(t*38),heavy=0;
        for(var x:DiamondFlurry.blows(b,t,6))if(x.heavy())heavy=Math.max(heavy,FxLib.kick(t,x.at(),.08f));
        m.sprite(back,1.4*pulse,t*.6,Shape.GLOW,light(XCHARA,POV_AURA*in,1.1f).seed(b.seed+899));
        m.sprite(back,.95,-t*.9,Shape.GLOW,light(XCHARA,.5f*in*(.6f+.4f*heavy),1.3f).seed(b.seed+901));
        m.sprite(front,.7+.35*heavy,t*3,Shape.GLOW,light(WHITE,(POV_GLARE*(.55f+.45f*pulse)+.45f*heavy)*in*near(m,front),1.2f).seed(b.seed+903));
        for(int k=0;k<16;k++){
            int sd=b.seed+907+k*37;float life=.35f+.25f*(float)hash(sd),ph=(float)((t+hash(sd+1)*life)/life);
            int round=(int)Math.floor(ph);float u=ph-round;int rs=sd+round*11;
            Vec3d p=DiamondBeatdown.point(b,v,-.2+.5*hash(rs+4),.35+1.5*hash(rs+3)).add(side.multiply((hash(rs+2)-.5)*1.4));
            float a=in*(float)Math.sin(Math.PI*u);a*=a;
            if(a>.003f)m.sprite(p,.07+.09*hash(rs+5),hash(rs+6)*6,Shape.FLARE,light(k%3==0?WHITE:XCHARA,a,1.7f).seed(rs));
        }
        // (2.185.0) purple lightning crackling over them all through the rush (the clip's), each bolt anew every few frames
        for(int k=0;k<POV_CRACKLE;k++){
            int sd=b.seed+1931+k*53,round=(int)Math.floor(t/.05f+hash(sd)*3);int rs=sd+round*17;
            if(hash(rs+9)<.35)continue;
            Vec3d p=DiamondBeatdown.point(b,v,-.15+.3*hash(rs+1),.3+1.5*hash(rs+2)).add(side.multiply((hash(rs+3)-.5)*.9));
            Vec3d d=new Vec3d(hash(rs+4)-.5,hash(rs+5)-.35,hash(rs+6)-.5);if(d.lengthSquared()<1e-4)continue;
            zap(m,p,d.normalize(),.3+.35*hash(rs+7)+.25*heavy,rs,(.75f+.25f*heavy)*in,k%4==0?WHITE:XCHARA,.04+.025*heavy);
        }
    }
    /**
     * (2.181.0) The flurry's arms from its own eyes: from where each fist was shot out of the screen to the fist, a khaki
     * stroke with its ink round it (the matte pass; a heavy one's streak of yellow light down it, the light pass), worn
     * from its tail once it has landed; the far ones first (they are drawn without depth of their own: the near over them).
     */
    static void arms(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t;
        var fists=new ArrayList<>(DiamondFlurry.seen(b,t,delta));
        Vec3d eye=m.camera();
        fists.sort((x,y)->Double.compare(y.at(Math.min(1,y.in())).squaredDistanceTo(eye),x.at(Math.min(1,x.in())).squaredDistanceTo(eye)));
        for(var f:fists){
            int sd=b.seed+f.k()*131;float in=Math.min(1,f.in());
            float since=t-DiamondFlurry.lands(b,f.k());
            float wear=Ease.smooth(since,-.005f,DiamondFlurry.SEEN*.6f),a=f.alpha()*(1-wear);
            if(a<=.01f||in<=FLURRY_ARM_SHOWS)continue;
            // from out past the frame's edge (on back along its line toward the lens, no nearer than FLURRY_ARM_NEAR) to the fist
            Vec3d head=f.at(in),tail=armTail(eye,f);
            Vec3d d=head.subtract(tail),side=d.crossProduct(eye.subtract(tail.add(head).multiply(.5)));
            if(d.lengthSquared()<=1e-4||side.lengthSquared()<=1e-10)continue;
            // lit from above: its lit half (the shape's +v) up
            side=side.normalize();if(side.y<0)side=side.multiply(-1);
            // as wide as its fist's forearm all along (the frame's perspective widens it toward the lens)
            double w=FLURRY_ARM_HALF*f.size();
            m.stretch(tail,head,side,w,Shape.LIMB,matte(FxTex.Palette.ARM,FLURRY_ARM_SHOWN*a).worn(wear,.3f).seed(sd+5));
            if(f.heavy())m.stretch(tail,head,side,w*.3,Shape.STREAK,light(RESTORE,.22f*a,1.4f).worn(wear,.3f).seed(sd+1));
        }
    }
    /**
     * (2.181.0) Whether this frame's flurry arms are on the screen already ({@link #under}: the effect layer's frames,
     * before it; its matte pass then leaves them out).
     */
    static boolean armsUnder;
    /**
     * (2.181.0) What of it is solid and drawn like the effects, on the screen before the effect layer: the flurry's arms
     * from its own eyes (in the layer their khaki over the clip's green would be taken for light added, and bloom and
     * linger pink). Tested against the scene's depth (their fists' far ends sink into the one they strike), not written to it.
     */
    static void under(org.joml.Matrix4f matrix,Vec3d camera,double ticks){
        armsUnder=false;
        if(!pov)return;
        List<Shown> rushing=new ArrayList<>();
        for(var s:FRAME)if(s.scene()&&flurrying(s))rushing.add(s);
        if(rushing.isEmpty())return;
        var m=FxTex.begin(matrix,camera,false,ticks);if(m==null)return;
        for(var s:rushing)arms(m,s);
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();com.mojang.blaze3d.systems.RenderSystem.depthMask(false);com.mojang.blaze3d.systems.RenderSystem.disableCull();
        FxTex.end(m,false,1,0);
        armsUnder=true;
    }
    /** (2.181.0) Whether {@code s}'s flurry from its own eyes is drawn now (as {@link #rush} draws it). */
    static boolean flurrying(Shown s){
        float t=s.t;
        return t>=DiamondBeatdown.BARRAGE_FROM&&t<DiamondBeatdown.DRAW+1f&&pov&&DiamondBeatdown.pov(s.b,t);
    }
    /**
     * How far along its flight a flurry fist is before its arm is drawn, and how strongly it shows; its stroke's half width
     * (blocks, of its fist's size: the arm in the LIMB shape fills .58 of it all along, as wide as the forearm of a fist
     * its full size); how near the lens its far end may come (blocks) and how far back along its line it reaches past
     * where the fist was shot (of its flight: out past the frame's edge). Its colours are the arm palette's (the clip's
     * light, middle and shadow, sampled from it: {@link FxTex.Palette#ARM}).
     */
    static final float FLURRY_ARM_SHOWS=.02f,FLURRY_ARM_SHOWN=.95f;
    static final double FLURRY_ARM_HALF=.135,FLURRY_ARM_NEAR=.2,FLURRY_ARM_BACK=.45;
    /**
     * Where a flurry fist's arm comes in from: back along its line from where it was shot (toward the lens, out past the
     * frame's edge) as far as FLURRY_ARM_BACK of its flight, but no nearer the lens than FLURRY_ARM_NEAR blocks.
     */
    static Vec3d armTail(Vec3d eye,DiamondFlurry.Fist f){
        Vec3d from=f.from(),back=from.subtract(f.to());
        double lo=0,hi=FLURRY_ARM_BACK;
        if(from.add(back.multiply(hi)).distanceTo(eye)<FLURRY_ARM_NEAR){
            if(from.distanceTo(eye)<=FLURRY_ARM_NEAR)return from;
            for(int i=0;i<12;i++){double mid=(lo+hi)/2;if(from.add(back.multiply(mid)).distanceTo(eye)<FLURRY_ARM_NEAR)hi=mid;else lo=mid;}
            hi=lo;
        }
        return from.add(back.multiply(hi));
    }
    /** A rush fist landed on them, on them now: where, how long ago (seconds), which, how hard. */
    record Hit(Vec3d at,float age,int k,boolean heavy,int seed){}
    /** The rush's fists that landed on them within {@code within} seconds of now. */
    static List<Hit> hits(Shown s,float within){
        var out=new ArrayList<Hit>();var b=s.b;float t=s.t;
        // (2.181.0) from its own eyes: the flurry's fists
        if(pov&&DiamondBeatdown.pov(b,t)){
            Body v=DiamondBeatdown.victim(b,Math.min(t,DiamondBeatdown.FINAL-.01f));
            for(var w:DiamondFlurry.blows(b,t,40)){
                float age=t-w.at();if(age>=within)break;if(age<0)continue;
                out.add(new Hit(DiamondFlurry.hit(b,v,w.k()),age,w.k(),w.heavy(),b.seed+w.k()*131+7));
            }
            return out;
        }
        int n=DiamondBeatdown.fists(b,t);if(n<=0)return out;
        Body v=DiamondBeatdown.victim(b,Math.min(t,DiamondBeatdown.FINAL-.01f));
        for(int k=n-1;k>=0;k--){
            float at=DiamondBeatdown.fistAt(b,k),age=t-at;if(age>=within)break;if(age<0)continue;
            out.add(new Hit(hitOn(b,v,k),age,k,DiamondRushHits.heavy(k,b.seed),b.seed+k*131));
        }
        return out;
    }
    /** Each fist's burst on them as it lands (a heavy one's bigger, with a ring of pressure and speed lines), light splashed along the rock behind them, sparks bouncing back off it. */
    static void blows(FxTex.Mesh m,Shown s){
        var b=s.b;Vec3d go=b.f,side=b.r,upv=up(go,side);
        for(var h:hits(s,DiamondRushFx.SPARKS)){
            if(faced(s)){faceBlow(m,s,h);continue;}
            // (2.181.0) from its own eyes, the clip's colours: a white puff, violet round it, yellow sparks
            boolean own=pov&&DiamondBeatdown.pov(b,s.t);
            FxTex.Palette hot=own?WHITE:PINK,rim=own?XCHARA:PINK,flecks=own?RESTORE:PINK;
            float life=h.age/BLOW,a=Ease.smooth(h.age,0,.015f)*(float)Math.pow(1-Math.min(1,life),.8)*near(m,h.at)*(pov?POV_BLOW_SHOWN:1);
            double size=BLOW_SIZE*(.85+.3*hash(h.seed+5))*(h.heavy?HEAVY_SIZE:1)*(pov?POV_BLOW_SIZE:1),half=size/.81*1.05;
            double turn=hash(h.seed)*Math.PI*2;
            if(life<1&&a>0){
                float kick=a*(1-life)*(1-life);
                m.sprite(h.at,half,turn,Book.BURST,life,ink(rim,(own?.3f:.6f)*a).seed(h.seed));
                m.sprite(h.at,half,turn,Book.BURST,life,light(hot,.88f*a,1.15f).seed(h.seed));
                if(own)m.sprite(h.at,size*1.1,turn,Shape.GLOW,light(rim,.55f*a*(1-life),1.05f).seed(h.seed+13));
                m.sprite(h.at,size*.75,turn*.3,Shape.FLARE,light(hot,kick,1.55f).seed(h.seed+1));
                double R=(.18+.75*Ease.out(life,0,1))/RING_B_FRONT;
                // (2.181.0) not from its own eyes: there a ring round them on every heavy blow was a circle across the frame
                if(!own)m.plane(h.at.subtract(go.multiply(.1)),side.multiply(R),upv.multiply(R),Shape.RING_B,light(rim,.55f*a*(1-life),1.05f).worn(Ease.smooth(life,.3f,1),.2f).seed(h.seed+2));
                if(h.heavy){
                    double P=(.3+1.1*Ease.out(life,0,.8f))/RING_SOFT_FRONT;
                    m.plane(onFace(b,0,origin(b),s.t).subtract(go.multiply(.02)),side.multiply(P),upv.multiply(P),Shape.RING_SOFT,light(hot,.5f*a*(1-life),1.1f).seed(h.seed+9));
                    m.sprite(h.at,size*1.15,turn*.7+.8,Shape.FLARE,light(hot,.7f*kick,1.7f).seed(h.seed+10));
                    m.sprite(h.at,size*(1.6+1.1*Ease.out(life,0,.5f)),turn,Shape.RING_LINES,light(hot,.7f*a*(1-life),1.25f).worn(Ease.smooth(life,.25f,.8f),.2f).seed(h.seed+12));
                }
                // (2.181.0) from its own eyes, the clip's: a crackle of purple lightning off each and a white star on it
                if(pov){
                    float z=a*(1-Ease.smooth(life,.25f,.9f));
                    int n=h.heavy?POV_ZAPS:1+(int)(hash(h.seed+41)*2);
                    for(int k=0;k<n;k++){
                        int sd=h.seed+k*29+(int)(s.t*30)*3;
                        Vec3d d=new Vec3d(hash(sd)-.5,hash(sd+1)-.5,hash(sd+2)-.5);if(d.lengthSquared()<1e-4)continue;
                        zap(m,h.at,d.normalize(),(.22+.3*hash(sd+3))*(h.heavy?1.5:1),sd,.9f*z,XCHARA);
                    }
                    float star=a*(float)Math.pow(1-Math.min(1,h.age/.09f),1.5);
                    if(star>.003f){
                        Vec3d off=side.multiply((hash(h.seed+53)-.5)*.3).add(upv.multiply((hash(h.seed+54)-.5)*.3));
                        m.sprite(h.at.add(off),h.heavy?POV_STAR:.18,hash(h.seed+51)*6,Shape.FLARE,light(WHITE,star,1.8f).seed(h.seed+52));
                    }
                }
                float sp=a*(1-Ease.smooth(life,.3f,1));int rays=pov?(h.heavy?POV_RAYS:4):h.heavy?12:7;double far=h.heavy?1.5:1;
                if(sp>0)for(int k=0;k<rays;k++){
                    Vec3d[] r=blowRay(b,h.at,go,(.4+.8*hash(h.seed+k*11))*far*Ease.out(life,0,.6f),h.seed,k);
                    float shown=ray(m,r[0],r[1]);if(shown<=.002f)continue;
                    m.stretch(r[0],r[1],.045,Shape.STREAK,light(flecks,sp*shown,k%4==0?1.5f:1.15f).worn(Ease.smooth(life,.4f,1),.2f).seed(h.seed+k*3));
                }
            }
            if(!m.light())continue;
            double ground=Math.min(b.pin.y,b.wall.y)+.03;
            for(int k=0;k<(h.heavy?8:3);k++){
                int sd=h.seed+k*17;float sl=.35f+.25f*(float)hash(sd+51);if(h.age>=sl)continue;
                Vec3d d=splash(b,sd+53,.8);double speed=2+3*hash(sd+59);
                spark(m,FxToss.over(h.at.add(go.multiply(.3)),d.multiply(speed),3.0,17,ground,.36,.6),h.age,sl,flecks,Ease.smooth(h.age,0,.01f),sd,.035);
            }
        }
    }
    /** Loading its last blow: light gathered in its drawn-back fist (a swirl, motes, rings closing on it), stronger and stronger; the rock behind them glowing through its cracks. */
    static void load(FxTex.Mesh m,Shown s){
        float t=s.t,DRAW=DiamondBeatdown.DRAW,FINAL=DiamondBeatdown.FINAL;
        float a=Ease.smooth(t,DRAW+.04f,DRAW+.2f)*(1-Ease.smooth(t,FINAL-.01f,FINAL+.03f));if(a<=.002f)return;
        Vec3d p=fistOn(s,t);if(p==null)return;
        double sc=scale(s);int seed=s.seed()+501;
        float build=Ease.smooth(t,DRAW,DiamondBeatdown.LOADED),pulse=.5f+.5f*(float)Math.sin(t*(30+50*build));
        m.sprite(p,(.55+.5*build+.06*pulse)*sc,-t*2.0,Book.SWIRL,(t-DRAW)*3f,light(PINK,.82f*a,1.2f+.5f*build).seed(seed+61));
        m.sprite(p,(.45+.35*build+.06*pulse)*sc,0,Shape.GLOW,light(PINK,.45f*a,1.05f));
        m.sprite(p,(.32+.4*build+.07*pulse)*sc,t*1.6,Shape.FLARE,light(PINK,.95f*a,1.6f).seed(seed));
        motes(m,p,t,DRAW,FINAL,a,sc,seed,PINK,2.4);
        Vec3d w=s.b.f,side=s.b.r,upv=up(w,side);
        for(int k=0;k<3;k++){
            float at=DRAW+.04f+.07f*k,end=at+.14f;if(t<at||t>=end)continue;
            float u=Ease.in(t,at,end);double R=(.12+.75*(1-u))*sc/RING_B_FRONT;
            m.plane(p,side.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,a*.55f*Ease.smooth(t,at,at+.03f)*(.35f+.65f*u),.95f).seed(seed+k*7));
        }
        for(int k=0;k<4;k++){int sd=seed+k*13+(int)(t*24)*7;Vec3d d=new Vec3d(hash(sd)-.5,hash(sd+1)-.3,hash(sd+2)-.5);if(d.lengthSquared()>1e-4)crackle(m,p,d.normalize(),(.35+.35*hash(sd+3))*sc,sd,.65f*a*build);}
        // the rock's cracks glowing behind them: a soft glow over its face, brighter as it is loaded
        var b=s.b;Vec3d c=onFace(b,0,origin(b),t);float g=crackGlow(b,t);
        if(g>.01f)m.sprite(c,1.3,0,Shape.GLOW,light(PINK,.25f*g*near(m,c),1.05f));
    }
    /**
     * Its last blow: a smear after the fist as it comes in; where it lands, a big burst (held through its hit-stop), the
     * rock's face behind them blazing through its cracks; as they and the rock burst, a cone of shock and rings racing on
     * through where it stood, light sprayed on, sparks thrown on, lightning.
     */
    static void last(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,FINAL=DiamondBeatdown.FINAL,BREAK=DiamondBeatdown.BREAK,from=DiamondBeatdown.LOADED;
        double sc=scale(s);int seed=s.seed()+601;
        if(t<FINAL+.25f){
            Vec3d start=fistAt(b,from,1,sc),head=fistAt(b,Math.min(t,FINAL),1,sc);
            if(start!=null&&head!=null)streak(m,start,head,.24*sc,Ease.smooth(t,from,from+.03f),Ease.smooth(t,BREAK,BREAK+.14f),seed+3);
        }
        if(t<FINAL-.01f)return;
        float age=DiamondBeatdown.held(t,FINAL,DiamondBeatdown.FINAL_STOP)-FINAL;
        Vec3d p=landsOn(b,FINAL-.01f),go=b.f,side=b.r,upv=up(go,side);
        burst(m,b,p,go,age,FINAL_BURST,FINAL_HALF,PINK,seed+5,10,1.2,true);
        float life=Math.min(1,Math.max(0,age)/FINAL_BURST),la=Ease.smooth(age,-.006f,.012f)*near(m,p),kick=la*(1-life)*(1-life);
        if(life<1&&la>0){
            m.sprite(p,.85,hash(seed)*6,Shape.FLARE,light(PINK,kick,1.7f).seed(seed+1));
            m.sprite(p,.5,hash(seed)*6+.7,Shape.FLARE_B,light(PINK,.9f*kick,1.8f).seed(seed+2));
            m.sprite(p,1.2,0,Shape.GLOW,light(PINK,.34f*la*(1-life),1.05f));
            double L=1.6+2.2*Ease.out(life,0,1);
            m.plane(p.add(go.multiply(.25)),side.multiply(L),upv.multiply(L),Shape.RING_LINES,light(PINK,.65f*la*(1-life),1.25f).worn(Ease.smooth(life,.3f,.85f),.2f).seed(seed+11));
        }
        if(!s.reached(BREAK))return;
        // the burst: a cone of shock along the blow through where the rock stood, rings racing on ahead, light sprayed on
        float bage=t-BREAK;if(bage<-.01f)return;
        float b0=Math.max(0,bage),lb=Ease.smooth(bage,-.006f,.012f);
        Vec3d c=onFace(b,0,origin(b),BREAK-.001f).add(go.multiply(.3));
        float cone=b0/.55f;
        if(cone<1&&lb>0)FxMeshes.cone(m,c,go,(1.8+2.8*Ease.out(cone,0,1))*sc,.16*sc,(.9+1.2*Ease.out(cone,0,1))*sc,t*10f,.5f*lb*(1-cone)*near(m,c),Paint.flow(PINK,1,1.15f).seed(seed+13),12,24);
        for(int k=0;k<3;k++){
            float rl=(b0-.04f*k)/.6f;if(rl<0||rl>=1||lb<=0)continue;
            double R=(.7+1.2*Ease.out(rl,0,1)-.12*k)/RING_B_FRONT;
            m.plane(c.add(go.multiply(.4+(2.4+.8*k)*Ease.out(rl,0,1))),side.multiply(R),upv.multiply(R),Shape.RING_B,light(PINK,.32f*lb*(1-rl),1.05f).worn(Ease.smooth(rl,.4f,1),.2f).seed(seed+20+k));
        }
        float bl=b0/.5f;
        if(bl<1&&lb>0){
            m.sprite(c,1.4,hash(seed+3)*6,Book.BURST,bl,light(PINK,.7f*lb*near(m,c),1.2f).seed(seed+31));
            m.sprite(c,1.8,0,Shape.GLOW,light(PINK,.3f*lb*(1-bl)*near(m,c),1.05f));
        }
        if(m.light()&&bage>=0){
            double ground=Math.min(b.pin.y,b.wall.y)+.03;
            for(int k=0;k<24;k++){
                int sd=seed+k*17;float sl=.55f+.4f*(float)hash(sd+51);if(b0>=sl)continue;
                double az=(hash(sd+53)-.5)*2.4,el=(hash(sd+57)-.2)*1.3,speed=4+5*hash(sd+59);
                Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(side.multiply(Math.cos(el)*Math.sin(az))).add(upv.multiply(Math.sin(el))).normalize();
                spark(m,FxToss.over(c,d.multiply(speed),2.6,17,ground,.36,.6),b0,sl,PINK,lb,sd,.045);
            }
            float zap=1-Ease.smooth(b0,.08f,.4f);
            for(int k=0;k<4;k++){int sd=seed+k*29+(int)(t*20)*3;Vec3d d=go.add(side.multiply((hash(sd)-.5)*1.8)).add(upv.multiply((hash(sd+1)-.5)*1.8)).normalize();crackle(m,c,d,.6+.6*hash(sd+2),sd,.75f*zap*lb);}
        }
    }
    /**
     * The mending, in the restoring light's yellow: in the stand's fist, glints streaming from it to them and to every
     * piece it caught, a glow over them; glints on every piece; as the last piece goes home round them a flash, rings
     * along the ground, a column of light, glints rising.
     */
    static void mend(FxTex.Mesh m,Shown s){
        var b=s.b;float t=s.t,MEND=DiamondBeatdown.MEND,CLOSED=DiamondBeatdown.CLOSED;
        if(!s.reached(MEND))return;
        float lit=Ease.smooth(t,MEND-.02f,MEND+.1f)*(1-Ease.smooth(t,CLOSED,CLOSED+.35f));
        int seed=s.seed()+701,rs=s.rockSeed();
        Body v=DiamondBeatdown.victim(b,Math.min(t,b.over()));
        Vec3d chest=DiamondBeatdown.chest(b,v);
        Vec3d fist=fistOn(s,t);
        if(lit>.003f&&fist!=null){
            double sc=s.body.scale();float tw=.72f+.28f*(float)Math.sin(t*29+seed);
            m.sprite(fist,.38*sc,0,Shape.GLOW,light(RESTORE,.32f*lit*near(m,fist),1.05f));
            m.sprite(fist,.26*sc,t*1.9,Shape.FLARE_B,light(RESTORE,.75f*lit*tw*near(m,fist),1.55f).seed(seed+5));
            // glints streaming from the fist out to them
            for(int k=0;k<8;k++){
                float u=(float)(((t-MEND)*1.7+k/8.0)%1.0);if(u<0)u+=1;
                Vec3d q=fist.lerp(chest,u).add(0,Math.sin(Math.PI*u)*.25,0);
                m.sprite(q,.1+.05*Math.sin(Math.PI*u),t*3+k,Shape.FLARE_B,light(RESTORE,.85f*lit*(float)Math.sin(Math.PI*u)*near(m,q),1.6f).seed(seed+k*7));
            }
        }
        if(lit>.003f){
            m.sprite(chest,.75,0,Shape.GLOW,light(RESTORE,.3f*lit*near(m,chest),1.05f));
            // glints on every piece it has caught
            for(int k=0;k<ROCK_PIECES;k++){
                var p=piece(b,rs,k,t,s.cutAt());if(p==null||p.rim()<=.003f)continue;
                float tw=.55f+.45f*(float)Math.sin(t*(21+3*k)+k*2.3);
                double halo=p.size()+.45*Math.min(p.size(),RIM_CHIP);
                m.sprite(p.at(),halo,0,Shape.GLOW,light(RESTORE,.22f*p.rim()*near(m,p.at()),1.05f));
                m.sprite(p.at(),Math.min(p.size()*1.1,.7),t*2+k,Shape.FLARE_B,light(RESTORE,.6f*p.rim()*tw*near(m,p.at()),1.6f).seed(seed+k*13));
            }
        }
        // the last piece home round them: a flash, rings, a column of light, glints rising
        if(!s.reached(CLOSED))return;
        float age=t-CLOSED;if(age<-.02f||age>=.7f)return;
        float a0=Math.max(0,age),life=a0/.7f,la=Ease.smooth(age,-.015f,.01f),kick=la*(1-life)*(1-life);
        double big=s.rock()?1:.6;
        Vec3d at=b.pin.add(0,s.rock()?.75:.2,0),g=b.pin.add(0,.06,0);
        float shown=near(m,at);
        m.sprite(at,1.15*big,hash(seed)*6,Shape.FLARE,light(RESTORE,kick*shown,1.75f).seed(seed+21));
        m.sprite(at,.62*big,hash(seed+1)*6+.4,Shape.FLARE_B,light(RESTORE,kick*shown,1.9f).seed(seed+22));
        m.sprite(at,1.5*big,0,Shape.GLOW,light(RESTORE,.42f*la*(1-life)*shown,1.1f));
        double R=(.4+2.5*big*Ease.out(life,0,.7f))/RING_B_FRONT;
        m.plane(g,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(RESTORE,.6f*la*(1-life),.8f).worn(Ease.smooth(life,.35f,1),.2f).seed(seed+23));
        float ll=Math.min(1,life*2.4f);double RL=(.9+1.4*Ease.out(ll,0,1))*big;
        m.plane(g.add(0,.02,0),new Vec3d(RL,0,0),new Vec3d(0,0,RL),Shape.RING_LINES,light(RESTORE,.5f*la*(1-ll),.85f).seed(seed+24));
        float cl=Math.min(1,a0/.35f);
        if(cl<1)m.stretch(g,g.add(0,(.5+2.4*Ease.out(cl,0,1))*big,0),.26*(1-cl*.6)*big,Shape.STREAK,light(RESTORE,.85f*la*(1-cl)*(1-cl),1.3f).seed(seed+25));
        for(int k=0;k<16;k++){
            float born=.015f*k,u=(age-born)/(.45f+.2f*(float)hash(seed+k*3));if(u<0||u>=1)continue;
            double az=hash(seed+k*5)*Math.PI*2,r=.3+.8*hash(seed+k*7);
            Vec3d q=g.add(Math.cos(az)*r,.1+1.9*Ease.out(u,0,1),Math.sin(az)*r);
            m.sprite(q,.1+.05*(1-u),u*3+k,Shape.FLARE_B,light(RESTORE,(1-u)*(1-u)*la*near(m,q),1.6f).seed(seed+k*11));
        }
    }
    /** How far a piece's yellow rim stands out of it, of a chip's (Crazy Diamond's R): a big piece's as far as a chip's, a thin outline, not a swollen glow. */
    static float rimSpread(double size){return (float)Math.min(1,RIM_CHIP/size);}
    /** The size of the chip whose rim's reach every piece's has (blocks). */
    static final double RIM_CHIP=.42;
    /**
     * Dust (matte, lit by the day): the ground breaking as the rock comes up out of it; off the rock's face as their back
     * is slammed into it and at the great blow; burst out with the rock; round its foot as it closes round them.
     */
    static void dust(FxTex.Mesh m,Shown s){
        var world=MinecraftClient.getInstance().world;if(world==null||!s.scene())return;
        var b=s.b;float t=s.t;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        Vec3d mid=wallMid(b);
        if(s.reached(DiamondBeatdown.WALL_FROM)&&t>=DiamondBeatdown.WALL_FROM&&t<DiamondBeatdown.WALL_FROM+1.3f)
            FxLib.dustRing(mid,t,DiamondBeatdown.WALL_FROM+.02f,.6,1.9,8,.36,at,cells,b.seed+61);
        if(s.reached(DiamondBeatdown.SLAMMED)&&t>=DiamondBeatdown.SLAMMED&&t<DiamondBeatdown.SLAMMED+1f){
            FxLib.dustRing(b.pin,t,DiamondBeatdown.SLAMMED,.15,.6,5,.26,at,cells,b.seed+67);
            sides(b,t,DiamondBeatdown.SLAMMED,4,.32,at,cells,b.seed+71);
        }
        if(s.reached(DiamondBeatdown.FIRST)&&t>=DiamondBeatdown.FIRST&&t<DiamondBeatdown.FIRST+1.1f)sides(b,t,DiamondBeatdown.FIRST,6,.38,at,cells,b.seed+79);
        if(s.reached(DiamondBeatdown.BREAK)&&t>=DiamondBeatdown.BREAK&&t<DiamondBeatdown.BREAK+1.4f){
            FxLib.dustRing(mid,t,DiamondBeatdown.BREAK,.5,2.4,9,.42,at,cells,b.seed+773);
            // a cloud thrown up with the pieces, along the blow
            for(int k=0;k<7;k++){
                float s0=t-DiamondBeatdown.BREAK-.02f*k,life=.8f+.25f*(float)hash(b.seed+k*3);if(s0<0||s0>=life)continue;float u=s0/life;
                Vec3d o=mid.add(b.r.multiply((hash(b.seed+k*5)-.5)*2)).add(b.f.multiply(.4+1.2*Ease.out(u,0,1)*hash(b.seed+k*9))).add(0,.5+1.4*hash(b.seed+k*7)+.5*Ease.out(u,0,1),0);
                at.add(o);
                cells.add(new float[]{(float)(.42*(.45+.55*Ease.out(u,0,.4f))),.65f*Ease.smooth(s0,0,.05f)*(1-Ease.smooth(u,.45f,1)),.5f*(1-u),u,b.seed+k*37+5});
            }
        }
        if(s.reached(DiamondBeatdown.CLOSED)&&s.rock()&&t>=DiamondBeatdown.CLOSED&&t<DiamondBeatdown.CLOSED+1.2f)
            FxLib.dustRing(b.pin,t,DiamondBeatdown.CLOSED,.6,1.6,7,.34,at,cells,b.seed+809);
        // a rock drawn from here falling apart (killed by it: no word of it comes)
        float freed=s.rock()&&!told(s)?s.freed():Float.NaN;
        if(!Float.isNaN(freed)){
            float at0=DiamondBeatdown.CLOSED+freed;
            if(t>=at0&&t<at0+1.4f)FxLib.dustRing(b.pin,t,at0,.5,1.8,8,.46,at,cells,s.rockSeed()+809);
        }
        puffs(m,at,cells,world);
    }
    /** Puffs off the rock's face at its sides and top, {@code n} of them, from {@code at}. */
    static void sides(Beat b,float t,float at,int n,double size,List<Vec3d> into,List<float[]> cells,int seed){
        float s0=t-at;if(s0<0)return;
        for(int k=0;k<n;k++){
            float life=.75f+.25f*(float)hash(seed+k*3);if(s0>=life)continue;float u=s0/life;
            double side=k%2==0?-1:1,up=.4+2*hash(seed+k*5);
            Vec3d o=face(b).add(b.r.multiply(side*(faceHalf(up)+.1))).add(0,up,0).subtract(b.f.multiply(.15+.4*Ease.out(u,0,1)));
            into.add(o.add(b.r.multiply(side*.5*Ease.out(u,0,1))));
            cells.add(new float[]{(float)(size*(.45+.55*Ease.out(u,0,.4f))),.6f*Ease.smooth(s0,0,.04f)*(1-Ease.smooth(u,.45f,1)),.5f*(1-u),u,seed+k*37+5});
        }
    }
    /**
     * Its dust puffs: the earth's (the warm greys of DUST: it is the ground's), lit by the day, faded within a few blocks
     * of the camera (its low shots are at the ground: a puff there would cover the screen).
     */
    static void puffs(FxTex.Mesh m,List<Vec3d> at,List<float[]> cells,net.minecraft.client.world.ClientWorld world){
        if(at.isEmpty())return;
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(world.getSkyBrightness(delta)-.2)/.8)));
        int tint=HeavyPunchFx.grey(day);
        for(int i=0;i<at.size();i++){
            float[] c=cells.get(i);float u=c[3];
            double size=c[0]/(.3+.35*Ease.out(u,0,.5f)),half=size*.82;
            Vec3d p=at.get(i).add(0,half*.3-.15,0);
            float alpha=.7f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1))*Ease.smooth((float)p.distanceTo(m.camera()),2.4f,4.6f);
            puff(m,p,half,alpha,Math.min(1,u*1.2f),(int)c[4],tint);
        }
    }
    /** A puff of earth's dust {@code half} blocks across each way, {@code u} through its life, on three upright planes turned by its seed (as fire and smoke are drawn). */
    static void puff(FxTex.Mesh m,Vec3d c,double half,float alpha,float u,int seed,int tint){
        if(alpha<=.002f||half<=0)return;
        double yaw=Ease.hash(seed)*Math.PI;Vec3d v=new Vec3d(0,half,0);
        Book book=Math.floorMod(seed,2)==0?Book.SMOKE_A:Book.SMOKE_B;
        Paint paint=Paint.matte(FxTex.Palette.DUST,alpha).tint(tint).heat(1).seed(seed);
        for(int i=0;i<3;i++){double a=yaw+i*Math.PI/3;m.plane(c,new Vec3d(Math.cos(a)*half,0,Math.sin(a)*half),v,book,u,paint);}
    }
    /** As a rock crumbles: dust out round its foot (matte). */
    static void crumbleDust(FxTex.Mesh m,Held h){
        if(m.light())return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        float freed=h.freed(),age=h.since-freed;if(age<0||age>=1.4f)return;
        List<Vec3d> at=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        FxLib.dustRing(h.r.at,h.since,freed,.5,1.8,8,.46,at,cells,h.r.seed()+809);
        puffs(m,at,cells,world);
    }

    // ───────────────────────────── the solids ─────────────────────────────

    /** The ground's block under {@code c} (its top), and the one under that (null: the same). */
    static BlockState[] blocks(FxSolids s,Vec3d c){
        var top=s.ground(new Vec3d(c.x,c.y-.5,c.z));if(top==null)return null;
        var under=s.ground(new Vec3d(c.x,c.y-1.5,c.z));
        return new BlockState[]{top,under==null?top:under};
    }
    /** The rock: its pieces coming up out of the ground behind them, the wall, its pebbles; burst, caught, drawn back round them; every rock whole, crumbling. */
    static void solids(FxSolids s){
        List<Piece> loose=new ArrayList<>();
        for(var sh:FRAME){
            var b=sh.b;if(!b.scene||sh.t<DiamondBeatdown.WALL_FROM||!sh.reached(DiamondBeatdown.WALL_FROM)||painted(sh))continue;
            // the rock of the ground where they stand (the same all its life: the one its word draws)
            var bl=blocks(s,b.pin);if(bl==null)bl=blocks(s,b.wall);if(bl==null)continue;
            int rs=sh.rockSeed();boolean rock=sh.rock(),told=rock&&told(sh);
            for(int k=0;k<ROCK_PIECES;k++){
                Piece p;
                if(rock&&sh.t>=home(rs,k)){
                    // home in the rock round them: drawn from the rock's own word once it has come (the same places), till
                    // then from here (killed by it closing: no word comes, it falls apart from here)
                    if(told)continue;
                    p=rockPiece(b.pin,b.f,b.r,rs,k,sh.t-DiamondBeatdown.CLOSED,sh.freed());
                }else p=piece(b,rs,k,sh.t,sh.cutAt());
                draw(s,bl,k,p);
            }
            for(int k=0;k<CHIPS;k++){
                chip(s,bl,riseChip(b,rs,k,sh.t));
                chip(s,bl,rubble(b,rs,k,sh.t,sh.cutAt()));
            }
            loose.clear();pebbles(b,sh.t,sh.cutAt(),loose);
            for(var p:loose)chip(s,bl,p);
        }
        for(var h:HELD){
            var r=h.r;Vec3d c=r.at,f=h.f(),rt=right(f);var bl=blocks(s,c);if(bl==null)continue;
            for(int k=0;k<ROCK_PIECES;k++)draw(s,bl,k,rockPiece(c,f,rt,r.seed(),k,h.since,h.freed()));
        }
    }
    static void draw(FxSolids s,BlockState[] bl,int k,Piece p){
        if(p==null||p.size()<=.01)return;
        // the rock of the ground's top block, a piece in four of the one under it (the ground's insides, mended in with it)
        var state=k%4==3?bl[1]:bl[0];
        s.chunk(state,p.at(),p.size(),p.yaw(),p.pitch(),p.roll());
        if(p.rim()>.004f)s.rim(p.at(),p.size(),p.yaw(),p.pitch(),p.roll(),RIM,.85f*p.rim(),RIM_TINT,rimSpread(p.size()));
    }
    static void chip(FxSolids s,BlockState[] bl,Piece p){
        if(p==null||p.size()<=.01)return;
        s.chunk(bl[0],p.at(),p.size(),p.yaw(),p.pitch(),p.roll());
        if(p.rim()>.004f)s.rim(p.at(),p.size(),p.yaw(),p.pitch(),p.roll(),RIM,.85f*p.rim(),RIM_TINT);
    }

    // ───────────────────────────── the flat passes ─────────────────────────────

    /** Dark under the light: the rock's cracks (always), and the bursts' ink (only when the textured effects cannot be drawn). */
    static void alpha(EffectMesh m){
        for(var s:FRAME)if(s.scene()&&cracked(s)&&!painted(s))cracks(m,s,0);
        if(FxTex.ready())return;
        for(var s:FRAME)for(var p:plain(s)){float a=(float)p[4];if(a>0)StandPunchFx.burst(m,new Vec3d(p[0],p[1],p[2]),p[3]*1.14,.36,10,s.seed(),INK,INK,.6f*a,.6f*a);}
    }
    /** The light: the cracks' glow (always); its bursts and the restoring light (only when the textured effects cannot be drawn). */
    static void additive(EffectMesh m){
        for(var s:FRAME){if(!s.scene()||!cracked(s)||painted(s))continue;float g=crackGlow(s.b,s.t);if(g>.01f)cracks(m,s,g);}
        if(FxTex.ready())return;
        for(var s:FRAME){
            for(var p:plain(s)){float a=(float)p[4];if(a>0){Vec3d at=new Vec3d(p[0],p[1],p[2]);StandPunchFx.burst(m,at,p[3],.36,10,s.seed(),PALE,PINKC,.85f*a,.75f*a);m.softDisc(at,p[3]*.8,DEEP,.3f*a);}}
            if(!s.scene())continue;
            float t=s.t;
            float raising=Ease.smooth(t,DiamondBeatdown.WALL_FROM-.1f,DiamondBeatdown.WALL_FROM)*(1-Ease.smooth(t,DiamondBeatdown.WALLED,DiamondBeatdown.WALLED+.4f));
            if(raising>.01f&&s.reached(DiamondBeatdown.WALL_FROM))m.softDisc(wallMid(s.b).add(0,1,0),1.3,GOLD,.45f*raising);
            float lit=Ease.smooth(t,DiamondBeatdown.MEND,DiamondBeatdown.MEND+.1f)*(1-Ease.smooth(t,DiamondBeatdown.CLOSED,DiamondBeatdown.CLOSED+.4f));
            if(lit>.01f&&s.reached(DiamondBeatdown.MEND))m.softDisc(s.b.pin.add(0,.9,0),1.1,GOLD,.5f*lit);
            float age=t-DiamondBeatdown.CLOSED;
            if(age>=0&&age<.6f&&s.reached(DiamondBeatdown.CLOSED)){float k=1-age/.6f;FxLib.ringPlane(m,s.b.pin.add(0,.08,0),new Vec3d(1,0,0),new Vec3d(0,0,1),.4+2.4*Ease.out(age/.6f,0,.7f),.09,GOLD,.75f*k);m.softDisc(s.b.pin.add(0,.6,0),.7,LEMON,.6f*k*k);}
        }
    }
    /** The plain bursts of {@code s} now: {x, y, z, radius, alpha} each (its opening punch, the slam, its great blow, its heavy fists, its last blow, the rock's burst). */
    static List<double[]> plain(Shown s){
        var out=new ArrayList<double[]>();var b=s.b;float t=s.t,LANDS=DiamondBeatdown.LANDS;
        float landed=b.scene?LANDS:b.landedAt;
        if(!Float.isNaN(landed)&&(Float.isNaN(b.stopped)||b.stopped>=LANDS)&&t>=landed&&t<landed+.3f){
            Vec3d p=b.scene?DiamondBeatdown.point(b,DiamondBeatdown.victim(b,LANDS,false),-.32,1.25):fistOn(s,LANDS);
            if(p!=null)out.add(new double[]{p.x,p.y,p.z,.6,Math.pow(1-(t-landed)/.3,.7)});
        }
        if(!b.scene)return out;
        float age=t-DiamondBeatdown.SLAMMED;
        if(age>=0&&age<.3f&&s.reached(DiamondBeatdown.SLAMMED)){Vec3d p=onFace(b,0,origin(b)+.15,DiamondBeatdown.SLAMMED);out.add(new double[]{p.x,p.y,p.z,.55,Math.pow(1-age/.3,.7)});}
        age=t-DiamondBeatdown.FIRST;
        if(age>=0&&age<.35f){Vec3d p=landsOn(b,DiamondBeatdown.FIRST);out.add(new double[]{p.x,p.y,p.z,.85,Math.pow(1-age/.35,.7)});}
        for(var h:hits(s,.12f))if(h.heavy)out.add(new double[]{h.at.x,h.at.y,h.at.z,.5,Math.pow(1-h.age/.12,.7)});
        age=t-DiamondBeatdown.FINAL;
        if(age>=0&&age<.4f){Vec3d p=landsOn(b,DiamondBeatdown.FINAL-.01f);out.add(new double[]{p.x,p.y,p.z,1.1,Math.pow(1-age/.4,.7)});}
        age=t-DiamondBeatdown.BREAK;
        if(age>=0&&age<.45f&&s.reached(DiamondBeatdown.BREAK)){Vec3d p=onFace(b,0,origin(b),DiamondBeatdown.BREAK-.001f).add(b.f.multiply(.3));out.add(new double[]{p.x,p.y,p.z,1.4,Math.pow(1-age/.45,.7)});}
        return out;
    }

    // ───────────────────────────── the light it casts ─────────────────────────────

    /**
     * The effect layer: the world lit round its fist as it gathers, at each blow (the rush flickering on whom it strikes),
     * hard at its great blow and its last (and the last's impact frame: the cutscene's two, less for those near); the
     * ground behind them breaking in the restoring light's yellow (a crack glowing there, closing as the rock is whole) and
     * lit as the rock comes up; the rock's cracks lighting round them pink as the last blow is loaded; the burst; the
     * restoring light round the stand's fist and the pieces, and burst out of it as the rock closes round them; the
     * afterglow kept short through its fast parts (its smears and the burst would leave copies of themselves).
     */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            var b=s.b;float t=s.t,LANDS=DiamondBeatdown.LANDS,FINAL=DiamondBeatdown.FINAL,BREAK=DiamondBeatdown.BREAK;
            if(s.body!=null&&t<LANDS){
                float c=Ease.smooth(t,.05f,DiamondBeatdown.WOUND)*(Float.isNaN(b.stopped)?1:1-Ease.smooth(t,b.stopped,b.stopped+.06f));
                Vec3d p=c>.01f?fistOn(s,t):null;if(p!=null)f.light(p,0xff8ad0,3.2,1.3f*c);
            }
            float landed=b.scene?LANDS:b.landedAt;
            if(!Float.isNaN(landed)&&t>=landed&&t<landed+.4f&&(Float.isNaN(b.stopped)||b.stopped>=LANDS)){
                Vec3d p=b.scene?DiamondBeatdown.point(b,DiamondBeatdown.victim(b,LANDS,false),-.32,1.25):fistOn(s,LANDS);
                if(p!=null)f.light(p,!b.scene&&b.broke?0xb8c8ff:0xffa0dc,7,2.4f*FxLib.kick(t,landed,.12f));
            }
            if(!b.scene)continue;
            if(painted(s)){
                // (2.181.0) its painted shot: no world to light, no ground; the last blow's impact frame and the afterglow kept short
                float FS=DiamondBeatdown.FINAL_STOP;
                if(t>=FINAL-.02f&&t<FINAL+FS+.05f){
                    float k=Ease.smooth(t,FINAL-.01f,FINAL+.02f)*(1-Ease.smooth(t,FINAL+.075f,FINAL+.115f));
                    if(k>0)f.impact(k,0,DIAMOND_FRAME);
                }
                if(t>=DiamondBeatdown.LOADED&&t<BREAK+.5f)f.afterglow(.18f);
                if(t>=DiamondBeatdown.BARRAGE_FROM&&t<DiamondBeatdown.DRAW)f.afterglow(.35f);
                continue;
            }
            // the ground behind them breaking in the restoring light, lit as the rock comes up out of it
            if(s.reached(DiamondBeatdown.WALL_FROM)){
                float WF=DiamondBeatdown.WALL_FROM,WD=DiamondBeatdown.WALLED;
                float heat=.6f*Ease.smooth(t,WF-.05f,WF+.05f)*(1-Ease.smooth(t,WD-.2f,WD+.3f));
                float alpha=Ease.smooth(t,WF-.08f,WF+.02f)*(1-Ease.smooth(t,WD,WD+.4f));
                if(alpha>.01f)f.decal(wallMid(b).add(0,.02,0),b.r,1.5,1.1,heat,.85f*alpha,b.seed*.37f%97,1);
                float lit=Ease.smooth(t,WF-.1f,WF+.05f)*(1-Ease.smooth(t,WD,WD+.5f));
                if(lit>.01f)f.light(wallMid(b).add(0,1.1,0),0xffd24a,5,1.4f*lit);
                if(t>=WD-.02f&&t<WD+.7f)f.light(face(b).add(0,1.4,0).subtract(b.f.multiply(.4)),0xffe070,5,1.6f*FxLib.kick(t,WD,.16f));
                Vec3d fist=lit>.01f?fistOn(s,t):null;if(fist!=null)f.light(fist,0xffd84a,2.6,.9f*lit);
            }
            if(t>=DiamondBeatdown.SLAMMED&&t<DiamondBeatdown.SLAMMED+.4f&&s.reached(DiamondBeatdown.SLAMMED))f.light(onFace(b,0,origin(b),t),0xffa0dc,5,1.4f*FxLib.kick(t,DiamondBeatdown.SLAMMED,.1f));
            float cock=Ease.smooth(t,DiamondBeatdown.COCK,DiamondBeatdown.COCKED)*(1-Ease.smooth(t,DiamondBeatdown.FIRST-.02f,DiamondBeatdown.FIRST+.02f));
            if(cock>.01f){Vec3d p=fistOn(s,t);if(p!=null)f.light(p,0xff8ad0,3.5+2*cock,1.6f*cock);}
            float first=FxLib.kick(DiamondBeatdown.held(t,DiamondBeatdown.FIRST,DiamondBeatdown.FIRST_STOP),DiamondBeatdown.FIRST,.2f);
            if(first>.01f)f.light(landsOn(b,DiamondBeatdown.FIRST),0xffd6ef,9,2.8f*first);
            // (2.181.0) from its own eyes about sixty a second: only the last few, faint, so that the world is not washed pink
            if(pov&&DiamondBeatdown.pov(b,t)){for(var h:hits(s,.07f))f.light(h.at,0xfff0c8,h.heavy?5:3.5,(h.heavy?1.4f:.6f)*Ease.smooth(h.age,0,.015f)*(1-h.age/.07f));}
            else for(var h:hits(s,BLOW))f.light(h.at,0xffb6e2,h.heavy?7:5,(h.heavy?2.2f:1.4f)*Ease.smooth(h.age,0,.015f)*(1-h.age/BLOW));
            float load=Ease.smooth(t,DiamondBeatdown.DRAW+.04f,DiamondBeatdown.DRAW+.25f)*(1-Ease.smooth(t,FINAL-.01f,FINAL+.03f));
            if(load>.01f){Vec3d p=fistOn(s,t);if(p!=null)f.light(p,0xff8ad0,4+4*load,1.9f*load);}
            // the rock's cracks glowing as it is loaded, lighting round it
            if(cracked(s)){float g=crackGlow(b,t);if(g>.01f)f.light(onFace(b,0,origin(b),t).subtract(b.f.multiply(.3)),0xff9ad8,4+2*g,1.3f*g);}
            float last=FxLib.kick(DiamondBeatdown.held(t,FINAL,DiamondBeatdown.FINAL_STOP),FINAL,.26f);
            Vec3d end=last>.01f||t>=FINAL-.02f&&t<FINAL+.2f?landsOn(b,FINAL-.01f):null;
            if(end!=null&&last>.01f)f.light(end,0xffd6ef,13,3.2f*last);
            // the last blow's impact frame, in pink: in over two frames as it lands, held through its hit-stop, out over two
            if(end!=null&&t<FINAL+DiamondBeatdown.FINAL_STOP+.05f){
                float near=DiamondBeatdown.cinematic()==b?1:(float)Math.max(0,1-end.distanceTo(camera)/24)*.6f;
                float k=Ease.smooth(t,FINAL-.01f,FINAL+.02f)*(1-Ease.smooth(t,FINAL+.075f,FINAL+.115f));
                if(near*k>0)f.impact(near*k,0,DIAMOND_FRAME);
            }
            if(s.reached(BREAK)&&t>=BREAK-.02f&&t<BREAK+.8f)f.light(onFace(b,0,origin(b),BREAK-.001f).add(b.f.multiply(.6)),0xffe4f2,10,2.2f*FxLib.kick(t,BREAK,.2f));
            // the afterglow short: the last blow's smear and the burst; the rush's smears
            if(t>=DiamondBeatdown.LOADED&&t<BREAK+.5f)f.afterglow(.18f);
            if(t>=DiamondBeatdown.BARRAGE_FROM&&t<DiamondBeatdown.DRAW)f.afterglow(.35f);
            // the restoring light round its fist and the pieces, and burst out of it as the rock closes round them
            if(s.reached(DiamondBeatdown.MEND)&&t>=DiamondBeatdown.MEND){
                float MEND=DiamondBeatdown.MEND,CLOSED=DiamondBeatdown.CLOSED;
                float lit=Ease.smooth(t,MEND,MEND+.1f)*(1-Ease.smooth(t,CLOSED,CLOSED+.3f));
                if(lit>.01f){
                    Vec3d hang=DiamondBeatdown.middle(b,DiamondBeatdown.victim(b,Math.min(t,b.over()),false));
                    f.light(hang,0xffd24a,5,1.3f*lit);
                    Vec3d p=fistOn(s,t);if(p!=null)f.light(p,0xffd84a,2.6,.9f*lit);
                }
                if(t>=CLOSED-.02f&&t<CLOSED+.8f&&s.reached(CLOSED))f.light(b.pin.add(0,.8,0),0xffe070,s.rock()?6.5:4,2.6f*FxLib.kick(t,CLOSED,.14f));
            }
        }
    }
}
