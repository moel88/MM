package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.combat.Stagger;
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
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.stand.StarPlatinumRules.*;

/**
 * Star Platinum's punches, the attack of its user while it is out (2.54.0; StarPlatinumRules for the timing). The
 * attack key on the user's client asks for a punch (stand_attack_v1, no payload; a vanilla attack is taken the same
 * way) and the server decides: the next punch of the combo starts now, or when it may if that is near (a press held
 * or made a little early is kept), or not at all while the attack rests. Each punch goes the way its user faces as it
 * starts; at its contact it strikes everyone in its way in front of its user (StarPlatinumRules.lane), holds them for
 * the next punch (HitStun.standHold) and the fourth throws them along it. Every viewer is told when a punch starts
 * (with how far ahead the nearest one in its way stands, for where the stand goes to strike), whom it struck, and when
 * the attack rests or stops short (stand_attack_event_v1); the clients draw the stand's punches and play the shouts.
 * The user can walk and run while the stand punches. A punch stops short when its user is struck, sent back, or can no
 * longer have the stand out; the attack then rests as after a broken combo.
 * <p>
 * R is its heavy punch (2.59.0, user request: "이번에는 R 강펀치 맞으면 날아가고 가드 브레이커야"; stand_heavy_v1, no
 * payload): a fifth punch out of the combo (StarPlatinumRules.HEAVY), told to the clients like the others. It takes over
 * from a punch in flight (that one stops short, and the heavy punch starts once the stand is back in its guard from
 * it, STOP_RETURN ticks on), breaks the guard of whoever it strikes and lands all the same, sends
 * them flying along it, and is ready again HEAVY_COOLDOWN ticks after it is over. Every event tells the clients when it
 * is ready again and whose guard it broke. Since 2.60.0 whoever's guard it broke does not fly: they stay where they
 * stand, incapacitated while their guard is broken (user request: "R로 가드 부수면 날아가는 대신 2초 무력화 됨").
 * <p>
 * T is its Star Finger (2.60.0, user request: "이번에는 스타 핑거 손가락 2개를 엄청 늘려서 5블록까지 적을 찌를 수 있음";
 * stand_finger_v1, no payload): a sixth punch out of the combo (StarPlatinumRules.FINGER), taken like the heavy punch
 * (from a punch in flight, after the rush), that strikes whoever stands first in its long, narrow way, slows them and
 * incapacitates them (CombatManager.incapacitate), and is ready again FINGER_COOLDOWN ticks after it is over. Every
 * event tells the clients when it is ready again too.
 * <p>
 * G is its beatdown (2.64.0, user request: "이제 G 비트다운을 만들어야해 이건 컷씬이 나와야하고"; stand_beatdown_v1, no
 * payload): a seventh punch out of the combo (StarPlatinumRules.BEATDOWN), taken like the heavy punch, whose blow lands
 * on whoever stands first in its way: their guard up, it breaks it (and nothing more); none up, it begins the cutscene
 * (StarPlatinumBeatdown). It is ready again BEATDOWN_COOLDOWN ticks after its blow is over, or, if it began the
 * cutscene, after that is. Every event tells the clients when it is ready again too.
 */
public final class StarPlatinumAttack {
    public static final Identifier INPUT=CelestialFall.id("stand_attack_v1"),EVENT=CelestialFall.id("stand_attack_event_v1"),HEAVY_INPUT=CelestialFall.id("stand_heavy_v1"),
        FINGER_INPUT=CelestialFall.id("stand_finger_v1"),BEATDOWN_INPUT=CelestialFall.id("stand_beatdown_v1");
    /** A punch starts; it lands (whom it struck); the attack rests until it is ready again; the punch in flight stops short. */
    public static final int PUNCH=0,LANDED=1,RESTS=2,STOPPED=3;
    /** At most this many presses a second are heard. */
    static final int RATE=40;
    /**
     * A user's punches: the combo machine (2.158.0, StandSwings: the punch in flight or the last one, when it began, a
     * press kept, the rest, the tick a punch in flight last stopped short; the very machine its user's client predicts
     * by), with the way the punch goes and whether it has landed, and the skills'.
     */
    private static final class State extends StandSwings {
        final ServerWorld world;State(ServerPlayerEntity p){super(StandSwings.STAR);world=p.getServerWorld();}
        /** The way the punch in flight goes (degrees). */
        float yaw;
        /** The punch in flight has landed. */
        boolean landed;
        // (2.159.0) the skills' cooldowns and their presses kept are the machine's (StandSwings: heavyReady, heavyKept and the rest)
        /** (2.159.0) Its presser's clock as its beatdown's glow began (its opening punch thrown as it ends counts from it): whether the press had a time, and how far behind there. */
        boolean glowTimed;long glowDelta;
        /** (2.159.0) The same for a skill's press kept until the rush's fists are back in the guard. */
        boolean keptTimed;long keptDelta;
        int window,presses,heavyWindow,heavyPresses,fingerWindow,fingerPresses,beatdownWindow,beatdownPresses;
    }
    private static final Map<UUID,State> STATES=new HashMap<>();
    private StarPlatinumAttack(){}

