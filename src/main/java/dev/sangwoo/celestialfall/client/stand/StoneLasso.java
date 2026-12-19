package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StoneFreeLasso;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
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
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import static dev.sangwoo.celestialfall.combat.MotionPose.*;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;

/**
 * Stone Free's H on the client, the lasso (2.209.0; the server's StoneFreeLasso judges it, and StoneFreeRules has the
 * user's words and what was asked and how it was answered). The key throws it here at once (the combat engine's
 * prediction, as its T; a tap, "그냥 H 톡 누르면 바로 실이 나가게"), everyone's are drawn from the server's word, and all
 * of it is a function of the cast's own clock (no step of it is counted in frames or ticks):
 * <ul>
 * <li>its user is held where they stand from the press until the slam (until the loop gets there, if it catches no one:
 * {@link #localHolding});</li>
 * <li>the stand steps to its user's front right and whips its right arm out ({@code lasso_throw}): the loop flies from its
 * hand to the first one in its way (or as far as it reaches), open, spinning;</li>
 * <li>caught: the loop closes round them, and the stand comes round to the swing's middle at its user's right, its right
 * arm straight up over its head ({@code lasso_swing}), turning with them: they are yanked up into a level swing round
 * it, swung round twice, faster and faster (StoneFreeRules.lassoAt; a player by their own client, {@link #drive};
 * anyone else put on it here every frame, {@link #place}), over its head and down onto the ground before its user as
 * the stand brings its arm down ({@code lasso_slam});</li>
 * <li>the slam: the loop springs off them and comes home;</li>
 * <li>bounced off a guard, or catching no one: the loop is reeled home empty, and the stand goes back to its guard.</li>
 * </ul>
 * It has no sound yet (one is put in when the user sends a recording of it). The thread and the loop are drawn by
 * StoneLassoRender, the light by StoneLassoFx.
 */
public final class StoneLasso {
    private StoneLasso(){}

    // ───────────────────────────── the cast's clock (seconds) ─────────────────────────────

    /** The loop gets to where it catches (the server's LASSO_CONTACT). */
    static final float CONTACT=StoneFreeRules.LASSO_CONTACT/20f;
    /** Whom it caught are yanked into the swing this long (LASSO_YANK), and swung this long, to the slam (LASSO_SWING). */
    static final float YANK=StoneFreeRules.LASSO_YANK/20f,SWING=StoneFreeRules.LASSO_SWING/20f;
    /** After the slam (or letting go of whom it swung) its loop comes home in this long (LASSO_LOOSE); empty, this long after it got there (LASSO_MISSED). */
    static final float LOOSE=StoneFreeRules.LASSO_LOOSE/20f,MISSED=StoneFreeRules.LASSO_MISSED/20f;
    /** (2.210.0) The stand winds up its throw in this long (its right arm drawn back past its head), whips it out in this long, and the loop leaves its hand then. */
    static final float WIND=.11f,WHIP=.07f,THROW=.14f;
    /** With its catch (or the slam) not told, it is taken as over this long after its time. */
    static final float WAIT=1;
    /** Stopped short: what is out of it springs home in this long. */
    static final float GONE=.3f;
    /** The loop closes round whom it catches in this long. */
    static final float WRAP=.12f;
    /** The stances come over the pose it had in this long; after the cast it lingers and goes back (as its other skills). */
    static final float TAKE=.08f,LINGER=.12f,RETURN=.4f;
    /** Where it throws from: this far from its user, this many degrees to the right of the way they face, this much higher than beside them; and how much higher it rises over the swing's middle. */
    static final float OUT=1.0f,SIDE=38,RAISE=.15f,HIGH=.35f;
    /** How hard the camera is tugged as it catches, bumped as the swung body strikes one, and shaken by the slam (degrees), and how long each rings. */
    static final float TUG=.8f,TUG_TAU=.1f,BUMP=.55f,BUMP_TAU=.1f,SHAKE=3.4f,SHAKE_TAU=.24f;
    /** The loop's radius as it flies (blocks), and how high over the feet of the first one in its way it flies to. */
    static final float RING=.5f,CHEST=1.15f;

    // ───────────────────────────── a cast ─────────────────────────────

