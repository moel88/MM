package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.boss.BossPlayer;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.engine.Attacks;
import dev.sangwoo.celestialfall.engine.Rewind;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.engine.Swings;
import dev.sangwoo.celestialfall.training.TrainingDummyEntity;
import dev.sangwoo.celestialfall.xchara.XCharaPull;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;

/**
 * King Crimson's H, the Epitaph (2.239.0, user request: "이번에는 H 에피타프 플레이어 머리에서 에피타프가 생기고 미래를 예지 할 수 있어
 * 미래예지를 사용하면 일단 속도가 1.5배 올라가고 … 킹크림슨 플레이어는 미래 예지로 상대가 미래에 어떻게 때릴지 붉은색 잔상으로 궤적을 읽을 수
 * 있어 광역 스킬이야"; made anew in 2.240.0, user request: "자동으로 싸우는거 말고 적의 공격을 1.5초 지연시키는 방법을 사용하는건 어때?",
 * "그럼 1초 뒤에 미래를 볼 수 있지 않나 애피타프로"; KingCrimsonRules has all of it and the numbers). With the stand out, H (the
 * engine's input: Attacks.Skill, a tap) catches every enemy near ({@link #takes}: players, the bosses, the training
 * dummies), and its user is faster.
 * <p>
 * <b>A caught player ({@link Taken}) fights on by their own keys, but all of it reaches their body EPITAPH_DELAY ticks later</b>:
 * their client holds back what their hands do (client.stand.CrimsonDelay; nothing here holds or moves them), and tells of
 * it as it is done ({@link #WILL}, EpitaphWill). What will come of it till then is worked out here ({@link
 * EpitaphForecast}), and King Crimson's user, whose screen shows it a second before it comes, is told ({@link #told}).
 * <p>
 * <b>A boss or a dummy has no keys</b>: it is played by a mind (EpitaphMind) that fights King Crimson's user with that one's
 * own basic attack and skills (EpitaphKit) and makes up its mind EPITAPH_DELAY ticks before it strikes. What it made up is
 * carried out here tick for tick: as a tick begins the body is put where it will be ({@link #puts}), as it ends the keys of
 * that tick are pressed on the body's own character ({@link #does}).
 * <p>
 * What takes hold of a caught body (a blow that staggers or throws it, a grab, a cutscene, time stopped), or anything that
 * makes what was foretold of it untrue, breaks its future off ({@link #breaks}): once it is free, what is to come is told
 * anew. A cooldown runs from the end (2.44.0's rule).
 */
public final class KingCrimsonEpitaph {
    public static final Identifier EVENT=CelestialFall.id("king_crimson_epitaph_event_v2"),PLAN=CelestialFall.id("king_crimson_epitaph_plan_v2");
    /** Said by a server that takes King Crimson's H (a receiver of nothing): a client predicts it only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("king_crimson_h_v2");
    /** (2.240.0) What a caught player's hands and eyes were at in a tick, from their client (EpitaphWill). */
    public static final Identifier WILL=CelestialFall.id("king_crimson_epitaph_will_v1");
    /** The event's kinds: it begins; it is on (told again every second, and as one taken is free of it); it is over. */
    public static final int BEGAN=0,ON=1,ENDED=2;
    /** Why it is over: its time was up; its stand went in or its user is gone; it ran one it had caught through from behind. */
    public static final int TIME=0,AWAY=1,PIERCED=2;
    /** The plan's kinds: what will be, more of it; it is broken off. */
    public static final int STEPS=0,BROKEN=1;
    /** What a step's bits say. */
    public static final int GROUND=1,RUNS=2,BLOW=4,GUARD=8;
    /** What a step has a body do: nothing new, a basic attack, a key pressed, the one it held let go, a dash (which way: {@code (forward+1)*3+side+1} in its swing). */
    public static final int NOTHING=0,BASIC=1,PRESS=2,LET=3,DASH=4;
    /** Its user's speed (the client keeps its lens still while it is on: StandFovMixin). */
    public static final UUID SPEED=UUID.fromString("0f1f7e02-6c53-4f0e-9d61-5b2a7e4c2390");
    private static final int RATE=20,WORDS=80;
    /** The body is not where its plan has it by more than this: something else moved it (blocks). */
    private static final double OFF=.3;
    /** A press that is not taken is tried again for this many ticks (its body not quite free yet) before the future is broken off. */
    private static final int LATE=3;

