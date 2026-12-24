package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.stand.KingCrimsonErase;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.CrimsonPunch.smooth;
import static dev.sangwoo.celestialfall.combat.MotionPose.*;

/**
 * King Crimson's R held, the time erased, on the client (2.235.0; the server's KingCrimsonErase judges it, and
 * KingCrimsonRules has the user's words). R's key and its cooldown are {@link CrimsonPunch}'s. It begins here at once for
 * its user (the combat engine's prediction), and everyone's are drawn from the server's word:
 * <ul>
 * <li>until time jumps the stand opens into the emperor's pose beside its user, the clock at its waist racing round to
 * where it breaks; its user alone sees time go (the picture the user of this mod sent, over their whole screen:
 * CrimsonEraseHud);
 * <li>time has jumped: its user stands behind whom it was for, the stand between the two, its fist already on its way; where
 * it stood, a red phantom of it crumbles. Whom it was for is where the time that is gone left them: everyone, they too,
 * sees them there from one frame to the next;
 * <li>its arm goes through the middle of their belly and holds them up off the ground, writhing, its fist sticking out of
 * them before nothing of theirs; halfway it drives it further in and they go limp; and it tears it out.
 * </ul>
 * A player it holds is kept there by their own client ({@link #drive}); the rest are drawn where they are to be
 * ({@link #offset}). Told that it is over sooner (its user struck, the stand gone in), its arm slips out at once.
 * <p>
 * All of it goes by its own clock: {@link Erase#age} from the press, and from the jump on {@link Erase#since}, which begins
 * as this client hears of the jump.
 * <p>
 * (2.240.0) The basic attack into the brand on the back of one the Epitaph has caught (KingCrimsonErase.strike: {@link
 * Erase#back}) is one of these from its second step on, with no time erased: {@link #strike} begins it here at once for its
 * user, the stand flies at that back from their shoulder ({@link CrimsonBackstab}: how it and whom it strikes move), its user
 * steps up beside it, and the camera of both goes round before them to one side as the arm goes through.
 */
public final class CrimsonErase {
    /** Stopped short, seconds until the stand has let go of what it did, and is back at its user's shoulder. */
    static final float CUT=.24f,CUT_BACK=.45f;
    /** Seconds since the jump: it leaves the place behind them and is back at its user's shoulder (its arm out by then). */
    static final float BACK_FROM=CrimsonMoves.TORN_OUT+.14f,BACK=CrimsonMoves.REST+.14f;
    /** Its arm slipping out of them sooner than it was to: what is left of its track until then goes by in as long as this (seconds, at the most). */
    static final float HURRIED=.09f;
    /** How much further through them its arm is once it has driven it in (blocks, of CrimsonMoves.BEYOND's). */
    static final float FURTHER=.14f;
    /** The phantom left where it stood as time jumped: how long until it has crumbled (seconds), and how strong it is at first. */
    static final float LEFT_LASTS=.5f,LEFT=.9f;
    /** How hard it shakes the camera of its user and of whom it holds (degrees): its arm through them, driven further in, torn out; and how fast that dies away. */
    static final float SHAKE_STAB=1.4f,SHAKE_DEEPER=.8f,SHAKE_TEAR=1.5f,SHAKE_TAU=.1f;
    /**
     * Its user's camera from the jump on (the third person's): straight behind them it saw only their own back. For a place
     * behind whom it holds and to their left, the ways it may look (degrees from theirs, to the right) and how far to the
     * right of its user it then stands (blocks), the first with room for it (a place to their right: the other way round):
     * from beside them, their right first, so that its user, the stand, whom it holds and its arm coming out of their belly
     * are side by side on the screen, none before another; and, along a passage, from behind their right.
     */
    static final float[][] VIEWS={{-95,1.25f},{95,-1.25f},{-55,.95f},{-25,.9f},{0,.9f}};
    /** Room enough (of its way back from its user), how near them it comes (blocks, if it is no nearer as it is), how far down it looks (of the way down to whom it holds; at the least and at the most, degrees). */
    static final double VIEW_CLEAR=.85,VIEW_NEAR=4.3;static final float VIEW_DOWN=.75f,VIEW_LEAST=8,VIEW_MOST=24;
    /**
     * As near as this from the side its user stands on, whom it then looks past. That side comes first when whom it holds has
     * a stand of their own out: it floats behind their right shoulder, and stood between a camera there and all of it.
     */
    static final double VIEW_PAST=3.5;
    /**
     * (2.240.0) The same for a blow into a back, for its user and for whom it goes into, who see it from the same place: the
     * ways the camera may look for a user behind them to their left (degrees from the way they face, to the right; a user to
     * their right: the other way round), before them to one side first, so that its fist comes out of their chest toward it;
     * how far it is from what it is on, and how far behind them that is (blocks), how far down it looks (degrees), and how
     * much lower than their eyes it is, as they are on their knees (blocks).
     */
    static final float[] ROUND={-116,116,-72,72,-28,0};static final double ROUND_OFF=3.1,ROUND_ON=.4;static final float ROUND_DOWN=12,ROUND_LOW=.6f;
    /** Its arm out of them, the camera turns onto them and stands behind its user again, unless its user has turned it: after how long, and how long that takes (seconds). */
    static final float VIEW_STAYS=.05f,VIEW_BACK=.6f;
    /** In the shift lock, whose body faces the camera's way: how long its user, held looking at them until then, takes to turn to it (seconds). */
    static final float FACES=.35f;
    /** (2.240.0, the blow into a back) How long it flies at them from its user's shoulder at the most, and how long the two it is between take to be where the server has them (seconds). */
    static final float FLIES=.2f,SETTLES=.15f;
    /**
     * Its arm goes through them as the server's word of it comes, a tick or so after it is due: until then its track goes by a
     * little slower ({@code PACE}) and waits with its fist at their back ({@code WAITS}), and then it catches up within
     * {@code CATCHES} seconds.
     */
    static final float PACE=.84f,WAITS=CrimsonMoves.STABS-.03f,CATCHES=.045f;
    /** The camera begins to go round to the side so long after the press (or as the server's word of it comes), takes so long, and is its user's again once they have turned it so far themselves (degrees). */
    static final float VIEW_FROM=.04f,VIEW_ROUND=.62f,VIEW_TAKEN=14,VIEW_LET=.35f;
    /** Its shakes: its arm through them; their knees on the ground. */
    static final float SHAKE_BACK=2f,SHAKE_KNEES=.7f;
    /** How long a cast here waits for the server's word of what is next before it is given up (seconds past when it was due). */
    static final float LOST=2;

