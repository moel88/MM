package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.map.MapGate;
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
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;

/**
 * King Crimson's R tapped, its strong punch (2.235.0, user request: "그냥 R을 누르면 적에게 강펀치를 날리고 배가 동그라미 모양으로
 * 뚫려 그리고 출혈"; KingCrimsonRules has all of it and the numbers), and R's key and cooldown, which the hold ({@link
 * KingCrimsonErase}) shares. With the stand out, R let go before it was held R_HOLD ticks (the engine's input:
 * Attacks.Skill, with its presser's time) makes it wind up and drive one blow the way its user faced as it began, on the
 * first one in its way (KingCrimsonRules.punchLane, judged where its presser saw them, GoldRewind; in sight, the PvP
 * rule), PUNCH_CONTACT ticks on.
 * <p>
 * It goes right through their belly: PUNCH_DAMAGE, the hole and the bleed ({@link KingCrimsonWound}), and they hang on its
 * arm PUNCH_THROWS ticks (staggered: CombatManager.stagger) before they fly off it along the blow (FLING). A perfect guard
 * takes it all, as every blow a guard takes; a guard up takes the rest of it: PUNCH_GUARDED goes through (a harm no guard
 * stops, {@link #PIERCE}), they are thrown back less far, and their belly stays whole.
 * <p>
 * Its user walks freely through it; it is stopped short before it lands if they are struck, staggered or incapacitated, or
 * the stand goes in. The cooldown runs from its end (2.44.0's rule): the punch over, or where it was stopped short. Everyone
 * near hears of it (king_crimson_punch_event_v1): the punch, where it landed and what it did.
 */
