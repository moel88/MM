package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeNet;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import static dev.sangwoo.celestialfall.combat.MotionPose.*;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;

/**
 * Stone Free's H on the client, the net drawn tight (2.208.0; the server's StoneFreeNet judges it, and StoneFreeRules has
 * the user's words and what was asked and how it was answered: "합 30·반경 6·45초", "끌려오되 피해는 막힘", "바닥의
 * 거미줄", "소리 없이 먼저"). The key begins it here at once (the combat engine's prediction, as its T), everyone's are
 * drawn from the server's word, and all of it is a function of the cast's own clock (no step of it is counted in frames
 * or ticks):
 * <ul>
 * <li>its user is held where they stand, the web's middle, until the squeeze ({@link #localHolding});</li>
 * <li>the stand comes to its user's right side, rises a little and flings both arms out wide and down ({@code net_cast}):
 * a thread flies from its hands to each of the web's twelve spokes, and they land on its rim, six blocks out; five rings
 * are laid round them, the innermost first, a web at knee height over the ground round its user (StoneNetRender);</li>
 * <li>whoever stands in it while it is laid has its threads clinging to their legs (the server slows them);</li>
 * <li>as it is drawn tight the stand hauls both fists back ({@code net_haul}) and the whole web is drawn in to the
 * bundle's middle before its user; whom it caught are wound round, from their knees to their chest, and dragged in by
 * two threads to the stand's hands (a player by their own client, {@link #drive}); bound there a second, straining;</li>
 * <li>the squeeze: the stand gives the net a last hard haul, the coils bite in, and are let go: they spring off and
 * the threads whip home.</li>
 * <li>holding no one (drawn tight on no one, or the last it held let go of first): its threads come home empty and
 * the stand goes back to its guard; it is over then, its user let go of at once (the server's NET_EMPTY).</li>
 * </ul>
 * It has no sound yet (the answer "소리 없이 먼저": one is put in when the user sends a recording of it). The web, the
 * coils and the threads are drawn by StoneNetRender, the light by StoneNetFx.
 */
public final class StoneNet {
    private StoneNet(){}

    // ───────────────────────────── the cast's clock (seconds) ─────────────────────────────

    /** The web is laid (the server's NET_SPREAD): from here everyone in it is slowed. */
    static final float SPREAD=StoneFreeRules.NET_SPREAD/20f;
    /** It is drawn tight (NET_TIGHT): the stand hauls it in. */
    static final float TIGHT=StoneFreeRules.NET_TIGHT/20f;
    /** Whom it caught are dragged in this long (NET_PULL). */
    static final float PULL=StoneFreeRules.NET_PULL/20f;
    /** They are in, and bound (NET_BOUND). */
    static final float BOUND=StoneFreeRules.NET_BOUND/20f;
    /** It is squeezed on them (NET_SQUEEZE). */
    static final float SQUEEZE=StoneFreeRules.NET_SQUEEZE/20f;
    /** It is let go of this long after the squeeze (NET_LOOSE). */
    static final float LOOSE=StoneFreeRules.NET_LOOSE/20f;
    /** A cast that runs its whole length (NET_LENGTH). */
    static final float LENGTH=StoneFreeRules.NET_LENGTH/20f;
    /** Its user is held where they stand until then (NET_HOLD: the squeeze). */
    static final float HOLD=StoneFreeRules.NET_HOLD/20f;
    /** Holding no one, it is over this long after (NET_EMPTY). */
    static final float EMPTY=StoneFreeRules.NET_EMPTY/20f;
    /** Its threads leave its hands, and the last of its spokes lands on the web's rim. */
    static final float THROW=.09f,LANDED=.3f;
    /** The first ring (round its user's legs) begins to be laid, the last begins this much later, and each takes this long to go round. */
    static final float RINGS_FROM=.15f,RINGS_FOR=.18f,RING=.13f;
    /** A spoke that has landed settles onto the web in this long. */
    static final float SETTLE=.15f;
    /** Stopped short: everything springs off it and is gone in this long. */
    static final float GONE=.35f;
    /** With the squeeze not told, it is taken as over this long after its time. */
    static final float WAIT=1;
    /** The coils take this long to run round whom it caught. */
    static final float WRAP=.28f;
    /** The stances come over the pose it had in this long; after the cast it lingers and goes back (as its other skills). */
    static final float TAKE=.1f,LINGER=.1f,RETURN=.4f;
    /** Where it stands through the cast: this far from its user, this many degrees to the right of the way they face (the bundle before them stays clear), this much higher than beside them. */
    static final float OUT=1.15f,SIDE=78,RAISE=.25f;
    /** How hard the camera is tugged as the net is drawn tight, and shaken by the squeeze (degrees), and how long each rings. */
    static final float TUG=.9f,TUG_TAU=.12f,SHAKE=1.6f,SHAKE_TAU=.16f;

