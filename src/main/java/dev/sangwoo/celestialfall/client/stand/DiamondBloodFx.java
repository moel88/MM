package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.CrazyDiamondBlood;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.DiamondBlood.*;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;

/**
 * The blood and the glass of Crazy Diamond's T (2.173.0; 2.174.0, user request: "이펙트들을 더 잘 만들어줘"), drawn with
 * the textured effects (a new character's skills are: "새 방식"), not large ("너무 큰 이펙트가 아니고 퀄리티가 좋게"),
 * nothing over the whole screen but the blood the user asked to cover the screen of whom it strikes (DiamondBloodHud).
 * Every piece is a function of its skill's clock.
 * <ul>
 * <li>The splash (up to five blocks; 2.175.0 a slash of blood, as in the original): blood beads on the palm wiped from
 * the brow as the arm winds in, a red streak trails the user's hand and a wide one the stand's fist as they swing; the
 * blood leaves the hand as a crescent blade (the BLADE sprite, matte red with a wet gloss on its keen edge) opening out
 * of the hand, lying across its way, flying straight to whom it is for and landing on them as the server's blow does
 * (blood bursting on them: a flash, a burst, rings, a cut along the blade's line, the splatter, drops falling off it),
 * shedding drops along its way that soak into them or lie on the floor, splats drawn out the way they flew, drying darker
 * and fading a few seconds on; meeting no one, it breaks into drops at the end of its reach.</li>
 * <li>The bottle: tossed up out of the hand turning over (the game's glass bottle), smashed by the stand's fist: a burst
 * of glass light, a flash, glints, glass bits flying out and falling, a dust of glass twinkling; its six shards (the glass
 * palette, see-through, their broken edges catching the light) fall into its user's other hand, catching the light as they
 * come; the flick over them sends a drop to each, which wets it red where it lands; the hand goes into the coat with them
 * (a red glint as they go), and while they are there the coat glints now and then.</li>
 * <li>A throw: the shard glints as it comes out of the coat, is held in the throwing hand (its point along the forearm)
 * glowing the restoring light's yellow more and more as the arm winds; as it leaves the hand, a flash of that light and
 * the air shot out after it; it flies the server's flat curve spinning flat as a discus (until it is heard, the same curve
 * as this client works it out), a yellow streak behind it, glints left twinkling in its wake and a thin thread of blood;
 * in them it breaks with a burst of glass and the blood bursting on them (the splatter; 2.175.0 a flash, a ring, sparks
 * and blood spurting back), glass on a guard, glass on a block, bits falling. Its bottle over
 * with shards left in the coat, they drop out of it and are gone.</li>
 * </ul>
 * Should the textured effects not be drawable, plain dots of blood and glass are drawn.
 */
final class DiamondBloodFx {
    private DiamondBloodFx(){}
    static final FxTex.Palette BLOOD=FxTex.Palette.BLOOD,GLASS=FxTex.Palette.GLASS,RESTORE=FxTex.Palette.RESTORE,GUARD_BLUE=FxTex.Palette.GUARD;
    /** The gravity the blood's drops fall by (blocks/s²). */
    static final double GRAVITY=17;
    /** How long a splat on the floor stays, and how long it takes to fade (seconds after it landed). */
    static final float SPLAT_STAYS=4.5f,SPLAT_FADES=1.5f;
    /** A shard's half width and half length (blocks: a hand long, so that it reads from the game's camera), and how big it is in a hand. */
    static final double SHARD_W=.08,SHARD_L=.18,HAND_SCALE=.62;
    /** (2.174.0) The shards' size on the palm, and how far above the fist's axis they lie (its box is about .23 across: under that they were in it, hidden). */
    static final double PALM_SCALE=.78,ABOVE_FIST=.19;
    /** How long the smash's burst plays, its bits fly, a hit's burst plays (seconds). */
    static final float SMASH_BURST=.42f,BITS=1.2f,HIT_BURST=.36f;
    /** Blood bursting on whom it struck (the splatter flipbook): how long it plays (seconds) and how big it is (half, blocks). */
    static final float SPLATTER_LIFE=.6f;static final double SPLATTER_HALF=.46,SHARD_SPLATTER_HALF=.4;
    /** Plain colours for the plain version. */
    static final int RED=0x7a0911,DARK=0x3c050a,GLASSC=0xc8eef8,WHITE=0xffffff,YELLOW=0xffe04a;

    /** A splash this frame: its user, it, its clock, and where its user's body is drawn. */
    record SplashShown(UUID user,DiamondBlood.Splash s,float t,PlayerEntity p,Vec3d feet,float yaw){}
    /** A bottle this frame (the same). */
    record BottleShown(UUID user,DiamondBlood.Bottle b,float t,PlayerEntity p,Vec3d feet,float yaw,StandPresence.Body body,boolean ownEyes){}
    private static final List<SplashShown> SPLASHES=new ArrayList<>();
    private static final List<BottleShown> BOTTLES=new ArrayList<>();
    private static float delta;

    /** Gathers this frame's splashes and bottles (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        SPLASHES.clear();BOTTLES.clear();delta=tickDelta;
        if(mc.world==null)return false;
        for(var e:DiamondBlood.splashes().entrySet()){
            var s=e.getValue();float t=s.age(tickDelta);if(t<0||t>LENGTH+SPLAT_STAYS+SPLAT_FADES+1)continue;
            var p=mc.world.getPlayerByUuid(e.getKey());
            if(p!=null&&p.getPos().squaredDistanceTo(camera)>96*96)continue;
            Vec3d feet=p==null?null:p.getLerpedPos(tickDelta);float yaw=p==null?s.yaw():bodyYaw(p,tickDelta);
            if(p!=null)launch(mc,s,t,p,feet,yaw);
            if(s.from==null&&t>=RELEASE)continue;
            SPLASHES.add(new SplashShown(e.getKey(),s,t,p,feet,yaw));
        }
        for(var e:DiamondBlood.bottles().entrySet()){
            var b=e.getValue();float t=b.age(tickDelta);if(t<0)continue;
            var p=mc.world.getPlayerByUuid(e.getKey());
            if(p==null||p.getPos().squaredDistanceTo(camera)>96*96)continue;
            Vec3d feet=p.getLerpedPos(tickDelta);float yaw=bodyYaw(p,tickDelta);
            var body=DiamondPresence.body(e.getKey());
            fix(mc,b,t,p,feet,yaw,body);
            BOTTLES.add(new BottleShown(e.getKey(),b,t,p,feet,yaw,body,ownEyes(mc,p)));
        }
        return !SPLASHES.isEmpty()||!BOTTLES.isEmpty();
    }
    static float bodyYaw(PlayerEntity p,float delta){return MathHelper.lerpAngleDegrees(delta,p.prevBodyYaw,p.bodyYaw);}

    // ───────────────────────────── the splash ─────────────────────────────

    /**
     * (2.175.0, user request: "피 날리는것도 원작은 머리에서 흘러내리는 피를 손에 묻히고 스탠드가 피를 참격처럼
     * 날리는거야"; the user chose "사용자와 스탠드가 같이 휘두름": in the original, Josuke "flings his own blood ... much like
     * a water jet cutter", "Crazy Diamond's blood knife") The blade of blood its user and the stand slash out together: its
     * half chord at its full size (blocks); how its chord tilts (degrees off flat: high on its user's off-hand side, low on
     * the side the hand slashes down to, as the backhand goes); how far its keen edge bows on along its flight as well as
     * out from its chord (seen from the side it leads with it); how long it takes to open out of the hand (seconds).
     */
    static final double BLADE_HALF=.92,BOW_ON=.7;static final float CHORD_TILT=35,OPEN=.08f;
    /** On whom it struck: it bites in for this long before it bursts (seconds), sunk this far into them (blocks), and is gone this long after. */
    static final float BITE=.035f,GONE=.07f;static final double SINK=.12;
    /** Meeting no one, it breaks at the end of its reach over this long (seconds). */
    static final float BREAKS=.09f;
    /** The drops it sheds as it flies (falling to the floor, or ending on whom it is for), and those it breaks into at the end of its reach, meeting no one. */
    static final int SHED=14,BREAK_DROPS=12,DROPS=SHED+BREAK_DROPS;
    /** The drips that run off the palm wet with the wiped blood, as the arm winds and slashes. */
    static final int DRIPS=5;

