package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.map.MapGate;
import java.util.ArrayList;
import java.util.Comparator;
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
 * Stone Free's H, the net drawn tight, on the server (2.208.0, user request: "스톤프리 H 스킬 추천해줘", and of the four put
 * to the user, "1번으로 일단은 만들어봐"; what was asked before it was made and how it was answered: StoneFreeRules).
 * <p>
 * Its user on the ground with the stand out, H (the engine's input: Attacks.Skill, its presser's time with it) holds
 * them where they stand (NET_HOLD: until the squeeze; they are the web's middle) while the stand throws its thread out
 * all round them. NET_SPREAD ticks in the web lies on the ground round them, NET_RADIUS blocks across each way, and
 * for NET_SLOW_TICKS ticks everyone in it ({@link StoneFreeRules#netArea}; in its user's sight, not through a wall; the
 * PvP rule) walks NET_SLOW slower: a slow of the legs alone, held each tick they are in it and lapsing at once once they
 * are out (CombatManager.slow). Whoever gets out of it in time is not caught.
 * <p>
 * At NET_TIGHT the net is drawn tight on everyone still in it (judged where its presser saw them, GoldRewind; out of it by
 * their evasive, or held by something else, they are not taken): each is given a place before its user
 * ({@link StoneFreeRules#netSlot}: the nearest to the bundle's middle to the nearest of them), dragged there over
 * NET_PULL ticks ({@link StoneFreeRules#netPullAt}: a player by their own client, as Crazy Diamond's R drags one home;
 * anything else here, moved as a body moves, a wall in its way stopping it) and held bound there (an incapacitation of
 * NET_PULL+NET_BIND ticks from the tightening: a player can do nothing, a training dummy stops, a mob stands still).
 * One with their guard up as it is drawn tight (whichever way it faces, a perfect guard as well: the answer "끌려오되
 * 피해는 막힘") is dragged in and bound all the same, and their guard takes the squeeze whole: it is heard and seen taking
 * it, takes no wear and turns no one back. At NET_SQUEEZE the net is squeezed on them: NET_DAMAGE to each it still
 * holds that had no guard up (a harm no shield stops, armour takes its share), and it is let go of (NET_LOOSE).
 * Holding no one (drawn tight on no one, or the last it held let go of before the squeeze) it is over NET_EMPTY ticks
 * after, its user let go of at once and its cooldown from then.
 * <p>
 * Stopped short (nothing more is done; whoever it holds is let go of at once: their bind ends there) if its user is
 * struck, staggered or held by anything, puts the stand away, rides, or is gone. One it holds is let go of if they get
 * out by their evasive (which gets a player out of every incapacitation), are held by something else, are moved off
 * where it has them (NET_OFF; one it drags here, NET_DRIVEN off where it put them), ride, die or leave. Its cooldown
 * runs from its end, or from where it was stopped. Everyone near hears of it (stone_free_net_event_v1): the throw, the
 * tightening and whom it caught (where each stood and where they are dragged to, and whether a guard was up), those it
 * let go of, the squeeze and what it did to each, its stopping.
 */
public final class StoneFreeNet {
    public static final Identifier EVENT=CelestialFall.id("stone_free_net_event_v1");
    /** Said by a server that takes Stone Free's H (a receiver of nothing, as StoneFreeSever.ENGINE): a client predicts the throw only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("stone_free_h_v1");
    /** The event's kinds: the net is thrown; drawn tight on whom it caught (none: it caught no one); some of them let go of; the squeeze; stopped short. */
    public static final int CAST=0,CAUGHT=1,FREED=2,SQUEEZED=3,STOPPED=4;
    /** What the squeeze did to one it held: struck them, their guard took it, it did them no harm (none may come to them). */
    public static final int STRUCK=0,GUARDED=1,RESISTED=2;
    /** Why it was stopped: its user was struck or held; the stand went in (or its user rides or is gone). */
    public static final int HIT=0,AWAY=1;
    /** The squeeze's harm (bypasses_shield: no shield stops it; its death message the game's for a player's blow). */
    public static final RegistryKey<DamageType> NET=RegistryKey.of(RegistryKeys.DAMAGE_TYPE,CelestialFall.id("stone_free_net"));
    private static final long NEVER=Long.MIN_VALUE/4;
    private static final int RATE=20;

    /** One the net caught: where they stood as it was drawn tight, where it drags them, whether a guard was up then. */
    private static final class Caught {
        final LivingEntity e;final Vec3d from,home;final boolean guarded;
        /** Where it was put last (one dragged here, not by its own client). */
        Vec3d put;
        Caught(LivingEntity e,Vec3d from,Vec3d home,boolean guarded){this.e=e;this.from=from;this.home=home;this.guarded=guarded;put=from;}
        /** Whether its own client drags it (a player's; a boss's is dragged here). */
        boolean own(){return e instanceof ServerPlayerEntity&&!(e instanceof dev.sangwoo.celestialfall.boss.BossPlayer);}
        /** Where the net has it {@code into} ticks after it was drawn tight. */
        Vec3d at(double into){double[] a=netPullAt(from.x,from.y,from.z,home.x,home.y,home.z,into/NET_PULL);return new Vec3d(a[0],a[1],a[2]);}
    }
    private static final class Cast {
        final ServerWorld world;
        /** When it began, when it was drawn tight, when it is over (let go of), the tick it is ready again; the way its user faced and the web's middle. */
        long start=NEVER,tight=NEVER,end=NEVER,ready;float yaw;Vec3d center=Vec3d.ZERO;
        /** The press's delta (engine.Rewind.delta; negative: untimed): whom it catches is judged where its presser saw them. */
        long delta=-1;
        /** 0: none, or being let go of; 1: laid, slowing whoever is in it; 2: drawn tight, dragging them in and holding them. */
        int phase;
        final List<Caught> caught=new ArrayList<>();
        int window,presses;
        /** Its player as it began (one the player list does not hold, a boss's or a stand-in's, is still theirs while it is there). */
        ServerPlayerEntity player;
        Cast(ServerPlayerEntity p){world=p.getServerWorld();player=p;}
        boolean on(long now){return phase!=0||now<end;}
        boolean holding(long now){return phase!=0&&now-start<NET_HOLD;}
    }
    private static final Map<UUID,Cast> CASTS=new HashMap<>();
    private StoneFreeNet(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(StoneFreeNet::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{
            var s=CASTS.remove(handler.player.getUuid());
            if(s!=null&&s.phase!=0)lose(handler.player.getUuid(),s,s.world.getTime());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server->CASTS.clear());
    }
    /** Whether H is this player's net: Stone Free's user with it out, alive, on the map. */
    public static boolean nets(PlayerEntity p){return StoneFreeSever.severs(p);}
    private static Cast state(ServerPlayerEntity p){
        var s=CASTS.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Cast(p);CASTS.put(p.getUuid(),s);}
        return s;
    }
    /** Whether this player's net is out now: thrown, laid, drawn tight, or being let go of. */
    public static boolean netting(PlayerEntity p){var s=p==null?null:CASTS.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.on(p.getWorld().getTime());}
    /** Whether H holds this player where they stand now (from the press until the squeeze): they can do nothing else (CombatManager). */
    public static boolean holding(PlayerEntity p){var s=p==null?null:CASTS.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.holding(p.getWorld().getTime());}
    /** The tick this player's net is ready again (0 if they have not thrown it). */
    public static long ready(PlayerEntity p){var s=CASTS.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not Stone Free (StandManager): its cooldown is gone. */
    public static void forget(PlayerEntity p){var s=CASTS.get(p.getUuid());if(s!=null)s.ready=0;}
    /** Whether a net holds {@code e} now (drawn tight on them, not yet squeezed nor let go of). */
    public static boolean caught(LivingEntity e){
        if(e==null||CASTS.isEmpty()||e.getWorld().isClient)return false;
        for(var s:CASTS.values())if(s.phase==2&&s.world==e.getWorld())for(var c:s.caught)if(c.e==e)return true;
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
     * H: the net is thrown now if it may be (its user on the ground, free, the stand out and at nothing else; it ready
     * again). {@code pressed} on its presser's clock (negative: none). Returns whether it was.
     */
    public static boolean request(ServerPlayerEntity p,long pressed){
        if(!nets(p)||!p.isOnGround()||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p)||CombatManager.actionLocked(p))return false;
        if(StarPlatinumRush.rushing(p)||StoneFreePunch.punching(p)||StoneFreeSever.severing(p)||StoneFreeBody.sewing(p))return false;
        if(StarPlatinumTimeStop.holds(p)||StarPlatinumBeatdown.involved(p)||dev.sangwoo.celestialfall.xchara.XCharaPull.caught(p))return false;
        var s=state(p);long now=p.getWorld().getTime();boolean free=NoCooldownState.enabled(p);
        if(s.on(now)||now<s.ready&&!free)return false;
        s.start=now;s.tight=NEVER;s.player=p;s.yaw=MathHelper.wrapDegrees(p.getYaw());s.center=p.getPos();s.phase=1;s.caught.clear();
        s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        // (shown resting from the press on as if it ran its length: its end is known as it is squeezed or stopped)
        s.end=now+NET_LENGTH;s.ready=free?s.end:netReady(s.end);
        p.setSprinting(false);p.clearActiveItem();KagenoManager.freeze(p);
        send(s.world,p.getUuid(),p,s,CAST,now,null,null,0);
        return true;
    }
    /** A blow landed on this player (HitStun.attackerDamaged, as the other stands' moves; a stagger or an incapacitation: CombatManager): their net is stopped short. */
    public static void struck(ServerPlayerEntity p){
        var s=CASTS.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()||s.phase==0)return;
        stop(p,s,p.getWorld().getTime(),HIT);
    }

    private static void tick(MinecraftServer server){
        if(CASTS.isEmpty())return;
        for(var entry:new ArrayList<>(CASTS.entrySet())){
            var s=entry.getValue();if(s.phase==0)continue;
            var p=server.getPlayerManager().getPlayer(entry.getKey());
            if(p==null&&s.player!=null&&!s.player.isRemoved())p=s.player;
            long now=s.world.getTime();
            if(p==null||p.getServerWorld()!=s.world){lose(entry.getKey(),s,now);continue;}
            boolean may=nets(p);
            if(!may||HitStun.stunned(p)||CombatManager.incapacitated(p)||StarPlatinumTimeStop.holds(p)||StarPlatinumBeatdown.involved(p)||CombatManager.cinematic(p)
                ||p.hasVehicle()||dev.sangwoo.celestialfall.xchara.XCharaPull.caught(p)||StarPlatinumRush.rushing(p)||dev.sangwoo.celestialfall.AtomicManager.immobilized(p)){
                stop(p,s,now,may?HIT:AWAY);continue;
            }
            if(s.holding(now))KagenoManager.freeze(p);
            long age=now-s.start;
            if(s.phase==1){
                if(age>=NET_TIGHT)tighten(p,s,now);
                else if(netSlows(age))for(var e:inNet(p,s,now,now))CombatManager.slow(e,NET_SLOW_HOLD,NET_SLOW);
                continue;
            }
            if(age>=NET_SQUEEZE){squeeze(p,s,now);continue;}
            hold(p,s,now);
        }
    }
    /**
     * Everyone in the net (by where they stood at {@code then}: GoldRewind; now, as they stand): within its reach of its
     * user's feet, in their sight (not through a wall), by the PvP rule; not merchants, trees, flies, nor anyone in
     * vanilla mode.
     */
    private static List<LivingEntity> inNet(ServerPlayerEntity p,Cast s,long then,long now){
        var world=s.world;Vec3d c=s.center;double grow=GoldRewind.grow(then,now);
        List<LivingEntity> in=new ArrayList<>();
        Vec3d eye=c.add(0,1.2,0);
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(c,c).expand(NET_RADIUS+2+grow,NET_HIGH+3+grow,NET_RADIUS+2+grow),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity)&&!(e instanceof GoldTreeEntity)&&!(e instanceof GoldFlyEntity)
            &&!(e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q)))){
            Vec3d seen=(then==now?e.getPos():GoldRewind.feet(e,then,now)).subtract(c);
            if(!netArea(seen.x,seen.y,seen.z,e.getWidth()*.5))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            Vec3d chest=e.getPos().add(0,Math.min(1.2,e.getHeight()*.6),0);
            if(world.raycast(new RaycastContext(eye,chest,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            in.add(e);
        }
        return in;
    }
    /**
     * The net is drawn tight on everyone still in it: each is given a place before its user (the ones nearest the
     * bundle's middle, each to the nearest of them that is free, the nearest of them first), bound, and dragged in.
     */
    private static void tighten(ServerPlayerEntity p,Cast s,long now){
        s.phase=2;s.tight=now;s.caught.clear();
        var in=inNet(p,s,GoldRewind.then(now,s.delta),now);
        // (out of it by their evasive, or held by something else, a ride: nothing takes them)
        in.removeIf(e->CombatManager.untouchable(e)||dev.sangwoo.celestialfall.xchara.XCharaPull.caught(e)||CrazyDiamondPunch.held(e)||e.hasVehicle());
        Vec3d f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x),middle=s.center.add(f.multiply(NET_FRONT));
        in.sort(Comparator.comparingDouble(e->e.getPos().squaredDistanceTo(middle)));
        int n=Math.min(in.size(),NET_SLOTS);boolean[] taken=new boolean[NET_SLOTS];
        for(var e:in){
            int best=-1;double near=Double.MAX_VALUE;
            for(int k=0;k<Math.max(n,1);k++){
                if(taken[k])continue;
                double[] sl=netSlot(k);Vec3d at=s.center.add(right.multiply(sl[0])).add(f.multiply(sl[1]));
                double d=Math.hypot(at.x-e.getX(),at.z-e.getZ());
                if(d<near){near=d;best=k;}
            }
            // (more than there are places: the rest are laid on the last)
            if(best<0)best=NET_SLOTS-1;else taken[best]=true;
            double[] sl=netSlot(best);
            Vec3d home=s.center.add(right.multiply(sl[0])).add(f.multiply(sl[1]));
            boolean guarded=StoneFreeSever.guarding(e);
            s.caught.add(new Caught(e,e.getPos(),home,guarded));
            // dragged and bound until the squeeze: whatever they were doing is cut off
            CombatManager.incapacitate(e,NET_PULL+NET_BIND,NET_PULL+NET_BIND,1);
            e.fallDistance=0;
        }
        // (caught no one: its threads come home empty)
        if(s.caught.isEmpty())empty(p,s,now);
        send(s.world,p.getUuid(),p,s,CAUGHT,now,null,null,0);
    }
    /** It holds no one (drawn tight on no one, or the last it held let go of): over NET_EMPTY ticks from now, its user let go of now, its cooldown from its end. */
    private static void empty(ServerPlayerEntity p,Cast s,long now){
        s.phase=0;s.end=now+NET_EMPTY;s.ready=NoCooldownState.enabled(p)?s.end:netReady(s.end);
    }
    /** Whom it caught, this tick: dragged in (one here; a player's own client drags them) and held where it laid them; let go of if they are off it ({@link #off}). */
    private static void hold(ServerPlayerEntity p,Cast s,long now){
        List<LivingEntity> freed=null;
        long into=now-s.tight;
        for(var it=s.caught.iterator();it.hasNext();){
            var c=it.next();var e=c.e;
            if(off(c,s,into)){
                it.remove();release(s,c,now);
                if(freed==null)freed=new ArrayList<>();freed.add(e);
                continue;
            }
            e.fallDistance=0;
            if(c.own()||StarPlatinumTimeStop.stopped(e))continue;
            // dragged here: where it is due as this tick ends, moved there as a body moves (blocks in the way stop it), its own way stilled
            Vec3d to=into<NET_PULL?c.at(into):c.home;
            e.move(MovementType.SELF,to.subtract(e.getPos()));
            e.setVelocity(Vec3d.ZERO);e.velocityModified=true;
            if(e instanceof MobEntity mob)mob.getNavigation().stop();
            c.put=e.getPos();
        }
        if(freed==null)return;
        // (the last it held let go of: it holds no one now)
        if(s.caught.isEmpty())empty(p,s,now);
        send(s.world,p.getUuid(),p,s,FREED,now,freed,null,0);
    }
    /** Whether one it caught is let go of now (see {@link #hold}). */
    private static boolean off(Caught c,Cast s,long into){
        var e=c.e;
        if(!e.isAlive()||e.isRemoved()||e.getWorld()!=s.world||e.hasVehicle()||e.isSpectator()||!MapGate.enabled(e.getWorld())
            ||e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q))return true;
        // out of it by their evasive; held by something else (a grab, a cutscene, stopped time); pulled home by a piece of the floor
        if(CombatManager.untouchable(e)||dev.sangwoo.celestialfall.xchara.XCharaPull.caught(e)||CrazyDiamondPunch.held(e))return true;
        // a player out of the bind by their evasive (it gets them out of every incapacitation); not at the squeeze, as the
        // bind has just run its length then
        if(netBound(into)&&e instanceof ServerPlayerEntity v&&!CombatManager.incapacitated(v)&&!StarPlatinumTimeStop.stopped(v))return true;
        // dragged here: moved off where this put it as the last tick ended (a launch, a pull)
        if(!c.own())return e.getPos().distanceTo(c.put)>NET_DRIVEN;
        // a player: their own client drags them, the server sees where late: off the way in (until well past the time
        // the word and their moves take), then off their place
        return offWay(e.getX(),e.getZ(),into<NET_PULL+10?c.from:c.home,c.home)>NET_OFF;
    }
    /** How far ({@code x}, {@code z}) is off the flat way from {@code a} to {@code b} (blocks). */
    private static double offWay(double x,double z,Vec3d a,Vec3d b){
        double ax=a.x,az=a.z,bx=b.x-ax,bz=b.z-az,len=bx*bx+bz*bz;
        double u=len<1e-9?0:MathHelper.clamp(((x-ax)*bx+(z-az)*bz)/len,0,1);
        return Math.hypot(x-(ax+bx*u),z-(az+bz*u));
    }
    /** One it held is let go of now: the bind that was to last until the squeeze ends here (one that lasts longer, from something else, stays). */
    private static void release(Cast s,Caught c,long now){
        var e=c.e;
        if(e.isAlive()&&!e.isRemoved()&&s.tight!=NEVER)CombatManager.cut(e,s.tight+NET_PULL+NET_BIND,now);
    }
    /**
     * The squeeze: NET_DAMAGE to each it still holds that had no guard up as it was drawn tight (their guard takes it whole:
     * heard and seen taking it), and it is let go of; its cooldown from its end.
     */
    private static void squeeze(ServerPlayerEntity p,Cast s,long now){
        List<LivingEntity> hit=new ArrayList<>();List<Integer> did=new ArrayList<>();List<LivingEntity> freed=null;
        var type=s.world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(NET);
        long into=now-s.tight;
        for(var c:s.caught){
            var e=c.e;
            if(off(c,s,into)){release(s,c,now);if(freed==null)freed=new ArrayList<>();freed.add(e);continue;}
            if(c.guarded){shield(e);hit.add(e);did.add(GUARDED);continue;}
            e.timeUntilRegen=0;
            if(!CombatManager.damageWithoutKnockback(e,new DamageSource(type,p),NET_DAMAGE)){hit.add(e);did.add(RESISTED);continue;}
            p.onAttacking(e);feedback(p,e,NET_DAMAGE,s.yaw);
            hit.add(e);did.add(STRUCK);
        }
        if(freed!=null)send(s.world,p.getUuid(),p,s,FREED,now,freed,null,0);
        s.phase=0;s.end=now+NET_LOOSE;s.ready=NoCooldownState.enabled(p)?s.end:netReady(s.end);
        send(s.world,p.getUuid(),p,s,SQUEEZED,now,hit,did,0);
        s.caught.clear();
    }
    /** A guard takes the squeeze: heard and seen taking it, as CombatManager.guardTakes shows one (whichever way it faces). */
    private static void shield(LivingEntity e){
        if(!(e.getWorld() instanceof ServerWorld world))return;
        world.playSound(null,e.getX(),e.getY(),e.getZ(),SoundEvents.ITEM_SHIELD_BLOCK,e instanceof ServerPlayerEntity?SoundCategory.PLAYERS:SoundCategory.HOSTILE,.85f,1.15f);
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,e.getX(),e.getY()+1.15,e.getZ(),9,.25,.22,.15,.07);
    }
    /** Stopped short: nothing more is done, whoever it holds is let go of now, its cooldown from now. */
    private static void stop(ServerPlayerEntity p,Cast s,long now,int why){
        for(var c:s.caught)release(s,c,now);
        s.caught.clear();
        s.phase=0;s.end=now;s.ready=NoCooldownState.enabled(p)?now:netReady(now);
        send(s.world,p.getUuid(),p,s,STOPPED,now,null,null,why);
    }
    /** Its user is gone from its world: as stopped, without them. */
    private static void lose(UUID user,Cast s,long now){
        for(var c:s.caught)release(s,c,now);
        s.caught.clear();
        s.phase=0;s.end=now;s.ready=netReady(now);
        send(s.world,user,null,s,STOPPED,now,null,null,AWAY);
        CASTS.remove(user);
    }
    /** Its user's own damage number for its harm (as the server sends every hit's: KagenoManager.DAMAGE; held back in stopped time). */
    private static void feedback(ServerPlayerEntity p,LivingEntity e,float amount,float yaw){
        if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
            var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(yaw);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
        }
    }
    /**
     * Tells every player near the user (and the user, and whom it holds) of the net: as it is thrown, where its middle is;
     * as it is drawn tight, whom it caught (where each stood, where it drags them, whether a guard was up); whom it let
     * go of; what the squeeze did to each; why it was stopped. Each says when it is over and ready again.
     */
    private static void send(ServerWorld world,UUID user,ServerPlayerEntity p,Cast s,int type,long now,List<LivingEntity> some,List<Integer> did,int why){
        List<LivingEntity> them=new ArrayList<>();
        if(type==CAUGHT)for(var c:s.caught)them.add(c.e);
        else if(some!=null)them.addAll(some);
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&!them.contains(viewer)&&(p==null?viewer.squaredDistanceTo(s.center)>128*128:viewer.squaredDistanceTo(p)>128*128))continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeUuid(user);b.writeIdentifier(world.getRegistryKey().getValue());
            b.writeLong(s.start);b.writeLong(now);b.writeFloat(s.yaw);
            b.writeDouble(s.center.x);b.writeDouble(s.center.y);b.writeDouble(s.center.z);
            b.writeLong(s.end);b.writeLong(s.ready);b.writeByte(why);
            b.writeVarInt(them.size());
            for(int i=0;i<them.size();i++){
                var e=them.get(i);b.writeInt(e.getId());
                if(type==CAUGHT){
                    var c=s.caught.get(i);
                    b.writeBoolean(c.guarded);
                    b.writeDouble(c.from.x);b.writeDouble(c.from.y);b.writeDouble(c.from.z);
                    b.writeDouble(c.home.x);b.writeDouble(c.home.y);b.writeDouble(c.home.z);
                }else if(type==SQUEEZED)b.writeByte(did==null||i>=did.size()?STRUCK:did.get(i));
            }
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    /** For the checks: {phase, start, tight, end, ready, how many it holds}, or null (none thrown). */
    public static long[] describe(PlayerEntity p){
        var s=p==null?null:CASTS.get(p.getUuid());
        return s==null?null:new long[]{s.phase,s.start,s.tight,s.end,s.ready,s.caught.size()};
    }
}