    // ───────────────────────────── the web ─────────────────────────────

    /** Its spokes, its rings, how many points a spoke is laid with, how many pieces a ring is laid with between two spokes. */
    static final int SPOKES=12,RINGS=5,STEPS=10,SUB=4;
    /** The ring round its user's legs the spokes run out from (blocks from them). */
    static final float HUB=.55f;
    /** How high over the ground the web hangs (knee height), and where it comes down to the ground by its rim (blocks from its user, over this long). */
    static final float KNEE=.42f,EDGE=4.3f,EDGE_FOR=1.7f,PEGGED=.05f;
    /** How far a ring sags in to its middle between two spokes (of its radius), as a spider's does. */
    static final float SAG=.07f;
    /** How far from its user ring {@code k} runs (blocks; the last just inside the rim). */
    static float ring(int k){return 1.25f+k*1.15f;}
    /** How high over the ground the web hangs {@code r} blocks from its user. */
    static float lift(float r){float k=smooth((r-EDGE)/EDGE_FOR);return KNEE+(PEGGED-KNEE)*k;}
    /** Which way spoke {@code i} runs (radians, as the game's yaw: 0 to +z). */
    static double spoke(Cast c,int i){return Math.toRadians(c.yaw)+(i+.5)*Math.PI*2/SPOKES+(StoneSever.hash(c.seed,i)-.5)*.18;}
    /** The flat point {@code r} blocks from the web's middle along the way {@code a} (radians, as the game's yaw). */
    static Vec3d flat(Cast c,double a,double r){return new Vec3d(c.center.x-Math.sin(a)*r,c.center.y,c.center.z+Math.cos(a)*r);}
    /** Where the bundle's middle is: NET_FRONT before its user. */
    static Vec3d bundle(Cast c){
        double r=Math.toRadians(c.yaw);
        return new Vec3d(c.center.x-Math.sin(r)*StoneFreeRules.NET_FRONT,c.center.y,c.center.z+Math.cos(r)*StoneFreeRules.NET_FRONT);
    }

    // ───────────────────────────── a cast ─────────────────────────────

    /** One cast of the net, as this client has it. */
    static final class Cast {
        final long start,serverAge,received;final float yaw;final Vec3d center;final int seed;
        /** When it was drawn tight on whom it caught (as told), squeezed, stopped short (seconds on its clock; NaN: not yet). */
        float tightAt=Float.NaN,squeezedAt=Float.NaN,stoppedAt=Float.NaN;
        /** Why it was stopped (StoneFreeNet.HIT or AWAY; -1: it was not). */
        int why=-1;
        long ready;
        /** Begun here ahead of the server's word (the engine's prediction): the tick of its key here, the server's start once told, and the cooldown as it was. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** Whom it caught, as told. */
        final List<Victim> caught=new ArrayList<>();
        /** Who stands in the web as this client sees them (their ids here), found each tick while it is laid. */
        int[] inside=NOBODY;
        /** This frame, in the world: the stand's two hands (null: not found) and the frame they were found in. */
        Vec3d handL,handR;long frame=-1;
        /**
         * The ground under the web, found the first time it is drawn: under each spoke's points, each ring's (the first
         * row the ring round its user's legs) and the bundle's middle (null, NaN: not yet).
         */
        float[][] spokeGround;float[][][] ringGround;float bundleGround=Float.NaN;
        Cast(long start,long serverAge,long received,float yaw,Vec3d center,int seed){
            this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.center=center;this.seed=seed;
        }
        boolean is(long s){return start==s||serverStart==s;}
        /** Seconds since it began, at this frame. */
        float age(float delta){return (serverAge+StandRush.ticks-received+MathHelper.clamp(delta,0,1))/20f;}
        boolean tightened(){return !Float.isNaN(tightAt);}
        boolean squeezed(){return !Float.isNaN(squeezedAt);}
        boolean stopped(){return !Float.isNaN(stoppedAt);}
        /** Whether it was stopped before it was drawn tight (nothing is hauled in). */
        boolean early(){return stopped()&&stoppedAt<TIGHT;}
        /**
         * When it came to hold no one (seconds on its clock): as it was drawn tight on no one, or as the last it caught was
         * let go of before the squeeze (NaN: it holds someone, or is not drawn tight, or was squeezed or stopped).
         */
        float emptyAt(){
            if(!tightened()||squeezed()||stopped())return Float.NaN;
            if(caught.isEmpty())return tightAt;
            float last=Float.NEGATIVE_INFINITY;
            for(var v:caught){if(!v.freed())return Float.NaN;last=Math.max(last,v.freedAt);}
            return last;
        }
        boolean empty(){return !Float.isNaN(emptyAt());}
        /** When it is over: let go of after the squeeze, gone after a stop, a while after it came to hold no one; none told, held until a while after its time. */
        float end(){
            if(stopped())return stoppedAt+GONE;
            if(squeezed())return squeezedAt+LOOSE;
            float e=emptyAt();
            return Float.isNaN(e)?LENGTH+WAIT:e+EMPTY;
        }
        Victim victim(int id){for(var v:caught)if(v.id==id)return v;return null;}
    }
    static final int[] NOBODY=new int[0];

