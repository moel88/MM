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
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.mob.MobEntity;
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
import static dev.sangwoo.celestialfall.stand.CrazyDiamondRules.*;

/**
 * Crazy Diamond's R, the blow that comes back (2.171.0; CrazyDiamondRules has the user's words and the numbers). (2.172.0)
 * Its restoration mode (Y, CrazyDiamondMode) makes three of it: off, R is the strong punch, which leaves a piece of the
 * floor in whom it struck and nothing more (the piece waits there WINDOW ticks, then falls out of them); on, R calls a
 * piece of its strong punch's back while it waits ({@link #restore}: the restoring light at once or at the soonest, the
 * pull RESTORE_LEAD after, whatever its cooldown), or else it is the heal punch (the same punch, PUNCH_HEAL to the first
 * one in its way, nothing else). What follows was 2.171.0's R, which pulled them back by itself. With
 * the stand out, R (the engine's input: Attacks.Skill, its presser's time with it) makes it wind up and drive one heavy
 * punch into the first one in its way, PUNCH_CONTACT ticks on, the way its user faced as it began (judged where its
 * presser saw them, GoldRewind). A perfect guard takes it all, as every blow a guard takes (CombatManager.block). A guard
 * up takes the rest of it: PUNCH_GUARDED goes through (a harm no guard stops, {@link #THROUGH}) and they fly off along
 * it, and that is all. No guard up, it deals PUNCH_DAMAGE and throws them off along it (FLING) with a piece of the floor
 * they stood on stuck in them; PULL_AFTER ticks on Crazy Diamond mends the floor and the piece flies back into its
 * place, dragging them home with it to where they were struck over PULL_TICKS ticks (CrazyDiamondRules.pullAt): a
 * player's own client moves them there (client/stand/DiamondPunch.drive, as Star Platinum's inhale drags them), the
 * server anything else. Pulled, they are held (no skill, attack, guard, dash nor evasive: {@link #held}); home, they are
 * let go, with no stagger. The piece falls out of them and nothing pulls them back if, as it would, they are dead,
 * gone, away in another world, riding, too far off (PULL_RANGE), held where they are by something else (a cutscene,
 * stopped time: XCharaPull.caught), or the stand that struck them is not there to mend it (its user gone, or its stand
 * put away).
 * <p>
 * Its user walks freely through the punch; their stand is struck short before it lands if they are struck, staggered or
 * incapacitated, or the stand goes in. It is not thrown while its rush is on, nor its rush while it is. Its cooldown runs
 * from its end (2.44.0's rule): the punch over, or the one it struck back home (or the piece fallen out of them), or
 * where it was stopped short. Everyone near hears of it (crazy_diamond_punch_event_v1): the punch, where it landed and
 * what it did, the pull and its end.
 */
