package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.Prediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.KingCrimsonClone;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * King Crimson's Y on the client (2.236.0; the server's KingCrimsonClone judges it, and KingCrimsonRules has the user's
 * words and the numbers): its key, what this client knows of it, and what its user may do in the time they erased.
 * <p>
 * It begins here at once for its user (the combat engine's prediction). Until it is over their screen alone shows it: the
 * world breaks up into space round them (CrimsonVoid; the user's answer: "원작처럼 우주"), they and their stand are
 * see-through, and their clone stands where they pressed it, its stand by it (CrimsonBodies). They walk, jump and dash as
 * ever, through everyone: nobody pushes them, no blow's throw moves them. Their bare fists, their dash and R tapped play on
 * their own screen alone (user: "공격해도 주먹이나 스킬이 적을 관통해서 데미지가 안 들어감"): nothing of them is sent, nothing
 * is found to hit, no cooldown is spent. Everything else (the guard, R held, Q, items, blocks) waits until it is over.
 * <p>
 * Everyone else hears of it only as it is over. The one who struck the clone has the painting that closes over a screen as
 * time goes close over theirs from its half (CrimsonEraseHud; "적은 분신을 때리는 순간 저 영상의 이펙트가 나오게 시전자는 안
 * 나오게"): behind it the clone is gone and its user stands where they came out. For whoever else sees it the clone
 * crumbles away in crimson squares, and its user is there.
 */
public final class CrimsonClone {
    /** Its presses on their way, held to the server's word (engine.CastPrediction). */
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("king_crimson_y",CrimsonClone::undo));
    /** The world begins to come back this long before its time is up (seconds): whole again as it is. */
    static final float LEAD=.45f;
    /** How long the last of it is seen from then on: whole at CrimsonVoid.WHOLE, the cracks in it healed and the jolt of it spent a little after. */
    static final float BACK=.8f;
    /** How long this client waits past its time for the server's word that it is over (seconds). */
    static final float LOST=1.5f;
    /** A clone that is gone: how long until the last of it has crumbled (seconds). */
    static final float GOES=.6f;
    /** For the one who struck it: how long after it the painting has covered their screen (the clone stands until then, and its user is there from then on). */
    static final float COVERED=CrimsonEraseHud.SHUT-CrimsonEraseHud.TIMES[CrimsonEraseHud.HALF];
    /** The recording of time going (CrimsonErase.TIME) heard with it, so that it bursts as the painting is torn open. */
    static final float HEARD=CrimsonEraseHud.TIMES[CrimsonEraseHud.CLOSED+1]-CrimsonEraseHud.TIMES[CrimsonEraseHud.HALF]-CrimsonErase.TIME_BURST;

    /** The time this client's player erased. */
    public static final class Erased {
        public final long start;final long serverAge,received;final int seed;
        /** Drawn here as Y was pressed: its press's tick here, the server's start once told (MIN_VALUE: not yet). */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE;
        /** Where they were as they erased it: the world breaks up out from there. */
        final Vec3d from;
        /** Their clone: where it stands and stood a tick ago, where the server last had it; the way it faces. */
        Vec3d stands,stood,told;final float yaw;
        /** Its stand, and where that was as the clone was left (it comes to its place by the clone from there). */
        final CrimsonPuppet stand;Vec3d standFrom;float standFromYaw;
        /** Its clock (seconds) as the world began to come back, and where its user was then; as it was over (NaN: not yet), and how. */
        float backAt=Float.NaN,overAt=Float.NaN;Vec3d home;int how;boolean undone;
        /** Heard here: the time going, until it comes back; and it coming back. */
        Drone time,homing;
        /** (2.237.0) How far into a tick Y was pressed here (0 to 1): its clock runs from the press itself, as its sound does. */
        final float late;
        /** (2.237.0) The way their camera looked as they pressed it: the best side of the space is turned to that. And where they were as the sound's second blow fell (null: not yet). */
        final float looked;Vec3d dropped;
        Erased(MinecraftClient mc,long start,long serverAge,float late,Vec3d from,Vec3d stands,float yaw){
            this.start=start;this.serverAge=serverAge;this.late=late;looked=mc.gameRenderer.getCamera().isReady()?mc.gameRenderer.getCamera().getYaw():yaw;received=StandRush.ticks;seed=(int)(start*31+mc.player.getUuid().getLeastSignificantBits());
            this.from=from;this.stands=stood=told=stands;this.yaw=yaw;
            stand=resting(mc);
            var body=CrimsonPresence.lastDrawn(mc.player.getUuid());if(body!=null){standFrom=body.at();standFromYaw=body.yaw();}
        }
        boolean is(long s){return start==s||serverStart==s;}
        /** Seconds since Y was pressed, this frame. */
        public float age(float delta){return Math.max(0,(ticks()-late+Math.max(0,Math.min(1,delta)))/20f);}
        /** Whole ticks since it. */
        private long ticks(){return serverAge+StandRush.ticks-received;}
        public boolean over(){return !Float.isNaN(overAt);}
        /** Seconds since the world began to come back (less than 0: it has not). */
        float back(float delta){return Float.isNaN(backAt)?-1:Math.max(0,age(delta)-backAt);}
        /** Where the clone stands this frame. */
        Vec3d clone(float delta){return stood.lerp(stands,MathHelper.clamp(delta,0,1));}
    }
    private static Erased own;

    /** A clone that is gone: where it stood, whose it was, and whether this client's player struck it. */
    static final class Gone {
        final UUID user;final int entity;final Vec3d at;final float yaw;final long since=StandRush.ticks;final boolean struck;
        /** Its stand as it was last seen, and where (null: none). */
        CrimsonPuppet stand;Vec3d standAt;float standYaw;
        StandAttack.Heavy time;boolean heard;
        Gone(UUID user,int entity,Vec3d at,float yaw,boolean struck){this.user=user;this.entity=entity;this.at=at;this.yaw=yaw;this.struck=struck;}
        float age(float delta){return (StandRush.ticks-since+Math.max(0,Math.min(1,delta)))/20f;}
        /** How much of it is left (1 all, 0 none). */
        float left(float delta){float t=age(delta);return struck?t<COVERED?1:0:1-MathHelper.clamp(t/GOES,0,1);}
    }
    static final List<Gone> GONE=new ArrayList<>();
    private static final Map<UUID,Long> READY=new HashMap<>();
    private static boolean heldY;private static Object world;
    private CrimsonClone(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(KingCrimsonClone.EVENT,(mc,handler,b,response)->{
            var w=new Word();w.type=b.readUnsignedByte();w.how=b.readUnsignedByte();
            w.user=b.readUuid();w.entity=b.readInt();Identifier dimension=b.readIdentifier();
            w.now=b.readLong();w.start=b.readLong();w.ready=b.readLong();
            w.clone=vec(b);w.cloneYaw=b.readFloat();w.at=vec(b);w.yaw=b.readFloat();w.pitch=b.readFloat();w.struck=b.readBoolean();
            if(!finite(w.clone)||!finite(w.at)||!Float.isFinite(w.cloneYaw)||!Float.isFinite(w.yaw)||!Float.isFinite(w.pitch))return;
            mc.execute(()->{
                if(mc.player==null||mc.world==null)return;
                boolean mine=mc.player.getUuid().equals(w.user);
                if(mine)READY.put(w.user,w.ready);
                // (its user hears that it is over wherever they are by now: gone to another world, it is over here too)
                if(!MapClient.enabled()||!mc.world.getRegistryKey().getValue().equals(dimension)){if(mine&&w.type==KingCrimsonClone.ENDED)clear(mc);return;}
                changed(mc);
                if(mine)mine(mc,w);else if(w.type==KingCrimsonClone.ENDED)theirs(mc,w);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear(mc);READY.clear();world=null;heldY=false;}));
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonClone::tick);
    }
    private static Vec3d vec(net.minecraft.network.PacketByteBuf b){return new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());}
    private static boolean finite(Vec3d v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    /** The server's word of one (KingCrimsonClone.tell). */
    private static final class Word {int type,how,entity;UUID user;long now,start,ready;Vec3d clone,at;float cloneYaw,yaw,pitch;boolean struck;}
    private static void clear(MinecraftClient mc){
        if(own!=null){if(own.time!=null)mc.getSoundManager().stop(own.time);if(own.homing!=null)mc.getSoundManager().stop(own.homing);boolean away=!own.over();own=null;if(away)EngineClient.back();}
        for(var g:GONE)if(g.time!=null)mc.getSoundManager().stop(g.time);
        GONE.clear();
    }
    /** Another world than what is kept here was of: all of it is let go. */
    private static void changed(MinecraftClient mc){if(world==mc.world)return;clear(mc);world=mc.world;}

    // ───────────────────────────── what this client knows ─────────────────────────────

    /** The time this client's player erased, until all of the world is back round them (null: none). */
    public static Erased own(){return own;}
    /** Whether this client's player is away in the time they erased. */
    public static boolean localAway(){return own!=null&&!own.over();}
    /** The clone this client's player struck, while the painting is over their screen (null: none). */
    static Gone hit(){for(int i=GONE.size()-1;i>=0;i--)if(GONE.get(i).struck)return GONE.get(i);return null;}
    /**
     * Whether {@code e} is not drawn by the game now: this client's player, away (they see themselves see-through,
     * CrimsonBodies, until they are solid again), and one whose clone this client's player struck, until the painting is
     * over the screen (the clone still stands there behind it).
     */
    public static boolean hides(Entity e){
        if(own==null&&GONE.isEmpty()||!(e instanceof PlayerEntity))return false;
        if(own!=null&&e==MinecraftClient.getInstance().player)return CrimsonBodies.lays(own);
        for(var g:GONE)if(g.struck&&g.entity==e.getId()&&g.left(MinecraftClient.getInstance().getTickDelta())>0)return true;
        return false;
    }
    /** The tick Y is ready again as the server last told (0: it has not been used), for the cooldown list. */
    public static long ready(UUID id){return READY.getOrDefault(id,0L);}
    /** (2.237.0) The same for the list: none while the time is erased here (it rests from when that is over, though the server's word has it ready sooner with the cooldowns off). */
    static long rests(UUID id,boolean away){return away?0:ready(id);}
    public static long rests(UUID id){return rests(id,localAway());}
    public static void forget(UUID id){READY.remove(id);}

    // ───────────────────────────── the server's word ─────────────────────────────

    /** Of this client's own player's. */
    private static void mine(MinecraftClient mc,Word w){
        long now=mc.world.getTime();var o=own;
        if(w.type==KingCrimsonClone.BEGAN){
            // (asked first whatever that start is: it may well be the very tick of the press here)
            long here=PREDICTION.began(w.start,now);
            if(here!=CastPrediction.NONE&&o!=null&&o.here&&o.pressedAt==here){
                o.serverStart=w.start;o.told=w.clone;
                // (taken back here a moment too soon: a word of the server's that came late. It is over here already: nothing is begun again)
                return;
            }
            if(here==CastPrediction.NONE)PREDICTION.took(w.start,now);
            begin(mc,new Erased(mc,w.start,w.now-w.start,0,mc.player.getPos(),w.clone,w.cloneYaw));
            return;
        }
        if(o==null||!o.is(w.start))return;
        o.told=w.clone;
        if(w.type==KingCrimsonClone.ENDED&&!o.over())over(mc,o,w.how,o.age(mc.getTickDelta()));
    }
    /** Another's clone is gone, and they are where they came out of the time they erased. */
    private static void theirs(MinecraftClient mc,Word w){
        var g=new Gone(w.user,w.entity,w.clone,w.cloneYaw,w.struck);
        var look=CrimsonPresence.shown(w.user);var body=CrimsonPresence.lastDrawn(w.user);
        if(look!=null&&body!=null){g.stand=new CrimsonPuppet(mc.world);g.stand.look.set(look);g.standAt=body.at();g.standYaw=body.yaw();}
        GONE.removeIf(x->x.entity==g.entity);GONE.add(g);
        if(mc.world.getEntityById(w.entity) instanceof PlayerEntity p&&p.getUuid().equals(w.user)){
            // there at once: neither slides there over the ticks the game takes to bring a body to its place
            CrimsonErase.put(p,w.at,w.yaw,w.pitch,true);CrimsonPresence.jumped(w.user);
        }
    }

    // ───────────────────────────── its course here ─────────────────────────────

    /** The time is erased from now on. */
    private static void begin(MinecraftClient mc,Erased o){
        if(own!=null&&own.time!=null)own.time.fade();
        own=o;EngineClient.apart();CrimsonVoid.began(mc,o);
        // what of its user's own was going on in the time that is gone stays there
        if(mc.player.isUsingItem())mc.player.clearActiveItem();
        if(mc.interactionManager!=null)mc.interactionManager.cancelBlockBreaking();
        mc.getSoundManager().play(o.time=new Drone(GOING));
    }
    /** It is over, {@code now} on its clock: the clone is gone, and they are where they are. */
    private static void over(MinecraftClient mc,Erased o,int how,float now){
        o.overAt=now;o.how=how;back(mc,o,now);
        EngineClient.back();CrimsonPunch.apartOver();CrimsonHeavy.apartOver();CrimsonCombo.apartOver();
        var p=mc.player;
        var g=new Gone(p.getUuid(),p.getId(),o.stands,o.yaw,false);
        g.stand=o.stand;g.standAt=stand(o,1);g.standYaw=o.yaw;
        GONE.add(g);
    }
    /** The world begins to come back from where they are now, {@code now} on its clock: the sound of it going dies away under the sound of it coming back, whose blow falls as all of it is whole (CrimsonVoid.WHOLE). */
    private static void back(MinecraftClient mc,Erased o,float now){
        if(!Float.isNaN(o.backAt))return;
        o.backAt=now;o.home=mc.player.getPos();CrimsonVoid.comesBack(mc,o);
        if(o.time!=null)o.time.fade();
        mc.getSoundManager().play(o.homing=new Drone(COMING));
    }
    /**
     * (2.237.0, user request, with a clip of it: "Y 시전자 효과음 이걸 싱크 맞춰서 잘 넣고") What its user hears, and nobody else: the
     * clip's own sound from where its picture cuts into space, so that its snap falls as all of the world bursts and its
     * second blow as the space surges (CrimsonVoid.SNAP, DROP); and as the world comes back the same rise once more, and a blow
     * (tools/stand/cut_crimson_sounds.py). The first dies away over a few ticks once it is told to.
     */
    static final String GOING="king_crimson_clone",COMING="king_crimson_clone_back";static final float VOLUME=.85f;
    static final class Drone extends net.minecraft.client.sound.AbstractSoundInstance implements net.minecraft.client.sound.TickableSoundInstance {
        private static final int DIES=6;private final float full;private int fading=-1;
        Drone(String name){
            super(CelestialFall.id(name),SoundCategory.PLAYERS,net.minecraft.util.math.random.Random.create());
            volume=full=(float)CelestialFall.CONFIG.effectVolume*VOLUME;pitch=1;attenuationType=AttenuationType.NONE;relative=true;x=y=z=0;
        }
        void fade(){if(fading<0)fading=0;}
        @Override public boolean isDone(){return fading>=DIES;}
        @Override public void tick(){if(fading>=0){fading++;volume=full*Math.max(0,1-fading/(float)DIES);}}
    }
    /** A Y predicted here that the server never began (CastPrediction: {@code start} its press's tick here): the world comes back. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();var o=own;
        if(mc.player==null||o==null||!o.here||o.pressedAt!=start||o.serverStart!=Long.MIN_VALUE||o.over())return;
        o.undone=true;over(mc,o,KingCrimsonClone.TAKEN,o.age(mc.getTickDelta()));
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null){heldY=false;return;}
        changed(mc);
        if(mc.isPaused())return;
        GONE.removeIf(g->g.age(0)>Math.max(GOES,CrimsonEraseHud.STRUCK)+.1f);
        for(var g:GONE)if(g.struck&&!g.heard&&g.age(0)+.026f>=HEARD){
            g.heard=true;
            g.time=new StandAttack.Heavy(CelestialFall.id(CrimsonErase.TIME),false,(float)CelestialFall.CONFIG.effectVolume*CrimsonErase.TIME_VOLUME);
            mc.getSoundManager().play(g.time);
        }
        var o=own;if(o==null)return;
        if(mc.player==null||!mc.player.isAlive()&&!o.over()){clear(mc);return;}
        o.stood=o.stands;o.stands=o.stands.squaredDistanceTo(o.told)<1e-5?o.told:o.stands.lerp(o.told,.5);
        o.stand.age++;
        float t=o.age(0),length=KingCrimsonRules.CLONE_LENGTH/20f;
        if(o.dropped==null&&t>=CrimsonVoid.DROP)o.dropped=mc.player.getPos();
        if(o.ticks()/20f>=length-LEAD)back(mc,o,t);
        // the server's word that it is over never came
        if(!o.over()&&t>length+LOST)over(mc,o,KingCrimsonClone.TIME,t);
        if(o.over()&&o.back(0)>BACK&&t>o.overAt+CrimsonBodies.SOLID)own=null;
    }

    // ───────────────────────────── the clone's stand ─────────────────────────────

    /** A King Crimson at rest, for a clone's side. */
    private static CrimsonPuppet resting(MinecraftClient mc){
        var p=new CrimsonPuppet(mc.world);p.look.only(KingCrimsonStance.IDLE);p.look.glow=1;return p;
    }
    /** Where the clone's stand floats this frame: at its place by the clone, come there from where it was. */
    static Vec3d stand(Erased o,float delta){
        var at=CrimsonPresence.slot(o.clone(delta),o.yaw);
        return o.standFrom==null?at:o.standFrom.lerp(at,CrimsonPunch.smooth(o.age(delta)/.6f));
    }
    static float standYaw(Erased o,float delta){
        return o.standFrom==null?o.yaw:o.standFromYaw+MathHelper.wrapDegrees(o.yaw-o.standFromYaw)*CrimsonPunch.smooth(o.age(delta)/.6f);
    }

    // ───────────────────────────── the key ─────────────────────────────

    private static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(KingCrimsonClone.ENGINE);}
    /** Y goes down or up (KeyboardMixin): King Crimson's user's is this. And Q while they are away does nothing (their stand stays out). Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();
        if(mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(key==GLFW.GLFW_KEY_Q)return action==GLFW.GLFW_PRESS&&mc.currentScreen==null&&localAway();
        if(key!=GLFW.GLFW_KEY_Y)return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldY)return false;heldY=false;return true;}
        if(heldY)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.kingCrimson(mc.player))return false;
        heldY=true;
        if(CrimsonPresence.out(mc.player)&&CombatClient.combatInput()&&engine())send(mc);
        return true;
    }
    private static void send(MinecraftClient mc){
        changed(mc);
        var o=own;
        if(localAway()){
            if(o.ticks()<KingCrimsonRules.CLONE_LEAST)return;
            // over here at once; the server has them where their last move told, this one with it
            look(mc);over(mc,o,KingCrimsonClone.AGAIN,o.age(mc.getTickDelta()));
            EngineClient.skill(PREDICTION,SkillKeys.Y,KingCrimsonClone.RETURN,null,CastPrediction.RELEASED);
            return;
        }
        // the clone faces as they do as they press it: the server is told that first
        look(mc);
        EngineClient.skill(PREDICTION,SkillKeys.Y,KingCrimsonClone.ERASE,null,predict(mc));
    }
    private static void look(MinecraftClient mc){
        BotandCamera.prepareInteraction();var p=mc.player;
        p.networkHandler.sendPacket(new PlayerMoveC2SPacket.Full(p.getX(),p.getY(),p.getZ(),p.getYaw(),p.getPitch(),p.isOnGround()));
    }
    /** Y pressed here: the time is erased at once if it may be (the cooldown's edge left to the server). What it did. */
    private static int predict(MinecraftClient mc){
        var p=mc.player;long now=mc.world.getTime();
        // (a punch under way does not keep it waiting: the server breaks it off, and here it goes on in the time erased)
        boolean free=EngineClient.free()&&!StandRush.localRushing()&&!CrimsonPunch.localPunching()&&!CrimsonErase.localErasing()&&!CrimsonErase.localHeld()
            &&!p.isSleeping()&&!p.hasVehicle()&&!StandTimeStop.stopped(p);
        int did=PREDICTION.press(now,free,GoldCasts.ready(ready(p.getUuid())));
        if(did==Prediction.STARTED){
            var o=new Erased(mc,now,0,mc.getTickDelta(),p.getPos(),p.getPos(),MathHelper.wrapDegrees(p.getYaw()));
            o.here=true;o.pressedAt=now;begin(mc,o);
        }
        return did;
    }

    // ───────────────────────────── what they do in it ─────────────────────────────

    /**
     * The attack key in the time they erased (MinecraftClientMixin, KeyboardMixin's own for R): (2.244.0) their stand's blow
     * (CrimsonCombo), their bare fists', or the swing of what they hold, on their own screen alone.
     */
    public static void attack(){
        var mc=MinecraftClient.getInstance();var p=mc.player;if(p==null||!CombatClient.combatInput())return;
        BotandCamera.prepareInteraction();
        if(CrimsonCombo.punch())return;
        if(CombatManager.bare(p)){CombatClient.punch();return;}
        if(p.handSwinging)return;
        ((LivingEntity)p).swingHand(Hand.MAIN_HAND,false);
        mc.world.playSound(p.getX(),p.getY()+1.2,p.getZ(),SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE,SoundCategory.PLAYERS,.5f,1,false);
    }

    /** For the checks: this client's player's ("on, seconds in, the clone's place, how it was over"), how many clones are going, and the prediction's counters. */
    public static String describe(float delta){
        var o=own;
        return (o==null?"none":String.format(java.util.Locale.ROOT,"%s %.2f s in, clone at %.2f %.2f %.2f%s%s",o.over()?"over":"on",o.age(delta),o.stands.x,o.stands.y,o.stands.z,
            Float.isNaN(o.backAt)?"":String.format(java.util.Locale.ROOT,", back from %.2f",o.backAt),o.over()?String.format(java.util.Locale.ROOT,", over at %.2f (%d%s)",o.overAt,o.how,o.undone?", undone":""):""))
            +"; going "+GONE.size()+(hit()==null?"":" (struck here)")+"; "+GoldCasts.counters(PREDICTION);
    }
}
