package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.map.MapGate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondRules.*;

/**
 * Crazy Diamond's H, break and restore (2.182.0; CrazyDiamondRules has the user's words and the numbers). Its user on the
 * ground with the stand out, H (the engine's input: Attacks.Skill, its presser's time with it) holds them where they
 * stand while the stand comes round to the front, raises both fists over its head and hammers them down on the ground
 * BREAK_AHEAD in front of them, BREAK_AT ticks in (the way they faced as it began). The ground there breaks: everyone in
 * reach of it (CrazyDiamondRules.breakArea; judged where its presser saw them, GoldRewind; in its sight) is struck. A
 * guard up against it takes it whole, as a guard takes every blow (CombatManager.block: a perfect one turns its user
 * back, one worn down may break); no guard up, BREAK_DAMAGE, thrown straight up (BREAK_UP) and staggered until they are
 * slammed down. RESTORE_AFTER ticks after the blow its right fist mends the ground: the pieces fly back into their places
 * and everyone it threw up is slammed down with them ({@link #restore}: SLAM_DOWN, all they were moving with taken off),
 * striking the ground SLAM_LAG ticks on for SLAM_DAMAGE and a moment's stagger. Thrown, they take no harm from the fall
 * ({@link #spared}) until they have stood on the ground again after the slam. Its restoration mode changes nothing of it
 * (the user's "같은 공격": no healing ground, "원작 파괴니까 아직은 넣지마").
 * <p>
 * Stopped short before the blow if its user is struck, staggered, incapacitated or held by something else, or the stand
 * goes in. Once the ground is broken nothing but the stand's going stops its mending: its user gone, dead, away in another
 * world, or no longer Crazy Diamond's with it out ({@link #LOST}: the pieces fall where they are, nobody is slammed). Its
 * cooldown runs from its end (BREAK_LENGTH), or from where it was stopped or lost. Everyone near hears of it
 * (crazy_diamond_break_event_v1): its start, the blow and what it did to whom, the mending and whom it slams, its end.
 */