public final class CrazyDiamondPunch {
    public static final Identifier EVENT=CelestialFall.id("crazy_diamond_punch_event_v1");
    /**
     * Said by a server that takes Crazy Diamond's R (a receiver of nothing, as GoldExperienceOverdrive.ENGINE): a client
     * predicts the punch only with one that does (a 2.170 server would turn every press down).
     */
    public static final Identifier ENGINE=CelestialFall.id("crazy_diamond_r_v1");
    /**
     * The event's kinds: the punch begins, lands, is stopped short, or only its ready tick is told again (the one it
     * struck home, or the piece fallen out of them); the one it struck is pulled back, is home, the piece fell out of them.
     */
    public static final int PUNCH=0,LANDED=1,STOPPED=2,PULL=3,HOME=4,DROPPED=5,READY=6;
    /** (2.172.0) R in the restoration mode called the piece back: the restoring light from the call (the tick at the word's end), the pull RESTORE_LEAD after. */
    public static final int CALLED=7;
    /**
     * What it did as it landed: met no one (or nothing got through), a perfect guard took it, it went through a guard
     * (thrown), it struck (thrown, a piece of the floor in them); (2.172.0) the heal punch healed them.
     */
    public static final int NOBODY=0,PERFECT=1,GUARDED=2,STRUCK=3,HEALED=4;
    /** The harm that goes through a guard (bypasses_shield; its death message the game's for a player's blow). */
    public static final RegistryKey<DamageType> THROUGH=RegistryKey.of(RegistryKeys.DAMAGE_TYPE,CelestialFall.id("crazy_diamond_through"));
    private static final int RATE=20;
    private static final class Punch {
        final ServerWorld world;long start=Long.MIN_VALUE/4,ready;float yaw;boolean landed=true;int window,presses;
        /** (2.172.0) Whether it is the heal punch (R in the restoration mode, nothing of the floor's waiting to be called back). */
        boolean heal;
        /** The press's delta (engine.Rewind.delta; negative: untimed): whom it lands on is judged where its presser saw them. */
        long delta=-1;
        Punch(ServerPlayerEntity p){world=p.getServerWorld();}
        boolean flying(long now){return now-start<PUNCH_LENGTH;}
    }
    /**
     * A piece of the floor stuck in whom the punch struck: (2.172.0) it waits there WINDOW ticks for R in the restoration
     * mode to call it back, and pulls them home RESTORE_LEAD after the call.
     */
    private static final class Piece {
        final UUID user;final LivingEntity target;final ServerWorld world;final Vec3d home;final long struck;
        /** Where they were as it began to pull them, and the tick it began (MIN_VALUE: not yet). */
        Vec3d from;long pulled=Long.MIN_VALUE;
        /** (2.172.0) The tick the restoring light comes for it (R in the restoration mode; MIN_VALUE: not called). */
        long called=Long.MIN_VALUE;
        Piece(UUID user,LivingEntity target,ServerWorld world,Vec3d home,long struck){this.user=user;this.target=target;this.world=world;this.home=home;this.struck=struck;}
        boolean isCalled(){return called!=Long.MIN_VALUE;}
        long pulls(){return isCalled()?pullBegins(called):Long.MAX_VALUE;}
        boolean pulling(long now){return pulled!=Long.MIN_VALUE&&now>=pulled&&now<pulled+PULL_TICKS;}
    }
    private static final Map<UUID,Punch> PUNCHES=new HashMap<>();
    /** The pieces stuck in whom the punches struck, by whom they are in (one at a time: a new one takes the old one's place). */
    private static final Map<UUID,Piece> PIECES=new HashMap<>();
    private CrazyDiamondPunch(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(CrazyDiamondPunch::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->PUNCHES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{PUNCHES.clear();PIECES.clear();});
    }
    /** Whether R is this player's punch: Crazy Diamond's user with it out, alive, on the map. */
    public static boolean punches(PlayerEntity p){
        return p!=null&&MapGate.enabled(p.getWorld())&&StandManager.crazyDiamond(p)&&((StandHolder)p).botand$isStandOut()&&p.isAlive()&&!p.isSpectator();
    }
    private static Punch state(ServerPlayerEntity p){
        var s=PUNCHES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Punch(p);PUNCHES.put(p.getUuid(),s);}
        return s;
    }
    /** Whether this player's stand is throwing the punch now. */
    public static boolean punching(PlayerEntity p){var s=p==null?null:PUNCHES.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.flying(p.getWorld().getTime());}
    /** (2.172.0) Whether this player's stand is winding up its punch now (thrown, not yet landed): its kind (strong or heal) was set as it began. */
    public static boolean winding(PlayerEntity p){var s=p==null?null:PUNCHES.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&!s.landed&&s.flying(p.getWorld().getTime());}
    /** (2.172.0) Whether this player's stand is calling a piece of the floor back now (from R's press until whom it pulls is home). */
    public static boolean restoring(PlayerEntity p){
        if(p==null||PIECES.isEmpty())return false;
        for(var c:PIECES.values())if(c.user.equals(p.getUuid())&&c.isCalled())return true;
        return false;
    }
    /** (2.172.0) The piece of this player's strong punch still waiting to be called back at {@code now} (the latest struck), or null. */
    private static Piece waiting(ServerPlayerEntity p,long now){
        Piece best=null;
        for(var c:PIECES.values())if(c.user.equals(p.getUuid())&&!c.isCalled()&&c.world==p.getServerWorld()&&waits(now,c.struck)&&(best==null||c.struck>best.struck))best=c;
        return best;
    }
    /** The punch in flight for the bosses' reading of it: {start, the tick it lands, yaw as bits}, or null (none, or landed). */
    public static long[] coming(PlayerEntity p){
        var s=p==null?null:PUNCHES.get(p.getUuid());
        // (2.172.0: the heal punch is no threat)
        return s==null||s.world!=p.getWorld()||s.heal||s.landed||!s.flying(p.getWorld().getTime())?null:new long[]{s.start,s.start+PUNCH_CONTACT,Float.floatToIntBits(s.yaw)};
    }
    /** The tick this player's punch is ready again (0 if they have not thrown it). */
    public static long ready(PlayerEntity p){var s=PUNCHES.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not Crazy Diamond (StandManager): its cooldown is gone. */
    public static void forget(PlayerEntity p){var s=PUNCHES.get(p.getUuid());if(s!=null)s.ready=0;}
    /** Whether a piece of the floor is pulling {@code e} home now: they can do nothing but be pulled (CombatManager). */
    public static boolean held(LivingEntity e){
        if(e==null||PIECES.isEmpty()||e.getWorld().isClient)return false;
        var c=PIECES.get(e.getUuid());return c!=null&&c.target==e&&c.pulling(e.getWorld().getTime());
    }

    /** The punch on the combat engine (engine.Attacks.Skill): R pressed with its presser's time, taken as it comes. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.R&&StandManager.crazyDiamond(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){return pressed(p,pressed);}
    };
    /** R pressed at {@code pressed} on its presser's clock (negative: none), counted against RATE. Returns whether the punch began. */
    static boolean pressed(ServerPlayerEntity p,long pressed){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,pressed);
    }
    /**
     * R: the punch starts now if it may (pressed at {@code pressed} on its presser's clock; negative: none). (2.172.0) In
     * the restoration mode a piece of its strong punch's waiting in someone is called back instead (whatever its cooldown),
     * and with none the punch is the heal punch. Returns whether it did.
     */
    public static boolean request(ServerPlayerEntity p,long pressed){
        if(!punches(p)||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p)||StarPlatinumRush.rushing(p)||restoring(p)||CrazyDiamondBeatdown.opening(p))return false;
        var s=state(p);long now=p.getWorld().getTime();boolean free=NoCooldownState.enabled(p);
        boolean heal=CrazyDiamondMode.on(p);
        if(heal){var c=waiting(p,now);if(c!=null)return restore(p,c,now);}
        if(s.flying(now)||now<s.ready&&!free)return false;
        s.start=now;s.yaw=MathHelper.wrapDegrees(p.getYaw());s.landed=false;s.heal=heal;s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        s.ready=free?now+PUNCH_LENGTH:punchReady(now+PUNCH_LENGTH);
        // (2.184.0) its basic attack's punch in flight gives way to it
        CrazyDiamondAttack.yieldTo(p);
        send(p,s,PUNCH,null,NOBODY,null);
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
        for(var e:new ArrayList<>(PIECES.entrySet()))piece(server,e.getKey(),e.getValue());
    }
    /** Stopped short before it lands: its cooldown runs from now. */
    private static void stop(ServerPlayerEntity p,Punch s,long now){
        s.start=Long.MIN_VALUE/4;s.landed=true;s.ready=NoCooldownState.enabled(p)?now:punchReady(now);
        send(p,s,STOPPED,null,NOBODY,null);
    }
    /** A blow landed on this player: their stand's punch not yet landed is stopped short (HitStun.attackerDamaged, as Star Platinum's and Gold Experience's). */
    public static void struck(ServerPlayerEntity p){
        var s=PUNCHES.get(p.getUuid());long now=p.getWorld().getTime();
        if(s==null||s.world!=p.getServerWorld()||s.landed||!s.flying(now))return;
        stop(p,s,now);
    }
    /**
     * R in the restoration mode while a piece of its strong punch waits in someone (2.172.0): the restoring light comes at
     * once (or at the soonest after the blow, CALL_SOONEST), and RESTORE_LEAD after it the piece pulls them home. Not if
     * they cannot be pulled now (dead, gone, riding, held by something else, too far off): the piece waits on.
     */
    private static boolean restore(ServerPlayerEntity p,Piece c,long now){
        var e=c.target;
        if(!e.isAlive()||e.isRemoved()||e.getWorld()!=c.world||e.hasVehicle()||dev.sangwoo.celestialfall.xchara.XCharaPull.caught(e)||e.getPos().distanceTo(c.home)>PULL_RANGE)return false;
        c.called=callAt(now,c.struck);
        CrazyDiamondAttack.yieldTo(p);
        tell(p.getServer(),c,CALLED,now);
        return true;
    }
    /** The first one in the punch's way (the nearest, to its near side), in sight, or null: by where they stood at {@code then} (GoldRewind; now: as they stand). */
    private static LivingEntity first(ServerPlayerEntity p,Punch s,long then){
        var world=p.getServerWorld();long now=world.getTime();Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StarPlatinumRules.REACH_BIG+2+GoldRewind.grow(then,now)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=GoldRewind.feet(e,then,now).subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!punchLane(ahead,d.dotProduct(right),d.y,half)||!p.canSee(e))continue;
            // (2.172.0) the heal punch heals whoever it meets (as Gold Experience's), but one in their vanilla mode
            if(e instanceof PlayerEntity other&&(s.heal?dev.sangwoo.celestialfall.map.VanillaMode.on(other):!p.shouldDamagePlayer(other)))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /**
     * The punch lands on the first one in its way: a perfect guard takes it all; a guard up lets PUNCH_GUARDED through
     * and they are thrown; no guard up, PUNCH_DAMAGE, thrown, and a piece of the floor stuck in them to pull them home.
     */
    private static void strike(ServerPlayerEntity p,Punch s,long now){
        s.landed=true;
        var world=p.getServerWorld();var e=first(p,s,GoldRewind.then(now,s.delta));
        if(e==null){send(p,s,LANDED,null,NOBODY,null);return;}
        if(s.heal){
            // (2.172.0) the heal punch: PUNCH_HEAL, nothing of a blow (no guard takes it, no harm, nothing thrown)
            float before=e.getHealth();e.heal(PUNCH_HEAL);
            send(p,s,LANDED,e,HEALED,null,Math.max(0,e.getHealth()-before));
            return;
        }
        var blow=world.getDamageSources().playerAttack(p);
        boolean guarded=CombatManager.guardTakes(e,p.getPos(),false);
        if(guarded&&CombatManager.perfectGuard(e)){
            // taken as a guard takes every blow (CombatManager.block): nothing through, its striker turned back
            e.timeUntilRegen=0;CombatManager.damageWithoutKnockback(e,blow,PUNCH_DAMAGE);
            send(p,s,LANDED,e,PERFECT,null);return;
        }
        Vec3d thrown=Vec3d.fromPolar(0,s.yaw).multiply(FLING).add(0,FLING_UP,0);
        if(guarded){
            // the guard is heard and seen taking it, and what goes through it goes through
            CombatManager.guardTakes(e,p.getPos(),true);
            e.timeUntilRegen=0;
            var through=new DamageSource(world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(THROUGH),p);
            if(!CombatManager.damageWithoutKnockback(e,through,PUNCH_GUARDED)){send(p,s,LANDED,e,NOBODY,null);return;}
            p.onAttacking(e);feedback(p,e,PUNCH_GUARDED,s.yaw);
            dev.sangwoo.celestialfall.engine.Launch.at(e,thrown);
            send(p,s,LANDED,e,GUARDED,null);
            return;
        }
        e.timeUntilRegen=0;
        if(!CombatManager.damageWithoutKnockback(e,blow,PUNCH_DAMAGE)){send(p,s,LANDED,e,NOBODY,null);return;}
        p.onAttacking(e);feedback(p,e,PUNCH_DAMAGE,s.yaw);
        dev.sangwoo.celestialfall.engine.Launch.at(e,thrown);
        // a piece of the floor they stood on, stuck in them: home is where they were struck
        var old=PIECES.remove(e.getUuid());if(old!=null)drop(world.getServer(),old,now);
        var piece=new Piece(p.getUuid(),e,world,e.getPos(),now);PIECES.put(e.getUuid(),piece);
        // its cooldown from when they are home again (2.172.0: the latest they can be, should R call the piece back at its
        // window's last tick; told again as it ends: home, or the piece fallen out of them)
        if(!NoCooldownState.enabled(p))s.ready=Math.max(s.ready,punchReady(latestHome(now)));
        send(p,s,LANDED,e,STRUCK,piece.home);
    }
    /** Its user's own damage number for its blow (as the server sends every hit's: KagenoManager.DAMAGE; held back in stopped time). */
    private static void feedback(ServerPlayerEntity p,LivingEntity e,float amount,float yaw){
        if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
            var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(yaw);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
        }
    }
    /** A piece stuck in someone this tick: it waits, pulls them home, or falls out of them. */
    private static void piece(MinecraftServer server,UUID id,Piece c){
        var e=c.target;long now=c.world.getTime();
        boolean gone=!e.isAlive()||e.isRemoved()||e.getWorld()!=c.world||!MapGate.enabled(e.getWorld())||e.isSpectator()
            ||e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q);
        if(c.pulled==Long.MIN_VALUE){
            if(gone){PIECES.remove(id);drop(server,c,now);return;}
            // (2.172.0) not called back within its window: it falls out of them
            if(!c.isCalled()&&!waits(now,c.struck)){PIECES.remove(id);drop(server,c,now);return;}
            if(now<c.pulls())return;
            var u=server.getPlayerManager().getPlayer(c.user);
            boolean mends=u!=null&&u.getServerWorld()==c.world&&punches(u);
            if(!mends||e.hasVehicle()||dev.sangwoo.celestialfall.xchara.XCharaPull.caught(e)||e.getPos().distanceTo(c.home)>PULL_RANGE){PIECES.remove(id);drop(server,c,now);return;}
            c.from=e.getPos();c.pulled=now;
            // whatever they were doing is cut off as they are dragged away
            CombatManager.interrupt(e);
            tell(server,c,PULL,now);
        }
        if(gone){PIECES.remove(id);drop(server,c,now);return;}
        long into=now-c.pulled;
        if(into>=PULL_TICKS){
            PIECES.remove(id);e.fallDistance=0;
            tell(server,c,HOME,now);ended(server,c,now);
            return;
        }
        e.fallDistance=0;
        // a player's own client drags them (client/stand/DiamondPunch.drive); anything else is dragged here: where it is due as
        // this tick ends, moved there as a body moves (blocks in the way stop it), its own way stilled
        if(e instanceof ServerPlayerEntity sp&&!(sp instanceof dev.sangwoo.celestialfall.boss.BossPlayer))return;
        double[] at=pullAt(c.from.x,c.from.y,c.from.z,c.home.x,c.home.y,c.home.z,(into+1)/(double)PULL_TICKS);
        e.move(MovementType.SELF,new Vec3d(at[0]-e.getX(),at[1]-e.getY(),at[2]-e.getZ()));
        e.setVelocity(Vec3d.ZERO);e.velocityModified=true;
        if(e instanceof MobEntity mob)mob.getNavigation().stop();
    }
    /** The piece falls out of whom it was stuck in: nothing pulls them home. */
    private static void drop(MinecraftServer server,Piece c,long now){tell(server,c,DROPPED,now);ended(server,c,now);}
    /** The one it struck home (or the piece fallen out of them): its user's punch is over, its cooldown from now. */
    private static void ended(MinecraftServer server,Piece c,long now){
        var u=server.getPlayerManager().getPlayer(c.user);var s=PUNCHES.get(c.user);
        if(u==null||s==null||s.world!=c.world)return;
        long end=Math.max(now,s.start+PUNCH_LENGTH);
        s.ready=NoCooldownState.enabled(u)?end:punchReady(end);
        send(u,s,READY,null,NOBODY,null);
    }

    private static void send(ServerPlayerEntity p,Punch s,int type,LivingEntity struck,int did,Vec3d home){send(p,s,type,struck,did,home,0);}
    /**
     * Tells every player near the user (and the user, and whom it struck) of the punch: {@code struck} the one it landed
     * on, {@code home} where a piece of the floor will pull them back to; (2.172.0, at the word's end, where a client from
     * before stops reading) whether it is the heal punch and what it healed.
     */
    private static void send(ServerPlayerEntity p,Punch s,int type,LivingEntity struck,int did,Vec3d home,float healed){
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
            b.writeDouble(home==null?Double.NaN:home.x);b.writeDouble(home==null?Double.NaN:home.y);b.writeDouble(home==null?Double.NaN:home.z);
            b.writeBoolean(s.heal);b.writeFloat(healed);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    /** Tells every player near the one a piece is in, its home or its user (and them) of the pull: where they are pulled from and to, and when. */
    private static void tell(MinecraftServer server,Piece c,int type,long now){
        var user=server.getPlayerManager().getPlayer(c.user);
        Vec3d from=c.from==null?c.target.getPos():c.from;
        for(var viewer:c.world.getPlayers()){
            boolean near=viewer==c.target||viewer==user||viewer.squaredDistanceTo(c.target)<128*128||viewer.squaredDistanceTo(c.home)<128*128;
            if(!near||!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeUuid(c.user);b.writeIdentifier(c.world.getRegistryKey().getValue());
            b.writeInt(c.target.getId());b.writeLong(c.struck);b.writeLong(now);
            b.writeDouble(from.x);b.writeDouble(from.y);b.writeDouble(from.z);
            b.writeDouble(c.home.x);b.writeDouble(c.home.y);b.writeDouble(c.home.z);
            // (2.172.0) when the restoring light comes (MIN_VALUE: not called)
            b.writeLong(c.called);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
}
