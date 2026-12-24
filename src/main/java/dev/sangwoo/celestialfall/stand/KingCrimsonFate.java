package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.boss.BossPlayer;
import dev.sangwoo.celestialfall.boss.Bosses;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.CounterStance;
import dev.sangwoo.celestialfall.combat.CutsceneGlow;
import dev.sangwoo.celestialfall.combat.HitCounter;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.engine.Attacks;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.xchara.XCharaPull;
import dev.sangwoo.celestialfall.xchara.XCharaWeaken;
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
 * King Crimson's G, the fate foreseen (2.245.0, user request: "G 스킬을 만들자 G를 2초동안 꾹 누르면 발동이 되고 반격기야 2초가 되기 전에
 * 맞으면 그냥 끊겨 반격기가 성공하면 컷씬이 나오고 …"; KingCrimsonRules has all of it and the numbers), the server's half:
 * <ol>
 * <li>G held, its user glows as before every cutscene (combat.CutsceneGlow, CRIMSON_FATE), for the FATE_HOLD ticks it is to be
 * held: they may only walk, slowly. Let go sooner it is over and nothing has come of it; struck, or taken hold of, it has
 * failed ({@link #glowCut}).</li>
 * <li>The two seconds up ({@link #glowed}), it foresees for FATE_WINDOW ticks, as T does (KingCrimsonCounter: what is a blow it
 * can turn aside, who may strike it and what takes its user are that one's words), whether the key is still down or not.
 * Its user stands where they are. No blow, or one too great for it: it has failed ({@link #fail}: T's penalty, and its
 * cooldown from then).</li>
 * <li>A blow come: it does no harm, and the cutscene begins that same tick ({@link #begin}; one who is in the middle of a
 * cutscene of their own is waited for, FATE_WAITS ticks). Whoever struck is on the ground where they are, facing its user;
 * they stand a step before them in all that is shown of it, and behind them in truth, where they come to stand at its end.
 * Both are held there (StarPlatinumBeatdown.involved: KagenoManager.frozen) and nothing else harms either ({@link
 * #shielded}).</li>
 * <li>King Crimson's fist goes through them from the back (FATE_STAB: FATE_STAB_DAMAGE, KingCrimsonWound), and is drawn out
 * (FATE_RIP: FATE_RIP_DAMAGE): neither takes them below 1 health; what is left of the whole is dealt as it ends
 * (FATE_LENGTH), which may be their death. Both are let go at once, and its cooldown runs from then.</li>
 * </ol>
 * Everyone near is told of each step with all there is to know of it, so that one who hears of it late draws the same
 * (client.stand.CrimsonFate).
 */
public final class KingCrimsonFate {
    public static final Identifier EVENT=CelestialFall.id("king_crimson_fate_event_v1");
    /** Said by a server that takes King Crimson's G (a receiver of nothing, as KingCrimsonPunch.ENGINE): a client predicts it only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("king_crimson_g_v1");
    /** The event's kinds: G goes down; it is let go too soon; it catches a blow from now; the cutscene begins; it has failed; it is over. */
    public static final int BEGUN=0,LET_GO=1,OPENED=2,STARTED=3,FAILED=4,OVER=5;
    /** How it went: as it should (failed: no blow came); its user or its stand was gone; whoever struck could not be come at, or is gone; it failed for a blow too great for it, or something that took its user; it failed for a blow before its two seconds were up. */
    public static final int DONE=0,AWAY=1,GONE=2,BROKEN=3,CUT=4;
    private static final int RATE=20;
    public static final long NEVER=Long.MIN_VALUE/4;
    /** Its user's places at its end: how far behind whoever struck and how far to their left (blocks), the first there is room at. Straight behind them with King Crimson between the two, if it may be. */
    private static final double[][] BACKS={{2.75,0},{2.5,.4},{2.5,-.4},{2.2,.65},{2.2,-.65},{1.95,.8},{1.95,-.8},{1.6,.85},{1.6,-.85}};

    private static final class Fate {
        final ServerWorld world;ServerPlayerEntity user;
        /** 0: none. 1: G is held. 2: it foresees. 3: a blow is caught, its cutscene about to begin. 4: the cutscene. */
        int phase;
        /** When G went down, since when it catches a blow, when it caught it, when its cutscene began; when it is ready again, and when it failed last. */
        long start=NEVER,opened=NEVER,caught=NEVER,began=NEVER,ready,failed=NEVER;
        /** Whoever struck: they, where they stand and the way they face from then on, and whether their own client keeps them there. */
        LivingEntity by;Vec3d spot=Vec3d.ZERO;float yaw;boolean own;
        /** Where its user stood, where they are seen before whoever struck, where they stand behind them, and the way they look from there. */
        Vec3d from=Vec3d.ZERO,front=Vec3d.ZERO,to=Vec3d.ZERO;float lookYaw,lookPitch;
        boolean stabbed,torn;float dealt;
        int window,presses;
        Fate(ServerPlayerEntity p){world=p.getServerWorld();user=p;}
    }
    private static final Map<UUID,Fate> FATES=new HashMap<>();
    /** Whoever struck, by theirs, through its cutscene. */
    private static final Map<UUID,Fate> STAGED=new HashMap<>();
    /** The one its cutscene's own blow is landing on now (shielded lets it through). */
    private static final ThreadLocal<LivingEntity> BLOW=new ThreadLocal<>();
    private KingCrimsonFate(){}

    public static void initialize(){
        Attacks.register(SKILL);
        CounterStance.register(KingCrimsonFate::shows);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(KingCrimsonFate::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{
            var id=handler.player.getUuid();
            var s=STAGED.get(id);if(s!=null)end(s,GONE,s.world.getTime());
            s=FATES.remove(id);if(s!=null&&s.phase!=0)end(s,AWAY,s.world.getTime());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{FATES.clear();STAGED.clear();});
    }
    private static Fate state(ServerPlayerEntity p){
        var s=FATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Fate(p);FATES.put(p.getUuid(),s);}
        return s;
    }
    /** This one's while it is on, or null. */
    private static Fate of(LivingEntity e){
        if(FATES.isEmpty()||!(e instanceof ServerPlayerEntity))return null;
        var s=FATES.get(e.getUuid());return s==null||s.phase==0||s.user!=e||s.world!=e.getWorld()?null:s;
    }
    /** Whether this player's G is on now, from the press until its user is free again: they can do nothing else (KingCrimsonErase.erasing says so of it too). */
    public static boolean on(LivingEntity e){return of(e)!=null;}
    /** Whether it foresees now: the first blow to come at them is caught. */
    public static boolean foresees(LivingEntity e){var s=of(e);return s!=null&&s.phase==2;}
    /** The same as a boss's mind has it, COUNTER_READ ticks in (combat.CounterStance: it does not strike into it). */
    private static boolean shows(LivingEntity e){var s=of(e);return s!=null&&s.phase==2&&s.world.getTime()-s.opened>=COUNTER_READ;}
    /** Whether nothing reaches this one for it: a blow is caught, its cutscene not yet begun (KingCrimsonErase.outside; from there on {@link #shielded}). */
    static boolean outside(LivingEntity e){var s=of(e);return s!=null&&s.phase==3;}
    /** Whether {@code e} is in its cutscene now: its user, or whoever struck (StarPlatinumBeatdown.involved says so of it too). */
    public static boolean involved(LivingEntity e){
        if(e==null||STAGED.isEmpty()||e.getWorld().isClient)return false;
        var s=STAGED.get(e.getUuid());if(s!=null&&s.by==e)return true;
        s=FATES.get(e.getUuid());return s!=null&&s.phase==4&&s.user==e;
    }
    /** Whether harm from {@code source} on {@code e} is kept off: anything but the cutscene's own blows on one in it. */
    public static boolean shielded(LivingEntity e,DamageSource source){
        return involved(e)&&BLOW.get()!=e&&!source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
    /** Whether this player's G failed less than COUNTER_FAIL ticks ago: no evasive gets them out of it (CombatManager.evadeValid; T's: the user's "T랑 똑같은 패널티"). */
    public static boolean failing(PlayerEntity p){
        if(FATES.isEmpty())return false;
        var s=FATES.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&p.getWorld().getTime()-s.failed<COUNTER_FAIL;
    }
    /** The tick this player's G is ready again (0 if they have not used it). */
    public static long ready(PlayerEntity p){var s=FATES.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not King Crimson (StandManager): G's cooldown is gone. */
    public static void forget(PlayerEntity p){var s=FATES.get(p.getUuid());if(s!=null)s.ready=0;}

    // ───────────────────────────── the key ─────────────────────────────

    /** G on the combat engine (engine.Attacks.Skill): pressed and let go, taken as they come. */
    public static final Attacks.Skill SKILL=new Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==SkillKeys.G&&StandManager.kingCrimson(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
            if(s.window!=second){s.window=second;s.presses=0;}
            return ++s.presses<=RATE&&hold(p);
        }
        @Override public void release(ServerPlayerEntity p,int code,long t,long pressed){letGo(p);}
    };
    /** G goes down: its user glows from now on, if it may be begun (the stand out, its user free, nothing holding them, and it ready again). Returns whether they do. */
    public static boolean hold(ServerPlayerEntity p){
        long now=p.getWorld().getTime();var s=state(p);
        if(!KingCrimsonPunch.free(p,now)||StarPlatinumTimeStop.holds(p)||XCharaPull.caught(p)||now<s.ready&&!NoCooldownState.enabled(p))return false;
        CombatManager.stopPunch(p);
        if(!CutsceneGlow.begin(p,CutsceneGlow.CRIMSON_FATE))return false;
        s.user=p;s.phase=1;s.start=now;s.opened=s.caught=s.began=NEVER;s.by=null;s.stabbed=s.torn=false;s.dealt=0;
        s.from=s.front=s.to=s.spot=p.getPos();s.yaw=s.lookYaw=MathHelper.wrapDegrees(p.getYaw());s.lookPitch=0;s.own=false;
        if(p.currentScreenHandler!=p.playerScreenHandler)p.closeHandledScreen();
        send(s,BEGUN,DONE,now);
        return true;
    }
    /** G comes up: before its two seconds are up it is over, and nothing has come of it. */
    private static void letGo(ServerPlayerEntity p){
        var s=of(p);if(s==null||s.phase!=1||!CutsceneGlow.letGo(p,CutsceneGlow.CRIMSON_FATE))return;
        s.phase=0;send(s,LET_GO,DONE,p.getWorld().getTime());
    }
    /** Its two seconds are up (CutsceneGlow): from now on it catches a blow. Returns whether it does. */
    public static boolean glowed(ServerPlayerEntity p){
        var s=of(p);if(s==null||s.phase!=1)return false;
        long now=p.getWorld().getTime();
        s.phase=2;s.opened=now;s.from=p.getPos();s.yaw=s.lookYaw=MathHelper.wrapDegrees(p.getYaw());
        // (shown resting from here on, as if no blow came)
        rest(s,now+FATE_WINDOW);
        p.setSprinting(false);p.clearActiveItem();
        send(s,OPENED,DONE,now);
        return true;
    }
    /** Struck, or taken hold of, before its two seconds were up (CutsceneGlow): it has failed. */
    public static void glowCut(ServerPlayerEntity p){
        var s=of(p);if(s!=null)fail(s,CUT,p.getWorld().getTime());
    }

    // ───────────────────────────── the blow ─────────────────────────────

    /** Harm about to come to {@code p} (CloneStruckMixin, as KingCrimsonCounter.takes): a blow of another's, foreseen, does none and is caught. Returns whether it was. */
    public static boolean takes(ServerPlayerEntity p,DamageSource source,float amount){
        if(!foresees(p))return false;
        var by=KingCrimsonCounter.blow(p,source,amount);
        return by!=null&&meets(of(p),by);
    }
    /** The same of what {@code by} would take hold of {@code e} with now, dealing no harm of its own first (KingCrimsonClone.struck). */
    static boolean catches(LivingEntity e,LivingEntity by){return foresees(e)&&by!=null&&!KingCrimsonCounter.beyond(by,null)&&meets(of(e),by);}
    private static boolean meets(Fate s,LivingEntity by){
        if(!KingCrimsonCounter.strikes(s.user,by))return false;
        s.phase=3;s.caught=s.world.getTime();s.by=by;
        return true;
    }
    /** A blow of another's has done its harm to this player (LivingCombatMixin): foreseeing, they met one it could not turn aside. */
    public static void struck(ServerPlayerEntity p,DamageSource source){
        if(foresees(p)&&source.getAttacker() instanceof LivingEntity by&&by!=p&&by.isAlive())fail(of(p),BROKEN,p.getWorld().getTime());
    }

    // ───────────────────────────── its course ─────────────────────────────

    private static void tick(MinecraftServer server){
        if(FATES.isEmpty())return;
        for(var s:new ArrayList<>(FATES.values())){
            if(s.phase==0)continue;
            var p=s.user;long now=s.world.getTime();
            // (G held: its glow has it. A body gone from the world, a new one in its place, took its glow with it)
            if(s.phase==1){if(CutsceneGlow.skill(p)!=CutsceneGlow.CRIMSON_FATE){s.phase=0;send(s,LET_GO,AWAY,now);}continue;}
            if(p.isRemoved()||p.getServerWorld()!=s.world||!KingCrimsonPunch.punches(p)){end(s,AWAY,now);continue;}
            if(s.phase==2){
                p.setSprinting(false);p.clearActiveItem();
                if(KingCrimsonCounter.taken(p))fail(s,BROKEN,now);else if(now>=s.opened+FATE_WINDOW)fail(s,DONE,now);
                continue;
            }
            if(s.phase==3){
                KagenoManager.freeze(p);
                if(comes(s)){begin(s,now);continue;}
                if(now>=s.caught+FATE_WAITS||!KingCrimsonErase.takes(p,s.by)||s.by.isRemoved())end(s,GONE,now);
                continue;
            }
            var e=s.by;
            if(e.isRemoved()||!e.isAlive()||e.getWorld()!=s.world||e.isSpectator()){end(s,GONE,now);continue;}
            KagenoManager.freeze(p);KagenoManager.freeze(e);
            if(!s.own)KingCrimsonErase.keep(e,s.spot,s.yaw);
            long age=now-s.began;
            if(age>=FATE_STAB&&!s.stabbed)stab(s);
            if(age>=FATE_RIP&&!s.torn)tear(s);
            if(s.phase==4&&age>=FATE_LENGTH)end(s,DONE,now);
        }
    }
    /** Whether the cutscene may take whoever struck now: they are to be come at (KingCrimsonCounter.gone), in no one's grip, not out of reach of all blows, and no clone. */
    private static boolean comes(Fate s){
        var e=s.by;
        return !KingCrimsonCounter.gone(s.user,e,s.world)&&!KingCrimsonErase.gripped(e)&&!CombatManager.untouchable(e)&&!KingCrimsonClone.away(e)
            &&!StarPlatinumBeatdown.involved(s.user)&&!StarPlatinumBeatdown.involved(e);
    }
    /** The cutscene begins: whoever struck stops whatever they were at and is held where they are, its user where they will be; everyone near hears of it. */
    private static void begin(Fate s,long now){
        var p=s.user;var e=s.by;
        Bosses.provoke(e,p);
        if(e.hasVehicle())e.stopRiding();
        s.own=e instanceof ServerPlayerEntity&&!(e instanceof BossPlayer);
        CombatManager.interrupt(e);HitStun.release(e.getUuid());
        if(e instanceof ServerPlayerEntity q){
            HitStun.attackerDamaged(q);
            KagenoManager.disable(q);q.clearActiveItem();q.setSprinting(false);if(q.currentScreenHandler!=q.playerScreenHandler)q.closeHandledScreen();
        }
        if(e instanceof MobEntity mob){mob.getNavigation().stop();mob.setTarget(null);}
        // on the ground, one off their feet too (where Gold Experience's user, flung up by their own tree, comes down)
        Vec3d stood=e.getPos(),down=GoldExperienceTree.comesDown(e);
        s.from=p.getPos();
        s.spot=KingCrimsonErase.ground(s.world,e,down==null?stood:down,COUNTER_LANDS);
        // facing whom they struck, from however far off
        double dx=s.from.x-s.spot.x,dz=s.from.z-s.spot.z;
        place(s,Math.hypot(dx,dz)<.3?KingCrimsonErase.faces(e):MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-dx,dz))),down!=null);
        s.phase=4;s.began=now;STAGED.put(e.getUuid(),s);
        KingCrimsonErase.put(e,s.spot,s.yaw,true);
        e.setVelocity(Vec3d.ZERO);e.velocityModified=true;e.fallDistance=0;
        p.clearActiveItem();p.setSprinting(false);if(p.currentScreenHandler!=p.playerScreenHandler)p.closeHandledScreen();
        p.networkHandler.requestTeleport(s.to.x,s.to.y,s.to.z,s.lookYaw,s.lookPitch);p.setHeadYaw(s.lookYaw);p.setBodyYaw(s.lookYaw);
        p.setVelocity(Vec3d.ZERO);p.velocityModified=true;p.fallDistance=0;
        KagenoManager.freeze(p);KagenoManager.freeze(e);
        // (their hits so far count on through it)
        HitCounter.hold(p,FATE_LENGTH);
        rest(s,now+FATE_LENGTH);
        send(s,STARTED,DONE,now);
    }
    /**
     * Where the two stand: whoever struck facing {@code toward}, turned as little as it takes for there to be room for its
     * user before and behind them; behind them alone, if nowhere both; where they are, if not even that. {@code tree}: clear
     * of the tree of Gold Experience's just burst up by them, if there is such a place.
     */
    private static void place(Fate s,float toward,boolean tree){
        var p=s.user;double high=s.by.getHeight();
        for(int need=tree?0:1;need<3;need++)for(float turn:KingCrimsonErase.TURNS){
            float yaw=MathHelper.wrapDegrees(toward+turn);Vec3d f=Vec3d.fromPolar(0,yaw);
            Vec3d front=KingCrimsonErase.at(s.world,p,high,s.spot,f,new double[]{-FATE_FRONT,0});
            if(front==null&&need<2)continue;
            for(double[] o:BACKS){
                Vec3d back=KingCrimsonErase.at(s.world,p,high,s.spot,f,o);
                if(back==null||need==0&&GoldExperienceTree.stands(s.world,back,KingCrimsonErase.TREE_CLEAR))continue;
                stands(s,yaw,front,back);return;
            }
        }
        stands(s,toward,null,s.from);
    }
    private static void stands(Fate s,float yaw,Vec3d front,Vec3d back){
        s.yaw=yaw;s.to=back;
        s.front=front==null?s.spot.add(Vec3d.fromPolar(0,yaw).multiply(FATE_FRONT)):front;
        float[] looks=KingCrimsonErase.gaze(s.user,s.by,s.spot,yaw,back);s.lookYaw=looks[0];s.lookPitch=looks[1];
    }

    /** King Crimson's fist goes through them from the back, and out of their belly. */
    private static void stab(Fate s){
        s.stabbed=true;
        harm(s,FATE_STAB_DAMAGE,false);
        if(s.phase==4&&s.by.isAlive())KingCrimsonWound.pierce(s.by,s.user,s.yaw,false);
    }
    /** It is drawn out of them. The hole stays a while, as any it leaves, but it bleeds them of nothing. */
    private static void tear(Fate s){
        s.torn=true;
        harm(s,FATE_RIP_DAMAGE,false);
        if(s.phase==4&&s.by.isAlive())KingCrimsonWound.tear(s.by,s.user,s.yaw,0,false);
    }
    /** Deals {@code amount} of it ({@code last}: whatever comes of it; else it leaves them 1 health: what that keeps back is dealt at its end). */
    private static void harm(Fate s,float amount,boolean last){
        var p=s.user;var e=s.by;
        // (one weakened by X Chara takes more of every blow, one its user's arm is cut off from less: counted before that)
        float factor=Math.max(.01f,XCharaWeaken.factor(p,e));
        float deals=last?amount:Math.min(amount,(e.getHealth()-1)/factor);
        p.onAttacking(e);
        if(deals<=0){
            if(e.isAlive()){s.world.sendEntityDamage(e,KingCrimsonPunch.source(s.world,p));HitCounter.struck(p,e);}
            return;
        }
        LivingEntity previous=BLOW.get();BLOW.set(e);
        try{
            e.timeUntilRegen=0;
            // (it cries out at none of them: the cutscene has no sound yet)
            if(CombatManager.damageQuietly(e,KingCrimsonPunch.source(s.world,p),deals))s.dealt+=deals;
        }finally{if(previous==null)BLOW.remove();else BLOW.set(previous);}
    }

    /** No blow came, or one too great, or one before its two seconds were up: T's penalty (its user can do nothing but walk for a while, slowly), and its cooldown runs from now. */
    private static void fail(Fate s,int how,long now){
        s.phase=0;s.failed=now;rest(s,now);
        CombatManager.incapacitate(s.user,COUNTER_FAIL,COUNTER_FAIL,COUNTER_FAIL_SLOW);
        send(s,FAILED,how,now);
    }
    /** Over: what is left of its harm is dealt (its cutscene gone through), both are let go where they are, and its cooldown runs from now. */
    private static void end(Fate s,int how,long now){
        boolean staged=s.phase==4;var e=s.by;
        if(staged&&how==DONE){
            float left=FATE_DAMAGE-s.dealt;
            if(left>.001f)harm(s,left,true);
            KingCrimsonPunch.feedback(s.user,e,FATE_DAMAGE,s.yaw,false);
        }
        s.phase=0;if(e!=null)STAGED.remove(e.getUuid(),s);
        if(staged){
            HitCounter.release(s.user);
            if(!s.own&&e.isAlive()&&!e.isRemoved()){e.setVelocity(Vec3d.ZERO);e.velocityModified=true;}
        }
        rest(s,now);
        send(s,OVER,how,now);
    }
    /** G rests from {@code end} on. */
    private static void rest(Fate s,long end){s.ready=NoCooldownState.enabled(s.user)?end:fateReady(end);}

    /** Tells every player near its user (or near where they stood), them and whoever struck, all there is to know of it. */
    private static void send(Fate s,int type,int how,long now){
        var world=s.world;var p=s.user;
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer!=s.by&&viewer.squaredDistanceTo(s.from)>128*128&&viewer.squaredDistanceTo(p)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeByte(how);b.writeUuid(p.getUuid());b.writeIdentifier(world.getRegistryKey().getValue());
            b.writeLong(now);b.writeLong(s.start);b.writeLong(s.opened);b.writeLong(s.began);b.writeLong(s.ready);
            b.writeInt(s.by==null?-1:s.by.getId());
            vec(b,s.spot);b.writeFloat(s.yaw);vec(b,s.front);vec(b,s.to);b.writeFloat(s.lookYaw);b.writeFloat(s.lookPitch);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    private static void vec(PacketByteBuf b,Vec3d v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    /** For the checks: this player's as {phase, start, opened, caught, began, failed, ready, the entity's id of whoever struck, what it has dealt so far (as bits)}, or null (never used). */
    public static long[] describe(PlayerEntity p){
        var s=p==null?null:FATES.get(p.getUuid());
        return s==null?null:new long[]{s.phase,s.start,s.opened,s.caught,s.began,s.failed,s.ready,s.by==null?-1:s.by.getId(),Float.floatToIntBits(s.dealt)};
    }
}
