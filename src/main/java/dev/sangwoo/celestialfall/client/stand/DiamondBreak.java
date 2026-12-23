package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondBreak;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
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
import static dev.sangwoo.celestialfall.combat.MotionPose.*;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;

/**
 * Crazy Diamond's H, break and restore, as it is drawn (2.182.0; 2.183.0 the Full-Grown Fallingstar Beast's Reverse
 * Gravity: CrazyDiamondRules has the user's words). The server breaks the ground, holds whom it reached up in the air and
 * slams them back down (CrazyDiamondBreak: when it began, the way its user faced, where the ground breaks, whom the blow
 * reached and what it did, where each it lifted stood and how high they go, whom it let go of, whom the mending slams, its
 * end); here is what the stand does through it, on the smash's own clock, and what becomes of whom it lifted.
 * <p>
 * The stand comes round to the front of its user and rises, both fists raised high over its head ({@link #RAISED}),
 * holds there a moment, loaded, then hammers them down faster and faster onto the ground before its user, landing as the
 * server's blow does ({@link #BREAK}), down on its knee. Then, as the beast rears up on its hind legs, it rears up over the
 * broken ground ({@link #REARED}), its arms flung up and out, lifting everyone it struck and the ground's boulders up with
 * them, and holds them there, heaving between its two lifting stances (LIFT, LIFT_STRAIN) while they hang. As the restoring
 * light comes over them ({@link #CATCH}, yellow) it brings both fists together high over its head again
 * ({@link #COCKED}), and drives them down onto the ground ({@link #RESTORE}): the ground is mended, every boulder flying
 * back into its place, and whom it held up slammed down with them ({@link #SLAM}). Then it gets up, back to its guard and
 * its user's shoulder.
 * <p>
 * Whom it lifted ({@link Victim}, by their body here) tip back as they rise, flailing, and sway as they hang; are snapped
 * straight as the mending yanks them down, and crumple as they strike the ground. Another's body is drawn where the server
 * holds it ({@link #offset}); this client's own player is held there by this client ({@link #drive}: as the server lets
 * each player's own client move them), let go of as their evasive takes them out, as something else moves them off it, as
 * the server lets go of them, and slammed down at the mending's word. Its user is held where they stand from the press
 * until the slam ({@link #localHolding}). H is the key (Crazy Diamond's user's on the map), the press going in the engine's
 * input and the smash begun here at once ({@link #PREDICTION}).
 */
public final class DiamondBreak {
    /** Seconds on the smash's clock: the fists land (the server's BREAK_AT), the ground mended (RESTORE_AT), whom it slams strike the ground (SLAM_AT), its end there (BREAK_LENGTH). */
    static final float BREAK=CrazyDiamondRules.BREAK_AT/20f,RESTORE=CrazyDiamondRules.RESTORE_AT/20f,SLAM=CrazyDiamondRules.SLAM_AT/20f,LENGTH=CrazyDiamondRules.BREAK_LENGTH/20f;
    /** The stand, seconds on its clock: from its guard it raises both fists (from RAISE_FROM until RAISED), holds them there loaded until LOADED, and hammers them down at BREAK. */
    static final float RAISE_FROM=.04f,RAISED=.26f,LOADED=.3f;
    /** (2.183.0) It rears up over the broken ground from REAR_FROM, fully up by REARED (as whom it struck rise: LIFT_TICKS). */
    static final float REAR_FROM=BREAK+.06f,REARED=BREAK+.5f;
    /** (2.183.0) Its fists brought together high over its head again from WIND_FROM until COCKED, held loaded until COCKED_UNTIL, driven down at RESTORE. */
    static final float WIND_FROM=RESTORE-.62f,COCKED=RESTORE-.2f,COCKED_UNTIL=RESTORE-.15f;
    /** Down on its knee until UP_FROM, back in its guard by UP. */
    static final float UP_FROM=RESTORE+.35f,UP=RESTORE+.63f;
    /**
     * Seconds: stopped short it is back in its guard (CUT); the stand gone once its fists have landed (up off the ground
     * reared, or its fists over its head again: 2.183.0), over LOST_BACK; it stays a moment in front once in its guard and
     * then goes back; its stances take over from the pose it had.
     */
    static final float CUT=.15f,LOST_BACK=.35f,LINGER=.12f,RETURN=.4f,TAKE=.1f;
    /** How the blows come on: faster and faster to the moment they land (as its R's). */
    static final float STRIKE_POW=1.6f;
    /** How high over its rush's float it rises with its fists raised (blocks), and how big its arms are through it. */
    static final float LIFTED=.25f,ARMS=1.08f;
    /** (2.183.0) How high over its rush's float it hangs reared up (blocks), and how far it heaves up and down with its straining. */
    static final float REAR_UP=.75f,HEAVE=.07f;
    /** (2.183.0) How long one heave between its two lifting stances takes (seconds), and how long its heaving takes to come in. */
    static final float STRAIN_PERIOD=1.4f,STRAIN_IN=.4f;
    /** How low it comes down on its knee: its soles on its user's ground (the stand floats StandPresence.UP over it at rest). */
    static final float GROUND=(float)-StandPresence.UP;
    /** The restoring light comes over the boulders and whom it holds up (seconds on its clock: as its fists begin to come together over its head). */
    static final float CATCH=WIND_FROM-.05f;
    /** How long a smash is kept after its end (seconds: its boulders home, its light and its dust played out). */
    static final float KEEP=LENGTH+2.5f;
    /**
     * Its sounds, on its clock (laid together from downloaded real recordings, tools/stand/make_diamond_h_sounds.py): its
     * fists hammering down (the swing at its loudest as they land: 0.1 s into its file), the ground breaking (the blow 0.05
     * s into it); (2.183.0) everything lifted off it as it rears (the heave 0.05 s into it), the rumble of the ground and
     * the crackle of the light holding them up as they hang (fading in, out as the mending comes); the restoring light
     * gathering over them (bells played backward swelling to the mending: 0.4 s into it: the hover fades as it comes), and the mending (its fists driven
     * down 0.05 s into it, the boulders rushing back home and whom it held up slammed down with them 0.15 s into it). Each
     * cue is on a whole tick.
     */
    static final GoldSounds.Cue[] SOUND={
        new GoldSounds.Cue(BREAK-.1f,"crazy_diamond_break_swing",1),
        new GoldSounds.Cue(BREAK-.05f,"crazy_diamond_break_smash",1),
        new GoldSounds.Cue(BREAK+.05f,"crazy_diamond_break_lift",1),
        new GoldSounds.Cue(BREAK+.3f,"crazy_diamond_break_hover",.9f,1,RESTORE-.1f),
        new GoldSounds.Cue(RESTORE-.4f,"crazy_diamond_break_gather",.9f),
        new GoldSounds.Cue(RESTORE-.05f,"crazy_diamond_break_restore",1)};

