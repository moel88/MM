package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreePunch;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;

/**
 * Stone Free's R on the client, its strong punch on a string (2.200.0; the server's StoneFreePunch judges it, and
 * StoneFreeRules has the user's words and what was asked and answered): "R스킬 강펀치 얘는 다른 강펀치와 다르게 사거리가
 * 길어 스톤프리가 팔 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야". The key begins it here at once (the combat engine's
 * prediction, as Crazy Diamond's R: DiamondPunch), everyone's are drawn from the server's word, and all of it is a
 * function of the punch's own clock (no step of it is counted in frames or ticks):
 * <ul>
 * <li>the stand comes round to the front of its user and winds its right fist back ({@code punch_wind}), then throws its
 * arm out straight ({@code punch});
 * <li>as the arm straightens its forearm leaves the upper arm: the middle of the arm runs out as string
 * (StoneFreeRenderer, StoneThreads), faster and faster, the fist arriving as the server lands the blow (CONTACT);
 * <li>the fist stays where it landed a moment, the string taut, then the string goes loose and is wound back in, and
 * the stand goes back to its guard and to its user's shoulder.
 * </ul>
 * (2.201.0, user request: "실을 한 줄로 만들어 그리고 실 퀄리티를 엄청 올리고 원작 스톤프리 실처럼 만들어"; asked where the
 * stand should stand, they took the recommendation: at its user's right front, so the thread shows from the game's
 * camera.) The string is one thread; small ripples run down it as it flies out, it quivers taut as the blow lands, and
 * hangs in soft curves as it is wound in. Against anyone further off than its arm reaches, the stand comes round to its
 * user's right front (SIDE, OUT) and turns to face where its fist goes: seen from behind its user, the thread runs
 * across the view to whom it strikes, not straight away from the eye behind the stand's own body. Whom it strikes is the
 * server's to say, measured from its user as before (StoneFreeRules.punchLane); where the stand stands changes nothing
 * of it, and everyone works it out from the same word of the server's.
 * Where the fist goes: to the body of the first one in its way (the one this client finds as the punch begins, where
 * they stand each frame; once the server says whom it struck, where they stood as it landed), on their chest at the
 * height of the stand's shoulder as far as their body allows; with no one in its way, straight ahead to the punch's full
 * reach, or to the wall before that. Stopped short (its user struck, the stand gone in, the server never threw it), the
 * cord is back in the arm in CUT seconds.
 * <p>
 * (Asked when the user's sound should play, they chose: "누르자마자 틀기".) Its sound plays as R is pressed: on the
 * punch's first tick (GoldSounds), loud for its user and whom it lands on, cut short if the punch is stopped before it
 * lands.
 */
public final class StonePunch {
    /**
     * Seconds on the punch's clock: wound up; loaded until; its arm thrown out straight; the cord begins to run out; the
     * blow lands (the server's PUNCH_CONTACT); held there until; wound back in; back in its guard; over (PUNCH_LENGTH).
     */
    static final float WOUND=.3f,LOAD=.34f,THROWN=.46f,RUN=.4f,CONTACT=StoneFreeRules.PUNCH_CONTACT/20f,HELD=.84f,REELED=1.16f,GUARDED=1.3f,LENGTH=StoneFreeRules.PUNCH_LENGTH/20f;
    /** Seconds: stopped short it is back in its guard; it stays a moment in front once in its guard and then goes back. */
    static final float CUT=.15f,LINGER=.12f,RETURN=.4f;
    /** Seconds its stances take to take over from the pose it had, and its fist takes to go over to where the server says it landed. */
    static final float TAKE=.1f,SETTLE=.08f;
    /** How much higher than at its user's shoulder it floats in front (its rush's), and how big its arms are through it. */
    static final float RAISE=StoneRush.RAISE,ARMS=1.1f;
    /** How far in front of its user it stands against one right before them, and no nearer than (blocks); how deep its fist goes into whom it meets; how far short of a wall it stops. */
    static final float AHEAD=1.05f,NEAR=.75f,BITE=.15f,WALL=.12f;
    /**
     * (2.201.0) Where it stands for one further off, or no one: SIDE degrees round to its user's right from their front,
     * OUT blocks from them. It stands there wholly against one SIDE_FROM blocks ahead or further, right in front (as
     * 2.200.0) against one nearer than SIDE_NEAR: its arm reaches them whole, and there is no thread to show.
     */
    static final float SIDE=52,OUT=1.4f,SIDE_NEAR=1.6f,SIDE_FROM=3.2f;
    /** (2.201.0) Its thread as the blow lands: seconds its quiver takes to set in and to die away, and how hard it quivers having met no one (of 1); seconds its ripples take to set in as it begins to run out. */
    static final float QUIVER_IN=.015f,QUIVER_OUT=.2f,QUIVER_MISSED=.45f,RIPPLE_IN=.05f;
    /** Where on a body its fist lands, of their height from their feet: no lower and no higher than. */
    static final float BODY_LOW=.3f,BODY_HIGH=.85f;
    /** (The user: "누르자마자 틀기") The sound, as the punch begins. */
    static final GoldSounds.Cue[] SOUND={new GoldSounds.Cue(0,"stone_free_punch",1)};
    /**
     * (2.204.0: asked whether a hit sound should be added as it lands, they took the recommendation, to add one.) The
     * blow's sound, the mod's own strong punch's (Star Platinum's: star_platinum_heavy_hit), played as Star Platinum's
     * is (StandAttack.Heavy): started BLOW_LEAD before the fist lands, so the crack in it (0.1 s into its file) comes as
     * the fist lands, and silent until this client judges, a tick before, whether its fist strikes someone; then as the
     * server says (struck, or through a guard: it sounds; no one, or a perfect guard: it fades out). How loud it is.
     */
    static final float BLOW_LEAD=.1f,BLOW_VOLUME=1f;
    /**
     * (2.204.0: asked, "추천대로": the screen only shaken as it lands, no impact frame.) How hard its blow shakes the
     * camera of its user and of whom it strikes (degrees; Crazy Diamond's R's is 1.1), how long it takes to die away, and
     * how much of it a guard leaves.
     */
    static final float SHAKE=1.1f,SHAKE_TAU=.09f,SHAKE_GUARDED=.55f;

