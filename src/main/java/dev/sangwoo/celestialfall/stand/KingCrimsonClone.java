package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.engine.Attacks;
import dev.sangwoo.celestialfall.engine.Rewind;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.xchara.XCharaPull;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;

/**
 * King Crimson's Y (2.236.0, user request: "Y를 누르면 내 캐릭터의 분신이 생기고 시간이 날아가고 본체는 투명인 상태에서 적을 관통하거나
 * 공격을 아예 안 맞아 그리고 분신은 가만히 서 있고 적이 분신을 때리는 순간 시간 날아가는게 끝나고 분신은 사라지고 내가 투명위치에서
 * 서있던 자리에서 투명이 풀려"; KingCrimsonRules has all of it and the numbers). With the stand out, Y (the engine's input:
 * Attacks.Skill, a tap) erases the time: a clone of its user stands where they stood, and they walk on in it unseen.
 * <p>
 * <b>The clone is its user's own body on the server</b>, left standing: to everyone else nothing has happened (it keeps
 * their look, their stand beside it, the way they faced; it comes to a halt as one who lets go of their keys does,
 * {@link #settle}), and whatever aims at them aims at it. Its user's own moves are not the body's meanwhile ({@link
 * #moved}: they are taken down as where they are in the time erased), which is told to nobody: they are seen nowhere,
 * nothing bars their way but the ground and walls, and no blow, hold or stop of time reaches them (CombatManager.evading;
 * StarPlatinumTimeStop takes them once they are back). They can do nothing in it that reaches anyone: their fists and
 * skills are their own screen's alone (user: "공격해도 주먹이나 스킬이 적을 관통해서 데미지가 안 들어감"; CombatManager.actionLocked
 * turns away what their client may send).
 * <p>
 * It is over the moment another's blow lands on the clone ({@link #takes}; a player's, a boss's, a monster's; no harm
 * comes of it), or what takes hold of one without a blow would have taken it ({@link #struck}: a beatdown's first punch,
 * a thread, a grab, a mark: CombatManager.untouchable with its user's name); CLONE_LENGTH ticks on if no one strikes it;
 * as Y is pressed again; or as the stand goes in. The clone is gone and its user stands where they were in the time
 * erased, seen again; nothing reaches them for CLONE_SAFE more. Something else having moved the body meanwhile (a
 * teleport), or its user dead, they are where that left them. The cooldown runs from its end (2.44.0's rule).
 * <p>
 * Only its user hears of it as it begins (king_crimson_clone_event_v1); everyone near hears as it ends where the clone
 * stood, where its user stands now, and whether they were the one who struck it (their screen's to show, "적은 분신을 때리는
 * 순간 저 영상의 이펙트가 나오게 시전자는 안 나오게").
 */
public final class KingCrimsonClone {
    public static final Identifier EVENT=CelestialFall.id("king_crimson_clone_event_v1");
    /** Said by a server that takes King Crimson's Y (a receiver of nothing): a client predicts it only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("king_crimson_y_v1");
    /** The event's kinds: the time is erased (its user alone hears); the clone still on its way to a halt stands there now (its user alone); it is over. */
    public static final int BEGAN=0,STANDS=1,ENDED=2;
    /** Why it is over: its time was up; its user pressed Y again; the clone was struck; the stand went in or its user is gone; something else moved the body. */
    public static final int TIME=0,AGAIN=1,STRUCK=2,AWAY=3,TAKEN=4;
    /**
     * What Y asks (the engine input's flags): the time erased; or, by one whose client has them away in it, that it be
     * over. Told apart, so that neither is taken for the other as they cross what the server does meanwhile: a second Y
     * from one whose client has not heard yet that the first began does not end it, and one that meant to end it does not
     * begin another as it was over already.
     */
    public static final int ERASE=SkillKeys.TAP,RETURN=SkillKeys.HOLD;
    private static final int RATE=20;
    /** The body is not where this left it by more than this: something else moved it (blocks). */
    private static final double MOVED=1;

    private static final class State {
        final ServerWorld world;ServerPlayerEntity user;
        boolean on;long start=Long.MIN_VALUE/4,ready,safe=Long.MIN_VALUE/4;
        /** Where the clone stands as this left it, and the way it still goes. */
        Vec3d stands=Vec3d.ZERO,goes=Vec3d.ZERO;
        /** Its user in the time erased: where they are, the last place of theirs with room for them, the way they look; a move of theirs too far to take has their client elsewhere. */
        Vec3d at=Vec3d.ZERO,free=Vec3d.ZERO;float yaw,pitch;boolean ground,off;
        /** Who struck the clone (it is over at the tick's end). */
        final Set<LivingEntity> by=new LinkedHashSet<>();
        /** Y was pressed again before it may be over (CLONE_LEAST): it is as soon as it may. */
        boolean again;
        int window,presses;
        State(ServerPlayerEntity p){world=p.getServerWorld();user=p;}
    }
    private static final Map<UUID,State> STATES=new HashMap<>();
    private KingCrimsonClone(){}