    /** One smash as heard. */
    public static final class Smash {
        final long serverAge;long received;final float yaw;final int seed;
        /** (2.229.0) The skin its user's Crazy Diamond is drawn in (DiamondSkin: its fists go by it); set as it begins and every frame it is drawn. */
        public DiamondSkin skin=DiamondSkin.ORIGINAL;
        /** The server's start (its clock), and where the ground breaks (the server's word, or as this client works it out from its player for one drawn here). */
        public long start;Vec3d center;
        /** Its clock (seconds) when it was stopped short (NaN: it was not) and when the stand was gone before the ground was mended (NaN: it was not). */
        float stopped=Float.NaN,lost=Float.NaN;
        /** Whom the blow reached (entity ids) and what it did to each (CrazyDiamondBreak: STRUCK, GUARDED, PERFECT), as heard; whom the mending slams. */
        int[] reached=new int[0],did=new int[0],slammed=new int[0];
        /** (2.183.0) Whom it let go of (entity ids), and when on its clock each word came. */
        final Map<Integer,Float> freed=new HashMap<>();
        /**
         * Whether the blow's word and the mending's came here, and when on its clock they were first drawn (NaN: not
         * yet): whom it lifted are seen lifted from the first and yanked down from the second, as their bodies are (the
         * word comes with them; for its user's own, drawn here ahead of the server by the round trip, as late as that).
         */
        boolean brokeWord,restoredWord;float brokeSeen=Float.NaN,restoredSeen=Float.NaN;
        /** The world tick it is ready again. */
        long ready;
        /** Its sounds ({@link #SOUND}). */
        final GoldSounds.Run sound=new GoldSounds.Run(SOUND);
        /**
         * Drawn here as its user's key went down (the local player's): its press's tick here, the server's start once
         * told (MIN_VALUE: not yet), and the ready it had before (back to it if the server never began it).
         */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        Smash(long start,long serverAge,long received,float yaw,Vec3d center,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.center=center;this.seed=seed;}
        boolean is(long s){return start==s||serverStart==s;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        public float yaw(){return yaw;}
        public Vec3d center(){return center;}
        public int seed(){return seed;}
        /** Whether its fists came down on the ground (it was not stopped short before). */
        public boolean broke(){return Float.isNaN(stopped)||stopped>=BREAK;}
        /** Whether the ground is mended at its time (the stand not gone before). */
        public boolean mends(){return broke()&&(Float.isNaN(lost)||lost>=RESTORE);}
        /** When it starts back to its guard (seconds on its clock): stopped short, or once it gets up. */
        float backFrom(){return !Float.isNaN(stopped)&&stopped<UP_FROM?stopped:UP_FROM;}
        /** How long it takes back to its guard (seconds). */
        float backTime(){return !Float.isNaN(stopped)&&stopped<UP_FROM?(stopped<BREAK?CUT:LOST_BACK):UP-UP_FROM;}
        /** When it is back in its guard (seconds on its clock). */
        float end(){return backFrom()+backTime();}
        /** What the blow did to {@code entity} (-1: it did not reach them). */
        public int did(int entity){for(int i=0;i<reached.length;i++)if(reached[i]==entity)return did[i];return -1;}
        /** Whether the mending slams {@code entity} down (the server's word: none until it comes). */
        public boolean slams(int entity){for(int id:slammed)if(id==entity)return true;return false;}
        /** (2.183.0) Whether the mending slams {@code entity} down as drawn here: in its word, and not let go of before (the server slams only whom it still holds). */
        boolean slamsDown(int entity){return slams(entity)&&Float.isNaN(freedAt(entity));}
        /** (2.183.0) When on its clock the server's word that it let go of {@code entity} came (NaN: it did not). */
        public float freedAt(int entity){var f=freed.get(entity);return f==null?Float.NaN:f;}
        /**
         * When on its clock whom it lifted are seen lifted ({@code t} the clock this frame; NaN: the blow's word is not
         * here yet): the frame it is first drawn, never before the blow.
         */
        public float thrownAt(float t){
            if(!brokeWord)return Float.NaN;
            if(Float.isNaN(brokeSeen))brokeSeen=Math.max(BREAK,t);
            return brokeSeen;
        }
        /** When on its clock whom the mending slams are seen yanked down (NaN: its word is not here yet), never before the mending. */
        public float yankAt(float t){
            if(!restoredWord)return Float.NaN;
            if(Float.isNaN(restoredSeen))restoredSeen=Math.max(RESTORE,t);
            return restoredSeen;
        }
        /** When they strike the ground (as long after the yank as on the server), NaN if not yet known. */
        public float strikeAt(float t){float y=yankAt(t);return Float.isNaN(y)?Float.NaN:y+(SLAM-RESTORE);}
        /**
         * When one it lifted that the mending does not slam (let go of, not in its word, or no mending coming) eases out of
         * how it hangs (seconds on its clock): as its word let go of them, as the mending's word came without them, as the
         * stand was gone, or a second past when the mending should have been, should its word never come.
         */
        float easeFrom(int entity,float t){
            float f=freedAt(entity);if(!Float.isNaN(f))return f;
            float y=yankAt(t);if(!Float.isNaN(y))return y;
            if(!mends())return Float.isNaN(lost)?(Float.isNaN(stopped)?BREAK:stopped):lost;
            return RESTORE+1;
        }
    }
    /**
     * One the blow lifted, by their body here: whose smash; where they stood (this client's own player: where it was as the
     * blow's word came, held over it; another: the server's word of how high they stood, with where the game had them flat
     * for telling whether something else moved them off it: {@link #offset}); how high they go (the server's
     * CrazyDiamondRules.liftTop); whether it is this client's own player (whose own client holds it up: {@link #drive}); and
     * when on the smash's clock the drawing (or the holding) let go of their body (NaN: not yet).
     */
    static final class Victim{
        final UUID user;final Smash s;final double x,y,z,top;final boolean own;float let=Float.NaN;
        Victim(UUID user,Smash s,double x,double y,double z,double top,boolean own){this.user=user;this.s=s;this.x=x;this.y=y;this.z=z;this.top=top;this.own=own;}
        /** When on its clock they are down on the ground again as drawn here (NaN: not known yet: the mending's word to come). */
        float landed(int entity,float t){
            float from=s.thrownAt(t);if(Float.isNaN(from))return Float.NaN;
            float yank=s.slamsDown(entity)?s.yankAt(t):Float.NaN;
            if(!Float.isNaN(yank))return yank+(float)fallTicks(CrazyDiamondRules.lifted((yank-from)*20,top,entity))/20f;
            return Float.NaN;
        }
    }
    /**
     * (2.182.0) Another's body is let go of once something else moves it this far from where it stood (blocks, flat: 2.183.0
     * CrazyDiamondRules.OFF_PLAN, as the server lets go of them), held on the ground at most SETTLE seconds for the game to
     * have it there, let go of over LET_GO seconds.
     */
    static final double GONE_OFF=CrazyDiamondRules.OFF_PLAN;static final float SETTLE=.5f,LET_GO=.15f;
    /**
     * How high one it lifted to {@code top} is over where they stood {@code t} seconds into the smash (blocks): from
     * {@code from} (when its word of them came here) up as the server lifts them (CrazyDiamondRules.lifted, between its
     * ticks); from {@code yank} (the mending's word, NaN: none) down as it slams them (SLAM_DOWN, then as they fall), on the
     * ground (0) once down.
     */
    static double height(float from,float yank,double top,int entity,float t){
        if(Float.isNaN(from)||t<=from)return 0;
        if(Float.isNaN(yank)||t<=yank)return CrazyDiamondRules.lifted((t-from)*20,top,entity);
        return Math.max(0,CrazyDiamondRules.lifted((yank-from)*20,top,entity)-fallen((t-yank)*20));
    }
    /** How far the mending's slam (SLAM_DOWN, then as they fall) has taken one down {@code ticks} after it, between its ticks. */
    static double fallen(double ticks){
        if(ticks<=0)return 0;
        double y=0,v=CrazyDiamondRules.SLAM_DOWN;int n=(int)Math.floor(ticks);
        for(int i=0;i<n&&i<60;i++){y+=v;v=(v+.08)*.98;}
        return y+v*(ticks-n);
    }
    /** Ticks (fractional) the slam takes one {@code h} up to the ground. */
    static double fallTicks(double h){
        if(h<=0)return 0;
        double y=0,v=CrazyDiamondRules.SLAM_DOWN;
        for(int n=0;n<60;n++){if(y+v>=h)return n+(h-y)/v;y+=v;v=(v+.08)*.98;}
        return 60;
    }

