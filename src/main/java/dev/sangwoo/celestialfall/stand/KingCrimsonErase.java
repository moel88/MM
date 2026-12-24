package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.boss.BossPlayer;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.engine.Attacks;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.map.MapGate;
import dev.sangwoo.celestialfall.training.TrainingDummyEntity;
import dev.sangwoo.celestialfall.xchara.SlamGround;
import dev.sangwoo.celestialfall.xchara.XCharaPull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;

/**
 * King Crimson's R held, the time erased (2.235.0, user request: "R홀드는 시간이 날아가고 적의 뒤로 순식간에 이동해서 적의 배에
 * 손을 넣고 뚫은 상태에서 3초동안 넣고 빼버려 이것도 출혈데미지가 있어 시간이 날아갈때는 적이 자기도 모르게 자동으로 스킬 하나를
 * 쓰거나 2~5칸 랜덤한 방향으로 움직이거나(움직인거지만 시간이 날아가서 적 입장에서는 그냥 순간이동 한 거 처럼 보임) 가드를 올릴 수
 * 있어"; KingCrimsonRules has all of it and the numbers). R's key and its cooldown are {@link KingCrimsonPunch}'s, which asks
 * for it here ({@link #request}):
 * <ol>
 * <li>Held long enough, the time is erased for the one its user looks at ({@link KingCrimsonRules#looks}, in sight, where
 * its presser saw them; no one there, nothing begins). From then until time jumps ({@link KingCrimsonRules#jump}) nothing
 * reaches its user (they are outside of it: CombatManager.evading), who may walk but do nothing else.</li>
 * <li>Time jumps: what the one it was erased for did in it is done, all at once and without their knowing ({@link #act}):
 * one of the skills they had ready is used, or they have gone 2 to 5 blocks some way, or their guard is up, each as likely
 * as the others among what they can. And its user stands behind them, King Crimson between the two.</li>
 * <li>STAB_AFTER ticks on its arm goes through their belly from behind: whatever they did is cut off by it, a guard (it
 * faces the other way) does not stop it, and they hang on its arm off their feet, unable to do anything, HELD_TICKS, its
 * user rooted behind them. One no harm reaches then (their evasive, Stone Free's strip) it goes through as through air.</li>
 * <li>It is torn out of them: harm again, and from there they bleed ({@link KingCrimsonWound#tear}).</li>
 * </ol>
 * A blow landing on its user while it holds them has its arm slip out early: they bleed from it, the last harm is not done.
 * The cooldown runs from its end (2.44.0's rule), however it ended. Everyone near hears of each step with all there is to
 * know of it (king_crimson_erase_event_v2), so that one who hears of it late draws the same.
 * <p>
 * (2.240.0, user request: "그리고 미래예지 상태에서 아무 적 뒤로 이동하여 등을 평타로 치면 매우 큰 데미지와 팔을 몸에 3초동안 넣어 구멍이 뚫리고
 * 무릎읗 꿇게 하게 등을 쳐서 구멍을 뚫는순간 미래예지는 끝나게", and right after: "아무적이 아니고 미래예지를 맞은 적에게만") The blow into the brand on
 * the back of one its user's Epitaph has caught ({@link #strike}) goes the same way from its second step on, with no time
 * erased: their basic attack from behind them has King Crimson fly at that back ({@code back}). They are held where they
 * stand from then on, and it runs them through where the brand lies (BACK_DAMAGE; {@link KingCrimsonEpitaph#pierced}: the
 * Epitaph is over that moment), bears down on them until they are on their knees, and tears its arm out (BACK_RIP); they
 * fall forward. Its user steps to the nearest place there is room at behind them, beside it. R's cooldown has no part in it.
 */
public final class KingCrimsonErase {
    public static final Identifier EVENT=CelestialFall.id("king_crimson_erase_event_v2");
    /** The event's kinds: the time begins to be erased; it has jumped; its arm is through them; it is out of them; it is over; told again. */
    public static final int ERASING=0,JUMPED=1,STABBED=2,TORN=3,OVER=4,TOLD=5;
    /**
     * How it went: as it should; its arm slipped out early or never got through because its user was struck; because the
     * stand went in or its user left; because whom it was for was gone; because no harm reached them.
     */
    public static final int DONE=0,HIT=1,AWAY=2,GONE=3,MISSED=4;
    public static final long NEVER=Long.MIN_VALUE/4;
    /** Whom it holds is let go of if they are this far from where it has them (a teleport took them: blocks). */
    private static final double OFF=3;
    /** How far off its user the one it is for may have got by the time time jumps (blocks). */
    private static final double FAR=24;
    /** Its user's places behind whom it is for: how far behind them and how far to their left (blocks), the first there is room at. */
    private static final double[][] PLACES={{BEHIND,BESIDE},{BEHIND,-BESIDE},{1.6,.85},{1.6,-.85},{2.4,.6},{2.4,-.6},{1.25,1},{1.25,-1}};
    /** (2.242.0) How near the trunk of a tree of Gold Experience's just burst up none of those places is, if there is another (blocks). */
    static final double TREE_CLEAR=3;
    /** With no room behind them, they are turned by the least of these that gives some (degrees). */
    static final float[] TURNS={0,35,-35,70,-70,105,-105,140,-140,180};
    private static final Random RANDOM=new Random();