public final class KingCrimsonPunch {
    public static final Identifier EVENT=CelestialFall.id("king_crimson_punch_event_v1");
    /** Said by a server that takes King Crimson's R (a receiver of nothing, as StoneFreePunch.ENGINE): a client predicts it only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("king_crimson_r_v1");
    /** The event's kinds: the punch begins, lands, is stopped short. */
    public static final int PUNCH=0,LANDED=1,STOPPED=2;
    /** What it did as it landed: met no one (or nothing got through), a perfect guard took it, it went through a guard (thrown), it went through them (a hole, a bleed, thrown). */
    public static final int NOBODY=0,PERFECT=1,GUARDED=2,STRUCK=3;
    /** The harm no guard stops (bypasses_shield; its death message the game's for a player's blow): what goes through a guard here, and the hold's arm through them and out again. */
    public static final RegistryKey<DamageType> PIERCE=RegistryKey.of(RegistryKeys.DAMAGE_TYPE,CelestialFall.id("king_crimson_pierce"));
    private static final int RATE=20;
    private static final class Punch {
        final ServerWorld world;long start=Long.MIN_VALUE/4,ready;float yaw;boolean landed=true;int window,presses;
        /** The press's delta (engine.Rewind.delta; negative: untimed): whom it lands on is judged where its presser saw them. */
        long delta=-1;
        /** Whom it went through, still on its arm, and when they fly off it (null: no one). */
        LivingEntity on;long throwsAt;Vec3d thrown=Vec3d.ZERO;
        Punch(ServerPlayerEntity p){world=p.getServerWorld();}
        boolean flying(long now){return now-start<PUNCH_LENGTH;}
    }
    private static final Map<UUID,Punch> PUNCHES=new HashMap<>();
    private KingCrimsonPunch(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(KingCrimsonPunch::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->PUNCHES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->PUNCHES.clear());
    }
    /** Whether R is this player's: King Crimson's user with it out, alive, on the map. */
    public static boolean punches(PlayerEntity p){
        return p!=null&&MapGate.enabled(p.getWorld())&&StandManager.kingCrimson(p)&&((StandHolder)p).botand$isStandOut()&&p.isAlive()&&!p.isSpectator();
    }
    private static Punch state(ServerPlayerEntity p){
        var s=PUNCHES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Punch(p);PUNCHES.put(p.getUuid(),s);}
        return s;
    }
    /** Whether this player's stand is throwing the punch now. */
    public static boolean punching(PlayerEntity p){var s=p==null?null:PUNCHES.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.flying(p.getWorld().getTime());}
    /** The punch in flight for the bosses' reading of it: {start, the tick it lands, yaw as bits}, or null (none, or landed). */
    public static long[] coming(PlayerEntity p){
        var s=p==null?null:PUNCHES.get(p.getUuid());
        return s==null||s.world!=p.getWorld()||s.landed||!s.flying(p.getWorld().getTime())?null:new long[]{s.start,s.start+PUNCH_CONTACT,Float.floatToIntBits(s.yaw)};
    }
    /** The tick this player's R, tapped or held, is ready again (0 if they have not used it). */
    public static long ready(PlayerEntity p){var s=PUNCHES.get(p.getUuid());return s==null?0:s.ready;}
    /** R rests until {@code ready} (the hold's: it is the same cooldown). */
    static void rest(ServerPlayerEntity p,long ready){state(p).ready=ready;}
    /** This player's stand is not King Crimson (StandManager): R's cooldown is gone. */
    public static void forget(PlayerEntity p){var s=PUNCHES.get(p.getUuid());if(s!=null)s.ready=0;}

    /** R on the combat engine (engine.Attacks.Skill): with its presser's time, tapped (SkillKeys.TAP: the punch) or held (HOLD: the time erased), taken as it comes. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        // (2.240.0) and the basic attack into the brand on a back
        @Override public boolean skills(ServerPlayerEntity p,int code){return (code==dev.sangwoo.celestialfall.engine.SkillKeys.R||code==dev.sangwoo.celestialfall.engine.SkillKeys.BACK)&&StandManager.kingCrimson(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            if(code==dev.sangwoo.celestialfall.engine.SkillKeys.BACK)return payload!=null&&payload.length==4&&counts(p)&&KingCrimsonErase.strike(p,pressed,java.nio.ByteBuffer.wrap(payload).getInt());
            return pressed(p,pressed,flags==dev.sangwoo.celestialfall.engine.SkillKeys.HOLD);
        }
    };
    /** R at {@code pressed} on its presser's clock (negative: none), tapped or held, counted against RATE. Returns whether it began. */
    static boolean pressed(ServerPlayerEntity p,long pressed,boolean held){
        return counts(p)&&(held?KingCrimsonErase.request(p,pressed):request(p,pressed));
    }
    /** One more press of theirs in this second: whether it is within RATE. */
    private static boolean counts(ServerPlayerEntity p){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        return ++s.presses<=RATE;
    }
    /** Whether R, tapped or held, may begin now: the stand out, its user free (2.236.0: a punch of their bare hands is broken off for it, CombatManager.stopPunch), neither of the two on, and it ready again. */
    static boolean may(ServerPlayerEntity p,long now){return free(p,now)&&(now>=state(p).ready||NoCooldownState.enabled(p));}
    /** The same whether R is ready or not (2.240.0: the blow into the brand on a back). */
    static boolean free(ServerPlayerEntity p,long now){
        return punches(p)&&!p.isSleeping()&&!p.hasVehicle()&&!CombatManager.busy(p,false)&&!CombatManager.cinematic(p)&&!StarPlatinumRush.rushing(p)&&!KingCrimsonErase.erasing(p)&&!state(p).flying(now);
    }
    /** R tapped: the punch starts now if it may (pressed at {@code pressed} on its presser's clock; negative: none). Returns whether it did. */
    public static boolean request(ServerPlayerEntity p,long pressed){
        long now=p.getWorld().getTime();if(!may(p,now))return false;
        CombatManager.stopPunch(p);
        var s=state(p);
        s.start=now;s.yaw=MathHelper.wrapDegrees(p.getYaw());s.landed=false;s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        s.ready=NoCooldownState.enabled(p)?now+PUNCH_LENGTH:KingCrimsonRules.ready(now+PUNCH_LENGTH);
        send(p,s,PUNCH,null,NOBODY);
        return true;
    }
    private static void tick(MinecraftServer server){
        for(var e:new ArrayList<>(PUNCHES.entrySet())){
            var p=server.getPlayerManager().getPlayer(e.getKey());var s=e.getValue();
            if(p==null||p.getServerWorld()!=s.world){PUNCHES.remove(e.getKey());continue;}
            long now=p.getWorld().getTime();
            if(s.on!=null&&now>=s.throwsAt)fling(s);
            if(!s.flying(now)||s.landed)continue;
            if(!punches(p)||HitStun.stunned(p)||CombatManager.actionLocked(p)||StarPlatinumRush.rushing(p)){stop(p,s,now);continue;}
            if(now>=s.start+PUNCH_CONTACT)strike(p,s,now);
        }
    }
    /** Stopped short before it lands: its cooldown runs from now. */
    private static void stop(ServerPlayerEntity p,Punch s,long now){
        s.start=Long.MIN_VALUE/4;s.landed=true;s.ready=NoCooldownState.enabled(p)?now:KingCrimsonRules.ready(now);
        send(p,s,STOPPED,null,NOBODY);
    }
    /** A blow landed on this player (HitStun.attackerDamaged, as the other stands' moves; a stagger or an incapacitation: CombatManager): their stand's punch not yet landed is stopped short. */
    public static void struck(ServerPlayerEntity p){
        var s=PUNCHES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()||s.landed||!s.flying(p.getWorld().getTime()))return;
        stop(p,s,p.getWorld().getTime());
    }
    /** The first one in the punch's way (the nearest, to its near side), in sight, or null: by where they stood at {@code then} (GoldRewind; now: as they stand). */
    private static LivingEntity first(ServerPlayerEntity p,Punch s,long then){
        var world=p.getServerWorld();long now=world.getTime();Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StarPlatinumRules.REACH_BIG+2+GoldRewind.grow(then,now)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=GoldRewind.feet(e,then,now).subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!punchLane(ahead,d.dotProduct(right),d.y,half)||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** The punch lands on the first one in its way (its class says what a guard does to it). */
    private static void strike(ServerPlayerEntity p,Punch s,long now){
        s.landed=true;
        var world=p.getServerWorld();var e=first(p,s,GoldRewind.then(now,s.delta));
        if(e==null){send(p,s,LANDED,null,NOBODY);return;}
        var blow=world.getDamageSources().playerAttack(p);
        boolean guarded=CombatManager.guardTakes(e,p.getPos(),false);
        if(guarded&&CombatManager.perfectGuard(e)){
            e.timeUntilRegen=0;CombatManager.damageWithoutKnockback(e,blow,PUNCH_DAMAGE);
            send(p,s,LANDED,e,PERFECT);return;
        }
        // the way it goes: from its user to them
        Vec3d d=e.getPos().subtract(p.getPos());
        float way=d.x*d.x+d.z*d.z<.09?s.yaw:(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        Vec3d thrown=Vec3d.fromPolar(0,way).multiply(FLING).add(0,FLING_UP,0);
        e.timeUntilRegen=0;
        if(guarded){
            // the guard takes the blow (its cost and its sound), and what goes through is a harm it does not stop
            CombatManager.guardTakes(e,p.getPos(),true);
            if(!CombatManager.damageWithoutKnockback(e,source(world,p),PUNCH_GUARDED)){send(p,s,LANDED,e,NOBODY);return;}
            p.onAttacking(e);feedback(p,e,PUNCH_GUARDED,way,true);
            dev.sangwoo.celestialfall.engine.Launch.at(e,thrown.multiply(FLING_GUARDED));
            send(p,s,LANDED,e,GUARDED);
            return;
        }
        if(!CombatManager.damageWithoutKnockback(e,blow,PUNCH_DAMAGE)){send(p,s,LANDED,e,NOBODY);return;}
        p.onAttacking(e);feedback(p,e,PUNCH_DAMAGE,way,false);
        // its arm is through them: they hang on it a moment, and fly off it
        KingCrimsonWound.open(e,p,way,PUNCH_BLEED);
        CombatManager.stagger(e,now+PUNCH_THROWS);
        if(!StarPlatinumTimeStop.stopped(e)){e.setVelocity(Vec3d.ZERO);e.velocityModified=true;}
        s.on=e;s.throwsAt=now+PUNCH_THROWS;s.thrown=thrown;
        send(p,s,LANDED,e,STRUCK);
    }
    /** The harm no guard stops, in {@code by}'s name. */
    static DamageSource source(ServerWorld world,ServerPlayerEntity by){return new DamageSource(world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(PIERCE),by);}
    /** Whom it went through flies off its arm. */
    private static void fling(Punch s){
        var e=s.on;s.on=null;
        if(e.isRemoved()||e.getWorld()!=s.world||CombatManager.untouchable(e))return;
        dev.sangwoo.celestialfall.engine.Launch.at(e,s.thrown);
    }
    /** Its user's own damage number for its harm (as the server sends every hit's: KagenoManager.DAMAGE; held back in stopped time), with the streak of blood every hit's has or without it (a bleed's). */
    static void feedback(ServerPlayerEntity p,LivingEntity e,float amount,float yaw,boolean streak){
        if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
            var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(yaw);if(!streak)b.writeBoolean(false);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
        }
    }
    /**
     * Tells every player near the user (and the user, and whom it struck) of the punch: as it begins, how far off the
     * first one in its way stands now ({@code aim}: to their near side; NaN: no one); as it lands, whom it struck and
     * what it did.
     */
    private static void send(ServerPlayerEntity p,Punch s,int type,LivingEntity struck,int did){
        var world=p.getServerWorld();long now=world.getTime();
        float aim=Float.NaN;
        if(type==PUNCH){var e=first(p,s,now);if(e!=null)aim=(float)(e.getPos().subtract(p.getPos()).dotProduct(Vec3d.fromPolar(0,s.yaw))-e.getWidth()*.5);}
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer!=struck&&viewer.squaredDistanceTo(p)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeUuid(p.getUuid());b.writeIdentifier(world.getRegistryKey().getValue());
            b.writeLong(s.start);b.writeLong(now);b.writeFloat(s.yaw);b.writeFloat(aim);b.writeLong(s.ready);
            b.writeInt(struck==null?-1:struck.getId());b.writeByte(did);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
}
