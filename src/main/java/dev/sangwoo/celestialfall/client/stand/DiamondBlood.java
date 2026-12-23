package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.meteor.MiningPose;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondBlood;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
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
import net.minecraft.client.model.ModelPart;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;

/**
 * Crazy Diamond's T, its blood, as it is drawn (2.173.0, 2.174.0, 2.175.0; CrazyDiamondRules has the user's words and
 * the numbers). The server decides what a press is (CrazyDiamondBlood: a throw while the bottle is open, else the bottle in
 * the restoration mode with its user's blood on someone, else the splash) and tells all of it; here is what everyone sees,
 * each on its own clock:
 * <ul>
 * <li>{@link Splash}: (2.175.0) its user wipes the blood running from their head onto their hand and slashes it out
 * at the one in front of them, up to five blocks off, the stand slashing with them at their right (DiamondFling.splash:
 * the fingers drawn across the brow, wound by the left shoulder, swung down across to the right front as the blood
 * leaves the hand at RELEASE and carried on through). The blood flies as a crescent blade (DiamondBloodFx.blade) to whom
 * this client sees in its reach (the server's lane), landing after the server's flight for how far they are; it knocks
 * them about as it lands (DiamondBloodHits); whom it struck keeps it on them (a {@link Mark}, drawn on their body by
 * DiamondBloodFeature as the blade lands: {@link #showing}), and the one struck here has their screen covered with it a
 * second (DiamondBloodHud). Its user's own blood runs from their head and is wiped onto their palm (DiamondBloodFeature).</li>
 * <li>{@link Bottle}: in the restoration mode with its user's blood on someone, its user takes a glass bottle out of
 * their coat with their other hand and tosses it up in front of them; the stand, come round to their front right,
 * smashes it with its fist as the server's BOTTLE_BREAK comes; its shards fall into its user's other hand, held out to
 * catch them, its user flicks blood over them (each wet red as its drop lands) and tucks them into their coat.</li>
 * <li>{@link Throw}: every throw (the first one ending the bottle, and each T at least SHARD_EVERY after the last) has
 * its user reach into their coat with their throwing hand, draw a shard out and throw it as a discus with the whole body
 * (2.175.0, DiamondFling.throwing: wound far round to the right with the arm out behind at the shoulder's height, the
 * front foot set down, the hips, the shoulders and the arm unwinding through, swung round flat, fastest as it leaves the
 * hand THROW_LEAD on, carried on round across the body; the stand steps aside out of the way of the arm); it flies the
 * server's flat curve ({@link Flight}) to whom the blood is on, spinning flat and glowing the restoring light's yellow;
 * where it ends (in them, on a guard, on a block) the glass breaks and knocks them about (DiamondBloodHits). Until the server's flight is heard, a throw drawn here flies the curve this client works out the same way.</li>
 * </ul>
 * T is the key (Crazy Diamond's user's on the map; their chat is on Enter), the press going in the engine's input, and
 * what it will be (as far as this client knows) begun here at once ({@link #PREDICTION}).
 */
public final class DiamondBlood {
    // ───────────────────────────── the splash's clock (seconds) ─────────────────────────────

    /** The blood leaves the hand (the server's SPLASH_LEAVES: the slash) and the splash is over (SPLASH_LENGTH). */
    static final float RELEASE=CrazyDiamondRules.SPLASH_LEAVES/20f,LENGTH=CrazyDiamondRules.SPLASH_LENGTH/20f;
    /**
     * (2.175.0) The splash (the whole body's, DiamondFling.splash): the hand up to the face by LIFT, its fingers on the
     * forehead where the blood runs down at TOUCH, drawn across the brow by WIPED (the blood on the hand), wound for the
     * backhand by the left shoulder at COIL, unwinding by DRIVE, slashing down across to the right front as the blood
     * leaves the hand at RELEASE and carried on through to FOLLOW, held to SPLASH_HOLD, stepping back by STEP, standing at rest by
     * SPLASH_END and wholly let go by BACK.
     */
    static final float LIFT=.08f,TOUCH=.15f,WIPED=.23f,COIL=.33f,DRIVE=.4f,FOLLOW=.53f,SPLASH_HOLD=.66f,STEP=.8f,SPLASH_END=.95f,BACK=1.03f;
    /** (2.175.0) How long its user's own blood (DiamondBloodFeature: run from the head, wiped onto the palm) stays on them after their splash began, and how long it takes to fade (seconds). */
    static final float WOUND_STAYS=6.5f,WOUND_FADES=1.5f;
    /**
     * How strongly each of the wound's stages shows {@code t} seconds into its user's splash (stopped short at
     * {@code stopped}: it goes no further): run from the hairline as it begins, run down the brow and the cheek by the
     * touch, wiped across the brow onto the palm as the fingers draw across it (WIPED); each stage holds the one before
     * and more, so each comes in over the last.
     */
    static float[] wound(float t,float stopped){
        float at=Float.isNaN(stopped)?t:Math.min(t,stopped);
        float run=Ease.smooth(at,.04f,.14f),wiped=Ease.smooth(at,WIPED-.06f,WIPED+.01f);
        float a=Ease.smooth(t,0,.1f)*(1-Ease.smooth(t,WOUND_STAYS,WOUND_STAYS+WOUND_FADES));
        return new float[]{a*(1-wiped),a*run*(1-wiped),a*wiped};
    }
    /** How dry its user's blood is {@code t} seconds into the splash: its colour going toward a dark brown red {r, g, b}. */
    static float[] woundTint(float t){float d=Ease.smooth(t,1.5f,6);return new float[]{1-.38f*d,1-.5f*d,1-.5f*d};}
    /** Stopped short, the arm is back in this long (seconds). */
    static final float CUT=.15f;
    /** How long the blood flies to a body whose near side is {@code near} blocks ahead of its user's feet (seconds: the server's splashFlight), and the most it flies. */
    static float flight(double near){return CrazyDiamondRules.splashFlight(near)/20f;}
    static final float FLIGHT_MOST=CrazyDiamondRules.SPLASH_FLIGHT_MOST/20f;

    // ───────────────────────────── the bottle's clock (seconds) ─────────────────────────────

    /**
     * Its user's other hand in their coat by IN_COAT, out with the bottle by OUT (it shows in the hand from SHOWS), it
     * tossed up at TOSS; the stand smashes it at BREAK (the server's BOTTLE_BREAK).
     */
    static final float IN_COAT=.12f,SHOWS=.11f,OUT=.2f,COCK=.235f,TOSS=.3f,TOSSED=.42f,BREAK=CrazyDiamondRules.BOTTLE_BREAK/20f;
    /**
     * Its shards (2.174.0): the other hand held out to catch them by CATCH, they fall into it by CAUGHT; wetted by the main
     * hand's flick (wound by WET_WIND, snapped over them at WET_SNAP, followed to WET_FOLLOW); tucked into the coat (the
     * hand there by TUCK, they gone into it by TUCKED, held to TUCK_HELD), the hand let go by LET_GO.
     */
    static final float CATCH=.54f,CAUGHT=.62f,HOLD=.72f,TUCK=.86f,TUCKED=.88f,TUCK_HELD=.93f,LET_GO=1.08f;
    static final float WET_WIND=.6f,WET_SNAP=.7f,WET_FOLLOW=.78f;
    /** When shard {@code k}'s drop lands on it in the hand (and it is wet red). */
    static float wetAt(int k){return WET_SNAP+.035f+.008f*k;}
    /** The first shard leaves (the server's BOTTLE_FIRST), each throw THROW_LEAD after its press, and SHARD_EVERY between presses. */
    static final float FIRST=CrazyDiamondRules.BOTTLE_FIRST/20f,LEAD=CrazyDiamondRules.THROW_LEAD/20f,EVERY=CrazyDiamondRules.SHARD_EVERY/20f;
    /** Where the bottle is smashed, from its user's feet as it is tossed (blocks: ahead, to the right, up): if the stand is not drawn. */
    static final double SMASH_AHEAD=1.35,SMASH_RIGHT=.05,SMASH_UP=1.85;
    /**
     * A throw's clock from its press (seconds; 2.174.1, the whole body's: DiamondFling.throwing; 2.175.0, a discus): its
     * user's throwing hand in their coat by T_IN, the shard drawn out by T_OUT (in the hand from IN_HAND), wound far round
     * with the arm trailing out behind at the shoulder by T_COCK, the front foot down at T_PLANT, swept round flat: it
     * leaves the hand at LEAD (the server's THROW_LEAD), the arm followed through round across the front by T_FOLLOW; they
     * stand at rest again by T_END, the body all its own again by T_BACK.
     */
    static final float T_IN=.1f,IN_HAND=.13f,T_OUT=.17f,T_COCK=.255f,T_PLANT=.28f,T_FOLLOW=.44f,T_END=.86f,T_BACK=.92f;

    // ───────────────────────────── the stand ─────────────────────────────

    /** The bottle: the stand comes round to its user's front right (this far round from where they face, this far off, this much higher), turned in toward where the bottle goes up. */
    static final float BOTTLE_TURN=35,BOTTLE_SIDE=75,BOTTLE_AHEAD=.6f,BOTTLE_RAISE=.1f;
    /** Its fist on the bottle: thrown from STRIKE_FROM, landing at BREAK, held to HELD_TO, back in its guard by GUARDED; it stays in front until STAY and is back at its user's shoulder RETURN after. */
    static final float STRIKE_FROM=.36f,HELD_TO=.58f,GUARDED=.74f,STAY=.85f,RETURN=.4f;
    /** Its arms through it. */
    static final float ARMS=1.12f;

    // ───────────────────────────── the sounds ─────────────────────────────

