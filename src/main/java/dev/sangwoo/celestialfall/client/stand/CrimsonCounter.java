package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.HitStunClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.client.engine.TimeSkips;
import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.combat.OrbitCameraState;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.KingCrimsonCounter;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.CHOPS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.COUNTER;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.COUNTER_CHOP;
import static dev.sangwoo.celestialfall.client.stand.CrimsonPunch.smooth;
import static dev.sangwoo.celestialfall.combat.MotionPose.*;

/**
 * King Crimson's T as it is seen and heard (2.242.0), the counter foreseen (stand/KingCrimsonCounter has what it does and the
 * user's words for it):
 * <ul>
 * <li>pressed, the Epitaph is out on its user's brow at once, burning (CrimsonBrow, {@link #brow}); they stand where they are,
 * their head bowed under it, one hand held out low, and King Crimson has its fist to its own brow. A square on the ground
 * closes in round them as the time for it runs out (CrimsonCounterFx).</li>
 * <li>A blow is caught: the painting the user sent closes over two screens, its user's and that of whoever struck ("둘 다",
 * CrimsonEraseHud.caught), and is torn open as time jumps.</li>
 * <li>Behind it its user has gone to stand behind them, King Crimson between the two; the user's camera has the place to one
 * side that R held gives it (CrimsonErase.view), and that of whoever struck one before them to a side, until they get up
 * ({@link #aside}).</li>
 * <li>(2.243.0: "뒤로 이동하고 좀 나중에 내려찍자 저거 화면이 가려서 잘 안보임") Only once the painting is all gone does it strike: its arm goes
 * up over them, it rises with it and waits there trembling, whoever struck begins to look round ({@link #turning}); then
 * its hand comes down with all of it, stops for a moment on the nape of their neck, and they are thrown on their face
 * ({@link #fallen}, {@link #turn}), lie there, and are up as they can do something again; a blow that finds them lying has
 * them on their feet at once.</li>
 * <li>No blow: all of it falls apart, and its user stands there dazed ("1초 80% 둔화에 스킬 사용 못 함", "가드 대시도 안되게", "평타도").</li>
 * </ul>
 * All of it is a function of its own clock ({@link Counter#age}), 20 ticks a second with the parts between, so that it moves
 * on every frame drawn.
 */
public final class CrimsonCounter {
    /** Seconds: how long it foresees; when time jumps after a blow is caught; how long whoever struck can do nothing once its hand is down on them; how long its user can do nothing once it has failed. */
    static final float WINDOW=KingCrimsonRules.COUNTER_WINDOW/20f,JUMPS=KingCrimsonRules.COUNTER_JUMP/20f,DOWN=KingCrimsonRules.COUNTER_DOWN/20f,FAILING=KingCrimsonRules.COUNTER_FAIL/20f;
    /** Its stances over the stand's own come in within TAKES, fall apart within FALLS (it failed); its hand let be on its way down, they are gone within CUT, and it is back at its user's shoulder within CUT_BACK (seconds). */
    static final float TAKES=.12f,FALLS=.3f,CUT=.2f,CUT_BACK=.35f;
    /** Its hand down, it is on its way back to its user's shoulder from and to so long after the jump (CrimsonMoves.COUNTER_CHOP's track; its user is free COUNTER_FREE ticks after the blow, and may have it do something else then). */
    static final float BACK_FROM=CHOPS+.32f,BACK=CHOPS+.495f;
    /**
     * Until the server's word that its hand is down its track goes by a little slower ({@code PACE}) from {@code SLOWS} on, so
     * that its hand is well on its way down as the word comes, and waits just over them ({@code WAITS} before it lands); then
     * it is down within {@code CATCHES} seconds.
     */
    static final float SLOWS=.4f,PACE=.895f,WAITS=.03f,CATCHES=.04f;
    /** Where on them its hand comes down: how high (of their height), how far behind the middle of them (of their width); and (2.243.0) as it goes on through them, how far on down it goes after it and how far on ahead (blocks). */
    static final float NAPE=.8f,BEHIND=.2f,PRESSES=.42f,STEPS=.5f;
    /** (2.243.0) As its arm goes up over them it rises and draws back so far (blocks): it comes down with its hand. */
    static final float RISE=.3f,DRAWN=.2f;
    /**
     * Whoever it strikes, seconds after its hand comes down: (2.243.0) all of it stops for a moment ({@code STOPS}); they are on
     * the ground; they begin to get up; they are up. How high off the ground the middle of one lying is (of their width:
     * neither their face nor their chest is in it), and how far one as wide as they are tall is tipped (degrees: a beast on its
     * feet does not lie on its nose).
     */
    static final float STOPS=.1f,FALL=.27f,RISES=.7f,UP=1.02f,LIES=.31f,SAGS=26;
    /** One struck again lying there is on their feet within so long (seconds); so far from where they lay (blocks), something else has them. */
    static final float RAISED=.1f;static final double AWAY=.9;
    /** How hard it shakes the camera of its user and of whoever struck it (degrees): the blow caught, its hand on them, (2.243.0) all of it going on through them, their body on the ground; how fast that dies away. */
    static final float SHAKE_CAUGHT=.6f,SHAKE_TOUCH=.8f,SHAKE_CHOP=1.9f,SHAKE_GROUND=1.5f,SHAKE_TAU=.1f;
    /**
     * (2.243.0, the user: "저거 화면이 가려서 잘 안보임") Its user's camera from the jump on, as CrimsonErase.VIEWS (the ways it may look,
     * how far to its user's right it stands; how near them it comes, and past them): a little further off than for R, so
     * that its hand raised high over them is seen whole and beside what the screen shows in its corners, and the ground it
     * cleaves before them as well.
     */
    static final float[][] VIEWS={{-84,.7f},{80,-1.5f},{-55,.95f},{-25,.9f},{0,.9f}};static final double VIEW_NEAR=4.9,VIEW_PAST=4.3;
    /** Its user's camera stays to one side so long after its hand came down (seconds; its user is free soon after): until whoever it struck has met the ground. */
    static final float VIEW_STAYS=.27f;
    /**
     * The camera of whoever struck, from the jump on (the third person's; straight behind them it saw nothing but the backs of
     * King Crimson and its user): the ways it may look (degrees from the way they face, to the right), the first with room for
     * it; how far it is from what it is on, which is how far ahead of them (blocks): where they are thrown on their face; how
     * far down it looks (degrees), how much lower than their eyes it is (blocks). It is behind them again, looking the way they
     * have turned it meanwhile, from so long after its hand came down on, within so long (seconds): as they are up.
     */
    static final float[] ASIDE={116,-116,72,-72,28,0};static final double ASIDE_OFF=4.1,ASIDE_AHEAD=.35,ASIDE_LOW=.45;
    static final float ASIDE_DOWN=12,ASIDE_STAYS=.48f,ASIDE_BACK=.54f;
    /** How long it waits for a word of the server's past when it was due before it is given up (seconds). */
    static final float LOST=2;
    /** The phantom left where the stand stood as time jumped: how long until it has crumbled, how strong it is at first. */
    private static final float LEFT_LASTS=CrimsonErase.LEFT_LASTS,LEFT=CrimsonErase.LEFT;