    /**
     * The first frame drawn after the blood leaves the hand: where it leaves, where it flies to and how long it flies there
     * (the server's flight for how far whom it is for is), the way its blade lies, fixed (and where each drop that falls lies).
     */
    static void launch(MinecraftClient mc,DiamondBlood.Splash s,float t,PlayerEntity p,Vec3d feet,float yaw){
        if(s.from!=null||t<RELEASE||!s.flew())return;
        s.from=DiamondBlood.flickHand(p,feet,yaw,RELEASE,s.stopped);
        s.floor=FxSolids.groundY(mc.world,feet.add(0,.3,0));
        Vec3d go=way(s.yaw());
        var e=firstInReach(mc,p,feet,s.yaw());
        if(e!=null){
            s.aimed=e.getId();s.aim=nearSide(e,s.yaw(),delta);s.body=DiamondPunch.drawnFeet(e,delta);s.bodyHalf=e.getWidth()*.5;s.bodyTall=e.getHeight();
            s.flight=DiamondBlood.flight(s.body.subtract(feet).dotProduct(go)-s.bodyHalf);
        }else{
            s.aim=feet.add(go.multiply(CrazyDiamondRules.BODY_HALF+CrazyDiamondRules.SPLASH_REACH+.4)).add(0,1.15,0);
            s.flight=FLIGHT_MOST;
        }
        // (2.241.0) at King Crimson's heavy blows it breaks on the fists, short of the body
        var stop=CrimsonHeavy.before(p,s.from,s.aim);
        if(stop!=s.aim){s.aim=stop;s.aimed=-1;s.body=null;}
        orient(s,p.getMainArm()!=Arm.LEFT);
        plan(s);
    }
    /** The blade's chord (from its high horn to its low one) and the way its keen edge bows (out from the chord, down to the off-hand side, and on along its flight), as it leaves a {@code right} hand. */
    static void orient(DiamondBlood.Splash s,boolean right){
        Vec3d f=way(s.yaw()),r=right(f),d=s.aim.subtract(s.from);
        d=d.lengthSquared()<1e-6?f:d.normalize();
        double c=Math.cos(Math.toRadians(CHORD_TILT)),sn=Math.sin(Math.toRadians(CHORD_TILT)),side=right?1:-1;
        s.chord=r.multiply(c*side).add(0,-sn,0).normalize();
        s.bulge=r.multiply(-sn*side).add(0,-c,0).add(d.multiply(BOW_ON)).normalize();
    }
    /** Where the blade is {@code age} seconds after it left the hand: straight on from the hand to where it lands (a jet of it), as fast as the server's flight. */
    static Vec3d bladeAt(DiamondBlood.Splash s,float age){
        return s.from.lerp(s.aim,MathHelper.clamp(age/coreFlight(s),0,1));
    }
    /** How big the blade is (its half chord, blocks) {@code age} seconds after it left the hand: opening out of it. */
    static double bladeHalf(float age){return BLADE_HALF*(.2+.8*Ease.smooth(age,0,OPEN));}
    /** Whether the blade met whom the splash is for (a body this client saw in its reach, or the server's word: struck or a guard). */
    static boolean struck(DiamondBlood.Splash s){return s.landed()?s.did()!=CrazyDiamondBlood.NOBODY:s.aimed>=0;}
    /**
     * Each drop's end, once its throw is fixed: when it meets whom the splash is for (those that fly into them end on
     * them, not through them) and when it lies on the floor (seconds after the release, its lag in; NaN: it does not),
     * looked for every 1/120 s.
     */
    static void plan(DiamondBlood.Splash s){
        s.meets=new float[DROPS];s.lands=new float[DROPS];
        for(int k=0;k<DROPS;k++){
            s.meets[k]=s.lands[k]=Float.NaN;
            var toss=drop(s,k);float lag=lag(s,k);
            for(int i=1;i<=240;i++){
                double[] q=toss.at(i/120.0);
                if(s.body!=null&&inside(s,q)){s.meets[k]=lag+i/120f;break;}
                if(q[7]>.5){s.lands[k]=lag+i/120f;break;}
            }
        }
    }
    /** Whether a point is in the box of whom the splash is for as drawn at its release (a little inside its edges). */
    static boolean inside(DiamondBlood.Splash s,double[] q){
        double dx=q[0]-s.body.x,dz=q[2]-s.body.z,dy=q[1]-s.body.y,half=s.bodyHalf*.92;
        return Math.abs(dx)<=half&&Math.abs(dz)<=half&&dy>=0&&dy<=s.bodyTall;
    }
    /** When drop {@code k} leaves the blade (seconds after it left the hand): those it sheds along its way (more of them early, as it opens), those it breaks into at its end. */
    static float lag(DiamondBlood.Splash s,int k){
        float T=coreFlight(s);
        return k<SHED?T*.92f*(float)Math.pow(Ease.hash(s.seed()+k*31+11),1.4):T;
    }
    /** How long a drop that meets someone takes to go into them (seconds): its streak drawn in behind its head. */
    static final float ABSORB=.03f;
    /**
     * The first one in the splash's reach on this client (CrazyDiamondRules.splashLane from where {@code user} is drawn,
     * the way {@code yaw}), the nearest to their near side, in sight; or null: what the server judges where its presser
     * saw them.
     */
    static LivingEntity firstInReach(MinecraftClient mc,PlayerEntity user,Vec3d feet,float yaw){
        var f=way(yaw);var r=right(f);LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new net.minecraft.util.math.Box(feet,feet).expand(CrazyDiamondRules.SPLASH_REACH+3),x->
            x!=user&&x.isAlive()&&!x.isSpectator()&&x.canHit()&&!(x instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            var d=e.getLerpedPos(delta).subtract(feet);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!CrazyDiamondRules.splashLane(ahead,d.dotProduct(r),d.y,half,e.getHeight())||!user.canSee(e))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** Where a splash the way {@code yaw} lands on {@code e}: their near side at their chest, as drawn. */
    static Vec3d nearSide(LivingEntity e,float yaw,float delta){
        Vec3d go=way(yaw);
        return DiamondPunch.drawnFeet(e,delta).add(0,e.getHeight()*.66,0).subtract(go.multiply(e.getWidth()*.5*.85));
    }
    /** How long the blade flies from the hand to whom the splash is for (seconds): its own flight, the most if not yet fixed. */
    static float coreFlight(DiamondBlood.Splash s){return Float.isNaN(s.flight)?FLIGHT_MOST:s.flight;}
    /**
     * Drop {@code k}'s throw: those the blade sheds as it flies (peeled off along its chord, its horns most, behind its
     * keen edge; slower than it, flung on and out, falling), and those it breaks into at the end of its reach (flung on).
     */
    static FxToss drop(DiamondBlood.Splash s,int k){
        int sd=s.seed()+k*31;float T=coreFlight(s),lag=lag(s,k);
        Vec3d side=right(way(s.yaw())),fly=s.aim.subtract(s.from).multiply(1/T);
        Vec3d c=bladeAt(s,lag);double half=bladeHalf(lag);
        double along=Ease.hash(sd+1)*2-1;
        if(k<SHED){
            along=Math.signum(along)*Math.pow(Math.abs(along),.6)*.9;
            Vec3d from=c.add(s.chord.multiply(along*half)).subtract(s.bulge.multiply(.12*half));
            Vec3d v=fly.multiply(.25+.35*Ease.hash(sd+2)).add(s.chord.multiply(along*(1.2+1.8*Ease.hash(sd+3))))
                .add(side.multiply((Ease.hash(sd+4)-.5)*1.6)).add(0,.3+1.4*Ease.hash(sd+5),0);
            return FxToss.over(from,v,1.2,GRAVITY,s.floor,0,0);
        }
        Vec3d from=c.add(s.chord.multiply(along*half*.9));
        Vec3d v=fly.multiply(.3+.4*Ease.hash(sd+2)).add(s.chord.multiply(along*2)).add(side.multiply((Ease.hash(sd+4)-.5)*2.4)).add(0,.6+2*Ease.hash(sd+5),0);
        return FxToss.over(from,v,1.1,GRAVITY,s.floor,0,0);
    }
    /** Whether drop {@code k} is drawn: those the blade sheds always, those it breaks into only where it met no one. */
    static boolean shown(DiamondBlood.Splash s,int k){return k<SHED||!struck(s);}
    /** Seconds after the blood left the hand when drop {@code k} lies on the floor (NaN: it does not). */
    static float lands(DiamondBlood.Splash s,int k){return s.lands==null?Float.NaN:s.lands[k];}
    /** Seconds after the blood left the hand when drop {@code k} meets whom it is for (NaN: it does not). */
    static float meets(DiamondBlood.Splash s,int k){return s.meets==null?Float.NaN:s.meets[k];}

    static void splash(FxTex.Mesh m,SplashShown h){
        var s=h.s;float t=h.t;var mc=MinecraftClient.getInstance();
        if(h.p!=null&&s.flew()){
            boolean own=ownEyes(mc,h.p);
            if(!own){palm(m,h,t);handSlash(m,h,t);}
            standSlash(m,h,t);
        }
        if(s.from==null||s.chord==null)return;
        float age=t-RELEASE,T=coreFlight(s);
        boolean struck=struck(s);
        blade(m,h,age,T,struck);
        for(int k=0;k<DROPS;k++){
            if(!shown(s,k))continue;
            var toss=drop(s,k);int sd=s.seed()+k*13;
            float lag=lag(s,k),land=lands(s,k),meet=meets(s,k);
            if(!Float.isNaN(land)&&age>=land){floorSplat(m,s,toss,k,lag,age-land);continue;}
            if(!Float.isNaN(meet)&&age>=meet+ABSORB||age>2f||age<lag)continue;
            // flying; one that meets someone held at where it meets them, its streak drawn in behind it
            float own=(Float.isNaN(meet)?age:Math.min(age,meet))-lag;
            double[] q=toss.at(Math.max(0,own));
            Vec3d at=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
            if(vl<1e-3)continue;
            Vec3d dir=vel.multiply(1/vl);
            double len=Math.max(.04,Math.min(.3,vl*.024));
            if(!Float.isNaN(meet)&&age>meet)len*=1-(age-meet)/ABSORB;
            if(len<.005)continue;
            double half=(.018+.03*Ease.hash(sd))*Ease.smooth(age-lag,0,.03f);
            if(!m.light())m.stretch(at.subtract(dir.multiply(len)),at,half,Shape.DROP,Paint.matte(BLOOD,.95f).seed(sd));
            else if(half>.02)m.stretch(at.subtract(dir.multiply(len*.35)),at,half*.45,Shape.SPARK,Paint.light(BLOOD,.24f,1.15f).seed(sd));
        }
        // whom it struck (or the guard that took it): the blood bursting on them, drops falling off it
        if(struck&&age>=T)bodySplat(m,h,age-T);
    }
    /**
     * The blade of blood (BLADE: a crescent, matte, a wet gloss along its keen edge in the added pass) {@code age} seconds
     * after it left the hand: opening out of the hand and flying straight on to where it lands, its horns wearing a
     * little as it sheds its drops, a thin red mist after it; on whom it struck it bites in (sunk a little in, hotter) and
     * is gone as the blood bursts on them; meeting no one it breaks into drops at the end of its reach.
     */
    static void blade(FxTex.Mesh m,SplashShown h,float age,float T,boolean struck){
        var s=h.s;if(age<0)return;
        Vec3d go=s.aim.subtract(s.from);double len=go.length();Vec3d d=len<1e-6?way(s.yaw()):go.multiply(1/len);
        double half=bladeHalf(age);
        Vec3d c;float wear,heat=1;
        if(age<T){c=bladeAt(s,age);wear=.14f*age/T;}
        else if(struck){
            float since=age-T;if(since>BITE+GONE)return;
            c=s.aim.add(d.multiply(SINK*Ease.out(since,0,BITE*.6f)));
            half*=1+.1*Ease.smooth(since,0,BITE);
            wear=Ease.smooth(since,BITE*.5f,BITE+GONE);heat=1+.3f*(1-Ease.smooth(since,0,BITE+GONE));
        }else{
            float since=age-T;if(since>BREAKS)return;
            c=s.aim.add(d.multiply(since*len/T*.3));wear=Ease.smooth(since,0,BREAKS);
        }
        int sd=s.seed()+7;
        if(!m.light()){
            bladeQuad(m,c,s.chord,s.bulge,half,Paint.matte(BLOOD,.96f).worn(wear,.25f).heat(heat).seed(sd));
            // a thin red mist after it as it flies, drawn out from the hand
            if(age<T){
                double mist=Math.min(1.4,age/T*len);
                if(mist>.1)m.stretch(c.subtract(d.multiply(mist)),c.subtract(d.multiply(.06)),half*.3,Shape.SMEAR,Paint.matte(BLOOD,.42f).worn(.3f+.4f*age/T,.4f).seed(sd+3));
            }
        }else{
            // (2.175.0) its keen edge's wet gloss lit, and a little of the blood's red light about it as it flies (the first
            // real-game look: a dark thin line against the ground and the sky)
            bladeQuad(m,c,s.chord,s.bulge,half,Paint.light(BLOOD,.5f*(1-wear),1.25f*heat).worn(wear,.25f).seed(sd));
            float glow=(age<T?Ease.smooth(age,0,OPEN):1-Ease.smooth(age-T,0,struck?BITE+GONE:BREAKS))*(1-wear*.6f);
            if(glow>.01f)m.sprite(c.add(s.bulge.multiply(half*.18)),half*.95,sd,Shape.GLOW,Paint.light(BLOOD,.16f*glow,1f).seed(sd+5));
        }
    }
    /**
     * The blade drawn square on to the camera (as a slash cut in the air is seen: a flash of its flight, it may turn to
     * the camera), its chord along the chord seen from here and its keen edge toward its bow seen from here (from behind
     * its user: bowed down to the off-hand side; from the side: leading along its flight).
     */
    static void bladeQuad(FxTex.Mesh m,Vec3d c,Vec3d chord,Vec3d bulge,double half,Paint p){
        Vec3d n=m.camera().subtract(c);double nl=n.length();if(nl<1e-4)return;n=n.multiply(1/nl);
        Vec3d cu=chord.subtract(n.multiply(chord.dotProduct(n)));
        if(cu.lengthSquared()<.04){Vec3d[] f=m.facing(c);if(f==null)return;cu=f[0];}
        cu=cu.normalize();
        Vec3d cv=n.crossProduct(cu).normalize();
        if(cv.dotProduct(bulge)<0)cv=cv.multiply(-1);
        m.plane(c,cu.multiply(half),cv.multiply(half*Shape.BLADE.aspect()),Shape.BLADE,p);
    }
    /** When drip {@code k} runs off the palm (seconds into the splash): once the blood is wiped onto it, before it is slashed out. */
    static float dripAt(DiamondBlood.Splash s,int k){return WIPED+.02f+(RELEASE-WIPED-.06f)*(k+.8f*(float)Ease.hash(s.seed()+k*53))/DRIPS;}
    /**
     * (2.175.0) The palm wet with the blood wiped off the brow (DiamondBloodFeature draws the wound and the palm): a bead
     * swelling on the fingertips as the arm winds, drips running off it (carried on a little by the hand) and falling.
     */
    static void palm(FxTex.Mesh m,SplashShown h,float t){
        var s=h.s;float end=s.stopped()?Math.min(RELEASE,s.stopped):RELEASE;
        if(t>=WIPED&&t<end){
            Vec3d hand=DiamondBlood.flickHand(h.p,h.feet,h.yaw,t,s.stopped);
            float grow=Ease.smooth(t,WIPED,RELEASE-.02f);
            for(int k=0;k<4;k++){
                int sd=s.seed()+k*7;
                Vec3d at=hand.add((Ease.hash(sd)-.5)*.08,-.02-.05*Ease.hash(sd+1),(Ease.hash(sd+2)-.5)*.08);
                double half=(.012+.018*grow)*(k==0?1.3:1);
                if(!m.light())m.stretch(at.add(0,.035*grow,0),at.add(0,-.04*grow,0),half,Shape.DROP,Paint.matte(BLOOD,.92f*grow).seed(sd));
                else if(k==0)m.sprite(at.add(0,.02,0),half*.9,sd,Shape.FLARE_B,Paint.light(BLOOD,.22f*grow,1.2f).seed(sd));
            }
        }
        double floor=Double.NaN;
        for(int k=0;k<DRIPS;k++){
            float at=dripAt(s,k);if(t<at||at>=end||t>at+1.6f)continue;
            if(Double.isNaN(floor))floor=FxSolids.groundY(MinecraftClient.getInstance().world,h.feet.add(0,.3,0));
            int sd=s.seed()+k*97;
            Vec3d from=DiamondBlood.flickHand(h.p,h.feet,h.yaw,at,s.stopped),on=DiamondBlood.flickHand(h.p,h.feet,h.yaw,at+.01f,s.stopped);
            Vec3d v=on.subtract(from).multiply(100*.45).add((Ease.hash(sd)-.5)*.5,-.3,(Ease.hash(sd+1)-.5)*.5);
            double[] q=FxToss.over(from,v,1.4,GRAVITY,floor,0,0).at(t-at);
            if(q[7]>.5){
                if(m.light())continue;
                float since=t-at-.15f;double size=.05+.03*Ease.hash(sd+2);
                float a=.9f*(1-Ease.smooth(t-at,1.1f,1.6f));
                m.plane(new Vec3d(q[0],floor+.02+.001*k,q[2]),new Vec3d(size,0,0),new Vec3d(0,0,size),Shape.SPLAT_B,Paint.matte(BLOOD,a).tint(dry(Ease.smooth(since,.3f,1.4f))).seed(sd));
                continue;
            }
            Vec3d p=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();if(vl<1e-3)continue;
            Vec3d dir=vel.multiply(1/vl);double half=.016+.01*Ease.hash(sd+3);
            if(!m.light())m.stretch(p.subtract(dir.multiply(Math.min(.16,vl*.025))),p,half,Shape.DROP,Paint.matte(BLOOD,.92f).seed(sd));
        }
    }
    /** How long the slashes' ribbons trail behind their hand and their fist (seconds), and how long they take to go once the blood has left. */
    static final float RIBBON_TAIL=.07f,RIBBON_GONE=.1f;
    /**
     * (2.175.0) The hand's slash: from as it unwinds (DRIVE) a ribbon of the blood's red light runs after the wet hand,
     * thickest at it; the blood gone from it (RELEASE), the tail runs on into where it left and the ribbon is gone.
     */
    static void handSlash(FxTex.Mesh m,SplashShown h,float t){
        var s=h.s;if(s.stopped()&&s.stopped<RELEASE)return;
        ribbon(m,t,DRIVE-.02f,RELEASE,.07,c->DiamondBlood.flickHand(h.p,h.feet,h.yaw,c,s.stopped),Paint.flow(BLOOD,.8f,1.25f).seed(s.seed()+41));
    }
    /**
     * (2.175.0) The stand's slash with its user, bigger (DiamondBlood's slash act): from as it is thrown out (CUT_STRIKE)
     * its fist's way is a wide ribbon of its light (its pink; the restoring mode's yellow), gone just after.
     */
    static void standSlash(FxTex.Mesh m,SplashShown h,float t){
        var s=h.s;var body=DiamondPresence.body(h.user);
        if(body==null||s.stopped()&&s.stopped<CUT_THROWN)return;
        var pal=h.p!=null&&DiamondMode.amount(h.p,delta)>.5f?RESTORE:FxTex.Palette.DIAMOND;
        ribbon(m,t,CUT_STRIKE,CUT_THROWN,.2*body.scale(),c->{float[] f=DiamondBlood.slashFist(s,c);return f==null?null:StandPunchFx.on(f,body);},Paint.flow(pal,.85f,1.2f).seed(s.seed()+43));
    }
    /** A ribbon of light along a way ({@code at}: where its head is at a time) from {@code from} to its end at {@code to}: its head at the way's now, trailing RIBBON_TAIL, the tail running on into the end once it is reached. */
    static void ribbon(FxTex.Mesh m,float t,float from,float to,double width,java.util.function.Function<Float,Vec3d> at,Paint p){
        if(!m.light()||t<from||t>to+RIBBON_GONE)return;
        float gone=Ease.smooth(t,to,to+RIBBON_GONE),head=Math.min(t,to),tail=Math.max(from,head-RIBBON_TAIL*(1-gone));
        float on=Ease.smooth(t,from,from+.03f)*(1-gone);
        if(head-tail<.003f||on<=.003f)return;
        int n=12;Vec3d[][] pts=new Vec3d[n+1][2];float[] u=new float[n+1];float[][] al=new float[n+1][2];Vec3d[] way=new Vec3d[n+1];
        for(int i=0;i<=n;i++){way[i]=at.apply(tail+(head-tail)*i/n);if(way[i]==null)return;}
        double run=0;
        for(int i=0;i<=n;i++){
            float k=i/(float)n;Vec3d q=way[i];
            Vec3d d=way[Math.min(n,i+1)].subtract(way[Math.max(0,i-1)]);
            Vec3d side=d.crossProduct(m.camera().subtract(q));
            side=side.lengthSquared()<1e-10?new Vec3d(0,1,0):side.normalize();
            double w=width*(.15+.85*k)*on;
            pts[i][0]=q.subtract(side.multiply(w));pts[i][1]=q.add(side.multiply(w));
            if(i>0)run+=q.distanceTo(way[i-1]);
            u[i]=(float)(run/.9)-t*3;
            // gone near the camera (it does not cut across the picture)
            float near=(float)Math.min(1,Math.max(0,(m.camera().distanceTo(q)-.8)/1.2));
            al[i][0]=al[i][1]=(float)Math.pow(k,1.3)*on*near;
        }
        m.grid(pts,u,new float[]{0,1},al,.8f,p);
    }
    /** How a drop that landed at {@code k} flew in: its flat way and how fast (blocks a second), just before it landed. */
    static Vec3d landedWay(DiamondBlood.Splash s,FxToss toss,int k,float lag){
        double[] q=toss.at(Math.max(0,lands(s,k)-lag-.02));
        return new Vec3d(q[3],0,q[5]);
    }
    /** A drop lying on the floor where it landed, {@code since} seconds ago: a splat drawn out the way it flew, little drops beyond it, drying darker, fading. */
    static void floorSplat(FxTex.Mesh m,DiamondBlood.Splash s,FxToss toss,int k,float lag,float since){
        if(m.light()||since>SPLAT_STAYS+SPLAT_FADES)return;
        double[] q=toss.at(lands(s,k)-lag+.001);
        int sd=s.seed()+k*17;
        double size=(.08+.13*Ease.hash(sd))*(.35+.65*Ease.out(since,0,.08f));
        Vec3d flew=landedWay(s,toss,k,lag);double speed=flew.length();
        Vec3d along=speed<.5?new Vec3d(Math.cos(Ease.hash(sd+3)*6.3),0,Math.sin(Ease.hash(sd+3)*6.3)):flew.multiply(1/speed),across=new Vec3d(-along.z,0,along.x);
        double drawn=1+Math.min(1.3,speed*.07);
        Vec3d c=new Vec3d(q[0],s.floor+.02+.0012*k,q[2]);
        float a=.92f*(1-Ease.smooth(since,SPLAT_STAYS,SPLAT_STAYS+SPLAT_FADES));
        int dry=dry(Ease.smooth(since,.5f,3.5f));
        m.plane(c,along.multiply(size*drawn),across.multiply(size/(1+.3*(drawn-1))),k%2==0?Shape.SPLAT_A:Shape.SPLAT_B,Paint.matte(BLOOD,a).tint(dry).seed(sd));
        // flying fast, little drops thrown on beyond it
        if(speed>6&&since>.03f)for(int j=0;j<2;j++){
            double off=size*drawn*(1.25+.5*j+.3*Ease.hash(sd+11+j)),side=(Ease.hash(sd+13+j)-.5)*size*.8,r=size*(.22-.06*j);
            Vec3d p=c.add(along.multiply(off)).add(across.multiply(side)).add(0,.0006,0);
            m.plane(p,along.multiply(r*1.3),across.multiply(r),Shape.SPLAT_B,Paint.matte(BLOOD,a).tint(dry).seed(sd+21+j));
        }
    }
    /** How the blood dries (0 fresh, 1 dry): its tint toward a dark brown red. */
    static int dry(float d){
        int r=Math.round(255*(1-.38f*d)),g=Math.round(255*(1-.5f*d)),b=Math.round(255*(1-.5f*d));
        return r<<16|g<<8|b;
    }
    /**
     * Whether {@code e} is the one this client sees out of, from their own eyes (its burst would sit in their eyes: their
     * screen has the blood; their hands are not drawn). The camera's own word (whether the camera drawing is behind
     * the body), not the game's perspective setting: on the filming tool's screens that setting read first person
     * while the camera stood behind the body (why was not found: the map's camera sets it each frame).
     */
    static boolean ownEyes(MinecraftClient mc,LivingEntity e){
        return e!=null&&e==mc.getCameraEntity()&&!mc.gameRenderer.getCamera().isThirdPerson();
    }
    /** A point on someone's body pulled toward the camera in front of it ({@code half}: half their width), at most halfway to the camera: what bursts on them is not hidden in them. */
    static Vec3d frontOf(FxTex.Mesh m,Vec3d at,double half){
        Vec3d to=m.camera().subtract(at);double d=to.length();if(d<1e-4)return at;
        return at.add(to.multiply(Math.min(half*1.25+.06,d*.5)/d));
    }
    /** (2.175.0, user request: "타격감 이펙트도 살려줘") How long the blade's hit flashes and its burst and ring play (seconds), and how big they are (half, blocks). */
    static final float HIT_FLASH=.06f,HIT_BURST_LIFE=.3f,HIT_RING=.22f;static final double HIT_BURST_HALF=.62,HIT_RING_HALF=.85;
    /**
     * Blood bursting on whom the splash struck (a guard's too), {@code since} seconds after it landed: a flash, the
     * impact's burst and ring of red light, the cut it leaves across them bright for an instant, the splatter, drops
     * falling off it (a guard: a blue burst and fewer of it, sliding down off the guard).
     */
    static void bodySplat(FxTex.Mesh m,SplashShown h,float since){
        if(since>SPLATTER_LIFE+.15f)return;
        var s=h.s;var mc=MinecraftClient.getInstance();
        int id=s.landed()&&s.target()>=0?s.target():s.aimed;
        Vec3d at=s.aim;
        var hit=mc.world.getEntityById(id) instanceof LivingEntity e?e:null;
        if(hit!=null)at=nearSide(hit,s.yaw(),delta);
        boolean guard=s.landed()&&s.did()==CrazyDiamondBlood.GUARDED;
        boolean seen=hit==null||!ownEyes(mc,hit);
        int sd=s.seed()+101;Vec3d go=way(s.yaw()),side=right(go);
        // in front of their body toward the camera (on its face it would be half in them, seen from the side)
        Vec3d front=frontOf(m,at,hit==null?.3:hit.getWidth()*.5);
        if(seen){
            if(m.light()){
                // the flash and the burst of the impact (a guard's blue), its ring and lines running out
                var pal=guard?GUARD_BLUE:BLOOD;
                if(since<HIT_FLASH*3)m.sprite(front,.55,Ease.hash(sd+2)*6,Shape.FLARE_B,Paint.light(pal,.9f*(float)Math.exp(-since/HIT_FLASH),1.6f).seed(sd+2));
                if(since<HIT_BURST_LIFE)m.sprite(front,HIT_BURST_HALF*(guard?.8:1),Ease.hash(sd+3)*6.3,Book.BURST,since/HIT_BURST_LIFE,Paint.light(pal,.75f,1.35f).seed(sd+3));
                if(since<HIT_RING){
                    float r=Ease.out(since,0,HIT_RING);
                    m.sprite(front,HIT_RING_HALF*(.35+.65*r),Ease.hash(sd+4)*6.3,Shape.RING,Paint.light(pal,.6f*(1-r),1.3f).worn(.7f*r,.3f).seed(sd+4));
                    if(!guard)m.sprite(front,HIT_RING_HALF*1.2*(.5+.5*r),Ease.hash(sd+5)*6.3,Shape.RING_LINES,Paint.light(pal,.5f*(1-r),1.2f).worn(.6f*r,.3f).seed(sd+5));
                }
                // the cut across them, along the blade's chord, bright for an instant
                if(!guard&&since<.12f&&s.chord!=null){
                    float w=Ease.smooth(since,.06f,.12f);
                    m.stretch(front.subtract(s.chord.multiply(.5)),front.add(s.chord.multiply(.5)),.035*(1-w),Shape.STREAK,Paint.light(BLOOD,.9f*(1-w),1.6f).seed(sd+6));
                }
                // a wet gloss on the splatter as it bursts
                if(since<.25f)m.sprite(front.add(0,.06,0),.1,Ease.hash(sd+1)*6,Shape.FLARE_B,Paint.light(BLOOD,.3f*(1-since/.25f),1.2f).seed(sd+1));
            }else if(since<SPLATTER_LIFE){
                // the splatter itself, out from where it landed (the blood stays on them: DiamondBloodFeature)
                float a=1-Ease.smooth(since,SPLATTER_LIFE-.15f,SPLATTER_LIFE);
                m.sprite(front,guard?SPLATTER_HALF*.72:SPLATTER_HALF*1.25,Ease.hash(sd)*6.3,Book.SPLATTER,since/SPLATTER_LIFE,Paint.matte(BLOOD,.96f*a).seed(sd));
            }
        }
        // drops falling off it (on a guard, more of them, sliding down off it)
        double floor=s.floor;
        for(int k=0;k<(guard?14:16);k++){
            int kd=sd+k*11;float life=.75f;if(since>=life)continue;
            Vec3d v=go.multiply(-(.6+1.6*Ease.hash(kd))).add(side.multiply((Ease.hash(kd+1)-.5)*2.8)).add(0,.4+1.8*Ease.hash(kd+2),0);
            double[] q=FxToss.over(at,v,1.5,GRAVITY,floor,0,0).at(since);
            Vec3d p=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
            if(q[7]>.5||vl<1e-3)continue;
            Vec3d dir=vel.multiply(1/vl);double half=.016+.012*Ease.hash(kd+3);
            if(!m.light())m.stretch(p.subtract(dir.multiply(Math.min(.2,vl*.03))),p,half,Shape.DROP,Paint.matte(BLOOD,.9f*(1-since/life)).seed(kd));
            else if(half>.022)m.stretch(p.subtract(dir.multiply(Math.min(.07,vl*.01))),p,half*.45,Shape.SPARK,Paint.light(BLOOD,.2f*(1-since/life),1.15f).seed(kd));
        }
    }

    // ───────────────────────────── the bottle ─────────────────────────────

    /**
     * Fixes, the first frame they are drawn: where the bottle is smashed (the stand's fist as it lands, else in front of
     * its user), where the drops that wet its shards leave the hand, and each throw's way as it leaves the hand (the
     * server's way worked out here: from the hand, swerved, bowed in on whom the blood is on).
     */
    static void fix(MinecraftClient mc,DiamondBlood.Bottle b,float t,PlayerEntity p,Vec3d feet,float yaw,StandPresence.Body body){
        if(b.smash==null&&t>=TOSS-.05f){
            if(body!=null){
                Vec3d fist=StandPunchFx.on(DiamondRush.grown(b.skin,dev.sangwoo.celestialfall.stand.CrazyDiamondStance.RUSH_R_HI,1,DiamondBlood.ARMS),body);
                b.smash=fist.add(way(body.yaw()).multiply(.12*body.scale()));
            }else{
                Vec3d go=way(b.yaw());b.smash=feet.add(go.multiply(SMASH_AHEAD)).add(right(go).multiply(SMASH_RIGHT)).add(0,SMASH_UP,0);
            }
        }
        if(b.wetFrom==null&&t>=WET_SNAP)b.wetFrom=DiamondBlood.wetHand(p,feet,yaw,WET_SNAP);
        if(!b.smashed())return;
        for(var th:b.throwsOf){
            if(th==null||th.flew()||!Float.isNaN(th.stopped)||b.flights[th.k]!=null)continue;
            float c=t-th.at;if(c<LEAD||c>LEAD+.3f||!Float.isNaN(b.ended)&&th.at+LEAD>=b.ended)continue;
            Vec3d to=chest(mc,b.target());if(to==null)continue;
            th.drawnFrom=releasedAt(p,feet,yaw,ownEyes(mc,p));
            th.from=CrazyDiamondRules.thrownFrom(feet.x,feet.y,feet.z,p.getYaw(),p.getMainArm()!=Arm.LEFT);
            double[] end={to.x,to.y,to.z};
            th.bend=CrazyDiamondRules.bend(th.from,end,CrazyDiamondRules.thrownOut(p.getYaw(),th.k));
            th.ticks=CrazyDiamondRules.flight(Math.sqrt(sq(end[0]-th.from[0])+sq(end[1]-th.from[1])+sq(end[2]-th.from[2])));
        }
    }
    static double sq(double v){return v*v;}
    /** Where the bottle is {@code t} seconds in, tossed up from the hand on an arc to where it is smashed (null: not in flight). */
    static Vec3d bottleAt(BottleShown h,float t){
        var b=h.b;if(t<TOSS||t>=BREAK||b.smash==null||b.stopped()&&t>=b.stopped)return null;
        Vec3d from=DiamondBlood.bottleHand(h.p,h.feet,h.yaw,TOSS);
        float u=Ease.unit(t,TOSS,BREAK);
        return from.lerp(b.smash,u).add(0,.4*4*u*(1-u),0);
    }
    /**
     * Where the shards lie on the hand that catches them {@code t} seconds in, and its forearm: over the fist (back a little
     * along the forearm from its end), above its box so that they are seen on it; sunk into it as the hand closes on them
     * and goes into the coat.
     */
    static Vec3d[] palm(BottleShown h,float t){
        Vec3d hand=DiamondBlood.bottleHand(h.p,h.feet,h.yaw,t),fore=DiamondBlood.bottleForearm(h.p,h.feet,h.yaw,t);
        double up=ABOVE_FIST*(1-Ease.smooth(t,HOLD,TUCK));
        return new Vec3d[]{hand.subtract(fore.multiply(.09)).add(0,up,0),fore};
    }
    /** Where shard {@code k} lies on the palm (off its middle: along the forearm, across it) and the way its tip points there. */
    static Vec3d[] onPalm(BottleShown h,int k,float t){
        Vec3d[] pl=palm(h,t);Vec3d fore=pl[1],across=fore.crossProduct(new Vec3d(0,1,0));
        across=across.lengthSquared()<1e-6?right(way(h.yaw)):across.normalize();
        int sd=h.b.seed()+k*53;
        // heaped on it: spread along the forearm and across it, the tips fanned up and out (a handful of glass)
        double a=(Ease.hash(sd)-.5)*.12,c=((k+.5)/CrazyDiamondRules.SHARDS-.5)*.14+(Ease.hash(sd+1)-.5)*.03,lift=.025*(k%3);
        Vec3d at=pl[0].add(fore.multiply(a)).add(across.multiply(c)).add(0,lift,0);
        double turn=((k+.5)/CrazyDiamondRules.SHARDS-.5)*2.2+(Ease.hash(sd+2)-.5)*.5;
        Vec3d tip=across.multiply(Math.sin(turn)*.7).add(fore.multiply(Math.cos(turn)*.4)).add(0,.75+.2*Ease.hash(sd+3),0).normalize();
        return new Vec3d[]{at,tip};
    }
    /**
     * Shard {@code k} of the bottle as it is drawn now before it is in the coat (null: not out yet, or in the coat):
     * from the smash it falls into the hand held out for it, catching the light; on the palm it lies until the hand is in
     * the coat. {centre, tip way, size}.
     */
    static Object[] caught(BottleShown h,int k,float t){
        var b=h.b;
        if(!b.smashed()||t<BREAK||t>=TUCKED||b.smash==null||!Float.isNaN(b.ended)&&t>=b.ended)return null;
        Vec3d[] lie=onPalm(h,k,Math.max(t,CAUGHT));
        if(t>=CAUGHT){
            // a little bounce on the palm as they land, settling
            float since=t-CAUGHT;Vec3d at=lie[0].add(0,.02*Math.max(0,Math.sin(since*28))*Math.exp(-since*14),0);
            double size=PALM_SCALE*(1-.6*Ease.smooth(t,TUCK-.03f,TUCKED));
            return new Object[]{at,lie[1],size};
        }
        // falling from the smash into the palm: out a little first, then down into it, faster as it comes
        int sd=b.seed()+k*41;double az=Ease.hash(sd)*Math.PI*2;
        Vec3d out=new Vec3d(Math.cos(az),0,Math.sin(az));
        float u=Ease.unit(t,BREAK,CAUGHT),e=u*u*(3-2*u);
        Vec3d bend=b.smash.add(out.multiply(.32+.18*Ease.hash(sd+1))).add(0,.22+.2*Ease.hash(sd+2),0);
        Vec3d at=b.smash.multiply((1-e)*(1-e)).add(bend.multiply(2*e*(1-e))).add(lie[0].multiply(e*e));
        double spin=(1-e)*10+k;
        Vec3d spun=new Vec3d(Math.cos(spin),Math.sin(spin*1.3)*.6,Math.sin(spin)).normalize();
        return new Object[]{at,spun.lerp(lie[1],e).normalize(),1+(PALM_SCALE-1)*e};
    }
    /** How red shard {@code k} is (0 clean glass, 1 wet with the blood). */
    static float wet(float t,int k){return Ease.smooth(t,wetAt(k),wetAt(k)+.05f);}
    /** How strongly the shard of a throw {@code c} seconds after its press glows the restoring light (0 to 1): up as the arm cocks, full as it leaves the hand. */
    static float glow(DiamondBlood.Throw th,float c){
        float g=Ease.smooth(c,T_OUT,LEAD);
        if(!Float.isNaN(th.stopped))g*=1-Ease.smooth(c,th.stopped,th.stopped+.1f);
        return g;
    }
    /** The shard of a throw in the throwing hand {@code c} seconds after its press (null: not in the hand): {centre, tip way}. */
    static Vec3d[] inHand(BottleShown h,DiamondBlood.Throw th,float c){
        if(c<IN_HAND||c>=LEAD||!Float.isNaN(th.stopped)&&c>=th.stopped||!Float.isNaN(h.b.ended)&&c>=h.b.ended-th.at)return null;
        Vec3d hand=DiamondBlood.throwHand(h.p,h.feet,h.yaw,c),fore=DiamondBlood.throwForearm(h.p,h.feet,h.yaw,c);
        return new Vec3d[]{hand.add(fore.multiply(.08)),fore};
    }
    /** A shard (its glass, its blood {@code red} of the way, its glints, its yellow {@code lit}) from its centre along its tip's way. */
    static void shard(FxTex.Mesh m,Vec3d c,Vec3d tip,double scale,float red,float lit,float alpha,int seed){
        Vec3d n=m.camera().subtract(c);if(n.lengthSquared()<1e-8)return;
        Vec3d side=tip.crossProduct(n);if(side.lengthSquared()<1e-10)side=right(tip.lengthSquared()<1e-6?new Vec3d(0,0,1):tip);
        side=side.normalize().multiply(SHARD_W*scale);Vec3d along=tip.multiply(SHARD_L*scale);
        Vec3d base=c.subtract(along),top=c.add(along);
        // the glass turned to and from the light as it turns: its glints come and go
        float glint=(float)(.35+.65*Math.max(0,Math.sin(seed*1.7+n.x*3.1+n.z*2.3+tip.y*4)));
        if(!m.light()){
            m.quad(base.subtract(side),base.add(side),top.add(side),top.subtract(side),Shape.SHARD,Paint.matte(GLASS,.95f*alpha).seed(seed));
            if(red>.01f)m.quad(base.subtract(side),base.add(side),top.add(side),top.subtract(side),Shape.SHARD_BLOOD,Paint.matte(BLOOD,red*alpha).seed(seed+1));
        }else{
            m.quad(base.subtract(side),base.add(side),top.add(side),top.subtract(side),Shape.SHARD,Paint.light(GLASS,.28f*glint*alpha*(1-.6f*red),1.05f).seed(seed));
            // the light caught on its edge now and then
            if(glint>.9f)m.sprite(top.lerp(c,.35),.07*scale,seed,Shape.FLARE_B,Paint.light(GLASS,.5f*(glint-.9f)*10*alpha,1.4f).seed(seed+2));
            if(lit>.01f){
                m.sprite(c,.26*scale,seed,Shape.GLOW,Paint.light(RESTORE,.5f*lit*alpha,1.1f));
                m.sprite(top,.16*scale,seed*.7,Shape.FLARE,Paint.light(RESTORE,.85f*lit*alpha,1.45f).seed(seed+3));
                m.quad(base.subtract(side.multiply(1.6)),base.add(side.multiply(1.6)),top.add(side.multiply(1.6)).add(tip.multiply(.04)),top.subtract(side.multiply(1.6)).add(tip.multiply(.04)),Shape.SHARD,Paint.light(RESTORE,.55f*lit*alpha,1.25f).seed(seed+5));
            }
        }
    }
    static void bottle(FxTex.Mesh m,BottleShown h){
        var b=h.b;float t=h.t;
        // a glint on the bottle as it goes up
        var at=bottleAt(h,t);
        if(at!=null&&m.light())m.sprite(at.add(0,.12,0),.12,t*5,Shape.FLARE_B,Paint.light(GLASS,.5f*Ease.smooth(t,TOSS,TOSS+.04f),1.3f).seed(b.seed()));
        if(!b.smashed()||b.smash==null)return;
        if(t>=BREAK&&t<BREAK+BITS)smash(m,h,t-BREAK);
        // its shards falling into the hand and lying on it, wetted
        for(int k=0;k<CrazyDiamondRules.SHARDS;k++){
            var c=h.ownEyes()?null:caught(h,k,t);
            if(c!=null){
                Vec3d p=(Vec3d)c[0],tip=(Vec3d)c[1];double size=(Double)c[2];
                shard(m,p,tip,size,wet(t,k),0,Ease.smooth(t,BREAK,BREAK+.03f),b.seed()+k*41);
                // the light caught as they fall in
                if(m.light()&&t<CAUGHT+.05f&&t>BREAK+.05f){
                    float u=Ease.unit(t,BREAK,CAUGHT+.05f);
                    m.sprite(p,.09*size,k+t*9,Shape.FLARE_B,Paint.light(GLASS,.55f*(float)Math.sin(Math.PI*u),1.45f).seed(b.seed()+k*43));
                }
            }
        }
        wetDrops(m,h,t);
        coat(m,h,t);
        spill(m,h,t);
        // the throws: each shard in the hand as it is drawn out and raised, its release, its flight
        for(var th:b.throwsOf)if(th!=null)thrown(m,h,th);
        for(var f:b.flights)if(f!=null)flight(m,h,f);
    }
    /** The smash, {@code since} seconds ago: a burst of glass light, a flash, a ring, glints flying out, glass bits falling, a dust of glass twinkling. */
    static void smash(FxTex.Mesh m,BottleShown h,float since){
        var b=h.b;Vec3d p=b.smash;int seed=b.seed()+7;
        if(m.light()&&since<SMASH_BURST){
            float life=since/SMASH_BURST,la=Ease.smooth(since,0,.012f);
            double turn=Ease.hash(seed)*Math.PI*2;
            m.sprite(p,.46,turn,Book.BURST,life,Paint.light(GLASS,.78f*la,1.12f).seed(seed));
            float kick=la*(1-life)*(1-life);
            m.sprite(p,.42,turn*.4,Shape.FLARE,Paint.light(GLASS,kick,1.6f).seed(seed+1));
            m.sprite(p,.22,turn*1.3+.6,Shape.FLARE_B,Paint.light(GLASS,kick,1.8f).seed(seed+2));
            // a quick, small ring of the air (a big faint one read as a soap bubble: the first film)
            double R=(.06+.32*Ease.out(life,0,.6f))/.76;
            Vec3d[] f=m.facing(p);
            if(f!=null&&life<.6f)m.plane(p,f[0].multiply(R),f[1].multiply(R),Shape.RING_B,Paint.light(GLASS,.42f*la*(1-life/.6f),1.05f).worn(Ease.smooth(life,.2f,.6f),.2f).seed(seed+3));
            // glints shot out
            for(int k=0;k<14;k++){
                int sd=seed+k*13;double az=Ease.hash(sd)*Math.PI*2,el=(Ease.hash(sd+1)-.4)*1.6;
                Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
                double r0=.1+.95*Ease.out(life,0,.7f);
                m.stretch(p.add(d.multiply(r0)),p.add(d.multiply(r0+.24*(1-life))),.024,Shape.SPARK,Paint.light(GLASS,.8f*la*(1-life),1.5f).seed(sd));
            }
        }
        // a dust of glass twinkling where it broke, drifting down
        if(m.light()&&since<.9f)for(int k=0;k<10;k++){
            int sd=seed+k*37;double az=Ease.hash(sd)*6.3,r=.15+.35*Ease.hash(sd+1);
            Vec3d d=p.add(Math.cos(az)*r,(Ease.hash(sd+2)-.4)*.4-.25*since,Math.sin(az)*r);
            float tw=(float)Math.max(0,Math.sin(since*(14+8*Ease.hash(sd+3))+k*1.9));
            m.sprite(d,.035+.02*Ease.hash(sd+4),k,Shape.FLARE_B,Paint.light(GLASS,.7f*tw*(1-since/.9f),1.5f).seed(sd));
        }
        // glass bits flying out and falling, catching the light
        double floor=FxSolids.groundY(MinecraftClient.getInstance().world,h.feet.add(0,.3,0));
        for(int k=0;k<16;k++){
            int sd=seed+k*29;float life=.8f+.4f*(float)Ease.hash(sd+5);if(since>=life)continue;
            double az=Ease.hash(sd+1)*Math.PI*2,el=(Ease.hash(sd+2)-.2)*1.3,speed=2+3.5*Ease.hash(sd+3);
            Vec3d v=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az)).multiply(speed);
            double[] q=FxToss.over(p,v,1.4,GRAVITY,floor,.25,.5).at(since);
            Vec3d at=new Vec3d(q[0],q[1],q[2]);
            double spin=since*(6+8*Ease.hash(sd+4))+k;
            Vec3d tip=new Vec3d(Math.cos(spin),Math.sin(spin*1.4)*.7,Math.sin(spin)).normalize();
            float fade=1-Ease.smooth(since,life-.25f,life);
            shard(m,at,tip,.29+.18*Ease.hash(sd+6),0,0,fade,sd);
        }
    }
    /** The drops of the flick over the shards in the hand: one to each (wetting it where it lands), a few falling past. */
    static void wetDrops(FxTex.Mesh m,BottleShown h,float t){
        var b=h.b;if(b.wetFrom==null||m.light())return;
        for(int k=0;k<CrazyDiamondRules.SHARDS;k++){
            float land=wetAt(k);if(t<WET_SNAP||t>=land+.15f)continue;
            Vec3d to=onPalm(h,k,land)[0];
            if(t<land){
                float u=Ease.unit(t,WET_SNAP,land);
                Vec3d at=b.wetFrom.lerp(to,u).add(0,.12*4*u*(1-u),0),ahead=b.wetFrom.lerp(to,Math.min(1,u+.15f)).add(0,.12*4*Math.min(1,u+.15f)*(1-Math.min(1,u+.15f)),0);
                Vec3d dir=ahead.subtract(at);if(dir.lengthSquared()<1e-8)continue;dir=dir.normalize();
                m.stretch(at.subtract(dir.multiply(.1)),at,.026,Shape.DROP,Paint.matte(BLOOD,.95f).seed(b.seed()+k*3));
            }else{
                // a little splash where it lands on the glass
                float since=t-land,a=1-since/.15f;
                m.sprite(to,.05+.05*since/.15f,k,Shape.SPLAT_B,Paint.matte(BLOOD,.8f*a).seed(b.seed()+k*5));
            }
        }
        // a few falling past the hand to the floor
        double floor=FxSolids.groundY(MinecraftClient.getInstance().world,h.feet.add(0,.3,0));
        Vec3d go=way(b.yaw());
        for(int k=0;k<6;k++){
            int sd=b.seed()+k*23;float age=t-WET_SNAP;if(age<0)continue;
            Vec3d v=go.multiply(.6+1.2*Ease.hash(sd)).add(right(go).multiply((Ease.hash(sd+1)-.7)*2)).add(0,-.3+.8*Ease.hash(sd+2),0);
            var toss=FxToss.over(b.wetFrom,v,1.2,GRAVITY,floor,0,0);
            double[] q=toss.at(age);
            if(q[7]>.5){
                if(age>SPLAT_STAYS+SPLAT_FADES)continue;
                float landT=0;for(int i=1;i<=120;i++)if(toss.at(i/60.0)[7]>.5){landT=i/60f;break;}
                float since=age-landT;double size=(.06+.07*Ease.hash(sd+4))*(.35+.65*Ease.out(since,0,.08f)),turn=Ease.hash(sd+5)*6.3;
                Vec3d c=new Vec3d(q[0],floor+.02+.0015*k,q[2]),u=new Vec3d(Math.cos(turn),0,Math.sin(turn)).multiply(size),w=new Vec3d(-Math.sin(turn),0,Math.cos(turn)).multiply(size);
                m.plane(c,u,w,Shape.SPLAT_B,Paint.matte(BLOOD,.9f*(1-Ease.smooth(since,SPLAT_STAYS,SPLAT_STAYS+SPLAT_FADES))).tint(dry(Ease.smooth(since,.5f,3.5f))).seed(sd));
                continue;
            }
            Vec3d at=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();if(vl<1e-3)continue;
            Vec3d dir=vel.multiply(1/vl);
            m.stretch(at.subtract(dir.multiply(Math.min(.22,vl*.03))),at,.02,Shape.DROP,Paint.matte(BLOOD,.9f).seed(sd));
        }
    }
    /** How many of a bottle's shards are in the coat {@code t} seconds in (tucked away, not yet drawn out again). */
    static int inCoat(DiamondBlood.Bottle b,float t){
        if(!b.smashed()||t<TUCKED)return 0;
        int n=CrazyDiamondRules.SHARDS;
        for(var th:b.throwsOf)if(th!=null&&Float.isNaN(th.stopped)&&t-th.at>=IN_HAND)n--;
        if(!Float.isNaN(b.ended)&&t>=b.ended)return 0;
        return Math.max(0,n);
    }
    /** The coat: a red glint as the shards go into it; while they are there it glints now and then; its bottle over with shards left, they drop out of it. */
    static void coat(FxTex.Mesh m,BottleShown h,float t){
        var b=h.b;int seed=b.seed()+61;
        Vec3d coat=DiamondBlood.coat(h.p,h.feet,h.yaw);
        if(m.light()&&t>=TUCK-.02f&&t<TUCKED+.16f){
            float a=Ease.smooth(t,TUCK-.02f,TUCKED)*(1-Ease.smooth(t,TUCKED+.04f,TUCKED+.16f));
            m.sprite(coat,.13,t*3,Shape.FLARE_B,Paint.light(GLASS,.75f*a,1.5f).tint(0xffc0c0).seed(seed));
            m.sprite(coat,.2,0,Shape.GLOW,Paint.light(BLOOD,.25f*a,1.1f).seed(seed+1));
        }
        int left=inCoat(b,t);
        if(m.light()&&left>0){
            // now and then the glass in the coat catches the light
            float every=1.15f,phase=(t-TUCKED+(float)Ease.hash(seed+2))%every,tw=Ease.smooth(phase,0,.06f)*(1-Ease.smooth(phase,.06f,.22f));
            if(tw>.01f)m.sprite(coat.add(0,(Ease.hash(seed+(int)((t-TUCKED)/every))-.5)*.12,0),.06,phase*4,Shape.FLARE_B,Paint.light(GLASS,.65f*tw,1.5f).tint(0xffd8d8).seed(seed+3));
        }
    }
    /**
     * The bottle over with shards left: they drop out of where they were (the coat, the throwing hand, the palm if it
     * was over before they were tucked away), tumbling, and are gone.
     */
    static void spill(FxTex.Mesh m,BottleShown h,float t){
        var b=h.b;if(Float.isNaN(b.ended)||!b.smashed()||b.ended<BREAK)return;
        float since=t-b.ended;if(since<0||since>1.4f)return;
        double floor=FxSolids.groundY(MinecraftClient.getInstance().world,h.feet.add(0,.3,0));
        Vec3d go=way(h.yaw),coat=DiamondBlood.coat(h.p,h.feet,h.yaw);
        for(int k=Math.max(0,b.thrownAtEnd);k<CrazyDiamondRules.SHARDS;k++){
            int sd=b.seed()+k*41;Vec3d start=coat;float red=1;
            if(b.ended<TUCKED){
                var c=caught(h,k,b.ended-.001f);if(c==null)continue;
                start=(Vec3d)c[0];red=wet(b.ended,k);
            }else{
                var th=b.throwsOf[k];
                var in=th!=null&&Float.isNaN(th.stopped)?inHand(h,th,b.ended-th.at-.001f):null;
                if(in!=null)start=in[0];
            }
            Vec3d v=go.multiply(.5+.6*Ease.hash(sd)).add(right(go).multiply((Ease.hash(sd+1)-.5)*1.2)).add(0,.4+.5*Ease.hash(sd+2),0);
            double[] q=FxToss.over(start,v,1.2,GRAVITY,floor,.2,.5).at(since);
            double spin=since*7+k;
            Vec3d tip=new Vec3d(Math.cos(spin)*.6,Math.sin(spin),Math.sin(spin*1.3)*.6).normalize();
            shard(m,new Vec3d(q[0],q[1],q[2]),tip,HAND_SCALE,red,0,1-Ease.smooth(since,.9f,1.4f),sd);
        }
    }
    /** A throw: the shard glinting out of the coat, in the hand as the arm cocks (glowing more and more), the flash and the air as it leaves the hand, then (until the server's flight is heard) its own flight. */
    static void thrown(FxTex.Mesh m,BottleShown h,DiamondBlood.Throw th){
        var b=h.b;float c=h.t-th.at;int seed=b.seed()+th.k*41;
        if(c<0||c>LEAD+1.6f||!Float.isNaN(b.ended)&&th.at>=b.ended)return;
        var in=h.ownEyes()?null:inHand(h,th,c);
        if(in!=null){
            shard(m,in[0],in[1],HAND_SCALE,1,glow(th,c),1,seed);
            // its glint as it comes out of the coat
            if(m.light()&&c<T_OUT+.1f){
                float a=Ease.smooth(c,IN_HAND,T_OUT)*(1-Ease.smooth(c,T_OUT,T_OUT+.1f));
                m.sprite(in[0],.14,c*6,Shape.FLARE_B,Paint.light(GLASS,.8f*a,1.6f).seed(seed+9));
            }
        }
        // (2.174.1) the arc the arm whips it through, over the shoulder and out ahead
        if(m.light()&&!h.ownEyes()&&Float.isNaN(th.stopped))whip(m,h,c,seed);
        // its release: a flash of the restoring light at the hand, the air shot out after it
        if(m.light()&&c>=LEAD&&c<LEAD+.16f&&Float.isNaN(th.stopped)){
            float since=c-LEAD,a=(1-since/.16f);
            Vec3d hand=releasedAt(h,th),fore=DiamondBlood.throwForearm(h.p,h.feet,h.yaw,LEAD);
            m.sprite(hand,.24*(1+since*2),seed,Shape.FLARE,Paint.light(RESTORE,.8f*a*a,1.5f).seed(seed+11));
            m.sprite(hand,.3,0,Shape.GLOW,Paint.light(RESTORE,.35f*a,1.1f).seed(seed+12));
            Vec3d side=right(new Vec3d(fore.x,0,fore.z).lengthSquared()<1e-6?way(h.yaw):new Vec3d(fore.x,0,fore.z).normalize());
            for(int j=0;j<4;j++){
                Vec3d off=side.multiply((j-1.5)*.07).add(0,(Ease.hash(seed+j)-.5)*.08,0);
                double r0=.15+2.2*since,len=.35*(1-since/.16f);
                m.stretch(hand.add(off).add(fore.multiply(r0)),hand.add(off).add(fore.multiply(r0+len)),.016,Shape.SPARK,Paint.light(GLASS,.55f*a,1.3f).seed(seed+13+j));
            }
        }
        // until the server's flight is heard: its own (the same curve as the server's, worked out here as it left the hand)
        if(th.flew()&&b.flights[th.k]==null&&Float.isNaN(th.stopped)){
            float ft=c-LEAD;if(ft<0||ft>th.ticks/20f+.5f)return;
            DiamondBlood.Throw w=th;
            flying(m,MinecraftClient.getInstance(),x->pendingAt(MinecraftClient.getInstance(),b,w,x),ft,seed);
        }
    }

    /**
     * (2.174.1; 2.175.0: round the discus's sweep) The whip of a throw: from as the shoulders come round (WHIP_FROM) the glowing shard draws a ribbon of the
     * restoring light along the way the hand takes it, its head at the hand and thickest there, its tail WHIP_TAIL behind
     * worn away; once it leaves the hand the tail runs on into where it left and the ribbon is gone WHIP_GONE after.
     */
    static final float WHIP_FROM=.27f,WHIP_TAIL=.075f,WHIP_GONE=.12f;
    static void whip(FxTex.Mesh m,BottleShown h,float c,int seed){
        if(c<WHIP_FROM||c>LEAD+WHIP_GONE)return;
        float gone=Ease.smooth(c,LEAD,LEAD+WHIP_GONE),head=Math.min(c,LEAD),tail=Math.max(WHIP_FROM,head-WHIP_TAIL*(1-gone));
        float on=Ease.smooth(c,WHIP_FROM,WHIP_FROM+.03f)*(1-gone);
        if(head-tail<.003f||on<=.003f)return;
        int n=14;Vec3d[][] pts=new Vec3d[n+1][2];float[] u=new float[n+1];float[][] al=new float[n+1][2];
        double run=0;Vec3d last=null;Vec3d[] at=new Vec3d[n+1];
        for(int i=0;i<=n;i++)at[i]=DiamondBlood.throwHand(h.p,h.feet,h.yaw,tail+(head-tail)*i/n);
        for(int i=0;i<=n;i++){
            float s=i/(float)n;Vec3d p=at[i];
            Vec3d d=at[Math.min(n,i+1)].subtract(at[Math.max(0,i-1)]);
            Vec3d side=d.crossProduct(m.camera().subtract(p));
            side=side.lengthSquared()<1e-10?new Vec3d(0,1,0):side.normalize();
            double w=(.015+.085*s)*on;
            pts[i][0]=p.subtract(side.multiply(w));pts[i][1]=p.add(side.multiply(w));
            if(last!=null)run+=p.distanceTo(last);last=p;
            u[i]=(float)(run/.9)-c*3;
            // gone near the camera (it does not cut across the picture)
            float near=(float)Math.min(1,Math.max(0,(m.camera().distanceTo(p)-.8)/1.2));
            al[i][0]=al[i][1]=(float)Math.pow(s,1.4)*on*near;
        }
        m.grid(pts,u,new float[]{0,1},al,.8f,Paint.flow(RESTORE,.7f,1.1f).seed(seed+31));
    }
    /** Where a throw's shard leaves the hand as drawn: the throwing hand (in its user's own first person, in front of the eyes a little down and right: that hand is not drawn there). */
    static Vec3d releasedAt(BottleShown h,DiamondBlood.Throw th){return releasedAt(h.p,h.feet,h.yaw,h.ownEyes());}
    static Vec3d releasedAt(PlayerEntity p,Vec3d feet,float yaw,boolean ownEyes){
        if(!ownEyes)return DiamondBlood.throwHand(p,feet,yaw,LEAD);
        var eye=p.getCameraPosVec(delta);var look=p.getRotationVec(delta);
        return eye.add(look.multiply(.6)).add(right(way(yaw)).multiply(.22)).add(0,-.22,0);
    }

    // ───────────────────────────── the flights ─────────────────────────────

    /** A way through the air: where a shard is {@code t} seconds after it left. */
    interface Way{Vec3d at(float t);}
    /** Where whom the blood is on is struck now (their chest, as drawn), or null if they are not here. */
    static Vec3d chest(MinecraftClient mc,int target){
        return mc.world!=null&&mc.world.getEntityById(target) instanceof LivingEntity e?DiamondPunch.drawnFeet(e,delta).add(0,e.getHeight()*.62,0):null;
    }
    /** Where a curve ends: whom it flies at as drawn, else on past its bend. */
    static double[] end(MinecraftClient mc,int target,double[] from,double[] bend){
        Vec3d to=chest(mc,target);
        return to==null?new double[]{from[0]+(bend[0]-from[0])*2,bend[1],from[2]+(bend[2]-from[2])*2}:new double[]{to.x,to.y,to.z};
    }
    /** A point of a curve from {@code from} bowed through {@code bend}, drawn from {@code drawnFrom} (faded over the first of it). */
    static Vec3d along(double[] from,double[] bend,double[] end,double u,Vec3d drawnFrom){
        double[] at=CrazyDiamondRules.shardAt(from,bend,end,u);
        Vec3d p=new Vec3d(at[0],at[1],at[2]);
        if(drawnFrom!=null)p=p.add(drawnFrom.subtract(from[0],from[1],from[2]).multiply(1-Ease.smooth((float)u,0,.45f)));
        return p;
    }
    /** Where shard flight {@code f} is {@code t} seconds after it left: the server's curve to whom the blood is on as drawn, from where this client drew it as it left. */
    static Vec3d flightAt(MinecraftClient mc,DiamondBlood.Flight f,float t){
        return along(f.from,f.bend,end(mc,f.target,f.from,f.bend),f.u(t),f.drawnFrom);
    }
    /** Where a throw drawn flying here is {@code t} seconds after it left the hand: its own curve, worked out here. */
    static Vec3d pendingAt(MinecraftClient mc,DiamondBlood.Bottle b,DiamondBlood.Throw th,float t){
        return along(th.from,th.bend,end(mc,b.target(),th.from,th.bend),Math.max(0,Math.min(1,t*20/Math.max(1,th.ticks))),th.drawnFrom);
    }
    /**
     * A shard flying along {@code way}, {@code t} seconds after it left: the shard (wet, glowing yellow), a yellow streak
     * behind it worn from its tail, glints left twinkling in its wake, a thin thread of blood after it.
     */
    static void flying(FxTex.Mesh m,MinecraftClient mc,Way way,float t,int seed){
        Vec3d p=way.at(t),back=way.at(Math.max(0,t-.02f));
        Vec3d dir=p.subtract(back);
        if(dir.lengthSquared()<1e-8){Vec3d ahead=way.at(t+.02f);dir=ahead.subtract(p);}
        if(dir.lengthSquared()<1e-8)return;dir=dir.normalize();
        // (2.175.0) spinning flat as a discus does, about the upright, its point sweeping round
        shard(m,p,spun(dir,t,seed),1.05,1,1,1,seed);
        if(m.light()){
            Vec3d tail=way.at(Math.max(0,t-.12f));
            m.stretch(tail,p,.05,Shape.STREAK,Paint.light(RESTORE,.85f,1.3f).seed(seed+7));
            m.stretch(tail,p,.11,Shape.SMEAR,Paint.light(RESTORE,.3f,1.1f).seed(seed+8));
            // glints left in its wake, twinkling out
            for(int j=1;j<=6;j++){
                float back2=j*.035f;if(t<back2)break;
                Vec3d q=way.at(t-back2).add((Ease.hash(seed+j*3)-.5)*.08,(Ease.hash(seed+j*3+1)-.5)*.08,(Ease.hash(seed+j*3+2)-.5)*.08);
                float tw=(float)(.5+.5*Math.sin(t*40+j*2.1));
                m.sprite(q,.045*(1-j/7f),j+t*5,Shape.FLARE_B,Paint.light(GLASS,.6f*tw*(1-j/7f),1.4f).seed(seed+20+j));
            }
        }else{
            Vec3d tail=way.at(Math.max(0,t-.07f));
            if(tail.squaredDistanceTo(p)>1e-4)m.stretch(tail,p,.014,Shape.DROP,Paint.matte(BLOOD,.8f).seed(seed+9));
        }
    }
    /** (2.175.0) How fast a thrown shard spins flat (radians a second: five turns). */
    static final double SPIN=Math.PI*10;
    /** The way a thrown shard's point lies {@code t} seconds into its flight along {@code dir}: flat, turned round the upright as it spins. */
    static Vec3d spun(Vec3d dir,float t,int seed){
        double h=Math.hypot(dir.x,dir.z);
        double a=Math.atan2(dir.z,dir.x)+t*SPIN+Ease.hash(seed+17)*6.3;
        return h<1e-6?new Vec3d(Math.cos(a),0,Math.sin(a)):new Vec3d(Math.cos(a),dir.y*.15,Math.sin(a)).normalize();
    }
    static void flight(FxTex.Mesh m,BottleShown h,DiamondBlood.Flight f){
        var mc=MinecraftClient.getInstance();float t=f.age(delta);
        if(t<0)return;
        int seed=h.b.seed()+f.k*41;
        if(!f.ended()||t<f.endedAt){
            if(t>f.ticks/20f+.5f)return;
            flying(m,mc,x->flightAt(mc,f,x),t,seed);
            return;
        }
        float since=t-f.endedAt;if(since>BITS)return;
        Vec3d at=f.endAt!=null?f.endAt:flightAt(mc,f,f.endedAt);
        Vec3d go=flightAt(mc,f,f.endedAt).subtract(flightAt(mc,f,Math.max(0,f.endedAt-.05f)));
        go=go.lengthSquared()<1e-8?new Vec3d(0,0,1):go.normalize();
        boolean hit=f.did==CrazyDiamondBlood.HIT,guard=f.did==CrazyDiamondBlood.BLOCKED;
        if(f.did==CrazyDiamondBlood.LOST){
            // whom it flew at gone: it drops where it was
            double floor=FxSolids.groundY(mc.world,at);
            double[] q=FxToss.over(at,go.multiply(1.5),1.2,GRAVITY,floor,.2,.5).at(since);
            shard(m,new Vec3d(q[0],q[1],q[2]),go,1,1,0,1-Ease.smooth(since,.8f,1.2f),seed);
            return;
        }
        if(m.light()&&since<HIT_BURST){
            float life=since/HIT_BURST,la=Ease.smooth(since,0,.01f);double turn=Ease.hash(seed+3)*6.3;
            // (2.175.0: "타격감 이펙트도 살려줘") a bigger burst, a white flash, a ring running out
            m.sprite(at,.44,turn,Book.BURST,life,Paint.light(guard?GUARD_BLUE:GLASS,.8f*la,1.15f).seed(seed+11));
            float kick=la*(1-life)*(1-life);
            m.sprite(at,.36,turn*.5,Shape.FLARE,Paint.light(RESTORE,kick,1.6f).seed(seed+12));
            if(since<.18f)m.sprite(at,.42,turn*.3,Shape.FLARE_B,Paint.light(guard?GUARD_BLUE:BLOOD,.85f*la*(float)Math.exp(-since/.045f),1.7f).seed(seed+14));
            if(since<.2f){float r=Ease.out(since,0,.2f);m.sprite(at,.25+.45*r,turn*.7,Shape.RING,Paint.light(guard?GUARD_BLUE:RESTORE,.55f*(1-r),1.3f).worn(.7f*r,.3f).seed(seed+15));}
            for(int k=0;k<8;k++){
                int sd=seed+k*7;double az=Ease.hash(sd)*6.3;
                Vec3d d=go.multiply(-.3).add(right(go).multiply(Math.cos(az))).add(0,Math.sin(az),0).normalize();
                double r0=.05+.6*Ease.out(life,0,.7f);
                m.stretch(at.add(d.multiply(r0)),at.add(d.multiply(r0+.17*(1-life))),.022,Shape.SPARK,Paint.light(GLASS,.75f*la*(1-life),1.5f).seed(sd));
            }
        }
        // in them: the blood bursting out where it went in (the splatter)
        var e=mc.world.getEntityById(f.target) instanceof LivingEntity le?le:null;
        if(hit&&!m.light()&&since<SPLATTER_LIFE&&(e==null||!ownEyes(mc,e))){
            float a=1-Ease.smooth(since,SPLATTER_LIFE-.15f,SPLATTER_LIFE);
            m.sprite(frontOf(m,at,e==null?.3:e.getWidth()*.5),SHARD_SPLATTER_HALF,Ease.hash(seed+13)*6.3,Book.SPLATTER,since/SPLATTER_LIFE,Paint.matte(BLOOD,.95f*a).seed(seed+13));
        }
        // (2.175.0) in them: blood spurting back out the way it came, falling
        if(hit&&since<.7f){
            double floor0=FxSolids.groundY(mc.world,at);
            for(int k=0;k<7;k++){
                int sd=seed+k*23;
                Vec3d v=go.multiply(-(.8+1.6*Ease.hash(sd))).add(right(go).multiply((Ease.hash(sd+1)-.5)*2.2)).add(0,.6+1.6*Ease.hash(sd+2),0);
                double[] q=FxToss.over(at,v,1.4,GRAVITY,floor0,0,0).at(since);
                Vec3d p=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
                if(q[7]>.5||vl<1e-3)continue;
                Vec3d dir=vel.multiply(1/vl);double half=.016+.012*Ease.hash(sd+3);
                if(!m.light())m.stretch(p.subtract(dir.multiply(Math.min(.18,vl*.03))),p,half,Shape.DROP,Paint.matte(BLOOD,.92f*(1-since/.7f)).seed(sd));
            }
        }
        // glass bits falling from where it broke
        double floor=FxSolids.groundY(mc.world,at);
        for(int k=0;k<8;k++){
            int sd=seed+k*19;float life=.7f+.3f*(float)Ease.hash(sd+5);if(since>=life)continue;
            Vec3d v=go.multiply(-(.4+Ease.hash(sd))).add(right(go).multiply((Ease.hash(sd+1)-.5)*3)).add(0,.6+1.6*Ease.hash(sd+2),0);
            double[] q=FxToss.over(at,v,1.4,GRAVITY,floor,.25,.5).at(since);
            double spin=since*(8+6*Ease.hash(sd+3))+k;
            Vec3d tip=new Vec3d(Math.cos(spin),Math.sin(spin*1.3)*.7,Math.sin(spin)).normalize();
            shard(m,new Vec3d(q[0],q[1],q[2]),tip,.25+.15*Ease.hash(sd+4),k%2==0&&hit?.8f:0,0,1-Ease.smooth(since,life-.25f,life),sd);
        }
    }

    // ───────────────────────────── the passes ─────────────────────────────

    /** Everything of this frame's T, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var h:SPLASHES)splash(m,h);
        for(var h:BOTTLES)bottle(m,h);
    }
    /** The plain dots (only when the textured effects cannot be drawn): its blood and its glass. */
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        for(var h:SPLASHES){
            var s=h.s;if(s.from==null||s.chord==null)continue;float age=h.t-RELEASE,T=coreFlight(s);
            // the blade: a few dots along its chord
            if(age>=0&&age<T)for(int i=-2;i<=2;i++)m.softDisc(bladeAt(s,age).add(s.chord.multiply(i*.3*bladeHalf(age))),.07,RED,.85f);
            for(int k=0;k<DROPS;k++){
                if(!shown(s,k))continue;
                float meet=meets(s,k),lag=lag(s,k);
                if(!Float.isNaN(meet)&&age>=meet||age<lag)continue;
                double[] q=drop(s,k).at(Math.max(0,age-lag));
                if(age>2.5f)continue;
                m.softDisc(new Vec3d(q[0],q[1]+.02,q[2]),q[7]>.5?.1:.04,q[7]>.5?DARK:RED,.8f);
            }
        }
        for(var h:BOTTLES){
            for(int k=0;k<CrazyDiamondRules.SHARDS;k++){var c=caught(h,k,h.t);if(c!=null)m.softDisc((Vec3d)c[0],.05,wet(h.t,k)>.5f?RED:GLASSC,.85f);}
            for(var th:h.b.throwsOf){if(th==null)continue;var in=inHand(h,th,h.t-th.at);if(in!=null)m.softDisc(in[0],.05,RED,.85f);}
        }
    }
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        var mc=MinecraftClient.getInstance();
        for(var h:BOTTLES){
            var b=h.b;
            if(b.smashed()&&b.smash!=null&&h.t>=BREAK&&h.t<BREAK+.3f)m.softDisc(b.smash,.5*(1-(h.t-BREAK)/.3f),WHITE,.6f);
            for(var th:b.throwsOf){
                if(th==null)continue;float c=h.t-th.at;var in=inHand(h,th,c);
                if(in!=null&&glow(th,c)>.01f)m.softDisc(in[0],.18,YELLOW,.6f*glow(th,c));
                if(th.flew()&&b.flights[th.k]==null&&Float.isNaN(th.stopped)&&c>=LEAD&&c<LEAD+th.ticks/20f+.5f)m.softDisc(pendingAt(mc,b,th,c-LEAD),.15,YELLOW,.7f);
            }
            for(var f:b.flights)if(f!=null&&!f.ended()&&f.age(delta)>=0)m.softDisc(flightAt(mc,f,f.age(delta)),.15,YELLOW,.7f);
        }
    }
    /** The light they cast: the smash's flash, the glowing shard in the hand and its release, the shards in flight, their hits. */
    static void frame(FxFrame fr,Vec3d camera){
        var mc=MinecraftClient.getInstance();
        // (2.175.0) the blade of blood's red as it flies, and the flash of its hit
        for(var h:SPLASHES){
            var s=h.s;if(s.from==null||s.chord==null)continue;float age=h.t-RELEASE,T=coreFlight(s);
            if(age>=0&&age<T)fr.light(bladeAt(s,age),0xff3a2a,3.5,.7f);
            else if(age>=T&&age<T+.4f&&struck(s))fr.light(s.aim,s.landed()&&s.did()==CrazyDiamondBlood.GUARDED?0xa8d8ff:0xff4a3a,6,1.8f*(float)Math.exp(-(age-T)/.09f));
        }
        for(var h:BOTTLES){
            var b=h.b;float t=h.t;
            if(b.smashed()&&b.smash!=null&&t>=BREAK&&t<BREAK+.4f)fr.light(b.smash,0xd8f4ff,6,2f*Ease.smooth(t,BREAK-.01f,BREAK+.01f)*(float)Math.exp(-(t-BREAK)/.1f));
            for(var th:b.throwsOf){
                if(th==null||!Float.isNaN(th.stopped))continue;float c=t-th.at;
                var in=inHand(h,th,c);
                if(in!=null&&glow(th,c)>.01f)fr.light(in[0],0xffe04a,3.2,1.1f*glow(th,c));
                if(c>=LEAD&&c<LEAD+.2f)fr.light(DiamondBlood.throwHand(h.p,h.feet,h.yaw,LEAD),0xffe070,4.5,1.6f*(float)Math.exp(-(c-LEAD)/.06f));
                if(th.flew()&&b.flights[th.k]==null&&c>=LEAD&&c<LEAD+th.ticks/20f+.5f)fr.light(pendingAt(mc,b,th,c-LEAD),0xffe070,3.5,.9f);
            }
            for(var f:b.flights){
                if(f==null)continue;float a=f.age(delta);
                if(a<0)continue;
                if(!f.ended()||a<f.endedAt)fr.light(flightAt(mc,f,a),0xffe070,3.5,.9f);
                else if(a-f.endedAt<.3f&&f.endAt!=null)fr.light(f.endAt,f.did==CrazyDiamondBlood.HIT?0xffb0a0:0xd8f4ff,5,1.6f*(float)Math.exp(-(a-f.endedAt)/.08f));
            }
        }
    }

    // ───────────────────────────── the bottle in the air ─────────────────────────────

    /** How big the bottle is drawn, in the hand and in the air alike (blocks across the game's sprite: about the size the game holds an item in hand). */
    static final float BOTTLE_SIZE=.5f;
    /**
     * The glass bottle (the game's own item, AFTER_ENTITIES) from when the hand brings it out of the coat until the stand's
     * fist smashes it: upright in the hand, then tossed up on its arc turning over. It turns round its upright to face the
     * camera, and turns over in the picture: a flat item seen edge on is a line (held as the game holds an item, the first
     * film's side view showed none of it). Not in the hand in its user's own first person view (that hand is not drawn there).
     */
    static void renderBottles(WorldRenderContext ctx){
        var mc=MinecraftClient.getInstance();
        if(DiamondBlood.bottles().isEmpty()||mc.world==null||ctx.consumers()==null)return;
        float d=ctx.tickDelta();Vec3d cam=ctx.camera().getPos();
        for(var e:DiamondBlood.bottles().entrySet()){
            var b=e.getValue();float t=b.age(d);
            if(t<SHOWS||t>=BREAK||b.stopped()&&t>=b.stopped)continue;
            var p=mc.world.getPlayerByUuid(e.getKey());if(p==null||p.isInvisible())continue;
            boolean held=t<TOSS;
            if(held&&p==mc.getCameraEntity()&&!ctx.camera().isThirdPerson())continue;
            var h=new BottleShown(e.getKey(),b,t,p,p.getLerpedPos(d),bodyYaw(p,d),null,false);
            var at=held?DiamondBlood.bottleHand(p,h.feet,h.yaw,t):bottleAt(h,t);
            if(at==null||at.squaredDistanceTo(cam)>96*96)continue;
            var ms=ctx.matrixStack();ms.push();
            ms.translate(at.x-cam.x,at.y-cam.y,at.z-cam.z);
            ms.multiply(RotationAxis.POSITIVE_Y.rotation((float)Math.atan2(cam.x-at.x,cam.z-at.z)));
            if(!held)ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-260*Ease.unit(t,TOSS,BREAK)));
            ms.scale(BOTTLE_SIZE,BOTTLE_SIZE,BOTTLE_SIZE);
            int light=WorldRenderer.getLightmapCoordinates(mc.world,BlockPos.ofFloored(at));
            mc.getItemRenderer().renderItem(DiamondBlood.bottleStack(),ModelTransformationMode.NONE,light,OverlayTexture.DEFAULT_UV,ms,ctx.consumers(),mc.world,0);
            ms.pop();
        }
    }
}