    /** A punch as heard. */
    public static final class Punch {
        public final long start;final long serverAge;long received;final float yaw,aim;final int seed;
        /** Its clock (seconds) when it was stopped short (NaN: it was not) and when its blow landed (NaN: not yet). */
        float stopped=Float.NaN,landedAt=Float.NaN;
        /** Whom its blow met (entity id, -1 no one), what it did (StoneFreePunch's), and where they stood as it landed (their feet, how wide and tall they are). */
        int struck=-1,did;Vec3d struckFeet;float struckWidth,struckHeight;
        /** Whom this client found first in its way as it began (entity id, -1 no one): its fist flies at them until the server says whom it struck. */
        int target=-1;
        /** Where its fist was thrown to on the last frame drawn before the server said where it landed, and this frame; its shoulder and its knuckles this frame (the world's; null: not drawn yet). */
        Vec3d from,to,shoulder,fist;
        /** Where the stand's feet were as its arm was last drawn (the world's; for the checks). */
        Vec3d feet;
        /** Where its blow landed (the world's: on whom it met, or where its fist stopped in the air), fixed once it is first drawn landed (null until then): its burst plays there. */
        Vec3d hitAt;
        /** How far of the way its fist has gone this frame, and the frame these were set in. */
        float reach;long frame=-1;
        /** The world tick it is ready again. */
        long ready;
        final GoldSounds.Run sound=new GoldSounds.Run(SOUND);
        /** Its blow's sound (null: not begun, or not heard here), whether it was asked for, and whether this client has judged if it strikes. */
        StandAttack.Heavy blow;boolean blowAsked,blowJudged;
        /** Drawn here as its user's key went down (the local player's): its press's tick here, the server's start once told (MIN_VALUE: not yet), and the ready it had before (back to it if the server never threw it). */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        boolean is(long s){return start==s||serverStart==s;}
        Punch(long start,long serverAge,long received,float yaw,float aim,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.aim=aim;this.seed=seed;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        /** When it is back in its guard (seconds on its clock). */
        float end(){return Float.isNaN(stopped)?GUARDED:Math.min(GUARDED,stopped+CUT);}
        public boolean landed(){return !Float.isNaN(landedAt);}
        /** Whether it got through to whom it met (struck, or through their guard). */
        public boolean hit(){return did==StoneFreePunch.STRUCK||did==StoneFreePunch.GUARDED;}
        /** Whether a guard took it (all of it, or all but what goes through). */
        public boolean guarded(){return did==StoneFreePunch.GUARDED||did==StoneFreePunch.PERFECT;}
        public int struck(){return struck;}
        public int did(){return did;}
        public int seed(){return seed;}
        public float yaw(){return yaw;}
        public float stopped(){return stopped;}
        public float landedAt(){return landedAt;}
    }
    private static final Map<UUID,Punch> PUNCHES=new HashMap<>();
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("stone_free_punch",StonePunch::undo));
    private static Object world;
    private static boolean heldR;
    private static long frames;
    private StonePunch(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StoneFreePunch.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();
            UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat(),aim=b.readFloat();long ready=b.readLong();
            int struck=b.readInt(),did=b.readByte();
            if(!Float.isFinite(yaw))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                event(mc,user,type,start,serverNow,yaw,aim,ready,struck,did);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{for(var p:PUNCHES.values())hush(mc,p);PUNCHES.clear();world=null;heldR=false;}));
        ClientTickEvents.END_CLIENT_TICK.register(StonePunch::tick);
    }
    /**
     * Another world than the punches kept here were thrown in: they are let go, their sounds stopped. Asked every tick, as R
     * goes down and as the server's word comes, so the world is known before the first punch of a session: were it only learnt
     * from the server's first word (as it was while this was written, 2.200.0), that word would let go the very punch R had
     * just begun here, and the punch would begin again from the word, its sound a second time.
     */
    private static void changed(MinecraftClient mc){
        if(world==mc.world)return;
        for(var p:PUNCHES.values())hush(mc,p);
        PUNCHES.clear();world=mc.world;
    }
    /** The sounds, on their punches' clocks: loud for its user and whom it lands on. */
    private static void tick(MinecraftClient mc){
        if(mc.world==null)return;
        changed(mc);
        if(mc.isPaused())return;
        for(var e:PUNCHES.entrySet()){
            var p=e.getValue();float t=p.age(0);if(t>LENGTH+2)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(e.getKey())||mc.player.getId()==p.struck);
            float volume=GoldSounds.volume(mc,ours,user==null?null:user.getPos(),p.struckFeet);
            p.sound.tick(mc,t,volume);
            blow(mc,p,user,t,volume);
        }
    }
    /** Both of a punch's sounds stopped at once (its world is gone). */
    private static void hush(MinecraftClient mc,Punch p){
        p.sound.stop(mc);
        if(p.blow!=null){mc.getSoundManager().stop(p.blow);p.blow=null;}
    }
    /**
     * The blow's sound on a punch's clock: begun (silent) BLOW_LEAD before its fist lands, unless the punch was stopped
     * or is heard too late for it; a tick before it lands, this client's own judgement of whether someone is in its way
     * (the server's word, when it has come, is gone by instead: {@link #event}).
     */
    private static void blow(MinecraftClient mc,Punch p,PlayerEntity user,float t,float volume){
        if(!p.blowAsked&&t+.026f>=CONTACT-BLOW_LEAD){
            p.blowAsked=true;
            if(Float.isNaN(p.stopped)&&t<CONTACT&&volume*BLOW_VOLUME>.01f){
                p.blow=new StandAttack.Heavy(dev.sangwoo.celestialfall.CelestialFall.id("star_platinum_heavy_hit"),true,volume*BLOW_VOLUME);
                mc.getSoundManager().play(p.blow);
                if(p.landed())p.blow.strike(p.hit());
            }
        }
        if(p.blow!=null&&!p.blowJudged&&t+.026f>=CONTACT-.05f){
            p.blowJudged=true;
            if(!p.landed()&&Float.isNaN(p.stopped))p.blow.strike(first(mc,user,p.yaw)!=null);
        }
    }
    private static void event(MinecraftClient mc,UUID id,int type,long start,long serverNow,float yaw,float aim,long ready,int struck,int did){
        var p=PUNCHES.get(id);
        switch(type){
            case StoneFreePunch.PUNCH->{
                // the local player's, predicted here: the punch drawn here that it is now knows the server's start; one
                // this client never drew is drawn from the word, and the prediction takes it up
                if(own(mc,id)){
                    long here=PREDICTION.began(start,mc.world.getTime());
                    if(here==CastPrediction.NONE){PREDICTION.took(start,mc.world.getTime());p=PUNCHES.get(id);}
                    else if(p!=null&&p.here&&p.pressedAt==here){p.serverStart=start;p.ready=ready;return;}
                }
                if(p!=null){p.sound.cut();if(p.blow!=null)p.blow.fade();}
                p=new Punch(start,serverNow-start,StandRush.ticks,yaw,aim,(int)(start*31+id.getLeastSignificantBits()));
                p.ready=ready;
                var user=mc.world.getPlayerByUuid(id);var first=user==null?null:first(mc,user,yaw);
                p.target=first==null?-1:first.getId();
                PUNCHES.put(id,p);begun(id,p);
            }
            case StoneFreePunch.LANDED->{
                if(p==null||!p.is(start))return;
                p.ready=ready;p.landedAt=GoldCasts.when(p.here,serverNow,start,p.age(0));p.struck=struck;p.did=did;
                // its blow sounds if it got through to someone (this client's guess until now)
                if(p.blow!=null){p.blow.strike(p.hit());p.blowJudged=true;}
                // from where its fist was flying to where it landed
                p.from=p.to;
                if(mc.world.getEntityById(struck) instanceof LivingEntity e){p.struckFeet=e.getPos();p.struckWidth=e.getWidth();p.struckHeight=e.getHeight();}
            }
            case StoneFreePunch.STOPPED->{
                if(p==null)return;
                p.ready=ready;if(Float.isNaN(p.stopped))p.stopped=Math.max(0,p.age(0));
                if(!p.landed()){p.sound.cut();if(p.blow!=null)p.blow.fade();}
            }
            default->{}
        }
    }

    /** A punch begins to be drawn; (2.238.0) time can be erased out of it while it is on (King Crimson's clone struck: TimeSkips), once the server tells of it. */
    private static void begun(UUID id,Punch p){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.blow(id,StoneFreeRules.PUNCH_CONTACT,StoneFreeRules.PUNCH_LENGTH,()->PUNCHES.get(id)!=p||!Float.isNaN(p.stopped)||p.here&&p.serverStart==Long.MIN_VALUE?-1:Math.round(p.age(0)*20),n->p.received-=n);
    }

    // ───────────────────────────── the pose ─────────────────────────────

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    /** How far wound up it is {@code t} seconds in (0 in its guard, 1 wound up). */
    static float wind(float t){return smooth(t/WOUND);}
    /** How far thrown out straight its arm is (0 wound up, 1 straight out): off fast and settling in. */
    static float thrown(float t){return StandPunch.burst((t-LOAD)/(THROWN-LOAD));}
    /** How far out the cord has run (0 none of it, 1 its fist where it lands): faster and faster, fastest as it lands. */
    static float run(float t){float u=MathHelper.clamp((t-RUN)/(CONTACT-RUN),0,1);return (float)Math.pow(u,1.7);}
    /** How far wound back in it is after the blow (0 held out, 1 all of it back in the arm). */
    static float reel(float t){return smooth((t-HELD)/(REELED-HELD));}
    /** How far back in its guard it is after the blow (0 its arm out, 1 in its guard), or after it was stopped short at {@code stopped} (NaN: it was not). */
    static float back(float t,float stopped){
        float k=smooth((t-REELED)/(GUARDED-REELED));
        return Float.isNaN(stopped)?k:Math.max(k,smooth((t-stopped)/CUT));
    }
    /** How far of the way to where it lands its fist is {@code t} seconds in (0 its arm whole, 1 there). */
    public static float reach(float t,float stopped){
        float at=Float.isNaN(stopped)?t:Math.min(t,stopped);
        float k=run(at)*(1-reel(t));
        return Float.isNaN(stopped)?k:k*(1-smooth((t-stopped)/CUT));
    }
    /** How much its right arm points at where its fist lands rather than where its stance holds it. */
    public static float aim(float t,float stopped){
        float at=Float.isNaN(stopped)?t:Math.min(t,stopped);
        return thrown(at)*(1-back(t,stopped));
    }
    /**
     * How loose the cord hangs (0 taut, 1 at its loosest): taut as it flies and holds, loose as it is wound back in or is
     * stopped short, and a little loose at once when it met no one ({@code missedAt}: when it landed on no one, NaN
     * otherwise).
     */
    public static float slack(float t,float stopped,float missedAt){
        float k=smooth((t-HELD+.06f)/.18f);
        if(!Float.isNaN(missedAt))k=Math.max(k,.5f*smooth((t-missedAt)/.1f));
        if(!Float.isNaN(stopped))k=Math.max(k,smooth((t-stopped)/.05f));
        return k;
    }
    public static void stances(float t,float stopped,float[] w){
        float at=Float.isNaN(stopped)?t:Math.min(t,stopped);
        float wind=wind(at),thrown=thrown(at),back=back(t,stopped);
        w[GUARD]+=(1-wind)*(1-thrown)*(1-back)+back;
        w[PUNCH_WIND]+=wind*(1-thrown)*(1-back);
        w[PUNCH]+=thrown*(1-back);
    }
    /** Whether punch {@code p} shows {@code t} seconds into it. */
    static boolean shows(Punch p,float t){return t>=0&&t<=p.end()+LINGER+RETURN;}
    /** How far round to the front of its user it is (0 at their shoulder, 1 in front). */
    static float engage(Punch p,float t){return StandPunch.burst(t/StandRush.RISE)*(1-smooth((t-p.end()-LINGER)/RETURN));}
    /** How much its fist's light has gathered {@code t} seconds in (0 to 1): up as it winds up, gone as it is thrown. */
    static float charge(Punch p,float t){
        float c=smooth((t-.05f)/.25f)*(1-thrown(t));
        return Float.isNaN(p.stopped)?c:c*(1-smooth((t-p.stopped)/CUT));
    }
    /** How far in front of its user it stands for this punch were it right in front of them (blocks): no nearer to the first one in its way than its arm is long (further off, the string does the rest). */
    static float place(Punch p){
        if(Float.isNaN(p.aim))return AHEAD;
        return MathHelper.clamp(p.aim+BITE-fistReach(),NEAR,AHEAD);
    }
    /** (2.201.0) How far round to its user's right front it stands for one {@code aim} blocks ahead of them (NaN: no one; 0 right in front, 1 at SIDE and OUT). */
    static float aside(float aim){return Float.isNaN(aim)?1:smooth((aim-SIDE_NEAR)/(SIDE_FROM-SIDE_NEAR));}
    /**
     * (2.201.0) Where it stands for this punch, from its user's feet and the way they face: blocks ahead of them, blocks
     * to their right, and how far it turns in from the way they face (degrees to its left) to face where its fist goes.
     */
    static float[] stand(Punch p){
        float k=aside(p.aim),far=place(p)+(OUT-place(p))*k;
        double a=Math.toRadians(SIDE*k);
        float ahead=(float)(Math.cos(a)*far),right=(float)(Math.sin(a)*far);
        // where its fist goes: on its user's own line, to the one in the way or to the punch's full reach
        float to=Float.isNaN(p.aim)?(float)StoneFreeRules.PUNCH_REACH:p.aim+BITE;
        float turn=right<1e-4f?0:(float)Math.toDegrees(Math.atan2(right,Math.max(.05f,to-ahead)));
        return new float[]{ahead,right,turn};
    }
    /** How far ahead of the stand's feet its right fist reaches with its arm out straight and whole (blocks, at its size 1). */
    static float fistReach(){return StoneRush.grown(PUNCH,1,ARMS)[0];}
    /** Where its right fist's knuckles are {@code t} seconds in with its arm whole (blocks ahead, to its right and up from its feet, at its size 1): where its light gathers as it winds up. */
    static float[] fist(Punch p,float t){
        float[] w=new float[NAMES.size()];stances(t,p.stopped,w);
        float size=arms(p,t);float[] out=new float[3];
        for(int s:new int[]{GUARD,PUNCH_WIND,PUNCH}){
            if(w[s]<=0)continue;
            float[] f=StoneRush.grown(s,1,size);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[s];
        }
        return out;
    }
    /** How big its arms are {@code t} seconds in. */
    static float arms(Punch p,float t){return 1+(ARMS-1)*smooth(t/StandRush.RISE)*(1-back(t,p.stopped));}
    /**
     * Its stances over the pose it had and where it stands through the punch (its arm's own turn and the cord are {@link
     * #arm}'s, once the body is put there). Returns whether the punch shows.
     */
    static boolean pose(Punch p,float delta,StoneFreeLook look,GoldRush.Shape shape,float[] scratch){
        float t=p.age(delta);if(!shows(p,t))return false;
        java.util.Arrays.fill(scratch,0);
        stances(t,p.stopped,scratch);
        float in=smooth(t/TAKE)*(1-smooth((t-p.end()-LINGER)/RETURN));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        float size=arms(p,t);
        look.armL=look.armL*(1-in)+size*in;look.armR=look.armR*(1-in)+size*in;
        // (2.201.0) at its user's right front, turned to face where its fist goes (the place is told round the way it faces)
        float[] stand=stand(p);
        shape.engage=engage(p,t);shape.yaw=MathHelper.wrapDegrees(p.yaw-stand[2]);shape.raise=RAISE;shape.inward=0;
        shape.ahead=(float)Math.hypot(stand[0],stand[1]);shape.side=(float)Math.toDegrees(Math.atan2(stand[1],stand[0]))+stand[2];
        return true;
    }

    // ───────────────────────────── where its fist goes ─────────────────────────────

    /** The first one in the punch's way as this client sees them (the server's StoneFreePunch.first, as they stand here now), or null. */
    static LivingEntity first(MinecraftClient mc,PlayerEntity user,float yaw){
        if(user==null||mc.world==null)return null;
        var at=user.getPos();var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StoneFreeRules.PUNCH_REACH+2),e->
            e!=user&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            var d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!StoneFreeRules.punchLane(ahead,d.dotProduct(right),d.y,half)||!user.canSee(e))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** How far ahead (blocks along {@code yaw}) the first one in the way stands on this client, to the near side of their body, or NaN (what the server tells as the punch begins). */
    static float aim(MinecraftClient mc,PlayerEntity user,float yaw,LivingEntity first){
        if(first==null||user==null)return Float.NaN;
        return (float)(first.getPos().subtract(user.getPos()).dotProduct(Vec3d.fromPolar(0,yaw))-first.getWidth()*.5);
    }
    /**
     * Where on a body its fist lands, thrown from {@code shoulder}: at the shoulder's height as far as their body allows
     * (no lower than BODY_LOW of their height, no higher than BODY_HIGH), BITE into the side of them that faces it.
     */
    public static Vec3d onBody(Vec3d shoulder,Vec3d feet,float width,float height){
        double y=MathHelper.clamp(shoulder.y,feet.y+height*BODY_LOW,feet.y+height*BODY_HIGH);
        double dx=shoulder.x-feet.x,dz=shoulder.z-feet.z,far=Math.sqrt(dx*dx+dz*dz),out=Math.max(0,width*.5-BITE);
        if(far<1e-6)return new Vec3d(feet.x,y,feet.z);
        // (never past the shoulder itself: one standing right on it is met where it is)
        out=Math.min(out,far);
        return new Vec3d(feet.x+dx/far*out,y,feet.z+dz/far*out);
    }
    /** Where its right shoulder's joint is, its arm thrown out: the stand's feet at {@code at}, facing {@code yaw}, {@code scale} big. */
    public static Vec3d shoulder(Vec3d at,float yaw,float scale){
        float[] s=StoneRush.shoulders()[PUNCH][1];
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
        // ahead along (fx, fz); its right is (-fz, fx)
        return at.add((fx*s[0]-fz*s[1])*scale,s[2]*scale,(fz*s[0]+fx*s[1])*scale);
    }
    /**
     * With no one in its way: level, to the place the punch's full reach ahead of its user on their own line (the
     * server's lane is measured from them; (2.201.0) the stand stands to their side, and its fist goes where they aimed,
     * not past it on a line of its own), or WALL short of the first block in the way: on their line, and then between
     * its shoulder and there.
     */
    static Vec3d free(MinecraftClient mc,PlayerEntity user,Vec3d home,Vec3d shoulder,float yaw){
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
        var from=new Vec3d(home.x,shoulder.y,home.z);
        var end=from.add(fx*StoneFreeRules.PUNCH_REACH,0,fz*StoneFreeRules.PUNCH_REACH);
        if(user==null||mc==null||mc.world==null)return end;
        var hit=mc.world.raycast(new RaycastContext(from,end,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,user));
        if(hit.getType()==HitResult.Type.BLOCK){
            double d=Math.max(.3,hit.getPos().distanceTo(from)-WALL);
            end=from.add(fx*d,0,fz*d);
        }
        hit=mc.world.raycast(new RaycastContext(shoulder,end,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,user));
        if(hit.getType()!=HitResult.Type.BLOCK)return end;
        double whole=end.distanceTo(shoulder);
        if(whole<1e-6)return end;
        double d=Math.max(Math.min(.3,whole),hit.getPos().distanceTo(shoulder)-WALL);
        return shoulder.lerp(end,Math.min(1,d/whole));
    }
    /** (2.201.0) How hard its thread quivers {@code t} seconds in, its blow landed at {@code landedAt} (NaN: not yet) on someone or on no one: in at once, dying away, none of it once it hangs loose. */
    public static float quiver(float t,float landedAt,boolean met,float slack){
        if(Float.isNaN(landedAt)||t<=landedAt)return 0;
        float since=t-landedAt;
        return (met?1:QUIVER_MISSED)*(1-(float)Math.exp(-since/QUIVER_IN))*(float)Math.exp(-since/QUIVER_OUT)*(1-slack);
    }
    /** (2.201.0) How much ripples run down its thread {@code t} seconds in: as it runs out, none left as its fist arrives. */
    public static float ripple(float t,float stopped){
        float at=Float.isNaN(stopped)?t:Math.min(t,stopped);
        float k=smooth((at-RUN)/RIPPLE_IN)*(1-run(at));
        return Float.isNaN(stopped)?k:k*(1-smooth((t-stopped)/CUT));
    }
    /**
     * The punch's arm this frame, once its body is put where it stands ({@code at}, facing {@code yaw}): where its fist
     * is thrown to, how much its arm points there and how far of the way its fist has gone, into {@code look} (the place
     * measured from {@code at}), and how its thread hangs, ripples and quivers.
     */
    static void arm(MinecraftClient mc,Punch p,PlayerEntity user,float delta,StoneFreeLook look,Vec3d at,float yaw){
        float t=p.age(delta);
        float aim=aim(t,p.stopped),reach=reach(t,p.stopped);
        if(aim<=0&&reach<=0){look.aim=0;look.reach=0;look.quiver=0;look.ripple=0;p.reach=0;p.fist=null;return;}
        var shoulder=shoulder(at,yaw,look.scale);
        var home=user.getLerpedPos(delta);
        Vec3d to;boolean away=false;
        if(p.landed()){
            to=p.struckFeet!=null?onBody(shoulder,p.struckFeet,p.struckWidth,p.struckHeight):free(mc,user,home,shoulder,p.yaw);
            // (2.241.0) knocked away by King Crimson's heavy blows (the server names whom it was thrown at all the same): stopped
            // at the fists, short of the body
            if(p.did==StoneFreePunch.NOBODY){var stop=CrimsonHeavy.before(user,shoulder,to);away=stop!=to;to=stop;}
            if(p.hitAt==null&&Float.isNaN(p.stopped))p.hitAt=to;
            // from where it was flying to, over a moment: nothing of it jumps if the server's word is not this client's guess
            float k=smooth((t-p.landedAt)/SETTLE);
            if(k<1&&p.from!=null)to=p.from.lerp(to,k);
        }else{
            var e=p.target<0||mc.world==null?null:mc.world.getEntityById(p.target);
            to=e instanceof LivingEntity l&&l.isAlive()?onBody(shoulder,l.getLerpedPos(delta),l.getWidth(),l.getHeight()):free(mc,user,home,shoulder,p.yaw);
            to=CrimsonHeavy.before(user,shoulder,to);
            p.to=to;
        }
        look.aim=aim;look.reach=reach;
        look.toX=(float)(to.x-at.x);look.toY=(float)(to.y-at.y);look.toZ=(float)(to.z-at.z);
        look.slack=slack(t,p.stopped,p.landed()&&(p.struckFeet==null||away)?p.landedAt:Float.NaN);look.spin=t;
        look.quiver=quiver(t,p.landedAt,p.struckFeet!=null||away,look.slack);look.ripple=ripple(t,p.stopped);
        // for its light (StonePunchFx): its shoulder, and its knuckles as far along as they are drawn
        double far=to.distanceTo(shoulder),whole=look.armR*StoneThreads.knuckles()*look.scale;
        double along=far<1e-6?0:Math.min(1,(Math.min(whole,far)+reach*Math.max(0,far-whole))/far);
        p.shoulder=shoulder;p.fist=shoulder.lerp(to,along);p.reach=reach;p.frame=frames;p.feet=at;
        if(p.landed())p.to=to;
    }
    /**
     * (2.204.0) How hard Stone Free's strong punch shakes this client's camera now (degrees, 0 if none; KagenoCamera):
     * its user's and whom it struck, as its blow lands on someone (through a guard less; not when it meets no one or a
     * perfect guard takes it all). It comes in over a frame or two and dies away ({@link DiamondRushHits#bump}), from
     * the moment its blow's burst begins here.
     */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return 0;
        float most=0;
        for(var e:PUNCHES.entrySet()){
            var p=e.getValue();
            if(!e.getKey().equals(mc.player.getUuid())&&p.struck!=mc.player.getId())continue;
            most=Math.max(most,shake(p.age(delta),p.landedAt,p.did,p.stopped));
        }
        return most;
    }
    /** The same for one punch: {@code t} on its clock, its blow landed at {@code landedAt} (NaN: not yet) having done {@code did}, stopped at {@code stopped} (NaN: not). */
    static float shake(float t,float landedAt,int did,float stopped){
        if(Float.isNaN(landedAt)||did!=StoneFreePunch.STRUCK&&did!=StoneFreePunch.GUARDED||!Float.isNaN(stopped)&&stopped<landedAt||t>landedAt+.7f)return 0;
        return SHAKE*(did==StoneFreePunch.GUARDED?SHAKE_GUARDED:1)*DiamondRushHits.bump(t,landedAt,SHAKE_TAU);
    }
    /** A frame begins (StonePresence): what {@link #arm} sets is this frame's. */
    static void frame(){frames++;}
    /** Whether this punch's arm was drawn this frame (its {@code fist}, {@code shoulder} and {@code to} are this frame's). */
    static boolean drawn(Punch p){return p.frame==frames&&p.fist!=null;}

    // ───────────────────────────── what others ask ─────────────────────────────

    /** Whether the server takes Stone Free's R (one of 2.200.0's says so, StoneFreePunch.ENGINE) through the engine's input. */
    static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(StoneFreePunch.ENGINE);}
    /** Whether {@code id} is the local player's, its punch predicted here. */
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&engine();}
    /**
     * R pressed here: the punch begins at once if it may as far as this client knows (the stand out, its user free as the
     * engine has it, no rush and no punch of its on, it ready again; the cooldown's edge left to the server); (2.222.0) a
     * punch of its basic attack in flight stops short (StoneCombo.yieldTo, as the server's StoneFreeAttack.yieldTo). What
     * it did.
     */
    private static int predict(MinecraftClient mc){
        changed(mc);
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();var old=PUNCHES.get(id);
        boolean free=StandManager.stoneFree(pl)&&StonePresence.out(pl)&&EngineClient.free()&&!StandRush.localRushing()&&!localPunching()&&!StoneSever.localSevering()&&!StoneLasso.localLassoing()&&!StoneBeatdown.localOpening();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            StoneCombo.yieldTo(now);
            float yaw=MathHelper.wrapDegrees(pl.getYaw());
            if(old!=null){old.sound.cut();if(old.blow!=null)old.blow.fade();}
            var first=first(mc,pl,yaw);
            var p=new Punch(now,0,StandRush.ticks,yaw,aim(mc,pl,yaw,first),(int)(now*31+id.getLeastSignificantBits()));
            p.here=true;p.pressedAt=now;p.prior=old==null?0:old.ready;p.ready=p.prior;p.target=first==null?-1:first.getId();
            PUNCHES.put(id,p);begun(id,p);
        }
        return did;
    }
    /** A punch predicted here that the server never threw (CastPrediction: {@code start} its press's tick here): it stops short, its sound cut, its cooldown as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var p=PUNCHES.get(mc.player.getUuid());
        if(p==null||!p.here||p.pressedAt!=start||p.serverStart!=Long.MIN_VALUE)return;
        if(Float.isNaN(p.stopped))p.stopped=Math.max(0,p.age(0));
        p.sound.cut();if(p.blow!=null)p.blow.fade();p.ready=p.prior;
    }
    /** Whether the local player's stand is throwing this punch now as far as this client knows (the server's StoneFreePunch.punching: its rush waits for it). */
    public static boolean localPunching(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var p=PUNCHES.get(mc.player.getUuid());
        return p!=null&&Float.isNaN(p.stopped)&&p.age(0)<LENGTH;
    }
    /** For the checks: this player's punch as drawn here or not ("here/bound@age", "word@age", "none") and its prediction's counters. */
    public static String predictedDescribe(UUID id){
        var p=PUNCHES.get(id);
        return (p==null?"none":String.format(java.util.Locale.ROOT,p.here?(p.serverStart!=Long.MIN_VALUE?"bound@%.2f":"here@%.2f"):"word@%.2f",p.age(0)))+"["+GoldCasts.counters(PREDICTION)+"]";
    }
    /** This player's punch (null if none was heard). */
    public static Punch of(UUID id){return PUNCHES.get(id);}
    /** Everyone's punches heard, with theirs. */
    static Map<UUID,Punch> all(){return PUNCHES;}
    /** The world tick this player's R is ready again (0 if none was thrown). */
    public static long ready(UUID id){var p=PUNCHES.get(id);return p==null?0:p.ready;}
    /** This player's stand is not Stone Free: its cooldown is gone, as the server forgets it. */
    public static void forget(UUID id){var p=PUNCHES.get(id);if(p!=null)p.ready=0;}
    /** For the checks: this player's punch as "age,landed,struck,did,stopped,sounds,reach,blow" (blow: how loud its blow's sound is now, -1 if it has none), or null. */
    public static String describe(UUID id,float delta){
        var p=PUNCHES.get(id);if(p==null)return null;
        return String.format(java.util.Locale.ROOT,"%.2f,%d,%d,%d,%d,%d,%.2f,%.2f",p.age(delta),p.landed()?1:0,p.struck,p.did,Float.isNaN(p.stopped)?0:1,p.sound.heard(),p.reach,p.blow==null?-1f:p.blow.loudness());
    }
    /** For the checks: this player's punch's shoulder, its knuckles, where they are thrown to and the stand's feet as last drawn (the world's), or null. */
    public static Vec3d[] drawnAt(UUID id){var p=PUNCHES.get(id);return p==null||p.fist==null?null:new Vec3d[]{p.shoulder,p.fist,p.to,p.feet};}

    /** R for Stone Free's user on the map: its strong punch, if the stand is out. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=GLFW.GLFW_KEY_R||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldR)return false;heldR=false;return true;}
        if(heldR)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.stoneFree(mc.player))return false;
        heldR=true;
        if(StonePresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            BotandCamera.prepareInteraction();
            // the way it goes is the way the player faces now: the turn goes to the server before the press
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            EngineClient.skill(PREDICTION,SkillKeys.R,0,null,predict(mc));
        }
        return true;
    }
}