    private static final class Cast {
        final ServerWorld world;ServerPlayerEntity user;
        /** (2.240.0) The blow into the brand on their back: no time is erased for it, it begins at its second step. */
        boolean back;
        /** 0: none. 1: the time being erased. 2: it has jumped, its arm not yet through them. 3: through them. 4: out of them, its user not yet free. */
        int phase;
        /** When it began, when it is to jump, when it did, when its arm went through them and came out, when it is over (NEVER: not yet). */
        long start=NEVER,jumps=NEVER,jumped=NEVER,stabbed=NEVER,torn=NEVER,over=NEVER;
        LivingEntity target;
        /** What they did in the time erased; a skill of theirs it used, and its key's code (it is let go of as its arm goes through them). */
        int act=NOTHING;Attacks.Skill skill;int code;
        /** Where they are from the jump on, the way they face, whether their own client keeps them there. */
        Vec3d spot=Vec3d.ZERO;float yaw;boolean own;
        /** Where its user stood and faced as time jumped, where they stand from then on, and the way they look from there. */
        Vec3d from=Vec3d.ZERO,to=Vec3d.ZERO;float fromYaw,lookYaw,lookPitch;
        Cast(ServerPlayerEntity p){world=p.getServerWorld();user=p;}
    }
    private static final Map<UUID,Cast> CASTS=new HashMap<>();
    private KingCrimsonErase(){}