    /** One as this client knows it. */
    public static final class Counter {
        public final long start;final long serverAge,received;final int seed;
        /** Whoever struck (entity id, -1 no one yet), how tall and wide they are (blocks). */
        int target=-1;float height=1.8f,width=.6f;
        /** Where they are from the jump on and the way they face; where its user stood and faced until then, where they are from then on and the way they look from there. */
        Vec3d spot=Vec3d.ZERO,from=Vec3d.ZERO,to=Vec3d.ZERO;float yaw,fromYaw,lookYaw,lookPitch;
        /** On its clock (seconds; NaN: not yet): the blow caught, time jumped, its hand down on them, it was over; and they were struck again lying there. */
        float caughtAt=Float.NaN,jumpAt=Float.NaN,struckAt=Float.NaN,overAt=Float.NaN,raisedAt=Float.NaN;
        /** How it was over (KingCrimsonCounter's), whether it had failed, and whether it was taken back here (the server never began it). */
        int how;boolean failed,undone;
        /** The world's tick its hand came down here; how far back their feet slide as they fall, for want of room ahead (blocks). */
        long struckTick;float slide;
        /** This client's screen shows the time of the blow being erased (its user's, and that of whoever struck). */
        boolean pictured;
        /** The stand as it was last drawn before the jump: where, facing, and its look (null: it was not). */
        Vec3d leftAt;float leftYaw;KingCrimsonLook left;
        /** The stand as it was last drawn: its feet, the way it faces, its size; its right fist's knuckles and its shoulder; and the frame they were set in. */
        Vec3d at,fist,shoulder;float facing,scale=1;long frame=-1;
        /** (2.243.0) Once its hand is down: the way its knuckles and the point of the edge on it came; the cut they left, on down to the ground; the ground it cleaves (each kept from then on). */
        Vec3d[][] swing;Vec3d[] cut,cleft;boolean cloven;
        /** Seconds of the stand's going home erased (its hand went through another King Crimson's clone: TimeSkips). */
        float erased;
        /** The place its user's camera has from the jump on (CrimsonErase has the ways of it; null: none). */
        CrimsonErase.Erase view;
        /** The one that of whoever struck has, the local player's (NaN: none): how far it is turned from how they have it (degrees), how far down it looks, how far to their right and how far back from them it stands (blocks). */
        float asideTurn=Float.NaN,asideDown;double asideRight,asideNear;
        /** Heard here. */
        StandAttack.Heavy time,blow;boolean timed,aired,blown,landed;
        /** Drawn here as its user's key went down (the local player's): its press's tick here, the server's start once told (MIN_VALUE: not yet). */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE;
        boolean is(long s){return start==s||serverStart==s;}
        Counter(long start,long serverAge,long received,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.seed=seed;}
        /** Seconds on its clock this frame, from the press on. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        public boolean caught(){return !Float.isNaN(caughtAt);}
        public boolean jumped(){return !Float.isNaN(jumpAt);}
        public boolean struck(){return !Float.isNaN(struckAt);}
        public boolean over(){return !Float.isNaN(overAt);}
        /** It foresees: no blow has come yet, and it is not over. */
        public boolean foresees(){return !caught()&&!over();}
        /** Its hand was let be on its way down: whoever struck was gone, or no harm reached them. */
        boolean letBe(){return jumped()&&over()&&!struck();}
        /** Seconds since the jump, {@code t} on its clock (NaN: time has not jumped). */
        float since(float t){return t-jumpAt;}
        public int seed(){return seed;}
    }
    private static final Map<UUID,Counter> COUNTERS=new HashMap<>();
    private static final Map<UUID,Long> RESTS_UNTIL=new HashMap<>();
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("king_crimson_t",CrimsonCounter::undo));
    /** The one that has the local player where they struck from, until its hand is down on them. */
    private static Counter holds;
    private static Object world;private static boolean heldT;private static CrimsonPuppet phantom;
    private CrimsonCounter(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(KingCrimsonCounter.EVENT,(mc,handler,b,response)->{
            var w=new Word();w.type=b.readUnsignedByte();w.how=b.readUnsignedByte();
            UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            w.now=b.readLong();w.start=b.readLong();w.caught=b.readLong();w.jumped=b.readLong();w.struck=b.readLong();w.ready=b.readLong();w.target=b.readInt();
            w.spot=vec(b);w.yaw=b.readFloat();w.from=vec(b);w.fromYaw=b.readFloat();w.to=vec(b);w.lookYaw=b.readFloat();w.lookPitch=b.readFloat();
            if(!finite(w.spot)||!finite(w.from)||!finite(w.to)||!Float.isFinite(w.yaw)||!Float.isFinite(w.fromYaw)||!Float.isFinite(w.lookYaw)||!Float.isFinite(w.lookPitch))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);event(mc,user,w);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear(mc);world=null;}));
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonCounter::tick);
    }
    private static Vec3d vec(net.minecraft.network.PacketByteBuf b){return new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());}
    private static boolean finite(Vec3d v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    /** The server's word of one: all there is to know of it (KingCrimsonCounter.send). */
    private static final class Word {int type,how,target;long now,start,caught,jumped,struck,ready;Vec3d spot,from,to;float yaw,fromYaw,lookYaw,lookPitch;}
    private static void clear(MinecraftClient mc){
        for(var c:COUNTERS.values())if(c.time!=null)mc.getSoundManager().stop(c.time);
        COUNTERS.clear();RESTS_UNTIL.clear();PREDICTION.clear();holds=null;phantom=null;heldT=false;
    }
    /** Another world than what is kept here was of: all of it is let go. */
    private static void changed(MinecraftClient mc){if(world==mc.world)return;clear(mc);world=mc.world;}
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id);}

    // ───────────────────────────── the server's word ─────────────────────────────

    private static void event(MinecraftClient mc,UUID id,Word w){
        RESTS_UNTIL.put(id,w.ready);
        var c=COUNTERS.get(id);
        if(w.type==KingCrimsonCounter.BEGUN&&own(mc,id)){
            // the local player's, begun here as the key went down: the one drawn here knows the server's start now
            long here=PREDICTION.began(w.start,mc.world.getTime());
            if(here==CastPrediction.NONE)PREDICTION.took(w.start,mc.world.getTime());
            else if(c!=null&&c.here&&c.pressedAt==here){c.serverStart=w.start;c.undone=false;c.overAt=Float.NaN;tell(mc,id,c,w);return;}
        }
        if(c==null||!c.is(w.start)){
            // (first heard of as it ends: there is nothing of it left to see)
            if(w.type==KingCrimsonCounter.OVER||w.type==KingCrimsonCounter.FAILED)return;
            if(c!=null)silence(c);
            c=new Counter(w.start,w.now-w.start,StandRush.ticks,(int)(w.start*31+id.getLeastSignificantBits()));
            COUNTERS.put(id,c);begun(id,c);
        }
        tell(mc,id,c,w);
    }
    /**
     * One begins to be drawn; time can be erased out of what is left of it once its hand has met no one (another King
     * Crimson's clone, which it goes through as through air: TimeSkips): the stand's way home.
     */
    private static void begun(UUID id,Counter c){
        TimeSkips.motion(id,Math.round(CUT_BACK*20),()->COUNTERS.get(id)!=c||c.undone||!c.letBe()?-1:Math.round((c.age(0)-c.overAt+c.erased)*20),n->c.erased+=n/20f);
    }
    /** What a word tells of {@code c} that was not known here yet: as this client hears of it; what came before it, as long ago as it was. */
    private static void tell(MinecraftClient mc,UUID id,Counter c,Word w){
        c.target=w.target;c.spot=w.spot;c.yaw=w.yaw;c.from=w.from;c.fromYaw=w.fromYaw;c.to=w.to;c.lookYaw=w.lookYaw;c.lookPitch=w.lookPitch;
        if(mc.world.getEntityById(c.target) instanceof LivingEntity l){c.height=l.getHeight();c.width=l.getWidth();}
        float now=c.age(0);boolean theirs=mc.player!=null&&mc.player.getId()==c.target;
        if(w.caught!=KingCrimsonCounter.NEVER&&!c.caught()){
            boolean fresh=w.type==KingCrimsonCounter.CAUGHT;
            c.caughtAt=now-(fresh?0:(w.now-w.caught)/20f);
            c.pictured=fresh&&(theirs||own(mc,id));
        }
        if(w.jumped!=KingCrimsonCounter.NEVER&&!c.jumped()){
            boolean fresh=w.type==KingCrimsonCounter.JUMPED;
            c.jumpAt=now-(fresh?0:(w.now-w.jumped)/20f);
            if(fresh)jumped(mc,id,c);
            if(theirs&&w.struck==KingCrimsonCounter.NEVER)holds=c;
        }
        if(w.struck!=KingCrimsonCounter.NEVER&&!c.struck()&&c.jumped()){
            boolean fresh=w.type==KingCrimsonCounter.STRUCK;
            c.struckAt=fresh?now:c.jumpAt+(w.struck-w.jumped)/20f;c.struckTick=mc.world.getTime();c.slide=room(mc,c);
            if(!fresh)c.landed=true;
            if(c.view!=null)c.view.tornAt=c.since(c.struckAt)+VIEW_STAYS;
            if(holds==c)letGo(mc);
        }
        if((w.type==KingCrimsonCounter.OVER||w.type==KingCrimsonCounter.FAILED)&&!c.over()){
            c.how=w.how;c.failed=w.type==KingCrimsonCounter.FAILED;ends(mc,c,now);
        }
    }
    private static void ends(MinecraftClient mc,Counter c,float at){
        c.overAt=at;if(holds==c)letGo(mc);
        if(c.view!=null&&!c.struck())c.view.overAt=at;
        if(!c.jumped()&&c.time!=null)c.time.fade();
        if(!c.struck()&&c.blow!=null)c.blow.fade();
    }
    private static void silence(Counter c){if(c.time!=null)c.time.fade();if(c.blow!=null)c.blow.fade();}
    /** Time has jumped here: a phantom is left where the stand was; its user and whoever struck are where it left them from this frame on, and its user looks at them. */
    private static void jumped(MinecraftClient mc,UUID id,Counter c){
        var shown=CrimsonPresence.shown(id);var body=CrimsonPresence.lastDrawn(id);
        if(shown!=null&&body!=null){c.left=new KingCrimsonLook();c.left.set(shown);c.leftAt=body.at();c.leftYaw=body.yaw();}
        var user=mc.world.getPlayerByUuid(id);
        if(user!=null&&!c.to.equals(c.from)){
            if(user!=mc.player)CrimsonErase.put(user,c.to,c.lookYaw,c.lookPitch,true);
            else{
                // (the game has put its own player there; the camera has its own way of looking)
                user.setBodyYaw(c.lookYaw);user.prevBodyYaw=c.lookYaw;user.setHeadYaw(c.lookYaw);user.prevHeadYaw=c.lookYaw;
                var e=new CrimsonErase.Erase(c.start,c.serverAge,c.received,c.seed);
                e.target=c.target;e.height=c.height;e.spot=c.spot;e.yaw=c.yaw;e.from=c.from;e.fromYaw=c.fromYaw;e.to=c.to;e.lookYaw=c.lookYaw;e.lookPitch=c.lookPitch;e.jumpAt=c.jumpAt;
                c.view=e;CrimsonErase.view(e,user,VIEWS,VIEW_NEAR,VIEW_PAST);
            }
        }
        if(mc.world.getEntityById(c.target) instanceof LivingEntity l){
            if(l!=mc.player)CrimsonErase.put(l,c.spot,c.yaw,l.getPitch(),false);
            else{l.setBodyYaw(c.yaw);l.prevBodyYaw=c.yaw;turnAside(mc.player,c);}
        }
    }
    /** The local player's camera, who struck, has the first of its places beside them with room for it. */
    private static void turnAside(PlayerEntity p,Counter c){
        var s=BotandCamera.STATE;if(s.firstPerson())return;
        boolean stand=p instanceof dev.sangwoo.celestialfall.stand.StandHolder h&&h.botand$isStandOut();
        Vec3d eye=c.spot.add(0,p.getStandingEyeHeight()-ASIDE_LOW,0);double most=-1;
        for(float each:ASIDE){
            float yaw=MathHelper.wrapDegrees(c.yaw+each*sideOf(c,stand));double[] at=aside(c.yaw,yaw);
            double clear=BotandCamera.clear(eye,yaw,ASIDE_DOWN,at[0],Math.min(s.distance,at[1]));
            if(clear>most+1e-3){most=clear;c.asideTurn=MathHelper.wrapDegrees(yaw-s.yaw);c.asideDown=ASIDE_DOWN-s.pitch;c.asideRight=at[0];c.asideNear=at[1];}
            if(clear>=CrimsonErase.VIEW_CLEAR)break;
        }
        s.collisionDistance=s.distance;
    }
    /** Which side of them that camera is on first (1: their left, -1: their right): the one its user is on, so that King Crimson is not before its user; a stand of their own ({@code stand}), behind their right shoulder, has it on their left. */
    static float sideOf(Counter c,boolean stand){
        if(stand)return 1;
        Vec3d f=Vec3d.fromPolar(0,c.yaw);return (c.to.x-c.spot.x)*-f.z+(c.to.z-c.spot.z)*f.x>0?-1:1;
    }
    /** Where it stands from one who faces {@code facing} for it to look {@code yaw}: {how far to their right, how far back from them}. */
    static double[] aside(float facing,float yaw){
        Vec3d on=Vec3d.fromPolar(0,facing).multiply(ASIDE_AHEAD),l=Vec3d.fromPolar(0,yaw);
        return new double[]{on.x*-l.z+on.z*l.x,(ASIDE_OFF-on.x*l.x-on.z*l.z)/Math.cos(Math.toRadians(ASIDE_DOWN))};
    }
    /** How much of that place it has {@code t} seconds on its clock (0 to 1): all of it as time jumps, under the painting. */
    static float beside(Counter c,float t){
        if(Float.isNaN(c.asideTurn)||!c.jumped()||t<c.jumpAt)return 0;
        float from=c.struck()?c.struckAt+ASIDE_STAYS:c.overAt;
        return Float.isNaN(from)?1:1-smooth((t-from)/ASIDE_BACK);
    }
    /** The local player's camera this frame, if they struck into one that has them (BotandCamera.pose): which way it looks, how far back and to their right it stands, how much lower than their eyes (blocks). */
    public record Aside(OrbitCameraState look,double length,double right,double low){}
    /** The camera of the local player, {@code s} as they have it, {@code length} back from them and {@code right} to their right: beside them, if they struck into one that has them now (null: as it is). */
    public static Aside aside(OrbitCameraState s,double length,double right,float delta){
        var p=MinecraftClient.getInstance().player;if(p==null||COUNTERS.isEmpty())return null;
        for(var c:COUNTERS.values()){
            if(c.target!=p.getId())continue;float k=beside(c,c.age(delta));if(k<=0)continue;
            var look=new OrbitCameraState();look.yaw=s.yaw+c.asideTurn*k;look.pitch=MathHelper.clamp(s.pitch+c.asideDown*k,-80,80);
            return new Aside(look,length<=c.asideNear?length:length+(c.asideNear-length)*k,right+(c.asideRight-right)*k,ASIDE_LOW*k);
        }
        return null;
    }
    /** How far back their feet have to slide for there to be room for them ahead, on their face (blocks). */
    private static float room(MinecraftClient mc,Counter c){
        if(!(mc.world.getEntityById(c.target) instanceof LivingEntity e)||flat(e.getWidth(),e.getHeight())<60)return 0;
        Vec3d f=Vec3d.fromPolar(0,c.yaw),a=c.spot.add(0,.3,0),b=a.add(f.multiply(c.height+.15));
        var hit=mc.world.raycast(new RaycastContext(a,b,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,e));
        return hit.getType()==HitResult.Type.MISS?0:(float)MathHelper.clamp(c.height+.15-hit.getPos().distanceTo(a),0,c.height*.6);
    }
    private static void letGo(MinecraftClient mc){
        holds=null;var p=mc.player;if(p!=null)p.setVelocity(0,Math.min(0,p.getVelocity().y),0);
    }

    private static void tick(MinecraftClient mc){
        if(mc.world==null){heldT=false;return;}
        changed(mc);
        if(heldT&&(mc.player==null||mc.currentScreen!=null))heldT=false;
        if(mc.isPaused())return;
        COUNTERS.values().removeIf(c->c.age(0)>Math.max(c.struck()?c.struckAt+UP:0,c.over()?c.overAt:c.age(0))+3);
        for(var entry:COUNTERS.entrySet()){
            var c=entry.getValue();float t=c.age(0);
            // the server's word of what comes next never came: it is over here
            if(!c.over()&&t>(c.struck()?c.struckAt+KingCrimsonRules.COUNTER_FREE/20f:c.caught()?c.caughtAt+JUMPS+CHOPS:WINDOW)+LOST)ends(mc,c,t);
            if(c.struck()&&Float.isNaN(c.raisedAt)&&mc.world.getEntityById(c.target) instanceof LivingEntity e&&again(c,e))c.raisedAt=t;
            sounds(mc,entry.getKey(),c,t);
        }
    }
    /** Lying there they are struck again, taken hold of, or no longer where they lay: whatever does that has them on their feet. */
    private static boolean again(Counter c,LivingEntity e){
        var r=HitStunClient.reaction(e);
        return r!=null&&r.hitAt()>c.struckTick+2||CrimsonErase.holding(e.getId())!=null||e.getPos().squaredDistanceTo(c.spot)>AWAY*AWAY;
    }

    // ───────────────────────────── what is heard ─────────────────────────────

    /** The time of the blow going, for the two whose screens show it: begun so long after the blow was caught that the recording's burst comes as time jumps (the server's word of the jump on its way). */
    static final float TIME_FROM=JUMPS+.03f-CrimsonErase.TIME_BURST;
    /** Its hand coming down, recordings the mod had: the air before it, the blow (its crack is StonePunch.BLOW_LEAD into it, at PITCH that much sooner), their body on the ground; how long before each it is begun (seconds), how loud. */
    static final float AIR_LEAD=.12f,AIR_VOLUME=.85f,PITCH=.88f,BLOW_VOLUME=1,BODY_LEAD=.02f,BODY_VOLUME=1;
    private static void sounds(MinecraftClient mc,UUID id,Counter c,float t){
        if(c.pictured&&!c.timed&&t+.026f>=c.caughtAt+TIME_FROM){
            c.timed=true;
            if(!c.over()){c.time=new StandAttack.Heavy(CelestialFall.id(CrimsonErase.TIME),false,(float)CelestialFall.CONFIG.effectVolume*CrimsonErase.TIME_VOLUME);mc.getSoundManager().play(c.time);}
        }
        if(!c.jumped())return;
        float u=c.since(t),volume=GoldSounds.volume(mc,own(mc,id)||mc.player!=null&&mc.player.getId()==c.target,c.spot);
        if(!c.aired&&u+.026f>=CHOPS-AIR_LEAD){c.aired=true;if(!c.over()&&u<CHOPS+.05f)GoldSounds.play(mc,"stand_arrow_swing",volume*AIR_VOLUME,.76f);}
        if(!c.blown&&u+.026f>=CHOPS-StonePunch.BLOW_LEAD/PITCH){
            c.blown=true;
            if(!c.over()&&u<CHOPS+.1f&&volume>.01f){
                // (it is all but sure to meet them: heard from its start, and let fade should it not)
                c.blow=new StandAttack.Heavy(CelestialFall.id("star_platinum_heavy_hit"),true,volume*BLOW_VOLUME,PITCH);c.blow.strike(true);mc.getSoundManager().play(c.blow);
            }
        }
        if(c.struck()&&!c.landed&&t+.026f>=c.struckAt+FALL-BODY_LEAD){
            c.landed=true;if(Float.isNaN(c.raisedAt)&&t<c.struckAt+FALL+.2f)GoldSounds.play(mc,"stand_arrow_bodyfall",volume*BODY_VOLUME,.95f);
        }
    }

    // ───────────────────────────── the stand ─────────────────────────────

    /** Where on its track from the jump (CrimsonMoves.COUNTER_CHOP) it is {@code t} seconds on its clock: a little behind as the server's word that its hand is down is due, and down within a moment of it; let be, it stays as it was. */
    static float into(Counter c,float t){
        float u=c.since(t);
        if(!c.struck()||t<c.struckAt)return untold(c.letBe()?Math.min(u,c.since(c.overAt)):u);
        float v=t-c.struckAt,from=untold(c.since(c.struckAt));
        return v<CATCHES?from+(CHOPS+CATCHES-from)*v/CATCHES:CHOPS+v;
    }
    /** The same with no word yet that its hand is down, {@code u} seconds after the jump. */
    private static float untold(float u){return Math.min(u<SLOWS?u:SLOWS+(u-SLOWS)*PACE,CHOPS-WAITS);}
    /** How much of the stand's pose it has {@code t} seconds on its clock (0 to 1). */
    static float has(Counter c,float t){
        if(!c.jumped()||t<c.jumpAt)return smooth(t/TAKES)*(c.over()?1-smooth((t-c.overAt)/FALLS):1);
        return c.letBe()?1-smooth((t-c.overAt+c.erased)/CUT):1-smooth((into(c,t)-BACK_FROM-.05f)/(BACK-BACK_FROM-.05f));
    }
    /** How far from its user's shoulder at its place behind them it is (0 to 1): there at once, as time jumps. */
    static float engage(Counter c,float t){
        return c.letBe()?1-smooth((t-c.overAt+c.erased)/CUT_BACK):1-smooth((into(c,t)-BACK_FROM)/(BACK-BACK_FROM));
    }
    /** What it has the stand do this frame: its stances over the pose it had, and its place. Returns whether it shows. */
    static boolean pose(Counter c,PlayerEntity user,float delta,KingCrimsonLook look,GoldRush.Shape shape){
        float t=c.age(delta);if(t<0)return false;
        float has=has(c,t);
        if(!c.jumped()||t<c.jumpAt){
            if(c.over()&&has<=0)return false;
            CrimsonPunch.take(look,COUNTER,c.over()?Math.min(t,c.overAt):t,has);return true;
        }
        float engage=engage(c,t);if(engage<=0&&has<=0)return false;
        float into=into(c,t);CrimsonPunch.take(look,COUNTER_CHOP,into,has);
        float[] f=feet(into,c.height,c.width);
        shape.engage=engage;shape.inward=0;shape.lean=0;shape.pin(c.spot,1);shape.yaw=c.yaw;
        shape.ahead=(float)Math.hypot(f[0],f[1]);shape.side=(float)Math.toDegrees(Math.atan2(f[1],f[0]));shape.raise=f[2]-(float)StandPresence.UP;
        return true;
    }
    /**
     * Where its feet are from those of whom its hand comes down on ({@code height} tall, {@code width} wide), {@code into} its
     * track: {blocks ahead the way they face, to their right, up}. Its fist is on the nape of their neck as it lands, whatever
     * their height (never so low that it stands in the ground), and it goes on down and ahead with it as it goes through them.
     */
    static float[] feet(float into,float height,float width){
        float[] k=CrimsonMoves.knuckles(KingCrimsonStance.CHOP);float over=over(into),on=through(into);
        return new float[]{-width*BEHIND-k[0]-DRAWN*over+STEPS*on,-k[1],Math.max(.02f,height*NAPE-k[2]-PRESSES*on)+RISE*over};
    }
    /** (2.243.0, the user: "손으로 가르는 느낌을 더 살려주고") How far on through them its hand has gone from the nape of their neck, {@code into} its track (0 to 1): not while all of it stops, then at once. */
    static float through(float into){return smooth((into-CrimsonMoves.CLEAVES)/(CrimsonMoves.CLOVEN-CrimsonMoves.CLEAVES));}
    /** How much higher and further back it is, {@code into} its track (0 to 1, of RISE and DRAWN): it rises as its arm goes up, and is down as its hand lands. */
    static float over(float into){
        return smooth((into-CrimsonMoves.RAISES)/(CrimsonMoves.RAISED-CrimsonMoves.RAISES))*(1-smooth((into-CHOPS+CrimsonMoves.STRIKES)/(CrimsonMoves.STRIKES-.006f)));
    }
    /** How much of the time that is gone has been drawn into its raised hand (0 to 1): all of it as it falls. */
    static float gathers(Counter c,float t){
        if(!c.jumped()||t<c.jumpAt||c.struck()&&t>=c.struckAt)return 0;
        float k=smooth((into(c,t)-.22f)/(CHOPS-CrimsonMoves.STRIKES-.22f));
        return c.letBe()?k*(1-smooth((t-c.overAt)/CUT)):k;
    }
    /**
     * (2.243.0) How much of its own aura, and of its user's, is gone, {@code t} seconds on its clock (0 to 1): as its arm goes
     * up its hand draws that in too, so that its arm and its edge are seen and not a cloud of squares; none is left as the
     * hand is on them (the impact frame has them black and whole); it comes back once the cut has closed.
     */
    static float quiet(Counter c,float t){
        if(!c.jumped()||t<c.jumpAt)return 0;
        float k=QUIET*smooth((into(c,t)-CrimsonMoves.RAISES)/(CrimsonMoves.RAISED-CrimsonMoves.RAISES));
        if(c.letBe())return k*(1-smooth((t-c.overAt)/CUT));
        if(!c.struck())return k;
        float v=t-c.struckAt-LANDS;
        return Math.max(k,smooth((v+.045f)/.03f)*(1-smooth((v-STOPS-.05f)/.12f)))*(1-smooth((v-.42f)/.5f));
    }
    static final float QUIET=.8f;
    /** {@link #quiet(Counter,float)} of {@code owner}'s this frame. */
    static float quiet(UUID owner,float delta){var c=COUNTERS.get(owner);return c==null?0:quiet(c,c.age(delta));}
    /** (2.243.0) How far aside of them the number of what it did to {@code en} is seen, that it is not over the hand (null: where any is): before them, the way they were struck. */
    public static Vec3d numbered(Entity en,float delta){
        if(COUNTERS.isEmpty()||en==null)return null;
        var c=having(en.getId(),delta);if(c==null||!c.struck())return null;
        float v=c.age(delta)-c.struckAt,k=1-smooth((v-RISES)/(UP-RISES));
        return k<=0?null:Vec3d.fromPolar(0,c.yaw).multiply(.95*k).add(0,.3*k,0);
    }
    /** (2.243.0) How long the number of what it did to {@code en} is late (seconds; less than 0: not to be seen yet): it comes out as all goes on through them, not while all of it stops. */
    public static float late(Entity en,float delta){
        if(COUNTERS.isEmpty()||en==null)return 0;
        var c=having(en.getId(),delta);return c==null?0:late(c,c.age(delta));
    }
    /** The same, {@code t} seconds on its clock. (The word of the harm may be here a frame before the word that its hand is down.) */
    static float late(Counter c,float t){
        if(!c.struck())return c.jumped()&&!c.letBe()&&into(c,t)>CHOPS-CrimsonMoves.STRIKES?-1:0;
        float v=t-c.struckAt-LANDS;return v<STOPS?-1:v<RISES?LANDS+STOPS:0;
    }
    /** (2.243.0) Whether no name is over {@code e} this frame: it would hang over the hand and the cut. Over whom it strikes from its arm's fall until they lie there; over everyone black in its impact frame. */
    public static boolean nameless(Entity e,float delta){
        if(COUNTERS.isEmpty()||e==null)return false;
        var c=having(e.getId(),delta);if(c!=null&&c.jumped()&&!c.letBe()){float u=into(c,c.age(delta));if(u>CHOPS-CrimsonMoves.STRIKES-.05f&&u<CHOPS+FALL+.2f)return true;}
        return CrimsonCounterFx.black(e,delta)>.02f;
    }
    /** (2.243.0) The light {@code e} is drawn in this frame, {@code own} what it would be: none while it is black in its impact frame; (2.243.1) some of its own while it is flushed. */
    public static int light(Entity e,float delta,int own){
        if(COUNTERS.isEmpty()||e==null)return own;
        float black=CrimsonCounterFx.black(e,delta);if(black>.01f)return CrimsonCounterFx.dimmed(black,own);
        float flush=flush(e,delta);return flush<=.01f?own:CrimsonFlush.light(flush,own);
    }
    /** (2.243.0) And what its body is drawn with this frame, {@code own} what it would be (what is not the world's own drawing of it stays so). */
    public static VertexConsumerProvider body(Entity e,float delta,VertexConsumerProvider own){
        if(COUNTERS.isEmpty()||e==null||!(own instanceof VertexConsumerProvider.Immediate||own instanceof net.minecraft.client.render.OutlineVertexConsumerProvider))return own;
        float black=CrimsonCounterFx.black(e,delta);if(black>.01f)return new CrimsonCounterFx.Black(own,black);
        float flush=flush(e,delta);return flush<=.01f?own:new CrimsonFlush(own,flush,e instanceof CrimsonPuppet,MinecraftClient.getInstance().gameRenderer.getCamera().getPitch());
    }
    /** (OverlayTextureMixin) */
    public static void paintOverlay(net.minecraft.client.texture.NativeImage image){CrimsonFlush.paint(image);}
    /**
     * (2.243.1, the user: "근데 반격기인지 상대입장에서는 잘 안 보인다 몸이 순간적으로 연한붉은색으로 변하게 바꾸자") How long its
     * user's body and King Crimson's take to turn pale red ({@link CrimsonFlush}) as it begins, how long it is at its
     * strongest at first and how strong it is from then on; how soon it is gone as it fails (seconds): they are that for just
     * as long as a blow would be caught.
     */
    static final float FLUSHES=.06f,FLARES=.16f,FLUSHED=.85f,PALES=.1f;
    /** How flushed {@code e} is this frame (0 to 1): one whose T foresees, and their King Crimson. */
    static float flush(Entity e,float delta){
        if(e instanceof CrimsonPuppet p)return p.flush;
        return e instanceof PlayerEntity?flush(e.getUuid(),delta):0;
    }
    static float flush(UUID id,float delta){var c=COUNTERS.get(id);return c==null?0:flush(c,c.age(delta));}
    /** And {@code t} seconds on its clock: at once as it begins, once more to its strongest as the blow is caught, and gone by the time it erases time. */
    static float flush(Counter c,float t){
        float k=smooth(t/FLUSHES)*(1-(1-FLUSHED)*smooth((t-FLUSHES)/FLARES));
        if(c.caught()&&t>=c.caughtAt){float v=t-c.caughtAt;return Math.max(k,StandPunch.kick(t,c.caughtAt,.1f))*(1-smooth((v-.05f)/(JUMPS-.06f)));}
        return c.over()?k*(1-smooth((t-c.overAt)/PALES)):k;
    }
    /** (2.243.0) The auras {@code bearers} have this frame: none about whoever is black in its impact frame. */
    static List<StandAuraLayer.Bearer> auras(List<StandAuraLayer.Bearer> bearers,float delta){
        if(COUNTERS.isEmpty())return bearers;
        var out=new java.util.ArrayList<StandAuraLayer.Bearer>(bearers.size());
        for(var b:bearers){float k=1-CrimsonCounterFx.black(b.body(),delta);if(k>.01f)out.add(k>=1?b:b.fainter(k));}
        return out;
    }
    /** Where on them its hand comes down (the world's). */
    static Vec3d nape(Counter c){return c.spot.add(Vec3d.fromPolar(0,c.yaw).multiply(-c.width*BEHIND)).add(0,c.height*NAPE,0);}
    /** The way it comes down: on them and on past them. */
    static Vec3d way(Counter c){return Vec3d.fromPolar(0,c.yaw).multiply(.5).add(0,-.86,0).normalize();}
    /** How much brighter its aura burns for it than at rest: while it foresees, flaring as the blow is caught and as its hand comes down; gone out at once as it fails. */
    static float glow(Counter c,float delta){
        float t=c.age(delta),k=.75f*smooth(t/.14f)+.12f*(float)Math.sin(t*21)*smooth(t/.2f);
        if(c.failed||c.undone)k*=1-smooth((t-c.overAt)/.12f);
        if(c.caught())k+=.5f*StandPunch.kick(t,c.caughtAt,.16f);
        if(c.jumped())k=k*has(c,t)+.4f*gathers(c,t);
        if(c.struck())k+=.6f*StandPunch.kick(t,c.struckAt,.2f);
        return MathHelper.clamp(k,0,1.2f);
    }
    /** Seconds since it erased time, for the aura's clock (StandAuraLayer.Bearer.cut): from the blow caught on it comes to the jump, whenever that is. */
    static float cut(Counter c,float delta){
        float t=c.age(delta);if(!c.caught()||t<c.caughtAt)return KingCrimsonLook.NEVER;
        if(c.jumped()&&t>=c.jumpAt)return t-c.jumpAt;
        if(c.over())return t-c.overAt;
        return Math.min(-.002f,-.5f*(1-(t-c.caughtAt)/JUMPS));
    }
    /** Where its body and its right fist's knuckles are this frame, once it is put where it stands (CrimsonPresence): for its light. */
    static void drawn(Counter c,float delta,Vec3d at,float yaw,float scale){
        float t=c.age(delta);boolean jumped=c.jumped()&&t>=c.jumpAt;
        c.at=at;c.facing=yaw;c.scale=scale;c.frame=CrimsonPunch.frames();
        int move=jumped?COUNTER_CHOP:COUNTER;float u=jumped?into(c,t):t;
        c.fist=CrimsonPunch.world(at,yaw,scale,CrimsonMoves.swung(move,u,false,false));c.shoulder=CrimsonPunch.world(at,yaw,scale,CrimsonMoves.swung(move,u,true,false));
    }
    static boolean drawn(Counter c){return c.frame==CrimsonPunch.frames()&&c.fist!=null;}
    /** (2.243.0) How far the edge on its hand reaches past its knuckles (blocks, at its size 1); in how many places its way down is reckoned. */
    static final float EDGE=.62f;static final int SWUNG=34;
    /** And how far past them on that edge the cut is that it leaves (blocks): through the middle of their head and their neck, not before their face where its point goes by. */
    static final float CUTS=.2f;
    /** The point of the edge on a hand whose knuckles are at {@code fist}, its arm from {@code shoulder}, {@code beyond} blocks past them. */
    static Vec3d point(Vec3d shoulder,Vec3d fist,double beyond){
        Vec3d d=fist.subtract(shoulder);return d.lengthSquared()<1e-8?fist:fist.add(d.normalize().multiply(beyond));
    }
    /** The way its hand comes down as far as it has come: places along it, its tail first (the world's), of its knuckles, of the point of the edge on it and of the place on that edge that goes through the middle of them; kept once it is down (null: its stand has not been drawn since the jump). */
    static Vec3d[][] swing(Counter c,float t){
        if(c.swing!=null)return c.swing;
        if(c.at==null||!c.jumped()||t<c.jumpAt)return null;
        float now=into(c,t),from=CHOPS-CrimsonMoves.STRIKES+.01f,to=Math.min(now,CHOPS+.012f);if(to<=from+.004f)return null;
        // (from where its body is now to where it was then: it comes down on them from over and behind, and goes on down after them)
        float[] here=feet(now,c.height,c.width);Vec3d ahead=Vec3d.fromPolar(0,c.yaw);int n=SWUNG;var way=new Vec3d[3][n];
        for(int i=0;i<n;i++){
            float u=from+(to-from)*i/(n-1);float[] then=feet(u,c.height,c.width);Vec3d body=c.at.add(ahead.multiply(then[0]-here[0])).add(0,then[2]-here[2],0);
            way[0][i]=CrimsonPunch.world(body,c.facing,c.scale,CrimsonMoves.swung(COUNTER_CHOP,u,false,false));
            Vec3d shoulder=CrimsonPunch.world(body,c.facing,c.scale,CrimsonMoves.swung(COUNTER_CHOP,u,true,false));
            way[1][i]=point(shoulder,way[0][i],EDGE*c.scale);way[2][i]=point(shoulder,way[0][i],CUTS*c.scale);
        }
        if(now>=CHOPS+.012f)c.swing=way;
        return way;
    }
    /** (2.243.0) The cut goes on from the edge down through them to the ground so far ahead of their feet (blocks), there so long after its hand has landed (seconds). */
    static final double CUT_AHEAD=.36;static final float CUT_DOWN=.03f;
    /** Its hand is on them so long after the server's word that it is (seconds: it is caught up within CATCHES of it); what it does to the air and the ground begins then. */
    static final float LANDS=.022f;
    /**
     * (2.243.0, the user: "손으로 가르는 느낌을 더 살려주고") The cut its hand makes, as far as it has come {@code t} seconds on
     * its clock: the way of its edge over them, down through the middle of their head and their neck, and on from there down
     * through them to the ground (null: its hand has not begun to come down, or its stand has not been drawn).
     */
    static Vec3d[] cloves(Counter c,float t){
        var way=swing(c,t);if(way==null)return null;
        if(!c.struck()||c.swing==null)return way[2];
        if(c.cut==null)c.cut=down(way[2],foot(c),c.yaw);
        float v=(t-c.struckAt-LANDS)/CUT_DOWN;if(v>=1)return c.cut;
        double arc=length(way[2])/length(c.cut);
        return part(c.cut,0,arc+(1-arc)*Math.max(0,v),c.cut.length);
    }
    /** {@code way} gone on with to {@code foot}: it leaves its bow the way it goes there, and comes to the ground from above ({@code yaw}: the way whoever it goes through faces). */
    static Vec3d[] down(Vec3d[] way,Vec3d foot,float yaw){
        // (not from where its hand has come to rest, turning there: from where it still went)
        int n=way.length,more=9;double still=1.9/n;while(n>way.length/3&&way[n-1].distanceTo(way[n-2])<still)n--;
        Vec3d a=way[n-1],run=a.subtract(way[n-2]);double far=Math.max(.2,a.distanceTo(foot));
        Vec3d out=a.add(run.lengthSquared()<1e-8?Vec3d.ZERO:run.normalize().multiply(far*.45)).add(Vec3d.fromPolar(0,yaw).multiply(far*.06));
        var all=java.util.Arrays.copyOf(way,n+more);
        for(int i=1;i<=more;i++){double k=i/(double)more;all[n-1+i]=a.multiply((1-k)*(1-k)).add(out.multiply(2*k*(1-k))).add(foot.multiply(k*k));}
        return all;
    }
    /** Where the cut meets the ground before them: no further down or up than a step (blocks) from where they stand. */
    private static Vec3d foot(Counter c){
        Vec3d on=c.spot.add(Vec3d.fromPolar(0,c.yaw).multiply(CUT_AHEAD));var world=MinecraftClient.getInstance().world;
        return new Vec3d(on.x,MathHelper.clamp(world==null?on.y:dev.sangwoo.celestialfall.client.vfx.FxSolids.groundY(world,on.add(0,.3,0)),on.y-1.2,on.y+1),on.z);
    }
    static double length(Vec3d[] way){double all=0;for(int i=1;i<way.length;i++)all+=way[i].distanceTo(way[i-1]);return all;}
    /** {@code n} places evenly along {@code way}, from {@code from} to {@code to} of its length (0 to 1). */
    static Vec3d[] part(Vec3d[] way,double from,double to,int n){
        double[] along=new double[way.length];for(int i=1;i<way.length;i++)along[i]=along[i-1]+way[i].distanceTo(way[i-1]);
        double all=along[way.length-1];var out=new Vec3d[n];int j=0;
        for(int i=0;i<n;i++){
            double at=all*(from+(to-from)*i/(n-1));while(j<way.length-2&&along[j+1]<at)j++;
            double step=along[j+1]-along[j];out[i]=step<1e-9?way[j]:way[j].lerp(way[j+1],MathHelper.clamp((at-along[j])/step,0,1));
        }
        return out;
    }
    /** The ground its cut cleaves: from so far behind their feet to so far ahead of them, the way they face (blocks); a place on it every so often; it stops at a step up or down of more than this. */
    static final double CLEFT_FROM=-.5,CLEFT_TO=4.5,CLEFT_EACH=.25,CLEFT_STEP=.6;
    /** That line, its places on the ground (kept once its hand is down; null: there is none close under them, or no room for it). */
    static Vec3d[] cleft(Counter c){
        if(!c.struck())return null;
        if(!c.cloven){
            var world=MinecraftClient.getInstance().world;if(world==null)return null;
            c.cloven=true;Vec3d f=Vec3d.fromPolar(0,c.yaw);double y=dev.sangwoo.celestialfall.client.vfx.FxSolids.groundY(world,c.spot.add(0,.3,0));
            if(c.spot.y-y<=2.5&&y-c.spot.y<=.7){
                var on=new java.util.ArrayList<Vec3d>();int n=(int)Math.round((CLEFT_TO-CLEFT_FROM)/CLEFT_EACH);
                for(int i=0;i<=n;i++){
                    Vec3d at=c.spot.add(f.multiply(CLEFT_FROM+CLEFT_EACH*i));double g=dev.sangwoo.celestialfall.client.vfx.FxSolids.groundY(world,new Vec3d(at.x,y+.3,at.z));
                    // (behind their feet: from the last step on)
                    if(Math.abs(g-y)>CLEFT_STEP){if(CLEFT_FROM+CLEFT_EACH*i>=0)break;on.clear();continue;}
                    on.add(new Vec3d(at.x,g,at.z));y=g;
                }
                if(on.size()>4)c.cleft=on.toArray(new Vec3d[0]);
            }
        }
        return c.cleft;
    }
    /** The red phantoms left where a stand stood as time jumped, crumbling (CrimsonPresence, with the stands themselves). */
    static void left(MinecraftClient mc,WorldRenderContext context){
        if(COUNTERS.isEmpty()||mc.world==null)return;
        float delta=context.tickDelta();
        for(var c:COUNTERS.values()){
            float u=c.since(c.age(delta));if(c.left==null||!(u>=0)||u>LEFT_LASTS)continue;
            if(phantom==null||phantom.getWorld()!=mc.world){phantom=new CrimsonPuppet(mc.world);phantom.bodiless=true;}
            var look=phantom.look;look.set(c.left);look.alpha=1;look.shadow=0;look.glow=0;look.afterimage=false;
            var shell=new KingCrimsonLook();shell.set(look);shell.alpha=LEFT*(1-smooth(u/LEFT_LASTS));
            phantom.phantoms.clear();phantom.phantoms.add(shell);phantom.place(c.leftAt,c.leftYaw);
            if(context.frustum()!=null&&!context.frustum().isVisible(CrimsonPresence.bounds(phantom)))continue;
            CrimsonPresence.draw(phantom,c.leftAt,c.leftYaw,delta,context.camera().getPos(),context);
        }
    }

    // ───────────────────────────── the Epitaph on its user's brow ─────────────────────────────

    /** How much faster it comes out on their brow and goes from it than for H (CrimsonBrow's OUT and GONE). */
    static final float COMES=2.7f,GOES=1.6f;
    /** For CrimsonBrow: {seconds since it began to come out, since it began to go (less than 0: it is there), how hard it burns (0 to 1)} on its clock; null: none of it shows. */
    static float[] brow(UUID id,float delta){
        var c=COUNTERS.get(id);if(c==null)return null;
        float t=c.age(delta),go=c.struck()?c.struckAt:c.overAt;
        float over=Float.isNaN(go)||t<go?-1:(t-go)*GOES;
        return over>=CrimsonBrow.GONE?null:new float[]{t*COMES,over,burns(c,t)};
    }
    /** How hard it burns there: as it foresees, in and out a little, harder as the blow is caught; no more once it goes. */
    static float burns(Counter c,float t){
        float k=smooth(t/.1f)*(.8f+.2f*(float)Math.sin(t*21));
        if(c.caught())k=Math.max(k*(1-.5f*smooth((t-c.caughtAt-.1f)/.3f)),StandPunch.kick(t,c.caughtAt,.2f));
        float go=c.struck()?c.struckAt:c.overAt;
        return Float.isNaN(go)?k:k*(1-smooth((t-go)/.12f));
    }

    // ───────────────────────────── whoever it strikes ─────────────────────────────

    /** How far they are tipped over already in the moment all of it stops (of the way to the ground). */
    private static final float GIVES=.05f;
    /** The one that has {@code id} from the jump until they are on their feet again (null: none). */
    static Counter having(int id,float delta){
        if(COUNTERS.isEmpty())return null;
        Counter best=null;
        for(var c:COUNTERS.values()){
            if(c.target!=id||!c.jumped()||c.letBe())continue;
            float t=c.age(delta);
            if(c.struck()&&(t>c.struckAt+UP||t>c.raisedAt+RAISED))continue;
            if(best==null||c.jumpAt-c.age(0)>best.jumpAt-best.age(0))best=c;
        }
        return best;
    }
    /** Whether {@code e} lies there now, thrown down by it (no stars turn over their head: StandPunchFx.dazedPrepare). */
    public static boolean down(Entity e){var c=e==null?null:having(e.getId(),0);return c!=null&&c.struck();}
    /** How far from standing to lying on their face they are, {@code v} seconds after its hand came down (0 to 1): held a moment as it lands, then faster and faster, back up a little off the ground, still; and up again. */
    static float falls(float v){
        if(v<=0||v>=UP)return 0;
        float down=v<FALL?GIVES*smooth(v/STOPS)+(1-GIVES)*(float)Math.pow(Math.max(0,v-STOPS)/(FALL-STOPS),1.8):1-.07f*(float)Math.abs(Math.sin(Math.PI*Math.min(1,(v-FALL)/.15f)));
        return down*(1-smooth((v-RISES)/(UP-RISES)));
    }
    /** How much of what it does to them they still show, {@code t} on its clock: struck again, none within RAISED. */
    private static float still(Counter c,float t){return Float.isNaN(c.raisedAt)?1:1-smooth((t-c.raisedAt)/RAISED);}
    /** How far one {@code width} wide and {@code height} tall is tipped over, on their face (degrees). */
    static float flat(float width,float height){return SAGS+(90-SAGS)*smooth((height/Math.max(.1f,width)-1.15f)/.6f);}
    /** How far {@code en} is drawn from where the game has them this frame (null: no way): kept where they struck from until its hand is down on them. */
    public static Vec3d offset(Entity en,float delta){
        if(COUNTERS.isEmpty()||en==null)return null;
        var c=having(en.getId(),delta);if(c==null)return null;
        float t=c.age(delta),k=c.struck()?1-smooth((t-c.struckAt)/.12f):1;if(k<=0)return null;
        var off=c.spot.subtract(en.getLerpedPos(delta)).multiply(k);
        return off.lengthSquared()<1e-8||off.lengthSquared()>36?null:off;
    }
    /** Turns whom it has (after the renderer's turn to where they face, before they are drawn): their back to it whichever way they look, and thrown over on their face about their feet. */
    public static void turn(Entity en,float delta,float bodyYaw,MatrixStack m){
        if(COUNTERS.isEmpty()||en==null)return;
        var c=having(en.getId(),delta);if(c==null)return;
        float t=c.age(delta),v=c.struck()?t-c.struckAt:0,still=still(c,t),grip=still*(1-smooth((v-RISES)/(UP-RISES)));
        if(grip>.001f)m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.wrapDegrees(bodyYaw-c.yaw)*grip));
        float f=c.struck()?falls(v)*still:0;if(f<.001f)return;
        float over=flat(en.getWidth(),en.getHeight()),level=over/90;
        m.translate(0,LIES*en.getWidth()*f*level,c.slide*f);
        // (local +z is behind the body: a negative x turn throws it forward)
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-over*f));
    }
    /** The arms and legs (players and the training dummies, whose limbs are the motion rig's) of whom it strikes, and of its user. */
    public static MotionPose limbs(LivingEntity en,MotionPose pose,float delta){
        if(COUNTERS.isEmpty()||en==null)return pose;
        if(en instanceof PlayerEntity p){var mine=COUNTERS.get(p.getUuid());if(mine!=null)pose=user(mine,mine.age(delta),(en.age+delta)/20f,pose);}
        var c=having(en.getId(),delta);if(c==null)return pose;
        float t=c.age(delta);
        if(!c.struck())return turning(c.since(t),sideOf(c,false),pose);
        // (struck out of what they did as it came down)
        float v=t-c.struckAt;var was=v<.1f?turning(c.since(c.struckAt),sideOf(c,false),pose):pose;
        return MotionPose.blend(pose,fallen(v,was),still(c,t));
    }
    /**
     * (2.243.0) Held where they struck from, {@code u} seconds after time jumped: their blow has met nothing, they stand there
     * with their weight still behind it; then something is behind them, and their head and their shoulders begin to come
     * round to it ({@code side}: 1 by their left, -1 by their right), their arms drawn up.
     */
    static MotionPose turning(float u,float side,MotionPose pose){
        float w=smooth((u-.22f)/.2f);if(w<=0)return pose;
        float k=smooth((u-.44f)/.26f);var p=new MotionPose();p.bob=.9f+.5f*k;p.lean=-.5f+.7f*k;
        p.rot(BODY,8-11*k,-side*16*k,0).rot(HEAD,3-9*k,-side*(2+46*k),side*3*k);
        p.rot(RIGHT_ARM,-24-9*k,0,13+7*k).rot(LEFT_ARM,-13-14*k,0,-13-7*k);p.elbow[0]=-38-22*k;p.elbow[1]=-34-24*k;
        MotionClips.plant(p,0,-2.7f,1.9f,0,-14);MotionClips.plant(p,1,2.6f,-2.2f,0,8);
        return MotionPose.blend(pose,p,w);
    }
    /** Thrown on their face, {@code v} seconds after its hand came down on them ({@code pose}: what they would do else). */
    static MotionPose fallen(float v,MotionPose pose){
        if(v<=0||v>=UP)return pose;
        float hit=DiamondRushHits.bump(v,FALL,.1f);
        var p=MotionPose.blend(buckled(),sprawled(hit),smooth((v-.05f)/(FALL-.05f)));
        p=MotionPose.blend(p,pushing(),smooth((v-RISES+.1f)/.16f));
        p=MotionPose.blend(p,pose,smooth((v-UP+.2f)/.2f));
        return MotionPose.blend(pose,p,smooth(v/.03f));
    }
    /** Its hand has just come down on the nape of their neck: the head driven down, the knees giving, the arms left up behind. */
    static MotionPose buckled(){
        var p=new MotionPose();
        p.rot(HEAD,38,5,0).rot(BODY,20,0,3);
        p.rot(RIGHT_ARM,36,0,30).rot(LEFT_ARM,29,0,-34);p.elbow[0]=-30;p.elbow[1]=-24;
        p.rot(RIGHT_LEG,-20,2,4).rot(LEFT_LEG,4,-2,-4);p.knee[0]=50;p.knee[1]=40;p.bob=1.6f;
        return p;
    }
    /** Flat on their face: the head turned aside, one arm flung up past it, the other out at their side, the legs apart, their feet thrown up by the ground as they meet it ({@code hit}, 0 to 1). */
    static MotionPose sprawled(float hit){
        var p=new MotionPose();
        p.rot(HEAD,-10-14*hit,34,4).rot(BODY,-1-5*hit,0,1);
        p.rot(RIGHT_ARM,-164+18*hit,0,-22).rot(LEFT_ARM,-4+22*hit,0,-30);p.elbow[0]=-30;p.elbow[1]=-22;
        p.rot(RIGHT_LEG,1+5*hit,0,6).rot(LEFT_LEG,-1+3*hit,0,-9);p.knee[0]=6+46*hit;p.knee[1]=3+30*hit;
        return p;
    }
    /** Getting up: both hands on the ground under them, one knee drawn up, the head raised. */
    static MotionPose pushing(){
        var p=new MotionPose();
        p.rot(HEAD,-22,0,0).rot(BODY,-6,0,0);
        p.rot(RIGHT_ARM,-74,0,12).rot(LEFT_ARM,-70,0,-12);p.elbow[0]=-34;p.elbow[1]=-40;
        p.rot(RIGHT_LEG,-64,0,4).rot(LEFT_LEG,-14,0,-4);p.knee[0]=92;p.knee[1]=34;
        return p;
    }

    // ───────────────────────────── its user ─────────────────────────────

    /** Its user's own pose {@code t} seconds on its clock ({@code time}: a clock of their own, seconds): foreseeing; behind whoever struck, their arm up and brought down as its. */
    static MotionPose user(Counter c,float t,float time,MotionPose pose){
        if(t<0||c.undone&&t>c.overAt+.2f)return pose;
        if(!c.jumped()||t<c.jumpAt){
            float w=smooth(t/.12f)*(c.over()?1-smooth((t-c.overAt)/.16f):1);
            return w<=0?pose:MotionPose.blend(pose,seer(time),w);
        }
        float into=into(c,t),gone=c.letBe()?smooth((t-c.overAt)/CUT):smooth((into-CHOPS-.27f)/.28f);
        if(gone>=1)return pose;
        // (2.243.0) from the hand they held out up with the stand's, and down with it
        var up=MotionPose.blend(seer(time),lifted(),smooth((into-CrimsonMoves.RAISES)/(CrimsonMoves.RAISED-CrimsonMoves.RAISES+.04f)));
        var down=MotionPose.blend(brought(),bowed(),through(into));
        return MotionPose.blend(MotionPose.blend(up,down,smooth((into-CHOPS+.09f)/.085f)),pose,gone);
    }
    /** Foreseeing: the head bowed under the Epitaph, one hand held out low and open to whoever comes, the other behind; still but for the breath. */
    static MotionPose seer(float time){
        float b=(float)Math.sin(time*2.4f);var p=new MotionPose();p.bob=.7f+.08f*b;
        p.rot(BODY,4-.5f*b,-11,0).rot(HEAD,10+.4f*b,11,0);
        p.rot(RIGHT_ARM,-31+.8f*b,-6,25).rot(LEFT_ARM,17,0,-15-.5f*b);p.elbow[0]=-47;p.elbow[1]=-28;
        MotionClips.plant(p,0,-2.9f,1.3f,0,-14);MotionClips.plant(p,1,2.7f,-1.4f,0,8);
        return p;
    }
    /** Behind them, the right arm up with the stand's, leant back, that shoulder drawn back. */
    static MotionPose lifted(){
        var p=new MotionPose();p.bob=.8f;p.lean=.6f;
        p.rot(BODY,-9,20,0).rot(HEAD,9,-18,0);
        p.rot(RIGHT_ARM,-154,0,-8).rot(LEFT_ARM,-24,0,-18);p.elbow[0]=-34;p.elbow[1]=-44;
        MotionClips.plant(p,0,-2.9f,2.4f,0,-20);MotionClips.plant(p,1,2.6f,-1.8f,0,6);
        return p;
    }
    /** And brought down with it, the shoulders turned into it, the weight on the front foot. */
    static MotionPose brought(){
        var p=new MotionPose();p.bob=2.1f;p.lean=-.9f;
        p.rot(BODY,24,-22,0).rot(HEAD,-3,18,0);
        p.rot(RIGHT_ARM,-52,-14,4).rot(LEFT_ARM,20,0,-22);p.elbow[0]=-8;p.elbow[1]=-30;
        MotionClips.plant(p,0,-2.6f,1.7f,0,-16);MotionClips.plant(p,1,2.8f,-2.6f,0,8);
        return p;
    }

    /** (2.243.0) And on through with it: folded low over the front leg, that arm swung on down past the knee, the other up behind. */
    static MotionPose bowed(){
        var p=new MotionPose();p.bob=3.1f;p.lean=-1.3f;
        p.rot(BODY,37,-31,0).rot(HEAD,-17,25,0);
        p.rot(RIGHT_ARM,-21,-18,3).rot(LEFT_ARM,36,0,-27);p.elbow[0]=-4;p.elbow[1]=-36;
        MotionClips.plant(p,0,-2.6f,2.3f,0,-18);MotionClips.plant(p,1,2.8f,-3.1f,0,8);
        return p;
    }

    // ───────────────────────────── the two screens ─────────────────────────────

    /** What the local player's screen shows of it this frame (CrimsonEraseHud; null: nothing): its user's, and that of whoever struck. */
    static CrimsonEraseHud.Shown picture(float delta){
        if(COUNTERS.isEmpty())return null;
        for(var c:COUNTERS.values()){
            if(!c.pictured)continue;float t=c.age(delta);
            var s=CrimsonEraseHud.caught(t-c.caughtAt,c.since(t),c.jumped()?Float.NaN:c.overAt-c.caughtAt);if(s!=null)return s;
        }
        return null;
    }
    /** How hard this client's camera shakes for these now (degrees, 0 if none; KagenoCamera): its user's and that of whoever struck. */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null||COUNTERS.isEmpty())return 0;
        float most=0;
        for(var entry:COUNTERS.entrySet()){
            var c=entry.getValue();if(!own(mc,entry.getKey())&&c.target!=mc.player.getId())continue;
            float t=c.age(delta);
            if(c.caught())most=Math.max(most,SHAKE_CAUGHT*DiamondRushHits.bump(t,c.caughtAt,.07f));
            if(c.struck())most=Math.max(most,Math.max(Math.max(SHAKE_TOUCH*DiamondRushHits.bump(t,c.struckAt,.05f),SHAKE_CHOP*DiamondRushHits.bump(t,c.struckAt+LANDS+STOPS,SHAKE_TAU)),SHAKE_GROUND*DiamondRushHits.bump(t,c.struckAt+FALL,SHAKE_TAU)));
        }
        return most;
    }
    /** The place the local player's camera has for theirs, newer than {@code since} seconds old (CrimsonErase.viewed; null: none). */
    static CrimsonErase.Erase view(float since){var c=own();return c==null||c.view==null||c.age(0)>=since?null:c.view;}

    // ───────────────────────────── what others ask ─────────────────────────────

    public static Counter of(UUID id){return COUNTERS.get(id);}
    static Map<UUID,Counter> all(){return COUNTERS;}
    static Collection<Counter> counters(){return COUNTERS.values();}
    private static Counter own(){var p=MinecraftClient.getInstance().player;return p==null?null:COUNTERS.get(p.getUuid());}
    /** Whether the local player's is on, from the press until they are free again: rooted where they stand (CrimsonErase.localRooted). */
    public static boolean localOn(){var c=own();return c!=null&&!c.over()&&!c.undone;}
    /** Whether the local player's has failed less than COUNTER_FAIL ticks ago: they can do nothing but walk, not even their evasive (CombatClient.dashInput). */
    public static boolean localFailing(){var c=own();return c!=null&&c.failed&&c.age(0)<c.overAt+FAILING;}
    /** Whether it has the local player where they struck from, its hand on its way down: their keys do nothing. */
    public static boolean localHeld(){return holds!=null;}
    /** Whether the local player lies where its hand threw them: their feet are not theirs to move. */
    public static boolean localDown(){
        var p=MinecraftClient.getInstance().player;if(p==null||COUNTERS.isEmpty())return false;
        for(var c:COUNTERS.values())if(c.target==p.getId()&&c.struck()&&Float.isNaN(c.raisedAt)&&c.age(0)<c.struckAt+DOWN)return true;
        return false;
    }
    /** Call at the start of every client tick, before the player moves (StandClient): its user, a blow caught, is where they are; and the local player who struck is kept where they struck from until its hand is down. */
    public static void drive(MinecraftClient mc){
        var p=mc.player;if(p==null||mc.world==null){holds=null;return;}
        if(mc.isPaused())return;
        var c=own();
        if(c!=null&&localOn()){
            p.setSprinting(false);
            if(c.caught()){p.setVelocity(0,c.jumped()?Math.min(0,p.getVelocity().y):0,0);p.fallDistance=0;}
        }
        var h=holds;if(h==null)return;
        if(!p.isAlive()||p.hasVehicle()||p.getId()!=h.target||h.over()||p.getPos().squaredDistanceTo(h.spot)>16){letGo(mc);return;}
        p.setVelocity(h.spot.x-p.getX(),h.spot.y-p.getY(),h.spot.z-p.getZ());p.setSprinting(false);p.fallDistance=0;
    }
    /** The tick this player's T is ready again, as far as this client knows (0: it has not been used). */
    public static long ready(UUID id){return RESTS_UNTIL.getOrDefault(id,0L);}
    public static void forget(UUID id){RESTS_UNTIL.remove(id);}
    /** For the checks: this player's as "age,caught,jumped,struck,over,failed,target,struck again", or null. */
    public static String describe(UUID id,float delta){
        var c=COUNTERS.get(id);if(c==null)return null;
        return String.format(java.util.Locale.ROOT,"%.2f,%.2f,%.2f,%.2f,%.2f,%b,%d,%.2f",c.age(delta),c.caughtAt,c.jumpAt,c.struckAt,c.overAt,c.failed,c.target,c.raisedAt);
    }
    /** For the checks: the prediction's counters. */
    public static String predicted(){return GoldCasts.counters(PREDICTION);}

    // ───────────────────────────── T ─────────────────────────────

    private static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(KingCrimsonCounter.ENGINE);}
    /** T for King Crimson's user on the map. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();
        if(key!=GLFW.GLFW_KEY_T||mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldT)return false;heldT=false;return true;}
        if(heldT)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.kingCrimson(mc.player))return false;
        heldT=true;
        // (in the time they erased, Y's, nothing comes at them to be caught)
        if(!CombatClient.combatInput()||!CrimsonPresence.out(mc.player)||!engine()||mc.world==null||CrimsonClone.localAway())return true;
        changed(mc);
        BotandCamera.prepareInteraction();
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
        EngineClient.skill(PREDICTION,SkillKeys.T,SkillKeys.TAP,null,predict(mc));
        return true;
    }
    /** T pressed here: it foresees at once if it may (the cooldown's edge left to the server; a blow is caught on its word alone). What it did. */
    private static int predict(MinecraftClient mc){
        var p=mc.player;long now=mc.world.getTime();UUID id=p.getUuid();
        int did=PREDICTION.press(now,CrimsonPunch.free(mc),GoldCasts.ready(ready(id)));
        if(GoldCasts.started(did)){
            EngineClient.breakOff();
            var old=COUNTERS.get(id);if(old!=null)silence(old);
            var c=foreseen(now,StandRush.ticks,(int)(now*31+id.getLeastSignificantBits()),p.getPos(),p.getYaw());
            c.here=true;c.pressedAt=now;
            COUNTERS.put(id,c);begun(id,c);
        }
        return did;
    }
    /** One that begins at {@code start} ({@code received}: the stands' tick then), its user standing at {@code feet} and facing {@code yaw}: no blow has come yet (this client's own; CrimsonActs' doubles). */
    static Counter foreseen(long start,long received,int seed,Vec3d feet,float yaw){
        var c=new Counter(start,0,received,seed);c.from=c.to=c.spot=feet;c.yaw=c.fromYaw=c.lookYaw=MathHelper.wrapDegrees(yaw);return c;
    }
    /** A T predicted here that the server never began (CastPrediction: {@code start} its press's tick here). */
    private static void undo(long start){
        var mc=MinecraftClient.getInstance();var c=own();
        if(c==null||!c.here||c.pressedAt!=start||c.serverStart!=Long.MIN_VALUE)return;
        c.undone=true;if(!c.over())ends(mc,c,c.age(0));
    }
}
