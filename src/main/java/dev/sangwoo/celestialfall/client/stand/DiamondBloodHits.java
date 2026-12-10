package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondBlood;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/**
 * (2.175.0, user request: "그리고 타격감 이펙트도 살려줘") How Crazy Diamond's T knocks whom it strikes about, as it is drawn
 * landing on them: the blade of blood (DiamondBloodFx.blade) as it bites in, and each shard as it goes in. Each jolts them
 * back the way it came, tips them back, spins and rolls them away from it and dies away (a guard taking it: a little); their
 * limbs are flung and their head snapped back; an open hit flashes them white for an instant; the camera of its user and
 * of whom it struck shakes (a little for others near). Drawn on top of the rush's (DiamondRushHits adds these in), the same
 * way. Nothing on the server changes: its blows are only drawn harder.
 * <p>
 * Whom it lands on: the server's word once heard (struck or a guard), before it the one this client saw in its reach as
 * the blood left the hand (DiamondBloodFx.launch); a shard's, its flight's end as the server told it (HIT or BLOCKED).
 */
public final class DiamondBloodHits {
    private DiamondBloodHits(){}

    /** How long (seconds) the blade's jolt and a shard's take to die away, and how much a guard takes off them. */
    static final float BLADE_TAU=.085f,SHARD_TAU=.065f,GUARDED=.35f;
    /** How long after it lands a hit is still looked at (seconds: it has died away by then). */
    static final float KEEP=.7f;
    /** How white an open hit flashes whom it lands on (the blade, a shard), and how fast the flash goes. */
    static final float BLADE_FLASH=.8f,SHARD_FLASH=.6f,FLASH_TAU=.05f;
    /** How hard the blade's and a shard's hit shake the camera (degrees), how long they take to die away. */
    static final float BLADE_SHAKE=.85f,SHARD_SHAKE=.5f,SHAKE_TAU=.08f;
    /** How far (blocks) the shake reaches others, and how much of it reaches them at its nearest. */
    static final float SHAKE_REACH=20,SHAKE_NEAR=.5f;

    /** A hit drawn landing on someone: how long ago (seconds), whether the blade's (else a shard's), whether a guard took it, the way it came (degrees), its seed, whose. */
    record Hit(float since,boolean blade,boolean guarded,float yaw,int seed,java.util.UUID user){}

