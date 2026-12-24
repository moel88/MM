package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.map.MapGate;
import java.util.ArrayList;
import java.util.HashMap;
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
import net.minecraft.network.PacketByteBuf;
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
 * Crazy Diamond's T, its blood (2.173.0, 2.174.0; CrazyDiamondRules has the user's words and the numbers). With the stand
 * out, T (the engine's input: Attacks.Skill, its presser's time with it) is one of three things, which the server decides:
 * <ul>
 * <li>the splash: its user flicks their blood from their hand at the one nearest in front of them, within five blocks of
 * their body's front (CrazyDiamondRules.splashLane), judged as it leaves the hand (SPLASH_LEAVES: where its presser saw
 * them then, GoldRewind). It flies to them (CrazyDiamondRules.splashFlight: the further, the later) and lands: a guard
 * takes it all (a perfect guard as every blow it takes). Else it deals SPLASH_DAMAGE, slows them SPLASH_SLOW for
 * SPLASH_SLOW_TICKS, covers their screen with blood (their client, BLIND_TICKS) and leaves the blood on them (a
 * {@link Mark}, BLOOD_TICKS). Its cooldown runs from its end; it is stopped short (its cooldown from then) if its user is
 * struck, staggered or incapacitated before it leaves the hand, or the stand goes in then (once it flies, nothing stops it).</li>
 * <li>the bottle: in the restoration mode (CrazyDiamondMode), with its user's blood on someone within SHARD_RANGE (the
 * nearest to where they look, bound to it), its user takes a glass bottle out of their coat and the stand smashes it at
 * BOTTLE_BREAK; its shards fall into its user's other hand, are wetted with the blood and tucked into the coat, and the
 * first is drawn out and thrown at BOTTLE_FIRST (stopped short before the smash as the splash is, its cooldown from then).</li>
 * <li>a throw: while shards are left, T at least SHARD_EVERY after the last throw has its user draw one more out of their
 * coat and throw it, leaving their hand THROW_LEAD on (CrazyDiamondRules.thrownFrom), SHARDS in all. Each {@link Shard}
 * flies to the blood it was wetted with: a curve (CrazyDiamondRules.shardAt) from the hand, bowed out along the way it was
 * thrown, to whom the blood is on as they are each tick, over its flight's ticks (CrazyDiamondRules.flight). A block in its
 * way stops it there; else it strikes them SHARD_DAMAGE (a guard takes it, as every blow).</li>
 * </ul>
 * The bottle is over (its cooldown from then) when its last shard leaves the hand (all thrown; it flies on and strikes), or
 * when its shards are left (they fall out of the coat): the blood dried on whom it is on, they are dead or gone, or the
 * stand is not there to mend it. While it is,
 * T is a throw whatever the mode. Everyone near hears of it all (crazy_diamond_blood_event_v1), and of the blood on whom it
 * is on (again every second, for those who come near later).
 */
public final class CrazyDiamondBlood {
    public static final Identifier EVENT=CelestialFall.id("crazy_diamond_blood_event_v1");
    /** Said by a server that takes Crazy Diamond's T (a receiver of nothing, as CrazyDiamondPunch.ENGINE): a client predicts T only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("crazy_diamond_t_v1");
    /**
     * The event's kinds: the splash begins, lands, is stopped short; the bottle begins (or is stopped short before its smash:
     * BOTTLE_STOPPED); a throw is pressed (the stand's flick), its shard leaves, strikes or is stopped; the bottle is over; the
     * blood on someone (or gone off them); a ready tick told again.
     */
    public static final int SPLASH=0,SPLASHED=1,SPLASH_STOPPED=2,BOTTLE=3,BOTTLE_STOPPED=4,THROW=5,THROWN=6,SHARD_HIT=7,BOTTLE_END=8,BLOOD=9,READY=10;
    /** What the splash did as it landed: met no one, a guard took it, it struck (the blood on them). */
    public static final int NOBODY=0,GUARDED=1,STRUCK=2;
    /** What a shard did: struck whom it flew at, a guard took it, a block stopped it, whom it flew at was gone. */
    public static final int HIT=0,BLOCKED=1,WALL=2,LOST=3;
    /** Why the bottle was over: its last shard thrown, the blood dried, whom it was on gone, the stand not there. */
    public static final int DONE=0,DRIED=1,GONE=2,PUT_AWAY=3;
    private static final int RATE=20;