    private static final class State {
        final ServerWorld world;ServerPlayerEntity user;
        boolean on;long start=Long.MIN_VALUE/4,end,ready;
        final List<Taken> taken=new ArrayList<>();final List<EpitaphMind> band=new ArrayList<>();
        /** Where its user was as the last tick ended, and the way they go (blocks a tick, smoothed). */
        Vec3d was=Vec3d.ZERO,goes=Vec3d.ZERO;
        int window,presses;
        State(ServerPlayerEntity p){world=p.getServerWorld();user=p;}
        /** Where its user will be, as far as can be told at {@code now}: on as they go, no farther than nothing stands in it. */
        EpitaphMind.Foe foe(long now){
            Vec3d at=user.getPos();double speed=goes.horizontalLength();
            if(speed<.04)return tick->new double[]{at.x,at.y,at.z};
            Vec3d way=goes.multiply(1/speed);double most=Math.min(8.5,Math.min(.45,speed)*(EPITAPH_DELAY+12));
            for(double h:new double[]{.7,1.6}){
                Vec3d from=at.add(0,h,0);
                var hit=world.raycast(new RaycastContext(from,from.add(way.multiply(most+.4)),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,user));
                if(hit.getType()!=HitResult.Type.MISS)most=Math.min(most,Math.max(0,hit.getPos().distanceTo(from)-.4));
            }
            double far=most;
            return tick->{double k=Math.min(far,Math.min(.45,speed)*Math.max(0,tick-now));return new double[]{at.x+way.x*k,at.y,at.z+way.z*k};};
        }
    }
    /** One it has caught: the body, and what tells of its future: its player's own keys on their way to it, or the mind that plays it. */
    private static final class Taken {
        final State by;final LivingEntity body;
        /** One of the two: a player's, or a boss's or a dummy's. */
        final EpitaphForecast hands;final EpitaphMind mind;
        /** Its future is known (a player's), or a mind plays it by it. */
        boolean drives;int serial;
        // ---- a player's
        /** The words of theirs in this second, when the last came, and when their last basic attack began. */
        int words,window;long heard=Long.MIN_VALUE/4,swung=Long.MIN_VALUE;
        /** Nothing is foretold of them until then (what was, broke off again and again). */
        long rests;int breaks;long broke;
        // ---- a mind's
        /** What will be, from the next tick on; the step the body does now (null: the mind does not have it), and up to which tick its user has been told. */
        final ArrayDeque<EpitaphMind.Step> plan=new ArrayDeque<>();EpitaphMind.Step step;long said;
        boolean skipped;int waits;
        /** A press not taken yet, for how long; the skill whose key is held down for it, and that key (-1: none). */
        EpitaphMind.Step late;int lateFor,held=-1;
        Taken(State s,LivingEntity e){
            by=s;body=e;var land=new EpitaphLand(s.world,e);
            // (one with no client of their own to tell of their keys, as the stand-ins the scenes are filmed with, is played as a boss is)
            if(e instanceof ServerPlayerEntity p&&!(p instanceof BossPlayer)&&ServerPlayNetworking.canSend(p,PLAN)){hands=new EpitaphForecast(new Person(p),land,new Sight(p),s.end);mind=null;}
            else{mind=new EpitaphMind(e instanceof ServerPlayerEntity p?new Fighter(p):new Dummy((TrainingDummyEntity)e),land,s.band,s.end,s.world.random.nextLong());hands=null;}
        }
        EpitaphKit.Basic basic(){return mind!=null?mind.basic():hands.basic();}
    }
    private static final Map<UUID,State> STATES=new HashMap<>();
    private static final Map<UUID,Taken> TAKEN=new HashMap<>();
    /** A mind strikes with what its body's hand holds (Minecraft's own attack: CombatManager lets it through). */
    private static boolean acting;
    private KingCrimsonEpitaph(){}