    public static void initialize(){
        ServerTickEvents.END_SERVER_TICK.register(KingCrimsonErase::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{
            var s=CASTS.remove(handler.player.getUuid());
            if(s!=null&&s.phase!=0)lose(s,s.world.getTime());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server->CASTS.clear());
    }
    private static Cast on(LivingEntity e){
        if(CASTS.isEmpty()||e==null)return null;
        var s=CASTS.get(e.getUuid());return s==null||s.phase==0||s.world!=e.getWorld()?null:s;
    }
    /** Whether this player's R held is on now, from the time beginning to be erased until its user is free again ((2.242.0) or their T: KingCrimsonCounter; (2.245.0) or their G, from its press: KingCrimsonFate): they can do nothing else (CombatManager). */
    public static boolean erasing(LivingEntity e){return on(e)!=null||KingCrimsonCounter.on(e)||KingCrimsonFate.on(e);}
    /** Whether this one is outside of the time they erase now ((2.242.0) R's or T's, (2.245.0) or G's, the blow it caught): nothing reaches them (CombatManager.evading). */
    public static boolean outside(LivingEntity e){var s=on(e);return s!=null&&s.phase==1||KingCrimsonCounter.outside(e)||KingCrimsonFate.outside(e);}
    /** Whether it roots its user where they stand now (from the jump until its arm is out). */
    public static boolean rooted(LivingEntity e){var s=on(e);return s!=null&&(s.phase==2||s.phase==3);}
    /** Whether King Crimson has {@code e} now: time jumped for them, its arm about to go through them, or in them (no evasive gets them off it: a grab); (2.242.0) or its hand is about to come down on them (T: KingCrimsonCounter). */
    public static boolean held(LivingEntity e){
        if(e==null||e.getWorld().isClient)return false;
        for(var s:CASTS.values())if((s.phase==2||s.phase==3)&&s.target==e)return true;
        return KingCrimsonCounter.held(e);
    }

    /** Whether it may take {@code e} at all (not a merchant, a tree, a fly, one in vanilla mode; the PvP rule). */
    static boolean takes(ServerPlayerEntity p,LivingEntity e){
        if(e==p||!e.isAlive()||e.isSpectator()||!e.canHit())return false;
        if(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity||e instanceof GoldTreeEntity||e instanceof GoldFlyEntity)return false;
        return !(e instanceof PlayerEntity q)||!dev.sangwoo.celestialfall.map.VanillaMode.on(q)&&p.shouldDamagePlayer(q);
    }
    /** Whether something else has {@code e} where it is (a cutscene, another's grab, stopped time): the time is not erased for them. */
    static boolean caught(LivingEntity e){return gripped(e)||e instanceof PlayerEntity q&&CombatManager.cinematic(q);}
    /** (2.242.0) Whether another's grab has {@code e}: X Chara's, Crazy Diamond's, a lasso, King Crimson's own. */
    static boolean gripped(LivingEntity e){return XCharaPull.caught(e)||CrazyDiamondPunch.held(e)||StoneFreeLasso.caught(e)||held(e);}
    /** Whom {@code p} looks at: nearest their line, a nearer one before one behind it, in sight; where they stood at {@code then} (GoldRewind). Null: no one. */
    private static LivingEntity looked(ServerPlayerEntity p,long then,long now){
        Vec3d eye=p.getEyePos(),l=p.getRotationVec(1);LivingEntity best=null;double least=Double.MAX_VALUE;
        for(var e:p.getServerWorld().getEntitiesByClass(LivingEntity.class,new Box(eye,eye).expand(ERASE_REACH+2+GoldRewind.grow(then,now)),e->takes(p,e))){
            Vec3d at=GoldRewind.feet(e,then,now);
            double off=chooses(looks(eye.x,eye.y,eye.z,l.x,l.y,l.z,at.x,at.y,at.y+e.getHeight(),at.z,e.getWidth()*.5),Math.hypot(at.x-eye.x,at.z-eye.z));
            if(Double.isNaN(off)||off>=least||!p.canSee(e)||caught(e))continue;
            least=off;best=e;
        }
        return best;
    }
    /** R held long enough: the time is erased from now for whom its user looks at, if it may be (pressed at {@code pressed} on its presser's clock; negative: none). Returns whether it is. */
    static boolean request(ServerPlayerEntity p,long pressed){
        long now=p.getWorld().getTime();
        if(!KingCrimsonPunch.may(p,now)||StarPlatinumTimeStop.holds(p)||XCharaPull.caught(p))return false;
        var e=looked(p,GoldRewind.then(now,dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed)),now);
        if(e==null)return false;
        CombatManager.stopPunch(p);
        var s=new Cast(p);CASTS.put(p.getUuid(),s);
        s.phase=1;s.start=now;s.jumps=KingCrimsonRules.jump(now,pressed);s.target=e;s.from=p.getPos();s.fromYaw=MathHelper.wrapDegrees(p.getYaw());
        p.clearActiveItem();if(p.currentScreenHandler!=p.playerScreenHandler)p.closeHandledScreen();
        rest(s,s.jumps+STAB_AFTER+HELD_TICKS+RECOVERY);
        send(s,ERASING,DONE,now);
        return true;
    }
    /** The way {@code e}'s body faces (as {@link #jump} has it). */
    static float faces(LivingEntity e){return MathHelper.wrapDegrees(e instanceof PlayerEntity||e instanceof TrainingDummyEntity?e.getYaw():e.getBodyYaw());}
    /**
     * (2.240.0) A basic attack of {@code p}'s into the back of the one with the entity id {@code id}, whom their Epitaph, on
     * now, has caught ({@link KingCrimsonRules#strikesBack}; where they stood as its presser, whose clock was at {@code
     * pressed}, saw them): King Crimson goes at that back from this moment. Its clock runs from the press, as far as there is
     * still time to tell everyone of it. Returns whether it does.
     */
    static boolean strike(ServerPlayerEntity p,long pressed,int id){
        long now=p.getWorld().getTime();
        if(!(p.getServerWorld().getEntityById(id) instanceof LivingEntity e)||!KingCrimsonEpitaph.has(p,e))return false;
        if(!KingCrimsonPunch.free(p,now)||StarPlatinumTimeStop.holds(p)||XCharaPull.caught(p)||!takes(p,e)||caught(e)||e.hasVehicle()||StarPlatinumTimeStop.stopped(e))return false;
        long delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        Vec3d d=GoldRewind.feet(e,GoldRewind.then(now,delta),now).subtract(p.getPos());
        if(!strikesBack(d.x,d.y,d.z,e.getWidth()*.5,faces(e),p.getYaw(),1)||!p.canSee(e))return false;
        CombatManager.stopPunch(p);
        var s=new Cast(p);CASTS.put(p.getUuid(),s);
        s.back=true;s.target=e;s.act=NOTHING;s.own=e instanceof ServerPlayerEntity&&!(e instanceof BossPlayer);
        s.start=s.jumps=s.jumped=KingCrimsonRules.stabs(now,pressed)-STAB_AFTER;
        s.from=s.to=p.getPos();s.fromYaw=MathHelper.wrapDegrees(p.getYaw());s.yaw=faces(e);
        s.spot=KingCrimsonClone.away(e)?e.getPos():ground(s.world,e,e.getPos());
        beside(s);
        s.phase=2;
        p.clearActiveItem();if(p.currentScreenHandler!=p.playerScreenHandler)p.closeHandledScreen();
        p.setSprinting(false);p.setVelocity(Vec3d.ZERO);p.velocityModified=true;
        if(!s.own){e.setVelocity(Vec3d.ZERO);e.velocityModified=true;}e.fallDistance=0;
        send(s,JUMPED,DONE,now);
        return true;
    }
    /** Its user's place for the blow into a back: the nearest of the places behind them there is room at (where they stand, with none), and the way they look from it. */
    private static void beside(Cast s){
        Vec3d f=Vec3d.fromPolar(0,s.yaw);double least=Double.MAX_VALUE;
        for(double[] o:PLACES){
            var at=at(s.world,s.user,s.target.getHeight(),s.spot,f,o);if(at==null)continue;
            double far=at.squaredDistanceTo(s.from);if(far>=least)continue;
            least=far;s.to=at;
        }
        turnsTo(s);
    }
    /** A blow landed on this player (HitStun.attackerDamaged; a stagger or an incapacitation: CombatManager): its arm slips out of whom it holds, or it is over before it was through them. */
    public static void struck(ServerPlayerEntity p){
        var s=on(p);if(s==null||s.phase==1||s.phase==4)return;
        stop(s,HIT,s.world.getTime());
    }

