package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.AtomicManager;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.boss.BossPlayer;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.CounterStance;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.engine.Attacks;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.engine.TimeSkip;
import dev.sangwoo.celestialfall.isosang.IsosangAttack;
import dev.sangwoo.celestialfall.map.MapGate;
import dev.sangwoo.celestialfall.map.VanillaMode;
import dev.sangwoo.celestialfall.xchara.XCharaErase;
import dev.sangwoo.celestialfall.xchara.XCharaPull;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;

/**
 * King Crimson's T, the counter foreseen (2.242.0, user request: "2번으로 가자", the second of four ideas for T I had offered;
 * "피해 20 쿨타임 40초", "그대신 반격기 실패하면 1초 80% 둔화에 스킬 사용 못 함 그리고 매우 강력한 궁극기는 반격 못 함 아케노 G H와 이소상 G같은
 * 것들", "가드 대시도 안되게", "평타도"; KingCrimsonRules has all of it and the numbers):
 * <ol>
 * <li>T pressed, the Epitaph on its user's forehead shines for COUNTER_WINDOW ticks, they stand where they are.</li>
 * <li>The first blow of another's to come at them then, whatever it is and from however far off, does no harm: it is caught.
 * Harm is heard of before the game asks anything of them ({@link #takes}: CloneStruckMixin); what would take hold of them
 * without harming them first asks as it does whether they are but a clone (KingCrimsonClone.struck, and with it
 * CombatManager.untouchable: {@link #catches}), so that a new character's skill needs no word of its own for either. From
 * that moment nothing reaches them until its hand has come down ({@link #outside}).</li>
 * <li>COUNTER_JUMP ticks later time jumps: what its striker was doing goes on from its last fifth (engine.TimeSkip), and its
 * user stands behind them, wherever they are, King Crimson between the two (the places and the way of its R held:
 * KingCrimsonErase). They are held where they stand from then on.</li>
 * <li>COUNTER_CHOP ticks after the blow its hand comes down on the nape of their neck: COUNTER_DAMAGE, no guard against it,
 * and they lie on the ground, face down, able to do nothing for COUNTER_DOWN ticks. Whoever cannot be come at then (dead,
 * gone, in a cutscene, in another's grip) is let be: their blow was erased all the same, and that is no failure.</li>
 * </ol>
 * No blow caught, or one of those too great for it lands on them ({@link #beyond}), or something takes hold of them
 * meanwhile: it has failed, and for COUNTER_FAIL ticks its user can do nothing but walk, slowly, not even get out of it by
 * their evasive ({@link #failing}: CombatManager.evadeValid). Its cooldown runs from its end, however it ended.
 */
public final class KingCrimsonCounter {
    public static final Identifier EVENT=CelestialFall.id("king_crimson_counter_event_v1");
    /** Said by a server that takes King Crimson's T (a receiver of nothing, as KingCrimsonPunch.ENGINE): a client predicts it only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("king_crimson_t_v1");
    /** The event's kinds: it begins; a blow is caught; time jumps; its hand has come down on them; it has failed; it is over. */
    public static final int BEGUN=0,CAUGHT=1,JUMPED=2,STRUCK=3,FAILED=4,OVER=5;
    /** How it went: as it should (it failed: no blow came); its user or its stand was gone; whoever struck could not be come at, or no harm reached them; it failed for a blow too great for it, or something that took its user. */
    public static final int DONE=0,AWAY=1,GONE=2,BROKEN=3;
    private static final int RATE=20;
    public static final long NEVER=Long.MIN_VALUE/4;
    /** Whom its hand is on its way down to is let be if they are this far from where it has them (a teleport took them: blocks). */
    private static final double OFF=3;

