package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.*;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.map.MapGate;
import dev.sangwoo.celestialfall.progression.ProgressManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.HitResult;
import java.util.*;
import java.util.function.Predicate;
import static dev.sangwoo.celestialfall.stand.KagenoRules.*;

/** Server owns casts, hold duration, target membership, damage and all movement locks. */
public final class KagenoManager {
    public static final Identifier INPUT=CelestialFall.id("kageno_input_v1"),CAST=CelestialFall.id("kageno_cast_v1"),STOP=CelestialFall.id("kageno_stop_v1"),STATUS=CelestialFall.id("kageno_status_v1"),DAMAGE=CelestialFall.id("kageno_damage_v1");
    public static final class Cast {
        public final UUID id=UUID.randomUUID();public final ServerPlayerEntity player;public final ServerWorld world;
        public final Vec3d origin;public final float yaw,pitch;public final int skill,combo;public long start;
        /** (2.238.0) Ticks erased out of it (engine.TimeSkip): everyone's clients know it by the start it had, start+skipped. */
        long skipped;
        public final Map<LivingEntity,Vec3d> targets=new LinkedHashMap<>();public final Set<UUID> viewers=new HashSet<>();
        /**
         * T+: the first one a fire slash struck (where the dash goes) and where it was held, how far up the line each
         * slash got (it ends on the first one it reaches) and the dash's planned spot.
         */
        LivingEntity mark;Vec3d markAt;final double[] slashEnd={RUSH_RANGE,RUSH_RANGE,RUSH_RANGE};Vec3d dash;
        /** (2.241.0) Whom T never reached: the fists of their King Crimson's E knocked it away (KingCrimsonHeavy.bats), and its fire with it. */
        final Set<UUID> turned=new HashSet<>();
        /** (2.242.0) R: how many times whom it is to hold has been looked at once more as its time comes to a stop ({@link #turnedAside}). */
        int asked;
        /**
         * Ways the caster aimed (degrees, NaN before), sent to every viewer: T+'s three slashes, each the caster's
         * facing as it left (user request, 2.38.2: turning sends the next slash the new way), and E's finisher, the
         * caster's facing as the thrusts end and the finisher is planted ({@link KagenoRules#E_PLANT}).
         */
        final float[] aims={Float.NaN,Float.NaN,Float.NaN};
        /** The way the dash goes when no slash struck anyone: after the last slash thrown. */
        float dashYaw(){for(int i=aims.length-1;i>=0;i--)if(!Float.isNaN(aims[i]))return aims[i];return yaw;}
        /** E's way now: the caster's facing through the thrusts (user request, 2.38.2), the planted way for the finisher. */
        float thrustYaw(){return Float.isNaN(aims[0])?player.getYaw():aims[0];}
        /** The way a strike of this cast goes now. */
        float strikeYaw(){return skill==E?thrustYaw():skill==RUSH?dashYaw():yaw;}
        Cast(ServerPlayerEntity p,int skill,int combo){this(p,skill,combo,p.getServerWorld().getTime());}
        /**
         * (2.158.0) M1's hit begun at {@code start}: a press counted on its presser's clock (engine.Swings.at) may have
         * begun it a few ticks before now; its blow lands M1_HIT in all the same (on the tick it is due, or at once if
         * that went by: {@link #struck}).
         */
        Cast(ServerPlayerEntity p,int skill,int combo,long start){this.player=p;world=p.getServerWorld();origin=p.getPos();yaw=p.getYaw();pitch=p.getPitch();this.skill=skill;this.combo=combo;this.start=start;}
        /** (2.158.0) M1: its blow has landed; when it began on its presser's clock, and whether it was pressed with a time at all (Swings.seen). */
        boolean struck;long startPressed;boolean timed;
        /**
         * (2.160.0) How far behind the server's clock its presser's ran as its press was taken (engine.Rewind.delta; -1:
         * untimed, a press from the old packet): every blow and hold of it is judged where its presser saw its targets.
         */
        long delta=-1;
        /** (2.160.0) The tick its targets are judged at now (engine.Rewind.back: where its presser saw them; now if untimed). */
        long then(){return dev.sangwoo.celestialfall.engine.Rewind.back(world.getTime(),delta);}
        public int age(){return (int)(world.getTime()-start);}
    }
    private static final class State {
        final ServerWorld world;State(ServerPlayerEntity p){world=p.getServerWorld();}
        final long[] ready=new long[9];long press=-1,pulse=-1,overUntil,poseReady;int window,packets;float boost;
        /**
         * (2.160.0) T's hold begun through the combat engine (its presser's word ends it, KagenoRules.T_PRESS: no pulses),
         * and when its key went down on its presser's clock (-1: none).
         */
        boolean engineHold;long holdPressed=-1;
        /** (2.160.0) H's press's lag (engine.Rewind.delta) kept through its glow, for whom it takes as the glow ends (-1: untimed). */
        long hDelta=-1;
        /** (2.158.0) M1's combo, on the combat engine: its four hits, the attack's rest (KagenoSwings; ready[M1] follows its rest for the cooldown list). */
        final KagenoSwings swings=new KagenoSwings();
    }
    private record Mark(ServerPlayerEntity owner,LivingEntity target,long until){}
    private static final Map<ServerPlayerEntity,State> STATES=new HashMap<>();
    private static final Map<UUID,Cast> CASTS=new LinkedHashMap<>();
    private static final Map<UUID,Mark> MARKS=new HashMap<>();
    /** R's half walking speed (the client keeps its lens still while it is on). */
    public static final UUID R_SLOW=UUID.fromString("126f3481-4544-4737-ae86-94f61a1e6230");
    /** E's slow walk through its thrusts (2.57.0, KagenoRules.E_SLOW; the client keeps its lens still while it is on too). */
    public static final UUID E_SLOW=UUID.fromString("5be6a8a0-0f62-4c2b-9d6d-2f0e8f6b7a31");
    private static Predicate<LivingEntity> clientFrozen=e->false;
    private KagenoManager(){}
    public static Collection<Cast> casts(){return Collections.unmodifiableCollection(CASTS.values());}
    public static void setClientFrozen(Predicate<LivingEntity> value){clientFrozen=value;}
    public static void initialize(){
        ServerPlayNetworking.registerGlobalReceiver(INPUT,(server,p,h,b,r)->{
            if(b.readableBytes()!=1)return;int action=b.readUnsignedByte();if(action>POSE_CANCEL)return;
            server.execute(()->{
                var s=STATES.computeIfAbsent(p,k->new State(k));
                if(!heard(server,s))return;
                input(p,action);
            });
        });
        ServerTickEvents.END_SERVER_TICK.register(KagenoManager::tick);
        dev.sangwoo.celestialfall.engine.Attacks.register(ENGINE);
        // (2.160.0) the skill keys through the combat engine's input, with their presser's time
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILLS);
        dev.sangwoo.celestialfall.engine.TimeSkip.register(KagenoManager::skip);
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->leave(h.player));
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{CASTS.clear();STATES.clear();MARKS.clear();});
    }
    private static boolean valid(ServerPlayerEntity p){return MapGate.enabled(p)&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isSleeping()&&!p.hasVehicle()&&ProgressManager.canUseKageno(p);}
    public static boolean busy(PlayerEntity p){
        if(!MapGate.enabled(p.getWorld()))return false;
        if(frozen(p))return true;
        for(var c:CASTS.values())if(c.player==p&&c.age()<inputEnd(c.skill)&&!(c.skill==M1&&judging==p))return true;
        return false;
    }
    /** (2.158.0) The player a press of M1 is being judged for now: their M1's own hold is the combo machine's to judge (at the press's time), not now's. */
    private static PlayerEntity judging;
    public static boolean frozen(LivingEntity e){
        if(!MapGate.enabled(e.getWorld())||!e.isAlive()||e.isRemoved())return false;
        // (2.110.0) one in their vanilla mode is never held where they are (VanillaMode)
        if(e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q))return false;
        if(e.getWorld().isClient)return clientFrozen.test(e);
        if(e instanceof PlayerEntity p&&AtomicManager.immobilized(p))return true;
        // Star Platinum's beatdown's cutscene holds its user and the one struck where they are (2.64.0)
        if(StarPlatinumBeatdown.involved(e))return true;
        // Lee So-sang's G (2.83.0) holds its user where they stand through its cutscene
        if(dev.sangwoo.celestialfall.isosang.IsosangAttack.casting(e))return true;
        // X Chara's G (2.112.0) holds its user from the press, and the one it marked from its strange space on
        if(dev.sangwoo.celestialfall.xchara.XCharaUltimate.involved(e))return true;
        // the samurai's G (2.143.0) holds its user from the press, and the one it marked from its cutscene until they are thrown up
        if(dev.sangwoo.celestialfall.samurai.SamuraiUltimate.involved(e))return true;
        // Star Platinum's time stop (2.67.0) holds its user as they call it, and whom it stopped until time moves again
        if(StarPlatinumTimeStop.holds(e))return true;
        // a stand arrow in their chest (2.70.0) holds them until its choice is made (and for one it rejects, until they die)
        if(StandArrow.holds(e))return true;
        for(var c:CASTS.values())if(c.world==e.getWorld()&&(KagenoRules.frozen(c.skill,c.age())&&((c.player==e&&c.skill!=R)||c.targets.containsKey(e))||KagenoRules.trapped(c.skill,c.age())&&c.targets.containsKey(e)))return true;
        return false;
    }
    public static void freeze(LivingEntity e){e.setVelocity(Vec3d.ZERO);e.fallDistance=0;e.setSprinting(false);e.clearActiveItem();}
    /** Whether a press is heard (at most 50 a second, the old packet's and (2.160.0) the engine's together). */
    private static boolean heard(MinecraftServer server,State s){
        int win=server==null?0:server.getTicks()/20;
        if(s.window!=win){s.window=win;s.packets=0;}
        return ++s.packets<=50;
    }
    /**
     * (2.160.0) Kageno's skill keys on the combat engine (engine.Attacks.Skill): E, R, Y, Q, H, G and P pressed, each
     * with its presser's time (taken as they come: they wait for nothing of the sword's, only refused while a hit holds
     * its user); T's key pressed (its hold begun, KagenoRules.T_PRESS) and its presser's word of how it was let go
     * (SkillKeys.TAP: T; SkillKeys.HOLD: T held); T let go otherwise (the hold given up: the old CANCEL) and P let go by
     * walking (the old POSE_CANCEL). Each press is answered with whether its skill began (H: whether its glow did; T's
     * key going down: whether its hold did).
     */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILLS=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return MapGate.enabled(p)&&StandManager.kageno(p)&&action(code)>=0;}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            var s=STATES.computeIfAbsent(p,k->new State(k));
            if(!heard(p.getServer(),s))return false;
            if(code==dev.sangwoo.celestialfall.engine.SkillKeys.T)return tKey(p,s,flags,pressed);
            return input(p,action(code),pressed);
        }
        @Override public void release(ServerPlayerEntity p,int code,long t,long pressed){
            if(code==dev.sangwoo.celestialfall.engine.SkillKeys.T)input(p,CANCEL,-1);
            else if(code==dev.sangwoo.celestialfall.engine.SkillKeys.P)input(p,POSE_CANCEL,-1);
        }
    };
    /** (2.160.0) The action a skill key (engine.SkillKeys) is to Kageno (-1: none of his). */
    static int action(int code){
        return switch(code){
            case dev.sangwoo.celestialfall.engine.SkillKeys.E->E;case dev.sangwoo.celestialfall.engine.SkillKeys.R->R;
            case dev.sangwoo.celestialfall.engine.SkillKeys.T->T_DOWN;case dev.sangwoo.celestialfall.engine.SkillKeys.Y->Y;
            case dev.sangwoo.celestialfall.engine.SkillKeys.Q->Q;case dev.sangwoo.celestialfall.engine.SkillKeys.H->H;
            case dev.sangwoo.celestialfall.engine.SkillKeys.G->G;case dev.sangwoo.celestialfall.engine.SkillKeys.P->POSE;
            default->-1;
        };
    }
    /**
     * (2.160.0) T's key on the engine: down, its hold begins as T_DOWN's does (T ready, its user free); then its presser's
     * word, sent as they let it go in time (a tap: T) or as it was held HOLD ticks on their clock (T held: so long that
     * far on there, KagenoRules.heldLong), casts what that client did, judged where they saw. Whether it began.
     */
    private static boolean tKey(ServerPlayerEntity p,State s,int flags,long pressed){
        long now=p.getWorld().getTime();
        if(flags==T_PRESS){
            if(!input(p,T_DOWN,pressed))return false;
            s.engineHold=true;s.holdPressed=pressed;return true;
        }
        if(s.press<0||!s.engineHold)return false;
        boolean held=flags==dev.sangwoo.celestialfall.engine.SkillKeys.HOLD;
        if(held&&!heldLong(s.press,s.holdPressed,now,pressed))return false;
        s.press=-1;s.engineHold=false;
        return begin(p,held?RUSH:T,dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed));
    }
    /** (2.160.0) A key of his pressed at {@code pressed} on its presser's clock (negative: none): what it casts is judged where they saw its targets. */
    public static boolean input(ServerPlayerEntity p,int action,long pressed){
        var s=STATES.computeIfAbsent(p,k->new State(k));long now=p.getServerWorld().getTime();
        if(action==CANCEL){s.press=-1;return true;}
        // Movement may release an emote, but must never toggle a new emote on.
        if(action==POSE_CANCEL){
            for(var c:new ArrayList<>(CASTS.values()))if(c.player==p&&c.skill==P)stop(c);
            return true;
        }
        if(action==PULSE){if(s.press>=0)s.pulse=now;return s.press>=0;}
        if(action==T_UP){
            if(s.press<0)return false;long held=now-s.press;s.press=-1;
            return begin(p,held>=HOLD?RUSH:T,dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed));
        }
        // P is an emote: pressing it again releases the pose; any other skill input releases it first.
        if(action==POSE){
            for(var c:new ArrayList<>(CASTS.values()))if(c.player==p&&c.skill==P){stop(c);return true;}
            if(!valid(p)||busy(p)||CombatManager.busy(p)||CombatManager.cinematic(p)||now<s.poseReady)return false;
            var c=new Cast(p,P,0);CASTS.put(c.id,c);s.poseReady=now+COOLDOWN[P];
            p.clearActiveItem();p.setSprinting(false);p.setVelocity(0,p.getVelocity().y,0);sync(c);return true;
        }
        if(action!=Q)for(var c:new ArrayList<>(CASTS.values()))if(c.player==p&&c.skill==P)stop(c);
        if(!valid(p)||busy(p)||CombatManager.busy(p)||CombatManager.cinematic(p))return false;
        if(action==T_DOWN){if(s.press<0&&ready(p,s,T,now)){s.press=s.pulse=now;s.engineHold=false;s.holdPressed=-1;return true;}return false;}
        // (2.160.0) its column judged where its presser saw them
        if(action==G)return AtomicManager.cast(p,dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed));
        // Q's cooldown runs once the overdrive is over (user request, 2.44.0), put off with it by the hits that lengthen it.
        if(action==Q){
            if(s.overUntil>now||!ready(p,s,Q,now))return false;
            s.overUntil=now+600;s.boost=.05f;s.ready[Q]=s.overUntil+COOLDOWN[Q];status(p,s);return true;
        }
        if(action<0||action>H)return false;
        s.press=-1;
        // (2.158.0) M1 through its combo machine (engine.Swings), a press with no time counted as it comes
        if(action==M1)return press(p,now,-1);
        // (2.109.0, user request: "빛나는 메커니즘을 바꾸자 몸이 하늘색으로 빛나고 빛이 끝나고 스킬이 시전되게") H glows
        // first: its caster glows sky blue half a second (CutsceneGlow) and it is cast as the glow ends (glowed)
        // (2.160.0) whom it takes as the glow ends judged where its presser saw them (the press's lag kept through the glow)
        if(action==H){
            if(!ready(p,s,H,now)||!dev.sangwoo.celestialfall.combat.CutsceneGlow.begin(p,dev.sangwoo.celestialfall.combat.CutsceneGlow.KAGENO_H))return false;
            s.hDelta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);return true;
        }
        return begin(p,action,dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed));
    }
    public static boolean input(ServerPlayerEntity p,int action){return input(p,action,-1);}
    /** H once its glow is over (2.109.0, CutsceneGlow): cast as at its key, if it still may be. */
    public static boolean glowed(ServerPlayerEntity p){
        var s=STATES.get(p);long delta=s==null?-1:s.hDelta;if(s!=null)s.hDelta=-1;
        return begin(p,H,delta);
    }
    /**
     * H's glow was cut short (2.109.0, CutsceneGlow: a blow landed on its caster as they glowed, "끊기고 쿨타임도 다시
     * 흐름"): its cooldown runs in full from now (none for a player the cooldowns are off for).
     */
    public static void glowCut(ServerPlayerEntity p){
        var s=STATES.computeIfAbsent(p,k->new State(k));long now=p.getWorld().getTime();s.hDelta=-1;
        if(!NoCooldownState.enabled(p))s.ready[H]=Math.max(s.ready[H],now+COOLDOWN[H]);
        status(p,s);
    }
    /**
     * An M1 combo whose next hit came too late breaks (user request, 2.43.0): the attack rests as after a fourth hit
     * ({@link KagenoRules#m1Broken}; the client shows the rest in its cooldown list) and starts again from the first hit.
     * (2.158.0) The combo machine's (KagenoSwings), settled at {@code t}.
     */
    private static void breakCombo(ServerPlayerEntity p,State s,long t){
        s.swings.noCooldown=NoCooldownState.enabled(p);
        if(s.swings.settle(t)<0)return;
        rested(p,s);
    }
    /** (2.158.0) M1's rest as the machine has it, in the cooldown list's slot (and told). */
    private static void rested(ServerPlayerEntity p,State s){s.ready[M1]=s.swings.noCooldown?0:s.swings.ready;status(p,s);}
    /** (2.158.0) How long past a combo's last chance the server's own turn waits to break it: as late as a press made in time may come (StarPlatinumAttack's). */
    static final int SETTLE_SLACK=dev.sangwoo.celestialfall.engine.Swings.SLACK/2;
    /**
     * (2.158.0) A press of M1 counted at {@code t} (engine.Swings.at: as its presser made it; {@code pressed} the tick on
     * their clock, negative for none): the next hit begins at {@code t}, or not at all while the hit on holds its input
     * or the attack rests (KagenoSwings); nothing else of theirs may hold them now. Returns whether one began.
     */
    public static boolean press(ServerPlayerEntity p,long t,long pressed){
        // (any skill input releases the pose first, as before)
        for(var c:new ArrayList<>(CASTS.values()))if(c.player==p&&c.skill==P)stop(c);
        var s=STATES.computeIfAbsent(p,k->new State(k));s.press=-1;
        judging=p;
        try{if(!valid(p)||busy(p)||CombatManager.busy(p)||CombatManager.cinematic(p))return false;}finally{judging=null;}
        s.swings.noCooldown=NoCooldownState.enabled(p);
        return s.swings.pressed(t,pressed,()->rested(p,s),()->began(p,s,pressed))!=dev.sangwoo.celestialfall.engine.Swings.NOTHING;
    }
    /** (2.158.0) Kageno's sword on the combat engine (engine.Attacks): presses counted as their presser made them. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Attack ENGINE=new dev.sangwoo.celestialfall.engine.Attacks.Attack(){
        @Override public boolean attacks(ServerPlayerEntity p){return MapGate.enabled(p)&&StandManager.kageno(p);}
        @Override public long[] anchor(ServerPlayerEntity p,long now){var s=STATES.get(p);return s==null?null:s.swings.anchor(now);}
        @Override public boolean press(ServerPlayerEntity p,long t,long pressed){return KagenoManager.press(p,t,pressed);}
        @Override public dev.sangwoo.celestialfall.engine.Swings.Told told(ServerPlayerEntity p){var s=STATES.get(p);return s==null?dev.sangwoo.celestialfall.engine.Swings.Told.NONE:s.swings.told();}
    };
    /**
     * (2.158.0) M1's hit has begun (KagenoSwings.begin, at its start: the press's time): its cast goes the way its user
     * faces now, as every cast does, and every viewer is told.
     */
    private static void began(ServerPlayerEntity p,State s,long pressed){
        var w=s.swings;
        var c=new Cast(p,M1,w.combo,w.start);c.timed=w.timed;c.startPressed=w.startPressed();
        CASTS.put(c.id,c);s.ready[M1]=w.noCooldown?0:w.ready;
        p.clearActiveItem();p.setSprinting(false);p.swingHand(Hand.MAIN_HAND,true);CombatManager.interrupt(p);
        sync(c);status(p,s);
    }
    private static boolean ready(ServerPlayerEntity p,State s,int skill,long now){return NoCooldownState.enabled(p)||now>=s.ready[skill==RUSH?T:skill];}
    private static boolean begin(ServerPlayerEntity p,int skill){return begin(p,skill,-1);}
    /** (2.160.0) The same, its press {@code delta} ticks behind the server's clock on its presser's (engine.Rewind.delta; -1 untimed). */
    private static boolean begin(ServerPlayerEntity p,int skill,long delta){
        if(!valid(p)||busy(p)||CombatManager.busy(p)||CombatManager.cinematic(p))return false;
        var s=STATES.computeIfAbsent(p,k->new State(k));long now=p.getWorld().getTime();
        if(skill==M1)return press(p,now,-1);
        if(!ready(p,s,skill,now))return false;
        var c=new Cast(p,skill,0);c.delta=delta;
        if(skill==R||skill==H){
            double radius=skill==R?STOP_RADIUS:HIGHEST_RADIUS;
            // (2.160.0) whom it holds judged where its presser saw them (held where they stand now)
            for(var e:near(c.world,c.origin,radius,p,false,c.then())){
                // (2.152.0) Gold Experience's tree is not one to hold (its blows on it come back all the same)
                if(e instanceof GoldTreeEntity)continue;
                // (2.236.0) nor King Crimson's clone: taken hold of, it is struck
                if(KingCrimsonClone.struck(e,p))continue;
                // (2.241.0) nor one whose King Crimson is at its heavy blows, his R coming at them from far off: its fists knock it away
                if(KingCrimsonHeavy.bats(e,p))continue;
                c.targets.put(e,e.getPos());CombatManager.interrupt(e);if(e instanceof PlayerEntity target)cancelCaster(target);
            }
        }
        CASTS.put(c.id,c);if(skill==R)rSlow(p,true);if(skill==E)eSlow(p,true);s.ready[skill==RUSH?T:skill]=readyAfter(skill,0,now);
        p.clearActiveItem();p.setSprinting(false);p.swingHand(Hand.MAIN_HAND,true);CombatManager.interrupt(p);
        sync(c);status(p,s);
        return true;
    }
    /**
     * (2.238.0) His time is erased (engine.TimeSkip: he struck King Crimson's clone): each skill of his under way goes on
     * just short of its last blow (KagenoRules.span), what it had to do before that never done, and is over, and ready
     * again, as much sooner. (M1's blow is its last, and T's fire burns on as it was: only his body's motion is cut there,
     * on the clients.)
     */
    private static void skip(ServerPlayerEntity p,long now){
        var s=STATES.get(p);boolean told=false;
        for(var c:CASTS.values()){
            if(c.player!=p||!KagenoRules.skips(c.skill))continue;
            int n=dev.sangwoo.celestialfall.engine.TimeSkip.ticks(c.age(),span(c.skill,c.combo));if(n<=0)continue;
            int slot=c.skill==RUSH?T:c.skill;long planned=readyAfter(c.skill,c.combo,c.start);
            c.start-=n;c.skipped+=n;
            if(s!=null&&s.ready[slot]==planned){s.ready[slot]-=n;told=true;}
        }
        if(told)status(p,s);
    }
    private static List<LivingEntity> near(ServerWorld world,Vec3d origin,double radius,ServerPlayerEntity p,boolean sight){return near(world,origin,radius,p,sight,world.getTime());}
    /**
     * (2.160.0) The same judged where they stood at {@code then} (engine.Rewind: where the cast's presser saw them; now
     * for an untimed one), the search grown by how far they may have gone since (as Star Platinum's time stop's).
     */
    private static List<LivingEntity> near(ServerWorld world,Vec3d origin,double radius,ServerPlayerEntity p,boolean sight,long then){
        long now=world.getTime();double since=then<now?.6*(now-then):0;
        // (2.110.0) not one in their vanilla mode (VanillaMode): nobody's skills take them
        return world.getEntitiesByClass(LivingEntity.class,new Box(origin,origin).expand(radius+1+since),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q))
            // (2.157.0) nor one untouchable from their evasive (2.236.0: King Crimson's clone is there to be struck)
            &&(!dev.sangwoo.celestialfall.combat.CombatManager.untouchable(e)||KingCrimsonClone.away(e))
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity)&&inside(feet(e,then,now).squaredDistanceTo(origin),radius)&&(!sight||p.canSee(e)));
    }
    /** (2.160.0) Where {@code e}'s feet were at {@code then} (engine.Rewind), or are: as they stand if {@code then} is not before {@code now}. */
    private static Vec3d feet(LivingEntity e,long then,long now){return then<now?dev.sangwoo.celestialfall.engine.Rewind.feet(e,then):e.getPos();}
    public static List<LivingEntity> radiusTargets(ServerPlayerEntity p,double radius){return near(p.getServerWorld(),p.getPos(),radius,p,false);}
    /** Point in the cast frame: forward, lateral (character's right) and height relative to the origin. */
    private static Vec3d local(Cast c,Vec3d p){return local(c,p,c.yaw);}
    /** {@code p} from the cast spot: ahead along {@code yaw}, to the right of it, and up. */
    private static Vec3d local(Cast c,Vec3d p,float yaw){Vec3d f=Vec3d.fromPolar(0,yaw),right=new Vec3d(-f.z,0,f.x),d=p.subtract(c.origin);return new Vec3d(d.dotProduct(f),d.dotProduct(right),d.y);}
    /** M1's reach: the half round the caster's feet ahead of where they faced as it began (KagenoRules; as before). */
    static final double M1_REACH=dev.sangwoo.celestialfall.engine.Moves.KAGENO_REACH;
    /**
     * (2.158.0) M1's blow judged against where its targets stood as its presser saw them as it landed there
     * (engine.Swings.seen, Rewind): whoever is within {@link #M1_REACH} of the caster, ahead of where they faced as it
     * began (as before), and seen by them.
     */
    private static List<LivingEntity> m1Targets(Cast c){
        long now=c.world.getTime();
        long then=dev.sangwoo.celestialfall.engine.Swings.seen(now,c.startPressed,M1_HIT,c.timed);
        Vec3d center=c.player.getPos(),facing=Vec3d.fromPolar(0,c.yaw);
        var near=c.world.getEntitiesByClass(LivingEntity.class,new Box(center,center).expand(M1_REACH+1+.6*(now-then)),e->e!=c.player&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q))&&(!CombatManager.untouchable(e)||KingCrimsonClone.away(e))&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity));
        List<LivingEntity> met=new ArrayList<>();
        for(var e:near){
            Vec3d at=dev.sangwoo.celestialfall.engine.Rewind.feet(e,then);
            if(!inside(at.squaredDistanceTo(center),M1_REACH)||!c.player.canSee(e))continue;
            if(at.subtract(center).multiply(1,0,1).normalize().dotProduct(facing)>-.05)met.add(e);
        }
        if(dev.sangwoo.celestialfall.engine.EngineDebug.watched()){
            var move=dev.sangwoo.celestialfall.engine.Moves.KAGENO.move(Math.max(1,Math.min(4,c.combo)));
            dev.sangwoo.celestialfall.engine.EngineDebug.lane(c.player,move,now,(int)(now-then),center,c.yaw,(dev.sangwoo.celestialfall.engine.Hitbox.Lane)move.hits.get(0).shape(),met,
                dev.sangwoo.celestialfall.engine.EngineDebug.near(c.player,center,then,M1_REACH));
        }
        return met;
    }
    /**
     * Whom the strike of this cast due now lands on. (2.160.0) Judged where its presser saw them (Cast.then: the cast's
     * press's lag, engine.Rewind), the caster and the spots as they stand.
     */
    private static List<LivingEntity> strikeTargets(Cast c){
        int age=c.age();long now=c.world.getTime(),then=c.then();
        // R's release: the time-stopped targets and whoever stands in the band it explodes along.
        if(c.skill==R&&age==R_RELEASE){
            var out=new LinkedHashSet<>(c.targets.keySet());
            out.addAll(near(c.world,c.origin.add(Vec3d.fromPolar(0,c.yaw).multiply(3.5)),12,c.player,false,then).stream().filter(e->{var l=local(c,feet(e,then,now));return rBand(l.x,l.y,l.z);}).toList());
            return new ArrayList<>(out);
        }
        if(c.skill==R||c.skill==H)return new ArrayList<>(c.targets.keySet());
        // T: the ≈6×6 character-height fire field, biased forward and to the sword side.
        if(c.skill==T)return near(c.world,c.origin.add(Vec3d.fromPolar(0,c.yaw).multiply(3)),9,c.player,false,then).stream().filter(e->{var l=local(c,feet(e,then,now));return l.x>=-2.6&&l.x<=8.6&&l.y>=-4.6&&l.y<=6.4&&l.z>=-2&&l.z<=7;}).toList();
        // T+: the arrival strike and the fire burst after it take whoever stands at the caster and the one the dash went
        // to; the spin cut everyone round him.
        if(c.skill==RUSH){
            double r=age==RUSH_FINISH?RUSH_SPIN_RADIUS:3;Vec3d at=c.player.getPos();
            // Right after the dash the server still sees the caster a tick or two short of where his client took him:
            // the arrival and the burst strike at the end of the planned dash (unless something stopped him well short).
            if(age<RUSH_FINISH&&c.dash!=null&&c.dash.squaredDistanceTo(at)<6*6)at=c.dash;
            var out=new LinkedHashSet<>(near(c.world,at,r,c.player,true,then));
            if(c.mark!=null&&c.mark.isAlive()&&c.mark.getWorld()==c.world&&feet(c.mark,then,now).squaredDistanceTo(at)<=(r+1.5)*(r+1.5))out.add(c.mark);
            return new ArrayList<>(out);
        }
        boolean field=c.skill==T||c.skill==Y;Vec3d center=c.skill==T?c.origin:c.player.getPos();double r=field?4:c.skill==RUSH?3.2:3.4;
        Vec3d facing=Vec3d.fromPolar(0,c.strikeYaw());
        if(c.skill==E){Vec3d right=new Vec3d(facing.z,0,-facing.x);return near(c.world,center,r,c.player,true,then).stream().filter(e->{Vec3d offset=feet(e,then,now).subtract(center);return thrustLane(offset.dotProduct(facing),offset.dotProduct(right),offset.y,e.getWidth()*.5);}).toList();}
        return near(c.world,center,r,c.player,true,then).stream().filter(e->field||feet(e,then,now).subtract(center).multiply(1,0,1).normalize().dotProduct(facing)>-.05).toList();
    }
    private static void tick(MinecraftServer server){
        for(var p:new ArrayList<>(STATES.keySet()))if(!valid(p)||server.getPlayerManager().getPlayer(p.getUuid())!=p||STATES.get(p).world!=p.getWorld())leave(p);
        for(var entry:new ArrayList<>(STATES.entrySet())){
            var p=entry.getKey();var s=entry.getValue();long now=p.getWorld().getTime();
            // (2.160.0) a hold begun on the engine ends with its presser's word (no pulses), or is given up as they are busy or as it lapses
            if(s.press>=0&&s.engineHold){if(busy(p)||holdLapsed(s.press,now)){s.press=-1;s.engineHold=false;}}
            else if(s.press>=0){if(now-s.pulse>6||busy(p)){s.press=-1;}else if(now-s.press>=HOLD){s.press=-1;begin(p,RUSH);}}
            // (2.158.0) a combo's last chance waited past as long as a press made in time may come
            breakCombo(p,s,now-SETTLE_SLACK);
            if(s.overUntil>0&&now>=s.overUntil){s.overUntil=0;s.boost=0;status(p,s);}
            // Passive 1 (초재생): 1 HP per second, applied as 0.5 every half second like the review's counter.
            if(now%10==0&&!frozen(p))p.heal(.5f);
            if(now%10==0)status(p,s);
        }
        // Owners with no casts still regenerate, and are initialized after equip/join.
        for(var p:server.getPlayerManager().getPlayerList())if(valid(p))STATES.computeIfAbsent(p,k->new State(k));
        MARKS.values().removeIf(m->!valid(m.owner)||!m.target.isAlive()||m.owner.getWorld()!=m.target.getWorld()||m.until<=m.target.getWorld().getTime());
        for(var c:new ArrayList<>(CASTS.values())){
            if(!CASTS.containsKey(c.id))continue;
            if(!valid(c.player)||c.player.getWorld()!=c.world||c.age()>=DURATION[c.skill]||c.age()<0){stop(c);continue;}
            // T+'s mark stays first among the targets, alive or not: the caster's client dashes to where it was held.
            c.targets.keySet().removeIf(e->e!=c.mark&&(!e.isAlive()||e.isRemoved()||e.getWorld()!=c.world||e instanceof ServerPlayerEntity p&&server.getPlayerManager().getPlayer(p.getUuid())!=p));
            int age=c.age();if(c.skill==R){boolean walk=rWalking(c.player);rSlow(c.player,walk);if(walk)c.player.setSprinting(false);}
            if(c.skill==E)eSlow(c.player,eWalking(c.player));
            // E: the caster walks and aims through the thrusts (user request, 2.38.2); as they end the finisher is
            // planted the way he faces.
            if(c.skill==E&&age>=E_PLANT&&Float.isNaN(c.aims[0])){c.aims[0]=MathHelper.wrapDegrees(c.player.getYaw());sync(c);}
            // (the tick before it does, so that everyone is told in time; 2.243.0: and in the very tick, before it holds anyone:
            // what was pressed between the two is on by then, and theirs tick after this)
            if(c.skill==R&&c.asked<2&&age>=R_GRAY-1+c.asked){
                c.asked=age>=R_GRAY?2:1;
                if(c.targets.keySet().removeIf(e->turnedAside(e,c.player)))sync(c);
            }
            if(KagenoRules.frozen(c.skill,age)){
                if(c.skill!=R)hold(c.player,c.origin,c.yaw,c.pitch);
                for(var e:c.targets.entrySet())hold(e.getKey(),e.getValue(),e.getKey().getYaw(),e.getKey().getPitch());
            }
            // T+: the fire slashes fly up their lines, each the way the caster faced as it left (user request: turning
            // while they are thrown sends the next one the new way), and each ends on the first one it reaches (user
            // request: it does not cut through to whoever stands behind) and strikes them; the first one struck is the
            // mark, where the dash goes.
            if(c.skill==RUSH&&age>=RUSH_SLASHES[0]&&age<=RUSH_ARRIVE){
                boolean struck=false,thrown=false;
                // (2.160.0) whom each slash reaches judged where its presser saw them
                long now=c.world.getTime(),then=c.then();
                for(int i=0;i<RUSH_SLASHES.length;i++){
                    if(age>=RUSH_SLASHES[i]&&Float.isNaN(c.aims[i])){c.aims[i]=MathHelper.wrapDegrees(c.player.getYaw());thrown=true;}
                    var sweep=rushSweep(i,age,c.slashEnd[i]);if(sweep==null)continue;double from=sweep[0],to=sweep[1];
                    float yaw=c.aims[i];Vec3d f=Vec3d.fromPolar(0,yaw);
                    LivingEntity first=null;double reach=0;
                    for(var e:near(c.world,c.origin.add(f.multiply((from+to)/2)),(to-from)/2+4,c.player,false,then)){var l=local(c,feet(e,then,now),yaw);if(rushPath(l.x,l.y,l.z,from-.5,to+.5)&&(first==null||l.x<reach)){first=e;reach=l.x;}}
                    if(first==null)continue;
                    c.slashEnd[i]=Math.max(1,reach);hit(c,first,rushSlashDamage(i),age);
                    if(c.targets.containsKey(first)){struck=true;if(c.mark==null){c.mark=first;c.markAt=c.targets.get(first);}}
                }
                if(struck||thrown)sync(c);
            }
            // T+ dash: the caster's own client moves him (velocity packets sent every tick get merged when several reach
            // a client in one frame, and the dash fell short in multiplayer). The server plans the same path, from where
            // he stood to just short of the mark (where it was held) or to the end of the range, aimed again every tick,
            // for where the arrival strikes.
            if(c.skill==RUSH&&age>=RUSH_START&&age<RUSH_ARRIVE){
                int k=age-RUSH_START;if(c.dash==null)c.dash=c.player.getPos();
                if(c.mark!=null&&c.mark.isAlive()&&c.mark.getWorld()==c.world&&c.targets.containsKey(c.mark))c.markAt=c.targets.get(c.mark);
                Vec3d dest=rushDestination(c.origin,Vec3d.fromPolar(0,c.dashYaw()),c.dash,c.markAt);
                c.dash=c.dash.add(dest.subtract(c.dash).multiply(1,0,1).multiply(rushStep(k)));
            }
            // Y: targets struck by the flash stand still until the launch, then rise straight up.
            if(c.skill==Y&&age==Y_FLASH)c.targets.clear();
            if(c.skill==Y&&age>=Y_LAUNCH&&age<Y_LAUNCH+16){
                for(var t:c.targets.keySet()){
                    int k=age-Y_LAUNCH;if(k>1&&t.isOnGround()||frozen(t))continue;
                    t.setVelocity(0,yLift(k),0);t.fallDistance=0;t.velocityModified=true;
                    if(t instanceof ServerPlayerEntity p)p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));
                }
            }
            // (2.158.0) M1's blow lands once: at M1_HIT, or at once if a hit begun a few ticks back (its press counted on
            // its presser's clock) went by it
            boolean m1=c.skill==M1&&!c.struck&&age>=M1_HIT;
            float amount=c.skill==M1?(m1?damage(M1,M1_HIT,c.combo):0):damage(c.skill,age,c.combo);
            if(m1)c.struck=true;
            if(amount>0){
                for(var target:m1?m1Targets(c):strikeTargets(c))hit(c,target,amount,c.skill==M1?M1_HIT:age);
            }
            // Hit 4's struck targets go out with the blow, so every viewer's trail follows the ones that fly.
            if(age%10==0||c.skill==Y&&age==Y_FLASH||m1&&c.combo==4&&!c.targets.isEmpty())sync(c);
        }
    }
    /**
     * (2.242.0) Whether R, whose time stops R_GRAY ticks after the key that chose whom it holds, finds {@code e} no longer
     * there to be held, asked the tick before it does and once more as it does: by then what stands there may be King Crimson's clone (struck so), or
     * their T foresee it (caught: KingCrimsonCounter), or have caught another's blow already, or their heavy blows knock it
     * away. As all else that takes hold of anyone asks when it does.
     */
    private static boolean turnedAside(LivingEntity e,ServerPlayerEntity by){
        return KingCrimsonClone.struck(e,by)||KingCrimsonErase.outside(e)||KingCrimsonHeavy.bats(e,by);
    }
    private static void hold(LivingEntity e,Vec3d pos,float yaw,float pitch){
        freeze(e);e.setPosition(pos);e.setYaw(yaw);e.setPitch(pitch);
        e.prevX=pos.x;e.prevY=pos.y;e.prevZ=pos.z;
        if(e instanceof ServerPlayerEntity p&&p.age%5==0){p.velocityModified=true;p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));}
    }
    private static void hit(Cast c,LivingEntity e,float amount,int age){
        if(!e.isAlive()||e.getWorld()!=c.world||e.isSpectator())return;
        if(e instanceof PlayerEntity other&&!c.player.shouldDamagePlayer(other))return;
        // (2.241.0) King Crimson's E knocks away what comes at its user from far off, before any of it does a thing to them;
        // of T, its fire too: it does not burn them once the blows are over
        if(c.turned.contains(e.getUuid()))return;
        if(KingCrimsonHeavy.bats(e,c.player)){if(c.skill==T)c.turned.add(e.getUuid());return;}
        var s=STATES.get(c.player);boolean over=s!=null&&s.overUntil>c.world.getTime();
        double multiplier=multiplier(c.world.isNight(),over?s.boost:0,false);
        var source=c.world.getDamageSources().playerAttack(c.player);
        boolean unblock=c.skill==R||c.skill==H||c.skill==Y||c.skill==E&&age==E_FINISH||c.skill==M1&&c.combo==4||c.skill==RUSH&&age==RUSH_FINISH;
        // (2.202.0) Stone Free's Y: a basic attack goes through a body come undone into thread, and nothing comes of it
        if(c.skill==M1&&StoneFreeBody.passes(e,source,c.combo!=4,StoneFreeRules.swing(c.start,c.combo)))return;
        if(unblock)CombatManager.interrupt(e);
        e.timeUntilRegen=0;
        // (its hits are counted as every player's are, 2.108.0: HitCounter; R's stored cut counts its R_CUTS slashes)
        if(dev.sangwoo.celestialfall.combat.HitCounter.weighing(KagenoRules.hits(c.skill,age),()->CombatManager.damageWithoutKnockback(e,source,(float)(amount*multiplier)))){
            // Attacker-side hit feedback (red cumulative number and blood), as in the review's dummy demos.
            // (one stopped in Star Platinum's stopped time: shown as time moves again, with all that came to them, 2.67.0)
            if(!StarPlatinumTimeStop.deferFeedback(c.player,e,(float)(amount*multiplier),c.strikeYaw())&&ServerPlayNetworking.canSend(c.player,DAMAGE)){var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat((float)(amount*multiplier));b.writeFloat(c.strikeYaw());ServerPlayNetworking.send(c.player,DAMAGE,b);}
            if((c.skill==T||c.skill==RUSH&&age<RUSH_FINISH)&&c.targets.putIfAbsent(e,e.getPos())==null)CombatManager.interrupt(e);
            // Overdrive: +0.01 damage multiplier per skill hit, a little more time, and the shadow mark
            // (lasting as long as the overdrive itself).
            if(over){long now=c.world.getTime();s.boost=Math.min(1,s.boost+.01f*KagenoRules.hits(c.skill,age));s.overUntil=Math.min(now+1800,s.overUntil+4);if(s.ready[Q]>now)s.ready[Q]=s.overUntil+COOLDOWN[Q];MARKS.put(e.getUuid(),new Mark(c.player,e,Math.max(now+200,s.overUntil)));}
            if(c.skill==Y&&(age==Y_STOMP||age==Y_FLASH)&&!frozen(e))c.targets.putIfAbsent(e,e.getPos());
            // every M1 hit staggers whom it strikes a moment (2.68.0, user request: "평타 맞으면 아주 조금 무력화에 90%
            // 슬로우 ... 모든 스탠드나 기본 평타에도 적용"): until the next hit could land, a little past (Stagger); one
            // stopped in Star Platinum's stopped time is staggered as time moves again
            if(c.skill==M1&&(!frozen(e)||StarPlatinumTimeStop.stopped(e)))dev.sangwoo.celestialfall.combat.HitStun.stagger(c.player,e,c.combo,dev.sangwoo.celestialfall.combat.Stagger.kageno(c.combo,c.start,c.world.getTime()));
            // M1 hit 4: the thrust sends whoever it strikes flying along it (2.37.0: no hold and no rising cut).
            if(c.skill==M1&&c.combo==4&&!frozen(e)){
                c.targets.put(e,e.getPos());
                // (2.157.0) told once (the engine's Launch): sent a second time here besides, a client moving between was thrown twice
                dev.sangwoo.celestialfall.engine.Launch.at(e,Vec3d.fromPolar(0,c.yaw).multiply(M1_FLY).add(0,M1_FLY_UP,0));
            }
            // R strikes without knockback (user request, 2.37.0): its targets stay where they stand when the release hits.
            // T+'s spin cut throws everyone it strikes out away from the caster.
            if(c.skill==RUSH&&age==RUSH_FINISH&&!frozen(e)){
                Vec3d away=e.getPos().subtract(c.player.getPos()).multiply(1,0,1);if(away.lengthSquared()<1e-4)away=Vec3d.fromPolar(0,c.yaw);
                dev.sangwoo.celestialfall.engine.Launch.at(e,away.normalize().multiply(.75).add(0,.32,0));
            }
        }
    }
    public static float outgoingDamage(ServerPlayerEntity p,float base){var s=STATES.get(p);float boost=s!=null&&s.overUntil>p.getWorld().getTime()?s.boost:0;return (float)(base*multiplier(p.getWorld().isNight(),boost,false));}
    /** Shadow marks amplify incoming damage once, including attacks from other players. */
    public static float incomingDamage(LivingEntity target,float amount){
        if(target.getWorld().isClient||!MapGate.enabled(target.getWorld()))return amount;
        var mark=MARKS.get(target.getUuid());
        return mark!=null&&mark.target==target&&mark.until>target.getWorld().getTime()&&valid(mark.owner)&&mark.owner.getWorld()==target.getWorld()?amount*1.15f:amount;
    }
    /** Call from other stand time-stop implementations; Kageno's own R captures targets but permits the caster to walk at half speed. */
    public static boolean ignoresTimeStop(PlayerEntity p,String source){return StandManager.kageno(p)&&KagenoRules.ignoresForeignTimeStop(source);}
    private static void sound(Cast c,SoundEvent event,float volume,float pitch){c.world.playSound(null,c.player.getBlockPos(),event,SoundCategory.PLAYERS,volume,pitch);}
    private static void sync(Cast c){
        for(var viewer:c.world.getPlayers())if(viewer==c.player||c.targets.containsKey(viewer)||viewer.squaredDistanceTo(c.origin)<96*96){
            if(!ServerPlayNetworking.canSend(viewer,CAST))continue;
            var b=PacketByteBufs.create();b.writeUuid(c.id);b.writeUuid(c.player.getUuid());b.writeIdentifier(c.world.getRegistryKey().getValue());b.writeByte(c.skill);b.writeByte(c.combo);b.writeLong(c.start+c.skipped);b.writeLong(c.world.getTime()+c.skipped);vec(b,c.origin);b.writeFloat(c.yaw);b.writeVarInt(c.targets.size());
            for(var t:c.targets.entrySet()){b.writeUuid(t.getKey().getUuid());b.writeInt(t.getKey().getId());vec(b,t.getValue());}
            for(float y:c.aims)b.writeFloat(y);
            ServerPlayNetworking.send(viewer,CAST,b);c.viewers.add(viewer.getUuid());
        }
    }
    private static void vec(net.minecraft.network.PacketByteBuf b,Vec3d v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static void status(ServerPlayerEntity p,State s){
        long now=p.getWorld().getTime();
        for(var viewer:p.getServerWorld().getPlayers())if(viewer==p||viewer.squaredDistanceTo(p)<96*96){
            if(!ServerPlayNetworking.canSend(viewer,STATUS))continue;
            var b=PacketByteBufs.create();b.writeUuid(p.getUuid());b.writeIdentifier(p.getWorld().getRegistryKey().getValue());b.writeLong(s.overUntil);b.writeFloat(s.boost);
            for(long value:s.ready)b.writeLong(value);
            var marks=MARKS.values().stream().filter(m->m.owner==p&&m.until>now).toList();b.writeVarInt(marks.size());
            for(var m:marks){b.writeUuid(m.target.getUuid());b.writeInt(m.target.getId());b.writeLong(m.until);}
            ServerPlayNetworking.send(viewer,STATUS,b);
        }
    }
    /** Whether one of the player's R casts still holds his actions ({@link KagenoRules#rWalking}): the slowdown lasts that long, not as long as R's effects. */
    private static boolean rWalking(ServerPlayerEntity p){for(var c:CASTS.values())if(c.player==p&&c.skill==R&&KagenoRules.rWalking(c.age()))return true;return false;}
    private static boolean eWalking(ServerPlayerEntity p){for(var c:CASTS.values())if(c.player==p&&c.skill==E&&KagenoRules.eWalking(c.age()))return true;return false;}
    /** E's caster walks at a fifth of his speed while its thrusts go (2.57.0; a twentieth until 2.58.0), the way R's walks at half. */
    private static void eSlow(ServerPlayerEntity p,boolean active){
        var attr=p.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);if(attr==null)return;
        if(!active){attr.removeModifier(E_SLOW);return;}
        if(attr.getModifier(E_SLOW)==null)attr.addTemporaryModifier(new net.minecraft.entity.attribute.EntityAttributeModifier(E_SLOW,"Kageno E slow walk",-KagenoRules.E_SLOW,net.minecraft.entity.attribute.EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    private static void rSlow(ServerPlayerEntity p,boolean active){
        var attr=p.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);if(attr==null)return;
        if(!active){attr.removeModifier(R_SLOW);return;}
        if(attr.getModifier(R_SLOW)==null)attr.addTemporaryModifier(new net.minecraft.entity.attribute.EntityAttributeModifier(R_SLOW,"Kageno R half walk speed",-.5,net.minecraft.entity.attribute.EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    private static void stop(Cast c){
        CASTS.remove(c.id);if(c.skill==R)rSlow(c.player,rWalking(c.player));if(c.skill==E)eSlow(c.player,eWalking(c.player));
        // A cooldown runs from when its skill is over (user request, 2.44.0): one stopped short starts it now. The status
        // goes before the stop, so the client still knows which of T and T held it was.
        var s=STATES.get(c.player);int slot=c.skill==RUSH?T:c.skill;
        long planned=readyAfter(c.skill,c.combo,c.start),due=readyAt(c.skill,c.combo,c.start,c.world.getTime());
        // (2.158.0) M1's hit stopped short: the combo machine's (a fourth rests from now)
        if(c.skill==M1){if(s!=null&&s.swings.combo==c.combo&&s.swings.start==c.start&&s.swings.stop(c.world.getTime()))rested(c.player,s);}
        else if(s!=null&&slot<s.ready.length&&due<planned&&s.ready[slot]==planned){s.ready[slot]=due;status(c.player,s);}
        for(var id:c.viewers){var p=c.world.getServer().getPlayerManager().getPlayer(id);if(p!=null&&ServerPlayNetworking.canSend(p,STOP)){var b=PacketByteBufs.create();b.writeUuid(c.id);ServerPlayNetworking.send(p,STOP,b);}}
        if(c.player.isAlive())c.player.setVelocity(0,0,0);
    }
    private static void cancelCaster(PlayerEntity p){for(var c:new ArrayList<>(CASTS.values()))if(c.player==p)stop(c);}
    /**
     * The caster is incapacitated (2.60.0: struck by Star Platinum's Star Finger, CombatManager.incapacitate): whatever
     * they were casting stops there (its cooldown running from now, as for any cast cut short).
     */
    public static void disable(PlayerEntity p){cancelCaster(p);}
    /**
     * Drops the player's stand state. Its last status tells them its cooldowns are gone too (a fresh state starts ready, and
     * no further status comes for this one).
     */
    public static void leave(ServerPlayerEntity p){cancelCaster(p);rSlow(p,false);eSlow(p,false);var s=STATES.remove(p);if(s!=null){s.overUntil=0;s.boost=0;Arrays.fill(s.ready,0);status(p,s);}MARKS.values().removeIf(m->m.owner==p||m.target==p);for(var c:CASTS.values())c.targets.remove(p);}
    public static void clear(MinecraftServer server){for(var c:new ArrayList<>(CASTS.values()))stop(c);for(var p:new ArrayList<>(STATES.keySet()))leave(p);}
    /** Clears the player's cooldowns (no-cooldown mode calls this every tick); the status sent twice a second tells their client. */
    public static void resetCooldown(ServerPlayerEntity p){var s=STATES.get(p);if(s!=null){Arrays.fill(s.ready,0);s.swings.ready=Math.min(s.swings.ready,s.swings.combo>=1?s.swings.start+M1_STEP:0);}}
    /** The tick this player's skill {@code slot} is ready again (0: ready, or none used; for the tools). */
    public static long ready(PlayerEntity p,int slot){var s=p==null?null:STATES.get(p);return s==null||slot<0||slot>=s.ready.length?0:s.ready[slot];}
}