    public static void initialize(){
        Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerPlayNetworking.registerGlobalReceiver(WILL,(server,player,handler,buf,response)->{
            var w=EpitaphWill.read(buf);if(w!=null)server.execute(()->hears(player,w));
        });
        ServerTickEvents.START_SERVER_TICK.register(KingCrimsonEpitaph::puts);
        // (after everything else has been judged this tick: what is pressed now begins now, and lands counted from now)
        var after=CelestialFall.id("epitaph");
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE,after);
        ServerTickEvents.END_SERVER_TICK.register(after,KingCrimsonEpitaph::tick);
        dev.sangwoo.celestialfall.engine.TimeSkip.register(KingCrimsonEpitaph::skip);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{
            var p=handler.player;var c=TAKEN.get(p.getUuid());if(c!=null)drop(c);
            var s=STATES.remove(p.getUuid());if(s!=null&&s.on)over(s,AWAY,s.world.getTime());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{STATES.clear();TAKEN.clear();acting=false;});
    }
    private static State state(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){
            long ready=s==null?0:s.ready;if(s!=null&&s.on)over(s,AWAY,s.world.getTime());
            s=new State(p);s.ready=Math.max(ready,s.ready);STATES.put(p.getUuid(),s);
        }
        return s;
    }
    private static Taken of(LivingEntity e){
        if(TAKEN.isEmpty()||e==null)return null;
        var c=TAKEN.get(e.getUuid());return c==null||c.body!=e?null:c;
    }
    /** Whether {@code p} looks into the future now. */
    public static boolean foresees(LivingEntity p){var s=STATES.get(p.getUuid());return s!=null&&s.on&&s.user==p;}
    /** Whether {@code e} is caught now. */
    public static boolean caught(LivingEntity e){return of(e)!=null;}
    /** Whether {@code p}'s own Epitaph, on now, has {@code e} (its brand is on them). */
    public static boolean has(LivingEntity p,LivingEntity e){var c=of(e);return c!=null&&c.by.on&&c.by.user==p;}
    /** {@code p}'s King Crimson has run one it had caught through from behind ({@link KingCrimsonErase#strike}): the future is seen no more from now on (user request: "등을 쳐서 구멍을 뚫는순간 미래예지는 끝나게"), and all it had caught are free. */
    static void pierced(ServerPlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null&&s.on&&s.user==p)over(s,PIERCED,s.world.getTime());}
    /** Whether its body goes by a mind's plan now (a boss's or a dummy's). */
    public static boolean drives(LivingEntity e){var c=of(e);return c!=null&&c.mind!=null&&c.drives;}
    /** Whom the mind that plays {@code e} fights (null: none does). */
    public static LivingEntity foe(LivingEntity e){var c=of(e);return c==null||c.mind==null?null:c.by.user;}
    /** Whether a mind strikes with what its body's hand holds right now (CombatManager). */
    public static boolean acting(){return acting;}
    /** The tick this player's H is ready again (0 if they have not used it). */
    public static long ready(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not King Crimson (StandManager): H's cooldown is gone. */
    public static void forget(PlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null&&!s.on)s.ready=0;}

    // ───────────────────────────── the key ─────────────────────────────

    /** H on the combat engine (engine.Attacks.Skill), taken as it comes. */
    public static final Attacks.Skill SKILL=new Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==SkillKeys.H&&StandManager.kingCrimson(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){return input(p,pressed);}
    };
    /** H pressed, counted against RATE. Returns whether it began. */
    static boolean input(ServerPlayerEntity p,long pressed){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,pressed);
    }
    /** Whether H may begin now: the stand out, its user free (it takes no hand: a punch of theirs goes on), nothing holding them, and it ready again. */
    private static boolean may(ServerPlayerEntity p,State s,long now){
        if(s.on||!KingCrimsonPunch.punches(p)||p.isSleeping()||CombatManager.busy(p,false)||CombatManager.cinematic(p)||KingCrimsonErase.erasing(p)
            ||StarPlatinumTimeStop.holds(p)||XCharaPull.caught(p)||caught(p))return false;
        return now>=s.ready||NoCooldownState.enabled(p);
    }
    /** H: everyone near is taken where its presser saw them ({@code pressed}: their clock's tick, negative for none). Returns whether it began. */
    public static boolean request(ServerPlayerEntity p,long pressed){
        long now=p.getWorld().getTime();var s=state(p);
        if(!may(p,s,now))return false;
        s.user=p;s.on=true;s.start=now;s.end=now+EPITAPH_LENGTH;s.was=p.getPos();s.goes=p.getPos().subtract(Rewind.feet(p,now-2)).multiply(.5,0,.5);
        // (shown resting from the press on as if it ran its length: the cooldown list has its own word for it being on)
        s.ready=NoCooldownState.enabled(p)?s.end:epitaphReady(s.end);
        s.taken.clear();s.band.clear();
        long then=Rewind.back(now,Rewind.delta(now,pressed));
        for(var e:s.world.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(EPITAPH_RANGE+9),e->takes(p,e))){
            Vec3d d=Rewind.feet(e,then).subtract(p.getPos());
            // (an evasive's moment, Stone Free's strip: not taken; another King Crimson's clone: struck)
            if(epitaphTakes(d.x,d.y,d.z,e.getWidth()/2)&&!CombatManager.untouchable(e,p))take(s,e,now);
        }
        faster(p,true);tell(s,BEGAN,TIME,now);
        return true;
    }
    /** Whether {@code e} is an enemy of {@code p}'s that H takes: a player (the PvP rule, not one in their vanilla mode, none who looks into the future themself or is taken already), a boss or a training dummy. */
    private static boolean takes(ServerPlayerEntity p,LivingEntity e){
        if(e==p||!e.isAlive()||e.isSpectator()||caught(e)||foresees(e))return false;
        if(e instanceof TrainingDummyEntity d)return !d.getCommandTags().contains(dev.sangwoo.celestialfall.training.TrainingDummies.ATOMIC_TAG);
        return e instanceof ServerPlayerEntity q&&!dev.sangwoo.celestialfall.map.VanillaMode.on(q)&&p.shouldDamagePlayer(q);
    }
    private static void faster(ServerPlayerEntity p,boolean on){
        var speed=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);if(speed==null)return;
        boolean has=speed.getModifier(SPEED)!=null;
        if(on&&!has)speed.addTemporaryModifier(new EntityAttributeModifier(SPEED,"King Crimson's Epitaph",EPITAPH_SPEED,EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
        else if(!on&&has)speed.removeModifier(SPEED);
    }

    // ───────────────────────────── one taken ─────────────────────────────

    private static void take(State s,LivingEntity e,long now){
        var c=new Taken(s,e);s.taken.add(c);TAKEN.put(e.getUuid(),c);
        if(c.mind==null)return;
        c.mind.still=s.start+EPITAPH_DELAY;
        s.band.add(c.mind);if(!(e instanceof ServerPlayerEntity v))return;
        // a boss: whatever it was at with its hands is let go of
        if(v.hasVehicle())v.stopRiding();
        if(v.isSleeping())v.wakeUp(true,true);
        v.clearActiveItem();
        CombatManager.guardInput(v,false);CombatManager.runRequest(v,false);v.setSprinting(false);v.setSneaking(false);
        for(int code:EpitaphKit.KEYS)lets(v,code,now);
    }
    private static void lets(ServerPlayerEntity v,int code,long now){
        try{var k=Attacks.skill(v,code);if(k!=null)k.release(v,code,now,-1);}
        catch(RuntimeException x){CelestialFall.LOGGER.warn("Epitaph: a key of {}'s could not be let go",v.getEntityName(),x);}
    }
    /** {@code c} is free again (it died, it is gone, or it is over). */
    private static void drop(Taken c){
        if(c.held>=0&&c.body instanceof ServerPlayerEntity v)lets(v,c.held,v.getWorld().getTime());
        c.held=-1;c.drives=false;c.plan.clear();c.by.taken.remove(c);if(c.mind!=null)c.by.band.remove(c.mind);
        TAKEN.remove(c.body.getUuid(),c);
    }

    /** Whether another has hold of {@code e}: staggered, stopped, grabbed, in a cutscene of someone's. */
    private static boolean gripped(LivingEntity e,long now){
        if(HitStun.stunned(e)||StarPlatinumTimeStop.stopped(e)||StarPlatinumInhale.held(e)||XCharaPull.caught(e)||StoneFreeLasso.caught(e)||KingCrimsonErase.held(e)
            ||CrazyDiamondPunch.held(e)||CrazyDiamondBreak.lifted(e)||StarPlatinumBeatdown.involved(e)||KagenoManager.frozen(e))return true;
        if(e instanceof TrainingDummyEntity d)return d.combatState().locked(now);
        if(!(e instanceof ServerPlayerEntity v))return true;
        return CombatManager.incapacitated(v)||v.hasVehicle()||v.isSleeping()||StandArrow.stabbing(v)||dev.sangwoo.celestialfall.xchara.XCharaErase.carried(v)||swept(v);
    }
    /** Whether a skill of its own carries it off in a way of its own, or takes it out of all this. */
    private static boolean swept(ServerPlayerEntity v){
        return dev.sangwoo.celestialfall.xchara.XCharaUltimate.involved(v)||dev.sangwoo.celestialfall.samurai.SamuraiUltimate.involved(v)
            ||dev.sangwoo.celestialfall.isosang.IsosangAttack.casting(v)||dev.sangwoo.celestialfall.isosang.IsosangAttack.raised(v)
            ||GoldExperienceOverdrive.out(v)||StoneFreeLasso.holding(v)||KingCrimsonErase.erasing(v)||KingCrimsonClone.away(v);
    }
    /** Whether something has hold of {@code e} so that a mind cannot play it: {@link #gripped}, or a skill of its own that holds it. */
    private static boolean bound(LivingEntity e,long now){
        return gripped(e,now)||e instanceof ServerPlayerEntity v&&(StarPlatinumTimeStop.holds(v)||dev.sangwoo.celestialfall.combat.CutsceneGlow.glowing(v)||CrazyDiamondBreak.holding(v)||GoldExperienceTree.holding(v));
    }
    /** Whether something has thrown it since it was put where it is (it was left with no way of its own then). */
    private static boolean thrown(LivingEntity e){Vec3d v=e.getVelocity();return v.x*v.x+v.z*v.z>.02||v.y>.1;}
    /** Whether a mind may begin to play {@code c} now: nothing has hold of it, it is at nothing, it stands (or has been in the air a while), its stand is out. */
    private static boolean free(Taken c,long now){
        c.waits++;
        if(bound(c.body,now))return false;
        if(!(c.body instanceof ServerPlayerEntity v))return c.waits>1;
        if(CombatManager.busy(v)||CombatManager.cinematic(v)||KingCrimsonPunch.punching(v))return false;
        if(!v.isOnGround()&&!v.isTouchingWater()&&c.waits<25)return false;
        if(StandSummon.canBeOut(v)&&!StandSummon.out(v)){if(c.waits%5==2)StandSummon.toggle(v);return false;}
        return c.waits>1;
    }

    // ───────────────────────────── its course ─────────────────────────────

    /** As a tick begins: every body a mind plays is where its plan has it as this tick ends. */
    private static void puts(MinecraftServer server){
        if(TAKEN.isEmpty())return;
        for(var c:new ArrayList<>(TAKEN.values())){
            c.step=null;if(!c.drives||c.mind==null)continue;
            long next=c.by.world.getTime()+1;
            while(!c.plan.isEmpty()&&c.plan.peekFirst().tick()<next)c.plan.pollFirst();
            if(c.plan.isEmpty()||c.plan.peekFirst().tick()!=next||c.body.isRemoved()||!c.body.isAlive()||c.body.getWorld()!=c.by.world)continue;
            c.step=c.plan.pollFirst();puts(c.body,c.step);
        }
    }
    private static void puts(LivingEntity e,EpitaphMind.Step st){
        // (walked there, so that its steps are heard and what it treads on knows; then exactly there)
        e.move(MovementType.SELF,new Vec3d(st.x()-e.getX(),st.y()-e.getY(),st.z()-e.getZ()));
        if(e instanceof ServerPlayerEntity v&&v.isSprinting()!=st.run())v.setSprinting(st.run());
        stands(e,st);
        if(e instanceof ServerPlayerEntity v){v.networkHandler.syncWithPlayerPosition();v.getServerWorld().getChunkManager().updatePosition(v);}
    }
    private static void stands(LivingEntity e,EpitaphMind.Step st){
        e.setPosition(st.x(),st.y(),st.z());e.setYaw(st.yaw());e.setHeadYaw(st.yaw());e.setBodyYaw(st.yaw());e.setPitch(st.pitch());
        e.setOnGround(st.ground());e.setVelocity(Vec3d.ZERO);e.fallDistance=0;
    }
    /** After a body that walks by itself on the server has had its own tick (a boss's: BossPlayer): it is where its plan has it, unless something has thrown it. */
    public static void stays(LivingEntity e){
        var c=of(e);if(c==null||!c.drives||c.step==null||thrown(e)||bound(e,e.getWorld().getTime()))return;
        if(e.squaredDistanceTo(c.step.x(),c.step.y(),c.step.z())<.5*.5)stands(e,c.step);
    }

    private static void tick(MinecraftServer server){
        if(STATES.isEmpty())return;
        for(var en:new ArrayList<>(STATES.entrySet())){
            var s=en.getValue();long now=s.world.getTime();var p=server.getPlayerManager().getPlayer(en.getKey());
            if(s.on){
                var u=s.user;
                if(p!=u||u.isRemoved()||u.getServerWorld()!=s.world||!u.isAlive()||!KingCrimsonPunch.punches(u))over(s,AWAY,now);
                else if(now>=s.end){for(var c:s.taken)if(c.drives&&c.step!=null)does(c,c.step,now);over(s,TIME,now);}
                else{
                    // the way its user goes, smoothed (a step to and fro is not yet a way: a second of it is)
                    Vec3d at=u.getPos(),went=at.subtract(s.was).multiply(1,0,1);s.was=at;if(went.horizontalLengthSquared()>4)went=Vec3d.ZERO;
                    s.goes=s.goes.lerp(went,.13);
                    faster(u,true);var foe=s.foe(now);boolean fewer=false;
                    for(var c:new ArrayList<>(s.taken)){
                        if(c.body.isRemoved()||!c.body.isAlive()||c.body.getWorld()!=s.world||c.body.isSpectator()){drop(c);fewer=true;}
                        else if(c.mind!=null)plays(c,foe,now);
                        else foretells(c,(ServerPlayerEntity)c.body,now);
                    }
                    if(fewer||(now-s.start)%20==0)tell(s,ON,TIME,now);
                }
            }
            if(p==null||p.getServerWorld()!=s.world&&!s.on&&now>=s.ready)STATES.remove(en.getKey(),s);
        }
    }
    /** One tick of {@code c}'s: what its plan has now is done, and the mind makes up one tick more; or, not played, it is as soon as it may be. */
    private static void plays(Taken c,EpitaphMind.Foe foe,long now){
        var e=c.body;
        if(c.drives){
            var st=c.step;
            boolean broken=st==null||c.skipped||bound(e,now)||thrown(e)||e.squaredDistanceTo(st.x(),st.y(),st.z())>OFF*OFF||!does(c,st,now);
            if(broken){breaks(c,now);return;}
        }else{
            if(!free(c,now))return;
            c.drives=true;c.skipped=false;c.late=null;c.plan.clear();c.serial++;c.said=now;
            c.mind.begin(now,e.getX(),e.getY(),e.getZ(),MathHelper.wrapDegrees(e.getYaw()),e.getPitch(),e.isOnGround());
        }
        c.plan.addAll(c.mind.plan(now,foe));
        // (its user is told as much of it as of a player's: what is a little more than a second off)
        var more=new ArrayList<EpitaphMind.Step>();
        for(var st:c.plan)if(st.tick()>c.said&&st.tick()<=now+EPITAPH_PLAN)more.add(st);
        if(!more.isEmpty()){c.said=more.get(more.size()-1).tick();told(c,STEPS,now,more);}
    }
    /** What was to be will not be: something has taken hold of it, or it did otherwise. */
    private static void breaks(Taken c,long now){
        if(c.held>=0&&c.body instanceof ServerPlayerEntity v)lets(v,c.held,now);
        c.held=-1;c.drives=false;c.skipped=false;c.late=null;c.step=null;c.plan.clear();c.waits=0;if(c.hands!=null)c.hands.stops();
        told(c,BROKEN,now,List.of());
    }
    /** (2.238.0's engine.TimeSkip) The time was erased out of what {@code p} does (their blow met King Crimson's clone): what was foretold of them does not hold. */
    private static void skip(ServerPlayerEntity p,long now){
        var c=of(p);if(c==null||!c.drives)return;
        if(c.mind!=null)c.skipped=true;else{c.hands.forgets();breaks(c,now);}
    }

    // ───────────────────────────── a player's own keys, on their way to their body ─────────────────────────────

    /** Their client's word of what their hands and eyes were at in a tick (no more than it may send). */
    private static void hears(ServerPlayerEntity p,EpitaphWill w){
        var c=of(p);if(c==null||c.hands==null)return;
        int second=p.getServer()==null?0:p.getServer().getTicks()/20;if(c.window!=second){c.window=second;c.words=0;}
        if(++c.words<=WORDS&&c.hands.hears(w))c.heard=p.getWorld().getTime();
    }
    /** One tick of a caught player's: what their keys will come to is told as far as it is known; what no longer holds is broken off, and told anew. */
    private static void foretells(Taken c,ServerPlayerEntity v,long now){
        var h=c.hands;swings(c,v,now);
        if(!h.knows())return;
        boolean gripped=gripped(v,now);double x=v.getX(),y=v.getY(),z=v.getZ();
        if(c.drives&&(gripped||!h.holds(now,x,y,z))){
            breaks(c,now);
            // (broken off again and again: something moves them that is not known here)
            c.breaks=now-c.broke<20?c.breaks+1:0;c.broke=now;c.rests=now+(c.breaks>1?12:0);
        }
        if(!c.drives){
            if(gripped||now<c.rests||now-c.heard>3||!h.begins(now,x,y,z))return;
            c.drives=true;c.serial++;
        }
        var more=h.plan(now);if(!more.isEmpty())told(c,STEPS,now,more);
    }
    /** The basic attack they have begun since the last tick, for what is foretold to be held to. */
    private static void swings(Taken c,ServerPlayerEntity v,long now){
        var a=Attacks.of(v);long start;int swing;
        if(a!=null){var t=a.told(v);start=t.start();swing=t.swing();}
        else{var s=CombatManager.peek(v);start=s==null?0:s.attackStart;swing=s==null?0:s.attack;}
        if(swing<1||start==c.swung)return;
        boolean known=c.swung!=Long.MIN_VALUE;c.swung=start;
        if(known&&start>now-20&&EpitaphKit.punch(v,swing))c.hands.did(start,BASIC,swing,false);
    }
    /** (engine.Attacks) A skill's key of {@code p}'s did something, or was let go of. */
    public static void used(ServerPlayerEntity p,int code,int flags,boolean up){
        var c=of(p);if(c==null||c.hands==null||!up&&flags!=SkillKeys.TAP&&flags!=SkillKeys.HOLD)return;
        c.hands.did(p.getWorld().getTime(),up?LET:PRESS,code,flags==SkillKeys.HOLD);
    }

    // ───────────────────────────── what it does ─────────────────────────────

    /** What {@code st} has at {@code now}. Returns false if a press was not taken though it was tried again. */
    private static boolean does(Taken c,EpitaphMind.Step st,long now){
        if(st.act()==EpitaphMind.LET){
            if(c.held>=0&&c.body instanceof ServerPlayerEntity v)lets(v,c.held,now);
            c.held=-1;c.late=null;return true;
        }
        if(st.act()!=EpitaphMind.NOTHING){c.late=st;c.lateFor=0;}
        if(c.late==null)return true;
        if(presses(c,c.late,now)){c.late=null;return true;}
        if(c.lateFor++<LATE)return true;
        if(c.late.act()==EpitaphMind.PRESS)c.mind.leave(c.late.code(),now,60);
        return false;
    }
    private static boolean presses(Taken c,EpitaphMind.Step st,long now){
        if(c.body instanceof TrainingDummyEntity d)return d.strikes(now);
        if(!(c.body instanceof ServerPlayerEntity v))return false;
        try{
            if(st.act()==EpitaphMind.BASIC){
                var a=Attacks.of(v);
                if(a!=null)return a.press(v,now,-1);
                if(CombatManager.bare(v))return CombatManager.punch(v);
                return swings(v,c.by.user);
            }
            var k=Attacks.skill(v,st.code());if(k==null)return false;
            byte[] aim=new byte[0];
            if(st.art().use==EpitaphKit.Use.MARK){var b=PacketByteBufs.create();b.writeVarInt(c.by.user.getId());aim=new byte[b.readableBytes()];b.readBytes(aim);}
            for(int flags:st.art().flags)if(!k.press(v,st.code(),flags,now,-1,aim))return false;
            if(st.art().most>0)c.held=st.code();
            return true;
        }catch(RuntimeException x){
            CelestialFall.LOGGER.warn("Epitaph: a press of {}'s failed (key {}, act {})",v.getEntityName(),st.code(),st.act(),x);return false;
        }
    }
    /** What the hand holds is swung as Minecraft has it: at King Crimson's user if they are within its reach and before it. */
    private static boolean swings(ServerPlayerEntity v,LivingEntity foe){
        v.swingHand(Hand.MAIN_HAND,true);
        Vec3d d=foe.getPos().subtract(v.getPos());double flat=d.horizontalLength();
        if(flat-foe.getWidth()/2<=3&&Math.abs(d.y)<2.5&&v.canSee(foe)&&(flat<.3||Vec3d.fromPolar(0,v.getYaw()).dotProduct(new Vec3d(d.x/flat,0,d.z/flat))>.6)){
            acting=true;try{v.attack(foe);}finally{acting=false;}
        }else v.resetLastAttackedTicks();
        return true;
    }

    /** Whether {@code v} may use {@code a} at {@code tick} as things stand: its cooldown over by then, what it takes there. */
    private static boolean may(ServerPlayerEntity v,EpitaphKit.Art a,long tick){return (a.ready==null||NoCooldownState.enabled(v)||a.ready.applyAsLong(v)<=tick)&&a.when.test(v);}
    /** Their line of basic attacks as it is, on a machine to plan by; {@code kept}: with a press they have kept for the next. */
    private static Swings.Combo line(ServerPlayerEntity v,long now,boolean kept){
        var m=EpitaphKit.basic(v).machine().apply(v);m.noCooldown=NoCooldownState.enabled(v);
        var a=Attacks.of(v);
        if(a!=null){var t=a.told(v);m.take(t.swing(),t.start(),kept&&t.queued(),t.ready());}
        else if(CombatManager.bare(v)){var s=CombatManager.peek(v);if(s!=null&&s.combo>0&&s.attackStart>now-30){m.combo=s.combo;m.start=s.attackStart;m.queued=kept&&s.queued;}}
        return m;
    }
    /** A boss played by a mind: what its character is and has. */
    private record Fighter(ServerPlayerEntity v) implements EpitaphMind.Fighter {
        @Override public EpitaphKit.Basic basic(){return EpitaphKit.basic(v);}
        @Override public Swings.Combo line(long now){return KingCrimsonEpitaph.line(v,now,false);}
        @Override public List<EpitaphKit.Art> arts(int code){return EpitaphKit.arts(v,code);}
        @Override public boolean may(EpitaphKit.Art a,long tick){return KingCrimsonEpitaph.may(v,a,tick);}
        /** (A walking pace is 2.158 times the speed a tick, a run 1.3 times that: Minecraft's own ground.) */
        @Override public double pace(){double w=v.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED);return Math.min(.6,(v.isSprinting()?w:w*1.3)*2.158);}
    }
    /** A player whose own keys are on their way to them (EpitaphForecast). */
    private record Person(ServerPlayerEntity v) implements EpitaphForecast.Who {
        /** What a run and their own guard and skills make of their speed (reckoned by itself). */
        private static final Set<UUID> OWN=Set.of(UUID.fromString("662A6B8D-DA3E-4C1C-8813-96EA6097278D"),CombatManager.SLOW,dev.sangwoo.celestialfall.combat.CutsceneGlow.SLOW_ID,
            GoldExperienceHeal.SLOW,StoneFreeBody.SLOW,KagenoManager.R_SLOW,KagenoManager.E_SLOW,StarPlatinumInhale.SLOW,StarPlatinumRush.SLOW);
        @Override public EpitaphKit.Basic basic(){return EpitaphKit.basic(v);}
        @Override public Swings.Combo line(long now){return KingCrimsonEpitaph.line(v,now,true);}
        @Override public EpitaphKit.Hand hand(int code){return EpitaphKit.hands(v,code);}
        @Override public boolean may(EpitaphKit.Art a,long tick){return KingCrimsonEpitaph.may(v,a,tick);}
        @Override public double pace(){
            var a=v.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);if(a==null)return .1;
            double base=a.getBaseValue(),share=1,times=1;
            for(var m:a.getModifiers()){
                if(OWN.contains(m.getId()))continue;
                switch(m.getOperation()){case ADDITION->base+=m.getValue();case MULTIPLY_BASE->share+=m.getValue();case MULTIPLY_TOTAL->times*=1+m.getValue();}
            }
            return Math.max(0,Math.min(1,base*share*times));
        }
        @Override public boolean runs(){return v.getHungerManager().getFoodLevel()>6||v.getAbilities().allowFlying;}
        @Override public long dashReady(){var s=CombatManager.peek(v);return s==null?0:s.dashReady;}
        @Override public int holds(){return StarPlatinumRush.rushing(v)?SkillKeys.E:StarPlatinumInhale.inhaling(v)?SkillKeys.Y:0;}
        @Override public long held(){return StarPlatinumRush.rushing(v)?StarPlatinumRush.begun(v):StarPlatinumInhale.begun(v);}
    }
    /** What a caught player's body will look at: what is under the crosshair of the camera that comes to it (BotandCamera.sight, on the server's own world). */
    private record Sight(ServerPlayerEntity v) implements EpitaphForecast.Eyes {
        @Override public float[] sight(double x,double y,double z,EpitaphWill w,boolean foe){
            var world=v.getServerWorld();Vec3d eye=new Vec3d(x,y+v.getStandingEyeHeight(),z),look=Vec3d.fromPolar(w.pitch(),w.yaw()),cam=eye;
            if(w.distance()>=.7f){
                var o=new dev.sangwoo.celestialfall.combat.OrbitCameraState();o.yaw=w.yaw();o.pitch=w.pitch();var off=o.offset(w.distance(),w.shoulder());
                Vec3d by=new Vec3d(off.x(),off.y(),off.z());double length=Math.max(1e-3,by.length());
                var wall=world.raycast(new RaycastContext(eye,eye.add(by),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,v));
                cam=eye.add(by.multiply(wall.getType()==HitResult.Type.MISS?1:Math.max(0,(wall.getPos().distanceTo(eye)-.28)/length)));
            }
            Vec3d end=cam.add(look.multiply(64));
            var block=world.raycast(new RaycastContext(cam,end,RaycastContext.ShapeType.OUTLINE,RaycastContext.FluidHandling.NONE,v));
            if(block.getType()!=HitResult.Type.MISS)end=block.getPos();
            var body=ProjectileUtil.raycast(v,cam,end,new Box(cam,end).expand(1),e->e!=v&&e.canHit()&&!e.isSpectator(),cam.squaredDistanceTo(end));
            if(body!=null)end=body.getPos();
            if(body==null||!foe){
                double[] at=dev.sangwoo.celestialfall.combat.OrbitCameraState.sight(new double[]{cam.x,cam.y,cam.z},new double[]{look.x,look.y,look.z},new double[]{eye.x,eye.y,eye.z},new double[]{end.x,end.y,end.z},dev.sangwoo.celestialfall.combat.OrbitCameraState.SIGHT_NEAR);
                end=new Vec3d(at[0],at[1],at[2]);
            }
            Vec3d d=end.subtract(eye);if(d.dotProduct(look)<=.05)return new float[]{w.yaw(),w.pitch()};
            return new float[]{(float)Math.toDegrees(Math.atan2(-d.x,d.z)),(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalLength()))};
        }
    }
    /** A training dummy played by one: its bare hands. */
    private record Dummy(TrainingDummyEntity d) implements EpitaphMind.Fighter {
        @Override public EpitaphKit.Basic basic(){return EpitaphKit.BARE;}
        @Override public Swings.Combo line(long now){return new EpitaphKit.Fists();}
        @Override public List<EpitaphKit.Art> arts(int code){return List.of();}
        @Override public boolean may(EpitaphKit.Art a,long tick){return false;}
        @Override public double pace(){return .26;}
    }

    // ───────────────────────────── their clients ─────────────────────────────

    private static void over(State s,int how,long now){
        var p=s.user;s.on=false;s.ready=NoCooldownState.enabled(p)?now:epitaphReady(now);
        faster(p,false);tell(s,ENDED,how,now);
        for(var c:new ArrayList<>(s.taken)){boolean played=c.mind!=null&&c.drives;drop(c);if(played&&c.body instanceof ServerPlayerEntity v)v.setSprinting(false);}
        s.taken.clear();s.band.clear();
    }
    /** Tells everyone near (and all it concerns) of it, all there is to know: so that one who hears of it late has the same. */
    private static void tell(State s,int type,int how,long now){
        var p=s.user;var b=PacketByteBufs.create();
        b.writeByte(type);b.writeByte(how);b.writeUuid(p.getUuid());b.writeInt(p.getId());b.writeIdentifier(s.world.getRegistryKey().getValue());
        b.writeLong(now);b.writeLong(s.start);b.writeLong(s.end);b.writeLong(s.ready);
        b.writeVarInt(s.taken.size());for(var c:s.taken){b.writeUuid(c.body.getUuid());b.writeInt(c.body.getId());}
        for(var viewer:s.world.getPlayers())
            if(viewer==p||caught(viewer)||viewer.squaredDistanceTo(p)<128*128)sends(viewer,EVENT,b);
        if(p.getServerWorld()!=s.world&&!p.isDisconnected())sends(p,EVENT,b);
        b.release();
    }
    /** What will be of {@code c} told to King Crimson's user, who sees it. */
    private static void told(Taken c,int kind,long now,List<EpitaphMind.Step> steps){
        var b=PacketByteBufs.create();
        b.writeByte(kind);b.writeUuid(c.by.user.getUuid());b.writeUuid(c.body.getUuid());b.writeInt(c.body.getId());b.writeVarInt(c.serial);b.writeLong(now);
        b.writeVarInt(steps.size());
        for(var st:steps){
            b.writeLong(st.tick());b.writeDouble(st.x());b.writeDouble(st.y());b.writeDouble(st.z());b.writeFloat(st.yaw());b.writeFloat(st.pitch());
            b.writeByte((st.ground()?GROUND:0)|(st.run()?RUNS:0)|(st.blow()?BLOW:0)|(st.guard()?GUARD:0));
            b.writeByte(st.act());
            if(st.act()==EpitaphMind.NOTHING)continue;
            b.writeByte(st.code());b.writeByte(st.swing());b.writeByte(st.art()==null?0:st.art().flags[0]);
            // (what ground it passes over and when its first blow comes: a blow whose picture their client has none of is read by these)
            var basic=st.act()==BASIC?c.basic():null;boolean strikes=st.act()==EpitaphMind.PRESS&&st.art()!=null&&st.art().use!=EpitaphKit.Use.SELF;
            var ground=basic!=null?basic.ground().apply(st.swing()):strikes?st.art().ground:null;
            b.writeFloat(ground==null?0:(float)ground.reach());b.writeByte(ground==null?0:ground.wide());
            b.writeByte(basic!=null?basic.contact().applyAsInt(st.swing()):strikes?st.art().contact():0);
        }
        sends(c.by.user,PLAN,b);
        b.release();
    }
    private static void sends(ServerPlayerEntity to,Identifier id,net.minecraft.network.PacketByteBuf b){
        if(ServerPlayNetworking.canSend(to,id))ServerPlayNetworking.send(to,id,PacketByteBufs.copy(b));
    }
    /** For the checks: this player's as {whether it is on, start, end, ready, how many it has taken}, or null (never used). */
    public static double[] describe(PlayerEntity p){
        var s=p==null?null:STATES.get(p.getUuid());
        return s==null?null:new double[]{s.on?1:0,s.start,s.end,s.ready,s.taken.size()};
    }
    /** For the checks: how a mind has {@code e} now, as {whether it plays it, its plan's number, how many ticks are made up, what it does now, x, y, z it will be at last}, or null (not taken). */
    public static double[] describeTaken(LivingEntity e){
        var c=of(e);if(c==null)return null;var l=c.plan.peekLast();
        return new double[]{c.drives?1:0,c.serial,c.plan.size(),c.step==null?-1:c.step.act(),l==null?Double.NaN:l.x(),l==null?Double.NaN:l.y(),l==null?Double.NaN:l.z()};
    }
}
