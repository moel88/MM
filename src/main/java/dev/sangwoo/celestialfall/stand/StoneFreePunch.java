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
import static dev.sangwoo.celestialfall.stand.StoneFreeRules.*;

/**
 * Stone Free's R, its strong punch on a string (2.200.0; StoneFreeRules has the user's words, what was asked and
 * answered, and the numbers). With the stand out, R (the engine's input: Attacks.Skill, its presser's time with it)
 * makes it wind up and throw one heavy punch the way its user faced as it began; its arm runs out on string and its
 * fist lands PUNCH_CONTACT ticks on, on the first one in its way as far as PUNCH_REACH off (judged where its presser
 * saw them, GoldRewind; in sight, the PvP rule). A perfect guard takes it all, as every blow a guard takes
 * (CombatManager.block). A guard up takes the rest of it: PUNCH_GUARDED goes through (a harm no guard stops, {@link
 * #THROUGH}) and they fly off along it. No guard up, it deals PUNCH_DAMAGE and throws them off along it (FLING). It
 * is Crazy Diamond's strong punch (CrazyDiamondPunch) without the piece of the floor, and more than twice as long.
 * <p>
 * Its user walks freely through the punch; their stand is stopped short before it lands if they are struck, staggered
 * or incapacitated, or the stand goes in. It is not thrown while its rush is on, nor its rush while it is. Its cooldown
 * runs from its end (2.44.0's rule): the punch over, or where it was stopped short. Everyone near hears of it
 * (stone_free_punch_event_v1): the punch, where it landed and what it did.
 */