    private static final class Stance {
        final ServerWorld world;ServerPlayerEntity user;
        /** 0: none. 1: it foresees. 2: a blow is caught, the time of it on its way out. 3: time has jumped, its hand on its way down. 4: it has come down, its user not yet free. */
        int phase;
        /** When it began, when it caught the blow, when time jumped, when its hand came down, when its user is free; when it is ready again, and when it failed last. */
        long start=NEVER,caught=NEVER,jumped=NEVER,struck=NEVER,over=NEVER,ready,failed=NEVER;
        /** Whose blow it was; where they stand from the jump on and the way they face, and whether their own client keeps them there. */
        LivingEntity by;Vec3d spot=Vec3d.ZERO;float yaw;boolean own;
        /** Where its user stood and faced until the jump, where they stand from then on, and the way they look from there. */
        Vec3d from=Vec3d.ZERO,to=Vec3d.ZERO;float fromYaw,lookYaw,lookPitch;
        int window,presses;
        Stance(ServerPlayerEntity p){world=p.getServerWorld();user=p;}
    }
    private static final Map<UUID,Stance> STANCES=new HashMap<>();
    private KingCrimsonCounter(){}

    public static void initialize(){
        Attacks.register(SKILL);
        CounterStance.register(KingCrimsonCounter::shows);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(KingCrimsonCounter::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->STANCES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->STANCES.clear());
    }
    private static Stance state(ServerPlayerEntity p){
        var s=STANCES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Stance(p);STANCES.put(p.getUuid(),s);}
        return s;
    }
    /** This one's while it is on, or null. */
    private static Stance of(LivingEntity e){
        if(STANCES.isEmpty()||!(e instanceof ServerPlayerEntity))return null;
        var s=STANCES.get(e.getUuid());return s==null||s.phase==0||s.user!=e||s.world!=e.getWorld()?null:s;
    }
    /** Whether this player's T is on now, from the press until its user is free again: they can do nothing else (KingCrimsonErase.erasing says so of it too). */
    public static boolean on(LivingEntity e){return of(e)!=null;}
    /** Whether it foresees now: the first blow to come at them is caught. */
    public static boolean foresees(LivingEntity e){var s=of(e);return s!=null&&s.phase==1;}
    /** The same as a boss's mind has it, COUNTER_READ ticks in (combat.CounterStance: it does not strike into it). */
    private static boolean shows(LivingEntity e){var s=of(e);return s!=null&&s.phase==1&&s.world.getTime()-s.start>=COUNTER_READ;}
    /** Whether nothing reaches this one for it: from the blow caught until they are free (KingCrimsonErase.outside). */
    static boolean outside(LivingEntity e){var s=of(e);return s!=null&&s.phase>=2;}
    /** Whether King Crimson has {@code e}: time jumped for them, its hand on its way down (KingCrimsonErase.held). */
    static boolean held(LivingEntity e){
        if(STANCES.isEmpty())return false;
        for(var s:STANCES.values())if(s.phase==3&&s.by==e)return true;
        return false;
    }
    /** Whether this player's counter failed less than COUNTER_FAIL ticks ago: no evasive gets them out of it (CombatManager.evadeValid). */
    public static boolean failing(PlayerEntity p){
        if(STANCES.isEmpty())return false;
        var s=STANCES.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&p.getWorld().getTime()-s.failed<COUNTER_FAIL;
    }
    /** The tick this player's T is ready again (0 if they have not used it). */
    public static long ready(PlayerEntity p){var s=STANCES.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not King Crimson (StandManager): T's cooldown is gone. */
    public static void forget(PlayerEntity p){var s=STANCES.get(p.getUuid());if(s!=null)s.ready=0;}

    // ───────────────────────────── the key ─────────────────────────────

    /** T on the combat engine (engine.Attacks.Skill), taken as it comes. */
    public static final Attacks.Skill SKILL=new Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==SkillKeys.T&&StandManager.kingCrimson(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
            if(s.window!=second){s.window=second;s.presses=0;}
            return ++s.presses<=RATE&&start(p);
        }
    };
    /** T: it foresees from now on, if it may (the stand out, its user free, nothing holding them, and it ready again). Returns whether it does. */
    public static boolean start(ServerPlayerEntity p){
        long now=p.getWorld().getTime();var s=state(p);
        if(!KingCrimsonPunch.free(p,now)||StarPlatinumTimeStop.holds(p)||XCharaPull.caught(p)||now<s.ready&&!NoCooldownState.enabled(p))return false;
        CombatManager.stopPunch(p);
        s.user=p;s.phase=1;s.start=now;s.caught=s.jumped=s.struck=NEVER;s.over=NEVER;s.by=null;
        s.from=s.to=s.spot=p.getPos();s.fromYaw=s.lookYaw=s.yaw=MathHelper.wrapDegrees(p.getYaw());s.lookPitch=0;s.own=false;
        // (shown resting from the press on, as if no blow came)
        rest(s,now+COUNTER_WINDOW);
        p.setSprinting(false);p.clearActiveItem();if(p.currentScreenHandler!=p.playerScreenHandler)p.closeHandledScreen();
        send(s,BEGUN,DONE,now);
        return true;
    }

    // ───────────────────────────── the blow ─────────────────────────────

    /**
     * Harm about to come to {@code p} (ServerPlayerEntity.damage, before anything else of theirs, so that it is caught for a
     * creative player too): a blow of another's, foreseen, does none and is caught. Returns whether it was. Harm that comes
     * from no one living (a fall, fire, a dispenser's arrow) and the ticks of a bleed are no one's blow: they do what they do.
     */
    public static boolean takes(ServerPlayerEntity p,DamageSource source,float amount){
        if(!foresees(p))return false;
        var by=blow(p,source,amount);
        return by!=null&&meets(of(p),by);
    }
    /** (2.245.0: G asks it too, KingCrimsonFate) Whose blow this harm about to come to {@code p} is, if it is one King Crimson can turn aside; null if it is not, or no one's blow. */
    static LivingEntity blow(ServerPlayerEntity p,DamageSource source,float amount){
        if(!(amount>0)||!Float.isFinite(amount)||source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)||StoneFreeSever.dripping()||KingCrimsonWound.dripping())return null;
        return source.getAttacker() instanceof LivingEntity by&&!beyond(by,source)&&strikes(p,by)?by:null;
    }
    /** Whether {@code by} is someone who may strike {@code p} at all: another, alive, whom the PvP rule lets, in a time that moves. */
    static boolean strikes(ServerPlayerEntity p,LivingEntity by){
        return by!=null&&by!=p&&by.isAlive()&&!by.isRemoved()&&!(by instanceof PlayerEntity q&&!p.shouldDamagePlayer(q))&&!StarPlatinumTimeStop.stopped(p);
    }
    /** The same of what {@code by} would take hold of {@code e} with now, dealing no harm of its own first (KingCrimsonClone.struck: asked wherever a clone would be struck so). */
    static boolean catches(LivingEntity e,LivingEntity by){return foresees(e)&&by!=null&&!beyond(by,null)&&meets(of(e),by);}
    private static boolean meets(Stance s,LivingEntity by){
        if(!strikes(s.user,by))return false;
        long now=s.world.getTime();
        s.phase=2;s.caught=now;s.by=by;s.spot=by.getPos();s.yaw=KingCrimsonErase.faces(by);
        rest(s,now+COUNTER_CHOP+COUNTER_FREE);
        send(s,CAUGHT,DONE,now);
        return true;
    }
    /**
     * What it cannot turn aside (the user's words: "매우 강력한 궁극기는 반격 못 함 아케노 G H와 이소상 G같은 것들"): Kageno's G and his H, Lee
     * So-sang's G; and, as great as those (mine): her H again, the blade that ends her formation, and X Chara's H, both of
     * it, which only the boss has. {@code source}: the harm of it (null: it takes hold without any).
     */
    static boolean beyond(LivingEntity by,DamageSource source){
        if(source!=null&&(source.isOf(AtomicManager.ATOMIC_DAMAGE)||source.isOf(IsosangAttack.ULTIMATE_DAMAGE)||source.isOf(XCharaErase.DAMAGE)))return true;
        return by instanceof PlayerEntity q&&(IsosangAttack.finaling(q)||Attacks.last(q)==SkillKeys.H&&(StandManager.kageno(q)||StandManager.xChara(q)));
    }
    /** A blow of another's has done its harm to this player (LivingCombatMixin): foreseeing, they met one it could not turn aside. */
    public static void struck(ServerPlayerEntity p,DamageSource source){
        if(foresees(p)&&source.getAttacker() instanceof LivingEntity by&&by!=p&&by.isAlive())fail(of(p),BROKEN,p.getWorld().getTime());
    }

    // ───────────────────────────── its course ─────────────────────────────

    private static void tick(MinecraftServer server){
        if(STANCES.isEmpty())return;
        for(var s:new ArrayList<>(STANCES.values())){
            if(s.phase==0)continue;
            var p=s.user;long now=s.world.getTime();
            if(p.isRemoved()||p.getServerWorld()!=s.world||!KingCrimsonPunch.punches(p)){end(s,AWAY,now);continue;}
            boolean taken=taken(p);
            if(s.phase==1){
                p.setSprinting(false);p.clearActiveItem();
                if(taken)fail(s,BROKEN,now);else if(now>=s.start+COUNTER_WINDOW)fail(s,DONE,now);
                continue;
            }
            // (from the blow on nothing reaches them but stopped time and what asks no one)
            if(taken){end(s,GONE,now);continue;}
            KagenoManager.freeze(p);
            if(s.phase==2){if(now>=s.caught+COUNTER_JUMP)jump(s,now);}
            else if(s.phase==3){
                if(gone(s)||s.by.hasVehicle()||s.by.getPos().distanceTo(s.spot)>OFF){end(s,GONE,now);continue;}
                if(s.own)s.by.fallDistance=0;else KingCrimsonErase.keep(s.by,s.spot,s.yaw);
                if(now>=s.caught+COUNTER_CHOP)chop(s,now);
            }else if(now>=s.over)end(s,DONE,now);
        }
    }
    /** Whether something has taken its user where they are (a blow's hold, stopped time, a grab, a cutscene). Not King Crimson's own hold on them before its blow comes (R held, another's T): that blow is one to be caught. */
    static boolean taken(ServerPlayerEntity p){
        return HitStun.stunned(p)||CombatManager.incapacitated(p)||CombatManager.staggered(p)||StarPlatinumTimeStop.holds(p)||StarPlatinumBeatdown.involved(p)||CombatManager.cinematic(p)
            ||p.hasVehicle()||StarPlatinumRush.rushing(p)||AtomicManager.immobilized(p)||XCharaPull.caught(p)&&!KingCrimsonErase.held(p);
    }
    /** Whether whoever struck is there no more, or not to be come at: a cutscene has them, or stopped time. (A skill of Kageno's under way is no cutscene: it may be the very one caught.) */
    private static boolean gone(Stance s){return gone(s.user,s.by,s.world);}
    /** (2.245.0) The same of {@code e}, who struck {@code user} in {@code world} (G: KingCrimsonFate). */
    static boolean gone(ServerPlayerEntity user,LivingEntity e,ServerWorld world){
        return !KingCrimsonErase.takes(user,e)||e.isRemoved()||e.getWorld()!=world||!MapGate.enabled(world)||StarPlatinumTimeStop.stopped(e)
            ||e instanceof PlayerEntity q&&(VanillaMode.on(q)||CombatManager.staged(q));
    }
    /** Time jumps: what whoever struck was doing is nearly over, and its user stands behind them. */
    private static void jump(Stance s,long now){
        var p=s.user;var e=s.by;
        if(gone(s)||KingCrimsonErase.gripped(e)){end(s,GONE,now);return;}
        s.from=p.getPos();s.fromYaw=MathHelper.wrapDegrees(p.getYaw());
        if(e.hasVehicle())e.stopRiding();
        s.own=e instanceof ServerPlayerEntity&&!(e instanceof BossPlayer);
        // (King Crimson's own clone of its user is moved nowhere: its hand strikes it, KingCrimsonClone.takes)
        boolean clone=KingCrimsonClone.away(e);
        Vec3d stood=e.getPos(),down=GoldExperienceTree.comesDown(e);float faced=KingCrimsonErase.faces(e);
        // (off their feet, up in the air even, they have come down by the time that is left)
        s.spot=clone?stood:KingCrimsonErase.ground(s.world,e,down==null?stood:down,COUNTER_LANDS);
        var place=down==null?KingCrimsonErase.place(p,e,s.spot,faced,s.from):KingCrimsonErase.clearOfTree(p,e,s.spot,faced,s.from);
        s.to=place.to();s.yaw=place.yaw();s.lookYaw=place.lookYaw();s.lookPitch=place.lookPitch();
        s.phase=3;s.jumped=now;
        boolean turned=Math.abs(MathHelper.wrapDegrees(s.yaw-faced))>.01f;
        if(!clone){
            // (a player's own client may have them on their way somewhere yet: they are put where they are)
            if(s.own||turned||s.spot.squaredDistanceTo(stood)>1e-6)KingCrimsonErase.put(e,s.spot,s.yaw,turned);
            e.setVelocity(Vec3d.ZERO);e.velocityModified=true;e.fallDistance=0;
        }
        if(e instanceof MobEntity mob)mob.getNavigation().stop();
        if(e instanceof ServerPlayerEntity q)TimeSkip.skip(q,now);
        if(!s.to.equals(s.from)){
            p.networkHandler.requestTeleport(s.to.x,s.to.y,s.to.z,s.lookYaw,s.lookPitch);p.setHeadYaw(s.lookYaw);p.setBodyYaw(s.lookYaw);
        }
        p.setVelocity(Vec3d.ZERO);p.velocityModified=true;p.fallDistance=0;
        send(s,JUMPED,DONE,now);
    }
    /** Its hand comes down on the nape of their neck. */
    private static void chop(Stance s,long now){
        var p=s.user;var e=s.by;
        HitStun.release(e.getUuid());
        e.timeUntilRegen=0;
        // (what no harm reaches it goes through as through air: a strip a blow slides along, a clone, which it has struck)
        if(!CombatManager.damageWithoutKnockback(e,KingCrimsonPunch.source(s.world,p),COUNTER_DAMAGE)){end(s,GONE,now);return;}
        // (what that set off may have ended it already)
        if(s.phase!=3)return;
        s.phase=4;s.struck=now;s.over=now+COUNTER_FREE;
        p.onAttacking(e);KingCrimsonPunch.feedback(p,e,COUNTER_DAMAGE,s.yaw,false);
        CombatManager.incapacitate(e,COUNTER_DOWN,COUNTER_DOWN,1);
        // (a mob is only slowed by that: down, it does nothing either)
        if(e instanceof MobEntity)CombatManager.stagger(e,now+COUNTER_DOWN);
        if(!s.own){e.setVelocity(Vec3d.ZERO);e.velocityModified=true;}
        send(s,STRUCK,DONE,now);
    }
    /** No blow came, or one too great: its user can do nothing but walk for a while, slowly ({@code how}: DONE or BROKEN). */
    private static void fail(Stance s,int how,long now){
        s.phase=0;s.over=s.failed=now;rest(s,now);
        CombatManager.incapacitate(s.user,COUNTER_FAIL,COUNTER_FAIL,COUNTER_FAIL_SLOW);
        send(s,FAILED,how,now);
    }
    /** Over: its user is free, and its cooldown runs from now. */
    private static void end(Stance s,int how,long now){
        s.phase=0;s.over=now;rest(s,now);
        send(s,OVER,how,now);
    }
    /** T rests from {@code end} on. */
    private static void rest(Stance s,long end){s.ready=NoCooldownState.enabled(s.user)?end:counterReady(end);}

    /** Tells every player near its user (or near where they stood), them and whoever struck, all there is to know of it. */
    private static void send(Stance s,int type,int how,long now){
        var world=s.world;var p=s.user;
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer!=s.by&&viewer.squaredDistanceTo(s.from)>128*128&&viewer.squaredDistanceTo(p)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeByte(how);b.writeUuid(p.getUuid());b.writeIdentifier(world.getRegistryKey().getValue());
            b.writeLong(now);b.writeLong(s.start);b.writeLong(s.caught);b.writeLong(s.jumped);b.writeLong(s.struck);b.writeLong(s.ready);
            b.writeInt(s.by==null?-1:s.by.getId());
            vec(b,s.spot);b.writeFloat(s.yaw);vec(b,s.from);b.writeFloat(s.fromYaw);vec(b,s.to);b.writeFloat(s.lookYaw);b.writeFloat(s.lookPitch);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    private static void vec(PacketByteBuf b,Vec3d v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    /** For the checks: this player's as {phase, start, caught, jumped, struck, failed, ready, the entity's id of whoever struck}, or null (never used). */
    public static long[] describe(PlayerEntity p){
        var s=p==null?null:STANCES.get(p.getUuid());
        return s==null?null:new long[]{s.phase,s.start,s.caught,s.jumped,s.struck,s.failed,s.ready,s.by==null?-1:s.by.getId()};
    }
}
