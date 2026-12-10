package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.meteor.MiningPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondBlood;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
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
 * Crazy Diamond's T, its blood, as it is drawn (2.173.0; CrazyDiamondRules has the user's words and the numbers). The
 * server decides what a press is (CrazyDiamondBlood: a throw while the bottle is open, else the bottle in the
 * restoration mode with its user's blood on someone, else the splash) and tells all of it; here is what everyone sees,
 * each on its own clock:
 * <ul>
 * <li>{@link Splash}: its user flicks their blood from their right hand at the one in front of them (the arm wound in
 * across the chest, snapped out and stopped dead as the blood leaves it: {@link #flick}); the stand does nothing. The
 * blood flies (DiamondBloodFx) to whom this client sees in its reach (the server's lane), landing as the server's does;
 * whom it struck keeps it on them (a {@link Mark}, drawn on their body by DiamondBloodFeature), and the one struck here
 * has their screen covered with it a second (DiamondBloodHud).</li>
 * <li>{@link Bottle}: in the restoration mode with its user's blood on someone, its user takes a glass bottle out of
 * their coat with their other hand and tosses it up in front of them; the stand, come round to their front right,
 * smashes it with its fist as the server's BOTTLE_BREAK comes; six shards burst out into a ring round its user, and its
 * user flicks blood over them (the same flick, swept down across the ring): each shard is wet red as its drop lands.</li>
 * <li>{@link Throw}: every throw (the first one BOTTLE_FIRST into the bottle, and each T at least SHARD_EVERY after the
 * last) has the stand jab toward whom the blood is on with the restoring light's yellow in its fist; the shard to go
 * glows yellow, rises and turns its point to them, and leaves THROW_LEAD on, flying the server's curve ({@link Flight})
 * to them; where it ends (in them, on a guard, on a block) the glass breaks.</li>
 * </ul>
 * T is the key (Crazy Diamond's user's on the map; their chat is on Enter), the press going in the engine's input, and
 * what it will be (as far as this client knows) begun here at once ({@link #PREDICTION}).
 */
public final class DiamondBlood {
    // ───────────────────────────── the splash's clock (seconds) ─────────────────────────────

    /** The splash lands (the server's SPLASH_CONTACT) and is over (SPLASH_LENGTH). */
    static final float CONTACT=CrazyDiamondRules.SPLASH_CONTACT/20f,LENGTH=CrazyDiamondRules.SPLASH_LENGTH/20f;
    /**
     * The flick: wound in across the chest by WOUND, snapped out until the blood leaves the hand at RELEASE (stopped dead
     * there: the blood flies on), followed through to FOLLOW, let go from LET and back by BACK.
     */
    static final float WOUND=.10f,RELEASE=.17f,FOLLOW=.32f,LET=.36f,BACK=.7f;
    /** Stopped short, the arm is back in this long (seconds). */
    static final float CUT=.15f;

    // ───────────────────────────── the bottle's clock (seconds) ─────────────────────────────

    /**
     * Its user's other hand in their coat by IN_COAT, out with the bottle by OUT (it shows in the hand from SHOWS), it
     * tossed up at TOSS; the stand smashes it at BREAK (the server's BOTTLE_BREAK); the shards are in their ring by RINGED.
     */
    static final float IN_COAT=.12f,SHOWS=.11f,OUT=.2f,COCK=.235f,TOSS=.3f,TOSSED=.42f,BREAK=CrazyDiamondRules.BOTTLE_BREAK/20f,RINGED=.66f;
    /** The first shard leaves (the server's BOTTLE_FIRST), each throw THROW_LEAD after its press, and SHARD_EVERY between presses. */
    static final float FIRST=CrazyDiamondRules.BOTTLE_FIRST/20f,LEAD=CrazyDiamondRules.THROW_LEAD/20f,EVERY=CrazyDiamondRules.SHARD_EVERY/20f;
    /** The flick that wets the shards begins this far into the bottle (its snap at WET+RELEASE), and each shard is wet as its drop lands. */
    static final float WET=.5f;
    static float wetAt(int k){return WET+RELEASE+.04f+.012f*k;}
    /** Where the bottle is smashed, from its user's feet as it is tossed (blocks: ahead, to the right, up). */
    static final double SMASH_AHEAD=1.35,SMASH_RIGHT=.05,SMASH_UP=1.85;

    // ───────────────────────────── the stand ─────────────────────────────

    /** The bottle: the stand comes round to its user's front right (this far round from where they face, this far off, this much higher), turned in toward where the bottle goes up. */
    static final float BOTTLE_TURN=35,BOTTLE_SIDE=75,BOTTLE_AHEAD=.6f,BOTTLE_RAISE=.1f;
    /** Its fist on the bottle: thrown from STRIKE_FROM, landing at BREAK, held to HELD_TO, back in its guard by GUARDED; it stays in front until STAY and is back at its user's shoulder RETURN after. */
    static final float STRIKE_FROM=.36f,HELD_TO=.58f,GUARDED=.74f,STAY=.85f,RETURN=.4f;
    /** Its arms through it. */
    static final float ARMS=1.12f;
    /** A throw: it comes round (ENGAGE), jabs from JAB_FROM to the leave (LEAD), holds to JAB_HELD, is back in its guard by JAB_BACK, stays to JAB_STAY. Where it stands for it: round to its user's right of whom the blood is on, off, and how high. */
    static final float ENGAGE=.12f,JAB_FROM=.05f,JAB_HELD=.3f,JAB_BACK=.42f,JAB_STAY=.5f;
    /** A throw's stances take over from what the stand had over this long (seconds: from its rest at its user's shoulder, its guard comes up no faster than 45 degrees a frame). */
    static final float JAB_IN=.1f;
    static final float JAB_SIDE=30,JAB_AHEAD=.9f,JAB_RAISE=DiamondRush.RAISE;

    // ───────────────────────────── the sounds ─────────────────────────────

    /** The splash's sheet: the flick's swish as it snaps, the drops that miss pattering on the floor. */
    static final GoldSounds.Cue[] SPLASH_SOUND={new GoldSounds.Cue(.1f,"crazy_diamond_blood_flick",1),new GoldSounds.Cue(.4f,"crazy_diamond_blood_patter",.7f)};
    /** The bottle's: the hand in the coat (the stand arrow's cloth: its rustles as the hand goes in and as the bottle
     *  comes out), out of the coat, the smash, the flick over the shards, their drops landing. */
    static final GoldSounds.Cue[] BOTTLE_SOUND={new GoldSounds.Cue(.03f,"stand_arrow_cloth_2",.7f),new GoldSounds.Cue(.08f,"crazy_diamond_bottle_out",1),new GoldSounds.Cue(BREAK-.02f,"crazy_diamond_bottle_smash",1),
        new GoldSounds.Cue(WET+.1f,"crazy_diamond_blood_flick",.6f,1.08f),new GoldSounds.Cue(WET+RELEASE+.05f,"crazy_diamond_blood_patter",.45f,1.15f)};

    // ───────────────────────────── what is heard ─────────────────────────────

    /** A splash as heard. */
    public static final class Splash {
        public final long start;final long serverAge,received;final float yaw;final int seed;
        /** Its clock (seconds) when it was stopped short (NaN: it was not) and when it landed as heard here (NaN: not yet). */
        float stopped=Float.NaN,landedAt=Float.NaN;
        /** Whom it landed on (entity id, -1: no one) and what it did (CrazyDiamondBlood: NOBODY, GUARDED, STRUCK). */
        int target=-1,did=CrazyDiamondBlood.NOBODY;
        final GoldSounds.Run sound=new GoldSounds.Run(SPLASH_SOUND);
        /** Drawn here as its user's key went down (the local player's): its press's tick, the server's start once told, the ready it had before. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** Where the blood leaves the hand and where it flies to, fixed the first frame it is drawn after RELEASE (DiamondBloodFx). */
        Vec3d from,aim;double floor;int aimed=-1;
        /** Whom it is for as drawn then (their feet, half width, height: null if no one), and each drop's end (DiamondBloodFx.plan): when it meets them, when it lies on the floor (seconds after the release, NaN: it does not). */
        Vec3d body;double bodyHalf,bodyTall;float[] meets,lands;
        /** Whether its splat on whom it landed was heard (its sound played). */
        boolean splatted;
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
        float nextThrow(){float last=FIRST-LEAD;for(var t:throwsOf)if(t!=null&&Float.isNaN(t.stopped))last=Math.max(last,t.at);return last+EVERY;}
        public int target(){return target;}
        public int seed(){return seed;}
        public float yaw(){return yaw;}
    }
    /**
     * A throw: shard {@code k}, pressed {@code at} seconds into its bottle; the way to whom the blood is on as it was
     * pressed (degrees: the stand jabs that way), stopped short if the server never threw it.
     */
    public static final class Throw {
        final int k;float at;float yaw=Float.NaN;float stopped=Float.NaN;
        boolean here;long pressedTick=Long.MIN_VALUE;boolean bound;
        Throw(int k,float at){this.k=k;this.at=at;}
    }
    /** A shard's flight as the server threw it: from where it hung, bowed through {@code bend}, to whom the blood is on, over {@code ticks}. */
    public static final class Flight {
        final int k,target,ticks;final long left,serverAge,received;final double[] from,bend;
        /** Where this client drew it as it left (its ring here), the way from the server's from to it: faded out over the first of its flight. */
        Vec3d drawnFrom;
        /** Its clock (seconds) when it ended as heard here (NaN: not yet), what it did (CrazyDiamondBlood: HIT, BLOCKED, WALL, LOST) and where it ended. */
        float endedAt=Float.NaN;int did=-1;Vec3d endAt;
        /** Its throw's sound was played, and its end's. */
        boolean whooshed,endHeard;
        Flight(int k,int target,long left,long serverAge,long received,int ticks,double[] from,double[] bend){
            this.k=k;this.target=target;this.left=left;this.serverAge=serverAge;this.received=received;this.ticks=ticks;this.from=from;this.bend=bend;
        }
        /** Seconds since it left. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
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
    private static void stopSounds(MinecraftClient mc){for(var s:SPLASHES.values())s.sound.stop(mc);for(var b:BOTTLES.values())b.sound.stop(mc);}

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
        }
        for(var e:BOTTLES.entrySet()){
            var b=e.getValue();float t=b.age(0);
            var user=mc.world.getPlayerByUuid(e.getKey());
            var target=mc.world.getEntityById(b.target);
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(e.getKey())||mc.player.getId()==b.target);
            if(t<FIRST+1)b.sound.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos()));
            // each shard's flight: its throw's whoosh as it leaves, its end's sound as it ends
            for(var f:b.flights){
                if(f==null)continue;
                float vol=GoldSounds.volume(mc,ours,user==null?null:user.getPos(),target==null?null:target.getPos());
                if(!f.whooshed){f.whooshed=true;if(f.age(0)<.3f)GoldSounds.play(mc,"crazy_diamond_shard_throw",vol,.94f+.03f*f.k);}
                if(f.ended()&&!f.endHeard){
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
                SPLASHES.put(id,new Splash(start,serverNow-start,StandRush.ticks,yaw,(int)(start*31+id.getLeastSignificantBits())));
            }
            case CrazyDiamondBlood.SPLASHED->{
                var s=SPLASHES.get(id);if(s==null||!s.is(start))return;
                s.landedAt=GoldCasts.when(s.here,serverNow,start,s.age(0));s.target=target;s.did=did;
                // its splat on whom it landed (a guard's too), and the screen of the one it struck covered with it
                if(did!=CrazyDiamondBlood.NOBODY&&!s.splatted){
                    s.splatted=true;
                    var e=mc.world.getEntityById(target);var user=mc.world.getPlayerByUuid(id);
                    boolean ours=mc.player!=null&&(mc.player.getUuid().equals(id)||mc.player.getId()==target);
                    GoldSounds.play(mc,"crazy_diamond_blood_splat",GoldSounds.volume(mc,ours,e==null?null:e.getPos(),user==null?null:user.getPos())*(did==CrazyDiamondBlood.GUARDED?.7f:1),1);
                }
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
                BOTTLES.put(id,new Bottle(start,serverNow-start,StandRush.ticks,yaw,(int)(start*37+id.getMostSignificantBits()),target));
            }
            case CrazyDiamondBlood.BOTTLE_STOPPED->{
                var b=BOTTLES.get(id);if(b==null||!b.is(start))return;
                if(Float.isNaN(b.stopped))b.stopped=Math.max(0,b.age(0));
                b.sound.cut();
            }
            default->{}
        }
    }
    /** The local player's press at {@code here} drawn here as something else than what the server began: it stops short. */
    private static void stopHere(UUID id,long here){
        var s=SPLASHES.get(id);
        if(s!=null&&s.here&&s.pressedAt==here&&s.serverStart==Long.MIN_VALUE&&Float.isNaN(s.stopped)){s.stopped=Math.max(0,s.age(0));s.sound.cut();s.splatted=true;}
        var b=BOTTLES.get(id);
        if(b!=null&&b.here&&b.pressedAt==here&&b.serverStart==Long.MIN_VALUE&&Float.isNaN(b.stopped)){b.stopped=Math.max(0,b.age(0));b.sound.cut();}
        if(b!=null)for(var t:b.throwsOf)if(t!=null&&t.here&&t.pressedTick==here&&!t.bound&&Float.isNaN(t.stopped))t.stopped=Math.max(0,b.age(0)-t.at);
    }
    /** A throw pressed (the stand's jab): the {@code k}th shard of the bottle begun at {@code bottleStart}, pressed at {@code pressed}. */
    private static void thrown(MinecraftClient mc,UUID id,long bottleStart,long pressed,int k,int target){
        var b=BOTTLES.get(id);if(b==null||!b.is(bottleStart)||k<0||k>=CrazyDiamondRules.SHARDS)return;
        boolean own=mc.player!=null&&mc.player.getUuid().equals(id)&&engine();
        if(own){
            long here=PREDICTION.began(pressed,mc.world.getTime());
            if(here==dev.sangwoo.celestialfall.engine.CastPrediction.NONE)PREDICTION.took(pressed,mc.world.getTime());
            else{
                // drawn here: that throw is the server's now (whatever shard this client thought it was)
                for(var t:b.throwsOf)if(t!=null&&t.here&&t.pressedTick==here){
                    if(t.k!=k){b.throwsOf[t.k]=null;var moved=new Throw(k,t.at);moved.here=true;moved.pressedTick=here;moved.yaw=t.yaw;moved.bound=true;b.throwsOf[k]=moved;}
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
        b.throwsOf[k]=t;b.target=target;
    }
    /** A shard left, struck, or was stopped. */
    private static void shard(MinecraftClient mc,UUID id,int type,int k,int target,long left,long now,int ticks,double[] from,double[] bend,int did,Vec3d at){
        var b=BOTTLES.get(id);if(b==null||k<0||k>=CrazyDiamondRules.SHARDS)return;
        var f=b.flights[k];
        if(type==CrazyDiamondBlood.THROWN||f==null){
            if(f==null||f.left!=left){
                f=new Flight(k,target,left,now-left,StandRush.ticks,ticks,from,bend);
                // where this client drew it as it left: its ring as drawn now
                var user=mc.world.getPlayerByUuid(id);
                if(user!=null)f.drawnFrom=DiamondBloodFx.ringAt(b,k,user.getLerpedPos(1),b.age(1));
                b.flights[k]=f;
                if(b.throwsOf[k]==null){var t=new Throw(k,b.age(0)-LEAD);t.bound=true;b.throwsOf[k]=t;}
            }
        }
        if(type==CrazyDiamondBlood.SHARD_HIT&&!f.ended()){
            f.endedAt=Math.max(0,f.age(0));f.did=did;
            f.endAt=at!=null?at:DiamondBloodFx.flightAt(mc,f,f.age(0));
        }
    }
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
        MARKS.add(new Mark(user,target,landed,now-landed,StandRush.ticks,side));
    }

    // ───────────────────────────── the arms ─────────────────────────────

    /**
     * Degrees {pitch, yaw, roll, elbow} for the arm that flicks (the main one), as a right arm. The snap is struck (from
     * rest, fastest as the blood leaves): its 90 degrees of elbow over 0.07 s keep every 1/60 s under 45 degrees.
     */
    static final MiningPose.Track FLICK=new MiningPose.Track(new float[]{WOUND,RELEASE,FOLLOW},new float[][]{
        {-62,-40,0,-100},{-84,22,0,-10},{-70,32,5,-18}},1);
    /** The flick that wets the shards: from up at its right, swept down across the ring round them. */
    static final MiningPose.Track WET_FLICK=new MiningPose.Track(new float[]{WET+WOUND,WET+RELEASE,WET+FOLLOW},new float[][]{
        {-96,36,6,-72},{-50,-24,0,-10},{-40,-32,-2,-18}},1);
    /**
     * The other arm takes the bottle out of the coat, dips (COCK) and tosses it up (as a right arm, as the others:
     * mirrored on the left arm, which it mostly is); the toss is struck from the dip, 0.065 s for its 78 degrees.
     */
    static final MiningPose.Track BOTTLE_ARM=new MiningPose.Track(new float[]{IN_COAT,OUT,COCK,TOSS,TOSSED},new float[][]{
        {-48,-44,0,-118},{-72,-12,0,-78},{-50,2,4,-90},{-128,6,0,-22},{-112,4,0,-26}},3);
    /** How much the flick holds the arm {@code t} seconds in (0 to 1): in as it winds, out once let go (sooner once stopped short). */
    static float flickWeight(float t,float stopped){
        float w=Ease.smooth(t,0,WOUND)*(1-Ease.smooth(t,LET,BACK));
        if(!Float.isNaN(stopped))w*=1-Ease.smooth(t,stopped,stopped+CUT);
        return w;
    }
    /** The flick's angles {@code t} seconds in (stopped short, held as they were). */
    static float[] flick(float t,float stopped){return FLICK.at(Float.isNaN(stopped)?t:Math.min(t,stopped));}
    /** How much the flick over the shards holds the arm {@code b} seconds into the bottle. */
    static float wetWeight(float b){return Ease.smooth(b,WET,WET+WOUND)*(1-Ease.smooth(b,WET+LET+.1f,WET+BACK+.2f));}
    /** How much the other arm is the bottle's {@code b} seconds in. */
    static float bottleWeight(float b,float stopped){
        float w=Ease.smooth(b,0,.1f)*(1-Ease.smooth(b,.46f,.8f));
        if(!Float.isNaN(stopped))w*=1-Ease.smooth(b,stopped,stopped+CUT);
        return w;
    }
    /**
     * The user's arms through T (MotionPlayerModel calls it after the rig and every other pose, before the outer layers
     * are copied): the main arm's flick (the splash, and the flick over the bottle's shards), the other arm taking the
     * bottle out and tossing it up.
     */
    public static void arms(net.minecraft.client.render.entity.model.PlayerEntityModel<?> model,PlayerEntity player,float delta){
        if(SPLASHES.isEmpty()&&BOTTLES.isEmpty())return;
        boolean right=player.getMainArm()!=Arm.LEFT;
        var s=SPLASHES.get(player.getUuid());
        if(s!=null){
            float t=s.age(delta),w=flickWeight(t,s.stopped);
            if(w>0)apply(right?model.rightArm:model.leftArm,flick(t,s.stopped),w,!right);
        }
        var b=BOTTLES.get(player.getUuid());
        if(b!=null){
            float t=b.age(delta);
            float w=bottleWeight(t,b.stopped);
            if(w>0)apply(right?model.leftArm:model.rightArm,BOTTLE_ARM.at(b.stopped()?Math.min(t,b.stopped):t),w,right);
            if(b.smashed()){float v=wetWeight(t);if(v>0)apply(right?model.rightArm:model.leftArm,WET_FLICK.at(t),v,!right);}
        }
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
     * elbow, its forearm to the fingers (the player model's size: 0.9375).
     */
    static Vec3d hand(Vec3d feet,float yaw,float[] deg,boolean rightArm){
        float m=rightArm?1:-1;
        var q=new org.joml.Quaternionf().rotationZYX(rad(deg[2]*m),rad(deg[1]*m),rad(deg[0]));
        // the arm's middle a pixel out from its pivot (MotionRig), its elbow's hinge 4 below it, its fingers 6 past that
        var upper=q.transform(new org.joml.Vector3f(-m,4,0));
        var fore=new org.joml.Quaternionf(q).rotateX(rad(deg[3])).transform(new org.joml.Vector3f(0,6,0));
        // model pixels (its right -x, down +y, front -z) from the shoulder's pivot at (∓5, 2, 0)
        float mx=(rightArm?-5:5)+upper.x+fore.x,my=2+upper.y+fore.y,mz=upper.z+fore.z;
        double s=.9375/16,ahead=-mz*s,toRight=-mx*s,up=(1.501*16-my)*s;
        Vec3d f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);
        return feet.add(f.multiply(ahead)).add(r.multiply(toRight)).add(0,up,0);
    }
    /** Where the flicking hand of {@code p} is {@code t} seconds into its splash (the body drawn at {@code feet} facing {@code yaw}). */
    static Vec3d flickHand(PlayerEntity p,Vec3d feet,float yaw,float t,float stopped){return hand(feet,yaw,flick(t,stopped),p.getMainArm()!=Arm.LEFT);}
    static Vec3d wetHand(PlayerEntity p,Vec3d feet,float yaw,float b){return hand(feet,yaw,WET_FLICK.at(b),p.getMainArm()!=Arm.LEFT);}
    static Vec3d bottleHand(PlayerEntity p,Vec3d feet,float yaw,float b){return hand(feet,yaw,BOTTLE_ARM.at(b),p.getMainArm()==Arm.LEFT);}
    /** What the other hand of {@code p} holds as drawn (StandHeldItemFeatureMixin): the glass bottle from its coat until it is tossed; else null (their own). */
    public static ItemStack offHand(PlayerEntity p){
        if(BOTTLES.isEmpty())return null;
        var b=BOTTLES.get(p.getUuid());if(b==null)return null;
        float t=b.age(MinecraftClient.getInstance().getTickDelta());
        if(t<SHOWS||t>=TOSS||b.stopped()&&t>=b.stopped)return null;
        return bottleStack();
    }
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
    /** A throw's act {@code c} seconds after its press: how far its fist is jabbed out (0 to 1), back to its guard, round in front. */
    static float jab(Throw th,float c){float at=Float.isNaN(th.stopped)?c:Math.min(c,th.stopped);return (float)Math.pow(MathHelper.clamp((at-JAB_FROM)/(LEAD-JAB_FROM),0,1),1.6);}
    static float jabBack(Throw th,float c){return Float.isNaN(th.stopped)?smooth((c-JAB_HELD)/(JAB_BACK-JAB_HELD)):smooth((c-th.stopped)/CUT);}
    static float jabEnd(Throw th){return Float.isNaN(th.stopped)?JAB_STAY:Math.min(JAB_STAY,th.stopped+CUT);}
    static boolean jabShows(Throw th,float c){return c>=0&&c<jabEnd(th)+RETURN;}
    static float jabEngage(Throw th,float c){return StandPunch.burst(c/ENGAGE)*(1-smooth((c-jabEnd(th))/RETURN));}
    /** How strongly the restoring light is in its fist {@code c} seconds after a press (0 to 1): up as it jabs, gone as the shard flies. */
    static float jabLight(Throw th,float c){
        float on=Ease.smooth(c,-.02f,.1f)*(1-Ease.smooth(c,.2f,.36f));
        return Float.isNaN(th.stopped)?on:on*(1-Ease.smooth(c,th.stopped,th.stopped+.08f));
    }
    /** The way from its user to whom the blood is on (degrees), the bottle's own way if they are not here. */
    static float toward(MinecraftClient mc,PlayerEntity user,Bottle b){
        var e=mc.world==null?null:mc.world.getEntityById(b.target);
        if(user==null||e==null)return b.yaw;
        Vec3d d=e.getPos().subtract(user.getPos());
        if(d.horizontalLengthSquared()<1e-4)return user.getYaw();
        return (float)Math.toDegrees(Math.atan2(-d.x,d.z));
    }
    private static final GoldRush.Shape JAB_SHAPE=new GoldRush.Shape();
    /** Seconds since the stand's latest T act began for {@code owner} (its bottle or its latest throw), NaN if none shows: DiamondPresence lays the acts in the order they began. */
    static float actAge(UUID owner,float delta){
        var b=BOTTLES.get(owner);if(b==null)return Float.NaN;
        float t=b.age(delta);
        var th=b.latest(t);
        boolean bottle=bottleShows(b,t),jab=th!=null&&b.smashed()&&jabShows(th,t-th.at);
        if(jab)return t-th.at;
        return bottle?t:Float.NaN;
    }
    /**
     * T's acts this frame on a look that already holds the stand's pose: the bottle (its fist thrown up at it from its
     * user's front right) and over it the latest throw (a jab toward whom the blood is on, the light in its fist); each
     * takes over from what it had, its arms grow, and {@code shape} says where it stands. Returns whether either shows.
     */
    static boolean pose(UUID owner,float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch){
        var b=BOTTLES.get(owner);if(b==null)return false;
        // each throw's way, the first frame it shows: from its user to whom the blood is on as it was pressed
        var th=b.smashed()?b.latest(b.age(delta)):null;
        if(th!=null&&Float.isNaN(th.yaw)){var mc=MinecraftClient.getInstance();var user=mc.world==null?null:mc.world.getPlayerByUuid(owner);th.yaw=MathHelper.wrapDegrees(toward(mc,user,b));}
        return pose(b,delta,look,shape,scratch);
    }
    /** The same for a bottle as heard (its throws' ways already known: the bottle's own way for one not). */
    static boolean pose(Bottle b,float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch){
        float t=b.age(delta);boolean any=false;
        if(bottleShows(b,t)){
            java.util.Arrays.fill(scratch,0);bottleStances(b,t,scratch);
            float in=smooth(t/.1f)*(1-smooth((t-bottleEnd(b))/RETURN));
            for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
            float back=b.stopped()?smooth((t-b.stopped)/CUT):smooth((t-HELD_TO)/(GUARDED-HELD_TO));
            float size=1+(ARMS-1)*smooth(t/DiamondRush.RISE)*(1-back);
            look.armL=look.armL*(1-in)+size*in;look.armR=look.armR*(1-in)+size*in;
            shape.engage=bottleEngage(b,t);shape.yaw=b.yaw-BOTTLE_TURN;shape.raise=BOTTLE_RAISE;shape.side=BOTTLE_SIDE;shape.inward=0;shape.ahead=BOTTLE_AHEAD;
            any=true;
        }
        var th=b.smashed()?b.latest(t):null;
        if(th!=null){
            float c=t-th.at;
            if(jabShows(th,c)){
                java.util.Arrays.fill(scratch,0);
                float jab=jab(th,c),back=jabBack(th,c);
                scratch[GUARD]+=(1-jab)*(1-back)+back;scratch[RUSH_R]+=jab*(1-back);
                float in=smooth(c/JAB_IN)*(1-smooth((c-jabEnd(th))/RETURN));
                for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
                float size=1+(ARMS-1)*smooth(c/ENGAGE)*(1-back);
                look.armL=look.armL*(1-in)+size*in;look.armR=look.armR*(1-in)+size*in;
                var into=any?JAB_SHAPE:shape;if(any)JAB_SHAPE.clear();
                into.engage=jabEngage(th,c);into.yaw=Float.isNaN(th.yaw)?b.yaw:th.yaw;into.raise=JAB_RAISE;into.side=JAB_SIDE;into.inward=0;into.ahead=JAB_AHEAD;
                if(any)shape.over(JAB_SHAPE);
                any=true;
            }
        }
        return any;
    }
    /** How strongly the restoring light is in the stand's fist now for {@code owner} (0 to 1): its latest throw's. */
    public static float fistLight(UUID owner,float delta){
        var b=BOTTLES.get(owner);if(b==null||!b.smashed())return 0;
        float t=b.age(delta);var th=b.latest(t);
        return th==null?0:jabLight(th,t-th.at);
    }
    /** Where its right fist's knuckles are for its T act now (blocks from its feet, at its size 1), or null if it is not in one. */
    static float[] fist(UUID owner,float delta){
        var b=BOTTLES.get(owner);if(b==null)return null;
        float t=b.age(delta);var th=b.smashed()?b.latest(t):null;
        float[] out=new float[3];
        if(th!=null&&jabShows(th,t-th.at)){
            float c=t-th.at,jab=jab(th,c),back=jabBack(th,c);
            float size=1+(ARMS-1)*smooth(c/ENGAGE)*(1-back);
            float[] g=DiamondRush.grown(GUARD,1,size),r=DiamondRush.grown(RUSH_R,1,size);
            float k=jab*(1-back);
            for(int i=0;i<3;i++)out[i]=g[i]*(1-k)+r[i]*k;
            return out;
        }
        if(bottleShows(b,t)){
            float[] w=new float[NAMES.size()];bottleStances(b,t,w);
            float back=b.stopped()?smooth((t-b.stopped)/CUT):smooth((t-HELD_TO)/(GUARDED-HELD_TO));
            float size=1+(ARMS-1)*smooth(t/DiamondRush.RISE)*(1-back);
            for(int s:new int[]{GUARD,RUSH_R_HI}){
                if(w[s]<=0)continue;float[] f=DiamondRush.grown(s,1,size);
                for(int i=0;i<3;i++)out[i]+=f[i]*w[s];
            }
            return out;
        }
        return null;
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
        if(s!=null&&!s.stopped()&&!s.landed()&&s.age(0)<CONTACT+.4f)return true;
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
            &&!dev.sangwoo.celestialfall.client.engine.EngineClient.attacking()&&!StandRush.localRushing()
            &&!DiamondPunch.localPunching()&&!DiamondPunch.localRestoring()&&!localBusy();
        // the bottle open: a throw (SHARD_EVERY after the last press)
        var open=openBottle(mc);
        if(open!=null){
            long nextTick=now+Math.round((open.nextThrow()-open.age(0))*20);
            int did=PREDICTION.press(now,free,nextTick);
            if(GoldCasts.started(did)){
                int k=open.pressed();
                var t=new Throw(k,open.age(0));t.here=true;t.pressedTick=now;open.throwsOf[k]=t;
            }
            return did;
        }
        // the restoration mode with its blood on someone: the bottle
        if(DiamondMode.on(pl)){
            var m=aimed(mc);long ready=readyOf(id,1);
            if(m!=null){
                int did=PREDICTION.press(now,free,GoldCasts.ready(ready));
                if(GoldCasts.started(did)){
                    var old=BOTTLES.get(id);if(old!=null)old.sound.cut();
                    var b=new Bottle(now,0,StandRush.ticks,MathHelper.wrapDegrees(pl.getYaw()),(int)(now*37+id.getMostSignificantBits()),m.target);
                    b.here=true;b.pressedAt=now;b.prior=ready;BOTTLES.put(id,b);
                }
                return did;
            }
        }
        // else the splash
        var old=SPLASHES.get(id);long ready=readyOf(id,0);
        int did=PREDICTION.press(now,free,GoldCasts.ready(ready));
        if(GoldCasts.started(did)){
            if(old!=null)old.sound.cut();
            var s=new Splash(now,0,StandRush.ticks,MathHelper.wrapDegrees(pl.getYaw()),(int)(now*31+id.getLeastSignificantBits()));
            s.here=true;s.pressedAt=now;s.prior=ready;SPLASHES.put(id,s);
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
    /** For the checks: this player's T as drawn here (splash and bottle) and its prediction's counters. */
    /** For the films' and checks' logs: each shard that left ("k:how far along its curve[/what it did]"). */
    public static String flightsDescribe(UUID id,float delta){
        var b=BOTTLES.get(id);if(b==null)return "";
        StringBuilder sb=new StringBuilder();
        for(var f:b.flights)if(f!=null)sb.append(String.format(java.util.Locale.ROOT," %d:%.2f%s",f.k,f.u(f.age(delta)),f.ended()?"/"+f.did:""));
        return sb.toString();
    }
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