    /** One the net caught, as told: where they stood and where it drags them, whether a guard was up, what the squeeze did. */
    static final class Victim {
        final int id;final boolean guarded;final Vec3d from,home;final int seed;
        /** When it was drawn tight on them, and let go of (seconds on the cast's clock; NaN: not). */
        final float caughtAt;float freedAt=Float.NaN;
        /** What the squeeze did (StoneFreeNet.STRUCK, GUARDED, RESISTED; -1: not yet). */
        int did=-1;
        Victim(int id,boolean guarded,Vec3d from,Vec3d home,float caughtAt,int seed){this.id=id;this.guarded=guarded;this.from=from;this.home=home;this.caughtAt=caughtAt;this.seed=seed;}
        boolean freed(){return !Float.isNaN(freedAt);}
    }

    private static final Map<UUID,Cast> CASTS=new HashMap<>();
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("stone_free_net",StoneNet::undo));
    private static Object world;
    private static boolean heldH;
    private static long frames;

    /** The local player dragged in by a net (their own client drags them: the server sees them where they are). */
    private static final class Drag {
        final Cast cast;final int target;final Vec3d from,home;int steps;boolean let;
        Drag(Cast cast,int target,Vec3d from,Vec3d home){this.cast=cast;this.target=target;this.from=from;this.home=home;}
    }
    private static Drag drag;

    // ───────────────────────────── the server's word ─────────────────────────────

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StoneFreeNet.EVENT,(mc,handler,b,response)->{
            int type=b.readByte();UUID id=b.readUuid();Identifier dimension=b.readIdentifier();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat();
            double cx=b.readDouble(),cy=b.readDouble(),cz=b.readDouble();
            long end=b.readLong(),ready=b.readLong();int why=b.readByte();
            int n=b.readVarInt();
            if(n<0||n>4096)return;
            int[] ids=new int[n],did=new int[n];boolean[] guarded=new boolean[n];Vec3d[] from=new Vec3d[n],home=new Vec3d[n];
            for(int i=0;i<n;i++){
                ids[i]=b.readInt();did[i]=-1;
                if(type==StoneFreeNet.CAUGHT){
                    guarded[i]=b.readBoolean();
                    from[i]=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
                    home[i]=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
                }else if(type==StoneFreeNet.SQUEEZED)did[i]=b.readByte();
            }
            if(!Float.isFinite(yaw)||!Double.isFinite(cx)||!Double.isFinite(cy)||!Double.isFinite(cz))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                event(mc,type,id,start,serverNow,yaw,new Vec3d(cx,cy,cz),ready,why,ids,guarded,from,home,did);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear();world=null;}));
        ClientTickEvents.END_CLIENT_TICK.register(StoneNet::tick);
    }
    private static void clear(){CASTS.clear();PREDICTION.clear();drag=null;heldH=false;StoneNetFx.clear();}
    private static void changed(MinecraftClient mc){
        if(world==mc.world)return;
        clear();world=mc.world;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null)return;
        changed(mc);
        if(heldH&&(mc.player==null||mc.currentScreen!=null))heldH=false;
        if(mc.isPaused())return;
        for(var entry:CASTS.entrySet()){
            var c=entry.getValue();float t=c.age(0);
            // who stands in it while it is laid (until a moment after it is drawn tight: their threads let go of them then)
            if(t>=THROW&&t<TIGHT+.25f&&!c.stopped())c.inside=inside(mc,entry.getKey(),c);
            else if(c.inside.length>0)c.inside=NOBODY;
        }
    }
    /** Everyone this client sees in the web (StoneFreeRules.netArea from its middle; not its user, nor anyone unseen). */
    private static int[] inside(MinecraftClient mc,UUID user,Cast c){
        var at=c.center;double r=StoneFreeRules.NET_RADIUS+1;
        var list=mc.world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(r,StoneFreeRules.NET_HIGH+2,r),e->
            e.isAlive()&&!e.isSpectator()&&!e.isInvisible()&&!e.getUuid().equals(user)
            &&StoneFreeRules.netArea(e.getX()-at.x,e.getY()-at.y,e.getZ()-at.z,e.getWidth()*.5));
        int[] ids=new int[Math.min(list.size(),24)];
        for(int i=0;i<ids.length;i++)ids[i]=list.get(i).getId();
        return ids;
    }

    private static void event(MinecraftClient mc,int type,UUID id,long start,long serverNow,float yaw,Vec3d center,long ready,int why,
                              int[] ids,boolean[] guarded,Vec3d[] from,Vec3d[] home,int[] did){
        var c=CASTS.get(id);
        if(type==StoneFreeNet.CAST){
            if(own(mc,id)){
                long here=PREDICTION.began(start,mc.world.getTime());
                if(here==CastPrediction.NONE)PREDICTION.took(start,mc.world.getTime());
                else if(c!=null&&c.here&&c.pressedAt==here){
                    // the one drawn here since the key: it is the server's now (its clock stays this client's own)
                    c.serverStart=start;c.ready=ready;
                    return;
                }
            }
            c=new Cast(start,serverNow-start,StandRush.ticks,yaw,center,(int)(start*31+id.getLeastSignificantBits()));
            c.ready=ready;
            CASTS.put(id,c);
            return;
        }
        if(c==null||!c.is(start))return;
        c.ready=ready;
        float at=GoldCasts.when(c.here,serverNow,start,c.age(0));
        switch(type){
            case StoneFreeNet.CAUGHT->{
                if(c.tightened()||c.stopped())return;
                c.tightAt=at;
                for(int i=0;i<ids.length;i++){
                    if(from[i]==null||home[i]==null)continue;
                    c.caught.add(new Victim(ids[i],guarded[i],from[i],home[i],at,c.seed*31+ids[i]*7919));
                    // the local player caught: their own client drags them in, from where they are as they hear of it
                    if(mc.player!=null&&mc.player.getId()==ids[i])drag=new Drag(c,ids[i],mc.player.getPos(),home[i]);
                }
            }
            case StoneFreeNet.FREED->{
                for(int i:ids){
                    var v=c.victim(i);if(v!=null&&!v.freed())v.freedAt=at;
                    if(drag!=null&&drag.cast==c&&drag.target==i)drag.let=true;
                }
            }
            case StoneFreeNet.SQUEEZED->{
                if(!c.squeezed()&&!c.stopped()){
                    c.squeezedAt=at;
                    for(int i=0;i<ids.length;i++){var v=c.victim(ids[i]);if(v!=null)v.did=did[i];}
                }
                if(drag!=null&&drag.cast==c)drag.let=true;
            }
            case StoneFreeNet.STOPPED->{
                if(!c.stopped()&&!c.squeezed()){c.stoppedAt=at;c.why=why;}
                if(drag!=null&&drag.cast==c)drag.let=true;
            }
            default->{}
        }
    }

    // ───────────────────────────── the key ─────────────────────────────

    /** H: the net. Whether the key was this skill's (Stone Free's user's on the map). */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();
        if(key!=GLFW.GLFW_KEY_H||mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldH)return false;heldH=false;return true;}
        if(heldH)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.stoneFree(mc.player))return false;
        heldH=true;
        if(StonePresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            changed(mc);
            BotandCamera.prepareInteraction();
            // the web's way is the way the player faces now: the turn goes to the server before the press
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            EngineClient.skill(PREDICTION,SkillKeys.H,SkillKeys.TAP,null,predict(mc));
        }
        return true;
    }
    /**
     * H pressed here: the net is thrown at once if it may be as far as this client knows (the stand out, its user on the
     * ground and free as the engine has it, none of the stand's other skills on and none of this; it ready again: the
     * cooldown's edge left to the server). What it did.
     */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();var old=CASTS.get(id);
        boolean free=StandManager.stoneFree(pl)&&StonePresence.out(pl)&&pl.isOnGround()&&!pl.hasVehicle()&&EngineClient.free()&&!EngineClient.attacking()
            &&!StandRush.localRushing()&&!StonePunch.localPunching()&&!StoneBody.localSewing()&&!StoneSever.localSevering()&&!localNetting();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            float yaw=MathHelper.wrapDegrees(pl.getYaw());
            var c=new Cast(now,0,StandRush.ticks,yaw,pl.getPos(),(int)(now*31+id.getLeastSignificantBits()));
            c.here=true;c.pressedAt=now;c.prior=old==null?0:old.ready;c.ready=c.prior;
            CASTS.put(id,c);
        }
        return did;
    }
    /** A cast predicted here that the server never began (CastPrediction: {@code start} its key's tick here): its threads spring off, its cooldown as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var c=CASTS.get(mc.player.getUuid());
        if(c==null||!c.here||c.pressedAt!=start||c.serverStart!=Long.MIN_VALUE)return;
        if(!c.stopped())c.stoppedAt=Math.max(0,c.age(0));
        c.ready=c.prior;
    }
    static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(StoneFreeNet.ENGINE);}
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&engine();}

    /** Whether this client's player has a net out (as far as this client knows). */
    public static boolean localNetting(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var c=CASTS.get(mc.player.getUuid());
        return c!=null&&c.age(0)<c.end();
    }
    /**
     * Whether H holds the local player where they stand now as far as this client knows (from the press until the
     * squeeze, or until it holds no one: StoneFreeNet.holding): their keys do nothing.
     */
    public static boolean localHolding(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var c=CASTS.get(mc.player.getUuid());
        return c!=null&&!c.stopped()&&!c.squeezed()&&!c.empty()&&c.age(0)<HOLD;
    }
    /** Whether a net drags or holds the local player now: their keys do nothing but their evasive (CombatClient.actionLocked, BotandCamera.input). */
    public static boolean localHeld(){return drag!=null&&!drag.let;}
    /**
     * Call at the start of every client tick, before the player moves: the local player, caught in a net, is given the
     * velocity that takes them to where its way in has them at the end of this tick (StoneFreeRules.netPullAt, from where
     * they were as they heard of it to the place it lays them), and once there is kept there. Let go of as they die or
     * ride, as their evasive takes them out, as the server lets go of them, squeezes or is stopped, or a while past when
     * it should have squeezed.
     */
    public static void drive(MinecraftClient mc){
        var p=mc.player;if(p==null||mc.world==null||mc.isPaused()||drag==null||drag.let)return;
        var c=drag.cast;
        if(!p.isAlive()||p.hasVehicle()||p.getId()!=drag.target||EngineClient.evadingHere()||c.stopped()||c.squeezed()
            ||drag.steps>=StoneFreeRules.NET_PULL+StoneFreeRules.NET_BIND+20){
            drag.let=true;p.setVelocity(0,Math.min(0,p.getVelocity().y),0);return;
        }
        double u=Math.min(1,(drag.steps+1)/(double)StoneFreeRules.NET_PULL);
        double[] at=StoneFreeRules.netPullAt(drag.from.x,drag.from.y,drag.from.z,drag.home.x,drag.home.y,drag.home.z,u);
        p.setVelocity(at[0]-p.getX(),at[1]-p.getY(),at[2]-p.getZ());p.setSprinting(false);p.fallDistance=0;
        drag.steps++;
    }

    static Cast of(UUID id){return CASTS.get(id);}
    static Collection<Cast> all(){return CASTS.values();}
    static Set<Map.Entry<UUID,Cast>> casts(){return CASTS.entrySet();}
    /** When {@code id}'s H is ready again (the server's tick; 0 unknown). */
    public static long ready(UUID id){var c=CASTS.get(id);return c==null?0:c.ready;}
    /** {@code id} no longer has this stand: nothing of its cast is kept. */
    public static void forget(UUID id){var c=CASTS.get(id);if(c!=null)c.ready=0;}
    static long frames(){return frames;}
    /** A frame begins (StonePresence.render). */
    static void frame(){frames++;}
    /** For the checks: this client's own drag into a net ("none", or how many ticks it has run and whether it is on or let go of). */
    public static String dragDescribe(){var d=drag;return d==null?"none":d.steps+(d.let?"/let":"/on");}
    /** For the checks: what this client has of {@code id}'s cast. */
    public static String describe(UUID id){
        var c=CASTS.get(id);if(c==null)return "none";
        int freed=0,struck=0,guarded=0;
        for(var v:c.caught){if(v.freed())freed++;if(v.did==StoneFreeNet.STRUCK)struck++;if(v.did==StoneFreeNet.GUARDED)guarded++;}
        return "t="+c.age(0)+" tight="+c.tightAt+" squeezed="+c.squeezedAt+" stopped="+c.stoppedAt+" why="+c.why+" caught="+c.caught.size()+" freed="+freed+" struck="+struck+" guarded="+guarded
            +" inside="+c.inside.length+" here="+c.here+" ready="+c.ready+" hands="+(c.handL!=null&&c.handR!=null&&frames-c.frame<=2)+" drag="+(drag==null?"none":drag.steps+(drag.let?"/let":"/on"));
    }

    // ───────────────────────────── the web, as a function of the cast's clock ─────────────────────────────

    static float smooth(float v){v=MathHelper.clamp(v,0,1);return v*v*(3-2*v);}
    /** How far spoke {@code i}'s thread has flown from the hand to the rim (0 in the hand, 1 landed): quick off the fingers, slower as it lands. */
    static float flown(Cast c,int i,float t){
        float from=THROW+.035f*StoneSever.hash(c.seed,i+40),to=LANDED-.04f+.04f*StoneSever.hash(c.seed,i+60);
        float x=MathHelper.clamp((t-from)/(to-from),0,1);
        return 1-(1-x)*(1-x);
    }
    /** When spoke {@code i} lands on the rim (seconds). */
    static float landed(Cast c,int i){return LANDED-.04f+.04f*StoneSever.hash(c.seed,i+60);}
    /** How far spoke {@code i} has settled from its flight onto the web (0 still flying, 1 lying). */
    static float settled(Cast c,int i,float t){return smooth((t-landed(c,i))/SETTLE);}
    /** How far round ring {@code k} has been laid (0 to 1; the ring round its user's legs is {@code k} = -1). */
    static float laid(int k,float t){
        float from=RINGS_FROM+RINGS_FOR*(k+1)/RINGS;
        return smooth((t-from)/RING);
    }
    /** How far the web has been drawn in to the bundle (0 lying, 1 drawn in): faster and faster, as the net's own way in (StoneFreeRules.netPulled). */
    static float drawn(Cast c,float t){
        if(c.early())return 0;
        return (float)StoneFreeRules.netPulled((t-TIGHT)/PULL);
    }
    /** How much of the web shows (0 to 1): laid, and gone as it is drawn in, or as it springs off when stopped. */
    static float web(Cast c,float t){
        // (over the last of the way in: the drag is fastest there, and a narrower window would take it off in a few frames)
        float in=1-smooth((drawn(c,t)-.45f)/.55f);
        float gone=c.stopped()?1-smooth((t-c.stoppedAt)/GONE):1;
        return in*gone;
    }
    /** How much it trembles where it lies (blocks, up and down): as a laid web strains under whoever stands in it. */
    static float tremble(Cast c,float t,double a,float r){
        return .016f*(float)Math.sin(2*Math.PI*(r*.8f-t*2.3f)+a*3+c.seed)*smooth((t-SPREAD)/.2f);
    }

    // ───────────────────────────── whom it caught ─────────────────────────────

    /** How far the coils have run round them (0 to 1). */
    static float wound(Victim v,float t){return smooth((t-v.caughtAt)/WRAP);}
    /** When it lets go of them (seconds): after the squeeze, as told it let go of them, or as it was stopped (NaN: not yet). */
    static float letGo(Cast c,Victim v){
        float at=Float.NaN;
        if(c.squeezed())at=c.squeezedAt+.08f;
        if(v.freed())at=Float.isNaN(at)?v.freedAt:Math.min(at,v.freedAt);
        if(c.stopped())at=Float.isNaN(at)?c.stoppedAt:Math.min(at,c.stoppedAt);
        return at;
    }
    /** How far the coils have drawn tight (0 to 1): as they wind, and all the way in a snap as it is squeezed. */
    static float tight(Cast c,Victim v,float t){
        float wind=.5f*smooth((t-v.caughtAt-WRAP*.5f)/.3f);
        float squeeze=c.squeezed()?.5f*StandPunch.burst((t-c.squeezedAt+.02f)/.08f):0;
        return wind+squeeze;
    }
    /** How far the coils have sprung off them (0 on them, 1 gone). */
    static float loose(Cast c,Victim v,float t){
        float at=letGo(c,v);
        return Float.isNaN(at)?0:MathHelper.clamp((t-at)/(c.squeezed()&&!v.freed()?LOOSE*.8f:GONE),0,1);
    }
    /** Whether anything of them shows in the net {@code t} seconds in. */
    static boolean shows(Cast c,Victim v,float t){return t>=v.caughtAt&&loose(c,v,t)<1;}
    /** How strongly they are held ({@code t} seconds in; 0 to 1): from the catch, until it lets go of them. */
    static float bound(Cast c,Victim v,float t){
        float at=letGo(c,v);if(Float.isNaN(at))at=c.end();
        return smooth((t-v.caughtAt)/.12f)*(1-smooth((t-at)/.22f));
    }
    /** How far along their way in they are (0 where they stood, 1 in their place): the server's curve. */
    static float dragged(Victim v,float t){return (float)StoneFreeRules.netPulled((t-v.caughtAt)/PULL);}

    // ───────────────────────────── the stand through the cast ─────────────────────────────

    /** Whether the cast shows {@code t} seconds in. */
    static boolean shows(Cast c,float t){return t>=0&&t<=c.end()+LINGER+RETURN;}
    /** How far round to where it throws from the stand is (0 beside its user, 1 there). */
    static float engage(Cast c,float t){return StandPunch.burst(t/StandRush.RISE)*(1-smooth((t-c.end()-LINGER)/RETURN));}
    /** How far it has hauled the net in (0 its arms flung out, 1 its fists back at its ribs): as it is drawn tight; easing a little while it holds them; the last hard haul of the squeeze. */
    static float hauled(Cast c,float t){
        if(c.early())return 0;
        float tt=c.stopped()?Math.min(t,c.stoppedAt):t;
        // (holding no one: hauled in, and nothing more after that)
        if(c.empty())tt=Math.min(tt,Math.max(c.emptyAt(),TIGHT+.2f));
        float haul=StandPunch.burst((tt-(TIGHT-.03f))/.16f);
        float ease=.3f*smooth((tt-BOUND)/.35f)*(1-StandPunch.burst((tt-(SQUEEZE-.05f))/.1f));
        return haul*(1-ease);
    }
    /**
     * The cast's stances {@code t} seconds in (each stance's weight added to {@code w}; they sum to 1): both arms flung
     * out as it throws the web and held out over it, hauled back as it is drawn tight, eased a little forward as it holds
     * them, hauled hard as it is squeezed, and back to its guard.
     */
    static void stances(Cast c,float t,float[] w){
        float cast=StandPunch.burst((t-.035f)/.16f);
        // back to its guard: as it is stopped; holding no one, once its threads are home (drawn tight on no one: once the
        // empty web is in) or a moment after the last it held is let go of; else after the squeeze
        float empty=c.emptyAt();
        float home=c.stopped()?smooth((t-c.stoppedAt)/.25f)
            :!Float.isNaN(empty)?smooth((t-(empty+(c.caught.isEmpty()?PULL:.1f)))/.3f)
            :smooth((t-(SQUEEZE+.25f))/.3f);
        float thrown=cast*(1-home),pull=hauled(c,t);
        w[NET_CAST]+=thrown*(1-pull);
        w[NET_HAUL]+=thrown*pull;
        w[GUARD]+=1-thrown;
    }
    /**
     * Cast {@code c} this frame on a look that already holds the stand's pose beside its user: the cast's stances take
     * over from it (and give way to it again as it goes back), and {@code shape} says where it stands: at its user's right
     * side, a little up, facing the way they face. Returns whether the cast shows.
     */
    static boolean pose(Cast c,float delta,StoneFreeLook look,GoldRush.Shape shape,float[] scratch){
        float t=c.age(delta);if(!shows(c,t))return false;
        java.util.Arrays.fill(scratch,0);
        stances(c,t,scratch);
        float in=smooth(t/TAKE)*(1-smooth((t-c.end()-LINGER)/RETURN));
        for(int i=0;i<look.weights.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        look.armL=look.armL*(1-in)+in;look.armR=look.armR*(1-in)+in;
        shape.engage=engage(c,t);shape.yaw=c.yaw;shape.raise=RAISE;shape.inward=0;
        shape.ahead=OUT;shape.side=SIDE;
        return true;
    }
    /** How much brighter its aura burns through the cast (0 to 1): as it throws the web, as it hauls it in, and as it squeezes. */
    static float glow(Cast c,float t){
        float thrown=smooth((t-.05f)/.08f)*(1-smooth((t-.45f)/.3f));
        float haul=c.early()?0:DiamondRushHits.bump(t,TIGHT,.22f);
        float squeeze=c.squeezed()?DiamondRushHits.bump(t,c.squeezedAt,.24f):0;
        return Math.max(.6f*thrown,Math.max(.55f*haul,squeeze));
    }
    /**
     * Where its two hands are this frame, from where its body now stands ({@code at} its feet, facing {@code yaw},
     * {@code look.scale} big): its stances' own, each as far as it is in (StonePresence, once the body is put). The
     * threads are drawn from them (StoneNetRender).
     */
    static void hands(Cast c,StoneFreeLook look,Vec3d at,float yaw){
        float[][][] fists=StoneRush.fists();
        double a=Math.toRadians(yaw),fx=-Math.sin(a),fz=Math.cos(a);
        for(int side=0;side<2;side++){
            float f=0,r=0,u=0,sum=0;
            for(int i=0;i<look.weights.length&&i<fists.length;i++){
                float w=look.weights[i];if(w<=0||fists[i]==null||fists[i][side]==null)continue;
                f+=fists[i][side][0]*w;r+=fists[i][side][1]*w;u+=fists[i][side][2]*w;sum+=w;
            }
            if(sum<1e-4f)return;
            f/=sum;r/=sum;u/=sum;
            var hand=at.add((fx*f-fz*r)*look.scale,u*look.scale,(fz*f+fx*r)*look.scale);
            if(side==0)c.handL=hand;else c.handR=hand;
        }
        c.frame=frames;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /**
     * How hard the net shakes this client's camera now (degrees, 0 if none; KagenoCamera): its user's a tug as it is
     * drawn tight and a jolt as it is squeezed; whom it caught, a tug as they are caught and the squeeze hard.
     */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null||CASTS.isEmpty())return 0;
        float most=0;int me=mc.player.getId();UUID id=mc.player.getUuid();
        for(var entry:CASTS.entrySet()){
            var c=entry.getValue();float t=c.age(delta);
            if(t<0||t>c.end()+1)continue;
            if(entry.getKey().equals(id)){
                if(!c.early())most=Math.max(most,.45f*TUG*DiamondRushHits.bump(t,TIGHT,TUG_TAU));
                if(c.squeezed())most=Math.max(most,.6f*SHAKE*DiamondRushHits.bump(t,c.squeezedAt,SHAKE_TAU));
                continue;
            }
            var v=c.victim(me);if(v==null)continue;
            most=Math.max(most,TUG*DiamondRushHits.bump(t,v.caughtAt,TUG_TAU));
            if(c.squeezed()&&!v.freed())most=Math.max(most,SHAKE*DiamondRushHits.bump(t,c.squeezedAt,SHAKE_TAU));
        }
        return most;
    }

    // ───────────────────────────── the bodies it holds ─────────────────────────────

    /** The cast that holds {@code id} now (the newest), or null. */
    static Cast holding(int id,float delta){
        Cast newest=null;
        for(var c:CASTS.values()){
            var v=c.victim(id);if(v==null)continue;
            if(c.age(delta)>c.end()+1)continue;
            if(newest==null||c.age(0)<newest.age(0))newest=c;
        }
        return newest;
    }
    /**
     * The limbs of one the net caught ({@code e}, on the pose they had): dragged in with their legs swinging behind them,
     * then wound from their knees to their chest (their arms pinned to their sides, their legs lashed together),
     * straining against it; and the jolt through them as it is squeezed.
     */
    public static MotionPose limbs(LivingEntity e,MotionPose pose,float delta){
        if(CASTS.isEmpty()||e==null)return pose;
        var c=holding(e.getId(),delta);if(c==null)return pose;
        var v=c.victim(e.getId());
        float t=c.age(delta),bound=bound(c,v,t),jolt=c.squeezed()&&!v.freed()?DiamondRushHits.bump(t,c.squeezedAt,.2f):0;
        if(bound<.001f&&jolt<.001f)return pose;
        float time=(e.age+delta)/20f;
        MotionPose p=bound>0?MotionPose.blend(pose,wrapped(time,tight(c,v,t)),bound):pose.copy();
        // dragged: their legs swing behind them and they lean back against it
        float way=bound*(float)Math.sin(Math.PI*MathHelper.clamp((t-v.caughtAt)/PULL,0,1));
        if(way>0){p.joint[BODY][0]-=8*way;p.knee[0]+=22*way;p.knee[1]+=26*way;p.joint[RIGHT_LEG][0]+=14*way;p.joint[LEFT_LEG][0]+=10*way;}
        if(jolt>0){
            // (a guard took it: they only brace)
            float k=v.guarded?.45f:1;
            p.joint[BODY][0]+=10*jolt*k;p.joint[HEAD][0]+=14*jolt*k;
            p.joint[RIGHT_ARM][2]+=6*jolt*k;p.joint[LEFT_ARM][2]-=6*jolt*k;p.knee[0]+=12*jolt*k;p.knee[1]+=12*jolt*k;
        }
        return p;
    }
    /** Wound from their knees to their chest, straining: their arms pinned as the severing thread pins them, their legs lashed as it lashes them; {@code tight} how far it has drawn tight. */
    static MotionPose wrapped(float time,float tight){
        MotionPose arms=StoneSever.tied(StoneFreeRules.ARM,time,tight),legs=StoneSever.tied(StoneFreeRules.LEG,time,tight);
        arms.joint[RIGHT_LEG]=legs.joint[RIGHT_LEG].clone();arms.joint[LEFT_LEG]=legs.joint[LEFT_LEG].clone();
        arms.knee[0]=legs.knee[0];arms.knee[1]=legs.knee[1];
        return arms;
    }
}