    private static final Map<UUID,Smash> SMASHES=new HashMap<>();
    private static final Map<Integer,Victim> VICTIMS=new HashMap<>();
    /**
     * The local player's H as this client predicts it (engine.CastPrediction): begun here as H goes down if it may (the
     * stand out, its user on the ground and free, none of its stand's other skills on, it ready again), the press going in
     * the engine's input; the server's word binds to it, one the server never began stops short.
     */
    static final dev.sangwoo.celestialfall.engine.CastPrediction PREDICTION=dev.sangwoo.celestialfall.client.engine.EngineClient.register(
        new dev.sangwoo.celestialfall.engine.CastPrediction("crazy_diamond_break",DiamondBreak::undo));
    private static Object world;
    private static boolean heldH;
    private DiamondBreak(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(CrazyDiamondBreak.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat();
            Vec3d center=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());long ready=b.readLong();
            int n=b.readVarInt();if(n<0||n>256)return;
            int[] ids=new int[n],did=new int[n];
            for(int i=0;i<n;i++){ids[i]=b.readVarInt();did[i]=b.readUnsignedByte();}
            int m=b.readVarInt();if(m<0||m>256)return;
            int[] planned=new int[m];double[][] plans=new double[m][];
            for(int i=0;i<m;i++){planned[i]=b.readVarInt();plans[i]=new double[]{b.readDouble(),b.readDouble(),b.readDouble(),b.readFloat()};}
            if(!Float.isFinite(yaw))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                if(world!=mc.world)clear();
                event(mc,user,type,start,serverNow,yaw,center,ready,ids,did,planned,plans);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{for(var s:SMASHES.values())s.sound.stop(mc);clear();heldH=false;}));
        ClientTickEvents.END_CLIENT_TICK.register(DiamondBreak::tick);
    }
    private static void clear(){SMASHES.clear();VICTIMS.clear();world=MinecraftClient.getInstance().world;}
    /** Its sounds on their smashes' clocks (loud for its user and whom it reached); the old let go. */
    private static void tick(MinecraftClient mc){
        if(mc.world==null||mc.isPaused())return;
        if(world!=mc.world)clear();
        for(var e:SMASHES.entrySet()){
            var s=e.getValue();float t=s.age(0);if(t>KEEP)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(e.getKey())||s.did(mc.player.getId())>=0);
            s.sound.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos(),s.center));
        }
        SMASHES.values().removeIf(s->s.age(0)>KEEP);
        VICTIMS.values().removeIf(v->v.s.age(0)>KEEP||!SMASHES.containsValue(v.s));
        // another's body drawn where the server holds it is let go of once the game has it down where it stood, once the
        // server let go of it (or the stand was gone), or once something else moved it
        for(var en:VICTIMS.entrySet()){
            var v=en.getValue();if(v.own||!Float.isNaN(v.let))continue;
            var e=mc.world.getEntityById(en.getKey());float t=v.s.age(0);
            if(e==null||Math.hypot(e.getX()-v.x,e.getZ()-v.z)>GONE_OFF){v.let=t;continue;}
            float freed=v.s.freedAt(en.getKey());
            if(!Float.isNaN(freed)||!Float.isNaN(v.s.lost)&&v.s.lost<RESTORE||v.s.restoredWord&&!v.s.slamsDown(en.getKey())){v.let=t;continue;}
            float land=v.landed(en.getKey(),t);
            if(!Float.isNaN(land)&&t>=land&&(Math.abs(e.getY()-v.y)<.05||t>=land+SETTLE))v.let=t;
        }
    }
    /**
     * Where {@code e}'s feet are drawn: the game's place for it and, while this H holds it up and slams it down, the
     * {@link #offset} that draws it where the server has it (what the burst under it, the light after it and the blood of
     * a blow on it are drawn by: at the game's place, some ticks behind, the slam's burst and blood were up in the sky).
     */
    public static Vec3d drawn(Entity e,float delta){
        Vec3d at=e.getLerpedPos(delta),off=offset(e,delta);
        return off==null?at:at.add(off);
    }
    /**
     * (2.182.0) Where another's body it lifted is drawn off where the game has them: the game draws others' moves a few
     * ticks late and in steps (the training dummy's came down 3 ticks after its slam's blow, flashing red high in the air),
     * so they are drawn up and down as the server holds them up and slams them back, from when this client hears of each
     * (as their lean is); held on the ground once down until the game has them there too (at most SETTLE seconds), let go
     * of over LET_GO. Null if it has no hold on them, for this client's own player (its own client moves it), and for one
     * let go of.
     */
    public static Vec3d offset(Entity e,float delta){
        if(VICTIMS.isEmpty()||e==null)return null;
        var v=VICTIMS.get(e.getId());if(v==null||v.own)return null;
        float t=v.s.age(delta),from=v.s.thrownAt(t);if(Float.isNaN(from)||t<from)return null;
        float yank=v.s.slamsDown(e.getId())?v.s.yankAt(t):Float.NaN;
        double dy=v.y+height(from,yank,v.top,e.getId(),t)-e.getLerpedPos(delta).y;
        if(!Float.isNaN(v.let)){float k=1-smooth((t-v.let)/LET_GO);if(k<=0)return null;dy*=k;}
        if(Math.abs(dy)<1e-4||Math.abs(dy)>8)return null;
        return new Vec3d(0,dy,0);
    }
    /**
     * A smash begins to be drawn; (2.238.0) time can be erased out of it (King Crimson's clone struck: TimeSkips) from the
     * word of its blow until it is stopped short or the stand is gone, as on the server (CrazyDiamondBreak.skip): the
     * ground is mended, and whoever hangs slammed down, that much sooner.
     */
    private static void begun(UUID id,Smash s){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.motion(id,CrazyDiamondRules.BREAK_LENGTH,
            ()->SMASHES.get(id)!=s||!s.brokeWord||!Float.isNaN(s.stopped)||!Float.isNaN(s.lost)?-1:s.serverAge+StandRush.ticks-s.received,n->s.received-=n);
    }
    private static void event(MinecraftClient mc,UUID id,int type,long start,long serverNow,float yaw,Vec3d center,long ready,int[] ids,int[] did,int[] planned,double[][] plans){
        var s=SMASHES.get(id);
        switch(type){
            case CrazyDiamondBreak.START->{
                // the local player's, predicted here: the smash drawn here that it is now knows the server's start; one this
                // client never drew is drawn from the word, and the prediction takes it up
                boolean own=mc.player!=null&&mc.player.getUuid().equals(id)&&engine();
                if(own){
                    long here=PREDICTION.began(start,mc.world.getTime());
                    if(here==dev.sangwoo.celestialfall.engine.CastPrediction.NONE)PREDICTION.took(start,mc.world.getTime());
                    else if(s!=null&&s.here&&s.pressedAt==here){
                        s.serverStart=start;s.ready=ready;
                        // where the ground breaks is the server's (this client's own was worked out from the same place, the player held there)
                        if(s.center.squaredDistanceTo(center)>.25)s.center=center;
                        return;
                    }
                }
                if(s!=null)s.sound.cut();
                s=new Smash(start,serverNow-start,StandRush.ticks,yaw,center,(int)(start*31+id.getLeastSignificantBits()));s.skin=DiamondSkin.of(id);
                s.ready=ready;SMASHES.put(id,s);begun(id,s);
            }
            case CrazyDiamondBreak.BROKE->{
                if(s==null||!s.is(start))return;
                s.ready=ready;s.reached=ids;s.did=did;s.brokeWord=true;
                // (2.183.0) whom it lifts seen lifted from now (this client's own as its holding begins)
                s.thrownAt(s.age(0));
                for(int i=0;i<planned.length;i++){
                    var e=mc.world.getEntityById(planned[i]);boolean own=e!=null&&e==mc.player;double[] p=plans[i];
                    if(!(p[3]>=0&&p[3]<16))continue;
                    // this client's own player held up over where it is now; another drawn over the server's height, its flat place the game's
                    VICTIMS.put(planned[i],e==null?new Victim(id,s,p[0],p[1],p[2],p[3],false)
                        :own?new Victim(id,s,e.getX(),e.getY(),e.getZ(),p[3],true):new Victim(id,s,e.getX(),p[1],e.getZ(),p[3],false));
                }
            }
            case CrazyDiamondBreak.FREED->{
                if(s==null||!s.is(start))return;
                float t=Math.max(BREAK,s.age(0));for(int i:ids)s.freed.putIfAbsent(i,t);
                // (this client's own player falls from where it hangs: let go of here as the word comes)
                if(mc.player!=null)for(int i:ids)if(i==mc.player.getId()){var v=VICTIMS.get(i);if(v!=null&&v.own&&Float.isNaN(v.let))v.let=t;}
            }
            case CrazyDiamondBreak.RESTORED->{
                if(s==null||!s.is(start))return;
                s.ready=ready;s.slammed=ids;s.restoredWord=true;
                // (2.183.0) this client's own player, held up here: slammed down at once with the boulders, as the server's
                // throw (coming with the word) does; one it does not slam falls from where it hangs
                if(mc.player!=null){
                    var v=VICTIMS.get(mc.player.getId());
                    if(v!=null&&v.own&&v.s==s&&Float.isNaN(v.let)){
                        v.let=s.age(0);
                        if(s.slams(mc.player.getId())){mc.player.setVelocity(0,-CrazyDiamondRules.SLAM_DOWN,0);mc.player.fallDistance=0;}
                    }
                }
            }
            case CrazyDiamondBreak.STOPPED->{
                if(s==null||!s.is(start))return;
                s.ready=ready;if(Float.isNaN(s.stopped))s.stopped=Math.max(0,s.age(0));
                if(s.stopped<BREAK)s.sound.cut();
            }
            case CrazyDiamondBreak.LOST->{
                if(s==null||!s.is(start))return;
                s.ready=ready;if(Float.isNaN(s.lost))s.lost=Math.max(BREAK,s.age(0));
                if(Float.isNaN(s.stopped))s.stopped=Math.max(BREAK,s.age(0));
                // the hover, the light and the mending are not coming: their sounds with them
                s.sound.drop(s.lost+.05f);s.sound.hush("crazy_diamond_break_hover");
                if(mc.player!=null){var v=VICTIMS.get(mc.player.getId());if(v!=null&&v.own&&v.s==s&&Float.isNaN(v.let))v.let=s.lost;}
            }
            case CrazyDiamondBreak.READY->{if(s!=null&&s.is(start))s.ready=ready;}
            default->{}
        }
    }

    // ───────────────────────────── this client's own player held up ─────────────────────────────

    /**
     * (2.183.0) This client's own player, lifted by someone's H: held up where the server holds them (its own client moves
     * it, as every player's own does; DiamondPunch.drive is the same), each tick moved to where it is due as the tick ends
     * (CrazyDiamondRules.lifted over where it stood as the blow's word came). Let go of (falling on its own: the server
     * spares the fall) as it dies or rides, as its evasive takes it out, as something else moves it off where it hangs
     * (a teleport), as the server lets go of it or the stand is gone, as the mending's word slams it down (set as the word
     * comes), or a second past when the mending should have been.
     */
    public static void drive(MinecraftClient mc){
        var p=mc.player;if(p==null||mc.world==null||mc.isPaused()||VICTIMS.isEmpty())return;
        var v=VICTIMS.get(p.getId());if(v==null||!v.own||!Float.isNaN(v.let))return;
        float t=v.s.age(1),from=v.s.thrownAt(t);if(Float.isNaN(from))return;
        if(!p.isAlive()||p.hasVehicle()||dev.sangwoo.celestialfall.client.engine.EngineClient.evadingHere()||!Float.isNaN(v.s.freedAt(p.getId()))
            ||!Float.isNaN(v.s.lost)||v.s.restoredWord||t>RESTORE+1||Math.hypot(p.getX()-v.x,p.getZ()-v.z)>GONE_OFF){v.let=v.s.age(0);return;}
        double y=v.y+CrazyDiamondRules.lifted((t-from)*20,v.top,p.getId());
        p.setVelocity(v.x-p.getX(),y-p.getY(),v.z-p.getZ());p.setSprinting(false);p.fallDistance=0;
    }
    /** (2.183.0) Whether someone's H holds the local player up now: their keys do nothing but their evasive (CombatClient.actionLocked, BotandCamera.input). */
    public static boolean localLifted(){
        var mc=MinecraftClient.getInstance();if(mc.player==null||VICTIMS.isEmpty())return false;
        var v=VICTIMS.get(mc.player.getId());return v!=null&&v.own&&Float.isNaN(v.let);
    }

    // ───────────────────────────── the stand ─────────────────────────────

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    static float strike(float u){u=u<0?0:u>1?1:u;return (float)Math.pow(u,STRIKE_POW);}
    /** How far its fists are raised (0 in its guard, 1 high over its head). */
    static float raised(float t){return smooth((t-RAISE_FROM)/(RAISED-RAISE_FROM));}
    /** How far they are hammered down (0 raised, 1 on the ground): faster and faster, landing at BREAK. */
    static float smashed(float t){return strike((t-LOADED)/(BREAK-LOADED));}
    /** (2.183.0) How far it has reared up over the broken ground (0 down on its knee, 1 reared up). */
    static float reared(float t){return smooth((t-REAR_FROM)/(REARED-REAR_FROM));}
    /** (2.183.0) How far its fists are brought together over its head again (0 reared up, 1 together and loaded). */
    static float wound(float t){return smooth((t-WIND_FROM)/(COCKED-WIND_FROM));}
    /** How far they are driven down again (0 loaded, 1 on the ground): faster and faster, landing at RESTORE. */
    static float mended(float t){return strike((t-COCKED_UNTIL)/(RESTORE-COCKED_UNTIL));}
    /** (2.183.0) How far it strains as it holds them up (0 in its lift, 1 straining), heaving between the two, coming in as it has reared up. */
    static float strain(float t){
        float in=smooth((t-REARED)/STRAIN_IN);if(in<=0)return 0;
        return in*(.5f-.5f*(float)Math.cos(2*Math.PI*(t-REARED)/STRAIN_PERIOD));
    }
    /** How far back to its guard it is (0 down, 1 in its guard). */
    static float back(Smash s,float t){return smooth((t-s.backFrom())/s.backTime());}
    /**
     * Adds the smash's stances {@code t} seconds into it into {@code w}: the guard, its fists raised, hammered down; reared
     * up, heaving between its lift and its strain; its fists raised again, driven down again; the guard again. Stopped short
     * at {@code s.stopped} (or the stand gone) it turns back to the guard from the pose it had got to then.
     */
    public static void stances(Smash s,float t,float[] w){
        float at=Float.isNaN(s.stopped)?t:Math.min(t,s.stopped);
        float up=raised(at),down=smashed(at),rear=reared(at),wind=wound(at),mend=mended(at),st=strain(at),back=back(s,t),k=1-back;
        w[GUARD]+=(1-up)*k+back;
        w[SMASH_WIND]+=(up*(1-down)+wind*(1-mend))*k;
        w[SMASH]+=(down*(1-rear)+mend)*k;
        w[LIFT]+=rear*(1-wind)*(1-st)*k;
        w[LIFT_STRAIN]+=rear*(1-wind)*st*k;
    }
    /** Whether smash {@code s} shows {@code t} seconds into it. */
    static boolean shows(Smash s,float t){return t>=0&&t<=s.end()+LINGER+RETURN;}
    /** How far round to the front of its user it is (0 at their shoulder, 1 in front). */
    static float engage(Smash s,float t){return StandPunch.burst(t/DiamondRush.RISE)*(1-smooth((t-s.end()-LINGER)/RETURN));}
    /**
     * How high it floats over its user's ground (blocks over its float at rest): up with its fists, down on the ground as
     * they land; (2.183.0) up again as it rears, heaving as it strains; down to where it raised its fists at first as it
     * raises them again (so the drive down is the first's: from its rearing straight to the ground it dropped a block in a
     * tenth of a second); down on the ground again as it mends; up again as it gets up.
     */
    static float raise(Smash s,float t){
        float at=Float.isNaN(s.stopped)?t:Math.min(t,s.stopped);
        float up=raised(at),down=smashed(at),rear=reared(at),mend=mended(at),back=back(s,t);
        float r=DiamondRush.RAISE+(LIFTED-DiamondRush.RAISE)*up;
        r+=(GROUND-r)*down;
        r+=(REAR_UP+HEAVE*strain(at)-r)*rear;
        r+=(LIFTED-r)*wound(at);
        r+=(GROUND-r)*mend;
        return r+(DiamondRush.RAISE-r)*back;
    }
    /** How big its arms are {@code t} seconds in. */
    static float arms(Smash s,float t){return 1+(ARMS-1)*smooth(t/DiamondRush.RISE)*(1-back(s,t));}
    /** How far in front of its user it kneels (blocks): its fists land where the ground breaks (BREAK_AHEAD in front of them). */
    static float place(DiamondSkin skin){return (float)CrazyDiamondRules.BREAK_AHEAD-DiamondRush.grown(skin,SMASH,1,ARMS)[0];}
    /**
     * (2.183.0) Where it rears up to hold everyone up: {@link #ASIDE_SIDE} degrees to the right of where it faces,
     * {@link #ASIDE_AHEAD} blocks from its user's feet (by their right shoulder, a little ahead), off the line from the
     * camera at its user's back to whom it lifted right in front of them: reared up where it struck, it hid them all the
     * while they hung (the first film). Back in front as its fists come together over its head for the mending.
     */
    static final float ASIDE_SIDE=67,ASIDE_AHEAD=1.3f;
    /** How far aside it is {@code t} seconds in (0 where its fists land, 1 aside): as it rears up, back as its fists come together, back with it to its guard. */
    static float aside(Smash s,float t){
        float at=Float.isNaN(s.stopped)?t:Math.min(t,s.stopped);
        return reared(at)*(1-wound(at))*(1-back(s,t));
    }
    /**
     * How strongly its fists glow {@code t} seconds in (0 to 1): the pink gathering in both as they rise, gone as they
     * land; (2.183.0) the pink lifting light held in them while they hold everyone up; (yellow) the restoring light in both
     * as they come together again, gone as they land.
     */
    static float charge(Smash s,float t){
        float at=Float.isNaN(s.stopped)?t:Math.min(t,s.stopped),a=smooth((at-.06f)/(LOADED-.08f))*(1-smashed(at));
        // stopped short, it dies away
        return Float.isNaN(s.stopped)||t<=s.stopped?a:a*(1-smooth((t-s.stopped)/.1f));
    }
    static float liftCharge(Smash s,float t){
        if(!s.broke()||t<REAR_FROM)return 0;
        float a=reared(t)*(1-wound(t))*(.8f+.2f*strain(t));
        return Float.isNaN(s.lost)?a:a*(1-smooth((t-s.lost)/.15f));
    }
    static float mendCharge(Smash s,float t){
        if(!s.mends()||t<WIND_FROM)return 0;
        return smooth((t-WIND_FROM)/(COCKED-WIND_FROM+.05f))*(1-mended(t));
    }
    /** Where its fists' knuckles are {@code t} seconds in (side 0 its left, 1 its right: blocks ahead, to its right and up from its feet, at its size 1). */
    static float[] fist(Smash s,float t,int side){
        float[] w=new float[NAMES.size()];stances(s,t,w);
        float size=arms(s,t);float[] out=new float[3];
        for(int st:new int[]{GUARD,SMASH_WIND,SMASH,LIFT,LIFT_STRAIN}){
            if(w[st]<=0)continue;
            float[] f=DiamondRush.grown(s.skin,st,side,size);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[st];
        }
        return out;
    }
    /**
     * Smash {@code s} this frame on a look that already holds the stand's pose (beside its user, or another skill's):
     * the smash's stances take over from it (and give way again as it goes back), its arms grow, and {@code shape} says
     * where it stands (in front of its user, up and down). Returns whether the smash shows.
     */
    static boolean pose(Smash s,float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch){
        float t=s.age(delta);if(!shows(s,t))return false;
        java.util.Arrays.fill(scratch,0);
        stances(s,t,scratch);
        float in=smooth(t/TAKE)*(1-smooth((t-s.end()-LINGER)/RETURN));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        float size=arms(s,t);
        look.armL=look.armL*(1-in)+size*in;look.armR=look.armR*(1-in)+size*in;
        float aside=aside(s,t);
        shape.engage=engage(s,t);shape.yaw=s.yaw;shape.raise=raise(s,t);shape.side=ASIDE_SIDE*aside;shape.inward=0;
        float struck=place(s.skin);shape.ahead=struck+(ASIDE_AHEAD-struck)*aside;
        return true;
    }
    /** How much brighter its aura burns {@code t} seconds in: as the light gathers in its fists, as it holds them up (2.183.0), and as it mends the ground. */
    static float glow(Smash s,float t){return .7f*Math.max(Math.max(charge(s,t),mendCharge(s,t)),.85f*liftCharge(s,t));}

    // ───────────────────────────── whom it lifted ─────────────────────────────

    /**
     * How far one it lifted tips back as they rise (degrees: away from where the ground broke), how far they sway either way
     * as they hang (2.183.0), how far forward they are yanked straight by the mending, how far forward they crumple as they
     * strike the ground.
     */
    static final float TIP=24,SWAY=8,SNAP_STRAIGHT=-8,CRUMPLE=14;
    /** How long they take to tip back (seconds), to be snapped straight as the mending yanks them down, and how long their crumpling takes to die away. */
    static final float TIP_TIME=.35f,SNAP_TIME=.08f,CRUMPLE_TAU=.22f;
    /** (2.183.0) How fast they sway as they hang (radians a second). */
    static final float SWAY_RATE=2.4f;
    /**
     * How far one it lifted leans back away from where the ground broke {@code t} seconds into the smash (degrees, negative
     * forward): tipping back as they rise, swaying as they hang; yanked straight (a little forward, their feet first) as the
     * mending pulls them down; crumpled forward as they strike the ground, and up again. Let go of, or never mended (the
     * stand gone), their lean eases off as they fall.
     */
    static float lean(Smash s,int entity,float t){
        float from=s.thrownAt(t);if(Float.isNaN(from)||t<from)return 0;
        float yankAt=s.yankAt(t);boolean slammed=!Float.isNaN(yankAt)&&s.slamsDown(entity);
        float hang=hanging(entity,from,slammed?Math.min(t,yankAt):t);
        if(!slammed)return hang*(1-smooth((t-s.easeFrom(entity,t))/.5f));
        float strike=s.strikeAt(t),yank=smooth((t-yankAt)/SNAP_TIME);
        float lean=hang*(1-yank)+SNAP_STRAIGHT*yank*(1-smooth((t-strike)/.05f));
        return lean-CRUMPLE*crumple(t,strike);
    }
    /** (2.183.0) How far one lifted at {@code from} leans back {@code t} seconds into the smash while they hang: tipping back as they rise, swaying (their own phase). */
    static float hanging(int entity,float from,float t){
        float ph=(float)CrazyDiamondRules.unit(entity*71L+3)*6.283f;
        return TIP*smooth((t-from)/TIP_TIME)+SWAY*(float)Math.sin((t-from)*SWAY_RATE+ph)*smooth((t-from-.3f)/.6f);
    }
    /** How far one slammed down is crumpled {@code t} seconds into the smash (0 to 1: at once as they strike the ground at {@code strike}, dying away). */
    static float crumple(float t,float strike){return Ease.smooth(t,strike-.005f,strike+.04f)*(float)Math.exp(-Math.max(0,t-strike-.04f)/CRUMPLE_TAU);}
    /**
     * Turns one it lifted as the smash leans them (after the renderer's turn to where they face, before they are drawn):
     * tipped back away from where the ground broke.
     */
    public static void turn(Entity e,float delta,float bodyYaw,MatrixStack m){
        if(VICTIMS.isEmpty())return;
        var v=VICTIMS.get(e.getId());if(v==null)return;
        float t=v.s.age(delta),lean=lean(v.s,e.getId(),t);
        if(Math.abs(lean)<.01f)return;
        // away from where the ground broke (or the way its user faced, for one right over it)
        Vec3d c=v.s.center;double dx=e.getX()-c.x,dz=e.getZ()-c.z;
        float away=dx*dx+dz*dz<.04?v.s.yaw:(float)Math.toDegrees(Math.atan2(-dx,dz));
        float face=MathHelper.wrapDegrees(bodyYaw-(away+180));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(face));
        // (after the renderer's turn, local +z is behind the body: a positive x turn tips the head back)
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(lean));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-face));
    }
    /**
     * Their arms and legs (players and the training dummies, whose limbs are the motion rig's): flung up and out as the
     * ground lifts them, the legs drawn up, flailing; (2.183.0) as they hang, swimming in the air, slower; yanked down
     * straight; their knees giving as they strike the ground.
     */
    public static MotionPose limbs(LivingEntity e,MotionPose pose,float delta){
        if(VICTIMS.isEmpty()||e==null)return pose;
        var v=VICTIMS.get(e.getId());if(v==null)return pose;
        float t=v.s.age(delta),from=v.s.thrownAt(t);if(Float.isNaN(from)||t<from)return pose;
        float yankAt=v.s.yankAt(t);boolean slams=!Float.isNaN(yankAt)&&v.s.slamsDown(e.getId());
        float strike=slams?v.s.strikeAt(t):Float.NaN,ease=v.s.easeFrom(e.getId(),t);
        if(slams?t>strike+.8f:t>ease+.6f)return pose;
        float fly=smooth((t-from)/.08f)*(slams?1-smooth((t-yankAt)/.08f):1-smooth((t-ease)/.5f));
        float down=slams?smooth((t-yankAt)/.06f)*(1-smooth((t-strike)/.1f)):0;
        float hit=slams?crumple(t,strike):0;
        if(fly<.001f&&down<.001f&&hit<.001f)return pose;
        float time=(e.age+delta)/20f,frantic=1-smooth((t-from-.25f)/.4f);
        MotionPose air=MotionPose.blend(afloat(time),flung(time),frantic);
        MotionPose p=fly>0?MotionPose.blend(pose,air,fly):pose.copy();
        if(down>0)p=MotionPose.blend(p,yanked(),down);
        MotionClips.land(p,hit);
        return p;
    }
    /** Lifted off the ground: the arms flung up and out, the head back, the legs drawn up with the knees bent, flailing. */
    static MotionPose flung(float time){
        float f1=(float)Math.sin(time*29),f2=(float)Math.sin(time*23+1.1f),f3=(float)Math.sin(time*37+2.3f);
        MotionPose p=new MotionPose();
        p.rot(HEAD,-24+4*f2,5*f1,3*f3);
        p.rot(BODY,-6+2*f3,3*f1,2*f2);
        p.rot(RIGHT_ARM,-28+10*f1,8,118+8*f2).rot(LEFT_ARM,-24+10*f3,-8,-112-8*f1);
        p.elbow[0]=-18+6*f2;p.elbow[1]=-24+6*f1;
        p.rot(RIGHT_LEG,-26+6*f2,4,7).rot(LEFT_LEG,-12+6*f1,-4,-7);
        p.knee[0]=48+8*f3;p.knee[1]=36+8*f2;
        return p;
    }
    /** (2.183.0) Hanging in the air: the arms out and up, waving slowly as if swimming, the head back, the legs kicking slowly. */
    static MotionPose afloat(float time){
        float a=(float)Math.sin(time*6.1f),b=(float)Math.sin(time*4.7f+1.3f),c=(float)Math.sin(time*7.9f+2.1f),d=(float)Math.sin(time*5.3f+.4f);
        MotionPose p=new MotionPose();
        p.rot(HEAD,-18+5*b,6*a,4*c);
        p.rot(BODY,-8+3*c,4*a,3*b);
        p.rot(RIGHT_ARM,-40+22*a,10,104+14*b).rot(LEFT_ARM,-36+22*c,-10,-100-14*d);
        p.elbow[0]=-22+12*b;p.elbow[1]=-26+12*a;
        p.rot(RIGHT_LEG,-20+16*d,4,8+4*a).rot(LEFT_LEG,-6+16*b,-4,-8-4*c);
        p.knee[0]=40+18*c;p.knee[1]=30+18*a;
        return p;
    }
    /** Yanked down by the mending: straight, the arms dragged up over the head, the legs together. */
    static MotionPose yanked(){
        MotionPose p=new MotionPose();
        p.rot(HEAD,10,0,0);p.rot(BODY,4,0,0);
        p.rot(RIGHT_ARM,-150,0,14).rot(LEFT_ARM,-150,0,-14);
        p.elbow[0]=-8;p.elbow[1]=-8;
        p.rot(RIGHT_LEG,4,0,2).rot(LEFT_LEG,4,0,-2);
        p.knee[0]=6;p.knee[1]=6;
        return p;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /**
     * How hard it shakes the camera (degrees) of its user and of whom it reached as its fists land, as everything is lifted
     * (2.183.0), as its fists mend the ground, and of whom it slams as they strike the ground; how fast each dies away; and
     * (2.183.0) the ground's rumble while they hang.
     */
    static final float SHAKE_BREAK=1.3f,SHAKE_LIFT=.7f,SHAKE_MEND=.9f,SHAKE_SLAM=1.2f,TAU_BREAK=.11f,TAU_LIFT=.16f,TAU_MEND=.08f,TAU_SLAM=.09f,RUMBLE=.12f;
    /** How far off the break is felt by those not in it (blocks: as strongly as for those in it within NEAR, none past FAR). */
    static final double NEAR=CrazyDiamondRules.BREAK_RADIUS+2,FAR=CrazyDiamondRules.BREAK_RADIUS+24;
    /** How hard H shakes this client's camera now (degrees, 0 if none). */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null||SMASHES.isEmpty())return 0;
        float most=0;int me=mc.player.getId();
        for(var e:SMASHES.entrySet()){
            var s=e.getValue();float t=s.age(delta);
            if(t<BREAK-.05f||t>SLAM+1)continue;
            boolean mine=e.getKey().equals(mc.player.getUuid())||s.did(me)>=0;
            double off=mc.player.getPos().distanceTo(s.center);
            float near=mine?1:(float)Math.max(0,Math.min(1,(FAR-off)/(FAR-NEAR)))*.6f;
            if(near<=0)continue;
            float k=0;
            if(s.broke()){
                k=Math.max(k,SHAKE_BREAK*DiamondRushHits.bump(t,BREAK,TAU_BREAK));
                k=Math.max(k,SHAKE_LIFT*DiamondRushHits.bump(t,REAR_FROM+.06f,TAU_LIFT));
                // the ground's rumble as they hang
                float hang=Ease.smooth(t,REARED-.2f,REARED+.2f)*(1-Ease.smooth(t,RESTORE-.1f,RESTORE));
                if(!Float.isNaN(s.lost))hang*=1-Ease.smooth(t,s.lost,s.lost+.1f);
                k=Math.max(k,RUMBLE*hang*(.7f+.3f*(float)Math.sin(t*23)));
            }
            if(s.mends())k=Math.max(k,SHAKE_MEND*DiamondRushHits.bump(t,RESTORE,TAU_MEND));
            // whom it slams down shake as they strike the ground (seen as their body is), its user and the rest as it is mended
            if(s.mends()){
                float strike=s.strikeAt(t);boolean slammed=!Float.isNaN(strike)&&s.slamsDown(me);
                k=Math.max(k,(slammed?SHAKE_SLAM:SHAKE_SLAM*.6f)*DiamondRushHits.bump(t,slammed?strike:SLAM,TAU_SLAM));
            }
            most=Math.max(most,k*near);
        }
        return most;
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    /** Whether the server takes this H (one of 2.183.0's says so, CrazyDiamondBreak.ENGINE) through the engine's input. */
    static boolean engine(){
        return dev.sangwoo.celestialfall.client.engine.EngineClient.canEngine()&&ClientPlayNetworking.canSend(CrazyDiamondBreak.ENGINE);
    }
    /**
     * H pressed here: the local player's smash begins at once if it may as far as this client knows (the stand out, its
     * user on the ground and free: not guarding, dashing, held or punching with their bare hands, none of its stand's other
     * skills on and none of this under way; it ready again, the cooldown's edge left to the server). What it did.
     */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();var old=SMASHES.get(pl.getUuid());UUID id=pl.getUuid();
        boolean free=StandManager.crazyDiamond(pl)&&DiamondPresence.out(pl)&&pl.isOnGround()&&!pl.hasVehicle()&&dev.sangwoo.celestialfall.client.engine.EngineClient.free()
            &&(!dev.sangwoo.celestialfall.client.engine.EngineClient.attacking()||DiamondCombo.mine(mc))&&!StandRush.localRushing()&&!DiamondPunch.localPunching()
            &&!DiamondPunch.localRestoring()&&!DiamondBlood.localBusy()&&!DiamondBeatdown.localOpening()&&!localActive()&&!localLifted();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
                DiamondCombo.yieldTo(now);
            float yaw=MathHelper.wrapDegrees(pl.getYaw());
            double[] c=CrazyDiamondRules.breakCenter(pl.getX(),pl.getY(),pl.getZ(),yaw);
            if(old!=null)old.sound.cut();
            var s=new Smash(now,0,StandRush.ticks,yaw,new Vec3d(c[0],c[1],c[2]),(int)(now*31+id.getLeastSignificantBits()));s.skin=DiamondSkin.of(id);
            s.here=true;s.pressedAt=now;s.prior=old==null?0:old.ready;s.ready=s.prior;
            SMASHES.put(id,s);begun(id,s);
        }
        return did;
    }
    /** A smash predicted here that the server never began ({@code start} its press's tick here): it stops short, its sound cut, its cooldown as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var s=SMASHES.get(mc.player.getUuid());
        if(s==null||!s.here||s.pressedAt!=start||s.serverStart!=Long.MIN_VALUE)return;
        if(Float.isNaN(s.stopped))s.stopped=Math.max(0,s.age(0));
        s.sound.cut();s.ready=s.prior;
    }
    /** Whether the local player's H is under way as far as this client knows (until the stand is back in its guard: the server's CrazyDiamondBreak.active). */
    static boolean localActive(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var s=SMASHES.get(mc.player.getUuid());
        return s!=null&&Float.isNaN(s.stopped)&&s.age(0)<LENGTH;
    }
    /** Whether H holds the local player where they stand now as far as this client knows (from the press until the slam: CrazyDiamondBreak.holding): their keys do nothing. */
    public static boolean localHolding(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var s=SMASHES.get(mc.player.getUuid());
        return s!=null&&Float.isNaN(s.stopped)&&s.age(0)<CrazyDiamondRules.HOLD/20f;
    }
    /** This player's smash (null if none was heard). */
    public static Smash of(UUID id){return SMASHES.get(id);}
    /** Everyone's smashes heard, with theirs. */
    static Map<UUID,Smash> all(){return SMASHES;}
    /** Whom the smashes heard lift, by their entity ids. */
    static Map<Integer,Victim> victims(){return VICTIMS;}
    /** The world tick this player's H is ready again (0 if none was heard). */
    public static long ready(UUID id){var s=SMASHES.get(id);return s==null?0:s.ready;}
    /** This player's stand is not Crazy Diamond: its cooldown is gone, as the server forgets it. */
    public static void forget(UUID id){var s=SMASHES.get(id);if(s!=null)s.ready=0;}
    /** For the checks: this player's smash as drawn here or not ("here/bound@age", "word@age", "none") and its prediction's counters. */
    public static String predictedDescribe(UUID id){
        var s=SMASHES.get(id);
        return (s==null?"none":String.format(java.util.Locale.ROOT,s.here?(s.serverStart!=Long.MIN_VALUE?"bound@%.2f":"here@%.2f"):"word@%.2f",s.age(0)))+"["+GoldCasts.counters(PREDICTION)+"]";
    }
    /** For the checks: this player's smash as "age,reached,lifted,slammed,stopped,lost,sounds,freed", or null. */
    public static String describe(UUID id,float delta){
        var s=SMASHES.get(id);if(s==null)return null;
        int lifted=0;for(int d:s.did)if(d==CrazyDiamondBreak.STRUCK)lifted++;
        return String.format(java.util.Locale.ROOT,"%.2f,%d,%d,%d,%d,%d,%d,%d",s.age(delta),s.reached.length,lifted,s.slammed.length,Float.isNaN(s.stopped)?0:1,Float.isNaN(s.lost)?0:1,s.sound.heard(),s.freed.size());
    }
    /** For the checks: how far one it lifted leans now (degrees), or NaN if the smash has no hold on them. */
    public static float leanOf(int entity,float delta){var v=VICTIMS.get(entity);return v==null?Float.NaN:lean(v.s,entity,v.s.age(delta));}

    /** H for Crazy Diamond's user on the map: the smash, if the stand is out. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=GLFW.GLFW_KEY_H||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldH)return false;heldH=false;return true;}
        if(heldH)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.crazyDiamond(mc.player))return false;
        heldH=true;
        if(DiamondPresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            BotandCamera.prepareInteraction();
            // the way it goes is the way the player faces now: the turn goes to the server before the press
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            dev.sangwoo.celestialfall.client.engine.EngineClient.skill(PREDICTION,dev.sangwoo.celestialfall.engine.SkillKeys.H,0,null,predict(mc));
        }
        return true;
    }
}
