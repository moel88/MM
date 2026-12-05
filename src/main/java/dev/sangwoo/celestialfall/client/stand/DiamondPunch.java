package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondPunch;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;

/**
 * Crazy Diamond's R, the blow that comes back, as it is drawn (2.171.0; CrazyDiamondRules has the user's words). The
 * server throws it (CrazyDiamondPunch: when it began, the way it goes, how far off the first one in its way stands,
 * what it did as it landed and where a piece of the floor will pull them back to, the pull and its end); here is what
 * the stand does through it, on the punch's own clock: it comes round to the front of its user and from its guard winds
 * up (its right fist drawn far back past its shoulder, its body turned with it, its left held out at whoever it is for),
 * holds there a moment, loaded, then drives the right fist out faster and faster with its whole body behind it ("도라!"),
 * landing as the server's blow does, and stops dead at full stretch. Whom it struck it holds out at until the floor is
 * mended (PULL_AFTER on); then as the piece of the floor in them drags them home it draws its fist back hard, faster and
 * faster with them (YANK of the way back to its wound-up pose, stepping back a little), stopping dead as they arrive;
 * then its guard, its user's shoulder. Nobody struck (or a guard in the way) it is back in its guard as Gold
 * Experience's overdrive is. Stopped short it turns back to the guard at once. R is the key (Crazy Diamond's user's on
 * the map), the press going in the engine's input and the punch begun here at once ({@link #PREDICTION}).
 * <p>
 * Whom it throws ({@link Flung}: by their body here) lean back with the blow as they fly; whom a piece of the floor drags
 * home lean on into it chest first, and stand up again with a jolt as they are set down where they were struck. The
 * local player dragged home is moved there by their own client ({@link #drive}, as Star Platinum's inhale drags them),
 * along the server's way (CrazyDiamondRules.pullAt), from where they are as they hear of it; their keys do nothing until
 * they are home.
 * <p>
 * Its sound is the user's recording ("도~라!" with its blow in it, tools/stand/cut_dora_punch.py), played SOUND_AT into
 * the punch so its blow falls on the frame the fist lands; stopped short before, it fades out. It plays whether the
 * fist lands on anyone or not; no other sound is made for it (no hit sound: the recording has its own).
 */
public final class DiamondPunch {
    /** Seconds on the punch's clock: wound up, loaded until, the blow lands (the server's PUNCH_CONTACT), held out until (nobody pulled), back in its guard, its length on the server. */
    static final float WOUND=.3f,LOAD=.44f,CONTACT=CrazyDiamondRules.PUNCH_CONTACT/20f,HELD=.9f,GUARDED=1.24f,LENGTH=CrazyDiamondRules.PUNCH_LENGTH/20f;
    /** Seconds: stopped short it is back in its guard; it stays a moment in front once in its guard and then goes back; its stances take over from the pose it had. */
    static final float CUT=.15f,LINGER=.12f,RETURN=.4f,TAKE=.1f;
    /** The latest its fist is held out not knowing what its blow did (seconds: the word of it lost or very late). */
    static final float CAP=1.6f;
    /** How much higher than at its user's shoulder it floats in front (its rush's), and how big its arms are through it. */
    static final float RAISE=DiamondRush.RAISE,ARMS=1.12f;
    /** How far in front of its user it stands with no one in its way, and no nearer nor further than (blocks); how deep its fist goes into whom it meets. */
    static final float AHEAD=1.05f,NEAR=.75f,FAR=2.1f,BITE=.15f;
    /** Seconds from its blow to the floor mended (the pull begun), and the pull's length (the server's PULL_AFTER and PULL_TICKS). */
    static final float PULL_AFTER=CrazyDiamondRules.PULL_AFTER/20f,PULL=CrazyDiamondRules.PULL_TICKS/20f;
    /**
     * How far back its fist is drawn as the piece drags them home (of the way to its wound-up pose: all of it, 2.171.1),
     * how long it takes (seconds: snapped back at once as the pull begins, fastest at first, as fast at first as the blow
     * was as it landed: no faster, or its body jumps), how far back it steps (blocks), and how long it then takes to its
     * guard (seconds). Until 2.171.0 it drew back .6 of the way with them, faster and faster: it did not read as the yank
     * that drags them.
     */
    static final float YANK=1f,YANK_TIME=.2f,STEP_BACK=.45f,BACK_HOME=.3f;
    /** Where the blow is in its sound's file (seconds: tools/stand/cut_dora_punch.py's IMPACT_AT), so when it is played: the blow as the fist lands. */
    static final float IMPACT_AT=.4f,SOUND_AT=CONTACT-IMPACT_AT;
    static final GoldSounds.Cue[] SOUND={new GoldSounds.Cue(SOUND_AT,"crazy_diamond_punch",1)};
    /** How far a thrown body leans back with the blow (degrees: struck, through a guard); dragged home, DiamondRestore.lean. */
    static final float LEAN_STRUCK=24,LEAN_GUARDED=12;
    /** How long a thrown one is kept here after their blow (seconds: their piece's light and its fall played out). */
    static final float FLUNG_KEEP=3.5f;