    /** The splash's sheet: the flick's swish as it snaps, the drops that miss pattering on the floor further off. */
    static final GoldSounds.Cue[] SPLASH_SOUND={new GoldSounds.Cue(RELEASE-.073f,"crazy_diamond_blood_flick",1),new GoldSounds.Cue(RELEASE+.35f,"crazy_diamond_blood_patter",.7f)};
    /** The bottle's: the hand in the coat (the stand arrow's cloth: its rustles as the hand goes in and as the bottle
     *  comes out), out of the coat, the smash, the shards landing in the hand (the glass's break, quiet and high: a
     *  clink), the flick over them, their drops landing, the hand in the coat again with them. */
    static final GoldSounds.Cue[] BOTTLE_SOUND={new GoldSounds.Cue(.03f,"stand_arrow_cloth_2",.7f),new GoldSounds.Cue(.08f,"crazy_diamond_bottle_out",1),new GoldSounds.Cue(BREAK-.02f,"crazy_diamond_bottle_smash",1),
        new GoldSounds.Cue(CAUGHT-.03f,"crazy_diamond_shard_break",.3f,1.5f),new GoldSounds.Cue(WET_SNAP-.073f,"crazy_diamond_blood_flick",.6f,1.08f),new GoldSounds.Cue(WET_SNAP+.05f,"crazy_diamond_blood_patter",.45f,1.15f),
        new GoldSounds.Cue(TUCK-.07f,"stand_arrow_cloth_2",.55f,1.1f)};
    /** A throw's (from its press): the hand into the coat, the shard's clink out of it, the throw's whoosh as it leaves the hand. */
    static final GoldSounds.Cue[] THROW_SOUND={new GoldSounds.Cue(.03f,"stand_arrow_cloth_2",.5f,1.15f),new GoldSounds.Cue(T_OUT-.12f,"crazy_diamond_bottle_out",.5f,1.3f),
        new GoldSounds.Cue(LEAD-.02f,"crazy_diamond_shard_throw",1)};

    // ───────────────────────────── what is heard ─────────────────────────────

    /** A splash as heard. */
    public static final class Splash {
        public final long start;final long serverAge;long received;final float yaw;final int seed;
        /** (2.229.0) The skin its user's Crazy Diamond is drawn in (DiamondSkin: its fists go by it); set as it begins and every frame it is drawn. */
        public DiamondSkin skin=DiamondSkin.ORIGINAL;
        /** Its clock (seconds) when it was stopped short (NaN: it was not) and when it landed as heard here (NaN: not yet). */
        float stopped=Float.NaN,landedAt=Float.NaN;
        /** Whom it landed on (entity id, -1: no one) and what it did (CrazyDiamondBlood: NOBODY, GUARDED, STRUCK). */
        int target=-1,did=CrazyDiamondBlood.NOBODY;
        final GoldSounds.Run sound=new GoldSounds.Run(SPLASH_SOUND);
        /** Drawn here as its user's key went down (the local player's): its press's tick, the server's start once told, the ready it had before. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** Where the blood leaves the hand and where it flies to, fixed the first frame it is drawn after RELEASE (DiamondBloodFx), and how long it flies there (seconds: the server's flight for how far whom it is for is; NaN: not yet fixed). */
        Vec3d from,aim;double floor;int aimed=-1;float flight=Float.NaN;
        /** (2.175.0) The way its blade of blood lies (fixed with them): its chord, and the way its keen edge bows (DiamondBloodFx.orient). */
        Vec3d chord,bulge;
        /** Whom it is for as drawn then (their feet, half width, height: null if no one), and each drop's end (DiamondBloodFx.plan): when it meets them, when it lies on the floor (seconds after the release, NaN: it does not). */
        Vec3d body;double bodyHalf,bodyTall;float[] meets,lands;
        /** Whether its splat on whom it landed was heard (its sound played), and whether the server has said it landed on someone (its splat to come as the blade is drawn landing: splatDue). */
        boolean splatted,splatHeard;
        Splash(long start,long serverAge,long received,float yaw,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.seed=seed;}
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        boolean is(long s){return start==s||serverStart==s;}
        public boolean landed(){return !Float.isNaN(landedAt);}
        public boolean stopped(){return !Float.isNaN(stopped);}
        public int target(){return target;}
        public int did(){return did;}
        public float yaw(){return yaw;}
        public int seed(){return seed;}
        /** Whether its blood left the hand (it was not stopped short before RELEASE). */
        boolean flew(){return Float.isNaN(stopped)||stopped>=RELEASE;}
    }
    /** A bottle as heard: its throws and the flights of its shards. */
    public static final class Bottle {
        public final long start;final long serverAge,received;final float yaw;final int seed;
        /** (2.229.0) The skin its user's Crazy Diamond is drawn in (DiamondSkin: its fists go by it); set as it begins and every frame it is drawn. */
        public DiamondSkin skin=DiamondSkin.ORIGINAL;
        /** Whom the blood is on (entity id). */
        int target;
        /** Its clock (seconds) when it was stopped short before the smash (NaN: it was not) and when it was over (NaN: not yet), why, and how many of its shards had gone. */
        float stopped=Float.NaN,ended=Float.NaN;int why=-1,thrownAtEnd=-1;
        /** Each shard's throw (null: not pressed) and flight (null: not left). */
        final Throw[] throwsOf=new Throw[CrazyDiamondRules.SHARDS];
        final Flight[] flights=new Flight[CrazyDiamondRules.SHARDS];
        final GoldSounds.Run sound=new GoldSounds.Run(BOTTLE_SOUND);
        /** Drawn here as its user's key went down (the local player's): its press's tick, the server's start once told, the ready it had before. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** Where it is smashed (fixed as it is tossed: DiamondBloodFx) and its user's feet then; where the drops that wet the shards leave the hand. */
        Vec3d smash,wetFrom;
        Bottle(long start,long serverAge,long received,float yaw,int seed,int target){
            this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.seed=seed;this.target=target;
            // its first throw is the bottle's own (pressed as if THROW_LEAD before the first shard leaves)
            throwsOf[0]=new Throw(0,FIRST-LEAD);
        }
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        boolean is(long s){return start==s||serverStart==s;}
        public boolean stopped(){return !Float.isNaN(stopped);}
        public boolean over(){return !Float.isNaN(ended)||stopped();}
        /** Whether it got as far as its smash (its shards are out: not stopped short before it, nor over before it). */
        boolean smashed(){return !stopped()&&(Float.isNaN(ended)||ended>=BREAK-.001f);}
        /** How many of its throws have been pressed (the first counted from its start). */
        int pressed(){int n=0;for(var t:throwsOf)if(t!=null&&Float.isNaN(t.stopped))n++;return n;}
        /** The latest throw pressed by {@code b} seconds into it (null: none). */
        Throw latest(float b){Throw best=null;for(var t:throwsOf)if(t!=null&&t.at<=b&&(best==null||t.at>best.at))best=t;return best;}
        /** When its next throw may be pressed (seconds on its clock): SHARD_EVERY after the last press. */
        float nextThrow(){float last=FIRST-LEAD;for(var t:throwsOf)if(t!=null&&Float.isNaN(t.stopped))last=Math.max(last,t.at+t.skipped);return last+EVERY;}
        public int target(){return target;}
        public int seed(){return seed;}
        public float yaw(){return yaw;}
    }
    /**
     * A throw: shard {@code k}, pressed {@code at} seconds into its bottle, stopped short if the server never threw it; its
     * sounds; and, fixed the first frame it is drawn past its release, the way it leaves the hand as this client works it
     * out (the server's way: CrazyDiamondRules.thrownFrom, thrownOut, bend, flight), flown until the server's flight is
     * heard.
     */
    public static final class Throw {
        final int k;float at;float stopped=Float.NaN;
        /** (2.238.0) Seconds erased out of it (TimeSkips): {@link #at} is that much sooner than its press, which its next one is still counted from. */
        float skipped;
        boolean here;long pressedTick=Long.MIN_VALUE;boolean bound;
        final GoldSounds.Run sound=new GoldSounds.Run(THROW_SOUND);
        /** Where it left the hand as drawn here, the server's way from it (its from, its bend, its ticks), the one it flies at. */
        Vec3d drawnFrom;double[] from,bend;int ticks;
        Throw(int k,float at){this.k=k;this.at=at;}
        /** Whether it is drawn flying on its own way (its release drawn here, the server's flight not yet heard). */
        boolean flew(){return from!=null;}
    }
    /** A shard's flight as the server threw it: from its user's hand, bowed through {@code bend}, to whom the blood is on, over {@code ticks}. */
    public static final class Flight {
        final int k,target,ticks;final long left,serverAge,received;final double[] from,bend;
        /** Where this client drew it as it left (the hand here), the way from the server's from to it: faded out over the first of its flight. */
        Vec3d drawnFrom;
        /** Seconds added to its age: a throw drawn here flew on its own way before the server's flight was heard, and goes on from there. */
        float shift;
        /** Its clock (seconds) when it ended as heard here (NaN: not yet), what it did (CrazyDiamondBlood: HIT, BLOCKED, WALL, LOST) and where it ended. */
        float endedAt=Float.NaN;int did=-1;Vec3d endAt;
        /** Its end's sound was played. */
        boolean endHeard;
        Flight(int k,int target,long left,long serverAge,long received,int ticks,double[] from,double[] bend){
            this.k=k;this.target=target;this.left=left;this.serverAge=serverAge;this.received=received;this.ticks=ticks;this.from=from;this.bend=bend;
        }
        /** Seconds since it left. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f+shift;}
        /** How far along its curve it is (0 to 1). */
        public double u(float t){return Math.max(0,Math.min(1,t*20/ticks));}
        public boolean ended(){return !Float.isNaN(endedAt);}
        public int did(){return did;}
    }
    /** A user's blood on someone: since {@code landed} on the server, on which side of them (degrees: 0 their front, 90 their right, 180 their back). */
    public static final class Mark {
        final UUID user;final int target;final long landed,serverAge,received;final float side;
        /** When the server said it was gone (seconds on its clock; NaN: not said). */
        float goneAt=Float.NaN;
        /** (2.175.0) The same user's mark on them that this one took over from (null: none), drawn until the blade bringing this one lands (showing). */
        Mark before;
        Mark(UUID user,int target,long landed,long serverAge,long received,float side){this.user=user;this.target=target;this.landed=landed;this.serverAge=serverAge;this.received=received;this.side=side;}
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        public float side(){return side;}
        public UUID user(){return user;}
    }

