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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.DiamondBlood.*;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;

/**
 * The blood and the glass of Crazy Diamond's T (2.173.0), drawn with the textured effects (a new character's skills
 * are: "새 방식"), not large ("너무 큰 이펙트가 아니고 퀄리티가 좋게"), nothing over the whole screen but the blood the user
 * asked to cover the screen of whom it strikes (DiamondBloodHud). Every piece is a function of its skill's clock.
 * <ul>
 * <li>The splash: a few drops gather on the fingertips as the arm winds in; as it snaps, the blood flies off them, drops
 * drawn out along their way, matte red (the blood palette): those at whom it is for land on them as the server's blow
 * does (a splat bursting there, drops falling off it), the rest fall on in a spray and lie where they land, splats on
 * the floor drying darker and fading a few seconds on.</li>
 * <li>The bottle: tossed up out of the hand turning over (the game's glass bottle), smashed by the stand's fist: a burst
 * of glass light, a flash, glass bits flying out and falling, glints; six shards (the glass palette, see-through, their
 * broken edges catching the light) thrown out round its user into their ring, where they hang turning slowly round
 * them; the flick over them sends a drop to each, which wets it red where it lands.</li>
 * <li>A throw: the shard to go glows the restoring light's yellow, rises and turns its point to whom the blood is on;
 * it flies the server's curve, a yellow streak and a thin thread of blood behind it; in them it breaks with a burst of
 * glass and blood (glass on a guard, glass on a block), bits falling. The stand's fist holds the yellow light as it
 * jabs. Its bottle over with shards left, they drop to the floor and are gone.</li>
 * </ul>
 * Should the textured effects not be drawable, plain dots of blood and glass are drawn.
 */
final class DiamondBloodFx {
    private DiamondBloodFx(){}
    static final FxTex.Palette BLOOD=FxTex.Palette.BLOOD,GLASS=FxTex.Palette.GLASS,RESTORE=FxTex.Palette.RESTORE,GUARD_BLUE=FxTex.Palette.GUARD;
    /** The splash's drops: how many fly at whom it is for, how many in all; the gravity they fall by (blocks/s²). */
    static final int CORE=6,DROPS=18;
    static final double GRAVITY=17;
    /** How long a splat on the floor stays, and how long it takes to fade (seconds after it landed). */
    static final float SPLAT_STAYS=4.5f,SPLAT_FADES=1.5f;
    /** A shard's half width and half length (blocks: a hand long, so that it reads on its ring from the game's camera; the first film's 0.26 blocks were specks). */
    static final double SHARD_W=.08,SHARD_L=.18;
    /** How long the smash's burst plays, its bits fly, a hit's burst plays (seconds). */
    static final float SMASH_BURST=.42f,BITS=1.2f,HIT_BURST=.36f;
    /** Plain colours for the plain version. */
    static final int RED=0x7a0911,DARK=0x3c050a,GLASSC=0xc8eef8,WHITE=0xffffff,YELLOW=0xffe04a;