    private static final class State {
        final ServerWorld world;
        /** Its player as it began (one the player list does not hold, a boss's or a stand-in's, is still theirs while it is there). */
        final ServerPlayerEntity player;
        long splash=Long.MIN_VALUE/4,splashReady;float yaw;boolean landed=true;long delta=-1;
        /** Whom the splash flies at (judged as it left the hand) and the tick it lands on them (MIN: it has not left the hand). */
        LivingEntity splashOn;long splashLands=Long.MIN_VALUE;
        /** The bottle: begun at {@code bottle} (MIN: none), open until it is over; bound to whom the blood is on. */
        long bottle=Long.MIN_VALUE/4,bottleReady;boolean open;LivingEntity target;Mark mark;
        /** Shards thrown, the tick the last throw counted from (its press; the first's as if pressed THROW_LEAD before it left), and a throw pressed waiting to leave (MIN: none). */
        int thrown;long lastPress=Long.MIN_VALUE/4,leaves=Long.MIN_VALUE;
        int window,presses;
        State(ServerPlayerEntity p){world=p.getServerWorld();player=p;}
        boolean splashing(long now){return now-splash<SPLASH_LENGTH;}
        boolean opening(long now){return open&&now<bottle+BOTTLE_FIRST;}
    }
    /**
     * A user's blood on someone, from {@code landed}: what a bottle's shards fly to; {@code side}, where on them it landed
     * (degrees from where they faced to where it came from: 0 their front, 90 their right, 180 their back), so that all
     * who see them draw it on the same side.
     */
    private static final class Mark {
        final UUID user;final LivingEntity target;final ServerWorld world;final long landed;final float side;
        /** Wiped off at once (wipe): off from then, whatever its time. */
        boolean wiped;
        Mark(UUID user,LivingEntity target,ServerWorld world,long landed,float side){this.user=user;this.target=target;this.world=world;this.landed=landed;this.side=side;}
        boolean on(long now){return !wiped&&CrazyDiamondRules.bloodied(now,landed);}
    }
    /** A shard in flight: from where it hung, bowed through {@code bend}, to whom the blood is on, over {@code ticks}. */
    private static final class Shard {
        final UUID user;final int k;final LivingEntity target;final ServerWorld world;final long left;final int ticks;final double[] from,bend;
        double[] last;
        Shard(UUID user,int k,LivingEntity target,ServerWorld world,long left,int ticks,double[] from,double[] bend){
            this.user=user;this.k=k;this.target=target;this.world=world;this.left=left;this.ticks=ticks;this.from=from;this.bend=bend;last=from.clone();
        }
    }
    private static final Map<UUID,State> STATES=new HashMap<>();
    private static final List<Mark> MARKS=new ArrayList<>();
    private static final List<Shard> SHARDS_FLYING=new ArrayList<>();
    private CrazyDiamondBlood(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(CrazyDiamondBlood::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->STATES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{STATES.clear();MARKS.clear();SHARDS_FLYING.clear();});
    }
    private static State state(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new State(p);STATES.put(p.getUuid(),s);}
        return s;
    }
    /** Whether T has its user doing something now (the splash until it lands, the bottle taken out, smashed and its shards tucked away until the first is thrown, a throw drawn out until it leaves the hand): nothing else is theirs to do meanwhile. */
    public static boolean busy(PlayerEntity p){
        var s=p==null?null:STATES.get(p.getUuid());if(s==null||s.world!=p.getWorld())return false;
        long now=p.getWorld().getTime();
        return s.splashing(now)&&!s.landed||s.opening(now)||s.leaves!=Long.MIN_VALUE;
    }
    /** Whether this player's bottle is open now (shards left, or in flight): T throws. */
    public static boolean open(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.open;}
    /** The ticks this player's splash and bottle are ready again (0 if they have not used them). */
    public static long splashReady(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.splashReady;}
    public static long bottleReady(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.bottleReady;}
    /** For the checks: how many of this player's shards have been thrown, and how many fly now. */
    public static int thrown(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.thrown;}
    public static int flying(PlayerEntity p){int n=0;for(var f:SHARDS_FLYING)if(f.user.equals(p.getUuid()))n++;return n;}
    /** Whether {@code user}'s blood is on {@code e} now. */
    public static boolean bloodied(PlayerEntity user,LivingEntity e){
        long now=e.getWorld().getTime();
        for(var m:MARKS)if(m.target==e&&m.user.equals(user.getUuid())&&m.on(now))return true;
        return false;
    }
    /**
     * The blood on {@code e} is gone at once, whoever's it is (a training dummy reset as new, TrainingDummyEntity.resetTraining):
     * the next tick everyone near hears it is off them, and a bottle bound to it ends as if it dried.
     */
    public static void wipe(LivingEntity e){for(var m:MARKS)if(m.target==e)m.wiped=true;}
    /** This player's stand is not Crazy Diamond (StandManager): its cooldowns are gone (its bottle, if open, is over: StandManager's tick ends it). */
    public static void forget(PlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null){s.splashReady=0;s.bottleReady=0;}}
    /** The splash coming for the bosses' reading of it: {start, the tick it lands (before it leaves the hand: the soonest it can), yaw as bits}, or null (none, or landed). */
    public static long[] coming(PlayerEntity p){
        var s=p==null?null:STATES.get(p.getUuid());
        if(s==null||s.world!=p.getWorld()||s.landed||!s.splashing(p.getWorld().getTime()))return null;
        return new long[]{s.splash,s.splashLands!=Long.MIN_VALUE?s.splashLands:s.splash+SPLASH_LEAVES+1,Float.floatToIntBits(s.yaw)};
    }

    /** The shard flying at {@code e} that strikes soonest, for the bosses' reading of it: {its user, the tick it left, the tick it strikes}, or null (none). */
    public static Object[] shardComing(LivingEntity e){
        Shard best=null;
        for(var f:SHARDS_FLYING)if(f.target==e&&(best==null||f.left+f.ticks<best.left+best.ticks))best=f;
        if(best==null)return null;
        var s=STATES.get(best.user);
        if(s==null||s.player.isRemoved())return null;
        return new Object[]{s.player,best.left,best.left+best.ticks};
    }

    /** T on the combat engine (engine.Attacks.Skill): pressed with its presser's time, taken as it comes. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.T&&StandManager.crazyDiamond(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){return pressed(p,pressed);}
    };
    /** T pressed at {@code pressed} on its presser's clock (negative: none), counted against RATE. Returns whether something began. */
    static boolean pressed(ServerPlayerEntity p,long pressed){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,pressed);
    }
    /** T: a throw while the bottle is open, else the bottle in the restoration mode with its user's blood on someone, else the splash. Returns whether it began. */
    public static boolean request(ServerPlayerEntity p,long pressed){
        if(!CrazyDiamondPunch.punches(p)||p.isSleeping()||p.hasVehicle()||CombatManager.cinematic(p))return false;
        var s=state(p);long now=p.getWorld().getTime();boolean free=NoCooldownState.enabled(p);
        if(busy(p)||CombatManager.busy(p)||StarPlatinumRush.rushing(p)||CrazyDiamondPunch.punching(p)||CrazyDiamondPunch.restoring(p)||CrazyDiamondBeatdown.opening(p))return false;
        if(s.open)return throwShard(p,s,now);
        if(CrazyDiamondMode.on(p)&&(free||now>=s.bottleReady)){
            var m=aimed(p,now);
            if(m!=null)return openBottle(p,s,m,now);
        }
        if(s.splashing(now)||now<s.splashReady&&!free)return false;
        s.splash=now;s.yaw=MathHelper.wrapDegrees(p.getYaw());s.landed=false;s.splashOn=null;s.splashLands=Long.MIN_VALUE;s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        s.splashReady=free?now+SPLASH_LENGTH:CrazyDiamondRules.splashReady(now+SPLASH_LENGTH);
        CrazyDiamondAttack.yieldTo(p);
        send(p,s,SPLASH,null,NOBODY);
        return true;
    }
    /** The live mark of this player's blood nearest to where they look (within SHARD_RANGE), or null. */
    private static Mark aimed(ServerPlayerEntity p,long now){
        var look=p.getRotationVec(1);var eye=p.getEyePos();Mark best=null;double bestDot=-2;
        for(var m:MARKS){
            if(!m.user.equals(p.getUuid())||!m.on(now)||m.world!=p.getServerWorld()||!takes(m.target)||m.target.distanceTo(p)>SHARD_RANGE)continue;
            var d=m.target.getPos().add(0,m.target.getHeight()*.6,0).subtract(eye);double len=d.length();
            double dot=len<1e-6?1:d.dotProduct(look)/len;
            if(dot>bestDot){bestDot=dot;best=m;}
        }
        return best;
    }
    /** Whether a shard can still go to {@code e}: alive, there, on the map, not a spectator nor in their vanilla mode. */
    private static boolean takes(LivingEntity e){
        return e.isAlive()&&!e.isRemoved()&&MapGate.enabled(e.getWorld())&&!e.isSpectator()&&!(e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q));
    }
    private static boolean openBottle(ServerPlayerEntity p,State s,Mark m,long now){
        s.bottle=now;s.open=true;s.target=m.target;s.mark=m;s.thrown=0;s.lastPress=now+BOTTLE_FIRST-THROW_LEAD;s.leaves=now+BOTTLE_FIRST;
        s.yaw=MathHelper.wrapDegrees(p.getYaw());
        CrazyDiamondAttack.yieldTo(p);
        send(p,s,BOTTLE,s.target,NOBODY);
        return true;
    }
    private static boolean throwShard(ServerPlayerEntity p,State s,long now){
        if(s.leaves!=Long.MIN_VALUE||s.opening(now)||!mayThrow(s.thrown,now,s.lastPress))return false;
        if(s.target==null||!takes(s.target)||s.target.getWorld()!=s.world||s.target.distanceTo(p)>SHARD_RANGE)return false;
        s.lastPress=now;s.leaves=now+THROW_LEAD;
        sendThrow(p,s,THROW,s.thrown,now);
        return true;
    }

    private static void tick(MinecraftServer server){
        for(var e:new ArrayList<>(STATES.entrySet())){
            var p=server.getPlayerManager().getPlayer(e.getKey());var s=e.getValue();
            if(p==null&&!s.player.isRemoved())p=s.player;
            if(p==null||p.getServerWorld()!=s.world){if(s.open)endBottle(server,e.getKey(),s,s.world.getTime(),GONE);STATES.remove(e.getKey());continue;}
            long now=p.getWorld().getTime();
            if(!s.landed&&s.splashing(now)){
                if(now<s.splash+SPLASH_LEAVES){
                    if(!CrazyDiamondPunch.punches(p)||HitStun.stunned(p)||CombatManager.actionLocked(p))stopSplash(p,s,now);
                }else{
                    // it leaves the hand: whom it is for judged, its flight begun; then it lands
                    if(s.splashLands==Long.MIN_VALUE)release(p,s,now);
                    if(!s.landed&&now>=s.splashLands)splashLands(p,s,now);
                }
            }
            if(s.open)bottle(p,s,now);
        }
        for(var it=SHARDS_FLYING.iterator();it.hasNext();){var f=it.next();if(fly(server,f))it.remove();}
        // the blood dries off them (or they are gone): everyone near hears it is off them
        for(var it=MARKS.iterator();it.hasNext();){
            var m=it.next();long now=m.world.getTime();
            if(!m.on(now)||!m.target.isAlive()||m.target.isRemoved()||m.target.getWorld()!=m.world){it.remove();blood(server,m,false);continue;}
            if((now-m.landed)%20==0)blood(server,m,true);
        }
    }
    /** Stopped short before it lands: its cooldown runs from now. */
    private static void stopSplash(ServerPlayerEntity p,State s,long now){
        s.splash=Long.MIN_VALUE/4;s.landed=true;s.splashReady=NoCooldownState.enabled(p)?now:CrazyDiamondRules.splashReady(now);
        send(p,s,SPLASH_STOPPED,null,NOBODY);
    }
    /** A blow landed on this player: their splash not yet out of their hand is stopped short, and their bottle not yet smashed (HitStun.attackerDamaged). */
    public static void struck(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());if(s==null||s.world!=p.getServerWorld())return;long now=p.getWorld().getTime();
        if(!s.landed&&s.splashing(now)&&now<s.splash+SPLASH_LEAVES)stopSplash(p,s,now);
        if(s.open&&now<s.bottle+BOTTLE_BREAK)stopBottle(p,s,now);
    }
    /** The bottle stopped short before the stand smashes it: nothing of it, its cooldown from now. */
    private static void stopBottle(ServerPlayerEntity p,State s,long now){
        s.open=false;s.leaves=Long.MIN_VALUE;s.target=null;s.mark=null;
        s.bottleReady=NoCooldownState.enabled(p)?now:CrazyDiamondRules.bottleReady(now);
        send(p,s,BOTTLE_STOPPED,null,NOBODY);
    }
    /** Whom the splash is for, and how far ahead of its user's feet their near side was as it left the hand. */
    private record Aim(LivingEntity e,double near){}
    /** The one nearest in front of its user within the splash's reach, in sight, or null: by where they stood at {@code then} (GoldRewind; now: as they stand). */
    private static Aim first(ServerPlayerEntity p,State s,long then){
        var world=p.getServerWorld();long now=world.getTime();Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(SPLASH_REACH+3+GoldRewind.grow(then,now)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=GoldRewind.feet(e,then,now).subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!splashLane(ahead,d.dotProduct(right),d.y,half,e.getHeight())||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first==null?null:new Aim(first,best);
    }
    /** The blood leaves the hand: whom it is for (where its presser saw them), and the tick it lands on them (the further, the later); no one in its reach, it is over. */
    private static void release(ServerPlayerEntity p,State s,long now){
        var aim=first(p,s,GoldRewind.then(now,s.delta));
        if(aim==null){s.landed=true;s.splashLands=now;send(p,s,SPLASHED,null,NOBODY);return;}
        s.splashOn=aim.e();s.splashLands=now+CrazyDiamondRules.splashFlight(aim.near());
    }
    /** The splash lands on whom it flew at (still there, not gone off far): a guard takes it all; else its damage, the slow, and the blood on them. */
    private static void splashLands(ServerPlayerEntity p,State s,long now){
        s.landed=true;
        var world=p.getServerWorld();var e=s.splashOn;s.splashOn=null;
        if(e==null||!e.isAlive()||e.isRemoved()||e.getWorld()!=world||e.isSpectator()
            ||Math.hypot(e.getX()-p.getX(),e.getZ()-p.getZ())>CrazyDiamondRules.SPLASH_HOLDS+e.getWidth()*.5){send(p,s,SPLASHED,null,NOBODY);return;}
        // a guard takes it all (CombatManager.block, a perfect guard as every blow it takes); nothing taken by one evading either
        boolean guarded=CombatManager.guardTakes(e,p.getPos(),false);
        e.timeUntilRegen=0;
        boolean took=CombatManager.damageWithoutKnockback(e,world.getDamageSources().playerAttack(p),SPLASH_DAMAGE);
        if(!took){send(p,s,SPLASHED,e,guarded?GUARDED:NOBODY);return;}
        p.onAttacking(e);feedback(p,e,SPLASH_DAMAGE,s.yaw);
        CombatManager.slow(e,SPLASH_SLOW_TICKS,SPLASH_SLOW);
        // the blood on them (this user's, one at a time on each: a new splash dries the old)
        MARKS.removeIf(m->m.target==e&&m.user.equals(p.getUuid()));
        // where on them it lands: from where they face (a player's body is drawn facing where they look on the map:
        // CombatClient) to where it came from
        float face=e instanceof PlayerEntity?e.getYaw():e.bodyYaw;
        var mark=new Mark(p.getUuid(),e,world,now,MathHelper.wrapDegrees(s.yaw+180-face));MARKS.add(mark);
        send(p,s,SPLASHED,e,STRUCK);
        blood(world.getServer(),mark,true);
    }
    /**
     * Its user's own damage number for its blow (as the server sends every hit's: KagenoManager.DAMAGE; held back in
     * stopped time), without the hit's blood streak (its last byte): T's blood is its own (the first real-game look had
     * the streak run on through whom it struck past the splash's own blood, a long red needle).
     */
    private static void feedback(ServerPlayerEntity p,LivingEntity e,float amount,float yaw){
        if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
            var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(yaw);b.writeBoolean(false);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
        }
    }

    /** The bottle this tick: its shards leave as their throws come due; it is over if its shards are spent, or left fallen. */
    private static void bottle(ServerPlayerEntity p,State s,long now){
        boolean flying=false;for(var f:SHARDS_FLYING)if(f.user.equals(p.getUuid()))flying=true;
        if(!CrazyDiamondPunch.punches(p)){
            // before the smash it is stopped short; after, its shards fall
            if(now<s.bottle+BOTTLE_BREAK)stopBottle(p,s,now);else if(!flying||s.thrown<SHARDS)endBottle(p.getServer(),p.getUuid(),s,now,PUT_AWAY);
            return;
        }
        if(now<s.bottle+BOTTLE_BREAK&&(HitStun.stunned(p)||CombatManager.actionLocked(p))){stopBottle(p,s,now);return;}
        var e=s.target;
        boolean gone=e==null||!takes(e)||e.getWorld()!=s.world;
        boolean dried=s.mark==null||!s.mark.on(now);
        if(s.thrown<SHARDS&&(gone||dried)){
            if(now>=s.bottle+BOTTLE_BREAK||!flying){endBottle(p.getServer(),p.getUuid(),s,Math.max(now,s.bottle+BOTTLE_BREAK),gone?GONE:DRIED);return;}
        }
        if(s.leaves!=Long.MIN_VALUE&&now>=s.leaves){
            s.leaves=Long.MIN_VALUE;
            if(!gone&&!dried&&e.distanceTo(p)<=SHARD_RANGE+4)launch(p,s,now);
        }
        if(s.thrown>=SHARDS&&!flying&&s.leaves==Long.MIN_VALUE)endBottle(p.getServer(),p.getUuid(),s,now,DONE);
    }
    /** The {@code s.thrown}th shard leaves its user's throwing hand (2.174.0: drawn out of the coat and thrown), for whom the blood is on. */
    private static void launch(ServerPlayerEntity p,State s,long now){
        int k=s.thrown++;var e=s.target;
        double[] from=CrazyDiamondRules.thrownFrom(p.getX(),p.getY(),p.getZ(),p.getYaw(),p.getMainArm()!=net.minecraft.util.Arm.LEFT),to=chest(e);
        double[] out=CrazyDiamondRules.thrownOut(p.getYaw(),k);
        double[] bend=CrazyDiamondRules.bend(from,to,out);
        double far=Math.sqrt(sq(to[0]-from[0])+sq(to[1]-from[1])+sq(to[2]-from[2]));
        var f=new Shard(p.getUuid(),k,e,s.world,now,flight(far),from,bend);
        SHARDS_FLYING.add(f);
        sendShard(p.getServer(),f,THROWN,HIT,null);
    }
    private static double[] chest(LivingEntity e){return new double[]{e.getX(),e.getY()+e.getHeight()*.62,e.getZ()};}
    private static double sq(double v){return v*v;}
    /** A shard in flight this tick: a block in its way stops it; at its flight's end it strikes whom it flew at. Returns whether it is done. */
    private static boolean fly(MinecraftServer server,Shard f){
        long now=f.world.getTime();int n=(int)(now-f.left);if(n<=0)return false;
        var e=f.target;
        if(!takes(e)||e.getWorld()!=f.world){sendShard(server,f,SHARD_HIT,LOST,f.last);return true;}
        double u=Math.min(1,n/(double)f.ticks);
        double[] at=shardAt(f.from,f.bend,chest(e),u);
        Vec3d a=new Vec3d(f.last[0],f.last[1],f.last[2]),b=new Vec3d(at[0],at[1],at[2]);
        var user=server.getPlayerManager().getPlayer(f.user);
        var hit=f.world.raycast(new RaycastContext(a,b,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,user==null?e:user));
        // the blood's own body takes it: a block in its way (not in whom it flies at) stops it there
        if(hit.getType()==HitResult.Type.BLOCK&&!e.getBoundingBox().expand(.3).contains(hit.getPos())){
            var w=hit.getPos();sendShard(server,f,SHARD_HIT,WALL,new double[]{w.x,w.y,w.z});return true;
        }
        f.last=at;
        // (2.241.0) at one whose King Crimson is at its heavy blows it breaks on the fists, short of the body
        if(n<f.ticks&&!KingCrimsonHeavy.meets(e,user,b))return false;
        // its flight over: it strikes them (a guard takes it, as every blow)
        if(user==null||!user.isAlive()){sendShard(server,f,SHARD_HIT,LOST,at);return true;}
        e.timeUntilRegen=0;
        boolean took=CombatManager.damageWithoutKnockback(e,f.world.getDamageSources().playerAttack(user),SHARD_DAMAGE);
        if(took){user.onAttacking(e);feedback(user,e,SHARD_DAMAGE,(float)Math.toDegrees(Math.atan2(-(at[0]-a.x),at[2]-a.z)));}
        sendShard(server,f,SHARD_HIT,took?HIT:BLOCKED,at);
        return true;
    }
    /** The bottle is over at {@code end}: its shards left fall, its cooldown from then. */
    private static void endBottle(MinecraftServer server,UUID id,State s,long end,int why){
        s.open=false;s.leaves=Long.MIN_VALUE;
        var p=server==null?null:server.getPlayerManager().getPlayer(id);
        s.bottleReady=p!=null&&NoCooldownState.enabled(p)?end:CrazyDiamondRules.bottleReady(end);
        if(p!=null)sendEnd(p,s,why);
        s.target=null;s.mark=null;
    }

    // ───────────────────────────── the news ─────────────────────────────

    private static PacketByteBuf head(int type,UUID user,ServerWorld world){
        var b=PacketByteBufs.create();b.writeByte(type);b.writeUuid(user);b.writeIdentifier(world.getRegistryKey().getValue());return b;
    }
    private static boolean near(ServerPlayerEntity viewer,ServerPlayerEntity p,LivingEntity other){
        return viewer==p||viewer==other||viewer.squaredDistanceTo(p)<128*128||other!=null&&viewer.squaredDistanceTo(other)<128*128;
    }
    /** The splash or the bottle begun, landed, stopped: its start, now, its way, its ready ticks, whom it landed on (or the bottle is for) and what it did. */
    private static void send(ServerPlayerEntity p,State s,int type,LivingEntity e,int did){
        var world=p.getServerWorld();long now=world.getTime();
        boolean bottle=type==BOTTLE||type==BOTTLE_STOPPED;
        for(var viewer:world.getPlayers()){
            if(!near(viewer,p,e)||!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=head(type,p.getUuid(),world);
            b.writeLong(bottle?s.bottle:s.splash);b.writeLong(now);b.writeFloat(s.yaw);
            b.writeLong(s.splashReady);b.writeLong(s.bottleReady);
            b.writeInt(e==null?-1:e.getId());b.writeByte(did);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    /** A throw pressed: the {@code k}th shard, pressed at {@code pressed}, leaving THROW_LEAD on. */
    private static void sendThrow(ServerPlayerEntity p,State s,int type,int k,long pressed){
        var world=p.getServerWorld();
        for(var viewer:world.getPlayers()){
            if(!near(viewer,p,s.target)||!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=head(type,p.getUuid(),world);
            b.writeLong(s.bottle);b.writeLong(pressed);b.writeVarInt(k);b.writeInt(s.target==null?-1:s.target.getId());
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    /** A shard left, struck or was stopped: which, whom it flies at, when it left and its flight, its way (where it left, its bend), and where it ended. */
    private static void sendShard(MinecraftServer server,Shard f,int type,int did,double[] at){
        var user=server.getPlayerManager().getPlayer(f.user);long now=f.world.getTime();
        for(var viewer:f.world.getPlayers()){
            boolean near=viewer==user||viewer==f.target||viewer.squaredDistanceTo(f.target)<128*128||user!=null&&viewer.squaredDistanceTo(user)<128*128;
            if(!near||!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=head(type,f.user,f.world);
            b.writeVarInt(f.k);b.writeInt(f.target.getId());b.writeLong(f.left);b.writeLong(now);b.writeVarInt(f.ticks);
            for(double v:f.from)b.writeDouble(v);for(double v:f.bend)b.writeDouble(v);
            b.writeByte(did);
            b.writeDouble(at==null?Double.NaN:at[0]);b.writeDouble(at==null?Double.NaN:at[1]);b.writeDouble(at==null?Double.NaN:at[2]);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    /** The bottle over: why, and its ready tick. */
    private static void sendEnd(ServerPlayerEntity p,State s,int why){
        var world=p.getServerWorld();long now=world.getTime();
        for(var viewer:world.getPlayers()){
            if(!near(viewer,p,s.target)||!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=head(BOTTLE_END,p.getUuid(),world);
            b.writeLong(s.bottle);b.writeLong(now);b.writeByte(why);b.writeLong(s.bottleReady);b.writeVarInt(s.thrown);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    /** The blood on someone (when it landed, and on which side of them), or gone off them: to everyone near them. */
    private static void blood(MinecraftServer server,Mark m,boolean on){
        for(var viewer:m.world.getPlayers()){
            if(viewer.squaredDistanceTo(m.target)>128*128&&!viewer.getUuid().equals(m.user)||!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=head(BLOOD,m.user,m.world);
            b.writeInt(m.target.getId());b.writeLong(on?m.landed:Long.MIN_VALUE);b.writeLong(m.world.getTime());b.writeFloat(m.side);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
}
