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
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import static dev.sangwoo.celestialfall.stand.StoneFreeRules.*;

/**
 * Stone Free's H, the lasso, on the server (2.209.0; it took the place of the net drawn tight, which the user had taken
 * away whole: what was asked and how it was answered, StoneFreeRules).
 * <p>
 * Its user on the ground with the stand out, H (the engine's input: Attacks.Skill, its presser's time with it; a tap,
 * "그냥 H 톡 누르면 바로 실이 나가게") throws its loop ahead of them at once, and holds them where they stand. LASSO_CONTACT
 * ticks on it gets to the first one in its way ({@link StoneFreeRules#lassoLane}, judged where its presser saw them:
 * GoldRewind; in sight, the PvP rule). Out of it by their evasive, or no one there: it comes home empty. Their guard up
 * (whichever way it faces, a perfect one too; thrown from afar, it turns no one back): it bounces off, heard and seen
 * taking it ("가드하면 안 묶임"), and comes home empty. Either way its user is let go of then, and it rests the short while
 * (LASSO_MISS_COOLDOWN) from its end.
 * <p>
 * Whom it catches are bound (an incapacitation until LASSO_DOWN ticks after the slam: a player can do nothing but their
 * evasive, a training dummy stops, a mob stands still) and swung ({@link StoneFreeRules#lassoAt}, a function of the time
 * since the catch: a player by their own client, as the net drew one in; anything else moved here as a body moves, a
 * wall in its way letting it go): yanked into a level swing round its user's right, swung round twice, faster and
 * faster, over its middle and down onto the ground before its user. Whoever the swung body touches on its way (judged
 * where its presser saw them) is struck LASSO_SWEEP_DAMAGE and thrown out of its way, once a lap ("닿으면 맞고 밀려남"; a
 * guard up takes it its own way, CombatManager.block). At the impact whom it swung take LASSO_DAMAGE, and everyone else
 * within LASSO_AREA of where they land LASSO_AREA_DAMAGE and thrown out from there (a guard up takes it). Its user is let
 * go of then, and it rests LASSO_COOLDOWN ticks from its end.
 * <p>
 * One it swings is let go of where they are (their fall spared) if they get out by their evasive (which gets a player out
 * of every incapacitation), are held by something else, are moved off its way (a player: LASSO_OFF off where it has had
 * them lately or will soon; anything else: off where it was put), ride, die or leave; it is over then (its loop comes home). It is
 * stopped short, whom it swings let go of at once, if its user is struck, staggered or held by anything, puts the stand
 * away, rides, or is gone; its rest runs from there. Everyone near hears of it (stone_free_lasso_event_v1).
 */
public final class StoneFreeLasso {
    public static final Identifier EVENT=CelestialFall.id("stone_free_lasso_event_v1");
    /** Said by a server that takes Stone Free's H as the lasso (a receiver of nothing): a client predicts the throw only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("stone_free_h_v2");
    /** The event's kinds: thrown; caught someone; bounced off a guard; caught no one; the swung body struck whom it touched; whom it swung let go of; the slam; stopped short. */
    public static final int CAST=0,CAUGHT=1,BOUNCED=2,MISSED=3,SWEPT=4,FREED=5,SLAMMED=6,STOPPED=7;
    /** What a blow of it did to one: struck them, their guard took it, a perfect guard took it, it did them no harm. */
    public static final int STRUCK=0,GUARDED=1,PERFECT=2,RESISTED=3;
    /** Why it was stopped or let go of whom it swung: its user was struck or held; the stand went in (or its user rides or is gone); they got out; they were moved off it; they are gone. */
    public static final int HIT=0,AWAY=1,ESCAPED=2,OFF=3,GONE=4;
    /** Its harm (its death message the game's for a player's blow; no bypass of a guard: a guard takes it its own way). */
    public static final RegistryKey<DamageType> LASSO=RegistryKey.of(RegistryKeys.DAMAGE_TYPE,CelestialFall.id("stone_free_lasso"));
    private static final long NEVER=Long.MIN_VALUE/4;
    private static final int RATE=20;