public final class StoneFreePunch {
    public static final Identifier EVENT=CelestialFall.id("stone_free_punch_event_v1");
    /**
     * Said by a server that takes Stone Free's R (a receiver of nothing, as CrazyDiamondPunch.ENGINE): a client predicts
     * the punch only with one that does (a 2.199 server would turn every press down).
     */
    public static final Identifier ENGINE=CelestialFall.id("stone_free_r_v1");
    /** The event's kinds: the punch begins, lands, is stopped short. */
    public static final int PUNCH=0,LANDED=1,STOPPED=2;
    /** What it did as it landed: met no one (or nothing got through), a perfect guard took it, it went through a guard (thrown), it struck (thrown). */
    public static final int NOBODY=0,PERFECT=1,GUARDED=2,STRUCK=3;
    /** The harm that goes through a guard (bypasses_shield; its death message the game's for a player's blow). */
    public static final RegistryKey<DamageType> THROUGH=RegistryKey.of(RegistryKeys.DAMAGE_TYPE,CelestialFall.id("stone_free_through"));
    private static final int RATE=20;
    private static final class Punch {
        final ServerWorld world;long start=Long.MIN_VALUE/4,ready;float yaw;boolean landed=true;int window,presses;
        /** The press's delta (engine.Rewind.delta; negative: untimed): whom it lands on is judged where its presser saw them. */
        long delta=-1;
        Punch(ServerPlayerEntity p){world=p.getServerWorld();}
        boolean flying(long now){return now-start<PUNCH_LENGTH;}
    }
    private static final Map<UUID,Punch> PUNCHES=new HashMap<>();
    private StoneFreePunch(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(StoneFreePunch::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->PUNCHES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->PUNCHES.clear());
    }
    /** Whether R is this player's punch: Stone Free's user with it out, alive, on the map. */
    public static boolean punches(PlayerEntity p){
        return p!=null&&MapGate.enabled(p.getWorld())&&StandManager.stoneFree(p)&&((StandHolder)p).botand$isStandOut()&&p.isAlive()&&!p.isSpectator();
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
    /** The tick this player's punch is ready again (0 if they have not thrown it). */
    public static long ready(PlayerEntity p){var s=PUNCHES.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not Stone Free (StandManager): its cooldown is gone. */
    public static void forget(PlayerEntity p){var s=PUNCHES.get(p.getUuid());if(s!=null)s.ready=0;}

    /** The punch on the combat engine (engine.Attacks.Skill): R pressed with its presser's time, taken as it comes. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.R&&StandManager.stoneFree(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){return pressed(p,pressed);}
    };
    /** R pressed at {@code pressed} on its presser's clock (negative: none), counted against RATE. Returns whether the punch began. */
    static boolean pressed(ServerPlayerEntity p,long pressed){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,pressed);
    }
    /** R: the punch starts now if it may (pressed at {@code pressed} on its presser's clock; negative: none). Returns whether it did. */
    public static boolean request(ServerPlayerEntity p,long pressed){
        // (2.205.0: nor while its thread is out, its T; 2.208.0: nor its net, its H)
        if(!punches(p)||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p)||StarPlatinumRush.rushing(p)||StoneFreeSever.severing(p)||StoneFreeLasso.lassoing(p)||StoneFreeBeatdown.opening(p))return false;
        var s=state(p);long now=p.getWorld().getTime();boolean free=NoCooldownState.enabled(p);
        if(s.flying(now)||now<s.ready&&!free)return false;
        s.start=now;s.yaw=MathHelper.wrapDegrees(p.getYaw());s.landed=false;s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        s.ready=free?now+PUNCH_LENGTH:punchReady(now+PUNCH_LENGTH);
        // (2.222.0) its basic attack's punch in flight gives way to it
        StoneFreeAttack.yieldTo(p);
        send(p,s,PUNCH,null,NOBODY);
        return true;
    }
    private static void tick(MinecraftServer server){
        for(var e:new ArrayList<>(PUNCHES.entrySet())){
            var p=server.getPlayerManager().getPlayer(e.getKey());var s=e.getValue();
            if(p==null||p.getServerWorld()!=s.world){PUNCHES.remove(e.getKey());continue;}
            long now=p.getWorld().getTime();
            if(!s.flying(now)||s.landed)continue;
            if(!punches(p)||HitStun.stunned(p)||CombatManager.actionLocked(p)||StarPlatinumRush.rushing(p)){stop(p,s,now);continue;}
            if(now>=s.start+PUNCH_CONTACT)strike(p,s,now);
        }
    }
    /** Stopped short before it lands: its cooldown runs from now. */
    private static void stop(ServerPlayerEntity p,Punch s,long now){
        s.start=Long.MIN_VALUE/4;s.landed=true;s.ready=NoCooldownState.enabled(p)?now:punchReady(now);
        send(p,s,STOPPED,null,NOBODY);
    }
    /** A blow landed on this player: their stand's punch not yet landed is stopped short (HitStun.attackerDamaged, as the other stands'). */
    public static void struck(ServerPlayerEntity p){
        var s=PUNCHES.get(p.getUuid());long now=p.getWorld().getTime();
        if(s==null||s.world!=p.getServerWorld()||s.landed||!s.flying(now))return;
        stop(p,s,now);
    }
    /** The first one in the punch's way (the nearest, to its near side), in sight, or null: by where they stood at {@code then} (GoldRewind; now: as they stand). */
    private static LivingEntity first(ServerPlayerEntity p,Punch s,long then){
        var world=p.getServerWorld();long now=world.getTime();Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(PUNCH_REACH+2+GoldRewind.grow(then,now)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=GoldRewind.feet(e,then,now).subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!punchLane(ahead,d.dotProduct(right),d.y,half)||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /**
     * The punch lands on the first one in its way: a perfect guard takes it all; a guard up lets PUNCH_GUARDED through
     * and they are thrown; no guard up, PUNCH_DAMAGE and thrown.
     */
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
        Vec3d thrown=Vec3d.fromPolar(0,s.yaw).multiply(FLING).add(0,FLING_UP,0);
        if(guarded){
            // the guard takes the blow (its cost and its sound), and what goes through is a harm it does not stop
            CombatManager.guardTakes(e,p.getPos(),true);
            e.timeUntilRegen=0;
            var through=new DamageSource(world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(THROUGH),p);
            if(!CombatManager.damageWithoutKnockback(e,through,PUNCH_GUARDED)){send(p,s,LANDED,e,NOBODY);return;}
            p.onAttacking(e);feedback(p,e,PUNCH_GUARDED,s.yaw);
            dev.sangwoo.celestialfall.engine.Launch.at(e,thrown);
            send(p,s,LANDED,e,GUARDED);
            return;
        }
        e.timeUntilRegen=0;
        if(!CombatManager.damageWithoutKnockback(e,blow,PUNCH_DAMAGE)){send(p,s,LANDED,e,NOBODY);return;}
        p.onAttacking(e);feedback(p,e,PUNCH_DAMAGE,s.yaw);
        dev.sangwoo.celestialfall.engine.Launch.at(e,thrown);
        send(p,s,LANDED,e,STRUCK);
    }
    /** Its user's own damage number for its blow (as the server sends every hit's: KagenoManager.DAMAGE; held back in stopped time). */
    private static void feedback(ServerPlayerEntity p,LivingEntity e,float amount,float yaw){
        if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
            var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(yaw);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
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