    public static void initialize(){
        Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(KingCrimsonClone::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->STATES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->STATES.clear());
    }
    private static State state(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new State(p);STATES.put(p.getUuid(),s);}
        return s;
    }
    private static State on(LivingEntity e){
        if(STATES.isEmpty()||!(e instanceof ServerPlayerEntity))return null;
        var s=STATES.get(e.getUuid());return s==null||!s.on||s.user!=e||s.world!=e.getWorld()?null:s;
    }
    /** Whether {@code e} is one whose clone stands there, its user away in the time erased. */
    public static boolean away(LivingEntity e){return on(e)!=null;}
    /** Whether nothing reaches {@code e} for it: away, or back a moment ago (CombatManager.evading). */
    public static boolean outside(LivingEntity e){
        if(STATES.isEmpty()||!(e instanceof ServerPlayerEntity))return false;
        var s=STATES.get(e.getUuid());
        return s!=null&&s.user==e&&s.world==e.getWorld()&&(s.on||e.getWorld().getTime()<s.safe);
    }
    /** The tick this player's Y is ready again (0 if they have not used it). */
    public static long ready(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not King Crimson (StandManager): Y's cooldown is gone. */
    public static void forget(PlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null)s.ready=0;}

    // ───────────────────────────── the key ─────────────────────────────

    /** Y on the combat engine (engine.Attacks.Skill), taken as it comes: the time erased, or, erased already, over. */
    public static final Attacks.Skill SKILL=new Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==SkillKeys.Y&&StandManager.kingCrimson(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){return input(p,flags==RETURN);}
    };
    /** Y pressed, counted against RATE. Returns whether it did something. */
    static boolean input(ServerPlayerEntity p,boolean back){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,back);
    }
    /** Whether Y may erase the time now: the stand out, its user free (a punch of their bare hands is broken off for it), its R not under way, nothing holding them, and it ready again. */
    private static boolean may(ServerPlayerEntity p,State s,long now){
        if(!KingCrimsonPunch.punches(p)||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p,false)||CombatManager.cinematic(p)||KingCrimsonPunch.punching(p)||KingCrimsonErase.erasing(p)
            ||StarPlatinumTimeStop.holds(p)||XCharaPull.caught(p))return false;
        return now>=s.ready||NoCooldownState.enabled(p);
    }
    /** Y: the time is erased from now if it may be, or ({@code back}: RETURN), erased already, over where its user is. Returns whether it did what it asked. */
    public static boolean request(ServerPlayerEntity p,boolean back){
        long now=p.getWorld().getTime();var s=state(p);
        if(s.on&&s.user==p){
            if(!back)return false;
            // (its client keeps CLONE_LEAST by its own clock: over a line whose lag varies the press may be here sooner)
            if(now-s.start<CLONE_LEAST)s.again=true;else end(s,AGAIN,now);
            return true;
        }
        if(back||!may(p,s,now))return false;
        // (the clone stands at rest: a punch it was in lands on no one)
        CombatManager.stopPunch(p);
        s.user=p;s.on=true;s.start=now;s.by.clear();s.off=s.again=false;
        s.stands=s.at=s.free=p.getPos();s.yaw=MathHelper.wrapDegrees(p.getYaw());s.pitch=p.getPitch();s.ground=p.isOnGround();
        // the way they were going (their last two ticks'): the clone comes to a halt from it
        Vec3d way=p.getPos().subtract(Rewind.feet(p,now-2)).multiply(.5);
        double flat=Math.hypot(way.x,way.z),k=flat>.8?.8/flat:1;
        s.goes=new Vec3d(way.x*k,MathHelper.clamp(way.y,-3,.6),way.z*k);
        // (shown resting from the press on as if it ran its length: the cooldown list has its own word for it being on)
        s.ready=NoCooldownState.enabled(p)?now+CLONE_LENGTH:cloneReady(now+CLONE_LENGTH);
        p.clearActiveItem();if(p.currentScreenHandler!=p.playerScreenHandler)p.closeHandledScreen();
        // (one running runs on in the time erased, and is seen to again once it is over: CombatManager.runRequest)
        if(p.isSprinting()){CombatManager.runRequest(p,true);p.setSprinting(false);}
        tell(p,s,BEGAN,TIME,s.stands,p.getYaw(),now);
        return true;
    }

    // ───────────────────────────── its user in the time erased ─────────────────────────────

    /**
     * A move of their client's (GuardBreakNetworkMixin, before the game takes it): while they are away it is not the
     * body's, only where they are in the time erased. Returns whether it was taken so.
     */
    public static boolean moved(ServerPlayerEntity p,PlayerMoveC2SPacket packet){
        var s=on(p);if(s==null)return false;
        double x=packet.getX(s.at.x),y=packet.getY(s.at.y),z=packet.getZ(s.at.z);float yaw=packet.getYaw(s.yaw),pitch=packet.getPitch(s.pitch);
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Float.isFinite(yaw)||!Float.isFinite(pitch))return true;
        if(packet.changesPosition()){
            Vec3d to=new Vec3d(MathHelper.clamp(x,-3e7,3e7),MathHelper.clamp(y,-2e7,2e7),MathHelper.clamp(z,-3e7,3e7));
            s.off=to.squaredDistanceTo(s.at)>CLONE_STEP*CLONE_STEP;
            if(!s.off){s.at=to;if(fits(s,to))s.free=to;}
        }
        if(packet.changesLook()){s.yaw=MathHelper.wrapDegrees(yaw);s.pitch=MathHelper.clamp(MathHelper.wrapDegrees(pitch),-90,90);}
        s.ground=packet.isOnGround();
        return true;
    }
    /** Whether there is room for them at {@code at} (as low as they may be: swimming, crawling). */
    private static boolean fits(State s,Vec3d at){
        return s.world.isSpaceEmpty(s.user,new Box(at.x-.3,at.y,at.z-.3,at.x+.3,at.y+.6,at.z+.3).contract(.01));
    }

    // ───────────────────────────── the clone ─────────────────────────────

    /**
     * Harm about to come to {@code p} (ServerPlayerEntity.damage, before anything else of theirs): with their clone
     * standing there none comes of it (but the void's and /kill's), and a blow of another's has struck the clone. Returns
     * whether it was kept from them so. (Asked before the game asks whether they are creative: a clone is struck all the
     * same.)
     */
    public static boolean takes(ServerPlayerEntity p,DamageSource source){
        var s=on(p);if(s==null||source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY))return false;
        // (a tick of a bleed is no blow, nor is what one does to oneself, nor a teammate's)
        if(StoneFreeSever.dripping()||KingCrimsonWound.dripping())return true;
        if(source.getAttacker() instanceof LivingEntity by&&by!=p&&!(by instanceof PlayerEntity q&&!p.shouldDamagePlayer(q)))s.by.add(by);
        return true;
    }
    /**
     * Whether what {@code by} does would take hold of {@code e} but for {@code e} being a clone: it has struck it then (a
     * beatdown's opening punch, a thread, a mark, a suction: they deal no harm that {@link #takes} would hear of).
     * (2.242.0) Or but for their King Crimson foreseeing it: it is caught then, as harm is (KingCrimsonCounter.catches; (2.245.0) KingCrimsonFate.catches).
     */
    public static boolean struck(LivingEntity e,LivingEntity by){
        var s=on(e);if(s==null)return KingCrimsonCounter.catches(e,by)||KingCrimsonFate.catches(e,by);
        if(by!=null&&by!=e)s.by.add(by);
        return true;
    }
    /** The clone comes to a halt from the way its user was going, and stands on the ground (one flying or in water: where they were). */
    private static void settle(State s){
        var p=s.user;Vec3d before=p.getPos();
        if(p.getAbilities().flying||p.isTouchingWater()||p.isInLava()){s.goes=Vec3d.ZERO;s.stands=before;return;}
        if(p.isOnGround())s.goes=new Vec3d(s.goes.x,-CLONE_FALL,s.goes.z);
        p.move(MovementType.SELF,s.goes);p.fallDistance=0;
        double[] next=cloneWay(s.goes.x,s.goes.y,s.goes.z,p.isOnGround());
        s.goes=p.isOnGround()&&Math.hypot(next[0],next[2])<.003?new Vec3d(0,next[1],0):new Vec3d(next[0],next[1],next[2]);
        s.stands=p.getPos();
        if(s.stands.squaredDistanceTo(before)>1e-6)tell(p,s,STANDS,TIME,s.stands,p.getYaw(),s.world.getTime());
    }

    // ───────────────────────────── its course ─────────────────────────────

    private static void tick(MinecraftServer server){
        if(STATES.isEmpty())return;
        for(var en:new ArrayList<>(STATES.entrySet())){
            var s=en.getValue();var p=server.getPlayerManager().getPlayer(en.getKey());long now=s.world.getTime();
            if(s.on){
                var u=s.user;
                if(p!=u||u.isRemoved()||u.getServerWorld()!=s.world||!u.isAlive())over(s,AWAY,now,false);
                else if(u.getPos().squaredDistanceTo(s.stands)>MOVED*MOVED)over(s,TAKEN,now,false);
                else if(!s.by.isEmpty())end(s,STRUCK,now);
                else if(!KingCrimsonPunch.punches(u))end(s,AWAY,now);
                else if(s.again&&now-s.start>=CLONE_LEAST)end(s,AGAIN,now);
                else if(now-s.start>=CLONE_LENGTH)end(s,TIME,now);
                else settle(s);
            }
            if(p==null||p.getServerWorld()!=s.world)STATES.remove(en.getKey(),s);
        }
    }
    /** Over: the clone is gone and its user stands where they were in the time erased. */
    private static void end(State s,int how,long now){over(s,how,now,true);}
    private static void over(State s,int how,long now,boolean comes){
        var p=s.user;Vec3d clone=comes?p.getPos():s.stands;float yaw=p.getYaw();
        s.on=false;s.safe=now+CLONE_SAFE;s.ready=NoCooldownState.enabled(p)?now:cloneReady(now);
        if(comes)comes(s);
        else{s.at=p.getPos();s.yaw=p.getYaw();s.pitch=p.getPitch();}
        for(var viewer:s.world.getPlayers()){
            if(viewer!=p&&!s.by.contains(viewer)&&viewer.squaredDistanceTo(clone)>128*128&&viewer.squaredDistanceTo(s.at)>128*128)continue;
            tell(viewer,s,ENDED,how,clone,yaw,now);
        }
        if(p.getServerWorld()!=s.world&&!p.isDisconnected())tell(p,s,ENDED,how,clone,yaw,now);
        // (2.238.0) the time erased is theirs who struck it: what they are doing goes on from its last fifth (engine.TimeSkip)
        if(how==STRUCK)for(var by:s.by)if(by instanceof ServerPlayerEntity q&&!q.isRemoved())dev.sangwoo.celestialfall.engine.TimeSkip.skip(q,now);
        s.by.clear();
    }
    /** The body is where its user is (their client is there already; put right if it is not, or there is no room for them there). */
    private static void comes(State s){
        var p=s.user;boolean room=fits(s,s.at);if(!room)s.at=s.free;
        p.updatePositionAndAngles(s.at.x,s.at.y,s.at.z,s.yaw,s.pitch);p.setHeadYaw(s.yaw);
        p.setOnGround(s.ground);p.setVelocity(Vec3d.ZERO);p.fallDistance=0;
        p.networkHandler.syncWithPlayerPosition();s.world.getChunkManager().updatePosition(p);
        if(!room||s.off)p.networkHandler.requestTeleport(s.at.x,s.at.y,s.at.z,s.yaw,s.pitch);
    }
    /** Tells {@code viewer} of it, all there is to know: so that one who hears of it late draws the same. */
    private static void tell(ServerPlayerEntity viewer,State s,int type,int how,Vec3d clone,float yaw,long now){
        if(!ServerPlayNetworking.canSend(viewer,EVENT))return;
        var p=s.user;var b=PacketByteBufs.create();
        b.writeByte(type);b.writeByte(how);b.writeUuid(p.getUuid());b.writeInt(p.getId());b.writeIdentifier(s.world.getRegistryKey().getValue());
        b.writeLong(now);b.writeLong(s.start);b.writeLong(s.ready);
        b.writeDouble(clone.x);b.writeDouble(clone.y);b.writeDouble(clone.z);b.writeFloat(yaw);
        b.writeDouble(s.at.x);b.writeDouble(s.at.y);b.writeDouble(s.at.z);b.writeFloat(s.yaw);b.writeFloat(s.pitch);
        b.writeBoolean(viewer!=p&&s.by.contains(viewer));
        ServerPlayNetworking.send(viewer,EVENT,b);
    }
    /** For the checks: this player's as {whether it is on, start, ready, the clone's x, y, z, its user's x, y, z}, or null (never used). */
    public static double[] describe(PlayerEntity p){
        var s=p==null?null:STATES.get(p.getUuid());
        return s==null?null:new double[]{s.on?1:0,s.start,s.ready,s.stands.x,s.stands.y,s.stands.z,s.at.x,s.at.y,s.at.z};
    }
}