    /** When the blade lands on whom it is for (seconds into its splash: as drawn), NaN if it has not left the hand or met no one. */
    static float bladeLands(DiamondBlood.Splash s){
        if(s.from==null||!s.flew())return Float.NaN;
        return DiamondBlood.RELEASE+DiamondBloodFx.coreFlight(s);
    }
    /** Whom the blade lands on (entity id, -1 if no one): the server's word once heard, before it whom this client saw. */
    static int bladeOn(DiamondBlood.Splash s){
        if(s.landed())return s.did()==CrazyDiamondBlood.NOBODY?-1:s.target();
        return s.aimed;
    }
    /** The way a shard's flight came in at its end (degrees, the game's yaw): from its bend to where it ended. */
    static float shardYaw(DiamondBlood.Flight f,Vec3d end){
        double dx=end.x-f.bend[0],dz=end.z-f.bend[2];
        return (float)Math.toDegrees(Math.atan2(-dx,dz));
    }
    /** The hit on {@code e} drawn latest (null if none within KEEP): the blade's or a shard's. */
    static Hit latest(Entity e,float delta){
        if(e==null)return null;
        Hit best=null;int id=e.getId();
        for(var en:DiamondBlood.splashes().entrySet()){
            var s=en.getValue();float land=bladeLands(s);if(Float.isNaN(land)||bladeOn(s)!=id)continue;
            float since=s.age(delta)-land;if(since<-.02f||since>KEEP)continue;
            boolean guarded=s.landed()&&s.did()==CrazyDiamondBlood.GUARDED;
            if(best==null||since<best.since())best=new Hit(since,true,guarded,s.yaw(),s.seed(),en.getKey());
        }
        var mc=MinecraftClient.getInstance();
        for(var en:DiamondBlood.bottles().entrySet()){
            var b=en.getValue();
            for(var f:b.flights){
                if(f==null||!f.ended()||f.target!=id)continue;
                if(f.did()!=CrazyDiamondBlood.HIT&&f.did()!=CrazyDiamondBlood.BLOCKED)continue;
                float since=f.age(delta)-f.endedAt;if(since<-.02f||since>KEEP)continue;
                Vec3d end=f.endAt!=null?f.endAt:mc.world==null?null:DiamondBloodFx.flightAt(mc,f,f.endedAt);
                float yaw=end==null?b.yaw():shardYaw(f,end);
                if(best==null||since<best.since())best=new Hit(since,false,f.did()==CrazyDiamondBlood.BLOCKED,yaw,b.seed()+f.k*41,en.getKey());
            }
        }
        return best;
    }
    /** How hard a hit jolts now: in over a frame or two, dying away. */
    static float jolt(Hit h){
        if(h==null)return 0;
        float j=FxLib.kick(h.since(),0,h.blade()?BLADE_TAU:SHARD_TAU);
        return j*(h.guarded()?GUARDED:1);
    }
    /** How the hit knocks them now (null if it does not): back along its way, up, aside; tipped back, spun and rolled away from it. */
    static DiamondRushHits.Knock knock(Hit h){
        float j=jolt(h);if(j<=.001f)return null;
        int in=Ease.hash(h.seed()+3)<.5?-1:1;float x=(float)Ease.hash(h.seed()+5),y=(float)Ease.hash(h.seed()+7);
        // (the first real-game look: the blade's 0.11 back and 8 to 11 degrees read as a twitch; as hard as the rush's heavy fist now)
        if(h.blade())return new DiamondRushHits.Knock(.17*j,.035*j,-in*.03*j,(12+3*x)*j,in*(12+4*y)*j,-in*(6+3*x)*j,h.yaw());
        return new DiamondRushHits.Knock(.09*j,.016*j,-in*.016*j,(7+2*x)*j,in*(8+2*y)*j,-in*(4+2*x)*j,h.yaw());
    }
    /** How the T knocks {@code e} about now (null if it does not). */
    public static DiamondRushHits.Knock knock(Entity e,float delta){return knock(latest(e,delta));}
    /**
     * Whether the server has told this client that the T struck {@code e} while what it threw is still drawn on its way to
     * them: the game's red of being hurt and the damage number wait for it to be drawn landing (on its user's screen the
     * splash is drawn from the press, its clock a tick or so behind the server's: the first real-game look had the dummy
     * red and the number up while the blade was still a block and a half off).
     */
    public static boolean held(Entity e,float delta){
        if(e==null)return false;int id=e.getId();
        for(var s:DiamondBlood.splashes().values())if(bladeHeld(s,id,delta))return true;
        for(var b:DiamondBlood.bottles().values())for(var f:b.flights){
            if(f==null||!f.ended()||f.did()!=CrazyDiamondBlood.HIT||f.target!=id)continue;
            // (its end as drawn here: the server's, or as it was heard if that was later: DiamondBlood.endsAt)
            if(f.age(delta)<f.endedAt)return true;
        }
        return false;
    }
    /** The most the red of being hurt waits for what struck to be drawn landing (seconds): no more than a few ticks. */
    static final float HELD_MOST=.2f;
    /**
     * The splash's part of {@link #held}: whether the server has told this client that {@code s}'s blade struck entity
     * {@code id} while it is still drawn on its way to them. Its blood on them waits for it too (DiamondBlood.showing: the
     * real-game look from the side had the stain on the dummy as the blade was still a block off).
     */
    static boolean bladeHeld(DiamondBlood.Splash s,int id,float delta){
        if(s==null||!s.landed()||s.did()!=CrazyDiamondBlood.STRUCK||s.target()!=id)return false;
        float land=bladeLands(s);
        return !Float.isNaN(land)&&s.age(delta)<land&&land-s.landedAt<HELD_MOST;
    }
    /**
     * {@code e}'s limbs as the hit jolts them, on top of {@code p} (returned): arms flung out and each its own way, the
     * head snapped back and turned away from it, the body tipped back, the knees giving a little; a frame later than the
     * body (as the rush's).
     */
    public static MotionPose limbs(Entity e,MotionPose p,float delta){
        if(p==null)return p;
        var h=latest(e,delta);if(h==null)return p;
        float j=h.since()<-.008f?0:Ease.smooth(h.since(),-.008f,.03f)*(float)Math.exp(-Math.max(0,h.since()-.03f)/(h.blade()?BLADE_TAU:SHARD_TAU));
        j*=(h.guarded()?GUARDED:1)*(h.blade()?1:.7f);
        if(j<=.001f)return p;
        int in=Ease.hash(h.seed()+3)<.5?-1:1;float x=(float)Ease.hash(h.seed()+11);
        p.joint[MotionPose.RIGHT_ARM][0]+=(float)(Ease.hash(h.seed()+13)-.5)*40*j;p.joint[MotionPose.LEFT_ARM][0]+=(float)(Ease.hash(h.seed()+15)-.5)*40*j;
        p.joint[MotionPose.RIGHT_ARM][2]+=12*j;p.joint[MotionPose.LEFT_ARM][2]-=12*j;
        p.joint[MotionPose.RIGHT_LEG][0]+=(float)(Ease.hash(h.seed()+17)-.5)*14*j;p.joint[MotionPose.LEFT_LEG][0]+=(float)(Ease.hash(h.seed()+19)-.5)*14*j;
        p.joint[MotionPose.HEAD][0]-=(9+5*x)*j;p.joint[MotionPose.HEAD][1]+=in*(10+5*x)*j;p.joint[MotionPose.HEAD][2]-=in*(4+2*x)*j;
        p.joint[MotionPose.BODY][0]-=(4+2*x)*j;p.joint[MotionPose.BODY][1]+=in*5*j;
        p.knee[0]+=7*j;p.knee[1]+=6*j;
        return p;
    }
    /** How white {@code e} flashes now (0 to 1): an instant at an open hit (the game's white overlay, as the rush's heavy fists). */
    public static float flash(Entity e,float delta){
        var h=latest(e,delta);if(h==null||h.guarded())return 0;
        return Math.min(1,(h.blade()?BLADE_FLASH:SHARD_FLASH)*FxLib.kick(h.since(),0,FLASH_TAU));
    }
    /** A shake that comes in over a frame or two as a hit lands and dies away. */
    static float bump(float since,float tau){return since<-.02f?0:Ease.smooth(since,-.02f,.015f)*(float)Math.exp(-Math.max(0,since-.015f)/tau);}
    /**
     * How hard the T's hits shake this client's camera now (degrees, 0 if none): fully for its user and whom it struck, a
     * little for others near (gone by SHAKE_REACH); a guard taking it, half.
     */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.world==null||mc.player==null)return 0;
        float most=0;
        for(var en:DiamondBlood.splashes().entrySet()){
            var s=en.getValue();float land=bladeLands(s);int on=bladeOn(s);if(Float.isNaN(land)||on<0)continue;
            float since=s.age(delta)-land;if(since<-.02f||since>KEEP)continue;
            float reach=reach(mc,en.getKey(),on);if(reach<=0)continue;
            boolean guarded=s.landed()&&s.did()==CrazyDiamondBlood.GUARDED;
            most=Math.max(most,BLADE_SHAKE*(guarded?.5f:1)*bump(since,SHAKE_TAU)*reach);
        }
        for(var en:DiamondBlood.bottles().entrySet()){
            for(var f:en.getValue().flights){
                if(f==null||!f.ended()||f.did()!=CrazyDiamondBlood.HIT&&f.did()!=CrazyDiamondBlood.BLOCKED)continue;
                float since=f.age(delta)-f.endedAt;if(since<-.02f||since>KEEP)continue;
                float reach=reach(mc,en.getKey(),f.target);if(reach<=0)continue;
                most=Math.max(most,SHARD_SHAKE*(f.did()==CrazyDiamondBlood.BLOCKED?.5f:1)*bump(since,SHAKE_TAU)*reach);
            }
        }
        return most;
    }
    /** How much of a hit's shake reaches this client: all for its user and whom it struck, else a little by how near. */
    static float reach(MinecraftClient mc,java.util.UUID user,int target){
        if(mc.player.getUuid().equals(user)||mc.player.getId()==target)return 1;
        var u=mc.world.getPlayerByUuid(user);var t=mc.world.getEntityById(target);
        double near=Math.min(u==null?1e9:u.getPos().distanceTo(mc.player.getPos()),t==null?1e9:t.getPos().distanceTo(mc.player.getPos()));
        return SHAKE_NEAR*(float)Math.max(0,1-near/SHAKE_REACH);
    }
}
