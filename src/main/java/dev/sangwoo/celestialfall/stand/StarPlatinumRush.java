package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.map.MapGate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.stand.StarPlatinumRules.*;

/**
 * Star Platinum's rush, its E (2.57.0, user request: "이번에는 e스킬 만들자 e홀드로 사용 할 수 있고 도중에 끊으면 바로
 * 끊겨 러시고 연타를 빠르게 꽂는거야 ... 총 40 데미지 박히면 되고 연타마다 나눠서 꽂히면 돼"; StarPlatinumRules for the
 * timing). The user's client says when E goes down and when it comes up (stand_rush_v1: one byte, 1 down, 0 up) and the
 * server decides: the rush starts as E goes down if it may (the stand out, its user free, the rush ready again), lands a
 * blow every RUSH_EVERY ticks on everyone in its way the way its user faces at that blow (StarPlatinumRules.rushLane, in
 * sight, the PvP rule), each blow holding whom it strikes past the next (HitStun.standHold), and stops the moment E
 * comes up, once its blows have run out, or when its user is struck, sent back or can no longer have the stand out.
 * A punch in flight as E goes down stops short and the rush starts once the stand has turned back to its guard (a few
 * ticks; it is on from E going down, its start then in the future); once it is over a punch waits while its fists go
 * back to the guard (StarPlatinumRules.RUSH_SETTLE).
 * Its user turns and walks through it at a tenth of their speed (user request: "방향전환 걷기는 다 되지만 이동속도가 90%
 * 느려져": RUSH_SLOW, a modifier on their speed) and cannot run, jump or punch. A blow on a guard is taken by the guard;
 * none knocks back, and only the first a target takes cries out (the rush's own sound carries the rest). Its cooldown
 * runs from its end. Every viewer within 128 blocks is told when it starts, each blow (whom it struck, which of them on
 * their guard) and when it ends (stand_rush_event_v1); the clients draw the barrage and play its sound.
 * <p>
 * Since 2.147.0 it runs Gold Experience's muda rush as well (GoldExperienceRules: a little slower, a little weaker and
 * shorter): the same E, the same word to the clients, with whose rush it is at its end (KIND; a client from before
 * reads no further than it knows). Since 2.154.0 Gold Experience's punches (GoldExperienceAttack) give way to it as Star
 * Platinum's do, and wait for its fists to be back in the guard.
 * <p>
 * Since 2.170.0 it runs Crazy Diamond's rush too (CrazyDiamondRules: between the other two, a little weaker than Star
 * Platinum's and stronger than Gold Experience's), its kind DIAMOND at the word's end (a client from before 2.170.0 takes
 * it for Star Platinum's). Crazy Diamond has no punches of its own yet (its user's attack key is their bare hands): its
 * rush starts at once.
 * <p>
 * Since 2.199.0 it runs Stone Free's rush too (StoneFreeRules: the longest and the slowest of the four, as long as the
 * recording its user sent), its kind STONE at the word's end (a client from before 2.199.0 takes it for Star
 * Platinum's). Stone Free has no punches of its own (its user's attack key is their bare hands): its rush starts at once.
 */
public final class StarPlatinumRush {
    public static final Identifier INPUT=CelestialFall.id("stand_rush_v1"),EVENT=CelestialFall.id("stand_rush_event_v1");
    /** It starts; a blow lands (whom it struck); it ends (let go, run out or stopped short). */
    public static final int START=0,BLOW=1,END=2;
    /** Whose rush: Star Platinum's, Gold Experience's (2.147.0), Crazy Diamond's (2.170.0) or Stone Free's (2.199.0). */
    public static final int STAR=RushKinds.STAR,GOLD=RushKinds.GOLD,DIAMOND=RushKinds.DIAMOND,STONE=RushKinds.STONE;
    /** Its user's slow walk (StarPlatinumRules.RUSH_SLOW; the client keeps its lens still while it is on). */
    public static final UUID SLOW=UUID.fromString("9d3c2f61-6c47-4e0a-8a55-1f6b7d2e4c90");
    /** At most this many presses and releases a second are heard. */
    static final int RATE=20;
    private static final class State {
        final ServerWorld world;State(ServerPlayerEntity p){world=p.getServerWorld();}
        /**
         * Whether it is on (from when E went down: it starts once a punch it stopped short is back in its guard), when
         * it starts, when the last one ended and the tick it is ready again after it.
         */
        boolean on;long start=-1000,ended=-1000,ready;
        /** Whose rush it is, or last was (STAR, GOLD, DIAMOND or STONE). */
        int kind;
        /** (2.172.0) Whether its blows heal whom they strike (Crazy Diamond's, begun in its restoration mode: CrazyDiamondMode). */
        boolean heal;
        /** E is down while the heavy punch is in flight (2.59.0): the rush starts once it is over, if E is still down. */
        boolean waiting;
        /** Whom it has struck so far (their first blow cries out, the rest are quiet). */
        final Set<UUID> struck=new HashSet<>();
        /** (2.159.0) Its start on its presser's clock (its blows judged where they saw their targets), and whether its press had a time. */
        long startPressed;boolean timed;
        /** (2.159.0) How far behind its presser's clock E's press came (ticks; -1: it had no time), kept for a start that waits for a skill in flight. */
        long delta=-1;
        /** (2.238.0) How many ticks of it have been erased (skip): its start is that much sooner than the one its news names it by. */
        long skipped;
        int window,presses;
    }
    private static final Map<UUID,State> STATES=new HashMap<>();
    private StarPlatinumRush(){}