    /** A punch as heard. */
    public static final class Punch {
        public final long start;final long serverAge,received;final float yaw,aim;final int seed;
        /** Its clock (seconds) when it was stopped short (NaN: it was not) and when its blow landed as heard here (NaN: not yet). */
        float stopped=Float.NaN,landedAt=Float.NaN;
        /** Whom its blow met (entity id, -1 no one) and what it did there (CrazyDiamondPunch: NOBODY, PERFECT, GUARDED, STRUCK). */
        int struck=-1,did=CrazyDiamondPunch.NOBODY;
        /** Where on them it landed (their near side at its height), as its blow was heard. */
        Vec3d struckAt;
        /** When the piece of the floor fell out of whom it struck before it could pull them (seconds on its clock; NaN: it did not). */
        float droppedAt=Float.NaN;
        /** The world tick it is ready again. */
        long ready;
        /** Its shout. */
        final GoldSounds.Run sound=new GoldSounds.Run(SOUND);
        /**
         * Drawn here as its user's key went down (the local player's): its press's tick here (its {@link #start} too),
         * the server's start once told (MIN_VALUE: not yet), and the ready it had before (back to it if the server never
         * threw it).
         */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** Whether the piece it left began to pull whom it struck home (the server's word). */
        boolean pulled;
        boolean is(long s){return start==s||serverStart==s;}
        Punch(long start,long serverAge,long received,float yaw,float aim,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.aim=aim;this.seed=seed;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        public boolean landed(){return !Float.isNaN(landedAt);}
        public int struck(){return struck;}
        public int did(){return did;}
        public int seed(){return seed;}
        public float yaw(){return yaw;}
        /** Whether its blow went through a guard (blue), or a perfect guard took it. */
        boolean guarded(){return did==CrazyDiamondPunch.GUARDED||did==CrazyDiamondPunch.PERFECT;}
        /** When its fist begins to draw back as the piece pulls them home (seconds on its clock; NaN: it does not): its blow heard landing on them, PULL_AFTER on. */
        float yank(){
            if(did!=CrazyDiamondPunch.STRUCK||!landed()||!Float.isNaN(stopped))return Float.NaN;
            float y=landedAt+PULL_AFTER;
            // fallen out of them before the pull, or as it was due (heard a moment after its time here, with no pull begun)
            return !Float.isNaN(droppedAt)&&(droppedAt<y||!pulled)?Float.NaN:y;
        }
        /** When it starts back to its guard (seconds on its clock): stopped short, once whom it struck is home, or once its blow is over. */
        float backFrom(){
            if(!Float.isNaN(stopped))return stopped;
            if(!landed())return CAP;
            float y=yank();
            if(!Float.isNaN(y))return y+PULL;
            if(did==CrazyDiamondPunch.STRUCK)return Float.isNaN(droppedAt)?CAP:Math.min(CAP+PULL_AFTER,Math.max(HELD,droppedAt));
            return Math.min(CAP,Math.max(HELD,landedAt));
        }
        /** How long it takes back to its guard (seconds). */
        float backTime(){return !Float.isNaN(stopped)?CUT:!Float.isNaN(yank())?BACK_HOME:GUARDED-HELD;}
        /** When it is back in its guard (seconds on its clock). */
        float end(){return backFrom()+backTime();}
    }
    /**
     * One the punch threw (by their body here): the way it threw them, whether a piece of the floor is in them (struck;
     * else a guard took the blow and nothing pulls them back), where they are pulled back to, and their own clock from
     * their blow as heard here. The pull is the server's at its fixed time (PULL_AFTER on, PULL long), unless the piece
     * fell out of them first ({@link #droppedAt}).
     */
    public static final class Flung {
        final UUID user;final int target;final float yaw;final boolean struck;final Vec3d home;final int seed;final long received;
        /** Seconds on its clock the piece fell out of them (NaN: it did not); where they were as the pull began (the server's word; null: not heard). */
        float droppedAt=Float.NaN;Vec3d from;
        /** (for the effects) where the piece sat in them as it fell out, and the way it was going. */
        Vec3d fellFrom,fellWay;
        /** How near home the game has drawn them since they were home on the piece's way ({@link #offset}; -1: not yet), and when they were let go (seconds on their clock; NaN: not yet). */
        double nearest=-1;float letAt=Float.NaN;
        Flung(UUID user,int target,float yaw,boolean struck,Vec3d home,int seed,long received){this.user=user;this.target=target;this.yaw=yaw;this.struck=struck;this.home=home;this.seed=seed;this.received=received;}
        /** Seconds since their blow was heard here. */
        public float age(float delta){return (StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        /**
         * Whether the piece pulls them home: struck, and it did not fall out of them before its pull began (the server
         * tells the one or the other on the tick the floor is mended, so a piece that falls out then is heard a moment
         * after the pull's time here: what tells them apart is whether the pull's own news came).
         */
        boolean pulls(){return struck&&(Float.isNaN(droppedAt)||from!=null);}
        /**
         * How much of the piece's pull is on them {@code t} seconds after their blow (2.171.1): all of it, unless it fell
         * out of them before it pulled (then gone over a tenth of a second from then: the word of it may come as the
         * yank has begun here).
         */
        float onto(float t){
            if(!struck)return 0;
            return !Float.isNaN(droppedAt)&&from==null?1-Ease.smooth(t,droppedAt,droppedAt+.1f):1;
        }
        /** Whether the piece is still in them {@code t} seconds after their blow. */
        boolean holds(float t){return struck&&t>=0&&(Float.isNaN(droppedAt)||t<droppedAt)&&(!pulls()||t<PULL_AFTER+PULL);}
        public boolean struck(){return struck;}
        public Vec3d home(){return home;}
        public float yaw(){return yaw;}
        public int seed(){return seed;}
        public int target(){return target;}
    }
    private static final Map<UUID,Punch> PUNCHES=new HashMap<>();
    private static final Map<Integer,Flung> FLUNG=new HashMap<>();
    /**
     * The local player's R as this client predicts it (engine.CastPrediction): begun here as R goes down if it may (the
     * stand out, its user free, no rush on, it ready again), the press going in the engine's input; the server's word
     * binds to it, one the server never threw stops short.
     */
    static final dev.sangwoo.celestialfall.engine.CastPrediction PREDICTION=dev.sangwoo.celestialfall.client.engine.EngineClient.register(
        new dev.sangwoo.celestialfall.engine.CastPrediction("crazy_diamond_punch",DiamondPunch::undo));
    /** The local player dragged home by a piece of the floor: from where they were as they heard of it, to where they were struck. */
    private static final class Drag {final int target;final Vec3d from,home;int steps;boolean let;Drag(int target,Vec3d from,Vec3d home){this.target=target;this.from=from;this.home=home;}}
    private static Drag drag;
    private static Object world;
    private static boolean heldR;
    private DiamondPunch(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(CrazyDiamondPunch.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            if(type==CrazyDiamondPunch.PULL||type==CrazyDiamondPunch.HOME||type==CrazyDiamondPunch.DROPPED){
                int target=b.readInt();long struck=b.readLong(),now=b.readLong();
                Vec3d from=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()),home=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
                mc.execute(()->{
                    if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                    if(world!=mc.world)clear();
                    piece(mc,type,target,struck,now,from,home);
                });
                return;
            }
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat(),aim=b.readFloat();long ready=b.readLong();
            int struck=b.readInt();int did=b.readUnsignedByte();
            double hx=b.readDouble(),hy=b.readDouble(),hz=b.readDouble();
            if(!Float.isFinite(yaw))return;
            Vec3d home=Double.isNaN(hx)?null:new Vec3d(hx,hy,hz);
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                if(world!=mc.world)clear();
                event(mc,user,type,start,serverNow,yaw,aim,ready,struck,did,home);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{for(var p:PUNCHES.values())p.sound.stop(mc);clear();heldR=false;}));
        ClientTickEvents.END_CLIENT_TICK.register(DiamondPunch::tick);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(DiamondPunch::render);
    }
    private static void clear(){PUNCHES.clear();FLUNG.clear();drag=null;world=MinecraftClient.getInstance().world;}
    /** The shouts, on their punches' clocks (loud for its user and whom it lands on); the thrown let go once their light has played out. */
    private static void tick(MinecraftClient mc){
        if(mc.world==null||mc.isPaused())return;
        if(world!=mc.world)clear();
        for(var e:PUNCHES.entrySet()){
            var p=e.getValue();float t=p.age(0);if(t>LENGTH+3)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(e.getKey())||mc.player.getId()==p.struck);
            p.sound.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos(),p.struckAt));
        }
        FLUNG.values().removeIf(f->f.age(0)>FLUNG_KEEP);
    }
    private static void event(MinecraftClient mc,UUID id,int type,long start,long serverNow,float yaw,float aim,long ready,int struck,int did,Vec3d home){
        var p=PUNCHES.get(id);
        switch(type){
            case CrazyDiamondPunch.PUNCH->{
                // the local player's, predicted here: the punch drawn here that it is now knows the server's start; one this
                // client never drew is drawn from the word, and the prediction takes it up
                boolean own=mc.player!=null&&mc.player.getUuid().equals(id)&&engine();
                if(own){
                    long here=PREDICTION.began(start,mc.world.getTime());
                    if(here==dev.sangwoo.celestialfall.engine.CastPrediction.NONE){PREDICTION.took(start,mc.world.getTime());p=PUNCHES.get(id);}
                    else if(p!=null&&p.here&&p.pressedAt==here){p.serverStart=start;p.ready=ready;return;}
                }
                if(p!=null)p.sound.cut();
                p=new Punch(start,serverNow-start,StandRush.ticks,yaw,aim,(int)(start*31+id.getLeastSignificantBits()));
                p.ready=ready;PUNCHES.put(id,p);
            }
            case CrazyDiamondPunch.LANDED->{
                if(p==null||!p.is(start))return;
                p.ready=ready;p.landedAt=GoldCasts.when(p.here,serverNow,start,p.age(0));p.struck=struck;p.did=did;
                if(mc.world.getEntityById(struck) instanceof LivingEntity e){
                    p.struckAt=nearSide(e,p.yaw,0);
                    // thrown along it (through a guard, or struck with a piece of the floor in them)
                    if(did==CrazyDiamondPunch.STRUCK||did==CrazyDiamondPunch.GUARDED)
                        FLUNG.put(struck,new Flung(id,struck,p.yaw,did==CrazyDiamondPunch.STRUCK&&home!=null,home,p.seed+struck*7919,StandRush.ticks));
                }
            }
            case CrazyDiamondPunch.STOPPED->{
                if(p==null)return;
                p.ready=ready;if(Float.isNaN(p.stopped))p.stopped=Math.max(0,p.age(0));
                if(!p.landed())p.sound.cut();
            }
            case CrazyDiamondPunch.READY->{if(p!=null&&p.is(start))p.ready=ready;}
            default->{}
        }
    }
    /** The pull's news: it begins (the local player's own client drags them), they are home, the piece fell out of them. */
    private static void piece(MinecraftClient mc,int type,int target,long struck,long now,Vec3d from,Vec3d home){
        var f=FLUNG.get(target);
        switch(type){
            case CrazyDiamondPunch.PULL->{
                if(f!=null)f.from=from;
                for(var p:PUNCHES.values())if(p.struck==target&&p.did==CrazyDiamondPunch.STRUCK)p.pulled=true;
                if(mc.player!=null&&mc.player.getId()==target)drag=new Drag(target,mc.player.getPos(),home);
            }
            case CrazyDiamondPunch.DROPPED->{
                if(f!=null&&Float.isNaN(f.droppedAt)){
                    float t=f.age(0);f.droppedAt=Math.max(0,t);
                    if(mc.world.getEntityById(target) instanceof LivingEntity e){f.fellFrom=pieceAt(e,f,0);f.fellWay=Vec3d.fromPolar(0,f.yaw);}
                }
                // whom it held is let go at once
                if(drag!=null&&drag.target==target)drag.let=true;
                // the stand that threw it is back in its guard from now
                for(var p:PUNCHES.values())if(p.struck==target&&p.did==CrazyDiamondPunch.STRUCK&&Float.isNaN(p.droppedAt))p.droppedAt=Math.max(0,p.age(0));
            }
            default->{}
        }
    }

    // ───────────────────────────── the stand ─────────────────────────────

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    /** How far wound up it is {@code t} seconds in (0 in its guard, 1 wound up). */
    static float wind(float t){return smooth(t/WOUND);}
    /** How far thrown its fist is (0 wound up, 1 at full stretch as the blow lands): faster and faster, fastest as it lands. */
    static float strike(float t){float u=MathHelper.clamp((t-LOAD)/(CONTACT-LOAD),0,1);return (float)Math.pow(u,1.6);}
    /** How far back to its guard it is (0 held out, 1 in its guard). */
    static float back(Punch p,float t){return smooth((t-p.backFrom())/p.backTime());}
    /** How far its fist is drawn back as the piece drags them home (0 to YANK): snapped back at once as the pull begins (fastest at first), held as it drags them. */
    static float yank(Punch p,float t){float y=p.yank();if(Float.isNaN(y))return 0;float u=1-Ease.unit(t,y,y+YANK_TIME);return YANK*(1-u*u);}
    /**
     * Adds the punch's stances {@code t} seconds into it into {@code w}: the guard, wound up, thrown (and drawn back part
     * of the way as it pulls them home), the guard again. Stopped short at {@code p.stopped} it turns back to the guard
     * from the pose it had got to then.
     */
    public static void stances(Punch p,float t,float[] w){
        float at=Float.isNaN(p.stopped)?t:Math.min(t,p.stopped);
        float wind=wind(at),strike=strike(at),back=back(p,t),yank=yank(p,t);
        w[GUARD]+=(1-wind)*(1-strike)*(1-back)+back;
        w[DORA_WIND]+=(wind*(1-strike)+strike*yank)*(1-back);
        w[DORA]+=strike*(1-yank)*(1-back);
    }
    /** Whether punch {@code p} shows {@code t} seconds into it. */
    static boolean shows(Punch p,float t){return t>=0&&t<=p.end()+LINGER+RETURN;}
    /** How far round to the front of its user it is (0 at their shoulder, 1 in front). */
    static float engage(Punch p,float t){return StandPunch.burst(t/DiamondRush.RISE)*(1-smooth((t-p.end()-LINGER)/RETURN));}
    /** How much its fist's light has gathered {@code t} seconds in (0 to 1): up as it winds up, gone as it is thrown. */
    static float charge(Punch p,float t){
        float c=smooth((t-.05f)/.3f)*(1-strike(t));
        return Float.isNaN(p.stopped)?c:c*(1-smooth((t-p.stopped)/CUT));
    }
    /** How far in front of its user it stands for this punch (blocks): so that its fist at full stretch goes BITE into the first one in its way. */
    static float place(Punch p){
        if(Float.isNaN(p.aim))return AHEAD;
        return MathHelper.clamp(p.aim+BITE-fistReach(),NEAR,FAR);
    }
    /** How far ahead of the stand's feet its right fist reaches as the blow lands (blocks, at its size 1). */
    static float fistReach(){return DiamondRush.grown(DORA,1,ARMS)[0];}
    /** How big its arms are {@code t} seconds in. */
    static float arms(Punch p,float t){return 1+(ARMS-1)*smooth(t/DiamondRush.RISE)*(1-back(p,t));}
    /** Where its right fist's knuckles are {@code t} seconds in (blocks ahead, to its right and up from its feet, at its size 1). */
    static float[] fist(Punch p,float t){
        float[] w=new float[NAMES.size()];stances(p,t,w);
        float size=arms(p,t);float[] out=new float[3];
        for(int s:new int[]{GUARD,DORA_WIND,DORA}){
            if(w[s]<=0)continue;
            float[] f=DiamondRush.grown(s,1,size);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[s];
        }
        return out;
    }
    /**
     * Punch {@code p} this frame on a look that already holds the stand's pose (beside its user, or a rush's): the punch's
     * stances take over from it (and give way again as it goes back), its arms grow, and {@code shape} says where it
     * stands (stepping back a little as it drags them home). Returns whether the punch shows.
     */
    static boolean pose(Punch p,float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch){
        float t=p.age(delta);if(!shows(p,t))return false;
        java.util.Arrays.fill(scratch,0);
        stances(p,t,scratch);
        float in=smooth(t/TAKE)*(1-smooth((t-p.end()-LINGER)/RETURN));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        float size=arms(p,t);
        look.armL=look.armL*(1-in)+size*in;look.armR=look.armR*(1-in)+size*in;
        shape.engage=engage(p,t);shape.yaw=p.yaw;shape.raise=RAISE;shape.side=0;shape.inward=0;
        shape.ahead=place(p)-STEP_BACK*(yank(p,t)/YANK)*(1-back(p,t));
        return true;
    }

    // ───────────────────────────── whom it throws ─────────────────────────────

    /** Where a blow the way {@code yaw} lands on {@code e} (their near side, {@code up} blocks over their middle), on their body as drawn. */
    static Vec3d nearSide(LivingEntity e,float yaw,float delta){
        Vec3d go=Vec3d.fromPolar(0,yaw),feet=e.getLerpedPos(delta);
        return feet.add(0,e.getHeight()*.62,0).subtract(go.multiply(e.getWidth()*.5*.85));
    }
    /** Where the piece of the floor sits in them (their chest, on the side the blow came from), on their body as drawn. */
    static Vec3d pieceAt(LivingEntity e,Flung f,float delta){return drawnFeet(e,delta).add(pieceOff(e,Vec3d.fromPolar(0,f.yaw)));}
    /**
     * How long after they are home one dragged is still drawn there by {@link #offset} (seconds: the game's smoothing of
     * what the server tells, three ticks, and room for a late word; held there it is drawn where the game has them anyway).
     */
    static final float SETTLE=.5f;
    /** How far the game's drawing of them may go off home again, once home, before {@link #offset} lets them go (blocks). */
    static final double GONE_OFF=.5;
    /** How long they take, let go, to slide over to where the game draws them (seconds). */
    static final float LET_GO=.15f;
    /**
     * Where one dragged home is drawn from where the game draws them (2.171.0; null: as the game draws them): on the
     * piece's way home by this client's clock of their blow (the server's own way, from where they were as it began to
     * where they were struck: CrazyDiamondRules.pullAt), and home for a moment after, while nothing else has taken them
     * far from it. The game draws what the server tells three ticks smoothed, behind it: in the first shots the piece
     * went down into the floor while the body it dragged was still 2.8 blocks off. Not this client's own player, whom
     * its own client drags.
     */
    public static Vec3d offset(Entity e,float delta){
        if(FLUNG.isEmpty()||e==null)return null;
        var f=FLUNG.get(e.getId());if(f==null)return null;
        if(e==MinecraftClient.getInstance().player)return null;
        return dragged(f,f.age(delta),e.getLerpedPos(delta),e.getPos());
    }
    /**
     * {@link #offset}'s own part: one thrown {@code t} seconds after their blow, the game drawing them at {@code drawn} this
     * frame and having them at {@code now} this tick.
     */
    static Vec3d dragged(Flung f,float t,Vec3d drawn,Vec3d now){
        if(f.from==null||f.home==null||!f.pulls()||t<PULL_AFTER)return null;
        float end=PULL_AFTER+PULL+SETTLE;
        double u=Math.min(1,(t-PULL_AFTER)/PULL),w=1;
        double[] at=CrazyDiamondRules.pullAt(f.from.x,f.from.y,f.from.z,f.home.x,f.home.y,f.home.z,u);
        if(u>=1){
            // home: held there while the game's drawing of them comes on home (it is three ticks behind, and the last of
            // the way is the fastest: some blocks off yet); let go once it goes off again (something else has them now),
            // or its while is over. Judged by where the game has them this tick, not this frame: a frame's place moves
            // within the tick, and the calls of one frame (where it is drawn, whether it is seen) would not agree. Let go,
            // they slide over to where the game draws them (taken off before the game had them home, that is some way)
            double d=now.distanceTo(f.home);
            if(f.nearest<0||d<f.nearest)f.nearest=d;
            if(Float.isNaN(f.letAt)&&(d>f.nearest+GONE_OFF||t>end))f.letAt=Math.min(t,end);
            if(!Float.isNaN(f.letAt)){w=1-Ease.smooth(t,f.letAt,f.letAt+LET_GO);if(w<=0)return null;}
        }
        return new Vec3d(at[0],at[1],at[2]).subtract(drawn).multiply(w);
    }
    /** Where a body's feet are drawn this frame: as the game has them, knocked by Crazy Diamond's rush and on its punch's piece's way home. */
    static Vec3d drawnFeet(LivingEntity e,float delta){
        Vec3d feet=e.getLerpedPos(delta);
        var knock=DiamondRushHits.offset(e,delta);if(knock!=null)feet=feet.add(knock);
        var dragged=offset(e,delta);if(dragged!=null)feet=feet.add(dragged);
        return feet;
    }
    /**
     * Where the piece sits from their feet, the blow going {@code go}: on the front of their belly, low and to the right
     * of the blow and standing out of it (its middle at 0.85 of their half width: a body's chest is drawn narrower than its
     * box). The first shots had it in the middle of the chest, half in it, where its user's damage number sits over it;
     * (2.171.1) still under the number at .47 of their height and .2 of their width to the right, hiding the restoring
     * light on it: lower and further right.
     */
    static Vec3d pieceOff(LivingEntity e,Vec3d go){
        Vec3d right=new Vec3d(-go.z,0,go.x);
        return new Vec3d(0,e.getHeight()*.4,0).subtract(go.multiply(e.getWidth()*.5*.85)).add(right.multiply(e.getWidth()*.32));
    }
    /**
     * How far one thrown leans back along the blow {@code t} seconds after it (degrees; negative, on toward home): back
     * with the blow at once and easing off as they fly; dragged home, chest first; set down, upright again with a jolt.
     */
    static float lean(Flung f,float t){
        if(t<0)return 0;
        float back=(f.struck?LEAN_STRUCK:LEAN_GUARDED)*Ease.smooth(t,0,.06f)*(float)Math.exp(-Math.max(0,t-.06f)/.35f);
        if(!f.pulls())back*=1-Ease.smooth(t,1f,1.3f);
        // (2.171.1) the piece's tugs, the yank (on toward home, the feet trailing), the whiplash as they are set down
        return back+DiamondRestore.lean(t)*f.onto(t);
    }
    /**
     * Turns one thrown as their blow and their way home lean them (after the renderer's turn to where they face, before
     * they are drawn); (2.171.1) yanked home, they are turned to face it (the stand's way turned round), belly first.
     */
    public static void turn(Entity e,float delta,float bodyYaw,MatrixStack m){
        if(FLUNG.isEmpty())return;
        var f=FLUNG.get(e.getId());if(f==null)return;
        float t=f.age(delta),lean=lean(f,t),facing=DiamondRestore.facing(t)*f.onto(t);
        if(Math.abs(lean)<.01f&&facing<.001f)return;
        // to face the stand (its way turned round), leaned there, and back to where they face (as far as they are not
        // yanked round to it)
        float face=MathHelper.wrapDegrees(bodyYaw-(f.yaw+180));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(face));
        // (after the renderer's turn, local +z is behind the body: a positive x turn tips the head back)
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(lean));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-face*(1-facing)));
    }
    /**
     * (2.171.1) The body's pose ({@code pose}, its own) as the piece of the floor in them tugs at them, drags them home
     * and sets them down there (DiamondRestore.limbs): players and the training dummies, whose arms and legs are the
     * motion rig's.
     */
    public static dev.sangwoo.celestialfall.combat.MotionPose limbs(LivingEntity e,dev.sangwoo.celestialfall.combat.MotionPose pose,float delta){
        if(FLUNG.isEmpty()||e==null)return pose;
        var f=FLUNG.get(e.getId());if(f==null||!f.struck)return pose;
        float t=f.age(delta);
        return DiamondRestore.limbs(pose,t,f.onto(t),(e.age+delta)/20f);
    }

    // ───────────────────────────── the silhouettes after whom it drags ─────────────────────────────

    /** How many silhouettes trail whom the piece drags, how far behind each is (of the way, by its clock), and how solid. */
    static final int GHOSTS=3;
    static final float GHOST_GAP=.1f;
    static final float[] GHOST_ALPHA={.34f,.22f,.13f};
    /** Their colour: the restoring light's yellow. */
    static final int GHOST=0xffd84a;
    /**
     * (2.171.1) Silhouettes of whom the piece drags, in the restoring light's yellow, a little behind them on its way
     * (where they were a tenth, two and three tenths of its time back), thinning out; closing up on them as they are set
     * down. Not where a shader pack draws the world, nor for the one dragged in their own first person. Each thins out
     * within 3.2 blocks of the camera and is gone within 1.5 (a camera behind whom it drags, theirs among them, had the
     * silhouettes over its screen).
     */
    private static void render(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext ctx){
        var mc=MinecraftClient.getInstance();
        if(FLUNG.isEmpty()||mc.world==null||!(ctx.consumers() instanceof net.minecraft.client.render.VertexConsumerProvider.Immediate immediate)||!dev.sangwoo.celestialfall.client.vfx.FxLayer.available())return;
        float delta=ctx.tickDelta();Vec3d cam=ctx.camera().getPos();boolean drew=false;
        for(var f:FLUNG.values()){
            if(f.from==null||f.home==null||!f.pulls())continue;
            float t=f.age(delta),a=ghosts(t);if(a<=0)continue;
            if(!(mc.world.getEntityById(f.target) instanceof LivingEntity body)||!body.isAlive()||body.isInvisible())continue;
            if(body==mc.getCameraEntity()&&!ctx.camera().isThirdPerson())continue;
            if(f.home.squaredDistanceTo(cam)>96*96)continue;
            for(int k=1;k<=GHOSTS;k++){
                double u=ghostAt(t,k);if(u<0)continue;
                double[] at=CrazyDiamondRules.pullAt(f.from.x,f.from.y,f.from.z,f.home.x,f.home.y,f.home.z,u);
                Vec3d feet=new Vec3d(at[0],at[1],at[2]);
                float near=ghostNear(feet.add(0,body.getHeight()*.5,0).distanceTo(cam));if(near<=.003f)continue;
                dev.sangwoo.celestialfall.client.xchara.FlatBody.draw(mc,ctx.matrixStack(),immediate,cam,body,feet,delta,GHOST,1.02f,GHOST_ALPHA[k-1]*a*near);
                drew=true;
            }
        }
        if(drew)immediate.draw(net.minecraft.client.render.RenderLayer.getDebugQuads());
    }
    /** (2.171.1) How much of a silhouette shows whose middle is {@code d} blocks from the camera: none within 1.5, all from 3.2. */
    static float ghostNear(double d){return Ease.smooth((float)d,1.5f,3.2f);}
    /** How strongly the silhouettes show {@code t} seconds after the blow (0 to 1): as the pull begins, gone once they are home. */
    static float ghosts(float t){return Ease.smooth(t,PULL_AFTER,PULL_AFTER+.04f)*(1-Ease.smooth(t,PULL_AFTER+PULL,PULL_AFTER+PULL+.12f));}
    /**
     * Where on the piece's way (by its clock, 0 to 1; -1: none yet) the {@code k}-th silhouette is {@code t} seconds after
     * the blow: k tenths of its time behind them, closing up on them as they are set down.
     */
    static double ghostAt(float t,int k){
        double u=(t-PULL_AFTER)/PULL;
        if(u<=1)return u-k*GHOST_GAP<0?-1:u-k*GHOST_GAP;
        double close=Math.min(1,(t-PULL_AFTER-PULL)/.12);
        return 1-k*GHOST_GAP*(1-close);
    }

    // ───────────────────────────── the local player dragged home ─────────────────────────────

    /**
     * Call at the start of every client tick, before the player moves: the local player, dragged home by a piece of the
     * floor, is given the velocity that takes them to where its way has them at the end of this tick (CrazyDiamondRules.
     * pullAt, from where they were as they heard of it to where they were struck); home, they stop dead.
     */
    public static void drive(MinecraftClient mc){
        var p=mc.player;if(p==null||mc.world==null||mc.isPaused()||drag==null||drag.let)return;
        if(!p.isAlive()||p.hasVehicle()||p.getId()!=drag.target||drag.steps>=CrazyDiamondRules.PULL_TICKS){
            drag.let=true;p.setVelocity(0,Math.min(0,p.getVelocity().y),0);return;
        }
        double[] at=CrazyDiamondRules.pullAt(drag.from.x,drag.from.y,drag.from.z,drag.home.x,drag.home.y,drag.home.z,(drag.steps+1)/(double)CrazyDiamondRules.PULL_TICKS);
        p.setVelocity(at[0]-p.getX(),at[1]-p.getY(),at[2]-p.getZ());p.setSprinting(false);p.fallDistance=0;
        drag.steps++;
    }
    /** Whether the local player is being dragged home now: their keys do nothing (CombatClient.actionLocked, BotandCamera.input). */
    public static boolean localHeld(){return drag!=null&&!drag.let;}

    // ───────────────────────────── the camera ─────────────────────────────

    /**
     * How hard the blow shakes the camera of its user and whom it strikes (degrees), and their landing home theirs; how
     * long each takes to die away. (2.171.1) The yank shakes whom it drags as it begins, and its user's a little as it
     * begins and as they arrive; their landing harder than before (.7).
     */
    static final float SHAKE=1.1f,SHAKE_TAU=.09f,HOME_SHAKE=1.15f,HOME_TAU=.08f,YANK_SHAKE=.6f,YANK_TAU=.06f,USER_YANK=.28f,USER_HOME=.4f;
    /** How hard Crazy Diamond's R shakes this client's camera now (degrees, 0 if none): its user's and whom it struck as it lands; whom it drags home as they are set down. */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return 0;
        float most=0;
        for(var e:PUNCHES.entrySet()){
            var p=e.getValue();
            if(!e.getKey().equals(mc.player.getUuid())&&p.struck!=mc.player.getId())continue;
            float t=p.age(delta);
            // (2.171.1) its user's as the yank begins and as whom it drags arrives
            float y=p.yank();
            if(!Float.isNaN(y)&&e.getKey().equals(mc.player.getUuid()))
                most=Math.max(most,Math.max(USER_YANK*DiamondRushHits.bump(t,y,YANK_TAU),USER_HOME*DiamondRushHits.bump(t,y+PULL,HOME_TAU)));
            if(t>CONTACT+.6f||!Float.isNaN(p.stopped)&&p.stopped<CONTACT)continue;
            float k=SHAKE*(p.guarded()?.55f:1)*DiamondRushHits.bump(t,CONTACT,SHAKE_TAU);
            if(!p.landed()&&!p.here)k*=.5f;
            most=Math.max(most,k);
        }
        var f=FLUNG.get(mc.player.getId());
        if(f!=null&&f.pulls()){
            float t=f.age(delta);
            most=Math.max(most,Math.max(YANK_SHAKE*DiamondRushHits.bump(t,PULL_AFTER,YANK_TAU),HOME_SHAKE*DiamondRushHits.bump(t,PULL_AFTER+PULL,HOME_TAU)));
        }
        return most;
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    /** Whether the server takes this R (one of 2.171.0's says so, CrazyDiamondPunch.ENGINE) through the engine's input. */
    static boolean engine(){
        return dev.sangwoo.celestialfall.client.engine.EngineClient.canEngine()&&ClientPlayNetworking.canSend(CrazyDiamondPunch.ENGINE);
    }
    /**
     * R pressed here: the local player's punch begins at once if it may as far as this client knows (the stand out, its
     * user free: not guarding, dashing, held or punching with their bare hands, no rush on and none of this in flight; it
     * ready again, the cooldown's edge left to the server). What it did.
     */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();var old=PUNCHES.get(pl.getUuid());
        boolean free=StandManager.crazyDiamond(pl)&&DiamondPresence.out(pl)&&dev.sangwoo.celestialfall.client.engine.EngineClient.free()
            &&!dev.sangwoo.celestialfall.client.engine.EngineClient.attacking()&&!StandRush.localRushing()&&!localPunching();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            float yaw=MathHelper.wrapDegrees(pl.getYaw());UUID id=pl.getUuid();
            if(old!=null)old.sound.cut();
            var p=new Punch(now,0,StandRush.ticks,yaw,GoldCasts.aim(mc,yaw,false),(int)(now*31+id.getLeastSignificantBits()));
            p.here=true;p.pressedAt=now;p.prior=old==null?0:old.ready;p.ready=p.prior;
            PUNCHES.put(id,p);
        }
        return did;
    }
    /** A punch predicted here that the server never threw (CastPrediction: {@code start} its press's tick here): it stops short, its shout cut, its cooldown as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var p=PUNCHES.get(mc.player.getUuid());
        if(p==null||!p.here||p.pressedAt!=start||p.serverStart!=Long.MIN_VALUE)return;
        if(Float.isNaN(p.stopped))p.stopped=Math.max(0,p.age(0));
        p.sound.cut();p.ready=p.prior;
    }
    /** Whether the local player's stand is throwing this punch now as far as this client knows (the server's CrazyDiamondPunch.punching: its rush waits for it). */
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
    /** Everyone it threw, by their body here. */
    static Map<Integer,Flung> flung(){return FLUNG;}
    /** One it threw (null if none). */
    public static Flung flungOf(int entity){return FLUNG.get(entity);}
    /** The world tick this player's R is ready again (0 if none was thrown). */
    public static long ready(UUID id){var p=PUNCHES.get(id);return p==null?0:p.ready;}
    /** This player's stand is not Crazy Diamond: its cooldown is gone, as the server forgets it. */
    public static void forget(UUID id){var p=PUNCHES.get(id);if(p!=null)p.ready=0;}
    /** For the checks: this player's punch as "age,landed,struck,did,stopped,sounds,dropped", or null. */
    public static String describe(UUID id,float delta){
        var p=PUNCHES.get(id);if(p==null)return null;
        return String.format(java.util.Locale.ROOT,"%.2f,%d,%d,%d,%d,%d,%d",p.age(delta),p.landed()?1:0,p.struck,p.did,Float.isNaN(p.stopped)?0:1,p.sound.heard(),Float.isNaN(p.droppedAt)?0:1);
    }
    /** For the checks: the local player dragged home ("steps/let") or "none". */
    public static String dragDescribe(){return drag==null?"none":drag.steps+(drag.let?"/let":"/on");}
    /** For the checks: one it threw as "seconds since the blow,lean,piece in them,pulled home,piece fell out", or null. */
    public static String flungDescribe(int entity,float delta){
        var f=FLUNG.get(entity);if(f==null)return null;float t=f.age(delta);
        return String.format(java.util.Locale.ROOT,"%.2f,%.1f,%d,%d,%d",t,lean(f,t),f.holds(t)?1:0,f.pulls()?1:0,Float.isNaN(f.droppedAt)?0:1);
    }

    /** R for Crazy Diamond's user on the map: the punch, if the stand is out. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=GLFW.GLFW_KEY_R||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldR)return false;heldR=false;return true;}
        if(heldR)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.crazyDiamond(mc.player))return false;
        heldR=true;
        if(DiamondPresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            BotandCamera.prepareInteraction();
            // the way it goes is the way the player faces now: the turn goes to the server before the press
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            dev.sangwoo.celestialfall.client.engine.EngineClient.skill(PREDICTION,dev.sangwoo.celestialfall.engine.SkillKeys.R,0,null,predict(mc));
        }
        return true;
    }
}