    private static final class Cast {
        final ServerWorld world;
        /** When it began, when it caught, when it is over, the tick it is ready again; the way its user faced and where they stood. */
        long start=NEVER,caught=NEVER,end=NEVER,ready;float yaw;Vec3d center=Vec3d.ZERO;
        /** The press's delta (engine.Rewind.delta; negative: untimed): whom it catches and touches is judged where its presser saw them. */
        long delta=-1;
        /** 0: none (or coming home); 1: thrown, flying out; 2: swinging whom it caught. */
        int phase;
        /** Whom it swings, where they stood as it caught them, whether their own client swings them, where it put them last (one swung here). */
        LivingEntity target;Vec3d from=Vec3d.ZERO,put=Vec3d.ZERO;boolean own;
        /** Whom the swung body struck, and the lap it struck each in. */
        final Map<LivingEntity,Integer> laps=new IdentityHashMap<>();
        int window,presses;
        /** Its player as it began (one the player list does not hold, a boss's or a stand-in's, is still theirs while it is there). */
        ServerPlayerEntity player;
        Cast(ServerPlayerEntity p){world=p.getServerWorld();player=p;}
        boolean on(long now){return phase!=0||now<end;}
        /** Held where they stand: from the press until it catches no one, or until the slam. */
        boolean holding(){return phase!=0;}
    }
    private static final Map<UUID,Cast> CASTS=new HashMap<>();
    /** Whom it let go of in the air: their fall spared until they are down, or this tick. */
    private static final Map<LivingEntity,Long> SPARED=new IdentityHashMap<>();
    private StoneFreeLasso(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(StoneFreeLasso::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{
            var s=CASTS.remove(handler.player.getUuid());
            if(s!=null&&s.phase!=0)lose(handler.player.getUuid(),s,s.world.getTime());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{CASTS.clear();SPARED.clear();});
    }
    /** Whether H is this player's lasso: Stone Free's user with it out, alive, on the map. */
    public static boolean lassos(PlayerEntity p){return StoneFreeSever.severs(p);}
    private static Cast state(ServerPlayerEntity p){
        var s=CASTS.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Cast(p);CASTS.put(p.getUuid(),s);}
        return s;
    }
    /** Whether this player's lasso is out now: thrown, swinging, or coming home. */
    public static boolean lassoing(PlayerEntity p){var s=p==null?null:CASTS.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.on(p.getWorld().getTime());}
    /** Whether H holds this player where they stand now (from the press until the slam): they can do nothing else (CombatManager). */
    public static boolean holding(PlayerEntity p){var s=p==null?null:CASTS.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.holding();}
    /** The tick this player's lasso is ready again (0 if they have not thrown it). */
    public static long ready(PlayerEntity p){var s=CASTS.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not Stone Free (StandManager): its rest is gone. */
    public static void forget(PlayerEntity p){var s=CASTS.get(p.getUuid());if(s!=null)s.ready=0;}
    /** Whether a lasso swings {@code e} now. */
    public static boolean caught(LivingEntity e){
        if(e==null||CASTS.isEmpty()||e.getWorld().isClient)return false;
        for(var s:CASTS.values())if(s.phase==2&&s.target==e)return true;
        return false;
    }

    /** H on the combat engine (engine.Attacks.Skill): pressed with its presser's time, taken as it comes. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.H&&StandManager.stoneFree(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){return pressed(p,pressed);}
    };
    /** H pressed at {@code pressed} on its presser's clock (negative: none), counted against RATE. Returns whether it was thrown. */
    static boolean pressed(ServerPlayerEntity p,long pressed){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,pressed);
    }
    /**
     * H: the lasso is thrown now if it may be (its user on the ground, free, the stand out and at nothing else; it ready
     * again). {@code pressed} on its presser's clock (negative: none). Returns whether it was.
     */
    public static boolean request(ServerPlayerEntity p,long pressed){
        if(!lassos(p)||!p.isOnGround()||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p)||CombatManager.actionLocked(p))return false;
        if(StarPlatinumRush.rushing(p)||StoneFreePunch.punching(p)||StoneFreeSever.severing(p)||StoneFreeBody.sewing(p))return false;
        if(StarPlatinumTimeStop.holds(p)||StarPlatinumBeatdown.involved(p)||dev.sangwoo.celestialfall.xchara.XCharaPull.caught(p))return false;
        var s=state(p);long now=p.getWorld().getTime();boolean free=NoCooldownState.enabled(p);
        if(s.on(now)||now<s.ready&&!free)return false;
        s.start=now;s.caught=NEVER;s.player=p;s.yaw=MathHelper.wrapDegrees(p.getYaw());s.center=p.getPos();s.phase=1;s.target=null;s.laps.clear();
        s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        // (shown resting from the press on as if it ran its length: its end is known as it catches, misses or is stopped)
        s.end=now+LASSO_LENGTH;s.ready=free?s.end:lassoReady(s.end,true);
        p.setSprinting(false);p.clearActiveItem();KagenoManager.freeze(p);
        // (how far off the first one in its way stands now: the loop is drawn flying to them until the server's word)
        var first=first(p,s,now);
        float aim=first==null?Float.NaN:(float)Math.max(0,first.getPos().subtract(s.center).dotProduct(Vec3d.fromPolar(0,s.yaw))-first.getWidth()*.5);
        send(p.getUuid(),p,s,CAST,now,null,-1,null,null,0,aim);
        return true;
    }
    /** A blow landed on this player (HitStun.attackerDamaged, as the other stands' moves; a stagger or an incapacitation: CombatManager): their lasso is stopped short. */
    public static void struck(ServerPlayerEntity p){
        var s=CASTS.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()||s.phase==0)return;
        stop(p,s,p.getWorld().getTime(),HIT);
    }

    private static void tick(MinecraftServer server){
        if(!SPARED.isEmpty())spare();
        if(CASTS.isEmpty())return;
        for(var entry:new ArrayList<>(CASTS.entrySet())){
            var s=entry.getValue();if(s.phase==0)continue;
            var p=server.getPlayerManager().getPlayer(entry.getKey());
            if(p==null&&s.player!=null&&!s.player.isRemoved())p=s.player;
            long now=s.world.getTime();
            if(p==null||p.getServerWorld()!=s.world){lose(entry.getKey(),s,now);continue;}
            boolean may=lassos(p);
            if(!may||HitStun.stunned(p)||CombatManager.incapacitated(p)||StarPlatinumTimeStop.holds(p)||StarPlatinumBeatdown.involved(p)||CombatManager.cinematic(p)
                ||p.hasVehicle()||dev.sangwoo.celestialfall.xchara.XCharaPull.caught(p)||StarPlatinumRush.rushing(p)||dev.sangwoo.celestialfall.AtomicManager.immobilized(p)){
                stop(p,s,now,may?HIT:AWAY);continue;
            }
            KagenoManager.freeze(p);
            if(s.phase==1){if(now-s.start>=LASSO_CONTACT)contact(p,s,now);continue;}
            long u=now-s.caught;
            if(u>=LASSO_SWING){slam(p,s,now);continue;}
            swing(p,s,now,u);
        }
    }
    /** Whom it let go of in the air: their fall spared until they are down (or a few seconds on). */
    private static void spare(){
        for(var it=SPARED.entrySet().iterator();it.hasNext();){
            var e=it.next();var v=e.getKey();
            if(v.isRemoved()||!v.isAlive()||v.getWorld().getTime()>e.getValue()||v.isOnGround()&&v.getWorld().getTime()>e.getValue()-56){it.remove();continue;}
            v.fallDistance=0;
        }
    }
    private static void spareFall(LivingEntity e){e.fallDistance=0;SPARED.put(e,e.getWorld().getTime()+60);}
    /** Whether {@code e} may be caught or struck by it at all (not a merchant, a tree, a fly, one in vanilla mode; the PvP rule). */
    private static boolean takes(ServerPlayerEntity p,LivingEntity e){
        if(e==p||!e.isAlive()||e.isSpectator()||!e.canHit())return false;
        if(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity||e instanceof GoldTreeEntity||e instanceof GoldFlyEntity)return false;
        if(e instanceof PlayerEntity q&&(dev.sangwoo.celestialfall.map.VanillaMode.on(q)||!p.shouldDamagePlayer(q)))return false;
        return true;
    }
    /** The first one in its way (the nearest, to its near side), in sight, not held by something else, or null: by where they stood at {@code then} (GoldRewind; now: as they stand). */
    private static LivingEntity first(ServerPlayerEntity p,Cast s,long then){
        var world=s.world;long now=world.getTime();Vec3d at=s.center,f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(LASSO_REACH+2+GoldRewind.grow(then,now)),e->takes(p,e))){
            Vec3d d=GoldRewind.feet(e,then,now).subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!lassoLane(ahead,d.dotProduct(right),d.y,half)||!p.canSee(e))continue;
            if(dev.sangwoo.celestialfall.xchara.XCharaPull.caught(e)||CrazyDiamondPunch.held(e)||e.hasVehicle()||caught(e))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** The loop has got to where it catches: the first one in its way is caught, or bounces it off with their guard, or no one is there. */
    private static void contact(ServerPlayerEntity p,Cast s,long now){
        var e=first(p,s,GoldRewind.then(now,s.delta));
        boolean free=NoCooldownState.enabled(p);
        // (untouchable from their evasive: it goes through them as every blow does)
        if(e==null||CombatManager.untouchable(e)){
            s.phase=0;s.end=now+LASSO_MISSED;s.ready=free?s.end:lassoReady(s.end,false);
            send(p.getUuid(),p,s,MISSED,now,null,-1,null,null,0,Float.NaN);return;
        }
        if(StoneFreeSever.guarding(e)){
            shield(e);
            s.phase=0;s.end=now+LASSO_MISSED;s.ready=free?s.end:lassoReady(s.end,false);
            send(p.getUuid(),p,s,BOUNCED,now,e,-1,null,null,0,Float.NaN);return;
        }
        s.phase=2;s.target=e;s.caught=now;s.from=e.getPos();s.put=s.from;s.laps.clear();
        s.own=e instanceof ServerPlayerEntity&&!(e instanceof dev.sangwoo.celestialfall.boss.BossPlayer);
        s.end=now+LASSO_SWING+LASSO_LOOSE;s.ready=free?s.end:lassoReady(s.end,true);
        // bound from here until a while after the slam: whatever they were doing is cut off
        CombatManager.incapacitate(e,LASSO_SWING+LASSO_DOWN,LASSO_SWING+LASSO_DOWN,1);
        e.fallDistance=0;
        send(p.getUuid(),p,s,CAUGHT,now,e,-1,null,null,0,Float.NaN);
    }
    /** Where the swing has whom it caught {@code u} ticks after the catch (their feet). */
    private static Vec3d at(Cast s,double u){
        double[] a=lassoAt(s.center.x,s.center.y,s.center.z,s.yaw,s.from.x,s.from.y,s.from.z,u);
        return new Vec3d(a[0],a[1],a[2]);
    }
    /** The swing's middle (on the ground, at its user's right as they faced). */
    private static Vec3d hub(Cast s){
        Vec3d f=Vec3d.fromPolar(0,s.yaw);
        return s.center.add(-f.z*LASSO_HUB,0,f.x*LASSO_HUB);
    }
    /** Whom it caught, this tick: swung on (one here; a player's own client swings them), and whoever the swung body touches struck. */
    private static void swing(ServerPlayerEntity p,Cast s,long now,long u){
        var e=s.target;
        int why=off(s,u);
        if(why>=0){free(p,s,now,why);return;}
        e.fallDistance=0;
        if(!s.own&&!StarPlatinumTimeStop.stopped(e)){
            // swung here: where it is due as this tick ends, moved there as a body moves (a wall in its way lets it go), its own way stilled
            Vec3d to=at(s,u);
            e.move(MovementType.SELF,to.subtract(e.getPos()));
            e.setVelocity(Vec3d.ZERO);e.velocityModified=true;
            if(e instanceof MobEntity mob)mob.getNavigation().stop();
            s.put=e.getPos();
            // (not over the last of the slam, which ends on the ground: whatever ground there is stops it there)
            if(u<LASSO_SWING-3&&e.getPos().distanceTo(to)>LASSO_BLOCKED){free(p,s,now,OFF);return;}
        }
        sweep(p,s,now,u);
    }
    /** Why whom it swings is let go of now (see the class's own words), or -1: they are not. */
    private static int off(Cast s,long u){
        var e=s.target;
        if(e==null||!e.isAlive()||e.isRemoved()||e.getWorld()!=s.world||e.hasVehicle()||e.isSpectator()||!MapGate.enabled(e.getWorld())
            ||e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q))return GONE;
        // out of it by their evasive; held by something else (a grab, stopped time); pulled home by a piece of the floor
        if(CombatManager.untouchable(e)||dev.sangwoo.celestialfall.xchara.XCharaPull.caught(e)||CrazyDiamondPunch.held(e))return ESCAPED;
        // a player out of the bind by their evasive (it gets them out of every incapacitation; the bind runs on past the slam, so it is due all the while)
        if(e instanceof ServerPlayerEntity v&&!CombatManager.incapacitated(v)&&!StarPlatinumTimeStop.stopped(v))return ESCAPED;
        // swung here: moved off where this put it as the last tick ended (a launch, a pull)
        if(!s.own)return e.getPos().distanceTo(s.put)>LASSO_BLOCKED?OFF:-1;
        // a player: their own client swings them, and the server sees where late (or, a slow client catching up in a burst,
        // a few ticks early): off everywhere it has had them lately and will have them soon
        Vec3d pos=e.getPos();
        return lassoKept(s.center.x,s.center.y,s.center.z,s.yaw,s.from.x,s.from.y,s.from.z,u,pos.x,pos.y,pos.z)?-1:OFF;
    }
    /** Whoever the swung body touched over this tick (judged where its presser saw them) is struck and thrown out of its way: once a lap each. */
    private static void sweep(ServerPlayerEntity p,Cast s,long now,long u){
        var e=s.target;
        Vec3d a=at(s,u-1),b=at(s,u);
        int lap=lassoLap(lassoFirstOf(s),u);
        long then=GoldRewind.then(now,s.delta);double grow=GoldRewind.grow(then,now);
        double width=e.getWidth(),height=e.getHeight();
        Box box=new Box(a,b).expand(width+LASSO_TOUCH+2+grow,height+2+grow,width+LASSO_TOUCH+2+grow);
        List<LivingEntity> hit=null;List<Integer> did=null;
        var blow=new DamageSource(s.world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(LASSO),p);
        Vec3d hub=hub(s);
        for(var o:s.world.getEntitiesByClass(LivingEntity.class,box,o->o!=e&&takes(p,o))){
            Integer last=s.laps.get(o);if(last!=null&&last>=lap)continue;
            Vec3d feet=GoldRewind.feet(o,then,now);
            if(!lassoTouches(a.x,a.y,a.z,b.x,b.y,b.z,width,height,feet.x,feet.y,feet.z,o.getWidth(),o.getHeight()))continue;
            // out of it by their evasive: it goes through them
            if(CombatManager.untouchable(o))continue;
            s.laps.put(o,lap);
            int done=strike(p,o,blow,LASSO_SWEEP_DAMAGE,hub,LASSO_PUSH,LASSO_PUSH_UP);
            if(hit==null){hit=new ArrayList<>();did=new ArrayList<>();}
            hit.add(o);did.add(done);
            // (a perfect guard turned its user back: it is stopped, and nothing more of it is done)
            if(s.phase!=2)break;
        }
        if(hit!=null)send(p.getUuid(),p,s,SWEPT,now,null,-1,hit,did,0,Float.NaN);
    }
    private static double lassoFirstOf(Cast s){
        Vec3d f=Vec3d.fromPolar(0,s.yaw),d=s.from.subtract(s.center);
        return lassoFirst(d.x*f.x+d.z*f.z,d.x*-f.z+d.z*f.x);
    }
    /**
     * One blow of it on {@code o} ({@code amount}): a guard up takes it its own way (CombatManager.block: a perfect one turns
     * its user back, one worn down may break); else it lands and they are thrown out from {@code from} ({@code out}
     * blocks a tick, {@code up}). What it did.
     */
    private static int strike(ServerPlayerEntity p,LivingEntity o,DamageSource blow,float amount,Vec3d from,double out,double up){
        boolean guarded=CombatManager.guardTakes(o,p.getPos(),false),perfect=guarded&&CombatManager.perfectGuard(o);
        o.timeUntilRegen=0;
        boolean landed=CombatManager.damageWithoutKnockback(o,blow,amount);
        if(guarded)return perfect?PERFECT:GUARDED;
        if(!landed)return RESISTED;
        p.onAttacking(o);feedback(p,o,amount,toward(from,o));
        if(o.isAlive()){
            Vec3d d=o.getPos().subtract(from).multiply(1,0,1);
            d=d.lengthSquared()<1e-6?Vec3d.fromPolar(0,p.getYaw()):d.normalize();
            dev.sangwoo.celestialfall.engine.Launch.at(o,d.multiply(out).add(0,up,0));
        }
        return STRUCK;
    }
    /** The way from {@code from} to {@code e} (degrees, the game's: its damage number flies along it). */
    private static float toward(Vec3d from,LivingEntity e){
        double dx=e.getX()-from.x,dz=e.getZ()-from.z;
        return dx*dx+dz*dz<1e-6?0:(float)Math.toDegrees(Math.atan2(-dx,dz));
    }
    /**
     * The slam: whom it swung strike the ground before its user: LASSO_DAMAGE to them, LASSO_AREA_DAMAGE to everyone else
     * within LASSO_AREA of them (judged where its presser saw them, in sight of where they landed; out of it by their
     * evasive, nothing lands on them), thrown out from there; its user let go of, its rest from its end.
     */
    private static void slam(ServerPlayerEntity p,Cast s,long now){
        var e=s.target;
        int why=off(s,LASSO_SWING);
        Vec3d land=at(s,LASSO_SWING);
        // (over first: a blow of it that turns its user back finds nothing more to stop)
        s.phase=0;s.end=now+LASSO_LOOSE;s.ready=NoCooldownState.enabled(p)?s.end:lassoReady(s.end,true);
        if(why>=0){
            release(s,now);
            send(p.getUuid(),p,s,FREED,now,e,-1,null,null,why,Float.NaN);
            s.target=null;s.laps.clear();
            return;
        }
        var blow=new DamageSource(s.world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(LASSO),p);
        if(!s.own&&!StarPlatinumTimeStop.stopped(e)){
            e.move(MovementType.SELF,land.subtract(e.getPos()));
            e.setVelocity(Vec3d.ZERO);e.velocityModified=true;
        }
        e.fallDistance=0;e.timeUntilRegen=0;
        int vdid;
        if(CombatManager.damageWithoutKnockback(e,blow,LASSO_DAMAGE)){p.onAttacking(e);feedback(p,e,LASSO_DAMAGE,s.yaw);vdid=STRUCK;}
        else vdid=RESISTED;
        spareFall(e);
        // everyone round where they landed
        List<LivingEntity> hit=new ArrayList<>();List<Integer> did=new ArrayList<>();
        long then=GoldRewind.then(now,s.delta);double grow=GoldRewind.grow(then,now);
        Vec3d eye=land.add(0,1,0);
        for(var o:s.world.getEntitiesByClass(LivingEntity.class,new Box(land,land).expand(LASSO_AREA+2+grow,LASSO_AREA_HIGH+3+grow,LASSO_AREA+2+grow),o->o!=e&&takes(p,o))){
            Vec3d seen=GoldRewind.feet(o,then,now).subtract(land);
            if(!lassoArea(seen.x,seen.y,seen.z,o.getWidth()*.5))continue;
            Vec3d chest=o.getPos().add(0,o.getHeight()*.5,0);
            if(s.world.raycast(new RaycastContext(eye,chest,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            if(CombatManager.untouchable(o))continue;
            hit.add(o);did.add(strike(p,o,blow,LASSO_AREA_DAMAGE,land,LASSO_KNOCK,LASSO_KNOCK_UP));
        }
        send(p.getUuid(),p,s,SLAMMED,now,e,vdid,hit,did,0,Float.NaN);
        s.target=null;s.laps.clear();
    }
    /** Whom it swung is let go of before the slam: where they are, their fall spared; its loop comes home, its user let go of, its full rest from its end. */
    private static void free(ServerPlayerEntity p,Cast s,long now,int why){
        var e=s.target;
        release(s,now);
        s.phase=0;s.end=now+LASSO_LOOSE;s.ready=NoCooldownState.enabled(p)?s.end:lassoReady(s.end,true);
        send(p.getUuid(),p,s,FREED,now,e,-1,null,null,why,Float.NaN);
        s.target=null;s.laps.clear();
    }
    /** Whom it swings is let go of now: the bind that was to last until after the slam ends here (one that lasts longer, from something else, stays), their fall spared. */
    private static void release(Cast s,long now){
        var e=s.target;
        if(e==null||!e.isAlive()||e.isRemoved())return;
        if(s.caught!=NEVER)CombatManager.cut(e,s.caught+LASSO_SWING+LASSO_DOWN,now);
        if(!s.own){e.setVelocity(Vec3d.ZERO);e.velocityModified=true;}
        spareFall(e);
    }
    /** A guard bounces the loop off: heard and seen taking it, as CombatManager.guardTakes shows one (whichever way it faces). */
    private static void shield(LivingEntity e){
        if(!(e.getWorld() instanceof ServerWorld world))return;
        world.playSound(null,e.getX(),e.getY(),e.getZ(),SoundEvents.ITEM_SHIELD_BLOCK,e instanceof ServerPlayerEntity?SoundCategory.PLAYERS:SoundCategory.HOSTILE,.85f,1.15f);
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,e.getX(),e.getY()+1.15,e.getZ(),9,.25,.22,.15,.07);
    }
    /** Stopped short: nothing more is done, whom it swings let go of now, its rest from now. */
    private static void stop(ServerPlayerEntity p,Cast s,long now,int why){
        if(s.phase==0)return;
        boolean had=s.phase==2;
        if(had)release(s,now);
        s.phase=0;s.end=now;s.ready=NoCooldownState.enabled(p)?now:lassoReady(now,true);
        send(p.getUuid(),p,s,STOPPED,now,had?s.target:null,-1,null,null,why,Float.NaN);
        s.target=null;s.laps.clear();
    }
    /** Its user is gone from its world: as stopped, without them. */
    private static void lose(UUID user,Cast s,long now){
        boolean had=s.phase==2;
        if(had)release(s,now);
        s.phase=0;s.end=now;s.ready=lassoReady(now,true);
        send(user,null,s,STOPPED,now,had?s.target:null,-1,null,null,AWAY,Float.NaN);
        s.target=null;s.laps.clear();
        CASTS.remove(user);
    }
    /** Its user's own damage number for its harm (as the server sends every hit's: KagenoManager.DAMAGE; held back in stopped time). */
    private static void feedback(ServerPlayerEntity p,LivingEntity e,float amount,float yaw){
        if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
            var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(yaw);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
        }
    }
    /**
     * Tells every player near its user (and its user, and whom it swings and struck) of it: as it is thrown, how far off
     * the first one in its way stands ({@code aim}, NaN none); whom it caught and where they stood, or whose guard bounced
     * it off, or that it caught no one; whom the swung body struck and what each blow did; whom it let go of and why; the
     * slam, what it did to whom it swung and to each round them; why it was stopped. Each says when it is over and ready again.
     */
    private static void send(UUID user,ServerPlayerEntity p,Cast s,int type,long now,LivingEntity target,int targetDid,List<LivingEntity> some,List<Integer> did,int why,float aim){
        var world=s.world;
        for(var viewer:world.getPlayers()){
            boolean theirs=viewer==p||viewer==target||some!=null&&some.contains(viewer);
            if(!theirs&&(p==null?viewer.squaredDistanceTo(s.center)>128*128:viewer.squaredDistanceTo(p)>128*128))continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeUuid(user);b.writeIdentifier(world.getRegistryKey().getValue());
            b.writeLong(s.start);b.writeLong(now);b.writeFloat(s.yaw);
            b.writeDouble(s.center.x);b.writeDouble(s.center.y);b.writeDouble(s.center.z);
            b.writeLong(s.end);b.writeLong(s.ready);b.writeByte(why);b.writeFloat(aim);
            b.writeInt(target==null?-1:target.getId());
            b.writeDouble(s.from.x);b.writeDouble(s.from.y);b.writeDouble(s.from.z);
            b.writeByte(targetDid);
            int n=some==null?0:some.size();
            b.writeVarInt(n);
            for(int i=0;i<n;i++){b.writeInt(some.get(i).getId());b.writeByte(did==null||i>=did.size()?STRUCK:did.get(i));}
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    /** For the checks: {phase, start, caught, end, ready, the id of whom it swings (-1 none)}, or null (none thrown). */
    public static long[] describe(PlayerEntity p){
        var s=p==null?null:CASTS.get(p.getUuid());
        return s==null?null:new long[]{s.phase,s.start,s.caught,s.end,s.ready,s.target==null?-1:s.target.getId()};
    }
}