    /** One as this client knows it. */
    public static final class Erase {
        public final long start;final long serverAge,received;final int seed;
        /** Whom it is for (entity id), what they did in the time that was erased (KingCrimsonRules', -1 not told). */
        int target=-1,act=-1;
        /** Where they are from the jump on, and the way they face; where its user was and faced as time jumped; where they are from then on, and the way they look from there. */
        Vec3d spot=Vec3d.ZERO,from=Vec3d.ZERO,to=Vec3d.ZERO;float yaw,fromYaw,lookYaw,lookPitch;
        /** Its clock (seconds) as time jumped here (NaN: not yet); since then, when its arm went through them and came out again (NaN: not yet); its clock when it was over (NaN: it is not). */
        double jumpAt=Double.NaN;float stabbedAt=Float.NaN,tornAt=Float.NaN,overAt=Float.NaN;
        /** How it went (KingCrimsonErase's), and whether it was taken back here (the server never began it). */
        int how;boolean undone;
        /** (2.238.0) Seconds of the stand's going home erased (it met the clone of another King Crimson's user: TimeSkips). */
        float erased;
        /** How tall whom it is for is (blocks). */
        float height=1.8f;
        /** The stand as it was last drawn before the jump: where, facing, and its look (null: it was not). */
        Vec3d leftAt;float leftYaw;KingCrimsonLook left;
        /** Its fist's knuckles and its shoulder this frame (the world's), and the frame they were set in. */
        Vec3d fist,shoulder;long frame=-1;
        /** Whether its user's screen shows time going (CrimsonEraseHud: their own, and heard of as it began). */
        boolean pictured;
        /** Heard here: the time going (its user's alone), its arm going through them, further in, out. */
        StandAttack.Heavy time;boolean timed,stabHeard,deeperHeard,tearHeard;
        /** Which parts of its blood have been thrown here (CrimsonPunchFx). */
        int thrown;
        /** The local player's camera as time jumped (NaN: not turned, or theirs again): which way it looks, the way it first did, and how far to their right it stands. */
        float viewYaw=Float.NaN,viewFrom,viewShoulder;double viewNear=VIEW_NEAR;
        /** (2.240.0) The way it is to look in the end, if that is not the way its user looks at them (whom a blow went into: the way they face). */
        float viewTo=Float.NaN;
        /** (2.240.0) The blow into the brand on their back: no time is erased for it (its clock since the jump is its age). */
        boolean back;
        /** How long it flies at them here (seconds); whether the server has told of it here, and since when (this client's ticks). */
        float flies=FLIES;boolean told;long toldAt;
        /** Where its user's client had whom it strikes until the server's word of it, the way they faced, and its clock as that came (NaN: they are where it says). */
        Vec3d spotWas=Vec3d.ZERO;float yawWas,movedAt=Float.NaN;
        /** Heard here: it goes at them; their knees, and their hands, on the ground. */
        boolean goesHeard,kneesHeard,handsHeard;
        /** The local player's camera, its user's or that of whom it goes into, going round to the side: its clock as it begins (NaN: it does not), the way it looked then and is to look down, the way it was to look and looked in the frame it last went on in, how far its user has turned it themselves, and its clock as they took it back (NaN: not). */
        float viewAt=Float.NaN,viewBase,viewBasePitch,viewPitch,viewPlan,viewPlanPitch,viewLooks,viewOff,viewOffPitch,viewLeft=Float.NaN;long viewFrame=-99;
        /** Seconds since this client began to draw it, {@code u} seconds on. */
        float seen(float u){return u-serverAge/20f;}
        /** Drawn here as its user's key was held (the local player's): its press's tick here, the server's start once told (MIN_VALUE: not yet). */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE;
        boolean is(long s){return start==s||serverStart==s;}
        Erase(long start,long serverAge,long received,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.seed=seed;}
        /** Seconds on its clock this frame, from its press on. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        /** Seconds since time jumped (NaN: it has not). */
        public float since(float delta){return Double.isNaN(jumpAt)?Float.NaN:(float)(age(delta)-jumpAt);}
        public boolean jumped(){return !Double.isNaN(jumpAt);}
        public boolean over(){return !Float.isNaN(overAt);}
        /** Whether its arm is through them now (it went through and is not out yet). */
        public boolean in(){return !Float.isNaN(stabbedAt)&&Float.isNaN(tornAt);}
        public boolean undone(){return undone;}
        /** When it was over since the jump (NaN: it is not over, or it was before the jump). */
        float overSince(){return over()&&jumped()?(float)(overAt-jumpAt):Float.NaN;}
        /** Seconds since the jump at which whom it held was let go of, or it was over (NaN: not yet). */
        float released(){return Float.isNaN(tornAt)?overSince():tornAt;}
        /** Its clock as time jumped (seconds; NaN: not yet). */
        public float jumpAt(){return (float)jumpAt;}
        public float overAt(){return overAt;}
        /**
         * Seconds since it erased time, for the aura's clock (StandAuraLayer.Bearer.cut): from half a second before it as its
         * press begins to 0 as time jumps, however long that takes here (its hand whirls round and waits at the last for it);
         * over before it jumped, it breaks all the same.
         */
        public float cut(float delta){
            if(undone||back)return KingCrimsonLook.NEVER;
            float t=age(delta),u=since(delta);
            if(!Float.isNaN(u))return u;
            if(over())return t-overAt;
            return Math.min(-.002f,-.5f*(1-t/(KingCrimsonRules.ERASE_JUMP/20f)));
        }
    }
    private static final Map<UUID,Erase> ERASES=new HashMap<>();
    /** The local player on its arm: until when they are kept there is up to the server's word. */
    private static Erase holds;
    private static Object world;
    private static CrimsonPuppet phantom;
    /** (2.240.0) The blow into a back as its user's client begins it at once (R has nothing to do with it: CrimsonPunch.PREDICTION is R's). */
    static final CastPrediction BACK_STRIKE=EngineClient.register(new CastPrediction("king_crimson_back",start->undo(start,true)));
    private CrimsonErase(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(KingCrimsonErase.EVENT,(mc,handler,b,response)->{
            var w=new Word();w.type=b.readUnsignedByte();w.how=b.readUnsignedByte();
            UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            w.now=b.readLong();w.start=b.readLong();w.jumped=b.readLong();w.stabbed=b.readLong();w.torn=b.readLong();w.ready=b.readLong();
            w.target=b.readInt();w.act=b.readByte();
            w.spot=vec(b);w.yaw=b.readFloat();w.from=vec(b);w.fromYaw=b.readFloat();w.to=vec(b);w.lookYaw=b.readFloat();w.lookPitch=b.readFloat();w.back=b.readBoolean();
            if(!finite(w.spot)||!finite(w.from)||!finite(w.to)||!Float.isFinite(w.yaw)||!Float.isFinite(w.fromYaw)||!Float.isFinite(w.lookYaw)||!Float.isFinite(w.lookPitch))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                CrimsonPunch.changed(mc);changed(mc);
                event(mc,user,w);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear(mc);world=null;}));
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonErase::tick);
    }
    private static Vec3d vec(net.minecraft.network.PacketByteBuf b){return new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());}
    private static boolean finite(Vec3d v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    /** The server's word of one: all there is to know of it (KingCrimsonErase.send). */
    private static final class Word {int type,how,target,act;long now,start,jumped,stabbed,torn,ready;Vec3d spot,from,to;float yaw,fromYaw,lookYaw,lookPitch;boolean back;}
    private static void clear(MinecraftClient mc){
        for(var e:ERASES.values())if(e.time!=null)mc.getSoundManager().stop(e.time);
        ERASES.clear();holds=null;phantom=null;BACK_STRIKE.clear();
    }
    /** Another world than what is kept here was of: all of it is let go. */
    private static void changed(MinecraftClient mc){if(world==mc.world)return;clear(mc);world=mc.world;}

    private static void event(MinecraftClient mc,UUID id,Word w){
        if(!w.back)CrimsonPunch.rest(id,w.ready,true);
        var e=ERASES.get(id);
        if(CrimsonPunch.own(mc,id)&&w.type==(w.back?KingCrimsonErase.JUMPED:KingCrimsonErase.ERASING)){
            // the local player's, predicted here: the one drawn here knows the server's start now (asked first, whatever that
            // start is: it may well be the very tick of the press here)
            var mine=w.back?BACK_STRIKE:CrimsonPunch.PREDICTION;
            long here=mine.began(w.start,mc.world.getTime());
            if(here==CastPrediction.NONE)mine.took(w.start,mc.world.getTime());
            else if(e!=null&&e.here&&e.back==w.back&&e.pressedAt==here){e.serverStart=w.start;e.undone=false;e.overAt=Float.NaN;tell(mc,id,e,w);return;}
        }
        if(e==null||!e.is(w.start)){
            if(w.type==KingCrimsonErase.OVER)return;
            if(e!=null&&e.time!=null)e.time.fade();
            e=new Erase(w.start,w.now-w.start,StandRush.ticks,(int)(w.start*31+id.getLeastSignificantBits()));
            e.pictured=!w.back&&CrimsonPunch.own(mc,id)&&w.now-w.start<6;
            if(w.back){
                e.back=true;e.jumpAt=0;e.flies=MathHelper.clamp(CrimsonMoves.STABS-e.serverAge/20f-.04f,.06f,FLIES);
                if(w.type==KingCrimsonErase.JUMPED)leaves(id,e);
            }
            ERASES.put(id,e);begun(id,e);
        }
        tell(mc,id,e,w);
    }
    /**
     * One begins to be drawn; (2.238.0) time can be erased out of what is left of it once its arm has met no one (another
     * King Crimson's clone, which it goes through as through air: TimeSkips): the stand's way home. Not its user's camera's.
     */
    private static void begun(UUID id,Erase e){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.motion(id,Math.round(CUT_BACK*20),
            ()->ERASES.get(id)!=e||e.undone||Float.isNaN(e.overSince())||!Float.isNaN(e.tornAt)?-1:Math.round((e.age(0)-e.overAt+e.erased)*20),n->e.erased+=n/20f);
    }
    /** What a word tells of {@code e} that was not known here yet. */
    private static void tell(MinecraftClient mc,UUID id,Erase e,Word w){
        boolean first=e.back&&!e.told;
        if(first){
            e.told=true;e.toldAt=StandRush.ticks;
            // (its user's client had them where it saw them)
            if(e.here){e.spotWas=e.spot;e.yawWas=e.yaw;e.movedAt=e.since(0);}
        }
        e.target=w.target;e.act=w.act;e.spot=w.spot;e.yaw=w.yaw;e.from=w.from;e.fromYaw=w.fromYaw;e.to=w.to;e.lookYaw=w.lookYaw;e.lookPitch=w.lookPitch;
        if(mc.world.getEntityById(e.target) instanceof LivingEntity l)e.height=l.getHeight();
        if(first){
            if(mc.player!=null&&mc.player.getId()==e.target&&w.torn==KingCrimsonErase.NEVER){holds=e;if(w.type==KingCrimsonErase.JUMPED)round(e,mc.player,e.spot);}
            if(CrimsonPunch.own(mc,id)&&w.type==KingCrimsonErase.JUMPED)round(e,mc.player,e.to);
        }
        if(w.jumped!=KingCrimsonErase.NEVER&&!e.jumped()){
            boolean now=w.type==KingCrimsonErase.JUMPED;
            // (as this client hears of it; one told of it later is as far on as they are)
            e.jumpAt=e.age(0)-(now?0:(w.now-w.jumped)/20f);
            if(now)jumped(mc,id,e);
            if(mc.player!=null&&mc.player.getId()==e.target&&w.torn==KingCrimsonErase.NEVER)holds=e;
        }
        if(w.stabbed!=KingCrimsonErase.NEVER&&Float.isNaN(e.stabbedAt)&&e.jumped()){
            boolean now=w.type==KingCrimsonErase.STABBED;
            e.stabbedAt=now?e.since(0):(w.stabbed-w.jumped)/20f;if(!now)e.stabHeard=true;
        }
        if(w.torn!=KingCrimsonErase.NEVER&&Float.isNaN(e.tornAt)&&e.jumped()){
            boolean now=w.type==KingCrimsonErase.TORN;
            e.tornAt=now?e.since(0):(w.torn-w.jumped)/20f;e.how=w.how;if(!now)e.tearHeard=true;
            if(holds==e)letGo(mc);
        }
        if(w.type==KingCrimsonErase.OVER&&!e.over()){
            e.overAt=e.age(0);e.how=w.how;
            if(holds==e)letGo(mc);
            if(!e.jumped()&&e.time!=null)e.time.fade();
        }
    }
    /** The stand goes from where it was last drawn: what it leaves there ({@link #left}). */
    private static void leaves(UUID id,Erase e){
        var shown=CrimsonPresence.shown(id);var body=CrimsonPresence.lastDrawn(id);
        if(shown!=null&&body!=null){e.left=new KingCrimsonLook();e.left.set(shown);e.leftAt=body.at();e.leftYaw=body.yaw();}
    }
    /** Time has jumped here: its user and whom it is for are where it left them from this frame on, and its user looks at them. */
    private static void jumped(MinecraftClient mc,UUID id,Erase e){
        leaves(id,e);
        var user=mc.world.getPlayerByUuid(id);
        if(user!=null&&!e.to.equals(e.from)){
            if(user!=mc.player)put(user,e.to,e.lookYaw,e.lookPitch,true);
            else{
                // (the game has put its own player there; the camera has its own way of looking)
                user.setBodyYaw(e.lookYaw);user.prevBodyYaw=e.lookYaw;user.setHeadYaw(e.lookYaw);user.prevHeadYaw=e.lookYaw;
                view(e,user);
            }
        }
        var them=mc.world.getEntityById(e.target);
        if(them instanceof LivingEntity l){
            if(l!=mc.player)put(l,e.spot,e.yaw,l.getPitch(),false);
            else{l.setBodyYaw(e.yaw);l.prevBodyYaw=e.yaw;}
        }
    }
    /** The local player's camera is, as time jumps, where it shows whom it holds, and its arm in them, beside its user (in the first person they look at them). */
    static void view(Erase e,PlayerEntity user){view(e,user,VIEWS,VIEW_NEAR,VIEW_PAST);}
    /** (2.243.0) The same for a skill with ways of its own ({@code views}, as {@link #VIEWS}: the first two from beside them), how near its user the camera comes for them, and past its user. */
    static void view(Erase e,PlayerEntity user,float[][] views,double nearest,double past){
        var c=BotandCamera.STATE;float pitch=MathHelper.clamp(e.lookPitch*VIEW_DOWN,VIEW_LEAST,VIEW_MOST);
        c.yaw=e.lookYaw;c.pitch=MathHelper.clamp(e.lookPitch,-80,80);
        if(c.firstPerson())return;
        c.pitch=pitch;c.collisionDistance=c.distance;
        Vec3d eye=e.to.add(0,user.getStandingEyeHeight(),0);double most=-1;
        boolean theirs=user.getWorld().getEntityById(e.target) instanceof dev.sangwoo.celestialfall.stand.StandHolder h&&h.botand$isStandOut();
        for(int i=0;i<views.length;i++){
            float[] w=way(views[first(i,e,theirs)],e);double near=i==0&&past(e,theirs)?past:nearest,clear=BotandCamera.clear(eye,w[0],pitch,w[1],Math.min(c.distance,near));
            if(clear>most+1e-3){most=clear;e.viewYaw=e.viewFrom=w[0];e.viewShoulder=w[1];e.viewNear=near;}
            if(clear>=VIEW_CLEAR)break;
        }
        c.yaw=e.viewYaw;
    }
    /**
     * (a blow into a back) From now on the camera of {@code who}, the local player, who is to stand at {@code feet} through it (its
     * user, or whom it goes into), goes round to where it shows both ({@link #round(Erase,float,float)}).
     */
    private static void round(Erase e,PlayerEntity who,Vec3d feet){
        var c=BotandCamera.STATE;boolean theirs=who.getWorld().getEntityById(e.target) instanceof dev.sangwoo.celestialfall.stand.StandHolder h&&h.botand$isStandOut();
        Vec3d eye=feet.add(0,who.getStandingEyeHeight()-ROUND_LOW,0);double most=-1;
        for(int i=0;i<ROUND.length;i++){
            float yaw=MathHelper.wrapDegrees(e.yaw+side(e)*ROUND[i<2&&past(e,theirs)?1-i:i]);double[] at=round(e,feet,yaw);
            double clear=BotandCamera.clear(eye,yaw,ROUND_DOWN,at[0],Math.min(c.distance,at[1]));
            if(clear>most+1e-3){most=clear;e.viewFrom=yaw;e.viewShoulder=(float)at[0];e.viewNear=at[1];}
            if(clear>=VIEW_CLEAR)break;
        }
        if(feet==e.spot)e.viewTo=e.yaw;
        e.viewAt=Math.max(VIEW_FROM,e.since(0));e.viewBase=e.viewYaw=c.yaw;e.viewBasePitch=e.viewLooks=c.pitch;e.viewPitch=ROUND_DOWN;
    }
    /** Where the camera that looks {@code yaw} is from one at {@code feet} for it: {how far to their right, how far back from them}, ROUND_OFF from what it is on. */
    static double[] round(Erase e,Vec3d feet,float yaw){
        Vec3d on=e.spot.subtract(Vec3d.fromPolar(0,e.yaw).multiply(ROUND_ON)).subtract(feet),l=Vec3d.fromPolar(0,yaw);
        return new double[]{on.x*-l.z+on.z*l.x,(ROUND_OFF-on.x*l.x-on.z*l.z)/Math.cos(Math.toRadians(ROUND_DOWN))};
    }
    /** Which side of whom it holds its user stands on, seen from behind them (1: their left, -1: their right). */
    static float side(Erase e){Vec3d f=Vec3d.fromPolar(0,e.yaw);return (e.to.x-e.spot.x)*-f.z+(e.to.z-e.spot.z)*f.x>0?-1:1;}
    /** Whether the first way to look is from their left past its user: they have a stand out ({@code theirs}), which the first of {@link #VIEWS} would have before it. */
    private static boolean past(Erase e,boolean theirs){return theirs&&side(e)>0;}
    /** The {@code i}th of {@link #VIEWS} to try. */
    static float[] tried(int i,Erase e,boolean theirs){return VIEWS[first(i,e,theirs)];}
    /** Which of the ways is the {@code i}th to try: of the two from beside them, the one past its user first if whom it is for has a stand out. */
    static int first(int i,Erase e,boolean theirs){return i<2&&past(e,theirs)?1-i:i;}
    /** How near its user the camera is for it, at most (blocks). */
    static double near(int i,Erase e,boolean theirs){return i==0&&past(e,theirs)?VIEW_PAST:VIEW_NEAR;}
    /** One of {@link #VIEWS} for the place its user has: {the way the camera looks, how far to its user's right it stands}. */
    static float[] way(float[] v,Erase e){
        float side=side(e);
        return new float[]{MathHelper.wrapDegrees(e.yaw+side*v[0]),side*v[1]};
    }
    /** {@code e} is there at once: not sliding there over the three ticks the game takes to bring a tracked body to its new place. */
    static void put(LivingEntity e,Vec3d at,float yaw,float pitch,boolean looks){
        e.setPosition(at);e.resetPosition();
        float face=looks||!(e instanceof PlayerEntity)?yaw:e.getYaw();
        e.setYaw(face);e.prevYaw=face;e.setBodyYaw(yaw);e.prevBodyYaw=yaw;
        if(looks||!(e instanceof PlayerEntity)){e.setHeadYaw(yaw);e.prevHeadYaw=yaw;e.setPitch(pitch);e.prevPitch=pitch;}
        e.updateTrackedPositionAndAngles(at.x,at.y,at.z,face,e.getPitch(),1,false);
    }
    private static void letGo(MinecraftClient mc){
        holds=null;var p=mc.player;if(p!=null)p.setVelocity(0,Math.min(0,p.getVelocity().y),0);
    }

    private static void tick(MinecraftClient mc){
        if(mc.world==null)return;
        changed(mc);
        if(mc.isPaused())return;
        ERASES.values().removeIf(e->{float t=e.age(0),u=e.since(0);return Float.isNaN(u)?t>(e.over()?e.overAt+4:KingCrimsonRules.ERASE_JUMP/20f+LOST+4):u>CrimsonMoves.REST+4;});
        for(var entry:ERASES.entrySet()){
            var e=entry.getValue();float t=e.age(0),u=e.since(0);
            // the server's word of what comes next never came: it is over here
            if(!e.over()&&(Float.isNaN(u)?t>KingCrimsonRules.ERASE_JUMP/20f+LOST:u>CrimsonMoves.REST+LOST)){e.overAt=t;if(holds==e)letGo(mc);}
            sounds(mc,entry.getKey(),e,t,u);
        }
    }

    // ───────────────────────────── what is heard ─────────────────────────────

    /** The time going, for its user alone, with the picture of it (the recording of it the user of this mod sent; CrimsonEraseHud). */
    static final String TIME="king_crimson_erase";static final float TIME_VOLUME=1f;
    /** How long after its start that recording bursts, as the painting over the screen is torn open (tools/stand/cut_crimson_sounds.py), and so when it is begun (seconds after the press): its burst comes as time jumps, a tick or so after it is due (the server's word on its way). */
    static final float TIME_BURST=.125f,TIME_FROM=KingCrimsonRules.ERASE_JUMP/20f+.03f-TIME_BURST;
    /** Its arm through them, driven further in, torn out: recordings the mod had. */
    static final float STAB_VOLUME=1f,DEEPER_VOLUME=.7f,TEAR_VOLUME=1f;
    /** (2.240.0) And of a blow into a back: it goes at them (when, seconds after the press), the blow itself, their knees and their hands on the ground. */
    static final float GOES_HEARD=.16f,GOES_VOLUME=.8f,BACK_VOLUME=1f,KNEES_VOLUME=.95f,HANDS_VOLUME=.6f;
    private static void sounds(MinecraftClient mc,UUID id,Erase e,float t,float u){
        boolean mine=mc.player!=null&&mc.player.getUuid().equals(id);
        if(mine&&!e.timed&&t+.026f>=TIME_FROM){
            e.timed=true;
            if(e.pictured&&!e.over()){
                e.time=new StandAttack.Heavy(dev.sangwoo.celestialfall.CelestialFall.id(TIME),false,(float)dev.sangwoo.celestialfall.CelestialFall.CONFIG.effectVolume*TIME_VOLUME);
                mc.getSoundManager().play(e.time);
            }
        }
        if(Float.isNaN(u))return;
        boolean ours=mine||mc.player!=null&&mc.player.getId()==e.target;
        float volume=GoldSounds.volume(mc,ours,e.spot);
        if(e.back&&!e.goesHeard&&u+.026f>=GOES_HEARD){
            e.goesHeard=true;if(!e.over()&&Float.isNaN(e.stabbedAt))GoldSounds.play(mc,"stand_arrow_swing",volume*GOES_VOLUME,.72f);
        }
        if(!e.stabHeard&&!Float.isNaN(e.stabbedAt)){
            e.stabHeard=true;
            if(e.back)GoldSounds.play(mc,"star_platinum_heavy_hit",volume*BACK_VOLUME,.9f);
            GoldSounds.play(mc,"stand_arrow_stab",volume*STAB_VOLUME,.86f);GoldSounds.play(mc,"crazy_diamond_blood_splat",volume*STAB_VOLUME,1);
        }
        if(e.back&&!Float.isNaN(e.stabbedAt)){
            // down on their knees; and, let go of, on their hands
            float v=u-e.stabbedAt,w=Float.isNaN(e.tornAt)?-1:u-e.tornAt;
            if(!e.kneesHeard&&v+.026f>=CrimsonBackstab.DOWN){e.kneesHeard=true;if(w<0&&v<CrimsonBackstab.DOWN+.5f)GoldSounds.play(mc,"stand_arrow_knee",volume*KNEES_VOLUME,.84f);}
            if(!e.handsHeard&&w+.026f>=CrimsonBackstab.HANDS){e.handsHeard=true;if(w<CrimsonBackstab.HANDS+.5f)GoldSounds.play(mc,"stand_arrow_knee_2",volume*HANDS_VOLUME,.9f);}
        }
        if(!e.deeperHeard&&e.in()&&u+.026f>=deeper(e)){
            e.deeperHeard=true;GoldSounds.play(mc,"crazy_diamond_blood_flick",volume*DEEPER_VOLUME,.8f);
        }
        if(!e.tearHeard&&!Float.isNaN(e.tornAt)){
            e.tearHeard=true;
            GoldSounds.play(mc,"stand_arrow_swing",volume*TEAR_VOLUME,.8f);GoldSounds.play(mc,"crazy_diamond_blood_splat",volume*TEAR_VOLUME,.88f);
        }
    }

    // ───────────────────────────── the stand ─────────────────────────────

    /** Where on its track from the jump (CrimsonMoves.IMPALE) it is {@code u} seconds after it: it waits with its arm in them for the word that it is out, and one that comes sooner than it was due hurries it there. */
    static float into(float u,float tornAt){
        if(Float.isNaN(tornAt)||u<tornAt)return Math.min(u,CrimsonMoves.OUT);
        float from=Math.min(tornAt,CrimsonMoves.OUT),left=CrimsonMoves.OUT-from,hurry=HURRIED*Math.min(1,left/.3f),k=u-tornAt;
        return k<hurry?from+left*smooth(k/hurry):CrimsonMoves.OUT+k-hurry;
    }
    /** The same for {@code e}: for a blow into a back on its own track (CrimsonMoves.BACKSTAB), which goes by the server's word of when its arm goes through them. */
    static float into(Erase e,float u){
        if(!e.back)return into(u,e.tornAt);
        if(Float.isNaN(e.stabbedAt))return Math.min(u*PACE,WAITS);
        float v=u-e.stabbedAt;
        if(v<CATCHES){float from=Math.min(e.stabbedAt*PACE,WAITS);return from+(CrimsonMoves.STABS+CATCHES-from)*Math.max(0,v)/CATCHES;}
        return into(CrimsonMoves.STABS+v,CrimsonMoves.STABS+e.tornAt-e.stabbedAt);
    }
    /** When it drives its arm further in, on the clock since the jump (NaN: a back it has not struck yet). */
    static float deeper(Erase e){return e.back?e.stabbedAt+CrimsonBackstab.DEEP:CrimsonMoves.DEEPER;}
    /** How much of what it was let go of short has it still, {@code u} seconds after the jump ({@code over}: when it was over; NaN: not). One whose arm was in them (torn out by then) tears it out to the end. */
    private static float cutShort(Erase e,float u,float seconds){
        float over=e.overSince();
        return Float.isNaN(over)||!Float.isNaN(e.tornAt)?1:1-smooth((u-over+e.erased)/seconds);
    }
    static float has(Erase e,float u){return (1-smooth((into(e,u)-CrimsonMoves.REST+.2f)/.25f))*cutShort(e,u,CUT)*(e.back?smooth(e.seen(u)/CrimsonPunch.TAKE):1);}
    /** How far from its user's shoulder at its place behind them it is (0 to 1): there at once, as time jumps; for a blow into a back it flies there. */
    static float engage(Erase e,float u){return (1-smooth((into(e,u)-BACK_FROM)/(BACK-BACK_FROM)))*cutShort(e,u,CUT_BACK)*(e.back?smooth(e.seen(u)/e.flies):1);}
    static boolean shows(Erase e,float t,float u){
        if(t<0)return false;
        if(Float.isNaN(u))return !e.over()||t<e.overAt+CUT;
        float over=e.overSince();
        if(!Float.isNaN(over)&&Float.isNaN(e.tornAt))return u+e.erased<over+CUT_BACK;
        return into(e,u)<BACK;
    }
    /** What it has the stand do this frame: its stances over the pose it had, and its place. Returns whether it shows. */
    static boolean pose(Erase e,PlayerEntity user,float delta,KingCrimsonLook look,GoldRush.Shape shape){
        float t=e.age(delta),u=e.since(delta);if(!shows(e,t,u))return false;
        if(Float.isNaN(u)){
            float has=smooth(t/CrimsonPunch.TAKE)*(e.over()?1-smooth((t-e.overAt)/CUT):1);
            CrimsonPunch.take(look,CrimsonMoves.ERASE,e.over()?Math.min(t,e.overAt):t,has);
            return true;
        }
        float over=e.overSince(),into=into(e,!Float.isNaN(over)&&Float.isNaN(e.tornAt)?Math.min(u,over+.06f):u);
        CrimsonPunch.take(look,e.back?CrimsonMoves.BACKSTAB:CrimsonMoves.IMPALE,into,has(e,u));
        var at=place(e,u);float[] hips=e.back?CrimsonBackstab.feet(into,e.height):hips(into,e.height);
        shape.engage=engage(e,u);shape.inward=0;shape.lean=0;shape.pin(at,1);
        shape.yaw=yaw(e,u);shape.ahead=(float)Math.hypot(hips[0],hips[1]);shape.side=(float)Math.toDegrees(Math.atan2(hips[1],hips[0]));
        // (never down into the ground, with one so small that its arm would go over them)
        // (bent over one on their knees its feet are drawn up under it: no lower than over one as tall as a player)
        shape.raise=(float)Math.max(hips[2]-StandPresence.UP,e.back?CrimsonBackstab.feet(into,CrimsonBackstab.TALL)[2]-StandPresence.UP:e.spot.y-at.y-StandPresence.UP+.02);
        return true;
    }
    /** Where its feet are from those of whom its arm is through, {@code into} its track, {@code height} tall: {blocks ahead the way they face, to their right, up}. */
    static float[] hips(float into,float height){
        float k=smooth((into-CrimsonMoves.DEEPER+.05f)/.12f);
        float[] a=CrimsonMoves.through(KingCrimsonStance.HELD),b=CrimsonMoves.through(KingCrimsonStance.DEEP,CrimsonMoves.BEYOND+FURTHER);
        float[] out=new float[3];for(int i=0;i<3;i++)out[i]=-(a[i]+(b[i]-a[i])*k);
        out[2]+=(float)CrimsonPunch.belly(height);return out;
    }
    /** Where whom it is for stands, and the way they face: for a blow into a back, on its user's screen, from where that had them to where the server says they are, within SETTLES. */
    private static float settled(Erase e,float u){return Float.isNaN(e.movedAt)?1:smooth((u-e.movedAt)/SETTLES);}
    private static Vec3d spot(Erase e,float u){float k=settled(e,u);return k>=1?e.spot:e.spotWas.lerp(e.spot,k);}
    static float yaw(Erase e,float u){float k=settled(e,u);return k>=1?e.yaw:MathHelper.wrapDegrees(e.yawWas+MathHelper.wrapDegrees(e.yaw-e.yawWas)*k);}
    /** Where whom it holds is {@code u} seconds after the jump: where time left them, and off their feet once its arm is through them (one struck in the back is on their knees); torn off it, where they were (their own flight goes on from there). */
    static Vec3d place(Erase e,float u){
        if(Float.isNaN(e.stabbedAt)||e.back)return spot(e,u);
        float held=Math.min(u,Float.isNaN(e.tornAt)?u:e.tornAt)-e.stabbedAt;
        return e.spot.add(0,KingCrimsonRules.LIFT*KingCrimsonRules.lifted(held*20),0);
    }
    /** (the blow into a back) Where in the world the hole through them is {@code u} seconds on (before it strikes: where it is to be; torn out: where it was). */
    static Vec3d hole(Erase e,float u){
        float v=Float.isNaN(e.stabbedAt)?0:Math.min(u,Float.isNaN(e.tornAt)?u:e.tornAt)-e.stabbedAt;
        float[] h=CrimsonBackstab.hole(v,e.height);Vec3d f=Vec3d.fromPolar(0,yaw(e,u));
        return place(e,u).add(f.x*h[0]-f.z*h[1],h[2],f.z*h[0]+f.x*h[1]);
    }
    /** How much brighter its aura burns for it than at rest: gathering until time jumps, flaring as its arm goes through them, further in, and out. */
    static float glow(Erase e,float delta){
        float t=e.age(delta),u=e.since(delta);
        if(Float.isNaN(u))return .9f*smooth(t/(KingCrimsonRules.ERASE_JUMP/20f))*(e.over()?1-smooth((t-e.overAt)/CUT):1);
        float k=(e.back?.8f*smooth(e.seen(u)/.2f)*(Float.isNaN(e.stabbedAt)?1:1-smooth((u-e.stabbedAt)/.4f)):.9f*(1-smooth(u/.35f)))+.25f*has(e,u);
        if(!Float.isNaN(e.stabbedAt))k+=.55f*StandPunch.kick(u,e.stabbedAt,.2f);
        if(e.in())k+=.3f*StandPunch.kick(u,deeper(e),.18f);
        if(!Float.isNaN(e.tornAt))k+=.55f*StandPunch.kick(u,e.tornAt,.2f);
        return Math.min(1.2f,k);
    }
    /** Where its fist's knuckles and its shoulder are this frame, once its body is put where it stands (CrimsonPresence): for its light and the blood. */
    static void drawn(Erase e,float delta,Vec3d at,float yaw,float scale){
        float t=e.age(delta),u=e.since(delta);e.frame=CrimsonPunch.frames();
        int skill=Float.isNaN(u)?CrimsonMoves.ERASE:e.back?CrimsonMoves.BACKSTAB:CrimsonMoves.IMPALE;float into=Float.isNaN(u)?t:into(e,u);
        e.fist=CrimsonPunch.world(at,yaw,scale,CrimsonMoves.along(skill,into,false));
        e.shoulder=CrimsonPunch.world(at,yaw,scale,CrimsonMoves.along(skill,into,true));
    }
    /** Whether its stand was drawn this frame (its {@code fist} and {@code shoulder} are this frame's). */
    static boolean drawn(Erase e){return e.frame==CrimsonPunch.frames()&&e.fist!=null;}
    /** The red phantoms left where a stand stood as time jumped, crumbling (CrimsonPresence, with the stands themselves). */
    static void left(MinecraftClient mc,WorldRenderContext c){
        if(ERASES.isEmpty()||mc.world==null)return;
        float delta=c.tickDelta();
        for(var e:ERASES.values()){
            float u=e.since(delta);if(e.left==null||Float.isNaN(u)||u>LEFT_LASTS)continue;
            if(phantom==null||phantom.getWorld()!=mc.world){phantom=new CrimsonPuppet(mc.world);phantom.bodiless=true;}
            var look=phantom.look;look.set(e.left);look.alpha=1;look.shadow=0;look.glow=0;look.afterimage=false;
            var shell=new KingCrimsonLook();shell.set(look);shell.alpha=LEFT*(1-smooth(u/LEFT_LASTS));
            phantom.phantoms.clear();phantom.phantoms.add(shell);phantom.place(e.leftAt,e.leftYaw);
            if(c.frustum()!=null&&!c.frustum().isVisible(CrimsonPresence.bounds(phantom)))continue;
            CrimsonPresence.draw(phantom,e.leftAt,e.leftYaw,delta,c.camera().getPos(),c);
        }
    }

    // ───────────────────────────── whom it holds ─────────────────────────────

    /** The one that has {@code id} from the jump until it lets go of them, or is letting go of them now (null: none). */
    static Erase holding(int id){
        if(ERASES.isEmpty())return null;
        for(var e:ERASES.values())if(e.target==id&&e.jumped()&&!(e.over()&&Float.isNaN(e.tornAt)))return e;
        return null;
    }
    /**
     * Call at the start of every client tick, before the player moves: the local player, whom time left somewhere and whose
     * belly its arm is about to go through, is given the velocity that keeps them there, and lifts them as it holds them up;
     * until the server's word lets go of them, or they die or ride. (2.240.0: one it is about to strike in the back, over
     * their first ticks; and the local player who strikes, to their place beside it.)
     */
    public static void drive(MinecraftClient mc){
        var p=mc.player;if(p!=null&&mc.world!=null&&!mc.isPaused())steps(p);
        var e=holds;if(e==null)return;
        if(p==null||mc.world==null){holds=null;return;}
        if(mc.isPaused())return;
        if(!p.isAlive()||p.hasVehicle()||p.getId()!=e.target||e.over()||p.getPos().squaredDistanceTo(e.spot)>16){letGo(mc);return;}
        // (where they are to be as this tick ends)
        var at=place(e,e.since(1));double k=e.back?share(e):1;
        p.setVelocity((at.x-p.getX())*k,(at.y-p.getY())*k,(at.z-p.getZ())*k);p.setSprinting(false);p.fallDistance=0;
    }
    /** How much of what is left of their way to their places the two of a blow into a back go this tick (0 to 1): all of it within SETTLES of the server's word. */
    private static double share(Erase e){return 1d/Math.max(1,Math.round(SETTLES*20)+1-(StandRush.ticks-e.toldAt));}
    /** The local player, who strikes a back: their keys are not theirs now, and they step to their place beside it as soon as the server has told it, turning to whom it holds. */
    private static void steps(PlayerEntity p){
        var e=own();if(e==null||!e.back||!localRooted()||!p.isAlive()||p.hasVehicle())return;
        double x=e.told?e.to.x-p.getX():0,z=e.told?e.to.z-p.getZ():0,k=e.told?share(e):0;if(x*x+z*z>16)k=0;
        p.setVelocity(x*k,p.getVelocity().y,z*k);p.setSprinting(false);
        // (in the shift lock their body goes by face)
        p.setYaw(p.getYaw()+MathHelper.clamp(MathHelper.wrapDegrees(e.lookYaw-p.getYaw()),-36,36));p.setHeadYaw(p.getYaw());
        p.setPitch(p.getPitch()+(e.lookPitch-p.getPitch())*.4f);
    }
    /** How far {@code en} is drawn from where the game has them this frame (null: no way), so that whom it holds is on its arm however their place comes over the line. */
    public static Vec3d offset(Entity en,float delta){
        if(ERASES.isEmpty()||en==null)return null;
        var e=holding(en.getId());if(e==null)return null;
        float u=e.since(delta);if(Float.isNaN(u))return null;
        var off=place(e,u).subtract(en.getLerpedPos(delta));
        if(e.back)off=off.multiply(smooth(e.seen(u)/SETTLES));
        if(!Float.isNaN(e.tornAt)){float k=1-smooth((u-e.tornAt)/.12f);if(k<=0)return null;off=off.multiply(k);}
        return off.lengthSquared()<1e-8||off.lengthSquared()>36?null:off;
    }
    /** How strongly it has {@code e}'s one {@code u} seconds after the jump: their body turned to where it is to face, from the jump until a moment after its arm is out (0 to 1). */
    private static float grip(Erase e,float u){
        if(Float.isNaN(u))return 0;
        // (one on their knees is turned as they are until they get up)
        if(e.back)return smooth(e.seen(u)/SETTLES)*(Float.isNaN(e.tornAt)?1:1-smooth((u-e.tornAt-CrimsonBackstab.RISES)/(CrimsonBackstab.UP-CrimsonBackstab.RISES)));
        return Float.isNaN(e.tornAt)?1:1-smooth((u-e.tornAt)/.35f);
    }
    /**
     * Turns whom it holds as it has them (after the renderer's turn to where they face, before they are drawn): their back to
     * it whichever way they look, and tipped about its arm, their chest thrown back as it goes through them and sinking
     * forward a little after.
     */
    public static void turn(Entity en,float delta,float bodyYaw,MatrixStack m){
        if(ERASES.isEmpty()||en==null)return;
        var e=holding(en.getId());if(e==null)return;
        float u=e.since(delta),grip=grip(e,u);if(grip<.001f)return;
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.wrapDegrees(bodyYaw-yaw(e,u))*grip));
        float tip=e.back?0:tip(e,u);if(Math.abs(tip)<.01f)return;
        double belly=CrimsonPunch.belly(en.getHeight());
        m.translate(0,belly,0);
        // (local +z is behind the body: a positive x turn tips the head back)
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-tip));
        m.translate(0,-belly,0);
    }
    /** How far forward their whole body is tipped about its arm (degrees; back: negative). */
    static float tip(Erase e,float u){
        if(Float.isNaN(e.stabbedAt)||u<e.stabbedAt)return 0;
        float v=u-e.stabbedAt,out=Float.isNaN(e.tornAt)?0:smooth((u-e.tornAt)/.3f);
        float k=-13*smooth(v/.05f)*(1-smooth((v-.1f)/.32f))+3*smooth((v-.18f)/.5f);
        float deep=CrimsonMoves.DEEPER-CrimsonMoves.STABS;
        if(Float.isNaN(e.tornAt)||e.tornAt-e.stabbedAt>deep)k+=-10*DiamondRushHits.bump(v,deep,.16f)+3*smooth((v-deep-.1f)/.6f);
        if(!Float.isNaN(e.tornAt))k-=9*DiamondRushHits.bump(u,e.tornAt,.12f);
        return k*(1-out);
    }
    /**
     * Their arms and legs (players and the training dummies, whose limbs are the motion rig's): flung back as its arm goes
     * through them; writhing on it, trembling; jerked again as it drives it further in, and hanging limp; yanked back with it
     * as it comes out, and doubled over.
     */
    public static MotionPose limbs(LivingEntity en,MotionPose pose,float delta){
        if(ERASES.isEmpty()||en==null)return pose;
        // (2.240.0) and those of one whose basic attack it is: their fist goes with its
        if(en instanceof PlayerEntity p){var mine=ERASES.get(p.getUuid());if(mine!=null&&mine.back&&!mine.undone&&!(mine.over()&&Float.isNaN(mine.stabbedAt)))pose=CrimsonBackstab.striker(into(mine,mine.since(delta)),pose);}
        var e=holding(en.getId());
        return e==null?pose:posed(e,e.since(delta),(en.age+delta)/20f,pose);
    }
    /** The same, {@code u} seconds after the jump, on a clock of their own ({@code time}, seconds). */
    static MotionPose posed(Erase e,float u,float time,MotionPose pose){
        if(Float.isNaN(e.stabbedAt))return pose;
        float v=u-e.stabbedAt;if(v<0)return pose;
        float w=Float.isNaN(e.tornAt)?-1:u-e.tornAt;
        if(e.back)return CrimsonBackstab.pose(v,w,time,pose);
        if(w>.75f)return pose;
        float deep=CrimsonMoves.DEEPER-CrimsonMoves.STABS;
        boolean driven=v>deep&&(w<0||v-w>deep);
        // hung up on it: writhing, and once it is driven further in, limp
        float sunk=smooth((v-.3f)/.9f);
        MotionPose hang=MotionPose.blend(writhing(time,1-.45f*sunk,sunk),limp(time),driven?smooth((v-deep-.12f)/.5f):0);
        // flung back as it goes through them, and again, less, as it is driven in
        float flung=smooth(v/.045f)*(1-smooth((v-.13f)/.3f));
        if(driven)flung=Math.max(flung,.7f*smooth((v-deep)/.05f)*(1-smooth((v-deep-.09f)/.28f)));
        MotionPose p=MotionPose.blend(hang,pierced(time),flung);
        if(w>=0){
            p=MotionPose.blend(p,torn(),smooth(w/.05f));
            p=MotionPose.blend(p,doubled(),smooth((w-.1f)/.18f));
            p=MotionPose.blend(p,pose,smooth((w-.36f)/.39f));
        }
        return MotionPose.blend(pose,p,smooth(v/.03f));
    }
    /** Its arm has just gone through them from behind: the belly thrust out, the chest and the head thrown back, the arms and the legs flung back. */
    static MotionPose pierced(float time){
        float f1=(float)Math.sin(time*41),f2=(float)Math.sin(time*53+1.1f);
        MotionPose p=new MotionPose();
        p.rot(HEAD,-20+2*f1,5,3);
        p.rot(BODY,-15,3,0);
        p.rot(RIGHT_ARM,42+3*f2,0,46+3*f1).rot(LEFT_ARM,36+3*f1,0,-52-3*f2);
        p.elbow[0]=-34;p.elbow[1]=-26;
        p.rot(RIGHT_LEG,24,3,6).rot(LEFT_LEG,13,-3,-5);
        p.knee[0]=38;p.knee[1]=26;
        return p;
    }
    /**
     * Up off their feet on it, their back against its shoulder: writhing ({@code strain}), the arms flung out and trembling at
     * their sides, the head sinking from thrown back to forward ({@code sunk}, 0 to 1), the legs kicking a little. Nothing of
     * theirs is before the fist sticking out of their belly, from whichever side it is seen: they clutched at it with both
     * hands until 2.235.0 was filmed through its user's eyes, and hid it.
     */
    static MotionPose writhing(float time,float strain,float sunk){
        float f1=(float)Math.sin(time*37),f2=(float)Math.sin(time*29+1.7f),a=(float)Math.sin(time*5.3f),b=(float)Math.sin(time*4.1f+1.2f);
        MotionPose p=new MotionPose();
        p.rot(HEAD,-8+27*sunk+4*b+2.5f*f1*strain,6*a,3*f2*strain);
        p.rot(BODY,-5+1.5f*b+.9f*f2*strain,1.2f*f1*strain,1.5f*a);
        p.rot(RIGHT_ARM,21-9*sunk+4*b*strain+2*f1*strain,0,30-14*sunk+1.8f*f2*strain).rot(LEFT_ARM,17-6*sunk-4*a*strain+2*f2*strain,0,-34+16*sunk-1.8f*f1*strain);
        p.elbow[0]=-26+6*sunk+3*f2*strain;p.elbow[1]=-21+4*sunk+3*f1*strain;
        p.rot(RIGHT_LEG,2+13*a*strain,2,4).rot(LEFT_LEG,8-11*a*strain,-2,-4);
        p.knee[0]=24+14*b*strain;p.knee[1]=18-12*b*strain;
        return p;
    }
    /** All strength gone: hung up on it, the head down, the arms and the legs straight down, swaying a little. */
    static MotionPose limp(float time){
        float a=(float)Math.sin(time*2.7f),b=(float)Math.sin(time*2.1f+.9f),f=(float)Math.sin(time*31)*(.5f+.5f*(float)Math.sin(time*3.3f));
        MotionPose p=new MotionPose();
        p.rot(HEAD,41+2.5f*b,3*a,5+2*a);
        p.rot(BODY,4+1.2f*b,1.5f*a,2);
        // (straight down whatever way they are bowed)
        p.rot(RIGHT_ARM,-2+3.5f*a+f,0,6+1.5f*b).rot(LEFT_ARM,1+3.5f*b-f,0,-7-1.5f*a);
        p.elbow[0]=-8-2*b;p.elbow[1]=-11-2*a;
        p.rot(RIGHT_LEG,2+2.5f*b,1,3).rot(LEFT_LEG,-4-2.5f*a,-1,-3);
        p.knee[0]=12+2*a;p.knee[1]=19+2*b;
        return p;
    }
    /** Its arm is being torn out behind them: the belly dragged back with it, the arms and the legs left ahead. */
    static MotionPose torn(){
        MotionPose p=new MotionPose();
        p.rot(HEAD,30,0,2);p.rot(BODY,30,0,2);
        p.rot(RIGHT_ARM,-84,0,14).rot(LEFT_ARM,-76,0,-16);
        p.elbow[0]=-14;p.elbow[1]=-20;
        p.rot(RIGHT_LEG,-34,2,4).rot(LEFT_LEG,-24,-2,-4);
        p.knee[0]=22;p.knee[1]=16;
        return p;
    }
    /** Down off it: doubled over, one hand on the hole, the knees giving. */
    static MotionPose doubled(){
        MotionPose p=new MotionPose();
        p.rot(HEAD,16,0,0);p.rot(BODY,30,0,4);
        p.rot(RIGHT_ARM,-13,-46,14).rot(LEFT_ARM,-20,0,-9);
        p.elbow[0]=-80;p.elbow[1]=-22;
        p.rot(RIGHT_LEG,-30,3,3).rot(LEFT_LEG,-8,-3,-3);
        p.knee[0]=44;p.knee[1]=36;p.bob=1.5f;
        return p;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /** How hard this client's camera shakes for these now (degrees, 0 if none; KagenoCamera): its user's and of whom it holds. */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null||ERASES.isEmpty())return 0;
        float most=0;
        for(var entry:ERASES.entrySet()){
            var e=entry.getValue();
            if(!entry.getKey().equals(mc.player.getUuid())&&e.target!=mc.player.getId())continue;
            float u=e.since(delta);if(Float.isNaN(u)||Float.isNaN(e.stabbedAt))continue;
            most=Math.max(most,(e.back?SHAKE_BACK:SHAKE_STAB)*DiamondRushHits.bump(u,e.stabbedAt,SHAKE_TAU));
            float deeper=deeper(e);
            if(e.back)most=Math.max(most,SHAKE_KNEES*DiamondRushHits.bump(u,e.stabbedAt+CrimsonBackstab.DOWN,SHAKE_TAU));
            if(Float.isNaN(e.tornAt)||e.tornAt>deeper)most=Math.max(most,SHAKE_DEEPER*DiamondRushHits.bump(u,deeper,SHAKE_TAU));
            if(!Float.isNaN(e.tornAt))most=Math.max(most,SHAKE_TEAR*DiamondRushHits.bump(u,e.tornAt,SHAKE_TAU));
        }
        return most;
    }

    /** How far on its way back behind its user their camera is {@code u} seconds after the jump (0 to 1). */
    private static float back(Erase e,float u){float from=e.released();return Float.isNaN(from)?0:smooth((u-from-VIEW_STAYS)/VIEW_BACK);}
    /** The one the local player's camera has a place for: the blow into their own back, or theirs (null: none). */
    private static Erase viewed(float delta){
        var p=MinecraftClient.getInstance().player;if(p==null)return null;
        for(var e:ERASES.values())if(e.back&&e.target==p.getId()&&!Float.isNaN(e.viewAt)&&(!Float.isNaN(e.viewYaw)||beside(e,e.since(delta))>0))return e;
        return placed();
    }
    /** The local player's own, or (2.242.0) the place their T gave them behind whoever struck into it (CrimsonCounter: seen as this one's), if that is the newer. */
    private static Erase placed(){var e=own();var counter=CrimsonCounter.view(e==null?Float.MAX_VALUE:e.age(0));return counter==null?e:counter;}
    /** (a blow into a back) How much lower than the local player's eyes their camera looks from (blocks). */
    public static double cameraLow(float delta){
        var e=viewed(delta);return e==null||!e.back||e.viewShoulder==0?0:ROUND_LOW*beside(e,e.since(delta));
    }
    /** How far to the right of the local player their camera stands ({@code base}: without this). */
    public static double cameraShoulder(double base,float delta){
        var e=viewed(delta);if(e==null||!e.jumped()||e.viewShoulder==0)return base;
        return base+(e.viewShoulder-base)*beside(e,e.since(delta));
    }
    /** How far back from the local player their camera stands ({@code base}: without this). */
    public static double cameraDistance(double base,float delta){
        var e=viewed(delta);if(e==null||!e.jumped()||e.viewShoulder==0||base<=e.viewNear)return base;
        return base+(e.viewNear-base)*beside(e,e.since(delta));
    }
    /** How much of its place beside whom it holds their camera has {@code u} seconds after the jump (0 to 1). */
    private static float beside(Erase e,float u){
        float k=1-back(e,u);if(!e.back)return k;
        if(Float.isNaN(e.viewAt))return 0;
        k*=smooth((u-e.viewAt)/VIEW_ROUND);return Float.isNaN(e.viewLeft)?k:k*(1-smooth((u-e.viewLeft)/VIEW_LET));
    }
    /** Which way the local player's camera, looking {@code yaw} now, is to look this frame: onto whom it held, once its arm is out of them (NaN: as it does; for good once its user has turned it themselves). */
    public static float cameraTurn(float yaw,float delta){
        var e=viewed(delta);if(e==null||Float.isNaN(e.viewYaw))return Float.NaN;
        if(e.back)return round(e,yaw,delta);
        if(Math.abs(MathHelper.wrapDegrees(yaw-e.viewYaw))>.05f){e.viewYaw=Float.NaN;return Float.NaN;}
        float k=back(e,e.since(delta));if(k<=0)return Float.NaN;
        float at=MathHelper.wrapDegrees(e.viewFrom+MathHelper.wrapDegrees(e.lookYaw-e.viewFrom)*k);
        e.viewYaw=k<1?at:Float.NaN;return at;
    }
    /** (the blow into a back) The way that camera is to look {@code u} seconds on, whatever they turn it themselves: {yaw, pitch}. */
    static float[] planned(Erase e,float u){
        float there=smooth((u-e.viewAt)/VIEW_ROUND),to=Float.isNaN(e.viewTo)?e.lookYaw:e.viewTo;
        return new float[]{e.viewBase+MathHelper.wrapDegrees(e.viewFrom-e.viewBase)*there+MathHelper.wrapDegrees(to-e.viewFrom)*back(e,u),e.viewBasePitch+(e.viewPitch-e.viewBasePitch)*there};
    }
    /**
     * (the blow into a back) The camera goes round to the side as it strikes, and behind them again once its arm is out:
     * this frame's part of that way is put on top of however they turn it themselves, a little; far, and it is theirs.
     */
    private static float round(Erase e,float yaw,float delta){
        var c=BotandCamera.STATE;float u=e.since(delta);long frame=CrimsonPunch.frames();
        float[] way=planned(e,u);float plan=way[0],down=way[1];
        // (not in the frames since it last went on: the first person, a cutscene)
        boolean on=frame-e.viewFrame<=2;e.viewFrame=frame;
        if(on){
            e.viewOff+=MathHelper.wrapDegrees(yaw-e.viewYaw);e.viewOffPitch+=c.pitch-e.viewLooks;
            if(Math.hypot(e.viewOff,e.viewOffPitch)>VIEW_TAKEN){e.viewLeft=u;e.viewYaw=Float.NaN;return Float.NaN;}
            yaw=MathHelper.wrapDegrees(yaw+plan-e.viewPlan);c.pitch=MathHelper.clamp(c.pitch+down-e.viewPlanPitch,-80,80);
        }
        e.viewPlan=plan;e.viewPlanPitch=down;e.viewLooks=c.pitch;e.viewYaw=back(e,u)<1?yaw:Float.NaN;
        return on?yaw:Float.NaN;
    }
    /** The local player's body, which the shift lock has just turned to the camera's way: held looking at whom it holds, and turning to that way once its arm is out of them. */
    public static void face(PlayerEntity p,float delta){
        var e=placed();if(e==null||!e.jumped()||e.undone||e.to.equals(e.from)&&!e.back)return;
        float from=e.released(),k=Float.isNaN(from)?1:1-smooth((e.since(delta)-from)/FACES);if(e.back)k*=smooth(e.seen(e.since(delta))/SETTLES);if(k<=0)return;
        float yaw=MathHelper.wrapDegrees(p.getYaw()+MathHelper.wrapDegrees(e.lookYaw-p.getYaw())*k);
        p.setYaw(yaw);p.setHeadYaw(yaw);p.setPitch(p.getPitch()+(e.lookPitch-p.getPitch())*k);
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    public static Erase of(UUID id){return ERASES.get(id);}
    static Map<UUID,Erase> all(){return ERASES;}
    private static Erase own(){var p=MinecraftClient.getInstance().player;return p==null?null:ERASES.get(p.getUuid());}
    /** Whether the local player's is on, from the time beginning to go until they are free again: they do nothing else (CombatClient.actionLocked). (2.242.0) Or their T, or the second after it has failed. */
    public static boolean localErasing(){var e=own();return e!=null&&!e.over()&&!e.undone||CrimsonCounter.localOn()||CrimsonCounter.localFailing();}
    /** Whether it roots the local player where they stand now (from the jump until its arm is out). (2.242.0) Or their T does, from its press on. */
    public static boolean localRooted(){var e=own();return e!=null&&!e.over()&&!e.undone&&e.jumped()&&Float.isNaN(e.tornAt)||CrimsonCounter.localOn();}
    /** Whether the local player is on its arm, or about to be: their keys do nothing. (2.242.0) Or they struck into a T, and its hand is on its way down on them. */
    public static boolean localHeld(){return holds!=null||CrimsonCounter.localHeld();}
    /** Whether the local player's own feet are not theirs to move now: its user behind whom it holds, or the one it holds (BotandCamera.input). (2.242.0) Or one lying where a T threw them. */
    public static boolean movementLocked(){return localRooted()||localHeld()||CrimsonCounter.localDown();}
    /** For the checks: this player's as "age,since the jump,stabbed,torn,over,target,what they did", or null. */
    public static String describe(UUID id,float delta){
        var e=ERASES.get(id);if(e==null)return null;
        return String.format(java.util.Locale.ROOT,"%.2f,%.2f,%.2f,%.2f,%.2f,%d,%d",e.age(delta),e.since(delta),e.stabbedAt,e.tornAt,e.overAt,e.target,e.act);
    }

    // ───────────────────────────── R held ─────────────────────────────

    /** Whom the local player looks at, as this client sees them (the server's KingCrimsonErase.looked, as they stand here now), or null. */
    static LivingEntity looked(MinecraftClient mc){
        var p=mc.player;if(p==null||mc.world==null)return null;
        Vec3d eye=p.getEyePos(),l=p.getRotationVec(1);LivingEntity best=null;double least=Double.MAX_VALUE;
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new Box(eye,eye).expand(KingCrimsonRules.ERASE_REACH+2),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity)&&!(e instanceof dev.sangwoo.celestialfall.stand.GoldTreeEntity)&&!(e instanceof dev.sangwoo.celestialfall.stand.GoldFlyEntity)
            &&!(e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q)))){
            Vec3d at=e.getPos();
            double off=KingCrimsonRules.chooses(KingCrimsonRules.looks(eye.x,eye.y,eye.z,l.x,l.y,l.z,at.x,at.y,at.y+e.getHeight(),at.z,e.getWidth()*.5),Math.hypot(at.x-eye.x,at.z-eye.z));
            if(Double.isNaN(off)||off>=least||!p.canSee(e))continue;
            least=off;best=e;
        }
        return best;
    }
    /** R held here long enough: the time begins to go at once if it may and there is someone for it (the cooldown's edge left to the server). What it did (CastPrediction). */
    static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();
        var e=CrimsonPunch.free(mc)?looked(mc):null;
        int did=CrimsonPunch.PREDICTION.press(now,e!=null,GoldCasts.ready(CrimsonPunch.ready(id)));
        if(GoldCasts.started(did)){
            changed(mc);CrimsonCombo.yields();
            var old=ERASES.get(id);if(old!=null&&old.time!=null)old.time.fade();
            var n=new Erase(now,0,StandRush.ticks,(int)(now*31+id.getLeastSignificantBits()));
            n.here=n.pictured=true;n.pressedAt=now;n.target=e.getId();n.height=e.getHeight();n.spot=e.getPos();n.from=n.to=pl.getPos();n.yaw=e.getBodyYaw();
            ERASES.put(id,n);begun(id,n);
        }
        return did;
    }
    // ───────────────────────────── the basic attack into a brand on a back (2.240.0) ─────────────────────────────

    /** The way {@code e}'s body faces (KingCrimsonErase's). */
    private static float faces(LivingEntity e){return MathHelper.wrapDegrees(e instanceof PlayerEntity||e instanceof dev.sangwoo.celestialfall.training.TrainingDummyEntity?e.getYaw():e.getBodyYaw());}
    /**
     * Whom a basic attack of the local player's, looking {@code looks} (degrees), now goes into the back of, as this client
     * sees them (the server's KingCrimsonErase.strike): of those their Epitaph has caught, the nearest whose back is to them;
     * null: it is a blow like any other.
     */
    static LivingEntity aimed(MinecraftClient mc,float looks){
        var s=CrimsonEpitaph.own();var p=mc.player;
        if(s==null||!s.on()||p==null||mc.world==null||!CrimsonPunch.free(mc)||!EngineClient.canEngine()||CrimsonClone.localAway())return null;
        LivingEntity best=null;double least=Double.MAX_VALUE;
        for(int id:s.ids()){
            if(!(mc.world.getEntityById(id) instanceof LivingEntity e)||!e.isAlive()||e.hasVehicle()||holding(id)!=null)continue;
            double x=e.getX()-p.getX(),z=e.getZ()-p.getZ(),far=x*x+z*z;
            if(far>=least||!KingCrimsonRules.strikesBack(x,e.getY()-p.getY(),z,e.getWidth()*.5,faces(e),looks,0)||!p.canSee(e))continue;
            least=far;best=e;
        }
        return best;
    }
    /** The local player's basic attack ((2.244.0) CrimsonCombo.ask, which has turned them to what it is aimed at): into the back of one their Epitaph has caught, King Crimson goes at that back at once, and the server is asked. Returns whether it was one. */
    public static boolean strike(){
        var mc=MinecraftClient.getInstance();var p=mc.player;if(p==null||mc.world==null||!CrimsonEpitaph.localForesees())return false;
        changed(mc);
        var them=aimed(mc,p.getYaw());if(them==null)return false;
        long now=mc.world.getTime();UUID id=p.getUuid();
        int did=BACK_STRIKE.press(now,true);CrimsonCombo.yields();
        var old=ERASES.get(id);if(old!=null&&old.time!=null)old.time.fade();
        var e=new Erase(now,0,StandRush.ticks,(int)(now*31+id.getLeastSignificantBits()));
        e.back=e.here=true;e.jumpAt=0;e.pressedAt=now;e.target=them.getId();e.height=them.getHeight();e.spot=them.getPos();e.yaw=faces(them);
        e.from=e.to=p.getPos();e.fromYaw=e.lookYaw=p.getYaw();e.lookPitch=p.getPitch();
        leaves(id,e);ERASES.put(id,e);begun(id,e);
        return EngineClient.skill(BACK_STRIKE,dev.sangwoo.celestialfall.engine.SkillKeys.BACK,dev.sangwoo.celestialfall.engine.SkillKeys.TAP,java.nio.ByteBuffer.allocate(4).putInt(them.getId()).array(),did);
    }
    /** One predicted here that the server never began ({@code start}: its press's tick here; {@code back}: a blow into a back, not R held): it is let go of. */
    static void undo(long start,boolean back){
        var e=own();
        if(e==null||e.back!=back||!e.here||e.pressedAt!=start||e.serverStart!=Long.MIN_VALUE)return;
        e.undone=true;if(!e.over())e.overAt=e.age(0);
        if(e.time!=null)e.time.fade();
    }
}