    /** A splash this frame: its user, it, its clock, and where its user's body is drawn. */
    record SplashShown(UUID user,DiamondBlood.Splash s,float t,PlayerEntity p,Vec3d feet,float yaw){}
    /** A bottle this frame (the same). */
    record BottleShown(UUID user,DiamondBlood.Bottle b,float t,PlayerEntity p,Vec3d feet,float yaw,StandPresence.Body body){}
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
            fix(b,t,p,feet,yaw,body);
            BOTTLES.add(new BottleShown(e.getKey(),b,t,p,feet,yaw,body));
        }
        return !SPLASHES.isEmpty()||!BOTTLES.isEmpty();
    }
    static float bodyYaw(PlayerEntity p,float delta){return MathHelper.lerpAngleDegrees(delta,p.prevBodyYaw,p.bodyYaw);}

    // ───────────────────────────── the splash ─────────────────────────────

    /** The first frame drawn after the blood leaves the hand: where it leaves and where it flies to, fixed (and where each drop that falls lies). */
    static void launch(MinecraftClient mc,DiamondBlood.Splash s,float t,PlayerEntity p,Vec3d feet,float yaw){
        if(s.from!=null||t<RELEASE||!s.flew())return;
        s.from=DiamondBlood.flickHand(p,feet,yaw,RELEASE,s.stopped);
        s.floor=FxSolids.groundY(mc.world,feet.add(0,.3,0));
        var e=firstInReach(mc,p,feet,s.yaw());
        if(e!=null){s.aimed=e.getId();s.aim=nearSide(e,s.yaw(),delta);s.body=DiamondPunch.drawnFeet(e,delta);s.bodyHalf=e.getWidth()*.5;s.bodyTall=e.getHeight();}
        else{Vec3d go=way(s.yaw());s.aim=feet.add(go.multiply(CrazyDiamondRules.BODY_HALF+CrazyDiamondRules.SPLASH_REACH+.4)).add(0,1.15,0);}
        plan(s);
    }
    /**
     * Each drop's end, once its throw is fixed: when it meets whom the splash is for (the spray's drops that fly into
     * them end on them, not through them: the core's meet them as the server's blow lands, met) and when it lies on the
     * floor (seconds after the release, its lag in; NaN: it does not), looked for every 1/120 s.
     */
    static void plan(DiamondBlood.Splash s){
        s.meets=new float[DROPS];s.lands=new float[DROPS];
        for(int k=0;k<DROPS;k++){
            s.meets[k]=s.lands[k]=Float.NaN;
            var toss=drop(s,k);float lag=lag(s,k);
            for(int i=1;i<=192;i++){
                double[] q=toss.at(i/120.0);
                if(k>=CORE&&s.body!=null&&inside(s,q)){s.meets[k]=lag+i/120f;break;}
                if(q[7]>.5){s.lands[k]=lag+i/120f;break;}
            }
        }
    }
    /** Whether a point is in the box of whom the splash is for as drawn at its release (a little inside its edges). */
    static boolean inside(DiamondBlood.Splash s,double[] q){
        double dx=q[0]-s.body.x,dz=q[2]-s.body.z,dy=q[1]-s.body.y,half=s.bodyHalf*.92;
        return Math.abs(dx)<=half&&Math.abs(dz)<=half&&dy>=0&&dy<=s.bodyTall;
    }
    /** How long after the release drop {@code k} leaves the hand: the core's at once, the spray's over the next few hundredths (so they do not leave in one line). */
    static float lag(DiamondBlood.Splash s,int k){return k<CORE?0:.035f*(float)Ease.hash(s.seed()+k*31+11);}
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
    /** How long the core drops fly from the hand to whom the splash is for (seconds). */
    static final float CORE_FLIGHT=CONTACT-RELEASE;
    /** Drop {@code k}'s throw from the hand (the core ones at whom it is for, landing as it lands; the rest a spray falling on). */
    static FxToss drop(DiamondBlood.Splash s,int k){
        int sd=s.seed()+k*31;Vec3d go=way(s.yaw()),side=right(go);
        if(k<CORE){
            // at the aim (spread a little), arriving as the splash lands: dropping on under gravity, so thrown that much higher
            Vec3d jit=side.multiply((Ease.hash(sd+1)-.5)*.32).add(0,(Ease.hash(sd+2)-.5)*.3,0);
            Vec3d v=s.aim.add(jit).subtract(s.from).multiply(1/CORE_FLIGHT).add(0,.5*GRAVITY*CORE_FLIGHT,0);
            return FxToss.over(s.from,v,.05,GRAVITY,s.floor,0,0);
        }
        // the spray: a wide fan off the fingertips (those flying into whom it is for end on them: plan), leaving a little apart
        double speed=3.5+4.5*Ease.hash(sd+3),spread=(Ease.hash(sd+5)-.5)*1.6,lift=.4+2.2*Ease.hash(sd+7);
        Vec3d v=go.multiply(speed).add(side.multiply(spread*speed)).add(0,lift,0);
        Vec3d from=s.from.add(side.multiply((Ease.hash(sd+9)-.5)*.12)).add(go.multiply(.05*Ease.hash(sd+13))).add(0,(Ease.hash(sd+15)-.5)*.08,0);
        return FxToss.over(from,v,1.1,GRAVITY,s.floor,0,0);
    }
    /** Whether core drop {@code k} met whom the splash is for (a body this client saw in its reach, or the server's word). */
    static boolean met(DiamondBlood.Splash s,int k){return k<CORE&&(s.aimed>=0||s.landed()&&s.did()!=CrazyDiamondBlood.NOBODY);}
    /** Seconds after the blood left the hand when drop {@code k} lies on the floor (NaN: it does not: it met someone, or it falls past where it is looked for). */
    static float lands(DiamondBlood.Splash s,int k){
        if(met(s,k)||s.lands==null)return Float.NaN;
        return s.lands[k];
    }
    /** Seconds after the blood left the hand when drop {@code k} meets whom it is for (NaN: it does not). */
    static float meets(DiamondBlood.Splash s,int k){
        if(met(s,k))return CORE_FLIGHT;
        return k<CORE||s.meets==null?Float.NaN:s.meets[k];
    }
    static void splash(FxTex.Mesh m,SplashShown h){
        var s=h.s;float t=h.t;
        // gathering on the fingertips as the arm winds in
        if(t<RELEASE&&h.p!=null&&s.flew()&&!m.light()){
            Vec3d hand=DiamondBlood.flickHand(h.p,h.feet,h.yaw,t,s.stopped);
            float grow=Ease.smooth(t,.02f,RELEASE-.02f);
            for(int k=0;k<3;k++){
                int sd=s.seed()+k*7;
                Vec3d at=hand.add((Ease.hash(sd)-.5)*.07,-.02-.04*Ease.hash(sd+1),(Ease.hash(sd+2)-.5)*.07);
                m.stretch(at.add(0,.03*grow,0),at.add(0,-.035*grow,0),(.012+.014*grow),Shape.DROP,Paint.matte(BLOOD,.9f*grow).seed(sd));
            }
        }
        if(s.from==null)return;
        float age=t-RELEASE;
        for(int k=0;k<DROPS;k++){
            var toss=drop(s,k);int sd=s.seed()+k*13;
            float lag=lag(s,k),land=lands(s,k),meet=meets(s,k);
            if(!Float.isNaN(land)&&age>=land){floorSplat(m,s,toss,k,lag,age-land);continue;}
            if(!Float.isNaN(meet)&&age>=meet+ABSORB||age>1.6f||age<lag)continue;
            // flying; one that meets someone held at where it meets them, its streak drawn in behind it
            float own=(Float.isNaN(meet)?age:Math.min(age,meet))-lag;
            double[] q=toss.at(Math.max(0,own));
            Vec3d at=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
            if(vl<1e-3)continue;
            Vec3d dir=vel.multiply(1/vl);
            double len=k<CORE?Math.max(.05,Math.min(.24,vl*.025)):Math.max(.04,Math.min(.15,vl*.02));
            if(!Float.isNaN(meet)&&age>meet)len*=1-(age-meet)/ABSORB;
            if(len<.005)continue;
            double half=(k<CORE?.045:.02+.02*Ease.hash(sd))*Ease.smooth(age-lag,0,.03f);
            if(!m.light())m.stretch(at.subtract(dir.multiply(len)),at,half,Shape.DROP,Paint.matte(BLOOD,.95f).seed(sd));
            // a wet glint on the bigger ones
            else if(k<CORE)m.stretch(at.subtract(dir.multiply(len*.4)),at,half*.5,Shape.SPARK,Paint.light(BLOOD,.25f,1.1f).seed(sd));
        }
        // whom it struck (or the guard that took it): a splat bursting on them, drops falling off it
        if(age>=CORE_FLIGHT){
            boolean struck=s.landed()?s.did()!=CrazyDiamondBlood.NOBODY:s.aimed>=0;
            if(struck)bodySplat(m,h,age-CORE_FLIGHT);
        }
    }
    /** A drop lying on the floor where it landed, {@code since} seconds ago: a splat growing out, drying darker, fading. */
    static void floorSplat(FxTex.Mesh m,DiamondBlood.Splash s,FxToss toss,int k,float lag,float since){
        if(m.light()||since>SPLAT_STAYS+SPLAT_FADES)return;
        double[] q=toss.at(lands(s,k)-lag+.001);
        int sd=s.seed()+k*17;
        double size=(k<CORE?.22:.09+.12*Ease.hash(sd))*(.35+.65*Ease.out(since,0,.08f));
        double turn=Ease.hash(sd+3)*Math.PI*2;
        Vec3d c=new Vec3d(q[0],s.floor+.02+.0015*k,q[2]),u=new Vec3d(Math.cos(turn),0,Math.sin(turn)).multiply(size),v=new Vec3d(-Math.sin(turn),0,Math.cos(turn)).multiply(size);
        float a=.92f*(1-Ease.smooth(since,SPLAT_STAYS,SPLAT_STAYS+SPLAT_FADES));
        int dry=dry(Ease.smooth(since,.5f,3.5f));
        m.plane(c,u,v,k%2==0?Shape.SPLAT_A:Shape.SPLAT_B,Paint.matte(BLOOD,a).tint(dry).seed(sd));
    }
    /** How the blood dries (0 fresh, 1 dry): its tint toward a dark brown red. */
    static int dry(float d){
        int r=Math.round(255*(1-.38f*d)),g=Math.round(255*(1-.5f*d)),b=Math.round(255*(1-.5f*d));
        return r<<16|g<<8|b;
    }
    /** The splat bursting on whom the splash struck (a guard's too), {@code since} seconds after it landed. */
    static void bodySplat(FxTex.Mesh m,SplashShown h,float since){
        if(since>1.2f)return;
        var s=h.s;var mc=MinecraftClient.getInstance();
        int id=s.landed()&&s.target()>=0?s.target():s.aimed;
        Vec3d at=s.aim;
        if(mc.world.getEntityById(id) instanceof LivingEntity e)at=nearSide(e,s.yaw(),delta);
        boolean guard=s.landed()&&s.did()==CrazyDiamondBlood.GUARDED;
        int sd=s.seed()+101;Vec3d go=way(s.yaw()),side=right(go);
        // the burst itself, out from where it landed and gone (the blood stays on them: DiamondBloodFeature)
        if(since<.3f&&!m.light()){
            float a=Ease.smooth(since,0,.02f)*(1-Ease.smooth(since,.12f,.3f));
            double r=(guard?.22:.3)*(.4+.6*Ease.out(since,0,.08f));
            m.sprite(at.subtract(go.multiply(.08)),r,Ease.hash(sd)*6,Shape.SPLAT_A,Paint.matte(BLOOD,.9f*a).seed(sd));
        }
        // drops falling off it (on a guard, more of them, sliding down off it)
        double floor=s.floor;
        for(int k=0;k<(guard?9:6);k++){
            int kd=sd+k*11;float life=.7f;if(since>=life)continue;
            Vec3d v=go.multiply(-(.6+1.4*Ease.hash(kd))).add(side.multiply((Ease.hash(kd+1)-.5)*2.4)).add(0,.4+1.6*Ease.hash(kd+2),0);
            double[] q=FxToss.over(at,v,1.5,GRAVITY,floor,0,0).at(since);
            Vec3d p=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
            if(q[7]>.5||vl<1e-3)continue;
            Vec3d dir=vel.multiply(1/vl);
            if(!m.light())m.stretch(p.subtract(dir.multiply(Math.min(.2,vl*.03))),p,.02,Shape.DROP,Paint.matte(BLOOD,.9f*(1-since/life)).seed(kd));
        }
    }

    // ───────────────────────────── the bottle ─────────────────────────────

    /** Where shard {@code k} of a bottle hangs {@code t} seconds into it, round its user's feet at {@code feet} (CrazyDiamondRules.hangs, as the server's). */
    static Vec3d ringAt(DiamondBlood.Bottle b,int k,Vec3d feet,float t){
        double[] o=CrazyDiamondRules.hangs(k,t*20);
        return feet.add(o[0],o[1],o[2]);
    }
    /** Fixes, the first frame they are drawn, where the bottle is smashed (the stand's fist as it lands, else in front of its user) and where the drops that wet its shards leave the hand. */
    static void fix(DiamondBlood.Bottle b,float t,PlayerEntity p,Vec3d feet,float yaw,StandPresence.Body body){
        if(b.smash==null&&t>=TOSS-.05f){
            if(body!=null){
                Vec3d fist=StandPunchFx.on(DiamondRush.grown(dev.sangwoo.celestialfall.stand.CrazyDiamondStance.RUSH_R_HI,1,DiamondBlood.ARMS),body);
                b.smash=fist.add(way(body.yaw()).multiply(.12*body.scale()));
            }else{
                Vec3d go=way(b.yaw());b.smash=feet.add(go.multiply(SMASH_AHEAD)).add(right(go).multiply(SMASH_RIGHT)).add(0,SMASH_UP,0);
            }
        }
        if(b.wetFrom==null&&t>=WET+RELEASE)b.wetFrom=DiamondBlood.wetHand(p,feet,yaw,WET+RELEASE);
    }
    /** Where the bottle is {@code t} seconds in, tossed up from the hand on an arc to where it is smashed (null: not in flight). */
    static Vec3d bottleAt(BottleShown h,float t){
        var b=h.b;if(t<TOSS||t>=BREAK||b.smash==null||b.stopped()&&t>=b.stopped)return null;
        Vec3d from=DiamondBlood.bottleHand(h.p,h.feet,h.yaw,TOSS);
        float u=Ease.unit(t,TOSS,BREAK);
        return from.lerp(b.smash,u).add(0,.4*4*u*(1-u),0);
    }
    /** The tip's way of shard {@code k} as it hangs: up and out from its user, wobbling. */
    static Vec3d ringTip(DiamondBlood.Bottle b,int k,Vec3d feet,Vec3d at,float t){
        Vec3d out=new Vec3d(at.x-feet.x,0,at.z-feet.z);out=out.lengthSquared()<1e-6?new Vec3d(1,0,0):out.normalize();
        double w=Math.sin(t*2.3+k*1.9)*.25;
        return out.multiply(.42+w).add(right(out).multiply(.18*Math.cos(t*1.7+k))).add(0,1,0).normalize();
    }
    /** Shard {@code k} as it is drawn on its ring now (null: not there: in flight, fallen, or not out yet): {centre, tip way}. */
    static Vec3d[] onRing(BottleShown h,int k,float t){
        var b=h.b;
        if(!b.smashed()||t<BREAK||b.flights[k]!=null)return null;
        if(!Float.isNaN(b.ended)&&k>=b.thrownAtEnd&&t>=b.ended)return null;
        Vec3d ring=ringAt(b,k,h.feet,t),tip=ringTip(b,k,h.feet,ring,t);
        if(t<RINGED&&b.smash!=null){
            // thrown out of the smash into its place, spinning, slowing as it gets there
            float u=Ease.unit(t,BREAK,RINGED),e=1-(1-u)*(1-u)*(1-u);
            Vec3d at=b.smash.lerp(ring,e).add(0,.35*Math.sin(Math.PI*u),0);
            double spin=(1-e)*9+k;
            Vec3d spun=new Vec3d(Math.cos(spin),Math.sin(spin*1.3)*.6,Math.sin(spin)).normalize();
            return new Vec3d[]{at,spun.lerp(tip,e).normalize()};
        }
        // a throw pressed for it: rising, its point turning to whom the blood is on
        var th=b.throwsOf[k];
        if(th!=null&&Float.isNaN(th.stopped)&&t>=th.at){
            float c=t-th.at,turn=Ease.smooth(c,0,LEAD-.02f);
            var mc=MinecraftClient.getInstance();
            if(mc.world.getEntityById(b.target()) instanceof LivingEntity e){
                Vec3d to=DiamondPunch.drawnFeet(e,delta).add(0,e.getHeight()*.62,0).subtract(ring).normalize();
                tip=tip.lerp(to,turn).normalize();
            }
            ring=ring.add(0,.12*turn,0);
        }
        return new Vec3d[]{ring,tip};
    }
    /** How red shard {@code k} is (0 clean glass, 1 wet with the blood). */
    static float wet(float t,int k){return Ease.smooth(t,wetAt(k),wetAt(k)+.05f);}
    /** How strongly shard {@code k} glows the restoring light now (0 to 1): from its throw's press until it flies. */
    static float glow(DiamondBlood.Bottle b,int k,float t){
        var th=b.throwsOf[k];if(th==null||t<th.at)return 0;
        float g=Ease.smooth(t-th.at,0,.1f);
        if(!Float.isNaN(th.stopped))g*=1-Ease.smooth(t-th.at,th.stopped,th.stopped+.1f);
        return g;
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
        // the shards on their ring
        for(int k=0;k<CrazyDiamondRules.SHARDS;k++){
            var r=onRing(h,k,t);if(r!=null){shard(m,r[0],r[1],1,wet(t,k),glow(b,k,t),Ease.smooth(t,BREAK,BREAK+.03f),b.seed()+k*41);continue;}
            // fallen as the bottle was over: dropping to the floor, darkening, gone
            if(!Float.isNaN(b.ended)&&k>=b.thrownAtEnd&&b.flights[k]==null&&t>=b.ended)fall(m,h,k,t-b.ended);
        }
        wetDrops(m,h,t);
        for(var f:b.flights)if(f!=null)flight(m,h,f);
    }
    /** The smash, {@code since} seconds ago: a burst of glass light, a flash, rings, glints flying out, glass bits falling. */
    static void smash(FxTex.Mesh m,BottleShown h,float since){
        var b=h.b;Vec3d p=b.smash;int seed=b.seed()+7;
        if(m.light()&&since<SMASH_BURST){
            float life=since/SMASH_BURST,la=Ease.smooth(since,0,.012f);
            double turn=Ease.hash(seed)*Math.PI*2;
            m.sprite(p,.42,turn,Book.BURST,life,Paint.light(GLASS,.75f*la,1.1f).seed(seed));
            float kick=la*(1-life)*(1-life);
            m.sprite(p,.4,turn*.4,Shape.FLARE,Paint.light(GLASS,kick,1.6f).seed(seed+1));
            m.sprite(p,.2,turn*1.3+.6,Shape.FLARE_B,Paint.light(GLASS,kick,1.8f).seed(seed+2));
            // a quick, small ring of the air (a big faint one read as a soap bubble: the first film)
            double R=(.06+.3*Ease.out(life,0,.6f))/.76;
            Vec3d[] f=m.facing(p);
            if(f!=null&&life<.6f)m.plane(p,f[0].multiply(R),f[1].multiply(R),Shape.RING_B,Paint.light(GLASS,.4f*la*(1-life/.6f),1.05f).worn(Ease.smooth(life,.2f,.6f),.2f).seed(seed+3));
            // glints shot out
            for(int k=0;k<10;k++){
                int sd=seed+k*13;double az=Ease.hash(sd)*Math.PI*2,el=(Ease.hash(sd+1)-.4)*1.6;
                Vec3d d=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
                double r0=.1+.9*Ease.out(life,0,.7f);
                m.stretch(p.add(d.multiply(r0)),p.add(d.multiply(r0+.22*(1-life))),.025,Shape.SPARK,Paint.light(GLASS,.8f*la*(1-life),1.5f).seed(sd));
            }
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
    /** Fallen shard {@code k}, {@code since} seconds after its bottle was over: dropping from where it hung, darkening, gone. */
    static void fall(FxTex.Mesh m,BottleShown h,int k,float since){
        if(since>1.4f)return;
        var b=h.b;Vec3d from=ringAt(b,k,h.feet,b.ended);
        Vec3d out=new Vec3d(from.x-h.feet.x,0,from.z-h.feet.z);out=out.lengthSquared()<1e-6?new Vec3d(1,0,0):out.normalize();
        double floor=FxSolids.groundY(MinecraftClient.getInstance().world,from);
        double[] q=FxToss.over(from,out.multiply(.8).add(0,.6,0),1.2,GRAVITY,floor,.2,.5).at(since);
        double spin=since*7+k;
        Vec3d tip=new Vec3d(Math.cos(spin)*.6,Math.sin(spin),Math.sin(spin*1.3)*.6).normalize();
        shard(m,new Vec3d(q[0],q[1],q[2]),tip,1,wet(b.ended,k),0,1-Ease.smooth(since,.9f,1.4f),b.seed()+k*41);
    }
    /** The drops of the flick over the shards: one from the hand to each shard (wetting it where it lands), a few falling past. */
    static void wetDrops(FxTex.Mesh m,BottleShown h,float t){
        var b=h.b;if(b.wetFrom==null||m.light())return;
        float from=WET+RELEASE;
        for(int k=0;k<CrazyDiamondRules.SHARDS;k++){
            float land=wetAt(k);if(t<from||t>=land+.15f)continue;
            Vec3d to=ringAt(b,k,h.feet,land);
            if(t<land){
                float u=Ease.unit(t,from,land);
                Vec3d at=b.wetFrom.lerp(to,u).add(0,.25*4*u*(1-u),0),ahead=b.wetFrom.lerp(to,Math.min(1,u+.15f)).add(0,.25*4*Math.min(1,u+.15f)*(1-Math.min(1,u+.15f)),0);
                Vec3d dir=ahead.subtract(at);if(dir.lengthSquared()<1e-8)continue;dir=dir.normalize();
                m.stretch(at.subtract(dir.multiply(.12)),at,.03,Shape.DROP,Paint.matte(BLOOD,.95f).seed(b.seed()+k*3));
            }else{
                // a little splash where it lands on the glass
                float since=t-land,a=1-since/.15f;
                m.sprite(to,.07+.06*since/.15f,k,Shape.SPLAT_B,Paint.matte(BLOOD,.8f*a).seed(b.seed()+k*5));
            }
        }
        // a few falling past the ring to the floor
        double floor=FxSolids.groundY(MinecraftClient.getInstance().world,h.feet.add(0,.3,0));
        Vec3d go=way(b.yaw());
        for(int k=0;k<6;k++){
            int sd=b.seed()+k*23;float age=t-from;if(age<0)continue;
            Vec3d v=go.multiply(1.5+2*Ease.hash(sd)).add(right(go).multiply((Ease.hash(sd+1)-.5)*4)).add(0,.5+Ease.hash(sd+2),0);
            var toss=FxToss.over(b.wetFrom,v,1.2,GRAVITY,floor,0,0);
            double[] q=toss.at(age);
            if(q[7]>.5){
                if(age>SPLAT_STAYS+SPLAT_FADES)continue;
                float landT=0;for(int i=1;i<=120;i++)if(toss.at(i/60.0)[7]>.5){landT=i/60f;break;}
                float since=age-landT;double size=(.07+.08*Ease.hash(sd+4))*(.35+.65*Ease.out(since,0,.08f)),turn=Ease.hash(sd+5)*6.3;
                Vec3d c=new Vec3d(q[0],floor+.02+.0015*k,q[2]),u=new Vec3d(Math.cos(turn),0,Math.sin(turn)).multiply(size),w=new Vec3d(-Math.sin(turn),0,Math.cos(turn)).multiply(size);
                m.plane(c,u,w,Shape.SPLAT_B,Paint.matte(BLOOD,.9f*(1-Ease.smooth(since,SPLAT_STAYS,SPLAT_STAYS+SPLAT_FADES))).tint(dry(Ease.smooth(since,.5f,3.5f))).seed(sd));
                continue;
            }
            Vec3d at=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();if(vl<1e-3)continue;
            Vec3d dir=vel.multiply(1/vl);
            m.stretch(at.subtract(dir.multiply(Math.min(.25,vl*.03))),at,.022,Shape.DROP,Paint.matte(BLOOD,.9f).seed(sd));
        }
    }

    // ───────────────────────────── the flights ─────────────────────────────

    /** Where whom the blood is on is struck now (their chest, as drawn), or null if they are not here. */
    static Vec3d chest(MinecraftClient mc,int target){
        return mc.world!=null&&mc.world.getEntityById(target) instanceof LivingEntity e?DiamondPunch.drawnFeet(e,delta).add(0,e.getHeight()*.62,0):null;
    }
    /** Where shard flight {@code f} is {@code t} seconds after it left: the server's curve to whom the blood is on as drawn, from where this client drew it as it left. */
    static Vec3d flightAt(MinecraftClient mc,DiamondBlood.Flight f,float t){
        double u=f.u(t);
        Vec3d to=chest(mc,f.target);
        double[] end=to==null?new double[]{f.from[0]+(f.bend[0]-f.from[0])*2,f.bend[1],f.from[2]+(f.bend[2]-f.from[2])*2}:new double[]{to.x,to.y,to.z};
        double[] at=CrazyDiamondRules.shardAt(f.from,f.bend,end,u);
        Vec3d p=new Vec3d(at[0],at[1],at[2]);
        if(f.drawnFrom!=null){
            Vec3d off=f.drawnFrom.subtract(f.from[0],f.from[1],f.from[2]);
            p=p.add(off.multiply(1-Ease.smooth((float)u,0,.45f)));
        }
        return p;
    }
    static void flight(FxTex.Mesh m,BottleShown h,DiamondBlood.Flight f){
        var mc=MinecraftClient.getInstance();float t=f.age(delta);
        int seed=h.b.seed()+f.k*41;
        if(!f.ended()||t<f.endedAt){
            if(t>f.ticks/20f+.5f)return;
            Vec3d p=flightAt(mc,f,t),back=flightAt(mc,f,Math.max(0,t-.02f));
            Vec3d dir=p.subtract(back);
            if(dir.lengthSquared()<1e-8){Vec3d ahead=flightAt(mc,f,t+.02f);dir=ahead.subtract(p);}
            if(dir.lengthSquared()<1e-8)return;dir=dir.normalize();
            shard(m,p,dir,1.05,1,1,1,seed);
            if(m.light()){
                // a yellow streak behind it, worn from its tail
                Vec3d tail=flightAt(mc,f,Math.max(0,t-.12f));
                m.stretch(tail,p,.05,Shape.STREAK,Paint.light(RESTORE,.85f,1.3f).seed(seed+7));
                m.stretch(tail,p,.11,Shape.SMEAR,Paint.light(RESTORE,.3f,1.1f).seed(seed+8));
            }else{
                Vec3d tail=flightAt(mc,f,Math.max(0,t-.07f));
                if(tail.squaredDistanceTo(p)>1e-4)m.stretch(tail,p,.022,Shape.DROP,Paint.matte(BLOOD,.85f).seed(seed+9));
            }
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
            m.sprite(at,.3,turn,Book.BURST,life,Paint.light(guard?GUARD_BLUE:GLASS,.7f*la,1.1f).seed(seed+11));
            float kick=la*(1-life)*(1-life);
            m.sprite(at,.28,turn*.5,Shape.FLARE,Paint.light(RESTORE,kick,1.6f).seed(seed+12));
            for(int k=0;k<6;k++){
                int sd=seed+k*7;double az=Ease.hash(sd)*6.3;
                Vec3d d=go.multiply(-.3).add(right(go).multiply(Math.cos(az))).add(0,Math.sin(az),0).normalize();
                double r0=.05+.55*Ease.out(life,0,.7f);
                m.stretch(at.add(d.multiply(r0)),at.add(d.multiply(r0+.16*(1-life))),.022,Shape.SPARK,Paint.light(GLASS,.75f*la*(1-life),1.5f).seed(sd));
            }
        }
        // in them: a splat of blood bursting out where it went in
        if(hit&&!m.light()&&since<.3f){
            float a=Ease.smooth(since,0,.02f)*(1-Ease.smooth(since,.1f,.3f));
            m.sprite(at.subtract(go.multiply(.06)),.22*(.4+.6*Ease.out(since,0,.08f)),Ease.hash(seed+13)*6,Shape.SPLAT_B,Paint.matte(BLOOD,.9f*a).seed(seed+13));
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
    /** The restoring light in the stand's fist as it jabs a throw. */
    static void fistLight(FxTex.Mesh m,BottleShown h){
        if(!m.light()||h.body==null)return;
        float lit=DiamondBlood.fistLight(h.user,delta);if(lit<=.01f)return;
        float[] f=DiamondBlood.fist(h.user,delta);if(f==null)return;
        Vec3d p=StandPunchFx.on(f,h.body);double sc=h.body.scale();int seed=h.b.seed()+71;
        m.sprite(p,.34*sc,h.t*1.3,Shape.GLOW,Paint.light(RESTORE,.45f*lit,1.05f));
        m.sprite(p,.24*sc,-h.t*2,Shape.FLARE,Paint.light(RESTORE,.9f*lit,1.5f).seed(seed));
    }

    // ───────────────────────────── the passes ─────────────────────────────

    /** Everything of this frame's T, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var h:SPLASHES)splash(m,h);
        for(var h:BOTTLES){bottle(m,h);fistLight(m,h);}
    }
    /** The plain dots (only when the textured effects cannot be drawn): its blood and its glass. */
    static void alpha(EffectMesh m){
        if(FxTex.ready())return;
        for(var h:SPLASHES){
            var s=h.s;if(s.from==null)continue;float age=h.t-RELEASE;
            for(int k=0;k<DROPS;k++){
                float meet=meets(s,k),lag=lag(s,k);
                if(!Float.isNaN(meet)&&age>=meet||age<lag)continue;
                double[] q=drop(s,k).at(Math.max(0,age-lag));
                if(age>2.5f)continue;
                m.softDisc(new Vec3d(q[0],q[1]+.02,q[2]),q[7]>.5?.1:.04,q[7]>.5?DARK:RED,.8f);
            }
        }
        for(var h:BOTTLES)for(int k=0;k<CrazyDiamondRules.SHARDS;k++){
            var r=onRing(h,k,h.t);if(r!=null)m.softDisc(r[0],.07,wet(h.t,k)>.5f?RED:GLASSC,.85f);
        }
    }
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        var mc=MinecraftClient.getInstance();
        for(var h:BOTTLES){
            var b=h.b;
            if(b.smashed()&&b.smash!=null&&h.t>=BREAK&&h.t<BREAK+.3f)m.softDisc(b.smash,.5*(1-(h.t-BREAK)/.3f),WHITE,.6f);
            for(int k=0;k<CrazyDiamondRules.SHARDS;k++){float g=glow(b,k,h.t);var r=onRing(h,k,h.t);if(r!=null&&g>.01f)m.softDisc(r[0],.2,YELLOW,.6f*g);}
            for(var f:b.flights)if(f!=null&&!f.ended())m.softDisc(flightAt(mc,f,f.age(delta)),.15,YELLOW,.7f);
        }
    }
    /** The light they cast: the smash's flash, the glowing shards and the stand's fist yellow, the shards in flight. */
    static void frame(FxFrame fr,Vec3d camera){
        var mc=MinecraftClient.getInstance();
        for(var h:BOTTLES){
            var b=h.b;float t=h.t;
            if(b.smashed()&&b.smash!=null&&t>=BREAK&&t<BREAK+.4f)fr.light(b.smash,0xd8f4ff,6,2f*Ease.smooth(t,BREAK-.01f,BREAK+.01f)*(float)Math.exp(-(t-BREAK)/.1f));
            for(int k=0;k<CrazyDiamondRules.SHARDS;k++){
                float g=glow(b,k,t);if(g<=.01f)continue;var r=onRing(h,k,t);if(r!=null)fr.light(r[0],0xffe04a,3.2,1.1f*g);
            }
            for(var f:b.flights){
                if(f==null)continue;float a=f.age(delta);
                if(!f.ended()||a<f.endedAt)fr.light(flightAt(mc,f,a),0xffe070,3.5,.9f);
                else if(a-f.endedAt<.3f&&f.endAt!=null)fr.light(f.endAt,f.did==CrazyDiamondBlood.HIT?0xffb0a0:0xd8f4ff,5,1.6f*(float)Math.exp(-(a-f.endedAt)/.08f));
            }
            if(h.body!=null){
                float lit=DiamondBlood.fistLight(h.user,delta);float[] f=lit>.01f?DiamondBlood.fist(h.user,delta):null;
                if(f!=null)fr.light(StandPunchFx.on(f,h.body),0xffe04a,3.4,1.2f*lit);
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
            if(held&&p==mc.getCameraEntity()&&mc.options.getPerspective().isFirstPerson())continue;
            var h=new BottleShown(e.getKey(),b,t,p,p.getLerpedPos(d),bodyYaw(p,d),null);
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
