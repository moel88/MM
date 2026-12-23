package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.map.MapGate;
import dev.sangwoo.celestialfall.training.TrainingDummyEntity;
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
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.stand.StoneFreeRules.*;

/**
 * Stone Free's T, the severing thread, on the server (2.205.0, user request: "이번에 T스킬 실을 날려서 적을 맞추면 묶고 팔이나
 * 다리를 절단후 출혈 데미지 5초 절단당한 상대는 다리가 절단당했으면 이속이 30%느려지고 팔이 절단 당했으면 공격력이 30%
 * 감소해 절단당한 부위는 10초뒤에 돌아와 이것도 고퀄리티로 만들어줘"; what was asked before it was made and how it was
 * answered: StoneFreeRules).
 * <p>
 * The thread. T pressed with the stand out (tapped: an arm; held T_HOLD ticks: a leg), the stand throws a thread the
 * way its user faced as it began; its user walks freely the while, as through R. SEVER_CONTACT ticks on it catches the
 * first one in its way ({@link StoneFreeRules#severLane}: level, SEVER_REACH long, in sight, the PvP rule, judged where
 * its presser saw them as R's fist is) or, no one there, is reeled back in. Whom it catches it winds round and holds
 * bound SEVER_BIND ticks (an incapacitation: a player can do nothing, a training dummy stops, a mob stands still), and
 * then it cuts: SEVER_DAMAGE, a harm no guard stops, and the part is off them ({@link #sever}). The part is the one
 * asked for, but an arm whichever was asked if they had their guard up as the thread reached them (the user's answer:
 * "가드하면 무조건 팔만 잘리게"): the guard stops nothing of it and takes no wear, whichever way it faces, a perfect one
 * too. Its cooldown runs from its end: the thread reeled in after the cut or after catching no one, or snapped.
 * <p>
 * The thread snaps before it cuts, and nothing is cut, if its user is struck, staggered or held, puts the stand away or
 * starts its rush; if whom it holds dies, leaves, comes to be more than SEVER_LEASH blocks off, or gets out of the hold
 * by their evasive (which gets a player out of every incapacitation); or if the cut does them no harm (none may come
 * to them). Whom it held is let go as it snaps (CombatManager.cut: the second's hold ends there; seen in the two-player
 * check, where one stood held the rest of the second by a thread already snapped).
 * <p>
 * Cut ({@link Severed}), for SEVER_LASTS ticks from the cut: one whose arm is off deals SEVER_DEALT of the harm they
 * would ({@link #scale}, on everything they deal as X Chara's weakening is; {@link #factor} for the skills that work
 * out their harm beforehand), one whose leg is off walks SEVER_SLOW slower (an attribute modifier, {@link #SLOW}).
 * Then the part is back. Cut again on the same part, its time starts over; on the other, both are off. And they bleed:
 * BLEED_DAMAGE every BLEED_EVERY ticks, BLEED_TICKS times from the cut ({@link #BLEED}: a harm neither guard nor
 * armour stops, dealt in the name of who cut them, quiet, with no knockback). A tick of the bleed is not a blow: it
 * counts for no hit count and cuts nothing short that they are doing ({@link #dripping}; else Y held, which takes a
 * second, could never be finished by one bleeding, and it is what stops a bleed: {@link #staunch}), and it does not
 * stop their step either (the game's no_impact tag: without it each tick sent a player their speed anew, which stops
 * them for a moment, and one with a leg off walked 36 % slower through the bleed in the two-player check, not the 30 %
 * asked). A harm dealt in someone's name, it is SEVER_DEALT of itself while who cut them has an arm off. Cut again while
 * bleeding, the bleed starts over (it does not stack). All of it ends with their death or their leaving.
 */