    public static void initialize(){
        ServerPlayNetworking.registerGlobalReceiver(INPUT,(server,player,handler,buf,response)->{
            if(buf.readableBytes()!=0)return;
            server.execute(()->{
                var s=state(player);int second=server.getTicks()/20;
                if(s.window!=second){s.window=second;s.presses=0;}
                if(++s.presses>RATE)return;
                request(player);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(HEAVY_INPUT,(server,player,handler,buf,response)->{
            if(buf.readableBytes()!=0)return;
            server.execute(()->{
                var s=state(player);int second=server.getTicks()/20;
                if(s.heavyWindow!=second){s.heavyWindow=second;s.heavyPresses=0;}
                if(++s.heavyPresses>RATE)return;
                heavy(player);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(FINGER_INPUT,(server,player,handler,buf,response)->{
            if(buf.readableBytes()!=0)return;
            server.execute(()->{
                var s=state(player);int second=server.getTicks()/20;
                if(s.fingerWindow!=second){s.fingerWindow=second;s.fingerPresses=0;}
                if(++s.fingerPresses>RATE)return;
                finger(player);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(BEATDOWN_INPUT,(server,player,handler,buf,response)->{
            if(buf.readableBytes()!=0)return;
            server.execute(()->{
                var s=state(player);int second=server.getTicks()/20;
                if(s.beatdownWindow!=second){s.beatdownWindow=second;s.beatdownPresses=0;}
                if(++s.beatdownPresses>RATE)return;
                beatdown(player);
            });
        });
        ServerTickEvents.END_SERVER_TICK.register(StarPlatinumAttack::tick);
        // (2.158.0) its presses come through the combat engine's input, counted as their presser made them
        dev.sangwoo.celestialfall.engine.Attacks.register(ENGINE);
        // (2.159.0) and its skills in its punches' line (R, T, G)
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILLS);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->STATES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->STATES.clear());
    }
    /** Whether this player's attack is Star Platinum's punches: its user with it out, alive, on the map. */
    public static boolean punches(PlayerEntity p){
        return p!=null&&MapGate.enabled(p.getWorld())&&StandManager.starPlatinum(p)&&((StandHolder)p).botand$isStandOut()&&p.isAlive()&&!p.isSpectator();
    }
    /** Free to start a punch (or the inhale, 2.61.0): nothing else holds the user (a blow, a guard, a dash, a skill, a cutscene). */
    public static boolean able(ServerPlayerEntity p){return punches(p)&&!p.isSleeping()&&!p.hasVehicle()&&!CombatManager.busy(p)&&!CombatManager.cinematic(p)&&!StoneFreeBeatdown.opening(p);}
    private static State state(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){
            s=new State(p);STATES.put(p.getUuid(),s);
            // (2.73.0) the beatdown's cooldown is kept with the world (LongCooldowns): a new state, after the player left
            // and came back or went to another world, has it still
            if(p.getServer()!=null&&!(p instanceof dev.sangwoo.celestialfall.boss.BossPlayer))
                s.beatdownReady=dev.sangwoo.celestialfall.LongCooldowns.get(p.getServer()).ready(p.getUuid(),dev.sangwoo.celestialfall.LongCooldowns.Skill.BEATDOWN);
        }
        return s;
    }

    /** The user asks for a punch (Minecraft's own attack, or a press with no time): counted as it comes. Returns whether one starts now or is kept for when it may. */
    public static boolean request(ServerPlayerEntity p){return press(p,p.getWorld().getTime(),-1);}
    /**
     * (2.158.0) A press of the attack key counted at {@code t} (engine.Swings.at: as far after the punch under way's
     * start as its presser made it after its start there; {@code pressed} the tick on their clock, negative for none):
     * the next punch starts at {@code t}, or when it may if that is near (a press made a little early is kept), or not
     * at all while the attack rests (StandSwings: the heavy punch too, the next punch starting once it is over; and just
     * after the rush, once its fists are back in the guard). Returns whether one starts or is kept.
     */
    public static boolean press(ServerPlayerEntity p,long t,long pressed){
        if(!able(p))return false;
        var s=state(p);
        s.free=StarPlatinumRush.freeAt(p);
        // (engine.Swings.Combo.pressed: one made before the punch on began goes nowhere; a press kept that comes due by
        // then begins its punch first, as its presser's client takes its own turn each tick before its keys)
        return s.pressed(t,pressed,()->send(p,s,RESTS,null,null),()->began(p,s))!=dev.sangwoo.celestialfall.engine.Swings.NOTHING;
    }
    /** (2.158.0) Star Platinum's punches on the combat engine (engine.Attacks): presses counted as their presser made them. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Attack ENGINE=new dev.sangwoo.celestialfall.engine.Attacks.Attack(){
        @Override public boolean attacks(ServerPlayerEntity p){return punches(p);}
        @Override public long[] anchor(ServerPlayerEntity p,long now){var s=STATES.get(p.getUuid());return s==null?null:s.anchor(now);}
        @Override public boolean press(ServerPlayerEntity p,long t,long pressed){return StarPlatinumAttack.press(p,t,pressed);}
        @Override public dev.sangwoo.celestialfall.engine.Swings.Told told(ServerPlayerEntity p){var s=STATES.get(p.getUuid());return s==null?dev.sangwoo.celestialfall.engine.Swings.Told.NONE:s.told();}
    };
    /**
     * R: the heavy punch starts now if it may (2.59.0): the stand out and its user free, it ready again and none of the
     * skills in flight. A punch in flight stops short and the heavy punch takes over from it; just after the rush it
     * starts once the rush's fists are back in the guard. Returns whether it starts (now or then). (2.159.0) A press with
     * no time (one from a client before the engine's skills); the engine's come through {@link #SKILLS}.
     */
    public static boolean heavy(ServerPlayerEntity p){return skillAt(p,HEAVY,p.getWorld().getTime(),-1);}
    /** T: the Star Finger starts now if it may (2.60.0), as the heavy punch does. Returns whether it starts (now or then). */
    public static boolean finger(ServerPlayerEntity p){return skillAt(p,FINGER,p.getWorld().getTime(),-1);}
    /**
     * (2.159.0) The heavy punch or the Star Finger pressed at {@code t} (engine.Swings.at: counted as its presser made it
     * against the punch under way; {@code pressed} their clock, negative for none), as at its key since 2.59.0
     * (StandSwings.requestSkill): it begins, or is kept until the rush's fists are back, or not at all. Its presser's clock
     * is kept with it (its blow judged where they saw its target).
     */
    private static boolean skillAt(ServerPlayerEntity p,int skill,long t,long pressed){
        if(!able(p))return false;
        var s=state(p);ready(p,s);
        // (not counted before the punch on began: as an attack's press)
        t=Math.max(t,Math.min(s.start,p.getWorld().getTime()));
        turn(p,s,t);
        if(!s.may(t,skill))return false;
        int did=s.startSkill(t,skill);
        if(did==dev.sangwoo.celestialfall.engine.Swings.STARTED){s.timed=pressed>=0;s.delta=s.timed?t-pressed:0;began(p,s);}
        else if(did==dev.sangwoo.celestialfall.engine.Swings.KEPT){s.keptTimed=pressed>=0;s.keptDelta=s.keptTimed?t-pressed:0;}
        return did!=dev.sangwoo.celestialfall.engine.Swings.NOTHING;
    }
    /**
     * (2.159.0) The machine's own turn at {@code t} before a skill's press there, as an attack's press has it
     * (engine.Swings.Combo.pressed): a late combo breaks, a press kept that comes due by then begins its punch first (its
     * presser's client takes its own turn each tick before its keys).
     */
    private static void turn(ServerPlayerEntity p,State s,long t){
        if(s.settle(t)>=0)send(p,s,RESTS,null,null);
        if(s.due()<=t){s.able=able(p);boolean skill=s.heavyKept||s.fingerKept||s.beatdownKept;int begun=s.startKept(t);
            if(begun>0){if(skill&&StarPlatinumRules.skill(begun)){s.timed=s.keptTimed;s.delta=s.keptDelta;}began(p,s);}}
    }
    /** (2.159.0) What the machine needs before a turn: when the rush's fists are back, the cooldowns off or not, the beatdown's cooldown (a boss's own). */
    private static void ready(ServerPlayerEntity p,State s){
        s.free=StarPlatinumRush.freeAt(p);s.skillsFree=dev.sangwoo.celestialfall.NoCooldownState.enabled(p);
        s.beatdownCooldown=dev.sangwoo.celestialfall.boss.Bosses.cooldown(p,dev.sangwoo.celestialfall.boss.BossRules.BEATDOWN,BEATDOWN_COOLDOWN);
    }
    /**
     * G: the beatdown begins if it may (2.64.0), as the heavy punch does: the stand out and its user free, it ready
     * again and no other of the stand's skills in flight; a punch in flight stops short. Since 2.109.0 its user glows
     * first (CutsceneGlow) and its blow is thrown as the glow ends (beatdownGlowed: just after the rush, once the rush's
     * fists are back in the guard). Returns whether it begins.
     */
    public static boolean beatdown(ServerPlayerEntity p){return beatdownAt(p,p.getWorld().getTime(),-1);}
    /**
     * (2.159.0) The beatdown pressed at {@code pressed} on its presser's clock (negative: none), counted at {@code t}
     * (engine.Swings.at: whether it may is judged there, as its presser's client judged it): its glow begins now, its
     * opening punch counted from it as they saw it.
     */
    private static boolean beatdownAt(ServerPlayerEntity p,long t,long pressed){
        if(!beatdownMay(p))return false;
        var st=state(p);long at=Math.max(t,Math.min(st.start,p.getWorld().getTime()));
        if(at<p.getWorld().getTime()){turn(p,st,at);if(!st.may(at,BEATDOWN))return false;}
        // (2.109.0, user request: "빛나는 메커니즘을 바꾸자 몸이 하늘색으로 빛나고 빛이 끝나고 스킬이 시전되게", "G 누름 →
        // 빛 → 여는 주먹") it glows first: its user glows sky blue half a second (CutsceneGlow) and its opening punch is
        // thrown as the glow ends (beatdownGlowed). A punch in flight stops short now, so the stand is back in its guard by then.
        var s=state(p);long now=p.getWorld().getTime();turn(p,s,now);stop(p,s,now,GAVE_WAY);
        boolean began=dev.sangwoo.celestialfall.combat.CutsceneGlow.begin(p,dev.sangwoo.celestialfall.combat.CutsceneGlow.BEATDOWN);
        // (2.159.0) marked on the machine so its word says a punch is to come; its end throws it (beatdownGlowed), not the machine's own turn
        if(began){s.glowTimed=pressed>=0;s.glowDelta=s.glowTimed?now-pressed:0;s.glowAt=now;s.glowAble=false;}
        return began;
    }
    /** Whether the beatdown may be begun now (its glow at its key, its opening punch as the glow ends). */
    private static boolean beatdownMay(ServerPlayerEntity p){
        // (not in its user's own stopped time, 2.67.0: whom it would strike stand stopped, and its cutscene is not of stopped
        // time; nor in another's that its user resists yet, 2.75.0)
        if(!able(p)||StarPlatinumTimeStop.stopping(p)||StarPlatinumTimeStop.resisting(p))return false;
        var s=state(p);ready(p,s);
        return s.may(p.getWorld().getTime(),BEATDOWN);
    }
    /**
     * (2.159.0) Star Platinum's skills in its punches' line on the combat engine (engine.Attacks.Skill): R, T and G
     * pressed with their presser's time, counted against the punch under way as an attack's press is.
     */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILLS=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return StandSwings.skillOf(code)>0&&punches(p);}
        @Override public boolean anchored(){return true;}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            var s=state(p);int window=p.getServer()==null?0:p.getServer().getTicks()/20;
            if(s.heavyWindow!=window){s.heavyWindow=window;s.heavyPresses=0;}
            if(++s.heavyPresses>RATE*2)return false;
            int skill=StandSwings.skillOf(code);
            return skill==BEATDOWN?beatdownAt(p,t,pressed):skillAt(p,skill,t,pressed);
        }
    };
    /** The beatdown once its glow is over (2.109.0, CutsceneGlow): its opening punch, as at its key before (just after the rush, once its fists are back in the guard). */
    public static boolean beatdownGlowed(ServerPlayerEntity p){
        if(!beatdownMay(p))return false;
        var s=state(p);long now=p.getWorld().getTime();
        int did=s.glowed(now);
        // (2.159.0) its presser's clock as the glow began: its punch thrown as it ends there
        if(did==dev.sangwoo.celestialfall.engine.Swings.STARTED){s.timed=s.glowTimed;s.delta=s.glowDelta;began(p,s);}
        else if(did==dev.sangwoo.celestialfall.engine.Swings.KEPT){s.keptTimed=s.glowTimed;s.keptDelta=s.glowDelta;}
        return did!=dev.sangwoo.celestialfall.engine.Swings.NOTHING;
    }
    /**
     * The beatdown's glow was cut short (2.109.0, CutsceneGlow: a blow landed on its user as they glowed, "끊기고 쿨타임도
     * 다시 흐름"): its cooldown runs in full from now, as for one whose blow struck no one.
     */
    public static void beatdownGlowCut(ServerPlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null)s.glowAt=-1000;beatdownOver(p,p.getWorld().getTime());}
    /** The beatdown's cutscene is over (or cut short) at {@code end}: it is ready again a cooldown from then. */
    static void beatdownOver(ServerPlayerEntity p,long end){
        var s=state(p);
        s.beatdownReady=dev.sangwoo.celestialfall.NoCooldownState.enabled(p)?end:beatdownReady(p,end);kept(p,s);
        send(p,s,RESTS,null,null);
    }
    /** This player's beatdown is ready at {@code ready} (2.73.0, LongCooldowns: begun again in full as they come back, come back to life or are given a stand). */
    public static void restoreBeatdown(ServerPlayerEntity p,long ready){var s=STATES.get(p.getUuid());if(s!=null)s.beatdownReady=ready;}
    /** The beatdown's cooldown as just set, kept with the world (2.73.0, LongCooldowns). */
    private static void kept(ServerPlayerEntity p,State s){
        dev.sangwoo.celestialfall.LongCooldowns.note(p.getServer(),p.getUuid(),dev.sangwoo.celestialfall.LongCooldowns.Skill.BEATDOWN,s.beatdownReady);
    }
    /**
     * What this player's stand is punching now, as a boss reads it (2.69.0, BossThreats): the punch (1 to 7, 0 for none),
     * when it began (it may be a few ticks ahead, as a stopped punch turns back to the guard), the way it goes, whether it
     * has landed, and the tick the attack is ready again after a rest.
     */
    public record Punch(int combo,long start,float yaw,boolean landed,long ready){}
    /** This player's punch now (null if they have thrown none). */
    public static Punch punch(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?null:new Punch(s.combo,s.start,s.yaw,s.landed,s.ready);}
    /** The tick this player's beatdown is ready again (2.64.0; 0 if they have not used it). */
    public static long beatdownReady(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.beatdownReady;}
    /** When this player's beatdown is ready again once it ended at {@code end}: a boss's may be its own (2.69.0, BossKind.cooldown). */
    private static long beatdownReady(ServerPlayerEntity p,long end){return end+dev.sangwoo.celestialfall.boss.Bosses.cooldown(p,dev.sangwoo.celestialfall.boss.BossRules.BEATDOWN,BEATDOWN_COOLDOWN);}
    /** The tick this player's heavy punch is ready again (0 if they have not thrown one). */
    public static long heavyReady(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.heavyReady;}
    /** The tick this player's Star Finger is ready again (2.60.0; 0 if they have not used it). */
    public static long fingerReady(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.fingerReady;}
    /**
     * This player's stand is not Star Platinum (2.74.2, StandManager): the punches' rest and the heavy punch's and the
     * Star Finger's cooldowns are gone. The beatdown's is a long one, kept with the world (LongCooldowns).
     */
    public static void forget(PlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null)s.ready=s.heavyReady=s.fingerReady=0;}
    /**
     * The tick this player's heavy punch or Star Finger in flight is over (0 if neither is): the rush waits for it
     * (StarPlatinumRush).
     */
    public static long skillOverAt(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null||!skill(s.combo)?0:nextAt(s.combo,s.start);}
    /**
     * The user was struck: whom the punches hold go, and the punch in flight stops short. (2.154.0) Gold Experience's
     * punches too (GoldExperienceAttack): everything that stops a stand's punch as its user is struck, held or sent back
     * asks this.
     */
    public static void struck(ServerPlayerEntity p){
        HitStun.releaseStand(p.getUuid());
        var s=STATES.get(p.getUuid());if(s!=null)stop(p,s,p.getWorld().getTime(),STRUCK);
        GoldExperienceAttack.struck(p);
        CrazyDiamondAttack.struck(p);
        // (2.222.0) and Stone Free's
        StoneFreeAttack.struck(p);
        // (2.244.0) and King Crimson's
        KingCrimsonAttack.struck(p);
    }
    /** The rush starts (2.57.0): the punch in flight, if one is, stops short (and the combo starts again after its rest). */
    public static void yieldTo(ServerPlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null)stop(p,s,p.getWorld().getTime(),GAVE_WAY);}
    /** The tick the stand is back in its guard after the punch it last stopped short (StarPlatinumRules.STOP_RETURN; 0 if none has stopped). */
    public static long guardAt(ServerPlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.stoppedAt+STOP_RETURN;}
    /**
     * The combo broke (the next punch is late): the attack rests and starts again from the first punch. (2.158.0) The
     * server's own turn waits SETTLE_SLACK ticks past it: a press its presser made in time may come that much late
     * (engine.Swings.at counts it then, StandSwings.settle breaking it if it came too late there).
     */
    private static void settle(ServerPlayerEntity p,State s,long now){if(s.settle(now-SETTLE_SLACK)>=0)send(p,s,RESTS,null,null);}
    /** (2.158.0) How long past a combo's last chance the server's own turn waits to break it: as late as a press made in time may come. */
    static final int SETTLE_SLACK=dev.sangwoo.celestialfall.engine.Swings.SLACK/2;
    /**
     * A punch has begun (StandSwings.begin, or one of the skills: StandSwings.beginSkill): it goes the way its user faces now, and
     * every viewer is told; (2.159.0) a punch in flight a skill stopped short as it began first (as before: told it stopped,
     * having given way), and the beatdown's cooldown kept with the world.
     */
    private static void began(ServerPlayerEntity p,State s){
        if(s.gaveWay>0){send(p,s,STOPPED,null,null,GAVE_WAY,0,s.gaveWayStart);s.gaveWay=0;}
        s.yaw=MathHelper.wrapDegrees(p.getYaw());s.landed=false;
        if(s.combo==BEATDOWN)kept(p,s);
        send(p,s,PUNCH,null,null);
    }
    private static void tick(MinecraftServer server){
        for(var e:new ArrayList<>(STATES.entrySet())){
            var p=server.getPlayerManager().getPlayer(e.getKey());var s=e.getValue();
            if(p==null||p.getServerWorld()!=s.world){STATES.remove(e.getKey());continue;}
            long now=p.getWorld().getTime();
            // its beatdown's cutscene holds the user (2.64.0): its blow has landed, and nothing more comes of the punches until it is over
            if(StarPlatinumBeatdown.casting(p))continue;
            if(!punches(p)||HitStun.stunned(p)||CombatManager.actionLocked(p)){stop(p,s,now,STRUCK);continue;}
            settle(p,s,now);
            // a press kept: its punch starts once it may (at the tick it may: a press that came late there is begun as its
            // presser saw it); (2.159.0) a skill kept, once the rush's fists are back in the guard (StandSwings.startKept)
            ready(p,s);
            if(s.due()<=now){
                s.able=able(p);boolean skill=s.heavyKept||s.fingerKept||s.beatdownKept;
                int begun=s.startKept(now);
                if(begun>0){if(skill&&StarPlatinumRules.skill(begun)){s.timed=s.keptTimed;s.delta=s.keptDelta;}began(p,s);}
            }
            if(s.combo>=1&&!s.landed&&now>=s.start+CONTACT[s.combo])strike(p,s,now);
        }
    }
    /** (2.159.0) Why a punch in flight stopped short, told with it: its user struck, held or sent back (their client's prediction rests from now), or it gave way to a skill or the rush (that client began those itself). */
    public static final int STRUCK=0,GAVE_WAY=1;
    /**
     * The punch in flight stops short (or the combo is cut off between punches): the attack rests from now; a heavy punch
     * or a Star Finger stopped short runs its cooldown from now (2.44.0's rule for a move cut off), a beatdown's blow too
     * unless it began the cutscene (StarPlatinumBeatdown holds its user then). StandSwings.stopAll; {@code cause} told.
     */
    private static void stop(ServerPlayerEntity p,State s,long now,int cause){
        ready(p,s);long beatdown=s.beatdownReady;
        if(!s.stopAll(now,StarPlatinumBeatdown.casting(p)))return;
        if(s.beatdownReady!=beatdown)kept(p,s);
        send(p,s,STOPPED,null,null,cause,s.combo,s.start);
    }
    /**
     * The punch lands: everyone in its way in front of its user, in sight, is struck. The first three hold whom they
     * strike for the next punch; the fourth cannot be guarded and throws them along it; the heavy punch (2.59.0) breaks
     * the guard of whoever holds one up and throws them further (since 2.60.0 not those whose guard it broke: they stay,
     * incapacitated while it is broken). The Star Finger (2.60.0) strikes only the first one in its way, the nearest, and
     * incapacitates them if it lands (a guard takes it).
     */
    private static void strike(ServerPlayerEntity p,State s,long now){
        s.landed=true;
        var world=p.getServerWorld();int combo=s.combo;boolean big=combo==4||combo==HEAVY,heavy=combo==HEAVY,finger=combo==FINGER,beat=combo==BEATDOWN;
        Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        var source=world.getDamageSources().playerAttack(p);
        List<LivingEntity> struck=new ArrayList<>(),broke=new ArrayList<>();
        List<LivingEntity> way=new ArrayList<>(),judged=new ArrayList<>();
        // (2.158.0) the four punches judged against where their targets stood as their presser saw them as the fist landed
        // there (engine.Swings.seen, Rewind); the stand's skills as things stand
        // (2.159.0) the skills too: the heavy punch, the Star Finger, the beatdown's opening punch
        long then=dev.sangwoo.celestialfall.engine.Swings.seen(now,s.startPressed(),CONTACT[combo],s.timed);
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(Math.max(REACH_BIG,FINGER_REACH)+2+.6*(now-then)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=feet(e,then).subtract(at);
            if(!lane(combo,d.dotProduct(f),d.dotProduct(right),d.y,e.getWidth()*.5)||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            // (the beatdown's blow passes by whoever is in a cutscene already, its own or another's)
            // (nor by whoever stands stopped in a time stop, 2.67.0)
            if(beat&&(StarPlatinumBeatdown.involved(e)||StarPlatinumTimeStop.stopped(e)||e instanceof ServerPlayerEntity sp&&CombatManager.cinematic(sp)||e instanceof GoldTreeEntity))continue;
            way.add(e);
        }
        dev.sangwoo.celestialfall.engine.EngineDebug.lane(p,dev.sangwoo.celestialfall.engine.Moves.star(combo),now,(int)(now-then),at,s.yaw,dev.sangwoo.celestialfall.engine.Moves.starLane(combo),way,near(p,at,then));
        // the Star Finger's fingers end in the first body they meet: the nearest one in their way (to its near side); the
        // beatdown's blow lands on the first one too
        if((finger||beat)&&way.size()>1){
            LivingEntity first=null;double best=Double.MAX_VALUE;
            for(var e:way){double near=e.getPos().subtract(at).dotProduct(f)-e.getWidth()*.5;if(near<best){best=near;first=e;}}
            way=List.of(first);
        }
        if(beat){
            // the beatdown's blow (2.64.0): a guard up breaks (and nothing more comes of it); none up, the cutscene begins
            for(var e:way){
                if(CombatManager.breakGuard(e,HEAVY_BREAK))broke.add(e);
                // (2.94.0) Lee So-sang's H's dodge keeps its blow from her, as any other's (IsosangAttack.dodges): no cutscene
                // (2.157.0) nor reaches one untouchable from their evasive
                else if(!e.isInvulnerableTo(source)&&!dev.sangwoo.celestialfall.combat.CombatManager.untouchable(e,p)&&!dev.sangwoo.celestialfall.isosang.IsosangAttack.dodges(e,source)&&StarPlatinumBeatdown.begin(p,e,s.start,s.yaw)){
                    struck.add(e);p.onAttacking(e);
                    // it lands without harm (the cutscene's blows deal it): a hit all the same (2.108.0), and the count is held
                    // open through the cutscene's words to its landing (the uppercut comes some 4 s on)
                    dev.sangwoo.celestialfall.combat.HitCounter.struck(p,e);
                    dev.sangwoo.celestialfall.combat.HitCounter.hold(p,BEAT_LAND-BEAT_CUT);
                    world.playSound(null,e.getX(),e.getY(),e.getZ(),SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK,SoundCategory.PLAYERS,.9f,.8f);
                }
            }
            send(p,s,LANDED,struck,broke);
            return;
        }
        for(var e:way){
            // (2.202.0) Stone Free's Y: a basic attack (not the heavy punch, nor the Star Finger) goes through a body come
            // undone into thread, and nothing comes of it
            if(!heavy&&!finger&&StoneFreeBody.passes(e,source,!big,StoneFreeRules.swing(s.start,combo)))continue;
            // the heavy punch breaks a guard held up against it, and lands all the same
            boolean broken=heavy&&CombatManager.breakGuard(e,HEAVY_BREAK);
            if(broken)broke.add(e);
            if(big)CombatManager.interrupt(e);
            e.timeUntilRegen=0;
            if(!CombatManager.damageWithoutKnockback(e,source,DAMAGE[combo]))continue;
            struck.add(e);
            if(finger){
                // slowed and incapacitated where it stands (2.60.0): no hold, no throw
                CombatManager.incapacitate(e,FINGER_DISABLE,FINGER_SLOW_TICKS,FINGER_SLOW);
            }else if(broken){
                // its guard broken (2.60.0): it stays where it stands, incapacitated while the guard is broken (CombatManager)
                HitStun.release(e.getUuid());
            }else if(big){
                HitStun.release(e.getUuid());
                // the fourth punch staggers them a moment as it throws them (2.68.0, the basic attack's Stagger)
                if(!heavy)HitStun.stagger(p,e,combo,Stagger.stand(combo,s.start,now));
                Vec3d fly=f.multiply(heavy?FLY_HEAVY:FLY).add(0,heavy?FLY_HEAVY_UP:FLY_UP,0);
                // one stopped in a time stop (2.67.0) is thrown as time moves again, with whatever else came to them
                // told a struck player's client once, through the tracker (2.157.0, the engine's Launch): till then the
                // finisher sent it here as well, a tick before the tracker did, and a client that moved between the two
                // was thrown twice (2.56.0's check: 11 or 20 blocks; the heavy punch has always sent it once)
                dev.sangwoo.celestialfall.engine.Launch.at(e,fly);
            }else HitStun.stagger(p,e,combo,Stagger.stand(combo,s.start,now));
            // (until 2.68.0 the first three held them where they stood until the next punch had time to land: they are
            // staggered now, a tenth of their speed and nothing else for as long, Stagger)
            // the user's own hit feedback (the damage number and the blood), as Kageno's (on one stopped in a time stop,
            // as time moves again with all that came to them, 2.67.0)
            if(!StarPlatinumTimeStop.deferFeedback(p,e,DAMAGE[combo],s.yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(DAMAGE[combo]);b.writeFloat(s.yaw);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);}
        }
        // (the heavy punch's and the Star Finger's own sounds carry their blows: StandAttack plays them on every client)
        if(!struck.isEmpty()){
            p.onAttacking(struck.get(0));
            if(!heavy&&!finger)world.playSound(null,at.x,at.y,at.z,big?SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK:SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,SoundCategory.PLAYERS,big?.8f:.55f,big?.7f:.9f);
        }
        send(p,s,LANDED,struck,broke);
    }
    /**
     * Tells every player near the user (and the user, and whoever was struck) of the event; since 2.59.0 every event
     * also carries when the heavy punch is ready again and, as it lands, whose guard it broke, since 2.60.0 when the
     * Star Finger is ready again, and since 2.64.0 when the beatdown is.
     */
    private static void send(ServerPlayerEntity p,State s,int type,List<LivingEntity> struck,List<LivingEntity> broke){send(p,s,type,struck,broke,STRUCK,s.combo,s.start);}
    /** (2.159.0) The same, a stopped punch's {@code cause} told after the rest (a client before reads no further), with its swing and start as given. */
    private static void send(ServerPlayerEntity p,State s,int type,List<LivingEntity> struck,List<LivingEntity> broke,int cause,int combo,long start){
        var world=p.getServerWorld();long now=world.getTime();
        float aim=type==PUNCH?aim(p,s):Float.NaN;
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer.squaredDistanceTo(p)>128*128&&(struck==null||!struck.contains(viewer)))continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeUuid(p.getUuid());b.writeIdentifier(world.getRegistryKey().getValue());b.writeByte(type);b.writeByte(combo);
            b.writeLong(start);b.writeLong(now);b.writeFloat(s.yaw);b.writeFloat(aim);b.writeLong(s.ready);
            int n=struck==null?0:struck.size();b.writeVarInt(n);
            for(int i=0;i<n;i++){var e=struck.get(i);b.writeInt(e.getId());b.writeDouble(e.getX());b.writeDouble(e.getY());b.writeDouble(e.getZ());}
            b.writeLong(s.heavyReady);
            int m=broke==null?0:broke.size();b.writeVarInt(m);
            for(int i=0;i<m;i++)b.writeInt(broke.get(i).getId());
            b.writeLong(s.fingerReady);
            // 2.64.0: when the beatdown is ready again
            b.writeLong(s.beatdownReady);
            // 2.159.0: why a punch stopped (STRUCK, GAVE_WAY)
            b.writeByte(cause);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    /** (2.158.0) Where {@code e}'s feet stood at {@code then} (Rewind: as the striker saw them; now if not kept). */
    static Vec3d feet(LivingEntity e,long then){return dev.sangwoo.celestialfall.engine.Rewind.feet(e,then);}
    /** (2.158.0) A punch's way as the debug view draws it (engine.Hitbox.Lane: ahead of the user's feet). */
    static dev.sangwoo.celestialfall.engine.Hitbox.Lane laneOf(int combo){return new dev.sangwoo.celestialfall.engine.Hitbox.Lane(NEAR,combo>=4?REACH_BIG:REACH,HALF_WIDTH,LOW,HIGH);}
    /** (2.158.0) For the debug view: those near a punch's way at {@code then} (the bodies it was judged against). */
    static List<LivingEntity> near(ServerPlayerEntity p,Vec3d at,long then){return dev.sangwoo.celestialfall.engine.EngineDebug.near(p,at,then,REACH_BIG);}
    /**
     * How far ahead (blocks along the punch) the nearest one in its way stands, to the near side of their body, or NaN:
     * the stand goes as far out in front of its user as it takes for its fist to meet them.
     */
    private static float aim(ServerPlayerEntity p,State s){
        var world=p.getServerWorld();Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        double best=Double.NaN;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(Math.max(REACH_BIG,FINGER_REACH)+2),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!lane(s.combo,ahead,d.dotProduct(right),d.y,half)||!p.canSee(e))continue;
            if(!(ahead-half>=best))best=ahead-half;
        }
        return (float)best;
    }
}