    private static void tick(MinecraftServer server){
        if(CASTS.isEmpty())return;
        for(var s:new ArrayList<>(CASTS.values())){
            if(s.phase==0)continue;
            var p=s.user;long now=s.world.getTime();
            if(p.isRemoved()||p.getServerWorld()!=s.world){lose(s,now);continue;}
            boolean may=KingCrimsonPunch.punches(p);
            if(!may||HitStun.stunned(p)||CombatManager.incapacitated(p)||CombatManager.staggered(p)||StarPlatinumTimeStop.holds(p)||StarPlatinumBeatdown.involved(p)||CombatManager.cinematic(p)
                ||p.hasVehicle()||XCharaPull.caught(p)||StarPlatinumRush.rushing(p)||dev.sangwoo.celestialfall.AtomicManager.immobilized(p)){
                stop(s,may?HIT:AWAY,now);continue;
            }
            if(s.phase==1){
                if(now>=s.jumps)jump(s,now);
                continue;
            }
            if(s.phase==4){
                if(now>=s.over)end(s,DONE,now);
                continue;
            }
            KagenoManager.freeze(p);
            if(gone(s)){stop(s,GONE,now);continue;}
            keep(s,now);
            if(s.phase==2){
                if(now>=s.jumped+STAB_AFTER)stab(s,now);
            }else{
                if(now>=s.stabbed+HELD_TICKS)tear(s,now);
                // (told again each second: whoever came near since sees them as they are)
                else if((now-s.stabbed)%20==0)send(s,TOLD,DONE,now);
            }
        }
    }
    /** Whether whom it is for is there no more, or something else took them. */
    private static boolean gone(Cast s){
        var e=s.target;
        return e==null||!e.isAlive()||e.isRemoved()||e.getWorld()!=s.world||e.isSpectator()||!MapGate.enabled(s.world)||StarPlatinumTimeStop.stopped(e)
            ||e instanceof PlayerEntity q&&(dev.sangwoo.celestialfall.map.VanillaMode.on(q)||CombatManager.cinematic(q))
            ||s.phase>=2&&(e.hasVehicle()||e.getPos().distanceTo(s.spot)>OFF);
    }

    // ───────────────────────────── time jumps ─────────────────────────────