    public static void initialize(){
        ServerPlayNetworking.registerGlobalReceiver(INPUT,(server,player,handler,buf,response)->{
            if(buf.readableBytes()!=1)return;
            boolean down=buf.readByte()!=0;
            server.execute(()->{
                var s=state(player);int second=server.getTicks()/20;
                if(s.window!=second){s.window=second;s.presses=0;}
                // a release is always heard (a rush must never run on for want of one)
                if(down&&++s.presses>RATE)return;
                if(down)start(player);else release(player);
            });
        });
        ServerTickEvents.END_SERVER_TICK.register(StarPlatinumRush::tick);
        // (2.159.0) its E through the combat engine's input: pressed and let go with their presser's time
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        dev.sangwoo.celestialfall.engine.TimeSkip.register(StarPlatinumRush::skip);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{slow(handler.player,false);STATES.remove(handler.player.getUuid());});
        ServerLifecycleEvents.SERVER_STOPPED.register(server->STATES.clear());
    }
    private static State state(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new State(p);STATES.put(p.getUuid(),s);}
        return s;
    }
    /** Whose rush this player's E is now: Star Platinum's, Gold Experience's, (2.170.0) Crazy Diamond's or (2.199.0) Stone Free's with the stand out, alive, on the map; -1 if none. */
    public static int may(PlayerEntity p){
        if(StarPlatinumAttack.punches(p))return STAR;
        if(p==null||!MapGate.enabled(p.getWorld())||!((StandHolder)p).botand$isStandOut()||!p.isAlive()||p.isSpectator())return -1;
        return StandManager.goldExperience(p)?GOLD:StandManager.crazyDiamond(p)?DIAMOND:StandManager.stoneFree(p)?STONE:-1;
    }
    /** Whose rush this player's is, or last was (STAR, GOLD, DIAMOND or STONE). */
    public static int kind(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?STAR:s.kind;}
    /** Each kind's numbers (RushKinds: pure, the client and the tests read them too). */
    static boolean blowAt(int kind,long age){return RushKinds.blowAt(kind,age);}
    public static int length(int kind){return RushKinds.length(kind);}
    public static float total(int kind){return RushKinds.total(kind);}
    static float damage(int kind){return RushKinds.damage(kind);}
    static int hold(int kind){return RushKinds.hold(kind);}
    static long readyAfter(int kind,long end){return RushKinds.readyAfter(kind,end);}
    public static String stand(int kind){return RushKinds.stand(kind);}
    /** (2.172.0) Whether this player's rush (on now) heals whom it strikes: no threat (BossThreats). */
    public static boolean heals(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s!=null&&s.on&&s.heal;}
    /**
     * Whether this player's stand is rushing now; (2.241.0) or at King Crimson's heavy blows, its E, which hold and lock its
     * user as a rush does and end as it does (KingCrimsonHeavy: whoever asks this, {@link #begun} or {@link #struck} asks it
     * of them too).
     */
    public static boolean rushing(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s!=null&&s.on||KingCrimsonHeavy.striking(p);}
    /** (2.240.0) When this player's rush began (the server's tick; the last one's if none is on). */
    public static long begun(PlayerEntity p){if(KingCrimsonHeavy.striking(p))return KingCrimsonHeavy.begun(p);var s=p==null?null:STATES.get(p.getUuid());return s==null?0:s.start;}
    /** The tick this player's rush (on now) began its blows' clock, for a boss to read (2.69.0, BossThreats; MIN_VALUE if it is not on). */
    public static long startedAt(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null||!s.on?Long.MIN_VALUE:s.start;}
    /** The tick this player's rush is ready again (0 if they have not rushed). */
    public static long ready(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.ready;}
    /**
     * This player's stand is {@code stand} (2.74.2, StandManager): the cooldown of a rush that is not that stand's is
     * gone (2.147.0: Star Platinum's and Gold Experience's each go with their stand; 2.170.0: and Crazy Diamond's).
     */
    public static void forget(PlayerEntity p,String stand){
        var s=STATES.get(p.getUuid());
        if(s!=null&&!stand(s.kind).equals(stand))s.ready=0;
    }
    /** The tick this player's stand is back in its guard after their last rush, and may punch (StarPlatinumRules.RUSH_SETTLE). */
    public static long freeAt(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.ended+RUSH_SETTLE;}

    /**
     * (2.159.0) The rush on the combat engine (engine.Attacks.Skill): E pressed and let go, each with its presser's time,
     * taken as they come (a blow landed cannot be taken back: a release counts as it comes).
     */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.E&&may(p)>=0;}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
            if(s.window!=second){s.window=second;s.presses=0;}
            if(++s.presses>RATE)return false;
            return start(p,pressed);
        }
        @Override public void release(ServerPlayerEntity p,int code,long t,long pressed){StarPlatinumRush.release(p);}
    };
    /** E goes down: the rush starts if it may. Returns whether it did. */
    public static boolean start(ServerPlayerEntity p){return start(p,-1);}
    /** (2.159.0) The same, pressed at {@code pressed} on its presser's clock (negative: none): its blows are judged where they saw their targets. */
    public static boolean start(ServerPlayerEntity p,long pressed){
        int kind=may(p);
        if(kind<0||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p))return false;
        var s=state(p);long now=p.getWorld().getTime();
        // (the other stand's rush's cooldown is not this one's)
        if(s.on||now<s.ready&&s.kind==kind&&!dev.sangwoo.celestialfall.NoCooldownState.enabled(p))return false;
        // (2.148.0) Gold Experience's overdrive punch is not cut off by its rush: no rush while it is thrown
        if(kind==GOLD&&(GoldExperienceOverdrive.punching(p)||GoldExperienceHeal.active(p)||GoldExperienceBeatdown.opening(p)||GoldExperienceLife.punching(p)))return false;
        // (2.171.0) nor Crazy Diamond's while its punch is thrown (2.172.0: nor while it calls a piece of the floor back)
        if(kind==DIAMOND&&(CrazyDiamondPunch.punching(p)||CrazyDiamondPunch.restoring(p)||CrazyDiamondBeatdown.opening(p)))return false;
        // (2.200.0) nor Stone Free's while its strong punch is thrown
        // (2.205.0) nor while its thread is out (T); (2.208.0) nor its net (H)
        if(kind==STONE&&(StoneFreePunch.punching(p)||StoneFreeSever.severing(p)||StoneFreeLasso.lassoing(p)||StoneFreeBeatdown.opening(p)))return false;
        s.waiting=false;s.delta=pressed>=0?Math.max(0,now-pressed):-1;
        if(kind==STAR){
            // the heavy punch (R, 2.59.0) and the Star Finger (T, 2.60.0) are not cut off: the rush waits for them to be over
            if(now<StarPlatinumAttack.skillOverAt(p)){s.waiting=true;return false;}
            // a punch in flight gives way to it: it starts once the stand has turned back to its guard (StarPlatinumRules.STOP_RETURN)
            StarPlatinumAttack.yieldTo(p);
        }
        // (2.154.0) Gold Experience's punch in flight as well
        else if(kind==GOLD)GoldExperienceAttack.yieldTo(p);
        // (2.184.0) and Crazy Diamond's
        else if(kind==DIAMOND)CrazyDiamondAttack.yieldTo(p);
        // (2.222.0) and Stone Free's
        else if(kind==STONE)StoneFreeAttack.yieldTo(p);
        s.kind=kind;s.ready=0;
        // (2.172.0) its blows heal, begun in the restoration mode (kept so to its end: Y is not heard while it is on)
        s.heal=kind==DIAMOND&&CrazyDiamondMode.on(p);
        // ((2.170.0) Crazy Diamond had no punches of its own to turn back from; since 2.184.0 it turns back as the others do)
        s.on=true;s.start=Math.max(now,kind==STAR?StarPlatinumAttack.guardAt(p):kind==GOLD?GoldExperienceAttack.guardAt(p):kind==DIAMOND?CrazyDiamondAttack.guardAt(p):kind==STONE?StoneFreeAttack.guardAt(p):now);s.struck.clear();
        // (2.159.0) as far behind on its presser's clock as the press came (the wait for the guard the same there)
        s.timed=s.delta>=0;s.startPressed=s.timed?s.start-s.delta:s.start;s.skipped=0;
        p.setSprinting(false);p.clearActiveItem();slow(p,true);
        send(p,s,START,null,null);
        return true;
    }
    /** E comes up: the rush stops at once. */
    public static void release(ServerPlayerEntity p){var s=STATES.get(p.getUuid());if(s==null)return;s.waiting=false;if(s.on)end(p,s,p.getWorld().getTime());}
    /** (2.238.0) Time is erased out of this player's rush (they struck King Crimson's clone: engine.TimeSkip): it goes on from its last fifth, the blows between never struck. */
    private static void skip(ServerPlayerEntity p,long now){
        var s=STATES.get(p.getUuid());if(s==null||!s.on)return;
        int n=dev.sangwoo.celestialfall.engine.TimeSkip.ticks(now-s.start,length(s.kind));
        s.start-=n;s.startPressed-=n;s.skipped+=n;
    }
    /** Its user was struck: the rush stops. */
    public static void struck(ServerPlayerEntity p){release(p);KingCrimsonHeavy.struck(p);}
    private static void tick(MinecraftServer server){
        for(var e:new ArrayList<>(STATES.entrySet())){
            var p=server.getPlayerManager().getPlayer(e.getKey());var s=e.getValue();
            if(p==null||p.getServerWorld()!=s.world){STATES.remove(e.getKey());continue;}
            if(s.waiting&&!s.on&&p.getWorld().getTime()>=StarPlatinumAttack.skillOverAt(p)){s.waiting=false;long now=p.getWorld().getTime();start(p,s.delta>=0?now-s.delta:-1);}
            if(!s.on)continue;
            long now=p.getWorld().getTime(),age=now-s.start;
            if(may(p)!=s.kind||HitStun.stunned(p)||p.isSleeping()||p.hasVehicle()||CombatManager.cinematic(p)){end(p,s,now);continue;}
            p.setSprinting(false);
            if(blowAt(s.kind,age))blow(p,s,now);
            if(age>=length(s.kind))end(p,s,now);
        }
    }
    private static void end(ServerPlayerEntity p,State s,long now){
        // its cooldown from now (none for a player the cooldowns are off for: /botand nocooldown)
        s.on=false;s.ended=now;s.ready=dev.sangwoo.celestialfall.NoCooldownState.enabled(p)?now:readyAfter(s.kind,now);
        slow(p,false);
        // whom it held go at once
        HitStun.releaseStand(p.getUuid());
        send(p,s,END,null,null);
    }
    /**
     * A blow lands: everyone in the rush's way in front of its user now, in sight, is struck and held past the next
     * blow; a guard takes it. Their first blow cries out, the rest are quiet.
     */
    private static void blow(ServerPlayerEntity p,State s,long now){
        if(s.heal){heal(p,s,now);return;}
        var world=p.getServerWorld();float yaw=MathHelper.wrapDegrees(p.getYaw());
        Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,yaw),right=new Vec3d(-f.z,0,f.x);
        var source=world.getDamageSources().playerAttack(p);
        float damage=damage(s.kind);int hold=hold(s.kind);
        List<LivingEntity> struck=new ArrayList<>();List<Boolean> guarded=new ArrayList<>();
        // (2.159.0) each blow judged where its presser saw its targets as it landed there (engine.Swings.seen, Rewind)
        long then=dev.sangwoo.celestialfall.engine.Swings.seen(now,s.startPressed,(int)(now-s.start),s.timed);
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(RUSH_REACH+2+.6*(now-then)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=dev.sangwoo.celestialfall.engine.Rewind.feet(e,then).subtract(at);
            if(!rushLane(d.dotProduct(f),d.dotProduct(right),d.y,e.getWidth()*.5)||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            e.timeUntilRegen=0;
            boolean first=!s.struck.contains(e.getUuid());
            boolean hurt=first?CombatManager.damageWithoutKnockback(e,source,damage):CombatManager.damageQuietly(e,source,damage);
            if(hurt)s.struck.add(e.getUuid());
            // a blow the guard took still lands on the guard (it is not held then: the guard holds)
            boolean onGuard=!hurt&&e instanceof ServerPlayerEntity sp&&CombatManager.guarding(sp);
            if(!hurt&&!onGuard)continue;
            struck.add(e);guarded.add(onGuard);
            if(hurt)HitStun.standHold(p,e,1,now+hold);
        }
        if(!struck.isEmpty())p.onAttacking(struck.get(0));
        send(p,s,BLOW,struck,guarded);
    }
    /**
     * (2.172.0) A blow of a rush begun in the restoration mode: everyone in its way in front of its user now, in sight,
     * heals CrazyDiamondRules.RUSH_HEAL (whoever they are, as Gold Experience's heal: no guard takes it, nothing holds
     * them), but its user and one in their vanilla mode. What each healed goes with the word.
     */
    private static void heal(ServerPlayerEntity p,State s,long now){
        var world=p.getServerWorld();float yaw=MathHelper.wrapDegrees(p.getYaw());
        Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,yaw),right=new Vec3d(-f.z,0,f.x);
        List<LivingEntity> struck=new ArrayList<>();List<Boolean> guarded=new ArrayList<>();List<Float> healed=new ArrayList<>();
        long then=dev.sangwoo.celestialfall.engine.Swings.seen(now,s.startPressed,(int)(now-s.start),s.timed);
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(RUSH_REACH+2+.6*(now-then)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=dev.sangwoo.celestialfall.engine.Rewind.feet(e,then).subtract(at);
            if(!rushLane(d.dotProduct(f),d.dotProduct(right),d.y,e.getWidth()*.5)||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&dev.sangwoo.celestialfall.map.VanillaMode.on(other))continue;
            float before=e.getHealth();e.heal(CrazyDiamondRules.RUSH_HEAL);
            struck.add(e);guarded.add(false);healed.add(Math.max(0,e.getHealth()-before));
        }
        send(p,s,BLOW,struck,guarded,healed);
    }
    /** Its user's slow walk while it lasts (2.241.0: and while King Crimson's heavy blows do). */
    static void slow(ServerPlayerEntity p,boolean on){
        var attr=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);if(attr==null)return;
        if(!on){attr.removeModifier(SLOW);return;}
        if(attr.getModifier(SLOW)==null)attr.addTemporaryModifier(new EntityAttributeModifier(SLOW,"Star Platinum rush slow walk",-RUSH_SLOW,EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    private static void send(ServerPlayerEntity p,State s,int type,List<LivingEntity> struck,List<Boolean> guarded){send(p,s,type,struck,guarded,null);}
    /**
     * Tells every player near the user (and the user, and whoever was struck) of the event; (2.172.0, at the word's end,
     * where a client from before stops reading) whether its blows heal and what each healed.
     */
    private static void send(ServerPlayerEntity p,State s,int type,List<LivingEntity> struck,List<Boolean> guarded,List<Float> healed){
        var world=p.getServerWorld();long now=world.getTime();float yaw=MathHelper.wrapDegrees(p.getYaw());
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer.squaredDistanceTo(p)>128*128&&(struck==null||!struck.contains(viewer)))continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeUuid(p.getUuid());b.writeIdentifier(world.getRegistryKey().getValue());b.writeByte(type);
            // (2.238.0: with time erased out of it, still by the start it was told of first, and as far on as it is)
            b.writeLong(s.start+s.skipped);b.writeLong(now+s.skipped);b.writeFloat(yaw);b.writeLong(s.ready);
            int n=struck==null?0:struck.size();b.writeVarInt(n);
            for(int i=0;i<n;i++){var e=struck.get(i);b.writeInt(e.getId());b.writeDouble(e.getX());b.writeDouble(e.getY());b.writeDouble(e.getZ());b.writeBoolean(guarded.get(i));}
            b.writeByte(s.kind);
            b.writeBoolean(s.heal);
            for(int i=0;i<n;i++)b.writeFloat(healed==null?0:healed.get(i));
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
}