    private static final Map<UUID,Splash> SPLASHES=new HashMap<>();
    private static final Map<UUID,Bottle> BOTTLES=new HashMap<>();
    private static final List<Mark> MARKS=new ArrayList<>();
    /** Each user's splash and bottle ready ticks (the server's word, told with every news of either). */
    private static final Map<UUID,long[]> READY=new HashMap<>();
    /**
     * The local player's T as this client predicts it (engine.CastPrediction): what it will be is begun here as T goes
     * down if it may (the stand out, its user free, it ready again), the press going in the engine's input; the server's
     * word binds to it, one the server never began stops short.
     */
    static final dev.sangwoo.celestialfall.engine.CastPrediction PREDICTION=dev.sangwoo.celestialfall.client.engine.EngineClient.register(
        new dev.sangwoo.celestialfall.engine.CastPrediction("crazy_diamond_blood",DiamondBlood::undo));
    /** When the local player's screen was covered with blood (StandRush.ticks; MIN: never). */
    private static long blinded=Long.MIN_VALUE/4;
    private static Object world;
    private static boolean heldT;
    private DiamondBlood(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(CrazyDiamondBlood.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            Runnable act;
            switch(type){
                case CrazyDiamondBlood.THROW->{
                    long bottle=b.readLong(),pressed=b.readLong();int k=b.readVarInt(),target=b.readInt();
                    act=()->thrown(mc,user,bottle,pressed,k,target);
                }
                case CrazyDiamondBlood.THROWN,CrazyDiamondBlood.SHARD_HIT->{
                    int k=b.readVarInt(),target=b.readInt();long left=b.readLong(),now=b.readLong();int ticks=b.readVarInt();
                    double[] from={b.readDouble(),b.readDouble(),b.readDouble()},bend={b.readDouble(),b.readDouble(),b.readDouble()};
                    int did=b.readUnsignedByte();double ax=b.readDouble(),ay=b.readDouble(),az=b.readDouble();
                    Vec3d at=Double.isNaN(ax)?null:new Vec3d(ax,ay,az);
                    act=()->shard(mc,user,type,k,target,left,now,ticks,from,bend,did,at);
                }
                case CrazyDiamondBlood.BOTTLE_END->{
                    long bottle=b.readLong(),now=b.readLong();int why=b.readUnsignedByte();long ready=b.readLong();int thrown=b.readVarInt();
                    act=()->ended(user,bottle,now,why,ready,thrown);
                }
                case CrazyDiamondBlood.BLOOD->{
                    int target=b.readInt();long landed=b.readLong(),now=b.readLong();float side=b.readableBytes()>=4?b.readFloat():0;
                    act=()->blood(mc,user,target,landed,now,side);
                }
                default->{
                    long start=b.readLong(),now=b.readLong();float yaw=b.readFloat();long splashReady=b.readLong(),bottleReady=b.readLong();
                    int target=b.readInt();int did=b.readUnsignedByte();
                    if(!Float.isFinite(yaw))return;
                    act=()->event(mc,user,type,start,now,yaw,splashReady,bottleReady,target,did);
                }
            }
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                if(world!=mc.world)clear();
                act.run();
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{stopSounds(mc);clear();heldT=false;}));
        ClientTickEvents.END_CLIENT_TICK.register(DiamondBlood::tick);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(DiamondBloodFx::renderBottles);
    }
    private static void clear(){SPLASHES.clear();BOTTLES.clear();MARKS.clear();READY.clear();blinded=Long.MIN_VALUE/4;world=MinecraftClient.getInstance().world;}
    private static void stopSounds(MinecraftClient mc){
        for(var s:SPLASHES.values())s.sound.stop(mc);
        for(var b:BOTTLES.values()){b.sound.stop(mc);for(var th:b.throwsOf)if(th!=null)th.sound.stop(mc);}
    }

    /**
     * (2.175.0) Whether the tick at {@code t} seconds into {@code s} (the server having said its blood landed on someone)
     * is the one to hear its splat: the tick that reaches the blade drawn landing on them (DiamondBloodHits.bladeLands),
     * waiting no more than HELD_MOST after the word came (the real-game look: on its user's screen the word comes a tick or
     * so before the blade is drawn there, and its splat was heard before it landed).
     */
    static boolean splatDue(Splash s,float t){
        if(!s.landed())return false;
        float land=DiamondBloodHits.bladeLands(s);
        if(Float.isNaN(land))return true;
        return t+.026f>=Math.min(land,s.landedAt+DiamondBloodHits.HELD_MOST);
    }
    /** The sounds, on their own clocks (loud for its user and whom it is for); the old let go. */
    private static void tick(MinecraftClient mc){
        if(mc.world==null||mc.isPaused())return;
        if(world!=mc.world)clear();
        for(var e:SPLASHES.entrySet()){
            var s=e.getValue();float t=s.age(0);if(t>LENGTH+2)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(e.getKey())||mc.player.getId()==s.target);
            // the drops that miss patter on the floor only if the blood flew
            if(!s.flew())s.sound.cut();
            s.sound.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos()));
            if(s.splatHeard&&!s.splatted&&splatDue(s,t)){
                s.splatted=true;
                var on=mc.world.getEntityById(s.target);
                GoldSounds.play(mc,"crazy_diamond_blood_splat",GoldSounds.volume(mc,ours,on==null?null:on.getPos(),user==null?null:user.getPos())*(s.did==CrazyDiamondBlood.GUARDED?.7f:1),1);
            }
        }
        for(var e:BOTTLES.entrySet()){
            var b=e.getValue();float t=b.age(0);
            var user=mc.world.getPlayerByUuid(e.getKey());
            var target=mc.world.getEntityById(b.target);
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(e.getKey())||mc.player.getId()==b.target);
            if(t<LET_GO+1)b.sound.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos()));
            // each throw's sheet on its own clock (the hand into the coat, the shard out, the whoosh as it leaves the
            // hand): none for a bottle stopped short, a throw the server never threw or one after its bottle was over
            for(var th:b.throwsOf){
                if(th==null)continue;float c=t-th.at;if(c<-.05f||c>2)continue;
                if(b.stopped()||!Float.isNaN(th.stopped)&&c>=th.stopped||!Float.isNaN(b.ended)&&th.at>=b.ended)th.sound.cut();
                th.sound.tick(mc,c,GoldSounds.volume(mc,ours,user==null?null:user.getPos()));
            }
            // each shard's flight: its end's sound as it ends (as it is drawn ending here: endsAt)
            for(var f:b.flights){
                if(f==null)continue;
                if(f.ended()&&!f.endHeard&&f.age(0)>=f.endedAt-.026f){
                    f.endHeard=true;
                    Vec3d at=f.endAt;float v=GoldSounds.volume(mc,ours,at,user==null?null:user.getPos());
                    if(f.did==CrazyDiamondBlood.HIT)GoldSounds.play(mc,"crazy_diamond_shard_hit",v,.96f+.02f*f.k);
                    else if(f.did!=CrazyDiamondBlood.LOST)GoldSounds.play(mc,"crazy_diamond_shard_break",v*(f.did==CrazyDiamondBlood.WALL?.8f:1),1);
                }
            }
        }
        SPLASHES.values().removeIf(s->s.age(0)>LENGTH+6);
        BOTTLES.values().removeIf(b->b.age(0)>60||b.over()&&b.age(0)>(Float.isNaN(b.ended)?b.stopped:b.ended)+3);
        MARKS.removeIf(m->m.age(0)>CrazyDiamondRules.BLOOD_TICKS/20f+.5f||!Float.isNaN(m.goneAt)&&m.age(0)>m.goneAt+.4f);
    }

    /** The splash's and the bottle's news: begun (the local player's bound to what was drawn here), landed, stopped. */
    private static void event(MinecraftClient mc,UUID id,int type,long start,long serverNow,float yaw,long splashReady,long bottleReady,int target,int did){
        READY.put(id,new long[]{splashReady,bottleReady});
        boolean own=mc.player!=null&&mc.player.getUuid().equals(id)&&engine();
        switch(type){
            case CrazyDiamondBlood.SPLASH->{
                var s=SPLASHES.get(id);
                if(own){
                    long here=PREDICTION.began(start,mc.world.getTime());
                    if(here==dev.sangwoo.celestialfall.engine.CastPrediction.NONE){PREDICTION.took(start,mc.world.getTime());s=SPLASHES.get(id);}
                    else if(s!=null&&s.here&&s.pressedAt==here){s.serverStart=start;return;}
                    // drawn here as a bottle or a throw: that stops short, the splash is drawn from the word
                    else stopHere(id,here);
                }
                if(s!=null&&s.is(start))return;
                if(s!=null)s.sound.cut();
                s=new Splash(start,serverNow-start,StandRush.ticks,yaw,(int)(start*31+id.getLeastSignificantBits()));s.skin=DiamondSkin.of(id);SPLASHES.put(id,s);begun(id,s);
            }
            case CrazyDiamondBlood.SPLASHED->{
                var s=SPLASHES.get(id);if(s==null||!s.is(start))return;
                s.landedAt=GoldCasts.when(s.here,serverNow,start,s.age(0));s.target=target;s.did=did;
                // its splat on whom it landed (a guard's too): heard as the blade is drawn landing (tick); the screen of the one it struck covered with it
                if(did!=CrazyDiamondBlood.NOBODY&&!s.splatted)s.splatHeard=true;
                if(did==CrazyDiamondBlood.STRUCK&&mc.player!=null&&mc.player.getId()==target)blinded=StandRush.ticks;
            }
            case CrazyDiamondBlood.SPLASH_STOPPED->{
                var s=SPLASHES.get(id);if(s==null)return;
                if(Float.isNaN(s.stopped))s.stopped=Math.max(0,s.age(0));
                if(s.age(0)<RELEASE+.05f)s.sound.cut();
            }
            case CrazyDiamondBlood.BOTTLE->{
                var b=BOTTLES.get(id);
                if(own){
                    long here=PREDICTION.began(start,mc.world.getTime());
                    if(here==dev.sangwoo.celestialfall.engine.CastPrediction.NONE){PREDICTION.took(start,mc.world.getTime());b=BOTTLES.get(id);}
                    else if(b!=null&&b.here&&b.pressedAt==here){b.serverStart=start;b.target=target;return;}
                    else stopHere(id,here);
                }
                if(b!=null&&b.is(start))return;
                if(b!=null)b.sound.cut();
                b=new Bottle(start,serverNow-start,StandRush.ticks,yaw,(int)(start*37+id.getMostSignificantBits()),target);b.skin=DiamondSkin.of(id);BOTTLES.put(id,b);thrownBy(id,b,b.throwsOf[0]);
            }
            case CrazyDiamondBlood.BOTTLE_STOPPED->{
                var b=BOTTLES.get(id);if(b==null||!b.is(start))return;
                if(Float.isNaN(b.stopped))b.stopped=Math.max(0,b.age(0));
                b.sound.cut();
            }
            default->{}
        }
    }
    /** A splash begins to be drawn; (2.238.0) time can be erased out of it (King Crimson's clone struck: TimeSkips), once the server tells of it and until it is stopped short. */
    private static void begun(UUID id,Splash s){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.blow(id,CrazyDiamondRules.SPLASH_LEAVES,CrazyDiamondRules.SPLASH_LENGTH,()->s.here&&s.serverStart==Long.MIN_VALUE||!Float.isNaN(s.stopped)||SPLASHES.get(id)!=s?-1:s.serverAge+StandRush.ticks-s.received,n->s.received-=n);
    }
    /**
     * (2.238.0) A throw of a bottle's (the first too) may be drawn from now: time erased out of it takes on only its own
     * clock (its user's throwing motion), not the bottle's nor the shards' flights.
     */
    private static void thrownBy(UUID id,Bottle b,Throw th){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.motion(id,Math.round(T_END*20),
            ()->b.here&&b.serverStart==Long.MIN_VALUE||th.here&&!th.bound||!Float.isNaN(th.stopped)||b.stopped()||BOTTLES.get(id)!=b||b.throwsOf[th.k]!=th?-1:b.serverAge+StandRush.ticks-b.received-Math.round(th.at*20),
            n->{th.at-=n/20f;th.skipped+=n/20f;});
    }
    /** The local player's press at {@code here} drawn here as something else than what the server began: it stops short. */
    private static void stopHere(UUID id,long here){
        var s=SPLASHES.get(id);
        if(s!=null&&s.here&&s.pressedAt==here&&s.serverStart==Long.MIN_VALUE&&Float.isNaN(s.stopped)){s.stopped=Math.max(0,s.age(0));s.sound.cut();s.splatted=true;}
        var b=BOTTLES.get(id);
        if(b!=null&&b.here&&b.pressedAt==here&&b.serverStart==Long.MIN_VALUE&&Float.isNaN(b.stopped)){b.stopped=Math.max(0,b.age(0));b.sound.cut();}
        if(b!=null)for(var t:b.throwsOf)if(t!=null&&t.here&&t.pressedTick==here&&!t.bound&&Float.isNaN(t.stopped))t.stopped=Math.max(0,b.age(0)-t.at);
    }
    /** A throw pressed (its user draws a shard out of the coat and throws it): the {@code k}th shard of the bottle begun at {@code bottleStart}, pressed at {@code pressed}. */
    private static void thrown(MinecraftClient mc,UUID id,long bottleStart,long pressed,int k,int target){
        var b=BOTTLES.get(id);if(b==null||!b.is(bottleStart)||k<0||k>=CrazyDiamondRules.SHARDS)return;
        boolean own=mc.player!=null&&mc.player.getUuid().equals(id)&&engine();
        if(own){
            long here=PREDICTION.began(pressed,mc.world.getTime());
            if(here==dev.sangwoo.celestialfall.engine.CastPrediction.NONE)PREDICTION.took(pressed,mc.world.getTime());
            else{
                // drawn here: that throw is the server's now (whatever shard this client thought it was)
                for(var t:b.throwsOf)if(t!=null&&t.here&&t.pressedTick==here){
                    if(t.k!=k){b.throwsOf[t.k]=null;var moved=new Throw(k,t.at);moved.here=true;moved.pressedTick=here;moved.bound=true;moved.drawnFrom=t.drawnFrom;moved.from=t.from;moved.bend=t.bend;moved.ticks=t.ticks;b.throwsOf[k]=moved;thrownBy(id,b,moved);}
                    else t.bound=true;
                    return;
                }
                stopHere(id,here);
            }
        }
        var t=b.throwsOf[k];
        if(t!=null&&Float.isNaN(t.stopped)){t.bound=true;return;}
        // (its bottle's clock reads from its start here: the server's, or this client's press drawn ahead of it, on the
        // same world clock)
        t=new Throw(k,(pressed-b.start)/20f);t.bound=true;
        b.throwsOf[k]=t;b.target=target;thrownBy(id,b,t);
    }
    /** The most a shard's flight heard before its hand here lets it go waits for the hand (seconds). */
    static final float EARLY_MOST=.15f;
    /** A shard left, struck, or was stopped. */
    private static void shard(MinecraftClient mc,UUID id,int type,int k,int target,long left,long now,int ticks,double[] from,double[] bend,int did,Vec3d at){
        var b=BOTTLES.get(id);if(b==null||k<0||k>=CrazyDiamondRules.SHARDS)return;
        var f=b.flights[k];
        if(type==CrazyDiamondBlood.THROWN||f==null){
            if(f==null||f.left!=left){
                f=new Flight(k,target,left,now-left,StandRush.ticks,ticks,from,bend);
                if(b.throwsOf[k]==null){var t=new Throw(k,b.age(0)-LEAD);t.bound=true;b.throwsOf[k]=t;thrownBy(id,b,t);}
                var th=b.throwsOf[k];
                if(th.flew()){
                    // drawn flying here already (on its own way since its release here): it goes on from where it is
                    f.drawnFrom=th.drawnFrom;
                    f.shift=Math.max(0,b.age(0)-th.at-LEAD)-f.age(0);
                }else{
                    // where this client draws it leaving: the hand as drawn now; heard a little before the hand here
                    // lets it go (this client's clock a tick or two behind the server's), it waits for the hand
                    var user=mc.world.getPlayerByUuid(id);
                    if(user!=null)f.drawnFrom=throwHand(user,user.getLerpedPos(1),DiamondBloodFx.bodyYaw(user,1),LEAD);
                    float early=th.at+LEAD-b.age(0);
                    if(early>0)f.shift=-Math.min(early,EARLY_MOST);
                }
                b.flights[k]=f;
            }
        }
        if(type==CrazyDiamondBlood.SHARD_HIT&&!f.ended()){
            f.endedAt=endsAt(f,left,now);f.did=did;
            f.endAt=at!=null?at:DiamondBloodFx.flightAt(mc,f,f.endedAt);
        }
    }
    /**
     * (2.174.0) Where on its own clock (seconds) a shard's flight heard to have ended ends here: as far along its curve as
     * the server's was when it struck ({@code struck} - {@code left} ticks), or now if it was drawn there already (the
     * usual: the news comes after). Heard sooner (this client's clock some ticks behind the server's, its hand here late:
     * the multiplayer check's starved clients), it is drawn on to there and ends then, its sound with it; it was cut short
     * where it was drawn, its strike heard before its throw.
     */
    static float endsAt(Flight f,long left,long struck){return Math.max(Math.max(0,f.age(0)),(struck-left)/20f);}
    /** The bottle over: why, its ready tick, how many of its shards had gone (the rest fall). */
    private static void ended(UUID id,long bottleStart,long now,int why,long ready,int thrown){
        var r=READY.computeIfAbsent(id,i->new long[2]);r[1]=ready;
        var b=BOTTLES.get(id);if(b==null||!b.is(bottleStart))return;
        if(Float.isNaN(b.ended)){b.ended=Math.max(0,b.age(0));b.why=why;b.thrownAtEnd=thrown;}
        // over before its smash: nothing of it was out (as stopped short)
        if(b.ended<BREAK-.001f&&Float.isNaN(b.stopped)){b.stopped=b.ended;b.sound.cut();}
    }
    /** A user's blood on someone (or gone off them). */
    private static void blood(MinecraftClient mc,UUID user,int target,long landed,long now,float side){
        Mark had=null;for(var m:MARKS)if(m.user.equals(user)&&m.target==target){had=m;break;}
        if(landed==Long.MIN_VALUE){if(had!=null&&Float.isNaN(had.goneAt))had.goneAt=Math.max(0,had.age(0));return;}
        if(had!=null&&had.landed==landed&&Float.isNaN(had.goneAt))return;
        if(had!=null)MARKS.remove(had);
        var mark=new Mark(user,target,landed,now-landed,StandRush.ticks,side);
        if(had!=null&&Float.isNaN(had.goneAt)){mark.before=had;had.before=null;}
        MARKS.add(mark);
    }
    /**
     * (2.175.0) The mark drawn for {@code m} now: while the blade of blood that brought it is still drawn on its way to
     * them (the server's blow and its word of the blood come a tick or so before the blade drawn here lands:
     * DiamondBloodHits.bladeHeld), the one it took over from, if any (null: nothing yet).
     */
    public static Mark showing(Mark m,float delta){
        return DiamondBloodHits.bladeHeld(SPLASHES.get(m.user),m.target,delta)?m.before:m;
    }

    // ───────────────────────────── the arms ─────────────────────────────

    /**
     * The flick that wets the shards in the other hand (2.174.0): from up at its right, snapped across to just above the
     * other hand held out at its side (the drops flung on down onto them), followed through past it.
     */
    static final MiningPose.Track WET_FLICK=new MiningPose.Track(new float[]{WET_WIND,WET_SNAP,WET_FOLLOW},new float[][]{
        {-112,8,0,-72},{-88,-58,0,-36},{-70,-62,0,-38}},1);
    /**
     * The other arm (as a right arm, as the others: mirrored on the left arm, which it mostly is): takes the bottle out of
     * the coat, dips (COCK) and tosses it up (struck from the dip, 0.065 s for its 78 degrees); then (2.174.0) held out to
     * its side, in front at the chest's height, the elbow under the hand, to catch its shards (out past the body, so that
     * they are seen on it from behind: held in front of the chest, the arm hid them), dipping as they land, and into the
     * coat with them.
     */
    static final MiningPose.Track BOTTLE_ARM=new MiningPose.Track(new float[]{IN_COAT,OUT,COCK,TOSS,TOSSED,CATCH,CAUGHT,HOLD,TUCK,TUCK_HELD},new float[][]{
        {-48,-44,0,-118},{-72,-12,0,-78},{-50,2,4,-90},{-128,6,0,-22},{-112,4,0,-26},
        {-26,8,0,-92},{-22,6,0,-100},{-24,6,0,-96},{-6,-58,0,-114},{-6,-58,0,-112}},3);
    /** How much the flick over the shards holds the arm {@code b} seconds into the bottle. */
    static float wetWeight(float b){return Ease.smooth(b,.5f,WET_WIND)*(1-Ease.smooth(b,WET_FOLLOW+.02f,WET_FOLLOW+.17f));}
    /** How much the other arm is the bottle's {@code b} seconds in (out of the coat, the toss, the catch, the tuck). */
    static float bottleWeight(float b,float stopped){
        float w=Ease.smooth(b,0,.1f)*(1-Ease.smooth(b,TUCK_HELD+.01f,LET_GO));
        if(!Float.isNaN(stopped))w*=1-Ease.smooth(b,stopped,stopped+CUT);
        return w;
    }
    /** Whether a throw shows its body {@code c} seconds after its press: from its press until it is let go ({@code cut}: let go then, NaN: as it goes). */
    static boolean throwShows(float c,float cut){return c>=0&&c<(Float.isNaN(cut)?T_BACK:Math.min(T_BACK,cut+CUT));}
    /** When the other arm lets go of the bottle (seconds on its clock; NaN: as it goes): stopped short before the smash, or over before its shards were tucked away. */
    static float bottleCut(Bottle b){
        if(b.stopped())return b.stopped;
        return !Float.isNaN(b.ended)&&b.ended<TUCK_HELD?b.ended:Float.NaN;
    }
    /** When a throw's body lets go (seconds after its press; NaN: as it goes): its press refused, or its bottle over before its shard left the hand. */
    static float throwCut(Bottle b,Throw th){
        if(!Float.isNaN(th.stopped))return th.stopped;
        return !Float.isNaN(b.ended)&&b.ended<th.at+LEAD?Math.max(0,b.ended-th.at):Float.NaN;
    }
    /**
     * The user's body through T (MotionPlayerModel calls it after the rig and every other pose, before the outer layers
     * are copied): the splash and its throws with the whole body (2.174.1, DiamondFling), the other arm taking the bottle
     * out, tossing it up, catching its shards and tucking them into the coat, and the main arm's flick over them.
     */
    public static void arms(net.minecraft.client.render.entity.model.PlayerEntityModel<?> model,PlayerEntity player,float delta){
        if(SPLASHES.isEmpty()&&BOTTLES.isEmpty())return;
        boolean right=player.getMainArm()!=Arm.LEFT;
        var s=SPLASHES.get(player.getUuid());
        if(s!=null){
            float t=s.age(delta),w=DiamondFling.splashWeight(t,s.stopped);
            if(w>0)whole(model,player,delta,DiamondFling.splash(t,s.stopped,right),w,w);
        }
        var b=BOTTLES.get(player.getUuid());
        if(b!=null){
            float t=b.age(delta),cut=bottleCut(b);
            float w=bottleWeight(t,cut);
            if(w>0)apply(right?model.leftArm:model.rightArm,BOTTLE_ARM.at(Float.isNaN(cut)?t:Math.min(t,cut)),w,right);
            if(b.smashed()){
                float v=wetWeight(t)*(Float.isNaN(cut)?1:1-Ease.smooth(t,cut,cut+CUT));
                if(v>0)apply(right?model.rightArm:model.leftArm,WET_FLICK.at(Float.isNaN(cut)?t:Math.min(t,cut)),v,!right);
            }
            var th=b.smashed()?b.latest(t):null;
            float tc=th==null?Float.NaN:throwCut(b,th);
            if(th!=null&&throwShows(t-th.at,tc)){
                float c=t-th.at,v=DiamondFling.throwWeight(c,tc);
                if(v>0)whole(model,player,delta,DiamondFling.throwing(c,tc,right),v,DiamondFling.throwOffWeight(c,tc));
            }
        }
    }
    /**
     * Lays a whole-body pose (DiamondFling's) over the body as it is, {@code w} of the way (its torso, hips, legs, head and
     * main arm; its other arm {@code off} of the way): each part's turn eased the shortest way round (quaternions), its
     * place straight. Walking or in the air, the legs and the hips go as the steps take them and the upper body flings
     * over them (MiningPose's way). The head keeps the look it has, nodded and tilted by the pose's, and goes with the neck.
     */
    static void whole(net.minecraft.client.render.entity.model.PlayerEntityModel<?> model,PlayerEntity player,float delta,MotionPose pose,float w,float off){
        boolean right=player.getMainArm()!=Arm.LEFT;
        if(player instanceof net.minecraft.client.network.AbstractClientPlayerEntity c&&delta>=0&&delta<=1.001f){
            float walk=Math.max(CombatClient.moving(c.getUuid(),delta),c.isOnGround()?0:1);
            if(walk>0){
                var steps=CombatClient.pose(c,delta);
                for(int i=MotionPose.RIGHT_LEG;i<=MotionPose.LEFT_LEG;i++)for(int j=0;j<3;j++)pose.joint[i][j]=MathHelper.lerp(walk,pose.joint[i][j],steps.joint[i][j]);
                for(int i=0;i<2;i++)pose.knee[i]=MathHelper.lerp(walk,pose.knee[i],steps.knee[i]);
                pose.bob=MathHelper.lerp(walk,pose.bob,steps.bob);pose.shift=MathHelper.lerp(walk,pose.shift,steps.shift);pose.lean=MathHelper.lerp(walk,pose.lean,steps.lean);
            }
        }
        ModelPart[] parts={model.head,model.body,model.rightArm,model.leftArm,model.rightLeg,model.leftLeg};
        ModelPart[] bends={model.rightArm.getChild("elbow"),model.leftArm.getChild("elbow"),model.rightLeg.getChild("knee"),model.leftLeg.getChild("knee")};
        var was=new net.minecraft.client.model.ModelTransform[6];float[] bent=new float[4];
        for(int i=0;i<6;i++)was[i]=parts[i].getTransform();
        for(int i=0;i<4;i++)bent[i]=bends[i].pitch;
        dev.sangwoo.celestialfall.client.MotionRig.apply(model,pose,0,0);
        float[] k={w,right?w:off,right?off:w,w,w};
        for(int i=1;i<6;i++)blend(parts[i],was[i],k[i-1]);
        for(int i=0;i<4;i++)bends[i].pitch=MathHelper.lerp(i<2?k[1+i]:w,bent[i],bends[i].pitch);
        // the head: its own look, nodded and tilted by the pose's, gone with the neck
        var h=was[0];var neck=model.head.getTransform();float[] nod=pose.joint[MotionPose.HEAD];
        model.head.setTransform(net.minecraft.client.model.ModelTransform.of(MathHelper.lerp(w,h.pivotX,neck.pivotX),MathHelper.lerp(w,h.pivotY,neck.pivotY),
            MathHelper.lerp(w,h.pivotZ,neck.pivotZ),h.pitch+rad(nod[0])*w,h.yaw+rad(nod[1])*w,h.roll+rad(nod[2])*w));
    }
    /** Eases a part from how it was ({@code was}) to how it is now, {@code w} of the way: its turn the shortest way round, its place straight. */
    static void blend(ModelPart part,net.minecraft.client.model.ModelTransform was,float w){
        if(w>=1)return;
        var now=part.getTransform();
        var q=new org.joml.Quaternionf().rotationZYX(was.roll,was.yaw,was.pitch).slerp(new org.joml.Quaternionf().rotationZYX(now.roll,now.yaw,now.pitch),Math.max(0,w));
        float pitch=(float)Math.atan2(2*(q.w*q.x+q.y*q.z),1-2*(q.x*q.x+q.y*q.y));
        float yaw=(float)Math.asin(Math.max(-1,Math.min(1,2*(q.w*q.y-q.z*q.x))));
        float roll=(float)Math.atan2(2*(q.w*q.z+q.x*q.y),1-2*(q.y*q.y+q.z*q.z));
        part.setTransform(net.minecraft.client.model.ModelTransform.of(MathHelper.lerp(w,was.pivotX,now.pivotX),MathHelper.lerp(w,was.pivotY,now.pivotY),
            MathHelper.lerp(w,was.pivotZ,now.pivotZ),pitch,yaw,roll));
    }
    /** Lays angles {pitch, yaw, roll, elbow} (degrees, as a right arm's; {@code mirror}: on a left arm) over an arm's own, {@code w} of the way. */
    static void apply(ModelPart arm,float[] deg,float w,boolean mirror){
        float m=mirror?-1:1;
        arm.pitch=MathHelper.lerp(w,arm.pitch,rad(deg[0]));
        arm.yaw=MathHelper.lerp(w,arm.yaw,rad(deg[1]*m));
        arm.roll=MathHelper.lerp(w,arm.roll,rad(deg[2]*m));
        if(arm.hasChild("elbow")){var elbow=arm.getChild("elbow");elbow.pitch=MathHelper.lerp(w,elbow.pitch,rad(deg[3]));}
    }
    static float rad(float d){return d*MathHelper.RADIANS_PER_DEGREE;}
    /**
     * Where a hand is in the world for arm angles {pitch, yaw, roll, elbow} (degrees, as a right arm's) on a body at
     * {@code feet} facing {@code yaw} ({@code rightArm}: its right arm): the model's shoulder, its upper arm to the
     * elbow, its forearm to the fingers (the player model's size: 0.9375). {@code fingers}: to the fingers (else to the
     * elbow).
     */
    static Vec3d joint(Vec3d feet,float yaw,float[] deg,boolean rightArm,boolean fingers){
        float m=rightArm?1:-1;
        var q=new org.joml.Quaternionf().rotationZYX(rad(deg[2]*m),rad(deg[1]*m),rad(deg[0]));
        // the arm's middle a pixel out from its pivot (MotionRig), its elbow's hinge 4 below it, its fingers 6 past that
        var upper=q.transform(new org.joml.Vector3f(-m,4,0));
        var fore=fingers?new org.joml.Quaternionf(q).rotateX(rad(deg[3])).transform(new org.joml.Vector3f(0,6,0)):new org.joml.Vector3f();
        // model pixels (its right -x, down +y, front -z) from the shoulder's pivot at (∓5, 2, 0)
        float mx=(rightArm?-5:5)+upper.x+fore.x,my=2+upper.y+fore.y,mz=upper.z+fore.z;
        double s=.9375/16,ahead=-mz*s,toRight=-mx*s,up=(1.501*16-my)*s;
        Vec3d f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);
        return feet.add(f.multiply(ahead)).add(r.multiply(toRight)).add(0,up,0);
    }
    static Vec3d hand(Vec3d feet,float yaw,float[] deg,boolean rightArm){return joint(feet,yaw,deg,rightArm,true);}
    /** The way a forearm points (its elbow to its fingers: a unit vector) for those angles. */
    static Vec3d forearm(Vec3d feet,float yaw,float[] deg,boolean rightArm){
        Vec3d d=hand(feet,yaw,deg,rightArm).subtract(joint(feet,yaw,deg,rightArm,false));
        return d.lengthSquared()<1e-8?Vec3d.fromPolar(0,yaw):d.normalize();
    }
    /** Where the flicking hand of {@code p} is {@code t} seconds into its splash (the body drawn at {@code feet} facing {@code yaw}; 2.174.1: the whole body's). */
    static Vec3d flickHand(PlayerEntity p,Vec3d feet,float yaw,float t,float stopped){
        boolean r=p.getMainArm()!=Arm.LEFT;return DiamondFling.hand(DiamondFling.splash(t,stopped,r),r,feet,yaw);
    }
    static Vec3d wetHand(PlayerEntity p,Vec3d feet,float yaw,float b){return hand(feet,yaw,WET_FLICK.at(b),p.getMainArm()!=Arm.LEFT);}
    static Vec3d bottleHand(PlayerEntity p,Vec3d feet,float yaw,float b){return hand(feet,yaw,BOTTLE_ARM.at(b),p.getMainArm()==Arm.LEFT);}
    /** The other hand's forearm {@code b} seconds into the bottle (its shards lie on its palm). */
    static Vec3d bottleForearm(PlayerEntity p,Vec3d feet,float yaw,float b){return forearm(feet,yaw,BOTTLE_ARM.at(b),p.getMainArm()==Arm.LEFT);}
    /** Where the throwing hand of {@code p} is {@code c} seconds after a throw's press, and its forearm's way (2.174.1: the whole body's). */
    static Vec3d throwHand(PlayerEntity p,Vec3d feet,float yaw,float c){
        boolean r=p.getMainArm()!=Arm.LEFT;return DiamondFling.hand(DiamondFling.throwing(c,Float.NaN,r),r,feet,yaw);
    }
    static Vec3d throwForearm(PlayerEntity p,Vec3d feet,float yaw,float c){
        boolean r=p.getMainArm()!=Arm.LEFT;return DiamondFling.forearm(DiamondFling.throwing(c,Float.NaN,r),r,feet,yaw);
    }
    /** Where its user's coat opens at the chest (the shards go in and come out there), off their feet facing {@code yaw}: its other hand's tuck. */
    static Vec3d coat(PlayerEntity p,Vec3d feet,float yaw){return hand(feet,yaw,BOTTLE_ARM.at(TUCK_HELD),p.getMainArm()==Arm.LEFT);}
    /** The game's glass bottle (made the first time it is drawn: the game's items are not there before it starts). */
    private static ItemStack bottle;
    static ItemStack bottleStack(){if(bottle==null)bottle=new ItemStack(Items.GLASS_BOTTLE);return bottle;}

    // ───────────────────────────── the stand ─────────────────────────────

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    /** How far its fist is thrown at the bottle {@code b} seconds in (0 in its guard, 1 on it): faster and faster, fastest as it lands. */
    static float smashStrike(float b){float u=MathHelper.clamp((b-STRIKE_FROM)/(BREAK-STRIKE_FROM),0,1);return (float)Math.pow(u,1.6);}
    /** The bottle's act: when it is over (seconds on its clock), and whether it shows. */
    static float bottleEnd(Bottle b){return b.stopped()?Math.min(STAY,b.stopped+CUT):STAY;}
    static boolean bottleShows(Bottle b,float t){return t>=0&&t<bottleEnd(b)+RETURN;}
    /** Adds the bottle's stances {@code t} seconds in into {@code w}: its guard, its fist thrown up at the bottle, its guard again. */
    static void bottleStances(Bottle b,float t,float[] w){
        float at=b.stopped()?Math.min(t,b.stopped):t;
        float strike=smashStrike(at),back=b.stopped()?smooth((t-b.stopped)/CUT):smooth((t-HELD_TO)/(GUARDED-HELD_TO));
        w[GUARD]+=(1-strike)*(1-back)+back;
        w[RUSH_R_HI]+=strike*(1-back);
    }
    static float bottleEngage(Bottle b,float t){return StandPunch.burst(t/DiamondRush.RISE)*(1-smooth((t-bottleEnd(b))/RETURN));}
    /**
     * (2.174.1) The stand steps aside out of the way of its user's own arm through each throw (from the game's camera,
     * behind them, it stood over the arm and hid it): round to their right, this far from where they face (degrees),
     * this far off, this much higher; in over ASIDE_IN from the press, back over ASIDE_OUT as they stand again (sooner once
     * stopped short). (2.175.0: through the splash it swings with them instead: slash.)
     */
    static final float ASIDE_SIDE=100,ASIDE_AHEAD=1.6f,ASIDE_RAISE=.05f,ASIDE_IN=.14f,ASIDE_OUT=.4f;
    private static final GoldRush.Shape ASIDE=new GoldRush.Shape();
    /** How far the stand stands aside for {@code owner}'s throw now (0 to 1), and how long ago that began (seconds; NaN: none). */
    static float[] aside(UUID owner,float delta){
        float e=0,age=Float.NaN;
        var b=BOTTLES.get(owner);
        if(b!=null&&b.smashed()){
            float t=b.age(delta);var th=b.latest(t);
            if(th!=null){
                float c=t-th.at,cut=throwCut(b,th),k=asideOf(c,Float.isNaN(cut)?T_END-.08f:Math.min(T_END-.08f,cut+CUT));
                if(k>e){e=k;age=c;}
            }
        }
        return new float[]{e,age};
    }
    static float asideOf(float t,float end){return t<0?0:smooth(t/ASIDE_IN)*(1-smooth((t-end)/ASIDE_OUT));}

    /**
     * (2.175.0) The stand's slash with its user (user request: "원작은 머리에서 흘러내리는 피를 손에 묻히고 스탠드가 피를
     * 참격처럼 날리는거야"; asked and answered: "사용자와 스탠드가 같이 휘두름": as they swing the bloody hand, the stand
     * behind them swings the same arm with them, bigger, and the blood flies as a slash): at their right side, a little
     * behind (round from where they face, degrees; this far off; this much higher: the first real-game look had it close
     * behind them, over their head and arm from the game's camera), it comes in over CUT_IN
     * while they wipe the blood; winds up by the left shoulder with them (cut_wind, from CUT_WIND_FROM to COIL), slashes
     * with them from CUT_STRIKE, faster and faster, thrown out at CUT_THROWN (just after the blood leaves their hand: its
     * arm carries on through it), holds it to CUT_HELD, is back in its guard by CUT_GUARDED and goes back to its place over
     * CUT_OUT (sooner once stopped short). Its arms grow as its rush's do (ARMS).
     */
    static final float CUT_SIDE=100,CUT_AHEAD=1.4f,CUT_RAISE=.1f,CUT_IN=.2f,CUT_WIND_FROM=.16f,CUT_STRIKE=.37f,CUT_THROWN=.47f,CUT_HELD=.62f,CUT_GUARDED=.8f,CUT_OUT=.4f;
    /** When the slash is over on the stand's part (in its guard again), and whether it shows. */
    static float slashEnd(Splash s){return s.stopped()?Math.min(CUT_GUARDED,s.stopped+CUT):CUT_GUARDED;}
    static boolean slashShows(Splash s,float t){return t>=0&&t<slashEnd(s)+CUT_OUT;}
    /** How far its arm is thrown out {@code t} seconds into the splash (0 wound, 1 out): faster and faster, fastest as it goes out. */
    static float slashStrike(float t){float u=MathHelper.clamp((t-CUT_STRIKE)/(CUT_THROWN-CUT_STRIKE),0,1);return (float)Math.pow(u,1.6);}
    /** Adds the slash's stances {@code t} seconds in into {@code w}: its guard, wound by the left shoulder, thrown out to the right front, its guard again. */
    static void slashStances(Splash s,float t,float[] w){
        float at=s.stopped()?Math.min(t,s.stopped):t;
        float wind=smooth((at-CUT_WIND_FROM)/(COIL-CUT_WIND_FROM)),strike=slashStrike(at);
        float back=s.stopped()?smooth((t-s.stopped)/CUT):smooth((t-CUT_HELD)/(CUT_GUARDED-CUT_HELD));
        w[GUARD]+=(1-wind)*(1-back)+back;
        w[CUT_WIND]+=wind*(1-strike)*(1-back);
        w[CrazyDiamondStance.CUT]+=wind*strike*(1-back);
    }
    /** How far its arms have grown {@code t} seconds in. */
    static float slashArms(Splash s,float t){
        float back=s.stopped()?smooth((t-s.stopped)/CUT):smooth((t-CUT_HELD)/(CUT_GUARDED-CUT_HELD));
        return 1+(ARMS-1)*smooth(t/.25f)*(1-back);
    }
    static float slashEngage(Splash s,float t){return smooth(t/CUT_IN)*(1-smooth((t-slashEnd(s))/CUT_OUT));}
    /** The same for a splash as heard: its stances over the look's (in at once, out as it is back in its guard), its arms grown, where it stands. */
    static boolean pose(Splash s,float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch){
        float t=s.age(delta);
        if(!s.flew()||!slashShows(s,t))return false;
        java.util.Arrays.fill(scratch,0);slashStances(s,t,scratch);
        float in=smooth(t/.12f)*(1-smooth((t-slashEnd(s))/CUT_OUT));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        float size=slashArms(s,t);
        look.armL=look.armL*(1-in)+size*in;look.armR=look.armR*(1-in)+size*in;
        shape.engage=slashEngage(s,t);shape.yaw=s.yaw();shape.raise=CUT_RAISE;shape.side=CUT_SIDE;shape.inward=0;shape.ahead=CUT_AHEAD;
        return true;
    }

    /** Seconds since the stand's T act began for {@code owner} (its bottle: the smash; 2.174.1: its stepping aside for its user's throws; 2.175.0: its slash with its user), NaN if none shows: DiamondPresence lays the acts in the order they began. */
    static float actAge(UUID owner,float delta){
        var b=BOTTLES.get(owner);
        if(b!=null){float t=b.age(delta);if(bottleShows(b,t))return t;}
        var s=SPLASHES.get(owner);
        if(s!=null){float t=s.age(delta);if(s.flew()&&slashShows(s,t))return t;}
        float[] a=aside(owner,delta);
        return a[0]>0?a[1]:Float.NaN;
    }
    /**
     * T's act this frame on a look that already holds the stand's pose: the bottle (its fist thrown up at it from its
     * user's front right), taking over from what it had, its arms grown; {@code shape} says where it stands. Returns
     * whether it shows.
     */
    static boolean pose(UUID owner,float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch){
        var b=BOTTLES.get(owner);
        boolean shown=b!=null&&pose(b,delta,look,shape,scratch);
        // (2.175.0) its slash with its user (taking over from the bottle's place, if one was going)
        var s=SPLASHES.get(owner);
        if(s!=null){
            var slash=new GoldRush.Shape();
            if(pose(s,delta,look,slash,scratch)){if(shown)shape.over(slash);else shape.set(slash);shown=true;}
        }
        // (2.174.1) and out of the way of its user's arm (taking over from the bottle's place as it steps aside)
        float[] a=aside(owner,delta);
        var mc=MinecraftClient.getInstance();
        var p=a[0]<=0||mc.world==null?null:mc.world.getPlayerByUuid(owner);
        if(p==null)return shown;
        ASIDE.clear();ASIDE.engage=a[0];ASIDE.yaw=MathHelper.lerpAngleDegrees(delta,p.prevBodyYaw,p.bodyYaw);
        ASIDE.side=ASIDE_SIDE;ASIDE.ahead=ASIDE_AHEAD;ASIDE.raise=ASIDE_RAISE;
        if(shown)shape.over(ASIDE);else shape.set(ASIDE);
        return true;
    }
    /** The same for a bottle as heard. */
    static boolean pose(Bottle b,float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch){
        float t=b.age(delta);
        if(!bottleShows(b,t))return false;
        java.util.Arrays.fill(scratch,0);bottleStances(b,t,scratch);
        float in=smooth(t/.1f)*(1-smooth((t-bottleEnd(b))/RETURN));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        float back=b.stopped()?smooth((t-b.stopped)/CUT):smooth((t-HELD_TO)/(GUARDED-HELD_TO));
        float size=1+(ARMS-1)*smooth(t/DiamondRush.RISE)*(1-back);
        look.armL=look.armL*(1-in)+size*in;look.armR=look.armR*(1-in)+size*in;
        shape.engage=bottleEngage(b,t);shape.yaw=b.yaw-BOTTLE_TURN;shape.raise=BOTTLE_RAISE;shape.side=BOTTLE_SIDE;shape.inward=0;shape.ahead=BOTTLE_AHEAD;
        return true;
    }
    /** (2.175.0) Where its right fist's knuckles are in its slash {@code t} seconds into the splash (blocks from its feet, at its size 1), or null if it is not in it. */
    static float[] slashFist(Splash s,float t){
        if(!s.flew()||!slashShows(s,t))return null;
        float[] w=new float[NAMES.size()];slashStances(s,t,w);
        float size=slashArms(s,t);float[] out=new float[3];
        for(int k:new int[]{GUARD,CUT_WIND,CrazyDiamondStance.CUT}){
            if(w[k]<=0)continue;float[] f=DiamondRush.grown(s.skin,k,1,size);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[k];
        }
        return out;
    }
    /** Where its right fist's knuckles are for its T act now (blocks from its feet, at its size 1), or null if it is not in one. */
    static float[] fist(UUID owner,float delta){
        var b=BOTTLES.get(owner);if(b==null)return null;
        float t=b.age(delta);
        if(!bottleShows(b,t))return null;
        float[] out=new float[3];
        float[] w=new float[NAMES.size()];bottleStances(b,t,w);
        float back=b.stopped()?smooth((t-b.stopped)/CUT):smooth((t-HELD_TO)/(GUARDED-HELD_TO));
        float size=1+(ARMS-1)*smooth(t/DiamondRush.RISE)*(1-back);
        for(int s:new int[]{GUARD,RUSH_R_HI}){
            if(w[s]<=0)continue;float[] f=DiamondRush.grown(b.skin,s,1,size);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[s];
        }
        return out;
    }

    // ───────────────────────────── the local player ─────────────────────────────

    /** Whether the server takes Crazy Diamond's T (one of 2.173.0's says so, CrazyDiamondBlood.ENGINE) through the engine's input. */
    static boolean engine(){
        return dev.sangwoo.celestialfall.client.engine.EngineClient.canEngine()&&ClientPlayNetworking.canSend(CrazyDiamondBlood.ENGINE);
    }
    /** The local player's splash or bottle ready tick as this client knows it (the server's word, or what was drawn here). */
    static long readyOf(UUID id,int which){var r=READY.get(id);return r==null?0:r[which];}
    /**
     * Whether T has the local player doing something now as far as this client knows (the server's CrazyDiamondBlood.busy):
     * the splash's flick until it lands, the bottle until its first shard leaves, a throw until its shard leaves.
     */
    public static boolean localBusy(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var s=SPLASHES.get(mc.player.getUuid());
        if(s!=null&&!s.stopped()&&!s.landed()&&s.age(0)<RELEASE+(Float.isNaN(s.flight)?FLIGHT_MOST:s.flight)+.4f)return true;
        var b=BOTTLES.get(mc.player.getUuid());
        if(b==null||b.over())return false;
        float t=b.age(0);
        if(t<FIRST)return true;
        var th=b.latest(t);
        return th!=null&&Float.isNaN(th.stopped)&&t-th.at<LEAD&&b.flights[th.k]==null;
    }
    /** Whether the local player's bottle is open as far as this client knows (its shards left: T throws). */
    static Bottle openBottle(MinecraftClient mc){
        var b=mc.player==null?null:BOTTLES.get(mc.player.getUuid());
        return b==null||b.over()||!b.smashed()||b.pressed()>=CrazyDiamondRules.SHARDS?null:b;
    }
    /** The live mark of the local player's blood nearest to where they look (within SHARD_RANGE), or null: what their bottle would be for. */
    static Mark aimed(MinecraftClient mc){
        var p=mc.player;if(p==null||mc.world==null)return null;
        var look=p.getRotationVec(1);var eye=p.getEyePos();Mark best=null;double bestDot=-2;
        for(var m:MARKS){
            if(!m.user.equals(p.getUuid())||!Float.isNaN(m.goneAt)||m.age(0)>=CrazyDiamondRules.BLOOD_TICKS/20f)continue;
            if(!(mc.world.getEntityById(m.target) instanceof LivingEntity e)||!e.isAlive()||e.distanceTo(p)>CrazyDiamondRules.SHARD_RANGE)continue;
            var d=e.getPos().add(0,e.getHeight()*.6,0).subtract(eye);double len=d.length();
            double dot=len<1e-6?1:d.dotProduct(look)/len;
            if(dot>bestDot){bestDot=dot;best=m;}
        }
        return best;
    }
    /**
     * T pressed here: what it will be as far as this client knows begins at once if it may (the stand out, its user free:
     * not guarding, dashing, held, punching or rushing, nothing of T or R in flight; ready again, the cooldown's edge left
     * to the server). What it did.
     */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();
        boolean free=StandManager.crazyDiamond(pl)&&DiamondPresence.out(pl)&&dev.sangwoo.celestialfall.client.engine.EngineClient.free()
            &&(!dev.sangwoo.celestialfall.client.engine.EngineClient.attacking()||DiamondCombo.mine(mc))&&!StandRush.localRushing()
            &&!DiamondPunch.localPunching()&&!DiamondPunch.localRestoring()&&!localBusy();
        // the bottle open: a throw (SHARD_EVERY after the last press)
        var open=openBottle(mc);
        if(open!=null){
            long nextTick=now+Math.round((open.nextThrow()-open.age(0))*20);
            int did=PREDICTION.press(now,free,nextTick);
            if(GoldCasts.started(did)){
                DiamondCombo.yieldTo(now);
                int k=open.pressed();
                var t=new Throw(k,open.age(0));t.here=true;t.pressedTick=now;open.throwsOf[k]=t;thrownBy(id,open,t);
            }
            return did;
        }
        // the restoration mode with its blood on someone: the bottle
        if(DiamondMode.on(pl)){
            var m=aimed(mc);long ready=readyOf(id,1);
            if(m!=null){
                int did=PREDICTION.press(now,free,GoldCasts.ready(ready));
                if(GoldCasts.started(did)){
                DiamondCombo.yieldTo(now);
                    var old=BOTTLES.get(id);if(old!=null)old.sound.cut();
                    var b=new Bottle(now,0,StandRush.ticks,MathHelper.wrapDegrees(pl.getYaw()),(int)(now*37+id.getMostSignificantBits()),m.target);
                    b.here=true;b.pressedAt=now;b.prior=ready;b.skin=DiamondSkin.of(id);BOTTLES.put(id,b);thrownBy(id,b,b.throwsOf[0]);
                }
                return did;
            }
        }
        // else the splash
        var old=SPLASHES.get(id);long ready=readyOf(id,0);
        int did=PREDICTION.press(now,free,GoldCasts.ready(ready));
        if(GoldCasts.started(did)){
                DiamondCombo.yieldTo(now);
            if(old!=null)old.sound.cut();
            var s=new Splash(now,0,StandRush.ticks,MathHelper.wrapDegrees(pl.getYaw()),(int)(now*31+id.getLeastSignificantBits()));
            s.here=true;s.pressedAt=now;s.prior=ready;s.skin=DiamondSkin.of(id);SPLASHES.put(id,s);begun(id,s);
        }
        return did;
    }
    /** What a press drew here that the server never began (CastPrediction: {@code start} its press's tick here): it stops short. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        stopHere(mc.player.getUuid(),start);
    }

    /** T for Crazy Diamond's user on the map: their blood, if the stand is out (their chat on Enter). Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(window!=mc.getWindow().getHandle())return false;
        if(key==GLFW.GLFW_KEY_ENTER&&action==GLFW.GLFW_PRESS&&mc.currentScreen==null&&MapClient.enabled()&&StandManager.crazyDiamond(mc.player)){
            mc.setScreen(new net.minecraft.client.gui.screen.ChatScreen(""));return true;
        }
        if(key!=GLFW.GLFW_KEY_T)return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldT)return false;heldT=false;return true;}
        if(heldT)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.crazyDiamond(mc.player))return false;
        heldT=true;
        if(DiamondPresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            BotandCamera.prepareInteraction();
            // the way it goes is the way the player faces now: the turn goes to the server before the press
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            dev.sangwoo.celestialfall.client.engine.EngineClient.skill(PREDICTION,dev.sangwoo.celestialfall.engine.SkillKeys.T,0,null,predict(mc));
        }
        return true;
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    /** How covered with blood the local player's screen is now (0 to 1; DiamondBloodHud) and how far its blood has run (0 to 1). */
    public static float blind(float delta){
        float t=(StandRush.ticks-blinded+Math.max(0,Math.min(1,delta)))/20f,len=CrazyDiamondRules.BLIND_TICKS/20f;
        if(t<0||t>=len)return 0;
        return Ease.smooth(t,0,.05f)*(1-Ease.smooth(t,len-.25f,len));
    }
    public static float blindRun(float delta){return Ease.smooth((StandRush.ticks-blinded+Math.max(0,Math.min(1,delta)))/20f,.15f,.85f);}
    /** The marks of blood on {@code e} now (empty if none). */
    public static List<Mark> marksOn(Entity e){
        if(MARKS.isEmpty()||e==null)return List.of();
        List<Mark> out=null;
        for(var m:MARKS)if(m.target==e.getId()){if(out==null)out=new ArrayList<>(2);out.add(m);}
        return out==null?List.of():out;
    }
    /** Every mark heard. */
    static List<Mark> marks(){return MARKS;}
    static Map<UUID,Splash> splashes(){return SPLASHES;}
    static Map<UUID,Bottle> bottles(){return BOTTLES;}
    /** This player's splash, bottle (null if none heard). */
    public static Splash splashOf(UUID id){return SPLASHES.get(id);}
    public static Bottle bottleOf(UUID id){return BOTTLES.get(id);}
    /** (2.229.0) The skin this player's Crazy Diamond is drawn in, for its splash and its bottle (DiamondPresence, every frame it is drawn). */
    static void skin(UUID id,DiamondSkin skin){var s=SPLASHES.get(id);if(s!=null)s.skin=skin;var b=BOTTLES.get(id);if(b!=null)b.skin=skin;}
    /** The world ticks this player's splash and bottle are ready again (0 if never used). */
    public static long splashReady(UUID id){return readyOf(id,0);}
    public static long bottleReady(UUID id){return readyOf(id,1);}
    /** While this player's bottle is open: the tick its next throw may be pressed, and how many shards are left (0 0 if none). */
    public static long nextThrowTick(UUID id){
        var mc=MinecraftClient.getInstance();var b=BOTTLES.get(id);
        if(b==null||b.over()||!b.smashed()||mc.world==null||b.pressed()>=CrazyDiamondRules.SHARDS)return 0;
        return mc.world.getTime()+Math.round((b.nextThrow()-b.age(0))*20);
    }
    public static int shardsLeft(UUID id){var b=BOTTLES.get(id);return b==null||b.over()||!b.smashed()?0:CrazyDiamondRules.SHARDS-b.pressed();}
    /** This player's stand is not Crazy Diamond: its cooldowns are gone, as the server forgets them. */
    public static void forget(UUID id){var r=READY.get(id);if(r!=null){r[0]=0;r[1]=0;}}
    /** For the films' and checks' logs: each shard that left ("k:how far along its curve[/what it did]"). */
    public static String flightsDescribe(UUID id,float delta){
        var b=BOTTLES.get(id);if(b==null)return "";
        StringBuilder sb=new StringBuilder();
        for(var f:b.flights)if(f!=null)sb.append(String.format(java.util.Locale.ROOT," %d:%.2f%s",f.k,f.u(f.age(delta)),f.ended()?"/"+f.did:""));
        return sb.toString();
    }
    /**
     * For the films' logs: which of this player's T arms is out now (a throw: its shard's number and seconds since its
     * press; the bottle: seconds into it), where its hand is (blocks off their feet: ahead, right, up), and, through a
     * throw, how far off where the server lets the shard go (CrazyDiamondRules.thrownFrom) the drawn hand lets it go.
     */
    public static String handDescribe(PlayerEntity p,float delta){
        var b=BOTTLES.get(p.getUuid());if(b==null)return "-";
        float t=b.age(delta),yaw=DiamondBloodFx.bodyYaw(p,delta);Vec3d feet=p.getLerpedPos(delta);
        Vec3d f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);
        var th=b.smashed()?b.latest(t):null;
        String which;Vec3d h;
        if(th!=null&&throwShows(t-th.at,throwCut(b,th))){which=String.format(java.util.Locale.ROOT,"throw %d@%.2f",th.k,t-th.at);h=throwHand(p,feet,yaw,t-th.at);}
        else if(bottleWeight(t,bottleCut(b))>0){which=String.format(java.util.Locale.ROOT,"bottle@%.2f",t);h=bottleHand(p,feet,yaw,t);th=null;}
        else return "-";
        Vec3d d=h.subtract(feet);
        String out=String.format(java.util.Locale.ROOT,"%s (%.2f,%.2f,%.2f)",which,d.dotProduct(f),d.dotProduct(r),d.y);
        if(th!=null){
            double[] from=CrazyDiamondRules.thrownFrom(feet.x,feet.y,feet.z,p.getYaw(),p.getMainArm()!=Arm.LEFT);
            out+=String.format(java.util.Locale.ROOT," release off %.2f",throwHand(p,feet,yaw,LEAD).distanceTo(new Vec3d(from[0],from[1],from[2])));
        }
        return out;
    }
    /** For the checks: this player's T as drawn here (splash and bottle) and its prediction's counters. */
    public static String describe(UUID id,float delta){
        var s=SPLASHES.get(id);var b=BOTTLES.get(id);
        String sp=s==null?"none":String.format(java.util.Locale.ROOT,"%s@%.2f,%d,%d,%d,%d",s.here?(s.serverStart!=Long.MIN_VALUE?"bound":"here"):"word",s.age(delta),s.landed()?1:0,s.target,s.did,s.stopped()?1:0);
        String bo="none";
        if(b!=null){
            int flown=0,hit=0;for(var f:b.flights)if(f!=null){flown++;if(f.ended()&&f.did==CrazyDiamondBlood.HIT)hit++;}
            bo=String.format(java.util.Locale.ROOT,"%s@%.2f,pressed=%d,flown=%d,hit=%d,stopped=%d,ended=%s",b.here?(b.serverStart!=Long.MIN_VALUE?"bound":"here"):"word",b.age(delta),b.pressed(),flown,hit,b.stopped()?1:0,Float.isNaN(b.ended)?"-":String.format(java.util.Locale.ROOT,"%.2f/%d",b.ended,b.why));
        }
        return "splash="+sp+" bottle="+bo+" marks="+MARKS.size()+"["+GoldCasts.counters(PREDICTION)+"]";
    }
}