    /** One cast of the lasso, as this client has it. */
    static final class Cast {
        final long start,serverAge,received;final float yaw;final Vec3d center;final int seed;
        /** How far off the first one in its way stood as it was thrown (NaN: no one). */
        float aim=Float.NaN;
        /** When it caught, bounced off a guard, caught no one, let go of whom it swung, slammed them down, was stopped short (seconds on its clock; NaN: not). */
        float caughtAt=Float.NaN,bouncedAt=Float.NaN,missedAt=Float.NaN,freedAt=Float.NaN,slammedAt=Float.NaN,stoppedAt=Float.NaN;
        /** Why it was stopped or let go (StoneFreeLasso.HIT and the rest; -1 none); whom it caught or bounced off (-1 none); what the slam did to them. */
        int why=-1,target=-1,did=-1;
        /** Where whom it caught stood as it caught them (the server's: their swing starts there). */
        Vec3d from;
        /** Whom the swung body struck, and whom the slam struck round them. */
        final List<Hit> swept=new ArrayList<>(),slam=new ArrayList<>();
        long ready;
        /** Begun here ahead of the server's word (the engine's prediction): the tick of its key here, the server's start once told, and the rest as it was. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** This frame, in the world: the stand's right hand (null: not found) and the frame it was found in. */
        Vec3d hand;long frame=-1;
        /** (2.210.0) This frame, in the world: the thread from the hand to whom it holds as it was laid (StoneLassoRender; its light is StoneLassoFx's), how many of its points, and the frame. */
        final Vec3d[] line=new Vec3d[StoneLassoRender.ALONG+1];int lineN;long lineFrame=-1;float lineAlpha=1;
        /** This frame, in the world: where its loop is as it flies (StoneLassoRender). */
        Vec3d loopAt;
        Cast(long start,long serverAge,long received,float yaw,Vec3d center,int seed){
            this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.center=center;this.seed=seed;
        }
        boolean is(long s){return start==s||serverStart==s;}
        /** Seconds since it began, at this frame. */
        float age(float delta){return (serverAge+StandRush.ticks-received+MathHelper.clamp(delta,0,1))/20f;}
        boolean caught(){return !Float.isNaN(caughtAt);}
        boolean bounced(){return !Float.isNaN(bouncedAt);}
        boolean missed(){return !Float.isNaN(missedAt);}
        boolean freed(){return !Float.isNaN(freedAt);}
        boolean slammed(){return !Float.isNaN(slammedAt);}
        boolean stopped(){return !Float.isNaN(stoppedAt);}
        /** When its loop turned home empty (bounced off a guard, or catching no one; NaN: it did not). */
        float turned(){return bounced()?bouncedAt:missed()?missedAt:Float.NaN;}
        /** Ticks into the swing at {@code t}. */
        float u(float t){return (t-caughtAt)*20;}
        /** When the swing brings them down (seconds; NaN: it caught no one). */
        float impact(){return caught()?caughtAt+SWING:Float.NaN;}
        /**
         * When whom it caught are let go of: as they are slammed down, let go of before it, or as it is stopped; never
         * after the slam (the swing is over there, whatever word comes late; NaN: not yet, or never caught).
         */
        float letGo(){
            if(!caught())return Float.NaN;
            float at=slammed()?Math.min(slammedAt,impact()):Float.NaN;
            if(freed())at=Float.isNaN(at)?freedAt:Math.min(at,freedAt);
            if(stopped())at=Float.isNaN(at)?stoppedAt:Math.min(at,stoppedAt);
            return Float.isNaN(at)?at:Math.min(at,impact());
        }
        /** Whether whom it caught are brought down onto the ground, as far as this client knows: caught, and not let go of before the slam. */
        boolean down(){
            if(!caught())return false;
            float at=letGo();
            return Float.isNaN(at)||at>=impact()-.01f;
        }
        /** When it is over: home after the slam or after letting go; home empty; gone after a stop; none told, a while after its time. */
        float end(){
            if(stopped())return stoppedAt+GONE;
            if(slammed())return Math.max(slammedAt,impact())+LOOSE;
            if(freed())return freedAt+LOOSE;
            if(bounced())return bouncedAt+MISSED;
            if(missed())return missedAt+MISSED;
            if(caught())return impact()+LOOSE+WAIT;
            return CONTACT+MISSED+WAIT;
        }
        Hit hit(int id){for(var h:swept)if(h.id()==id)return h;return null;}
    }
    /** One blow of it: on whom, when (seconds on the cast's clock), what it did (StoneFreeLasso.STRUCK and the rest). */
    record Hit(int id,float at,int did){}