    /** What the one it was erased for does in the time that is gone is done, and its user stands behind them. */
    private static void jump(Cast s,long now){
        var p=s.user;var e=s.target;
        if(gone(s)||caught(e)||e.squaredDistanceTo(p)>FAR*FAR){end(s,GONE,now);return;}
        s.from=p.getPos();s.fromYaw=MathHelper.wrapDegrees(p.getYaw());
        if(e.hasVehicle())e.stopRiding();
        s.own=e instanceof ServerPlayerEntity&&!(e instanceof BossPlayer);
        s.yaw=faces(e);
        Vec3d stood=e.getPos();float faced=s.yaw;
        s.spot=ground(s.world,e,stood);
        // (2.236.0) but King Crimson's own clone of its user: it does nothing and is moved nowhere, and its arm strikes it (KingCrimsonClone.takes)
        boolean clone=KingCrimsonClone.away(e);
        if(clone)s.spot=stood;else act(s,now);
        place(s);
        s.phase=2;s.jumped=now;
        boolean turned=Math.abs(MathHelper.wrapDegrees(s.yaw-faced))>.01f;
        if(!clone){
            if(turned||s.spot.squaredDistanceTo(stood)>1e-6)put(e,s.spot,s.yaw,turned);
            e.setVelocity(Vec3d.ZERO);e.velocityModified=true;e.fallDistance=0;
        }
        if(e instanceof MobEntity mob)mob.getNavigation().stop();
        if(!s.to.equals(s.from)){
            p.networkHandler.requestTeleport(s.to.x,s.to.y,s.to.z,s.lookYaw,s.lookPitch);p.setHeadYaw(s.lookYaw);p.setBodyYaw(s.lookYaw);
        }
        p.setSprinting(false);p.setVelocity(Vec3d.ZERO);p.velocityModified=true;p.fallDistance=0;
        send(s,JUMPED,DONE,now);
    }
    /** {@code e} is there at once: a player looking as they look (unless they were {@code turned}: then the way they are). */
    static void put(LivingEntity e,Vec3d at,float yaw,boolean turned){
        if(e instanceof ServerPlayerEntity v&&!(e instanceof BossPlayer)){
            if(turned){v.networkHandler.requestTeleport(at.x,at.y,at.z,yaw,v.getPitch());v.setHeadYaw(yaw);v.setBodyYaw(yaw);}
            else v.networkHandler.requestTeleport(at.x,at.y,at.z,v.getYaw(),v.getPitch(),EnumSet.of(PositionFlag.X_ROT,PositionFlag.Y_ROT));
            return;
        }
        e.refreshPositionAndAngles(at.x,at.y,at.z,yaw,e.getPitch());e.setHeadYaw(yaw);e.setBodyYaw(yaw);
    }
    /** The ground under {@code at} for {@code e} (a few blocks down at most, a step up), or {@code at} itself if there is none. */
    static Vec3d ground(ServerWorld world,LivingEntity e,Vec3d at){return ground(world,e,at,4);}
    /** The same, {@code far} blocks down at most. */
    static Vec3d ground(ServerWorld world,LivingEntity e,Vec3d at,double far){
        double y=SlamGround.floor(world,e,at.x,at.z,at.y+.6,at.y-far);
        return Double.isNaN(y)?at:new Vec3d(at.x,y,at.z);
    }
    /** One of what they can do, each as likely as the others: a skill of theirs, a way gone, a guard put up. */
    private static void act(Cast s,long now){
        var e=s.target;s.act=NOTHING;s.skill=null;
        List<Integer> may=new ArrayList<>(List.of(SKILL,MOVED,GUARDS));Collections.shuffle(may,RANDOM);
        for(int what:may)if(switch(what){case SKILL->uses(s,e,now);case MOVED->wanders(s,e);default->guards(e,now);}){s.act=what;return;}
    }
    /** One of their stand's or character's own skills that is ready (E, R or T, or with none of those Y; no ultimate) is used, as if they had pressed its key. */
    private static boolean uses(Cast s,LivingEntity e,long now){
        if(!(e instanceof ServerPlayerEntity v)||e instanceof BossPlayer||CombatManager.actionLocked(v))return false;
        // (2.236.0: not King Crimson's own Y, which would have them out of the time erased for them; 2.242.0: nor its T, which
        // would catch the very arm that comes for them)
        boolean crimson=StandManager.kingCrimson(v);
        List<Integer> keys=new ArrayList<>(crimson?List.of(SkillKeys.E,SkillKeys.R):List.of(SkillKeys.E,SkillKeys.R,SkillKeys.T));Collections.shuffle(keys,RANDOM);
        if(!crimson)keys.add(SkillKeys.Y);
        for(int code:keys){
            var skill=Attacks.skill(v,code);
            if(skill==null)continue;
            try{
                if(!skill.press(v,code,SkillKeys.TAP,now,-1,null))continue;
            }catch(RuntimeException ex){CelestialFall.LOGGER.warn("A skill could not be used in the time King Crimson erased",ex);continue;}
            s.skill=skill;s.code=code;return true;
        }
        return false;
    }
    /** They have gone MOVE_LEAST to MOVE_MOST blocks some way, over the ground as one walks, where there is room behind them. */
    private static boolean wanders(Cast s,LivingEntity e){
        if(e instanceof TrainingDummyEntity d&&d.kind()==dev.sangwoo.celestialfall.training.DummyKind.ATTACK)return false;
        double from=RANDOM.nextDouble()*Math.PI*2,far=MOVE_LEAST+RANDOM.nextDouble()*(MOVE_MOST-MOVE_LEAST);
        Vec3d start=s.spot,second=null;
        for(int i=0;i<16;i++){
            // (all the ways round, far apart one after another)
            double a=from+Math.PI*2*(i*7%16)/16;
            Vec3d at=walks(s,e,start,Math.cos(a),Math.sin(a),far);
            if(at==null)continue;
            if(behind(s.world,s.user,e.getHeight(),at,s.yaw,0)!=null){s.spot=at;return true;}
            if(second==null)second=at;
        }
        if(second==null)return false;
        s.spot=second;return true;
    }
    /** Where {@code e} gets to going {@code far} blocks along {@code dx, dz} over the ground (a block up or a few down at a step, no wall gone through), or null (not MOVE_LEAST). */
    private static Vec3d walks(Cast s,LivingEntity e,Vec3d from,double dx,double dz,double far){
        final double step=.25;double y=from.y,gone=0;
        while(gone<far-1e-6){
            double next=Math.min(far,gone+step),x=from.x+dx*next,z=from.z+dz*next;
            double floor=SlamGround.floor(s.world,e,x,z,y+1.05,y-3);
            if(Double.isNaN(floor))break;
            // (up a step only where there is room over where they stand to go up it)
            if(floor>y+.6&&!s.world.isSpaceEmpty(e,e.getDimensions(EntityPose.STANDING).getBoxAt(from.x+dx*gone,floor+.001,from.z+dz*gone).contract(1e-3)))break;
            y=floor;gone=next;
        }
        return gone<MOVE_LEAST?null:new Vec3d(from.x+dx*gone,y,from.z+dz*gone);
    }
    /** Their guard is up. */
    private static boolean guards(LivingEntity e,long now){
        if(e instanceof ServerPlayerEntity v)return CombatManager.guardInput(v,true,false);
        return e instanceof TrainingDummyEntity d&&d.raiseGuard(now+STAB_AFTER+2);
    }
    /** Its user's place behind them, and the way they face for there to be one (turned as little as it takes), and the way its user looks from it: at them. */
    private static void place(Cast s){
        var at=place(s.user,s.target,s.spot,s.yaw,s.from);
        s.to=at.to;s.yaw=at.yaw;s.lookYaw=at.lookYaw;s.lookPitch=at.lookPitch;
    }
    /** Where the user of either (R held, (2.242.0) T) stands behind whom it is for: their place, the way those face then, and the way its user looks from it. */
    record Place(Vec3d to,float yaw,float lookYaw,float lookPitch){}
    /** That place for {@code p} behind {@code e} standing at {@code spot} the way {@code yaw}; {@code from}, where they are, if there is room for none. */
    static Place place(ServerPlayerEntity p,LivingEntity e,Vec3d spot,float yaw,Vec3d from){
        for(float turn:TURNS){
            var at=behind(p.getServerWorld(),p,e.getHeight(),spot,yaw+turn,0);
            if(at!=null)return placed(p,e,spot,MathHelper.wrapDegrees(yaw+turn),at);
        }
        return placed(p,e,spot,yaw,from);
    }
    /**
     * (2.242.0) The same behind one whose own tree has just burst up by them (Gold Experience's H): clear of its trunk, which
     * is no block and would stand before their eyes, if there is any such place.
     */
    static Place clearOfTree(ServerPlayerEntity p,LivingEntity e,Vec3d spot,float yaw,Vec3d from){
        for(float turn:TURNS){
            var at=behind(p.getServerWorld(),p,e.getHeight(),spot,yaw+turn,TREE_CLEAR);
            if(at!=null)return placed(p,e,spot,MathHelper.wrapDegrees(yaw+turn),at);
        }
        return place(p,e,spot,yaw,from);
    }
    private static Place placed(ServerPlayerEntity p,LivingEntity e,Vec3d spot,float yaw,Vec3d to){
        float[] looks=gaze(p,e,spot,yaw,to);
        return new Place(to,yaw,looks[0],looks[1]);
    }
    /** The way its user looks from their place: at whom it is for. */
    private static void turnsTo(Cast s){float[] looks=gaze(s.user,s.target,s.spot,s.yaw,s.to);s.lookYaw=looks[0];s.lookPitch=looks[1];}
    /** The way {@code p} looks from {@code to} at {@code e} standing at {@code spot} (right on top of them: the way {@code yaw}): {yaw, pitch}. */
    static float[] gaze(ServerPlayerEntity p,LivingEntity e,Vec3d spot,float yaw,Vec3d to){
        double dx=spot.x-to.x,dz=spot.z-to.z,flat=Math.hypot(dx,dz),dy=spot.y+e.getHeight()*.62-(to.y+p.getStandingEyeHeight());
        return new float[]{flat<1e-3?yaw:MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-dx,dz))),
            (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(dy,Math.max(.5,flat))),-30,30)};
    }
    /** A place for {@code p} behind one {@code high} blocks tall standing at {@code spot} the way {@code yaw}, on the ground about as high and in sight of them ({@code tree} blocks or more from any tree of Gold Experience's), or null. */
    private static Vec3d behind(ServerWorld world,ServerPlayerEntity p,double high,Vec3d spot,float yaw,double tree){
        Vec3d f=Vec3d.fromPolar(0,yaw);
        for(double[] o:PLACES){var at=at(world,p,high,spot,f,o);if(at!=null&&!(tree>0&&GoldExperienceTree.stands(world,at,tree)))return at;}
        return null;
    }
    /** The place {@code o} (one of PLACES) behind one {@code high} blocks tall standing at {@code spot} facing {@code f}, on the ground about as high and in sight of them, or null: no room there. */
    static Vec3d at(ServerWorld world,ServerPlayerEntity p,double high,Vec3d spot,Vec3d f,double[] o){
        double x=spot.x-f.x*o[0]+f.z*o[1],z=spot.z-f.z*o[0]-f.x*o[1],y=SlamGround.floor(world,p,x,z,spot.y+1.1,spot.y-2.6);
        if(Double.isNaN(y))return null;
        Vec3d at=new Vec3d(x,y,z);
        return clear(world,p,at.add(0,p.getStandingEyeHeight(),0),spot.add(0,high*.6,0))&&clear(world,p,at.add(0,.6,0),spot.add(0,.6,0))?at:null;
    }
    private static boolean clear(ServerWorld world,ServerPlayerEntity p,Vec3d a,Vec3d b){
        return world.raycast(new RaycastContext(a,b,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getType()==HitResult.Type.MISS;
    }

    // ───────────────────────────── its arm ─────────────────────────────

    /** Where whom it has is due {@code now}: where time left them, and off their feet once its arm is through them (not one struck in the back: they go down on their knees). */
    private static Vec3d due(Cast s,long now){return s.stabbed==NEVER||s.back?s.spot:s.spot.add(0,LIFT*lifted(now-s.stabbed),0);}
    /** Whom it has is kept there this tick: here, unless they are a player (their own client keeps them: client CrimsonErase.drive). */
    private static void keep(Cast s,long now){if(s.own)s.target.fallDistance=0;else keep(s.target,due(s,now),s.yaw);}
    /** One that is no player with a client of its own is kept at {@code due} the way {@code yaw} this tick. */
    static void keep(LivingEntity e,Vec3d due,float yaw){
        e.fallDistance=0;
        e.move(MovementType.SELF,due.subtract(e.getPos()));
        e.setVelocity(Vec3d.ZERO);e.velocityModified=true;
        e.setYaw(yaw);e.setBodyYaw(yaw);
        if(e instanceof MobEntity mob){mob.getNavigation().stop();mob.setTarget(null);}
    }
    /** Its arm goes through them from behind. */
    private static void stab(Cast s,long now){
        var p=s.user;var e=s.target;
        letGo(s,now);
        HitStun.release(e.getUuid());
        e.timeUntilRegen=0;
        // (what no harm reaches it goes through as through air: their evasive, the strip a blow slides along)
        float harm=s.back?BACK_DAMAGE:STAB_DAMAGE;
        if(!CombatManager.damageWithoutKnockback(e,KingCrimsonPunch.source(s.world,p),harm)){end(s,MISSED,now);return;}
        // (2.240.0) through the brand on their back: the Epitaph is over from this moment on
        if(s.back)KingCrimsonEpitaph.pierced(p);
        // (what that set off may have had its user let go already)
        if(s.phase!=2)return;
        p.onAttacking(e);KingCrimsonPunch.feedback(p,e,harm,s.yaw,false);
        s.stabbed=now;s.phase=3;
        KingCrimsonWound.pierce(e,p,s.yaw,s.back);
        CombatManager.incapacitate(e,HELD_TICKS+down(s),HELD_TICKS+down(s),1);
        send(s,STABBED,DONE,now);
    }
    /** How long they can do nothing once they are off its arm (ticks). */
    private static int down(Cast s){return s.back?BACK_DOWN:DOWN;}
    private static float bleeds(Cast s){return s.back?BACK_BLEED:ERASE_BLEED;}
    /** The skill they used in the time erased is let go of (one that goes on while its key is held). */
    private static void letGo(Cast s,long now){
        if(s.skill==null)return;
        var skill=s.skill;s.skill=null;
        if(s.target instanceof ServerPlayerEntity v&&v.isAlive()&&!v.isRemoved())try{skill.release(v,s.code,now,-1);}catch(RuntimeException ex){CelestialFall.LOGGER.warn("A skill used in the time King Crimson erased could not be let go of",ex);}
    }
    /** It tears its arm out of them: the last of its harm, and they bleed. */
    private static void tear(Cast s,long now){
        var p=s.user;var e=s.target;
        s.phase=4;s.torn=now;s.over=now+RECOVERY;
        e.timeUntilRegen=0;
        float harm=s.back?BACK_RIP:RIP_DAMAGE;
        if(CombatManager.damageWithoutKnockback(e,KingCrimsonPunch.source(s.world,p),harm)){p.onAttacking(e);KingCrimsonPunch.feedback(p,e,harm,s.yaw,false);}
        KingCrimsonWound.tear(e,p,s.yaw,bleeds(s),s.back);
        // (one on their knees falls forward where they are)
        if(!s.back&&e.isAlive()&&!e.isRemoved())dev.sangwoo.celestialfall.engine.Launch.at(e,Vec3d.fromPolar(0,s.yaw).multiply(RIP_FLING).add(0,RIP_UP,0));
        rest(s,s.over);
        send(s,TORN,DONE,now);
    }
    /** Stopped short ({@code how}): an arm in them slips out (they bleed from it); before that nothing comes of it. */
    private static void stop(Cast s,int how,long now){
        if(s.phase!=3){end(s,how,now);return;}
        var e=s.target;s.phase=4;s.torn=now;
        if(e!=null&&e.isAlive()&&!e.isRemoved()){
            KingCrimsonWound.tear(e,s.user.isRemoved()?null:s.user,s.yaw,bleeds(s),s.back);
            CombatManager.cut(e,s.stabbed+HELD_TICKS+down(s),now+down(s));
            if(!s.own){e.setVelocity(Vec3d.ZERO);e.velocityModified=true;}
        }
        send(s,TORN,how,now);
        end(s,how,now);
    }
    /** Over: its user is free, and its cooldown runs from now. */
    private static void end(Cast s,int how,long now){
        letGo(s,now);
        s.phase=0;s.over=now;rest(s,now);
        send(s,OVER,how,now);
        CASTS.remove(s.user.getUuid(),s);
    }
    /** Its user is gone from its world. */
    private static void lose(Cast s,long now){stop(s,AWAY,now);CASTS.remove(s.user.getUuid(),s);}
    /** R rests from {@code end} (KingCrimsonPunch: tap and hold share it). The blow into a back has nothing to do with it. */
    private static void rest(Cast s,long end){if(!s.back)KingCrimsonPunch.rest(s.user,NoCooldownState.enabled(s.user)?end:ready(end));}

    /** Tells every player near its user (or near where they stood), them and whom it is for, all there is to know of it. */
    private static void send(Cast s,int type,int how,long now){
        var world=s.world;var p=s.user;
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer!=s.target&&viewer.squaredDistanceTo(s.from)>128*128&&viewer.squaredDistanceTo(p)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeByte(how);b.writeUuid(p.getUuid());b.writeIdentifier(world.getRegistryKey().getValue());
            b.writeLong(now);b.writeLong(s.start);b.writeLong(s.jumped);b.writeLong(s.stabbed);b.writeLong(s.torn);b.writeLong(KingCrimsonPunch.ready(p));
            b.writeInt(s.target==null?-1:s.target.getId());b.writeByte(s.act);
            vec(b,s.spot);b.writeFloat(s.yaw);vec(b,s.from);b.writeFloat(s.fromYaw);vec(b,s.to);b.writeFloat(s.lookYaw);b.writeFloat(s.lookPitch);b.writeBoolean(s.back);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    private static void vec(net.minecraft.network.PacketByteBuf b,Vec3d v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    /** For the checks: this player's as {phase, start, jumped, stabbed, torn, what they did, their entity's id}, or null (none on). */
    public static long[] describe(PlayerEntity p){
        var s=p==null?null:CASTS.get(p.getUuid());
        return s==null?null:new long[]{s.phase,s.start,s.jumped,s.stabbed,s.torn,s.act,s.target==null?-1:s.target.getId()};
    }
}