public final class StoneFreeSever {
    public static final Identifier EVENT=CelestialFall.id("stone_free_sever_event_v1");
    /** What is off whom, and their bleed, for every client near them. */
    public static final Identifier STATE=CelestialFall.id("stone_free_severed_v1");
    /** Said by a server that takes Stone Free's T (a receiver of nothing, as StoneFreePunch.ENGINE): a client predicts the throw only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("stone_free_t_v1");
    /** The event's kinds: the thread is thrown, catches someone, catches no one, cuts, snaps. */
    public static final int CAST=0,CAUGHT=1,MISSED=2,CUT=3,SNAPPED=4;
    /** Why it snapped: its user was struck or held; the stand went in (or its rush began); whom it held got out, came too far off, is gone, or the cut did them no harm. */
    public static final int STRUCK=0,AWAY=1,ESCAPED=2,FAR=3,GONE=4,RESISTED=5;
    /** The state's kinds: told again; a part just cut off; a part back; the bleed stopped by sewing; all of it over (dead or gone). */
    public static final int TOLD=0,SEVERED=1,RETURNED=2,STAUNCHED=3,ENDED=4;
    /** The cut's harm (bypasses_shield: no guard stops it; its death message the game's for a player's blow). */
    public static final RegistryKey<DamageType> SEVER=RegistryKey.of(RegistryKeys.DAMAGE_TYPE,CelestialFall.id("stone_free_sever"));
    /** The bleed's harm (bypasses_shield and bypasses_armor). */
    public static final RegistryKey<DamageType> BLEED=RegistryKey.of(RegistryKeys.DAMAGE_TYPE,CelestialFall.id("stone_free_bleed"));
    /** The slow walk of one whose leg is off (the client knows a slowed player's speed by it: StandClient.skillSlowed). */
    public static final UUID SLOW=UUID.fromString("3b9e6f52-1c47-4d0a-8f2e-5a7c9d1e4b60");
    private static final long NEVER=Long.MIN_VALUE/4;
    private static final int RATE=20;
    private static final class Cast {
        final ServerWorld world;
        /** When it began, when it is over (the thread reeled in), and the tick it is ready again. */
        long start=NEVER,end=NEVER,ready;float yaw;boolean held;
        /** The press's delta (engine.Rewind.delta; negative: untimed): whom it catches is judged where its presser saw them. */
        long delta=-1;
        /** 0: none or reeling in; 1: the thread in flight; 2: holding whom it caught. */
        int phase;
        LivingEntity target;long caught=NEVER;int part;
        int window,presses;
        Cast(ServerPlayerEntity p){world=p.getServerWorld();}
        boolean on(long now){return phase!=0||now<end;}
    }
    private static final Map<UUID,Cast> CASTS=new HashMap<>();
    /** What is off one cut, since and until when, and their bleed. */
    private static final class Severed {
        final LivingEntity entity;final ServerWorld world;
        long armSince=NEVER,armUntil=NEVER,legSince=NEVER,legUntil=NEVER,bleedSince=NEVER,bleedUntil=NEVER;
        /** Who cut them (the bleed is dealt in their name), and the way the thread came. */
        UUID by;float yaw;
        Severed(LivingEntity e){entity=e;world=(ServerWorld)e.getWorld();}
        boolean arm(long now){return now<armUntil;}
        boolean leg(long now){return now<legUntil;}
        boolean bleeding(long now){return now<=bleedUntil&&bleedSince!=NEVER;}
    }
    private static final Map<UUID,Severed> SEVERED_ONES=new HashMap<>();
    private static boolean dripping;
    private StoneFreeSever(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(StoneFreeSever::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->CASTS.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{CASTS.clear();SEVERED_ONES.clear();});
    }
    /** Whether T is this player's thread: Stone Free's user with it out, alive, on the map. */
    public static boolean severs(PlayerEntity p){
        return p!=null&&MapGate.enabled(p.getWorld())&&StandManager.stoneFree(p)&&((StandHolder)p).botand$isStandOut()&&p.isAlive()&&!p.isSpectator();
    }
    private static Cast state(ServerPlayerEntity p){
        var s=CASTS.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Cast(p);CASTS.put(p.getUuid(),s);}
        return s;
    }
    /** Whether this player's stand is at its thread now: thrown, holding someone, or being reeled in. */
    public static boolean severing(PlayerEntity p){var s=p==null?null:CASTS.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.on(p.getWorld().getTime());}
    /** The tick this player's thread is ready again (0 if they have not thrown it). */
    public static long ready(PlayerEntity p){var s=CASTS.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not Stone Free (StandManager): its cooldown is gone. */
    public static void forget(PlayerEntity p){var s=CASTS.get(p.getUuid());if(s!=null)s.ready=0;}

    /** The thread on the combat engine (engine.Attacks.Skill): T with its presser's time, tapped (SkillKeys.TAP: an arm) or held (HOLD: a leg), taken as it comes. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.T&&StandManager.stoneFree(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            return pressed(p,pressed,flags==dev.sangwoo.celestialfall.engine.SkillKeys.HOLD);
        }
    };
    /** T at {@code pressed} on its presser's clock (negative: none), tapped or held, counted against RATE. Returns whether the thread was thrown. */
    static boolean pressed(ServerPlayerEntity p,long pressed,boolean held){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,pressed,held);
    }
    /** T: the thread is thrown now if it may be (pressed at {@code pressed} on its presser's clock; negative: none). Returns whether it was. */
    public static boolean request(ServerPlayerEntity p,long pressed,boolean held){
        if(!severs(p)||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p)||StarPlatinumRush.rushing(p)||StoneFreePunch.punching(p)||StoneFreeLasso.lassoing(p)||StoneFreeBeatdown.opening(p))return false;
        var s=state(p);long now=p.getWorld().getTime();boolean free=NoCooldownState.enabled(p);
        if(s.on(now)||now<s.ready&&!free)return false;
        s.start=now;s.yaw=MathHelper.wrapDegrees(p.getYaw());s.held=held;s.phase=1;s.target=null;s.caught=NEVER;s.part=held?LEG:ARM;
        s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        // (shown resting from the press on as if it cut: its end is known as it catches no one, cuts or snaps)
        s.end=now+SEVER_LENGTH;s.ready=free?s.end:severReady(s.end);
        // (2.222.0) its basic attack's punch in flight gives way to it
        StoneFreeAttack.yieldTo(p);
        send(p,s,CAST,null,0);
        return true;
    }
    private static void tick(MinecraftServer server){
        for(var entry:new ArrayList<>(CASTS.entrySet())){
            var p=server.getPlayerManager().getPlayer(entry.getKey());var s=entry.getValue();
            if(p==null||p.getServerWorld()!=s.world){CASTS.remove(entry.getKey());continue;}
            long now=p.getWorld().getTime();
            if(s.phase==0)continue;
            if(!severs(p)||HitStun.stunned(p)||CombatManager.actionLocked(p)||StarPlatinumRush.rushing(p)){snap(p,s,now,severs(p)?STRUCK:AWAY);continue;}
            if(s.phase==1){if(now>=s.start+SEVER_CONTACT)contact(p,s,now);continue;}
            var e=s.target;
            if(now>=s.caught+SEVER_BIND){cut(p,s,now);continue;}
            if(e==null||e.isRemoved()||!e.isAlive()||e.getWorld()!=s.world){snap(p,s,now,GONE);continue;}
            if(e.squaredDistanceTo(p)>SEVER_LEASH*SEVER_LEASH){snap(p,s,now,FAR);continue;}
            // (out of the hold by their evasive: the thread holds no one)
            if(e instanceof ServerPlayerEntity v&&!CombatManager.incapacitated(v)&&!StarPlatinumTimeStop.stopped(v))snap(p,s,now,ESCAPED);
        }
        ticked(server);
    }
    /** The first one in the thread's way (the nearest, to its near side), in sight, or null: by where they stood at {@code then} (GoldRewind; now: as they stand). */
    private static LivingEntity first(ServerPlayerEntity p,Cast s,long then){
        var world=p.getServerWorld();long now=world.getTime();Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(SEVER_REACH+2+GoldRewind.grow(then,now)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=GoldRewind.feet(e,then,now).subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!severLane(ahead,d.dotProduct(right),d.y,half)||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** Whether {@code e} has a guard up now, whichever way it faces (a player's or a boss's, a training dummy's; nothing else has one). */
    static boolean guarding(LivingEntity e){
        if(e instanceof ServerPlayerEntity v)return CombatManager.guarding(v);
        return e instanceof TrainingDummyEntity d&&d.guarding()&&d.brokenUntil()<=d.getWorld().getTime();
    }
    /** The thread has run out to where it catches: the first one in its way is wound round and held, or no one is and it is reeled in. */
    private static void contact(ServerPlayerEntity p,Cast s,long now){
        var e=first(p,s,GoldRewind.then(now,s.delta));
        // (untouchable from their evasive: it goes through them as every blow does)
        if(e==null||CombatManager.untouchable(e,p)){
            s.phase=0;s.end=s.start+SEVER_MISSED;s.ready=NoCooldownState.enabled(p)?s.end:severReady(s.end);
            send(p,s,MISSED,null,0);return;
        }
        s.part=severPart(s.held,guarding(e));
        s.phase=2;s.target=e;s.caught=now;
        s.end=now+SEVER_BIND+SEVER_REEL;s.ready=NoCooldownState.enabled(p)?s.end:severReady(s.end);
        CombatManager.incapacitate(e,SEVER_BIND,SEVER_BIND,1);
        send(p,s,CAUGHT,e,0);
    }
    /** The second's hold is over: the thread cuts the part off whom it holds, and is reeled in. */
    private static void cut(ServerPlayerEntity p,Cast s,long now){
        var e=s.target;
        if(e==null||e.isRemoved()||!e.isAlive()||e.getWorld()!=s.world){snap(p,s,now,GONE);return;}
        var blow=new DamageSource(s.world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(SEVER),p);
        e.timeUntilRegen=0;
        if(!CombatManager.damageWithoutKnockback(e,blow,SEVER_DAMAGE)){snap(p,s,now,RESISTED);return;}
        p.onAttacking(e);feedback(p,e,SEVER_DAMAGE,s.yaw,true);
        s.phase=0;s.end=now+SEVER_REEL;s.ready=NoCooldownState.enabled(p)?s.end:severReady(s.end);
        if(e.isAlive())sever(e,s.part,p,s.yaw);
        send(p,s,CUT,e,0);
        s.target=null;
    }
    /**
     * The thread snaps before it cuts: nothing is cut, its cooldown runs from now, and whom it held is let go there (the
     * second's hold that was to last until the cut ends now, CombatManager.cut: one that lasts longer, from something
     * else, stays).
     */
    private static void snap(ServerPlayerEntity p,Cast s,long now,int why){
        var e=s.target;
        if(e!=null&&s.phase==2&&e.isAlive()&&!e.isRemoved())CombatManager.cut(e,s.caught+SEVER_BIND,now);
        s.phase=0;s.end=now;s.ready=NoCooldownState.enabled(p)?now:severReady(now);
        send(p,s,SNAPPED,e,why);
        s.target=null;
    }
    /** A blow landed on this player (HitStun.attackerDamaged, as the other stands' moves; a stagger or an incapacitation: CombatManager): their thread not yet cut snaps. */
    public static void struck(ServerPlayerEntity p){
        var s=CASTS.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()||s.phase==0)return;
        snap(p,s,p.getWorld().getTime(),STRUCK);
    }
    /**
     * Its user's own damage number for its harm (as the server sends every hit's: KagenoManager.DAMAGE; held back in
     * stopped time). The cut's comes with the blood streak every hit's has, flung on the way the thread came; a second
     * of the bleeding's comes without one (it is no blow from anywhere: seen in the game, a red streak shot out of the
     * one bleeding along the old thread's way each second; the wound's own spurt is drawn by the client, StoneSeverFx).
     */
    private static void feedback(ServerPlayerEntity p,LivingEntity e,float amount,float yaw,boolean streak){
        if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
            var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(yaw);if(!streak)b.writeBoolean(false);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
        }
    }
    /**
     * Tells every player near the user (and the user, and whom the thread holds) of the thread: as it is thrown, how far
     * off the first one in its way stands now ({@code aim}: to their near side; NaN: no one); as it catches someone, who
     * and which part it will cut; as it cuts, whom; as it snaps, why. Each says when it is over and ready again.
     */
    private static void send(ServerPlayerEntity p,Cast s,int type,LivingEntity other,int why){
        var world=p.getServerWorld();long now=world.getTime();
        float aim=Float.NaN;
        if(type==CAST){var e=first(p,s,now);if(e!=null)aim=(float)(e.getPos().subtract(p.getPos()).dotProduct(Vec3d.fromPolar(0,s.yaw))-e.getWidth()*.5);}
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer!=other&&viewer.squaredDistanceTo(p)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeUuid(p.getUuid());b.writeIdentifier(world.getRegistryKey().getValue());
            b.writeLong(s.start);b.writeLong(now);b.writeFloat(s.yaw);b.writeBoolean(s.held);b.writeLong(s.end);b.writeLong(s.ready);
            b.writeInt(other==null?-1:other.getId());b.writeLong(s.caught);b.writeByte(s.part);b.writeByte(why);b.writeFloat(aim);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }

    // ───────────────────────────── cut: the part off, the bleed ─────────────────────────────

    private static Severed of(LivingEntity e){
        if(SEVERED_ONES.isEmpty()||e==null)return null;
        var w=SEVERED_ONES.get(e.getUuid());return w==null||w.entity!=e?null:w;
    }
    /** Whether {@code e}'s arm is off now: they deal SEVER_DEALT of the harm they would. */
    public static boolean armOff(LivingEntity e){var w=of(e);return w!=null&&w.arm(w.world.getTime());}
    /** Whether {@code e}'s leg is off now: they walk SEVER_SLOW slower. */
    public static boolean legOff(LivingEntity e){var w=of(e);return w!=null&&w.leg(w.world.getTime());}
    /** Whether {@code e} bleeds now. */
    public static boolean bleeding(LivingEntity e){var w=of(e);return w!=null&&w.bleeding(w.world.getTime());}
    /** Whether a tick of a bleed is being dealt now: it is no blow (LivingCombatMixin: no hit counted, nothing they do cut short). */
    public static boolean dripping(){return dripping;}
    /** What of its harm one deals with their arm off or on (SEVER_DEALT or 1): for the skills that work out their harm beforehand (XCharaWeaken.factor). */
    public static float factor(LivingEntity dealer){return armOff(dealer)?SEVER_DEALT:1;}
    /**
     * The harm {@code amount} from {@code source} comes to on {@code victim}: SEVER_DEALT of it if whoever deals it has
     * an arm off (LivingCombatMixin, as X Chara's weakening is taken: not harm no one may be kept from, nor what
     * stopped time gives back as it moves again, which was taken as it was kept).
     */
    public static float scale(LivingEntity victim,DamageSource source,float amount){
        if(SEVERED_ONES.isEmpty()||victim==null||victim.getWorld().isClient||source==null||!Float.isFinite(amount)||amount<=0)return amount;
        if(source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)||StarPlatinumTimeStop.settling()||!MapGate.enabled(victim.getWorld()))return amount;
        return severedHarm(amount,source.getAttacker() instanceof LivingEntity a&&a!=victim&&armOff(a));
    }
    /** {@code by}'s thread cuts {@code part} off {@code e} now: it is off SEVER_LASTS ticks (from now, if it was off already), and they bleed from now. */
    public static void sever(LivingEntity e,int part,ServerPlayerEntity by,float yaw){
        if(!(e.getWorld() instanceof ServerWorld world)||!e.isAlive())return;
        long now=world.getTime();
        var w=SEVERED_ONES.get(e.getUuid());
        if(w==null||w.entity!=e||w.world!=world){if(w!=null)slow(w.entity,false);w=new Severed(e);SEVERED_ONES.put(e.getUuid(),w);}
        if(part==LEG){w.legSince=now;w.legUntil=now+SEVER_LASTS;slow(e,true);}
        else{w.armSince=now;w.armUntil=now+SEVER_LASTS;}
        w.bleedSince=now;w.bleedUntil=now+BLEED_LENGTH;w.by=by==null?null:by.getUuid();w.yaw=yaw;
        tell(w,SEVERED,part,now);
    }
    /** The bleed of {@code e} stops now (Stone Free's Y held, as its last stitch is drawn tight: "출혈도 즉시 멎게"). What is off them stays off its time. */
    public static void staunch(LivingEntity e){
        var w=of(e);if(w==null)return;
        long now=w.world.getTime();if(!w.bleeding(now))return;
        w.bleedSince=w.bleedUntil=NEVER;
        tell(w,STAUNCHED,0,now);
        if(!w.arm(now)&&!w.leg(now))SEVERED_ONES.remove(e.getUuid());
    }
    private static void ticked(MinecraftServer server){
        if(SEVERED_ONES.isEmpty())return;
        for(var entry:new ArrayList<>(SEVERED_ONES.entrySet())){
            var w=entry.getValue();var e=w.entity;long now=w.world.getTime();
            if(e.isRemoved()||!e.isAlive()||e.getWorld()!=w.world||!MapGate.enabled(w.world)){end(entry.getKey(),w,now);continue;}
            if(w.bleeding(now)&&bleeds(now-w.bleedSince)){
                bleed(server,w);
                if(!e.isAlive()||e.isRemoved()){end(entry.getKey(),w,now);continue;}
            }
            if(w.bleedSince!=NEVER&&now>=w.bleedUntil)w.bleedSince=w.bleedUntil=NEVER;
            if(w.armUntil!=NEVER&&now>=w.armUntil){w.armSince=w.armUntil=NEVER;tell(w,RETURNED,ARM,now);}
            if(w.legUntil!=NEVER&&now>=w.legUntil){w.legSince=w.legUntil=NEVER;slow(e,false);tell(w,RETURNED,LEG,now);}
            if(w.armUntil==NEVER&&w.legUntil==NEVER&&w.bleedSince==NEVER){SEVERED_ONES.remove(entry.getKey());continue;}
            // (told again each second: whoever came near since sees them as they are)
            if((now+e.getId())%20==0)tell(w,TOLD,0,now);
        }
    }
    private static void end(UUID id,Severed w,long now){
        SEVERED_ONES.remove(id);slow(w.entity,false);
        w.armSince=w.armUntil=w.legSince=w.legUntil=w.bleedSince=w.bleedUntil=NEVER;
        tell(w,ENDED,0,now);
    }
    /** A tick of the bleed: BLEED_DAMAGE in the name of who cut them (if they are still here), quiet and with no knockback, and no blow ({@link #dripping}). */
    private static void bleed(MinecraftServer server,Severed w){
        var e=w.entity;
        var by=w.by==null?null:server.getPlayerManager().getPlayer(w.by);
        if(by!=null&&(by.getServerWorld()!=w.world||by.isRemoved()))by=null;
        var type=w.world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(BLEED);
        var source=by==null?new DamageSource(type):new DamageSource(type,by);
        // (it neither waits out the moment after another blow nor leaves one of its own behind it)
        int regen=e.timeUntilRegen;e.timeUntilRegen=0;
        boolean was=dripping,dealt;dripping=true;
        try{dealt=CombatManager.damageQuietly(e,source,BLEED_DAMAGE);}finally{dripping=was;}
        e.timeUntilRegen=regen;
        if(dealt&&by!=null)feedback(by,e,BLEED_DAMAGE,w.yaw,false);
    }
    private static void slow(LivingEntity e,boolean on){
        var attr=e.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);if(attr==null)return;
        if(attr.getModifier(SLOW)!=null)attr.removeModifier(SLOW);
        if(on)attr.addTemporaryModifier(new EntityAttributeModifier(SLOW,"Botand Stone Free severed leg",-SEVER_SLOW,EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    /**
     * Tells every player near {@code w}'s one (and them) what is off them and of their bleed as it stands, and what
     * happened ({@code kind}; {@code part}: which part was cut off or is back), with the way the thread came and who
     * cut them (their entity's id; -1: gone).
     */
    private static void tell(Severed w,int kind,int part,long now){
        var e=w.entity;var world=w.world;
        var by=w.by==null?null:world.getServer().getPlayerManager().getPlayer(w.by);
        int byId=by==null||by.getServerWorld()!=world?-1:by.getId();
        for(var viewer:world.getPlayers()){
            if(viewer!=e&&viewer.squaredDistanceTo(e)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,STATE))continue;
            var b=PacketByteBufs.create();
            b.writeByte(kind);b.writeIdentifier(world.getRegistryKey().getValue());b.writeInt(e.getId());b.writeByte(part);b.writeLong(now);
            b.writeLong(w.armSince);b.writeLong(w.armUntil);b.writeLong(w.legSince);b.writeLong(w.legUntil);b.writeLong(w.bleedSince);b.writeLong(w.bleedUntil);
            b.writeFloat(w.yaw);b.writeInt(byId);
            ServerPlayNetworking.send(viewer,STATE,b);
        }
    }
    /** What is off {@code e} and their bleed, for the checks: {arm since, arm until, leg since, leg until, bleed since, bleed until}, or null (nothing). */
    public static long[] state(LivingEntity e){
        var w=of(e);return w==null?null:new long[]{w.armSince,w.armUntil,w.legSince,w.legUntil,w.bleedSince,w.bleedUntil};
    }
}