    private static final Map<UUID,Cast> CASTS=new HashMap<>();
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("stone_free_lasso",StoneLasso::undo));
    private static Object world;
    private static boolean heldH;
    private static long frames;

    /** The local player swung by a lasso (their own client swings them: the server sees them where they are). */
    private static final class Drag {
        final Cast cast;final int target;final Vec3d from;int steps;boolean let;
        Drag(Cast cast,int target,Vec3d from){this.cast=cast;this.target=target;this.from=from;}
    }
    private static Drag drag;

    // ───────────────────────────── the server's word ─────────────────────────────

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StoneFreeLasso.EVENT,(mc,handler,b,response)->{
            int type=b.readByte();UUID id=b.readUuid();Identifier dimension=b.readIdentifier();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat();
            double cx=b.readDouble(),cy=b.readDouble(),cz=b.readDouble();
            long end=b.readLong(),ready=b.readLong();int why=b.readByte();float aim=b.readFloat();
            int target=b.readInt();double fx=b.readDouble(),fy=b.readDouble(),fz=b.readDouble();int targetDid=b.readByte();
            int n=b.readVarInt();
            if(n<0||n>4096)return;
            int[] ids=new int[n],did=new int[n];
            for(int i=0;i<n;i++){ids[i]=b.readInt();did[i]=b.readByte();}
            if(!Float.isFinite(yaw)||!Double.isFinite(cx)||!Double.isFinite(cy)||!Double.isFinite(cz)||!Double.isFinite(fx)||!Double.isFinite(fy)||!Double.isFinite(fz))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                event(mc,type,id,start,serverNow,yaw,new Vec3d(cx,cy,cz),ready,why,aim,target,new Vec3d(fx,fy,fz),targetDid,ids,did);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear();world=null;}));
        ClientTickEvents.END_CLIENT_TICK.register(StoneLasso::tick);
        WorldRenderEvents.START.register(StoneLasso::place);
    }
    private static void clear(){CASTS.clear();PREDICTION.clear();drag=null;heldH=false;StoneLassoFx.clear();}
    private static void changed(MinecraftClient mc){
        if(world==mc.world)return;
        clear();world=mc.world;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null)return;
        changed(mc);
        if(heldH&&(mc.player==null||mc.currentScreen!=null))heldH=false;
    }

    private static void event(MinecraftClient mc,int type,UUID id,long start,long serverNow,float yaw,Vec3d center,long ready,int why,float aim,
                              int target,Vec3d from,int targetDid,int[] ids,int[] did){
        var c=CASTS.get(id);
        if(type==StoneFreeLasso.CAST){
            if(own(mc,id)){
                long here=PREDICTION.began(start,mc.world.getTime());
                if(here==CastPrediction.NONE)PREDICTION.took(start,mc.world.getTime());
                else if(c!=null&&c.here&&c.pressedAt==here){
                    // the one drawn here since the key: it is the server's now (its clock and its aim stay this client's own)
                    c.serverStart=start;c.ready=ready;
                    return;
                }
            }
            c=new Cast(start,serverNow-start,StandRush.ticks,yaw,center,(int)(start*31+id.getLeastSignificantBits()));
            c.aim=aim;c.ready=ready;
            CASTS.put(id,c);
            return;
        }
        if(c==null||!c.is(start))return;
        c.ready=ready;
        float at=GoldCasts.when(c.here,serverNow,start,c.age(0));
        switch(type){
            case StoneFreeLasso.CAUGHT->{
                if(c.caught()||c.stopped()||!Float.isNaN(c.turned()))return;
                c.caughtAt=at;c.target=target;c.from=from;
                // the local player caught: their own client swings them, from where they are as they hear of it
                if(mc.player!=null&&mc.player.getId()==target)drag=new Drag(c,target,mc.player.getPos());
            }
            case StoneFreeLasso.BOUNCED->{if(!c.caught()&&!c.stopped()&&Float.isNaN(c.turned())){c.bouncedAt=at;c.target=target;}}
            case StoneFreeLasso.MISSED->{if(!c.caught()&&!c.stopped()&&Float.isNaN(c.turned()))c.missedAt=at;}
            case StoneFreeLasso.SWEPT->{for(int i=0;i<ids.length;i++)c.swept.add(new Hit(ids[i],at,did[i]));}
            case StoneFreeLasso.FREED->{
                if(!c.freed()&&!c.slammed()){c.freedAt=at;c.why=why;}
                if(drag!=null&&drag.cast==c)drag.let=true;
            }
            case StoneFreeLasso.SLAMMED->{
                if(!c.slammed()&&!c.stopped()){
                    c.slammedAt=at;c.did=targetDid;
                    for(int i=0;i<ids.length;i++)c.slam.add(new Hit(ids[i],at,did[i]));
                }
                // (the local player swung: their own client brings them down on its own clock, and lets go of them there)
            }
            case StoneFreeLasso.STOPPED->{
                if(!c.stopped()&&!c.slammed()){c.stoppedAt=at;c.why=why;}
                if(drag!=null&&drag.cast==c)drag.let=true;
            }
            default->{}
        }
    }

    // ───────────────────────────── the key ─────────────────────────────

    /** H: the lasso. Whether the key was this skill's (Stone Free's user's on the map). */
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
            // the loop's way is the way the player faces now: the turn goes to the server before the press
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            EngineClient.skill(PREDICTION,SkillKeys.H,SkillKeys.TAP,null,predict(mc));
        }
        return true;
    }
    /**
     * H pressed here: the lasso is thrown at once if it may be as far as this client knows (the stand out, its user on
     * the ground and free as the engine has it, none of the stand's other skills on and none of this; it ready again: the
     * rest's edge left to the server), flying to the first one in its way as this client sees them. What it did.
     */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();var old=CASTS.get(id);
        boolean free=StandManager.stoneFree(pl)&&StonePresence.out(pl)&&pl.isOnGround()&&!pl.hasVehicle()&&EngineClient.free()&&!EngineClient.attacking()
            &&!StandRush.localRushing()&&!StonePunch.localPunching()&&!StoneBody.localSewing()&&!StoneSever.localSevering()&&!localLassoing();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            float yaw=MathHelper.wrapDegrees(pl.getYaw());
            var c=new Cast(now,0,StandRush.ticks,yaw,pl.getPos(),(int)(now*31+id.getLeastSignificantBits()));
            c.here=true;c.pressedAt=now;c.prior=old==null?0:old.ready;c.ready=c.prior;
            c.aim=aim(mc,c);
            CASTS.put(id,c);
        }
        return did;
    }
    /** How far off the first one in its way stands as this client sees them (StoneFreeRules.lassoLane; NaN: no one). */
    private static float aim(MinecraftClient mc,Cast c){
        double a=Math.toRadians(c.yaw),fx=-Math.sin(a),fz=Math.cos(a);
        float best=Float.NaN;
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new Box(c.center,c.center).expand(StoneFreeRules.LASSO_REACH+2),e->e!=mc.player&&e.isAlive()&&!e.isSpectator()&&!e.isInvisible())){
            double dx=e.getX()-c.center.x,dz=e.getZ()-c.center.z,ahead=dx*fx+dz*fz,side=-dx*fz+dz*fx,half=e.getWidth()*.5;
            if(!StoneFreeRules.lassoLane(ahead,side,e.getY()-c.center.y,half))continue;
            float d=(float)Math.max(0,ahead-half);
            if(Float.isNaN(best)||d<best)best=d;
        }
        return best;
    }
    /** A cast predicted here that the server never began (CastPrediction: {@code start} its key's tick here): its loop springs home, its rest as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var c=CASTS.get(mc.player.getUuid());
        if(c==null||!c.here||c.pressedAt!=start||c.serverStart!=Long.MIN_VALUE)return;
        if(!c.stopped())c.stoppedAt=Math.max(0,c.age(0));
        c.ready=c.prior;
    }
    static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(StoneFreeLasso.ENGINE);}
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&engine();}

    /** Whether this client's player has the lasso out (as far as this client knows). */
    public static boolean localLassoing(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var c=CASTS.get(mc.player.getUuid());
        return c!=null&&c.age(0)<c.end();
    }
    /** Whether H holds the local player where they stand now as far as this client knows (from the press until the slam, or until the loop got there empty: StoneFreeLasso.holding): their keys do nothing. */
    public static boolean localHolding(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var c=CASTS.get(mc.player.getUuid());
        return c!=null&&c.age(0)<holdEnd(c);
    }
    /** When its user is let go of (seconds on its clock). */
    static float holdEnd(Cast c){
        float end=c.caught()?(Float.isNaN(c.letGo())?c.impact():c.letGo()):!Float.isNaN(c.turned())?c.turned():CONTACT+WAIT;
        return c.stopped()?Math.min(end,c.stoppedAt):end;
    }
    /** Whether a lasso swings the local player now: their keys do nothing but their evasive (CombatClient.actionLocked, BotandCamera.input). */
    public static boolean localHeld(){return drag!=null&&!drag.let;}
    /**
     * Call at the start of every client tick, before the player moves: the local player, caught in a lasso, is given the
     * velocity that takes them to where the swing has them at the end of this tick (StoneFreeRules.lassoAt, from where
     * they were as they heard of it), down to the ground before its user; let go of there, as they die or ride, as their
     * evasive takes them out, or as the server lets go of them or is stopped.
     */
    public static void drive(MinecraftClient mc){
        var p=mc.player;if(p==null||mc.world==null||mc.isPaused()||drag==null||drag.let)return;
        var c=drag.cast;
        if(!p.isAlive()||p.hasVehicle()||p.getId()!=drag.target||EngineClient.evadingHere()||c.stopped()||c.freed()||drag.steps>=StoneFreeRules.LASSO_SWING){
            drag.let=true;p.setVelocity(0,Math.min(0,p.getVelocity().y),0);return;
        }
        double[] at=StoneFreeRules.lassoAt(c.center.x,c.center.y,c.center.z,c.yaw,drag.from.x,drag.from.y,drag.from.z,drag.steps+1);
        p.setVelocity(at[0]-p.getX(),at[1]-p.getY(),at[2]-p.getZ());p.setSprinting(false);p.fallDistance=0;
        drag.steps++;
    }

    static Cast of(UUID id){return CASTS.get(id);}
    static Collection<Cast> all(){return CASTS.values();}
    static Set<Map.Entry<UUID,Cast>> casts(){return CASTS.entrySet();}
    /** When {@code id}'s H is ready again (the server's tick; 0 unknown). */
    public static long ready(UUID id){var c=CASTS.get(id);return c==null?0:c.ready;}
    /** How long {@code id}'s H rests from its end (ticks; the cooldown list's bar): the short rest if it caught no one. */
    public static int rest(UUID id){
        var c=CASTS.get(id);
        return c!=null&&!Float.isNaN(c.turned())?StoneFreeRules.LASSO_MISS_COOLDOWN:StoneFreeRules.LASSO_COOLDOWN;
    }
    /** {@code id} no longer has this stand: nothing of its cast is kept. */
    public static void forget(UUID id){var c=CASTS.get(id);if(c!=null)c.ready=0;}
    static long frames(){return frames;}
    /** A frame begins (StonePresence.render). */
    static void frame(){frames++;}
    /** For the checks: this client's own swing in a lasso ("none", or how many ticks it has run and whether it is on or let go of). */
    public static String dragDescribe(){var d=drag;return d==null?"none":d.steps+(d.let?"/let":"/on");}
    /** For the checks: what this client has of {@code id}'s cast. */
    public static String describe(UUID id){
        var c=CASTS.get(id);if(c==null)return "none";
        int struck=0,guarded=0;
        for(var h:c.swept){if(h.did()==StoneFreeLasso.STRUCK)struck++;else if(h.did()!=StoneFreeLasso.RESISTED)guarded++;}
        int slamStruck=0,slamGuarded=0;
        for(var h:c.slam){if(h.did()==StoneFreeLasso.STRUCK)slamStruck++;else if(h.did()!=StoneFreeLasso.RESISTED)slamGuarded++;}
        return "t="+c.age(0)+" aim="+c.aim+" caught="+c.caughtAt+" bounced="+c.bouncedAt+" missed="+c.missedAt+" freed="+c.freedAt+" slammed="+c.slammedAt+" stopped="+c.stoppedAt
            +" why="+c.why+" target="+c.target+" did="+c.did+" swept="+struck+"/"+guarded+" slam="+slamStruck+"/"+slamGuarded+" here="+c.here+" ready="+c.ready
            +" hand="+(c.hand!=null&&frames-c.frame<=2)+" drag="+dragDescribe();
    }

    // ───────────────────────────── the swing, as a function of the cast's clock ─────────────────────────────

    static float smooth(float v){v=MathHelper.clamp(v,0,1);return v*v*(3-2*v);}
    static Vec3d forward(float yaw){double a=Math.toRadians(yaw);return new Vec3d(-Math.sin(a),0,Math.cos(a));}
    /** The swing's middle, on the ground at its user's right (as they faced). */
    static Vec3d hub(Cast c){Vec3d f=forward(c.yaw);return c.center.add(-f.z*StoneFreeRules.LASSO_HUB,0,f.x*StoneFreeRules.LASSO_HUB);}
    /** Where whom it caught first were round the swing's middle (radians from the way its user faced, toward their right). */
    static double first(Cast c){
        Vec3d f=forward(c.yaw),d=c.from.subtract(c.center);
        return StoneFreeRules.lassoFirst(d.x*f.x+d.z*f.z,d.x*-f.z+d.z*f.x);
    }
    /** The swing's angle {@code t} seconds in (radians round from the way its user faced, toward their right). */
    static double angle(Cast c,float t){return StoneFreeRules.lassoAngle(first(c),MathHelper.clamp(c.u(t),0,StoneFreeRules.LASSO_SWING));}
    /** Where whom it caught are {@code t} seconds in (their feet): the server's swing, from where they stood. */
    static Vec3d swung(Cast c,float t){
        double[] a=StoneFreeRules.lassoAt(c.center.x,c.center.y,c.center.z,c.yaw,c.from.x,c.from.y,c.from.z,MathHelper.clamp(c.u(t),0,StoneFreeRules.LASSO_SWING));
        return new Vec3d(a[0],a[1],a[2]);
    }
    /** Where they land: the swing's end, on the ground before its user. */
    static Vec3d landing(Cast c){
        double[] a=StoneFreeRules.lassoAt(c.center.x,c.center.y,c.center.z,c.yaw,c.center.x,c.center.y,c.center.z,StoneFreeRules.LASSO_SWING);
        return new Vec3d(a[0],a[1],a[2]);
    }
    /** Whether whom it caught are put on the swing {@code t} seconds in: caught, not let go of before the slam (and a moment past it, until the server has them there). */
    static boolean swinging(Cast c,float t){
        if(!c.caught()||c.from==null||t<c.caughtAt)return false;
        float until=c.impact()+.1f;
        if(c.freed())until=Math.min(until,c.freedAt);
        if(c.stopped())until=Math.min(until,c.stoppedAt);
        return t<until;
    }
    /** How fast the swing goes {@code t} seconds in (0 to 1: of its fastest, at the slam). */
    static float speed(Cast c,float t){
        float x=MathHelper.clamp(c.u(t)/StoneFreeRules.LASSO_SWING,0,1);
        return (float)Math.pow(x,StoneFreeRules.LASSO_SPEEDUP-1);
    }
    /** Where the loop flies to: the first one in its way (chest high), or as far as it reaches. */
    static Vec3d aimPoint(Cast c){
        double d=Float.isNaN(c.aim)?StoneFreeRules.LASSO_REACH:Math.min(StoneFreeRules.LASSO_REACH,c.aim+.35);
        return c.center.add(forward(c.yaw).multiply(Math.max(.8,d))).add(0,CHEST,0);
    }
    /** How far the loop has flown out ({@code t} seconds in; 0 in the hand, 1 there): quick off the hand, slowing as it gets there. */
    static float flown(float t){float x=MathHelper.clamp((t-THROW)/(CONTACT-THROW),0,1);return 1-(1-x)*(1-x);}

    // ───────────────────────────── the stand through the cast ─────────────────────────────

    /** Whether the cast shows {@code t} seconds in. */
    static boolean shows(Cast c,float t){return t>=0&&t<=c.end()+LINGER+RETURN;}
    /** How far round to where it throws and swings from the stand is (0 beside its user, 1 there). */
    static float engage(Cast c,float t){return StandPunch.burst(t/StandRush.RISE)*(1-smooth((t-c.end()-LINGER)/RETURN));}
    /** How far it has come home to its guard (0 at it, 1 home). */
    static float home(Cast c,float t){
        if(c.caught())return c.down()?smooth((t-c.impact()-.22f)/.38f):smooth((t-c.letGo()-.1f)/.3f);
        // (whichever word came first brings it home: one that comes after it never takes it back)
        float h=0,turned=c.turned();
        if(!Float.isNaN(turned))h=smooth((t-turned-.3f)/.3f);
        if(c.stopped())h=Math.max(h,smooth((t-c.stoppedAt)/.25f));
        return h;
    }
    /** How far it has come round to the swing's middle (0 where it threw from, 1 there). */
    static float round(Cast c,float t){return c.caught()?smooth((t-c.caughtAt)/.18f):0;}
    /** The swing's angles (radians, as {@link #angle}): the back of its last lap, where they come over its middle (straight up), where they land. */
    static final double BACK=2*Math.PI*StoneFreeRules.LASSO_LAPS-Math.PI,OVER=BACK+Math.PI/2,LAND=StoneFreeRules.LASSO_LAST;
    /** The swing's angle as the stance has it {@code t} seconds in: where they were let go of, once they are. */
    static double held(Cast c,float t){
        float let=c.letGo();
        return angle(c,Float.isNaN(let)?t:Math.min(t,let));
    }
    /** How far it heaves them up over its head (0 swinging level, 1 its arms straight up): as the swing tips up round the back of its last lap. */
    static float heaving(Cast c,float t){
        if(!c.caught())return 0;
        double a=held(c,t);
        return smooth((float)((a-(BACK-StoneFreeRules.LASSO_TIP))/(StoneFreeRules.LASSO_TIP+.5)));
    }
    /** How far into the slam (0 not yet, 1 its arms brought down): from over its head to the ground before it. */
    static float slamming(Cast c,float t){
        if(!c.caught())return 0;
        double a=held(c,t),from=OVER-.15,to=LAND-.05;
        return smooth((float)((a-from)/(to-from)));
    }
    /** How hard it hauls (0 as it has just caught, 1 sat back with all its weight): the faster they go. */
    static float hauling(Cast c,float t){
        if(!c.caught())return 0;
        float let=c.letGo();
        return smooth((speed(c,Float.isNaN(let)?t:Math.min(t,let))-.45f)/.45f);
    }
    /**
     * The cast's stances {@code t} seconds in (each stance's weight added to {@code w}; they sum to 1): (2.210.0) its
     * right arm drawn back past its head and whipped out ahead as it throws; once it has caught, a hammer thrower's
     * haul with both arms (sat deeper and lower the faster they go), heaved up over its head as the swing tips up and
     * slammed down before it; back to its guard.
     */
    static void stances(Cast c,float t,float[] w){
        float k=1-home(c,t);
        float wound=smooth(t/WIND),whip=StandPunch.burst((t-WIND)/WHIP);
        float in=round(c,t),up=heaving(c,t),down=slamming(c,t),hard=hauling(c,t);
        float over=up*(1-down),haul=1-over-down;
        float windW=(1-in)*wound*(1-whip),throwW=(1-in)*whip;
        float swingW=in*haul*(1-hard),spinW=in*haul*hard,heaveW=in*over,slamW=in*down;
        w[LASSO_WIND]+=k*windW;
        w[LASSO_THROW]+=k*throwW;
        w[LASSO_SWING]+=k*swingW;
        w[LASSO_SPIN]+=k*spinW;
        w[LASSO_HEAVE]+=k*heaveW;
        w[LASSO_SLAM]+=k*slamW;
        w[GUARD]+=1-k*(windW+throwW+swingW+spinW+heaveW+slamW);
    }
    /**
     * Where the stand faces {@code t} seconds in (degrees): the way its user faced as it throws, then round with whom it
     * swings; (2.210.0) as it brings them down over its head, round to where they land (straight ahead of it).
     */
    static float facing(Cast c,float t){
        float in=round(c,t);if(in<=0)return c.yaw;
        double a=spun(c,t);
        // (2.210.0) brought round to where they land, straight ahead of it, as it slams them: slowing to a stop there
        double ahead=2*Math.PI*StoneFreeRules.LASSO_LAPS,w=LAND-ahead,x=a-(ahead-w);
        if(x>0)a=ahead-w+(x<2*w?x-x*x/(4*w):w);
        float swing=(float)(c.yaw+Math.toDegrees(a));
        return c.yaw+MathHelper.wrapDegrees(swing-c.yaw)*in;
    }
    /** How long the stand's turn carries on once it lets go of whom it swung before the slam (seconds: its time constant). */
    static final float CARRY=.06f;
    /**
     * How far round the stand has turned {@code t} seconds in (radians, as {@link #angle}): with whom it swings, stopping
     * dead as it slams them down; let go of before that, its turn carries on a moment and dies away (never a jump).
     */
    static double spun(Cast c,float t){
        float let=c.letGo();
        if(Float.isNaN(let)||t<=let||let>=c.impact())return angle(c,t);
        double a=angle(c,let),w=(a-angle(c,let-.02f))/.02f;
        return a+w*CARRY*(1-Math.exp(-(t-let)/CARRY));
    }
    /**
     * Cast {@code c} this frame on a look that already holds the stand's pose beside its user: the cast's stances take
     * over from it (and give way to it again as it goes back), and {@code shape} says where it stands: at its user's
     * front right as it throws, at the swing's middle (their right) as it swings, turning with whom it swings. Returns
     * whether the cast shows.
     */
    static boolean pose(Cast c,float delta,StoneFreeLook look,GoldRush.Shape shape,float[] scratch){
        float t=c.age(delta);if(!shows(c,t))return false;
        java.util.Arrays.fill(scratch,0);
        stances(c,t,scratch);
        float in=smooth(t/TAKE)*(1-smooth((t-c.end()-LINGER)/RETURN));
        for(int i=0;i<look.weights.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        look.armL=look.armL*(1-in)+in;look.armR=look.armR*(1-in)+in;
        // where it stands: from its throw to the swing's middle, as it comes round
        float r=round(c,t);
        double a=Math.toRadians(c.yaw+SIDE),tx=c.center.x-Math.sin(a)*OUT,tz=c.center.z+Math.cos(a)*OUT;
        Vec3d hub=hub(c);
        double px=tx+(hub.x-tx)*r,pz=tz+(hub.z-tz)*r;
        float yaw=facing(c,t);
        double y=Math.toRadians(yaw),fx=-Math.sin(y),fz=Math.cos(y),dx=px-c.center.x,dz=pz-c.center.z;
        shape.engage=engage(c,t);shape.yaw=yaw;shape.raise=RAISE+(HIGH-RAISE)*r;shape.inward=0;
        shape.ahead=(float)Math.hypot(dx,dz);
        shape.side=(float)Math.toDegrees(Math.atan2(dx*-fz+dz*fx,dx*fx+dz*fz));
        return true;
    }
    /** How much brighter its aura burns through the cast (0 to 1): as it throws, as it catches, faster and faster through the swing, and at the slam. */
    static float glow(Cast c,float t){
        float thrown=smooth((t-.03f)/.08f)*(1-smooth((t-.4f)/.3f));
        if(!c.caught())return .6f*thrown;
        float swing=round(c,t)*(1-home(c,t))*(.25f+.4f*speed(c,t));
        float slam=c.down()?DiamondRushHits.bump(t,c.impact(),.24f):0;
        return Math.max(.6f*thrown,Math.max(swing,slam));
    }
    /**
     * Where its right hand is this frame, from where its body now stands ({@code at} its feet, facing {@code yaw},
     * {@code look.scale} big): its stances' own, each as far as it is in (StonePresence, once the body is put). The thread
     * is drawn from it (StoneLassoRender).
     */
    static void hands(Cast c,StoneFreeLook look,Vec3d at,float yaw){
        float[][][] fists=StoneRush.fists();
        double a=Math.toRadians(yaw),fx=-Math.sin(a),fz=Math.cos(a);
        float f=0,r=0,u=0,lf=0,lr=0,lu=0,sum=0,both=0;
        for(int i=0;i<look.weights.length&&i<fists.length;i++){
            float w=look.weights[i];if(w<=0||fists[i]==null||fists[i][1]==null||fists[i][0]==null)continue;
            f+=fists[i][1][0]*w;r+=fists[i][1][1]*w;u+=fists[i][1][2]*w;
            lf+=fists[i][0][0]*w;lr+=fists[i][0][1]*w;lu+=fists[i][0][2]*w;sum+=w;
            // (2.210.0) the hammer thrower's haul, the heave and the slam hold the thread in both fists: it leaves between them
            if(i==LASSO_SWING||i==LASSO_SPIN||i==LASSO_HEAVE||i==LASSO_SLAM)both+=w;
        }
        if(sum<1e-4f)return;
        f/=sum;r/=sum;u/=sum;lf/=sum;lr/=sum;lu/=sum;both=Math.min(1,both/sum)*.5f;
        f+=(lf-f)*both;r+=(lr-r)*both;u+=(lu-u)*both;
        c.hand=at.add((fx*f-fz*r)*look.scale,u*look.scale,(fz*f+fx*r)*look.scale);
        c.frame=frames;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /**
     * How hard the lasso shakes this client's camera now (degrees, 0 if none; KagenoCamera): its user's, a tug as it
     * catches and the slam; whom it swings, a tug as they are caught and the slam hard; whom the swung body strikes, a
     * bump; everyone near where they land, the slam, less the farther off.
     */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null||CASTS.isEmpty())return 0;
        float most=0;int me=mc.player.getId();UUID id=mc.player.getUuid();
        for(var entry:CASTS.entrySet()){
            var c=entry.getValue();float t=c.age(delta);
            if(t<0||t>c.end()+1)continue;
            for(var h:c.swept)if(h.id()==me)most=Math.max(most,BUMP*DiamondRushHits.bump(t,h.at(),BUMP_TAU));
            if(!c.caught())continue;
            float slam=c.down()?DiamondRushHits.bump(t,c.impact(),SHAKE_TAU):0;
            if(entry.getKey().equals(id)){
                most=Math.max(most,.5f*TUG*DiamondRushHits.bump(t,c.caughtAt,TUG_TAU));
                most=Math.max(most,.7f*SHAKE*slam);
                continue;
            }
            if(c.target==me){
                most=Math.max(most,TUG*DiamondRushHits.bump(t,c.caughtAt,TUG_TAU));
                most=Math.max(most,SHAKE*slam);
                continue;
            }
            if(slam>0){
                double far=mc.player.getPos().distanceTo(landing(c));
                float near=MathHelper.clamp((float)(1-(far-3)/12),0,1);
                most=Math.max(most,.55f*SHAKE*slam*near);
            }
        }
        return most;
    }

    // ───────────────────────────── whom it swings ─────────────────────────────

    /**
     * Puts whom each lasso swings on its swing this frame (but the local player: their own client moves them,
     * {@link #drive}), facing its middle: the game would bring a body it is told of to its new place over a few ticks,
     * straight, and the swing goes round faster than that.
     */
    private static void place(WorldRenderContext ctx){
        var mc=MinecraftClient.getInstance();
        if(mc.world==null||CASTS.isEmpty())return;
        float delta=ctx.tickDelta();
        for(var c:CASTS.values()){
            if(c.target<0)continue;
            float t=c.age(delta);
            if(!swinging(c,t))continue;
            if(!(mc.world.getEntityById(c.target) instanceof LivingEntity v)||v==mc.player||!v.isAlive())continue;
            Vec3d at=swung(c,t);
            v.setPosition(at);v.resetPosition();
            float yaw=(float)(c.yaw+Math.toDegrees(angle(c,t))+180);
            v.setYaw(yaw);v.prevYaw=yaw;v.setBodyYaw(yaw);v.prevBodyYaw=yaw;v.setHeadYaw(yaw);v.prevHeadYaw=yaw;
        }
    }
    /** The cast that holds {@code id} now (the newest), or null. */
    static Cast holding(int id,float delta){
        Cast newest=null;
        for(var c:CASTS.values()){
            if(c.target!=id||!c.caught())continue;
            if(c.age(delta)>c.end()+1)continue;
            if(newest==null||c.age(0)<newest.age(0))newest=c;
        }
        return newest;
    }
    /** How strongly the loop holds them ({@code t} seconds in; 0 to 1): from the catch until it springs off them. */
    static float bound(Cast c,float t){
        float at=c.letGo();if(Float.isNaN(at))at=c.impact();
        return smooth((t-c.caughtAt)/.1f)*(1-smooth((t-at-.06f)/.22f));
    }
    /**
     * The limbs of one the lasso caught ({@code e}, on the pose they had): (2.210.0) their arms pinned to their sides
     * by the coils round their chest (as T's thread pins them), their legs free and kicking, flung out straighter the
     * faster they go, their head thrown back; their legs thrown up as they are slammed down, then limp as they lie there.
     */
    public static MotionPose limbs(LivingEntity e,MotionPose pose,float delta){
        if(CASTS.isEmpty()||e==null)return pose;
        var c=holding(e.getId(),delta);if(c==null)return pose;
        return limbs(c,pose,c.age(delta),(e.age+delta)/20f);
    }
    /** The same, of whom {@code c} caught, {@code t} seconds into it ({@code time}: their own clock, seconds). */
    static MotionPose limbs(Cast c,MotionPose pose,float t,float time){
        float bound=bound(c,t);
        boolean down=c.down();
        float since=down?t-c.impact():-1;
        // (thrown up over three frames as they strike the ground: a hard blow, not a leap)
        float jolt=down?smooth((t-c.impact()+.01f)/.06f)*(float)Math.exp(-Math.max(0,t-c.impact()-.05f)/.2f)*(1-smooth((t-c.impact()-.4f)/.3f)):0;
        float lying=down&&since>=0?smooth(since/.06f)*(1-smooth((since-LIE)/RISE)):0;
        if(bound<.001f&&jolt<.001f&&lying<.001f)return pose;
        MotionPose p=bound>0?MotionPose.blend(pose,StoneSever.tied(StoneFreeRules.ARM,time,.5f+.5f*smooth((t-c.caughtAt-.05f)/.2f)),bound):pose.copy();
        // swung: kicking, scissoring and splayed, straighter and further apart the faster they go; their head thrown back
        // (kicking from the catch on; still a moment before they strike the ground, the slam known ahead; let go of, after it)
        float let=c.letGo(),stop=c.down()?1-smooth((t-(c.impact()-.1f))/.1f):Float.isNaN(let)?1:1-smooth((t-let)/.12f);
        float sw=bound*smooth((t-c.caughtAt)/.2f)*stop;
        if(sw>0){
            float fast=speed(c,t),seed=(c.seed&255)*.11f;
            // (their kicks quicken as they go faster: the swing's own angle carries the added beat, as no clock times a
            // changing rate could without leaping; .82 and .65 a radian of swing are 1.4 and 1.1 beats a second at its fastest)
            double a=angle(c,t);
            float k1=(float)Math.sin(time*2*Math.PI*2.3f+.82*a+seed),k2=(float)Math.sin(time*2*Math.PI*3.1f+.65*a+seed*1.7f+1.1f);
            float kick=(38-20*fast);
            float[] rl={12+kick*k1,0,14+16*fast+6*k2},ll={12-kick*k1*.9f,0,-14-16*fast-6*k2};
            for(int j=0;j<3;j++){p.joint[RIGHT_LEG][j]+=(rl[j]-p.joint[RIGHT_LEG][j])*sw;p.joint[LEFT_LEG][j]+=(ll[j]-p.joint[LEFT_LEG][j])*sw;}
            p.knee[0]+=(18+26*Math.max(0,k2)*(1-.6f*fast)-p.knee[0])*sw;
            p.knee[1]+=(18+26*Math.max(0,-k2)*(1-.6f*fast)-p.knee[1])*sw;
            p.joint[HEAD][0]+=(-14-22*fast+5*k2)*sw;p.joint[BODY][0]+=(-6-8*fast)*sw;
        }
        // slammed down: their legs thrown up and their head knocked back, then limp where they lie
        if(jolt>0){
            p.joint[RIGHT_LEG][0]-=42*jolt;p.joint[LEFT_LEG][0]-=30*jolt;p.knee[0]+=20*jolt;p.knee[1]+=26*jolt;
            p.joint[HEAD][0]-=18*jolt;p.joint[BODY][0]-=8*jolt;
        }
        if(lying>0){
            float[] rl={-8,0,10},ll={-4,0,-12};
            for(int j=0;j<3;j++){p.joint[RIGHT_LEG][j]+=(rl[j]-p.joint[RIGHT_LEG][j])*lying*.6f;p.joint[LEFT_LEG][j]+=(ll[j]-p.joint[LEFT_LEG][j])*lying*.6f;}
            p.knee[0]+=(24-p.knee[0])*lying*.6f;p.knee[1]+=(14-p.knee[1])*lying*.6f;
        }
        return p;
    }

    // ───────────────────────────── whom it swings, turned (2.210.0) ─────────────────────────────

    /** How far from upright they are flung out by the swing at its fastest (degrees: all but flat). */
    static final float FLUNG=84;
    /** How high on them the thread holds them (of their height): the middle of its coils, what they are turned about. */
    static final float HELD=.52f;
    /** How long they lie where they were slammed down before they get up, and how long getting up takes (seconds). */
    static final float LIE=.45f,RISE=.38f;
    /** How high over the ground the middle of one lying there is (blocks). */
    static final float FLAT=.3f;

    /** A turn of whom a lasso swings this frame, in the world: {@code q} about the point {@code pivot} blocks over their feet, then lowered {@code drop} (onto the ground). */
    static final class Turn{final Quaternionf q=new Quaternionf();float pivot,drop;}
    private static final Turn TURN=new Turn();

    /** How far they are flung out (0 hanging upright, 1 flat out): as they are yanked up, the faster they go. */
    static float flung(Cast c,float t){return smooth((t-c.caughtAt)/YANK)*smooth((speed(c,t)-.12f)/.5f);}
    /** How far round their own length they have rolled {@code t} seconds in (radians): half a turn over the swing, onto their back as they land. */
    static double rolled(Cast c,float t){
        float x=MathHelper.clamp(c.u(t)/StoneFreeRules.LASSO_SWING,0,1);
        return Math.PI*smooth(x)+.3*Math.sin(Math.PI*x)*Math.sin(x*19+c.seed);
    }
    /**
     * Their head's way {@code t} seconds into the swing (unit): flung out from its middle (their head toward it, their
     * legs out) the faster they go, leading a little along their way.
     */
    static Vec3d headWay(Cast c,float t,float pivot){
        Vec3d waist=swung(c,t).add(0,pivot,0);
        Vec3d in=hub(c).add(0,StoneFreeRules.LASSO_HEIGHT+pivot,0).subtract(waist);
        double l=in.length();if(l<1e-4)return new Vec3d(0,1,0);
        in=in.multiply(1/l);
        float fling=flung(c,t);double phi=Math.toRadians(FLUNG)*fling;
        Vec3d h=new Vec3d(0,Math.cos(phi),0).add(in.multiply(Math.sin(phi)));
        Vec3d way=swung(c,t+.02f).subtract(swung(c,t-.02f));
        if(way.lengthSquared()>1e-8)h=h.add(way.normalize().multiply(.32*fling));
        return h.normalize();
    }
    /** The turn that puts their head along {@code h} (from upright, the least turn), rolled {@code roll} round their own length first. */
    static Quaternionf turnOf(Vec3d h,double roll){
        return new Quaternionf().rotationTo(0,1,0,(float)h.x,(float)h.y,(float)h.z).rotateY((float)roll);
    }
    /**
     * How whom {@code c} holds ({@code height} blocks tall) is turned {@code t} seconds in (into {@code out}; false: not at all): swung
     * round flung out flat; over its head and down onto the ground flat on their back, lying there a moment and getting
     * up; let go of before that, falling back upright.
     */
    static boolean turned(Cast c,float height,float t,Turn out){
        if(!c.caught()||c.from==null||t<c.caughtAt)return false;
        float pivot=height*HELD;
        out.pivot=pivot;out.drop=0;
        boolean down=c.down();float impact=c.impact(),let=c.letGo();
        if(down&&t>=impact){
            float since=t-impact;
            if(since>=LIE+RISE)return false;
            // struck the ground: laid flat along the way their head went, on their back; then up
            Vec3d h=headWay(c,impact-.001f,pivot),flat=new Vec3d(h.x,0,h.z);
            flat=flat.lengthSquared()<1e-6?forward(c.yaw).negate():flat.normalize();
            double roll=rolled(c,impact);
            out.q.set(turnOf(h,roll)).slerp(turnOf(flat,roll),smooth(since/.05f)).slerp(new Quaternionf(),smooth((since-LIE)/RISE));
            float hop=since<.3f?.2f*(float)Math.sin(Math.PI*since/.3f):0;
            out.drop=(pivot-FLAT)*tipped(out.q)-hop;
            return true;
        }
        float at=Float.isNaN(let)?t:Math.min(t,let);
        out.q.set(turnOf(headWay(c,at,pivot),rolled(c,at)));
        if(!down&&!Float.isNaN(let)&&t>let){
            float back=smooth((t-let)/.35f);
            if(back>=1)return false;
            out.q.slerp(new Quaternionf(),back);
        }
        // (onto the ground as they strike it)
        if(down)out.drop=(pivot-FLAT)*tipped(out.q)*smooth((t-(impact-.05f))/.05f);
        return true;
    }
    /** How far a turn tips them over (0 upright, 1 flat). */
    static float tipped(Quaternionf q){
        var up=q.transform(new Vector3f(0,1,0));
        return (float)Math.sqrt(Math.max(0,1-up.y*up.y));
    }
    /**
     * Turns whom a lasso swings as their body is drawn (LivingEntityRenderer.setupTransforms, after its own turn to
     * {@code bodyYaw}): StoneLassoBodyMixin.
     */
    public static void turn(LivingEntity e,float delta,float bodyYaw,MatrixStack m){
        if(CASTS.isEmpty()||e==null)return;
        var c=holding(e.getId(),delta);if(c==null)return;
        if(!turned(c,e.getHeight(),c.age(delta),TURN))return;
        var ry=new Quaternionf().rotationY((float)Math.toRadians(180-bodyYaw));
        var local=new Quaternionf(ry).conjugate().mul(TURN.q).mul(ry);
        m.translate(0,TURN.pivot-TURN.drop,0);
        m.multiply(local);
        m.translate(0,-TURN.pivot,0);
    }
    /** Where a point on whom {@code c} holds (drawn upright at {@code feet}) is as they are turned this frame (StoneLassoRender's coils). */
    static Vec3d turnedPoint(Turn tr,Vec3d feet,Vec3d p){
        var v=new Vector3f((float)(p.x-feet.x),(float)(p.y-feet.y-tr.pivot),(float)(p.z-feet.z));
        tr.q.transform(v);
        return new Vec3d(feet.x+v.x,feet.y+tr.pivot-tr.drop+v.y,feet.z+v.z);
    }
}