public final class CrazyDiamondBreak {
    public static final Identifier EVENT=CelestialFall.id("crazy_diamond_break_event_v1");
    /** Said by a server that takes Crazy Diamond's H (a receiver of nothing, as CrazyDiamondPunch.ENGINE): a client predicts it only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("crazy_diamond_h_v1");
    /**
     * The event's kinds: it begins; the two fists land and the ground breaks (whom the blow reached and what it did); the
     * ground is mended (whom it slams down); stopped short before the blow; the stand gone before the ground is mended;
     * only its ready tick told again.
     */
    public static final int START=0,BROKE=1,RESTORED=2,STOPPED=3,LOST=4,READY=5;
    /** What the blow did to one it reached: threw them up, a guard took it, a perfect guard took it. */
    public static final int STRUCK=0,GUARDED=1,PERFECT=2;
    private static final int RATE=20;
    private static final class Smash {
        final ServerWorld world;
        long start=Long.MIN_VALUE/4,ready;float yaw;Vec3d center=Vec3d.ZERO;
        /** How far it has gone: the ground broken, mended (whom it threw slammed down), the slam landed; over (stopped, lost or ended). */
        boolean broke,restored,slammed,over=true;
        /** The press's delta (engine.Rewind.delta; negative: untimed): whom the blow reaches is judged where its presser saw them. */
        long delta=-1;
        int window,presses;
        /** Whom the blow threw up, to be slammed down. */
        final List<LivingEntity> thrown=new ArrayList<>();
        /** Its player as it began (one the player list does not hold, a boss's or a stand-in's, is still theirs while it is there). */
        ServerPlayerEntity player;
        Smash(ServerPlayerEntity p){world=p.getServerWorld();player=p;}
        boolean holding(long now){return !over&&now-start<HOLD;}
        boolean active(long now){return !over&&now-start<BREAK_LENGTH;}
    }
    /** One thrown up, spared the fall's harm until {@code until} or until they have stood on the ground again after the slam. */
    private static final class Spare{final long until;long slammed=Long.MAX_VALUE;int grounded;Spare(long until){this.until=until;}}
    private static final Map<UUID,Smash> SMASHES=new HashMap<>();
    private static final Map<LivingEntity,Spare> SPARES=new IdentityHashMap<>();
    private CrazyDiamondBreak(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(CrazyDiamondBreak::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{
            var s=SMASHES.remove(handler.player.getUuid());
            if(s!=null&&s.broke&&!s.restored)lost(server,handler.player.getUuid(),s,s.world.getTime());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{SMASHES.clear();SPARES.clear();});
    }
    private static Smash state(ServerPlayerEntity p){
        var s=SMASHES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Smash(p);SMASHES.put(p.getUuid(),s);}
        return s;
    }
    /** Whether H holds this player where they stand now (from the press until the slam): they can do nothing else (CombatManager). */
    public static boolean holding(PlayerEntity p){var s=p==null?null:SMASHES.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.holding(p.getWorld().getTime());}
    /** Whether this player's H is under way (from the press until the stand is back in its guard). */
    public static boolean active(PlayerEntity p){var s=p==null?null:SMASHES.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.active(p.getWorld().getTime());}
    /** The tick this player's H is ready again (0 if they have not used it). */
    public static long ready(PlayerEntity p){var s=SMASHES.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not Crazy Diamond (StandManager): its cooldown is gone. */
    public static void forget(PlayerEntity p){var s=SMASHES.get(p.getUuid());if(s!=null)s.ready=0;}
    /**
     * The blow on its way for the bosses' reading of it: {start, the tick it lands, where the ground breaks (x, y, z as
     * bits)}, or null (none, or landed).
     */
    public static long[] coming(PlayerEntity p){
        var s=p==null?null:SMASHES.get(p.getUuid());
        if(s==null||s.world!=p.getWorld()||s.over||s.broke)return null;
        return new long[]{s.start,s.start+BREAK_AT,Double.doubleToLongBits(s.center.x),Double.doubleToLongBits(s.center.y),Double.doubleToLongBits(s.center.z)};
    }
    /** Whether {@code e}'s fall does it no harm now: the blow threw it up, and it has not stood on the ground again since the slam. */
    public static boolean spared(LivingEntity e){
        if(e==null||SPARES.isEmpty()||e.getWorld().isClient)return false;
        var s=SPARES.get(e);return s!=null&&e.getWorld().getTime()<=s.until;
    }

    /** H on the combat engine (engine.Attacks.Skill): pressed with its presser's time, taken as it comes. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.H&&StandManager.crazyDiamond(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){return pressed(p,pressed);}
    };
    /** H pressed at {@code pressed} on its presser's clock (negative: none), counted against RATE. Returns whether it began. */
    static boolean pressed(ServerPlayerEntity p,long pressed){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,pressed);
    }
    /**
     * H: the stand winds up to break the ground, if it may (its user on the ground, free, the stand out and doing nothing
     * else; it ready again). {@code pressed} on its presser's clock (negative: none). Returns whether it began.
     */
    public static boolean request(ServerPlayerEntity p,long pressed){
        if(!CrazyDiamondPunch.punches(p)||!p.isOnGround()||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p)||CombatManager.actionLocked(p))return false;
        if(StarPlatinumRush.rushing(p)||CrazyDiamondPunch.punching(p)||CrazyDiamondPunch.restoring(p)||CrazyDiamondBlood.busy(p)||CrazyDiamondBeatdown.opening(p))return false;
        if(StarPlatinumTimeStop.holds(p)||StarPlatinumBeatdown.involved(p))return false;
        var s=state(p);long now=p.getWorld().getTime();boolean free=NoCooldownState.enabled(p);
        if(s.active(now)||now<s.ready&&!free)return false;
        s.start=now;s.player=p;s.yaw=MathHelper.wrapDegrees(p.getYaw());
        double[] c=breakCenter(p.getX(),p.getY(),p.getZ(),s.yaw);s.center=new Vec3d(c[0],c[1],c[2]);
        s.broke=s.restored=s.slammed=false;s.over=false;s.thrown.clear();
        s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        s.ready=free?now+BREAK_LENGTH:breakReady(now+BREAK_LENGTH);
        p.setSprinting(false);p.clearActiveItem();KagenoManager.freeze(p);
        send(p.getServerWorld(),p.getUuid(),p,s,START,now,null,null);
        return true;
    }
    /** A blow landed on this player (HitStun.attackerDamaged): their H, its fists not yet down, is stopped short. */
    public static void struck(ServerPlayerEntity p){
        var s=SMASHES.get(p.getUuid());long now=p.getWorld().getTime();
        if(s==null||s.world!=p.getServerWorld()||s.over||s.broke)return;
        stop(p,s,now);
    }
    /** Stopped short before the blow: nothing breaks, its cooldown runs from now. */
    private static void stop(ServerPlayerEntity p,Smash s,long now){
        s.over=true;s.ready=NoCooldownState.enabled(p)?now:breakReady(now);
        send(s.world,p.getUuid(),p,s,STOPPED,now,null,null);
    }
    /** The stand is gone before the ground is mended: nothing slams anyone down; its cooldown runs from now. */
    private static void lost(MinecraftServer server,UUID user,Smash s,long now){
        unslammed(s,now);
        s.over=true;s.restored=s.slammed=true;s.thrown.clear();
        var p=server.getPlayerManager().getPlayer(user);if(p==null&&s.player!=null&&!s.player.isRemoved())p=s.player;
        s.ready=p!=null&&NoCooldownState.enabled(p)?now:breakReady(now);
        send(s.world,user,p,s,LOST,now,null,null);
    }
    /**
     * (2.182.0) Whom the blow threw and no slam will bring down fall on their own: their fall is spared until they have
     * stood on the ground again from when the slam would have struck (they are in the air by then, whatever the lag),
     * not the whole SPARED (the first multiplayer check: spared still 4 s after landing).
     */
    private static void unslammed(Smash s,long now){
        long from=Math.max(now,s.start+SLAM_AT);
        for(var e:s.thrown){var sp=SPARES.get(e);if(sp!=null&&sp.slammed==Long.MAX_VALUE)sp.slammed=from;}
    }

    private static void tick(MinecraftServer server){
        for(var e:new ArrayList<>(SMASHES.entrySet())){
            var p=server.getPlayerManager().getPlayer(e.getKey());var s=e.getValue();
            if(p==null&&s.player!=null&&!s.player.isRemoved())p=s.player;
            long now=s.world.getTime();
            if(s.over)continue;
            boolean here=p!=null&&p.getServerWorld()==s.world;
            if(!s.broke){
                if(!here){s.over=true;continue;}
                // held while the stand winds up: caught by anything that holds them, or the stand gone in, it is stopped
                if(!CrazyDiamondPunch.punches(p)||HitStun.stunned(p)||CombatManager.incapacitated(p)||StarPlatinumTimeStop.holds(p)||StarPlatinumBeatdown.involved(p)
                    ||CombatManager.cinematic(p)||p.hasVehicle()||dev.sangwoo.celestialfall.AtomicManager.immobilized(p)){stop(p,s,now);continue;}
                KagenoManager.freeze(p);
                if(now-s.start>=BREAK_AT)smash(p,s,now);
                continue;
            }
            if(!s.restored){
                // only the stand's going stops its mending: its user gone, dead, away, or with no Crazy Diamond out
                if(!here||!CrazyDiamondPunch.punches(p)){lost(server,e.getKey(),s,now);continue;}
                if(s.holding(now))KagenoManager.freeze(p);
                if(now-s.start>=RESTORE_AT)restore(p,s,now);
                continue;
            }
            if(here&&s.holding(now))KagenoManager.freeze(p);
            if(!s.slammed&&now-s.start>=SLAM_AT){
                if(here)slam(p,s,now);else{unslammed(s,now);s.slammed=true;s.thrown.clear();}
            }
            if(now-s.start>=BREAK_LENGTH)s.over=true;
        }
        if(!SPARES.isEmpty())for(var it=SPARES.entrySet().iterator();it.hasNext();){
            var en=it.next();var e=en.getKey();var sp=en.getValue();
            long now=e.getWorld().getTime();
            if(e.isRemoved()||!e.isAlive()||now>sp.until){it.remove();continue;}
            if(now<sp.slammed)continue;
            if(e.isOnGround()&&++sp.grounded>=3)it.remove();
        }
    }
    /**
     * The two fists land: the ground breaks round where they land, and everyone in its reach is struck: a guard up takes
     * it (the guard's own way: CombatManager.block); no guard up, BREAK_DAMAGE and thrown straight up, staggered until the
     * slam is over.
     */
    private static void smash(ServerPlayerEntity p,Smash s,long now){
        s.broke=true;
        var world=p.getServerWorld();Vec3d c=s.center;
        var blow=world.getDamageSources().playerAttack(p);
        List<LivingEntity> reached=new ArrayList<>();List<Integer> did=new ArrayList<>();
        Vec3d from=c.add(0,1,0);
        // whom it reaches judged where its presser saw them as the fists landed (GoldRewind; its sight of them as they stand)
        long then=GoldRewind.then(now,s.delta);double grow=GoldRewind.grow(then,now);
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(c,c).expand(BREAK_RADIUS+2+grow,BREAK_HIGH+3+grow,BREAK_RADIUS+2+grow),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity)&&!(e instanceof GoldTreeEntity)&&!(e instanceof GoldFlyEntity)
            &&!(e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q)))){
            Vec3d seen=GoldRewind.feet(e,then,now).subtract(c);
            if(!breakArea(seen.x,seen.y,seen.z,e.getWidth()*.5))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            // (not through a wall: the ground breaks round the fists, in their sight)
            Vec3d chest=e.getPos().add(0,e.getHeight()*.5,0);
            if(world.raycast(new RaycastContext(from,chest,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            // out of it by their evasive: nothing lands on them
            if(CombatManager.untouchable(e))continue;
            if(CombatManager.guardTakes(e,p.getPos(),false)){
                // taken as a guard takes every blow (CombatManager.block): a perfect one turns its user back, one worn down may break
                boolean perfect=CombatManager.perfectGuard(e);
                e.timeUntilRegen=0;CombatManager.damageWithoutKnockback(e,blow,BREAK_DAMAGE);
                reached.add(e);did.add(perfect?PERFECT:GUARDED);continue;
            }
            e.timeUntilRegen=0;
            if(!CombatManager.damageWithoutKnockback(e,blow,BREAK_DAMAGE))continue;
            p.onAttacking(e);feedback(p,e,BREAK_DAMAGE,toward(c,e));
            // thrown straight up (one stopped in a time stop, as time moves again), and staggered until the slam is over
            dev.sangwoo.celestialfall.engine.Launch.at(e,new Vec3d(0,BREAK_UP,0));e.fallDistance=0;
            CombatManager.stagger(e,now+RESTORE_AFTER+SLAM_LAG+SLAM_STAGGER);
            s.thrown.add(e);SPARES.put(e,new Spare(now+SPARED));
            reached.add(e);did.add(STRUCK);
        }
        send(world,p.getUuid(),p,s,BROKE,now,reached,did);
    }
    /**
     * Its right fist mends the ground: the pieces fly back into their places, and everyone the blow threw up (still in
     * reach of them, out of nobody's evasive) is slammed down with them, all they were moving with taken off.
     */
    private static void restore(ServerPlayerEntity p,Smash s,long now){
        s.restored=true;
        List<LivingEntity> slammed=new ArrayList<>();
        for(var e:s.thrown){
            if(!e.isAlive()||e.isRemoved()||e.getWorld()!=s.world||CombatManager.untouchable(e))continue;
            if(Math.hypot(e.getX()-s.center.x,e.getZ()-s.center.z)>SLAM_REACH)continue;
            dev.sangwoo.celestialfall.engine.Launch.at(e,new Vec3d(0,-SLAM_DOWN,0));e.fallDistance=0;
            slammed.add(e);
        }
        s.thrown.clear();s.thrown.addAll(slammed);
        List<Integer> did=new ArrayList<>();for(int i=0;i<slammed.size();i++)did.add(STRUCK);
        send(s.world,p.getUuid(),p,s,RESTORED,now,slammed,did);
    }
    /** Whom it slammed down strike the ground: SLAM_DAMAGE, a moment's stagger; spared the fall until they have stood on it again. */
    private static void slam(ServerPlayerEntity p,Smash s,long now){
        s.slammed=true;
        var blow=s.world.getDamageSources().playerAttack(p);
        for(var e:s.thrown){
            var sp=SPARES.get(e);if(sp!=null)sp.slammed=now;
            if(!e.isAlive()||e.isRemoved()||e.getWorld()!=s.world||CombatManager.untouchable(e))continue;
            e.fallDistance=0;e.timeUntilRegen=0;
            if(!CombatManager.damageWithoutKnockback(e,blow,SLAM_DAMAGE))continue;
            // (2.182.0) the blow's own velocity update (LivingEntity.damage schedules one) sends a player the server's copy of
            // them, which the slam set down at once and which stands on the ground by now, while their own client, the
            // slam come to it a tick or two later, may still be coming down: it stopped them in the air and they floated
            // down (the first multiplayer check, from 1.84 blocks). The slam goes with it again; on the ground it does nothing.
            if(e instanceof ServerPlayerEntity)dev.sangwoo.celestialfall.engine.Launch.at(e,new Vec3d(0,-SLAM_DOWN,0));
            p.onAttacking(e);feedback(p,e,SLAM_DAMAGE,toward(s.center,e));
            CombatManager.stagger(e,now+SLAM_STAGGER);
        }
        s.thrown.clear();
    }
    /** The way from where the ground broke to {@code e} (degrees, the game's: its damage number flies along it). */
    private static float toward(Vec3d c,LivingEntity e){
        double dx=e.getX()-c.x,dz=e.getZ()-c.z;
        return dx*dx+dz*dz<1e-6?0:(float)Math.toDegrees(Math.atan2(-dx,dz));
    }
    /** Its user's own damage number for its blow (as the server sends every hit's: KagenoManager.DAMAGE; held back in stopped time). */
    private static void feedback(ServerPlayerEntity p,LivingEntity e,float amount,float yaw){
        if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
            var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(yaw);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
        }
    }
    /**
     * Tells every player near its user or where the ground breaks (and its user, and whom it reached) of it: {@code whom}
     * the ones the blow reached or the mending slams down, {@code did} what it did to each.
     */
    private static void send(ServerWorld world,UUID user,ServerPlayerEntity p,Smash s,int type,long now,List<LivingEntity> whom,List<Integer> did){
        int n=whom==null?0:whom.size();
        for(var viewer:world.getPlayers()){
            boolean near=viewer==p||viewer.squaredDistanceTo(s.center)<128*128||p!=null&&viewer.squaredDistanceTo(p)<128*128;
            if(!near&&whom!=null)for(var e:whom)if(e==viewer){near=true;break;}
            if(!near||!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeUuid(user);b.writeIdentifier(world.getRegistryKey().getValue());
            b.writeLong(s.start);b.writeLong(now);b.writeFloat(s.yaw);
            b.writeDouble(s.center.x);b.writeDouble(s.center.y);b.writeDouble(s.center.z);
            // (its ready tick: none under /botand nocooldown, as Gold Experience's tree tells it, so the cooldown list shows no
            // box for it; the server still holds it to the one under way)
            b.writeLong(p!=null&&NoCooldownState.enabled(p)?0:s.ready);
            b.writeVarInt(n);
            for(int i=0;i<n;i++){b.writeVarInt(whom.get(i).getId());b.writeByte(did==null?STRUCK:did.get(i));}
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
}
