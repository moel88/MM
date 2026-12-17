package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.combat.MotionPose;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * How Crazy Diamond's rush lands (2.170.1, user request: "러쉬 타격감이 없는듯"). In 2.170.0 its fists eased to a stop at
 * full stretch and went straight on into the next, the one struck stood still in the same flinch through the whole rush
 * (red all the while), the bursts of its fists and those of the server's blows played out of step with each other, and
 * nothing shook: a pink blur without a beat. Now every fist lands, on this client's clock, on whom it strikes:
 * <ul>
 * <li>Each fist snaps out, quicker and quicker, and stops dead as it lands (fastest at the blow), held there at full stretch
 * the rest of its time (its hit-stop) while its arm drives in a little further; every few fists one lands harder (a heavy
 * fist: out quicker, held longer).</li>
 * <li>Whom it lands on is jolted by it as it lands: knocked back and twisted away from the side it comes in on, the head
 * snapped by a fist to the face, doubled up by one to the belly, their arms and legs flung (players' and training dummies'
 * limbs), shuddering through it; a heavy fist twice as hard, and white for an instant. Any living thing is knocked about
 * so (drawn where it is, turned about its feet); the server holds it where it stands, and its blows deal only the damage.</li>
 * <li>The camera shakes a little with each fist that lands, a heavy one harder (its user's and whom it strikes; others a
 * little, near).</li>
 * </ul>
 * The fists answer to the barrage as drawn (DiamondRush, a fist every HALF seconds, a little quicker than the server's
 * blows, as Star Platinum's beatdown's are): whom they land on is whom the server says its blows strike (or, before the
 * first word of a blow comes, whoever is in its way), each from the moment this client knows of them, so nothing it has
 * drawn changes after it (no jolt jumps in late). Nothing new is heard and nothing covers the screen.
 * <p>
 * (2.199.0) Stone Free's rush lands the same way (StoneRush, user request: "러쉬부터 만들자"): its fists a tenth of a
 * second apart ({@link #half}), their heights its own stances' ({@link #height(StandRush.Rush,int)}); everything else here
 * is shared, so the two stands' rushes feel alike.
 */
public final class DiamondRushHits {
    private DiamondRushHits(){}

    // ───────────────────────────── the fists' time ─────────────────────────────

    /** Where in its time (of HALF) a fist lands: it snaps out and stops dead there, held at full stretch for the rest (its hit-stop); a heavy fist sooner, held longer. */
    static final float IMPACT=.74f,HEAVY_IMPACT=.7f;
    /**
     * How it snaps out: its share of the way out is (f/impact)^SNAP, quicker and quicker, fastest as it lands (no sharper:
     * its forearm then turns over 45 degrees in a frame at 60 fps, a jump; at 1.3 it is 42 at most, the old ease's 39).
     */
    static final float SNAP=1.3f;
    /** The first heavy fist, and how many fists apart the heavy ones are (FEW to FEW+SPREAD-1). */
    static final int FIRST_HEAVY=4,FEW=4,SPREAD=3;
    /** How much further an arm drives in as its fist lands (of its size), a heavy one's more; seconds it takes to come back. */
    static final float DRIVE=.03f,HEAVY_DRIVE=.055f,DRIVE_TAU=.05f;
    /** Whether the rush's fist {@code k} (from 0) lands hard: every FEW to FEW+SPREAD-1 fists from the FIRST_HEAVY-th (picked by its seed, the same everywhere). */
    public static boolean heavy(int k,int seed){
        if(k<FIRST_HEAVY)return false;
        int h=FIRST_HEAVY;
        for(int n=0;h<k;n++)h+=FEW+(int)Math.floor(Ease.hash(seed*31+n*977)*SPREAD);
        return h==k;
    }
    /** Where in its time fist {@code k} lands (of HALF). */
    static float impact(int k,int seed){return heavy(k,seed)?HEAVY_IMPACT:IMPACT;}
    /** How far out a fist {@code f} of the way through its time is (0 drawn back, 1 at full stretch): snapping out to its blow at {@code impact}, then held. */
    static float out(float f,float impact){
        if(f<=0)return 0;if(f>=impact)return 1;
        return (float)Math.pow(f/impact,SNAP);
    }
    /** When the rush's fist {@code k} lands (seconds on its clock): Crazy Diamond's. */
    public static float lands(int k,int seed){return lands(k,seed,DiamondRush.HALF);}
    /** (2.199.0) The same for a barrage that throws a fist every {@code half} seconds. */
    public static float lands(int k,int seed,float half){return (k+impact(k,seed))*half;}
    /** (2.199.0) Whether rush {@code r}'s fists land this way: Crazy Diamond's, and Stone Free's. */
    static boolean hits(StandRush.Rush r){return r.diamond()||r.stone();}
    /** (2.199.0) Seconds from one of rush {@code r}'s fists to the next (DiamondRush.HALF; Stone Free's StoneRush.HALF). */
    static float half(StandRush.Rush r){return r.stone()?StoneRush.HALF:DiamondRush.HALF;}
    /** (2.199.0) When rush {@code r}'s fist {@code k} lands (seconds on its clock). */
    static float lands(StandRush.Rush r,int k){return lands(k,r.seed(),half(r));}
    /** (2.199.0) How high rush {@code r}'s fist {@code k} lands: 0 the chest, 1 the face, 2 the belly. */
    static int height(StandRush.Rush r,int k){return r.stone()?StoneRush.height(k,r.seed()):height(DiamondRush.fist(k,r.seed()));}
    /** How many of the rush's fists have landed by {@code t} (none lands past its end: one cut off by it never does). */
    static int landed(StandRush.Rush r,float t){
        float until=Math.min(t,r.ends());if(until<0)return 0;
        int k=(int)Math.floor(until/half(r));
        return k+(lands(r,k)<=until?1:0);
    }
    /** Which side fist {@code k} comes in on: 1 the stand's right, -1 its left (the left first, then each in turn). */
    static int side(int k){return (k&1)==0?-1:1;}
    /** How high a fist lands: 0 the chest, 1 the face, 2 the belly (its stance's height). */
    static int height(int stance){
        int[] s=DiamondRush.LEFT;for(int i=0;i<s.length;i++)if(s[i]==stance)return i;
        s=DiamondRush.RIGHT;for(int i=0;i<s.length;i++)if(s[i]==stance)return i;
        return 0;
    }
    /**
     * How much further arm {@code arm} (0 left, 1 right) drives in {@code t} seconds into the barrage (of its size): its
     * fist's landing drives it in, coming back as the fist is held.
     */
    static float drive(int arm,float t,int seed,float end){return drive(arm,t,seed,end,DiamondRush.HALF);}
    /** (2.199.0) The same for a barrage that throws a fist every {@code half} seconds. */
    static float drive(int arm,float t,int seed,float end,float half){
        float d=0;
        int now=(int)Math.floor(t/half);
        for(int k=Math.max(0,now-2);k<=now;k++){
            if((k&1)!=arm)continue;
            float at=lands(k,seed,half);if(at>end)continue;
            // (it comes in as the fist stops, over two frames: not on top of the fist's own last rush out)
            if(t<at)continue;
            d+=(heavy(k,seed)?HEAVY_DRIVE:DRIVE)*Ease.smooth(t,at,at+.03f)*(float)Math.exp(-Math.max(0,t-at-.03f)/DRIVE_TAU);
        }
        return d;
    }

    // ───────────────────────────── whom it lands on ─────────────────────────────

    /** How long (seconds on the rush's clock) after the last word that it struck someone the fists still land on them. */
    static final float KEEP=.4f;
    /** The most fists a rush throws (its length, a fist every HALF seconds, with room). */
    static final int MOST=64;
    /**
     * One the rush lands on: since when (the rush's clock as this client came to know of them), when it last knew it
     * struck them (or, before the server's first word of a blow, that they stood in its way), whether a guard took it,
     * and for each fist as it landed whether it landed on them and on a guard (decided once, as it lands).
     */
    public static final class Victim {
        final int id;final float joined;float last;boolean guarded;
        int decided=-1;final boolean[] on=new boolean[MOST],guard=new boolean[MOST];
        Victim(int id,float joined){this.id=id;this.joined=joined;this.last=joined;}
        /** Whether fist {@code k} landed on them (once it has, as it was decided then). */
        boolean struck(int k){return k>=0&&k<=decided&&k<MOST&&on[k];}
    }
    /** The server says a blow of rush {@code r} struck these (on a guard or not): they are its, from now. */
    static void heard(StandRush.Rush r,int[] ids,boolean[] guarded){
        float now=r.age(0);
        for(int i=0;i<ids.length;i++){
            int id=ids[i];var v=r.victims.computeIfAbsent(id,x->new Victim(x,now));
            v.last=Math.max(v.last,now);v.guarded=guarded[i];
        }
    }
    /**
     * Whoever stands in rush {@code r}'s way now, until the server's first word of a blow comes (its user's own rush is
     * drawn here a little before its blows are heard): theirs too, from now.
     */
    static void inWay(MinecraftClient mc,PlayerEntity user,StandRush.Rush r){
        if(mc.world==null||user==null||!r.on()||r.blows>0)return;
        float now=r.age(0);long tick=mc.world.getTime();
        for(var e:StandRush.inWay(mc,user)){
            var v=r.victims.computeIfAbsent(e.getId(),x->new Victim(x,now));
            v.last=Math.max(v.last,now);v.guarded=StandPunchFx.guarding(e,tick);
        }
    }
    /** Decides, for every fist of rush {@code r} that has landed by {@code t}, whom it landed on (once each: what was drawn stays). */
    static void update(StandRush.Rush r,float t){
        int n=Math.min(MOST,landed(r,t));
        for(var v:r.victims.values()){
            for(int k=v.decided+1;k<n;k++){
                float at=lands(r,k);
                v.on[k]=at>=v.joined&&at<=v.last+KEEP;v.guard[k]=v.guarded;
            }
            if(n-1>v.decided)v.decided=n-1;
        }
    }
    /** A fist landed on someone: which fist, when, whether hard, and whom (their ids, and whether a guard took it). */
    public record Landing(int k,float at,boolean heavy,int[] ids,boolean[] guarded){
        boolean anyOpen(){for(boolean g:guarded)if(!g)return true;return false;}
    }
    /** The fists of rush {@code r} that landed on someone within {@code within} seconds before {@code t}, oldest first. */
    static List<Landing> landings(StandRush.Rush r,float t,float within){
        update(r,t);
        var out=new ArrayList<Landing>();
        int n=Math.min(MOST,landed(r,t));
        for(int k=Math.max(0,n-1-(int)Math.ceil(within/half(r))-1);k<n;k++){
            float at=lands(r,k);if(t-at>within||t<at)continue;
            int count=0;for(var v:r.victims.values())if(v.struck(k))count++;
            if(count==0)continue;
            int[] ids=new int[count];boolean[] guarded=new boolean[count];int i=0;
            for(var v:r.victims.values())if(v.struck(k)){ids[i]=v.id;guarded[i]=v.guard[k];i++;}
            out.add(new Landing(k,at,heavy(k,r.seed()),ids,guarded));
        }
        return out;
    }
    /** The Crazy Diamond (or, 2.199.0, Stone Free) rush (and its victim) knocking this one about now, or null (the newest if several). */
    static Object[] of(Entity e,float delta){
        if(e==null||!dev.sangwoo.celestialfall.client.MapClient.enabled())return null;
        Object[] best=null;float newest=Float.MAX_VALUE;boolean checked=false;
        for(var r:StandRush.rushes()){
            // (2.172.0) a rush whose blows heal knocks no one about
            // ((2.199.0) Stone Free's rush knocks them about as Crazy Diamond's does)
            if(!hits(r)||r.heals())continue;
            var v=r.victims.get(e.getId());if(v==null)continue;
            // (only a body in this client's world: one drawn on its own, as a stand is, may share a number with one there)
            if(!checked){var world=MinecraftClient.getInstance().world;if(world==null||e.getWorld()!=world||world.getEntityById(e.getId())!=e)return null;checked=true;}
            float t=r.age(delta);if(t>r.ends()+1.2f)continue;
            update(r,t);
            float since=t-v.last;if(since<newest){newest=since;best=new Object[]{r,v,t};}
        }
        return best;
    }

    // ───────────────────────────── how it knocks them about ─────────────────────────────

    /** The last of rush {@code r}'s fists landed by {@code t} that has been decided for {@code v} (-1 if none). */
    static int last(StandRush.Rush r,Victim v,float t){return Math.min(v.decided,landed(r,t)-1);}
    /** How long (seconds) a fist's jolt takes to die away, a heavy one's; how much harder a heavy fist and a guarded one are. */
    static final float TAU=.055f,HEAVY_TAU=.085f,HEAVY=1.9f,GUARDED=.35f;
    /** A jolt that comes in over a frame or two as a fist lands at {@code at} and dies away (time constant {@code tau}). */
    static float kick(float t,float at,float tau){return FxLib.kick(t,at,tau);}
    /** How hard fist {@code k} jolts this one now (0 if it did not land on them or it has died away). */
    static float jolt(StandRush.Rush r,Victim v,int k,float t){
        if(!v.struck(k))return 0;
        boolean hard=heavy(k,r.seed());
        return kick(t,lands(r,k),hard?HEAVY_TAU:TAU)*(hard?HEAVY:1)*(v.guard[k]?GUARDED:1);
    }
    /**
     * How the rush knocks this one about now (zero if it does not): how far back along its way (blocks), up, and aside
     * (to the stand's right), and how much they lean back, spin and roll (degrees, facing the stand), and the way it goes.
     */
    public record Knock(double back,double up,double aside,float lean,float spin,float roll,float yaw){
        static final Knock NONE=new Knock(0,0,0,0,0,0,0);
        boolean none(){return back==0&&up==0&&aside==0&&lean==0&&spin==0&&roll==0;}
    }
    /**
     * The knock of rush {@code r} on {@code v} at {@code t}: each of its last few fists that landed on them knocks them
     * back and twists them (to the chest back, to the face a little back, to the belly doubled up and lifted; away from
     * the side it comes in on), dying away; and while it lands on them they shudder.
     */
    static Knock knock(StandRush.Rush r,Victim v,float t,float yaw){
        double back=0,up=0,aside=0;float lean=0,spin=0,roll=0,recent=0;
        int last=last(r,v,t);
        for(int k=Math.max(0,last-6);k<=last;k++){
            float j=jolt(r,v,k,t);if(j<=0)continue;
            int s=r.seed()+k*7919,in=side(k),h=height(r,k);
            float x=(float)Ease.hash(s),y=(float)Ease.hash(s+1),z=(float)Ease.hash(s+2);
            back+=(h==0?.075:h==1?.05:.06)*j;
            lean+=(h==0?5+3*x:h==1?3+2*x:-(4+3*x))*j;
            spin+=in*(h==1?4:7)*(.75f+.5f*y)*j;
            roll-=in*(2.5f+3*z)*j;
            up+=(h==2?.03:h==1?.015:.004)*j;
            aside-=in*.02*j;
            recent=Math.max(recent,Ease.smooth(1-(t-lands(r,k))/.16f,0,1));
        }
        // shuddering through it (every fist's own jolt aside)
        lean+=recent*1.1f*(float)Math.sin(t*61);roll+=recent*.8f*(float)Math.sin(t*47+1);
        return new Knock(back,up,aside,lean,spin,roll,yaw);
    }
    /** How Crazy Diamond knocks this one about now (null if it does not): its rush, and (2.175.0) its T's blade or shard landing on them (DiamondBloodHits), the harder of the two. */
    public static Knock knock(Entity e,float delta){
        var blood=DiamondBloodHits.knock(e,delta);
        var found=of(e,delta);if(found==null)return blood;
        var r=(StandRush.Rush)found[0];var v=(Victim)found[1];float t=(float)found[2];
        var k=knock(r,v,t,r.yaw(delta));
        if(k.none())return blood;
        return blood!=null&&Math.abs(blood.lean())+Math.abs(blood.spin())>Math.abs(k.lean())+Math.abs(k.spin())?blood:k;
    }
    /** Where the rush knocks this one now, from where they are (null if it does not): back along its way, aside and up. */
    public static Vec3d offset(Entity e,float delta){
        var k=knock(e,delta);if(k==null)return null;
        Vec3d f=Vec3d.fromPolar(0,k.yaw()),right=new Vec3d(-f.z,0,f.x);
        return f.multiply(k.back()).add(right.multiply(k.aside())).add(0,k.up(),0);
    }
    /**
     * Turns this one's body as the rush knocks it (after the renderer's turn to where it faces, before it is drawn):
     * leaning back from it, spinning and rolling away from it about their feet, the way it goes (their own facing kept).
     */
    public static void turn(Entity e,float delta,float bodyYaw,MatrixStack m){
        var k=knock(e,delta);if(k==null)return;
        // to face the stand (its way turned round), knocked about there, and back to where they face
        float face=MathHelper.wrapDegrees(bodyYaw-(k.yaw()+180));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(face));
        // (after the renderer's turn, local +z is behind the body: a positive x turn tips the head back)
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(k.spin()));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(k.lean()));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(k.roll()));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-face));
    }
    /** Whether the Crazy Diamond rush has this one now (their flinch is its, not a new one at each of its blows). */
    public static boolean pummeled(Entity e){return of(e,0)!=null;}
    /** Seconds since the rush came to have this one (0 if it does not). */
    public static float since(Entity e,float delta){var f=of(e,delta);return f==null?0:Math.max(0,(float)f[2]-((Victim)f[1]).joined);}
    /**
     * This one's limbs (a player's, a training dummy's) as the rush's fists jolt them, on top of {@code p}: their arms
     * and legs flung each its own way and back, the head snapped (a fist to the face turns it away and back, to the
     * chest nods it, to the belly drops it and doubles the body up), the knees buckling a little. Returns {@code p}.
     */
    public static MotionPose limbs(Entity e,MotionPose p,float delta){
        // (2.175.0) its T's blade or shard landing on them too (DiamondBloodHits)
        p=DiamondBloodHits.limbs(e,p,delta);
        var found=of(e,delta);if(found==null||p==null)return p;
        return limbs((StandRush.Rush)found[0],(Victim)found[1],(float)found[2],p);
    }
    /** The limbs of {@code v}, in rush {@code r} at {@code t}, on top of {@code p} (returned). */
    static MotionPose limbs(StandRush.Rush r,Victim v,float t,MotionPose p){
        float jr=0,jl=0,lr=0,ll=0,armOut=0,pitch=0,yaw=0,roll=0,bodyPitch=0,bodyYaw=0,knee=0;
        int last=last(r,v,t);
        for(int k=Math.max(0,last-5);k<=last;k++){
            // (the limbs a frame later than the body: a head snapped round from one fist to the next in one frame jumps)
            if(!v.struck(k))continue;
            boolean hard=heavy(k,r.seed());float at=lands(r,k);
            float j=(t<at-.008f?0:Ease.smooth(t,at-.008f,at+.03f)*(float)Math.exp(-Math.max(0,t-at-.03f)/(hard?HEAVY_TAU:TAU)))*(hard?LIMBS_HEAVY:1)*(v.guard[k]?GUARDED:1);
            if(j<=0)continue;
            int s=r.seed()+k*131,in=side(k),h=height(r,k);
            float x=(float)Ease.hash(s+4);
            jr+=(float)(Ease.hash(s)-.5)*36*j;jl+=(float)(Ease.hash(s+1)-.5)*36*j;
            lr+=(float)(Ease.hash(s+2)-.5)*14*j;ll+=(float)(Ease.hash(s+3)-.5)*14*j;
            armOut+=7*j;knee+=6*j;
            // (a fist from the stand's right lands on their left: the face turns to their right, its top tips to their left)
            if(h==1){yaw+=in*(12+6*x)*j;pitch-=(6+4*x)*j;roll-=in*(4+3*x)*j;bodyPitch-=2*j;}
            else if(h==0){pitch+=(4+3*x)*j;yaw+=in*4*j;bodyPitch-=(3+2*x)*j;}
            else{pitch+=(8+5*x)*j;yaw+=in*3*j;bodyPitch+=(6+4*x)*j;}
            bodyYaw+=in*5*j;
        }
        p.joint[MotionPose.RIGHT_ARM][0]+=jr;p.joint[MotionPose.LEFT_ARM][0]+=jl;
        p.joint[MotionPose.RIGHT_ARM][2]+=armOut;p.joint[MotionPose.LEFT_ARM][2]-=armOut;
        p.joint[MotionPose.RIGHT_LEG][0]+=lr;p.joint[MotionPose.LEFT_LEG][0]+=ll;
        p.joint[MotionPose.HEAD][0]+=pitch;p.joint[MotionPose.HEAD][1]+=yaw;p.joint[MotionPose.HEAD][2]+=roll;
        p.joint[MotionPose.BODY][0]+=bodyPitch;p.joint[MotionPose.BODY][1]+=bodyYaw;
        p.knee[0]+=knee;p.knee[1]+=knee*.8f;
        return p;
    }
    /** How much harder a heavy fist flings their limbs (less than it knocks the body: the head would turn too far in a frame). */
    static final float LIMBS_HEAVY=1.5f;
    /** How white this one flashes now (0 to 1): an instant at each heavy fist that lands on them open (the game's white overlay). */
    public static float flash(Entity e,float delta){
        // (2.175.0) its T's open hits flash them too (DiamondBloodHits)
        float blood=DiamondBloodHits.flash(e,delta);
        var found=of(e,delta);if(found==null)return blood;
        return Math.max(blood,flash((StandRush.Rush)found[0],(Victim)found[1],(float)found[2]));
    }
    /** How white {@code v} flashes in rush {@code r} at {@code t}. */
    static float flash(StandRush.Rush r,Victim v,float t){
        float w=0;int last=last(r,v,t);
        for(int k=Math.max(0,last-4);k<=last;k++)
            if(v.struck(k)&&!v.guard[k]&&heavy(k,r.seed()))w+=FLASH*FxLib.kick(t,lands(r,k),.05f);
        return Math.min(1,w);
    }
    /** How white a heavy fist flashes whom it lands on, at most. */
    static final float FLASH=.8f;
    /**
     * How white the flash must be for it to be drawn instead of the red of being hurt (the game's overlay is one or the
     * other: its red row has no white in it): while it is whiter than this, for about 0.07 s after a heavy fist; then the
     * red again. (With any flash at all, as first, the long tail of it kept the red off for 0.18 s after each heavy fist:
     * its body plain, neither white nor red.)
     */
    public static final float FLASH_SHOWS=.2f;

    // ───────────────────────────── the camera ─────────────────────────────

    /** How hard each fist that lands on someone shakes the camera (degrees), a heavy one's; how long it takes to die away. */
    static final float SHAKE=.2f,HEAVY_SHAKE=.6f,SHAKE_TAU=.045f,HEAVY_SHAKE_TAU=.075f;
    /** How far (blocks) the shake of a rush one is not in carries, and how much of it reaches them at its nearest. */
    static final float SHAKE_REACH=20,SHAKE_NEAR=.5f;
    /** A shake that comes in over a frame or two as a fist lands at {@code at} and dies away (as X Chara's knife's). */
    static float bump(float t,float at,float tau){return t<at-.02f?0:Ease.smooth(t,at-.02f,at+.015f)*(float)Math.exp(-Math.max(0,t-at-.015f)/tau);}
    /**
     * How hard the Crazy Diamond rushes shake this client's camera now (degrees, 0 if none): each fist that lands on
     * someone, a heavy one harder; fully for its user and whom it strikes, a little for others near.
     */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.world==null||mc.player==null)return 0;
        // (2.175.0) its T's hits shake it too (DiamondBloodHits)
        float most=DiamondBloodHits.shake(delta);
        for(var e:StandRush.allEntries()){
            var r=e.getValue();if(!hits(r)||r.heals()||r.victims.isEmpty())continue;
            float t=r.age(delta);if(t>r.ends()+.6f)continue;
            var land=landings(r,t,.4f);if(land.isEmpty())continue;
            float reach;
            boolean mine=e.getKey().equals(mc.player.getUuid()),struck=r.victims.containsKey(mc.player.getId());
            if(mine||struck)reach=1;
            else{
                var user=mc.world.getPlayerByUuid(e.getKey());double near=user==null?1e9:user.getPos().distanceTo(mc.player.getPos());
                for(var v:r.victims.values()){var b=mc.world.getEntityById(v.id);if(b!=null)near=Math.min(near,b.getPos().distanceTo(mc.player.getPos()));}
                reach=SHAKE_NEAR*(float)Math.max(0,1-near/SHAKE_REACH);
            }
            if(reach<=0)continue;
            for(var l:land){
                // a guard taking it shakes less
                float k=(l.heavy()?HEAVY_SHAKE:SHAKE)*(l.anyOpen()?1:.5f)*bump(t,l.at(),l.heavy()?HEAVY_SHAKE_TAU:SHAKE_TAU);
                most=Math.max(most,k*reach);
            }
        }
        return most;
    }
}
