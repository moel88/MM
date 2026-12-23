package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CinematicDirector;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.kageno.Anim;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.kageno.R6;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondBeatdown;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Crazy Diamond's G, its beatdown, as this client draws it. (2.180.0, user request: "뭔가 크레이지 다이아몬드만에 특색이
 * 없어"; asked and answered: "마지막타 말고 비트다운에도 만들고 싶은데", "적 뒤에 바위를 소환하고 벽에 몰아놓고 패고 마지막에
 * 안잴로 바위 만들기", my reading "맞음, 이대로", and "4초 갇힘". Still on the user's clip's sound alone, 2.179.0's: "아니면
 * 소리만 이용하고 비트다운을 새로 만드는 방법도 있어", the rush shot from outside: "바깥에서만".) The server says when its
 * opening punch begins, whether anything came of it, when the cutscene starts (its user, the one struck, where everyone
 * is: where they are knocked, where they are pinned, where the rock stands) and ends, and when the rock closes round them
 * and crumbles (CrazyDiamondBeatdown); everything between is drawn from the beatdown's own clock (seconds from the
 * punch's start), every part of it on the clip's sound.
 * <p>
 * Crazy Diamond's own: its opening punch ("도라!", R's recording) knocks them back, dazed, and the ground behind them
 * breaks and is mended in its yellow light into a rock. (2.181.0, the user's clip shot for shot, the rock kept: "벽
 * 소환하는 건 유지하되 그냥 컷씬 전체를 이거랑 똑같이") It surges in and glares down at them from over them, draws its
 * right fist back by its head and drives it into them: the great blow the sound breaks on, throwing them back against
 * the rock, cracking behind them. The rush pounds them pinned to it, every fist jerking them, the heavy ones cracking the
 * rock further, pebbles falling. It draws back, loads its last blow with light and drives it into them: the screen
 * flashes, and they and the rock burst apart together; its yellow light catches every piece and them in the air (the
 * sound's whine rising), and the pieces come back and close round them on its boom: Angelo's rock, their right hand
 * reaching up out of it. They are held in it, a moment past the cutscene's end; it crumbles.
 * <p>
 * Its camera, shot by shot (each a steady eye moving slowly, shaken only by the blows, never turned by them but the last
 * and the rock closing), the clip's cuts at the clip's times (CUTS): over its shoulder at the rock mended behind them
 * (the real world); then the clip's painted shots (DiamondStage paints their backgrounds, the world not drawn): up at it
 * glaring from their eyes; its lunge and the great blow at the lens; their face from in front in four cuts, each fist a
 * smear of yellow light; the rush from its own eyes (DiamondFlurry: its fists shot out of the screen); the burst over
 * the whole screen breaking into shards of glass; their hand up out of the rock. DiamondBeatdownFx draws its light and
 * the rock.
 */
public final class DiamondBeatdown {
    // ───────────────────────────── its moments (seconds from the punch's start) ─────────────────────────────

    /** The opening punch lands (the cutscene begins). */
    static final float LANDS=CrazyDiamondRules.BEAT_CUT/20f;
    /** The opening punch: wound up, loaded until, landing at LANDS; nothing coming of it, held out until, back in its guard. */
    static final float WOUND=.45f,LOAD=.62f,HELD=1.1f,GUARDED=1.42f;
    /** Stopped short it is back in its guard; it stays a moment in front once in its guard and then goes back; its stances take over. */
    static final float STOPPED=.15f,LINGER=.12f,RETURN=.4f,TAKE=.1f;
    /** The opening blow holds this long as it lands (its hit-stop); the one struck is knocked back to where they are held by KNOCKED. */
    static final float STOP=.1f,KNOCKED=LANDS+.45f;
    /** The ground behind them breaks and its pieces are mended into the rock in its yellow light: from WALL_FROM, whole by WALLED. */
    static final float WALL_FROM=.88f,WALLED=1.68f;
    /** The clip's sound begins (its 0.9 s: the end of the line before it left out). */
    static final float SOUND=CrazyDiamondRules.BEAT_SOUND/20f;
    /**
     * (2.181.0, user request: "벽 소환하는 건 유지하되 그냥 컷씬 전체를 이거랑 똑같이 만들면 안되나?" with the clip of the
     * anime's beating of Angelo) Its shots are the clip's own, each at the clip's moment on this clock (the clip's time
     * plus 0.8 s: its sound, from the clip's 0.9 s, at SOUND): it surges in at them from SURGE_FROM (the rock whole
     * behind them), before them as the clip's first shot begins (SURGE): it glares down at them; it lunges, its fists at
     * the lens (LUNGE); their face beaten, four cuts (FACE1 to FACE4); from its own eyes (POV_FROM); its last blow's burst
     * over everything (FINAL), broken into shards (SHARDS, gone by CLEAR) over their hand out of the rock.
     */
    static final float SURGE_FROM=1.45f,SURGE=1.71f,LUNGE=2.24f,FACE1=2.77f,FACE2=3.14f,FACE3=3.50f,FACE4=3.87f,POV_FROM=4.24f,SHARDS=8.67f,CLEAR=9.04f;
    /**
     * It draws its right fist back as it glares (from COCK, loaded by COCKED as the shot cuts to its lunge); the great blow
     * lands at FIRST, thrown from COCKED (as long as R's: not snapped from a standstill in a few frames).
     */
    static final float COCK=2.1f,COCKED=2.25f;
    /** Its first great blow lands (the sound breaks on it; the server's first blow of the rush), held a moment (its hit-stop). */
    static final float FIRST=CrazyDiamondRules.BEAT_RUSH_FIRST/20f,FIRST_STOP=.06f;
    /**
     * The great blow drives them back from where they stood dazed against the rock: held through its hit-stop, then from
     * SLAM_FROM thrown back, fast and slowing (their back hitting its face at SLAMMED).
     */
    static final float SLAM_FROM=FIRST+FIRST_STOP,SLAMMED=SLAM_FROM+.1f;
    /**
     * Off its great blow's hit-stop from here: it comes up out of its lunge into the rush's stance over RECOVER (its body
     * back over its feet, its right fist still out at them), and from FISTS_FROM the rush's fists (each snaps out and
     * stops dead as it lands: DiamondRushHits) until it draws back.
     */
    static final float BARRAGE_FROM=FIRST+FIRST_STOP,RECOVER=.12f,FISTS_FROM=BARRAGE_FROM+RECOVER;
    /** In the rush's reach by SETTLED. */
    static final float SETTLED=BARRAGE_FROM+.32f;
    /** It draws back for its last blow (the rush's fists end), loaded by LOADED, thrown over its last STRIKE seconds, landing at FINAL. */
    static final float DRAW=6.68f,LOADED=6.85f,FINAL=CrazyDiamondRules.BEAT_FINAL/20f,STRIKE=FINAL-LOADED;
    /** The last blow holds them on its fist this long (its hit-stop): they and the rock burst apart at BREAK. */
    static final float FINAL_STOP=.14f,BREAK=FINAL+FINAL_STOP;
    /**
     * Its yellow light catches every piece and them in the air from MEND (stopped there over HANG: the sound's whine
     * rising); the pieces start back from GATHER (them too, from PULLED), the last home as the sound booms: the rock
     * closed round them (CLOSED). The server closes it a moment after (FUSED).
     */
    static final float MEND=7.45f,HANG=.09f,GATHER=7.85f,PULLED=8.05f,CLOSED=8.62f,FUSED=CrazyDiamondRules.BEAT_FUSED/20f;
    /** The cutscene's end. */
    static final float END=CrazyDiamondRules.BEAT_END/20f;
    /** The stand stands over what it did (its pose) from POSED; it goes back to its user's shoulder from LEAVE. */
    static final float POSED=8.9f,LEAVE=END-.4f;
    /** The camera comes back to its user over this long once it is over (or cut short). */
    static final float HANDBACK=.3f;

    // ───────────────────────────── the bodies ─────────────────────────────

    /** The one struck's middle (about which they turn), how long they take to face its user, their eyes. */
    static final float MIDDLE=StandBeatdown.MIDDLE,FACE=StandBeatdown.FACE;
    static final double EYES=1.62;
    /** Where on them it grips and where its blows land (blocks over their feet): the collar, the chest. */
    static final double COLLAR=1.36,CHEST=1.18;
    /** Its knuckles in front of their middle as it holds their collar; the front of them from their middle; how far into them a fist goes as it lands. */
    static final double KNUCKLE_IN=.16,SURFACE=.3,BITE=.15;
    /** How far it steps in to each great blow (blocks). */
    static final double STEP_IN=.14;
    /** The rock's face behind where they are pinned (blocks along the blow): their back against it. */
    static final double FACE_AT=.36;
    /** How far the burst throws them back along the blow and up (blocks, at most: caught by the light short of it). */
    static final double THROWN=.95,THROWN_UP=.4;
    /** How deep they are in the ground once the rock closes round them (blocks: it holds them from there). */
    static final double SUNK=.12;
    /** How big its arms are as it holds them, for its first blow, through the rush, for its last blow. */
    static final float GRIP_ARMS=1f,FIRST_ARMS=1.08f,ARMS=DiamondRush.ARMS,FINAL_ARMS=1.15f;
    /** How far in front of its user it stands for its opening punch with no one in its way, and no nearer or further than. */
    static final float AHEAD=1.05f,NEAR=.75f,FAR=2.1f;
    /** How far forward it leans into its great blows (degrees about its waist). */
    static final float LEAN=12;
    /**
     * (2.181.0) Its glare (the clip's first shot): how far from them it stands (blocks from their feet to its, along its
     * way) and how much higher than theirs its feet float (blocks: it towers over them, the lens looking up at it).
     */
    static final double GLARE_GAP=1.35,GLARE_LIFT=.3;
    /** Its stances (CrazyDiamondStance). */
    static final int GUARD=CrazyDiamondStance.GUARD,HERO=CrazyDiamondStance.HERO,DORA_WIND=CrazyDiamondStance.DORA_WIND,DORA=CrazyDiamondStance.DORA,
        GRIP=CrazyDiamondStance.GRAB,GRIP_COCK=CrazyDiamondStance.GRAB_COCK,RUSH_L=CrazyDiamondStance.RUSH_L,RUSH_R=CrazyDiamondStance.RUSH_R;

    /** A beatdown as this client heard of it: its opening punch, and the cutscene if one came of it. */
    public static final class Beat {
        public final UUID user;public final long start;final long serverAge;long received;public final float yaw,aim;final int seed;
        /** (2.238.0) Time was erased out of its opening punch (TimeSkips): its clock is ahead of the server's. */
        boolean skipped;
        /** (2.229.0) The skin its user's Crazy Diamond is drawn in (DiamondSkin: its fists go by it); set as it begins and every frame it is drawn. */
        public DiamondSkin skin=DiamondSkin.ORIGINAL;
        /** Its way and its right (its user's facing). */
        public final Vec3d f,r;
        /** The punch stopped short (its clock then; NaN: not), landed (NaN: not yet), whom it met (-1 no one) and whether it broke their guard. */
        float stopped=Float.NaN,landedAt=Float.NaN;int met=-1;boolean broke;
        /**
         * The cutscene, once it started: the one struck, where everyone is (its user, the one struck as it began, where they
         * are knocked, where they are pinned against the rock, the rock's middle on the ground), its damage.
         */
        boolean scene;public int victim=-1;public UUID victimId;public Vec3d from,victimFrom,hold,pin,wall;public float damage;
        /** The clock when the cutscene was heard of (its stances take over from the punch's from then). */
        float sceneAt;
        /** When it ended (seconds; NaN while it runs), whether it was cut short, whether they were killed (the server's word, or seen here). */
        float ended=Float.NaN;boolean cut,killed;
        /** When this client learned they were killed (its clock: seconds; NaN not yet, or not known when). */
        float killedAt=Float.NaN;
        /** The world tick G is ready again (0: not known). */
        long ready;
        /**
         * Its opening punch drawn here as its user's glow ended (the local player's): the tick here G went down (its glow's,
         * the prediction's), the server's start of the punch once told (MIN_VALUE: not yet), and the ready it had before.
         */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** Its sounds: the opening punch's shout, and the cutscene's (the clip's). */
        final GoldSounds.Run opener=new GoldSounds.Run(OPENER_SOUND),sounds=new GoldSounds.Run(SCENE_SOUNDS);
        boolean is(long s){return start==s||serverStart==s;}
        Beat(UUID user,long start,long serverAge,float yaw,float aim){
            this.user=user;this.start=start;this.serverAge=serverAge;received=ticks;this.yaw=yaw;this.aim=aim;skin=DiamondSkin.of(user);
            f=Vec3d.fromPolar(0,yaw);r=new Vec3d(-f.z,0,f.x);
            seed=(int)(start*31+user.getLeastSignificantBits()&0x7fffffff);
        }
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        /** When it is over on its clock: the cutscene's end (or when it was cut short), or its punch back in its guard. */
        public float over(){
            if(scene)return Float.isNaN(ended)?END:Math.min(END,ended);
            return Float.isNaN(stopped)?GUARDED:Math.min(GUARDED,stopped+STOPPED);
        }
        Vec3d at(Vec3d o,double fw,double up,double rt){return o.add(f.multiply(fw)).add(r.multiply(rt)).add(0,up,0);}
        public boolean scene(){return scene;}
        public boolean ended(){return !Float.isNaN(ended);}
        public boolean wasCut(){return cut;}
        public boolean landed(){return !Float.isNaN(landedAt);}
        public boolean broke(){return broke;}
        public int met(){return met;}
        /** How far along its way where they are knocked, and where they are pinned, is from its user (blocks). */
        double holdAlong(){return hold.subtract(from).dotProduct(f);}
        double pinAlong(){return pin.subtract(from).dotProduct(f);}
        /** The tick the rock closes round them on the server (the rock's seed goes by it, as the rock's own word's). */
        long fusedTick(){return start+CrazyDiamondRules.BEAT_FUSED;}
        /** They were killed (learned here now, if not before). */
        void killed(){killed=true;if(Float.isNaN(killedAt))killedAt=Math.max(CLOSED,age(0));}
        /**
         * When the rock that closed round them and killed them falls apart (its clock: seconds): KILLED_HOLD after this
         * client learned of it (so it is never seen to have started falling apart before then), as it closes if not known when.
         */
        float crumbles(){return (Float.isNaN(killedAt)?CLOSED:Math.max(CLOSED,killedAt))+KILLED_HOLD;}
    }
    /**
     * A rock closed round someone (the server's word: CrazyDiamondBeatdown.ROCK and FREED): whose, whom, where, when it
     * closed (its clock: seconds since) and when it crumbled (NaN: it holds them still). Every client draws it the same
     * (DiamondBeatdownFx), from where it closed and its seed.
     */
    public static final class Rock {
        public final UUID user;public final int victim;public final UUID victimId;public final Vec3d at;final long fused,serverAge,received,until;public final float yaw;
        float freedAt=Float.NaN;boolean early;
        Rock(UUID user,int victim,UUID victimId,Vec3d at,long fused,long serverAge,long until,float yaw){
            this.user=user;this.victim=victim;this.victimId=victimId;this.at=at;this.fused=fused;this.serverAge=serverAge;received=ticks;this.until=until;this.yaw=yaw;
        }
        /** Seconds since it closed, this frame. */
        public float age(float delta){return (serverAge+ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        /** When it crumbles (seconds since it closed): its word, or its time if the word has not come. */
        public float freed(){return Float.isNaN(freedAt)?(until-fused)/20f:freedAt;}
        public boolean crumbled(float delta){return !Float.isNaN(freedAt)&&age(delta)>=freedAt;}
        int seed(){return rockSeed(victim,fused);}
    }
    /** A rock's seed: the one in it and the tick it closed (its beatdown and its own word agree on both). */
    static int rockSeed(int victim,long fused){return (int)(fused*131+victim*7919L&0x7fffffff);}
    private static final Map<UUID,Beat> BEATS=new HashMap<>();
    /** The rocks this client knows of, by whom they hold (entity id). */
    private static final Map<Integer,Rock> ROCKS=new HashMap<>();
    /**
     * The local player's G as this client predicts it (engine.CastPrediction): the glow begins here as G goes down if it
     * may (CutsceneFlash.predict), and its opening punch is thrown here as the glow ends; the server tells its presser the
     * glow's tick (CrazyDiamondBeatdown.GLOW), which binds the prediction, and the punch's word (OPEN) binds the punch
     * drawn here; the cutscene is the server's, drawn from its word as for anyone. One the server never began stops.
     */
    static final dev.sangwoo.celestialfall.engine.CastPrediction PREDICTION=dev.sangwoo.celestialfall.client.engine.EngineClient.register(
        new dev.sangwoo.celestialfall.engine.CastPrediction("crazy_diamond_beatdown",DiamondBeatdown::undo));
    /** The world tick here the local player's predicted glow began (MIN_VALUE: none), and the ready G had before it. */
    private static long glowAt=Long.MIN_VALUE,glowPrior;
    static long ticks;
    private static Object world;
    private static boolean heldG;
    private DiamondBeatdown(){}

    // ───────────────────────────── its sounds ─────────────────────────────

    /** The opening punch's "도라!" (R's recording: its blow BEAT_OPENER_SOUND ticks before the fist lands, at its 0.4 s). */
    static final GoldSounds.Cue[] OPENER_SOUND={new GoldSounds.Cue(CrazyDiamondRules.BEAT_OPENER_SOUND/20f,"crazy_diamond_punch",1)};
    /**
     * The cutscene's: the user's clip's own sound (crazy_diamond_beatdown: from its 0.9 s, the end of the line before it
     * left out, tools/stand/cut_diamond_beatdown.py): its first cracks as it surges in and glares, the great blow,
     * "도라라라…" through the rush, the last shout and the whine rising as the pieces hang in the light, the boom as the
     * rock closes.
     */
    static final GoldSounds.Cue[] SCENE_SOUNDS={new GoldSounds.Cue(SOUND,"crazy_diamond_beatdown",1)};

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(CrazyDiamondBeatdown.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();UUID user=b.readUuid();Identifier dim=b.readIdentifier();
            long start=b.readLong(),now=b.readLong();float yaw=b.readFloat();long ready=b.readLong();
            if(!Float.isFinite(yaw))return;
            if(type<=CrazyDiamondBeatdown.STOPPED||type==CrazyDiamondBeatdown.GLOW){
                float aim=b.readFloat();int met=b.readInt();boolean broke=b.readBoolean();
                mc.execute(()->{if(heard(mc,dim))punch(user,type,start,now,yaw,ready,aim,met,broke);});
                return;
            }
            if(type==CrazyDiamondBeatdown.ROCK||type==CrazyDiamondBeatdown.FREED){
                int victim=b.readInt();UUID victimId=b.readUuid();Vec3d at=vec(b);long until=b.readLong();boolean early=b.readBoolean();
                if(!finite(at)||now<start||until<start||until-start>CrazyDiamondRules.BEAT_END-CrazyDiamondRules.BEAT_FUSED+CrazyDiamondRules.ROCK_HOLD+40)return;
                mc.execute(()->{if(heard(mc,dim))rock(user,type,victim,victimId,at,start,now,until,yaw,early);});
                return;
            }
            int victim=b.readInt();UUID victimId=b.readUuid();
            Vec3d from=vec(b),victimFrom=vec(b),hold=vec(b),pin=vec(b),wall=vec(b);
            float damage=b.readFloat();boolean cut=b.readBoolean(),killed=b.readBoolean();
            if(!finite(from)||!finite(victimFrom)||!finite(hold)||!finite(pin)||!finite(wall)
                ||pin.distanceTo(hold)>CrazyDiamondRules.BEAT_SLAM+.2||wall.distanceTo(pin)>CrazyDiamondRules.BEAT_WALL+1.6||now<start||now-start>CrazyDiamondRules.BEAT_END+200)return;
            mc.execute(()->{
                if(!heard(mc,dim))return;
                if(type==CrazyDiamondBeatdown.START){
                    var beat=BEATS.get(user);
                    // the cutscene is the server's: one whose punch was drawn here is drawn from its word, as for anyone
                    if(beat==null||!beat.is(start)||beat.here||beat.skipped){
                        // (where its punch stood: the one thrown here aimed as this one did, so the stand does not jump as it takes over)
                        var old=beat;beat=new Beat(user,start,now-start,yaw,old!=null&&old.is(start)?old.aim:Float.NaN);BEATS.put(user,beat);
                        // its opening shout goes on (it came with the punch's word, or was thrown here)
                        if(old!=null&&old.is(start))beat.opener.played.or(old.opener.played);
                    }
                    beat.victim=victim;beat.victimId=victimId;beat.from=from;beat.victimFrom=victimFrom;beat.hold=hold;beat.pin=pin;beat.wall=wall;beat.damage=damage;
                    beat.scene=true;beat.sceneAt=Math.max(LANDS,beat.age(0));beat.landedAt=LANDS;beat.met=victim;
                    // (out of a rock it had closed round them before: the server let them out of it)
                    ROCKS.remove(victim);
                    if(mc.player!=null&&(mc.player.getUuid().equals(user)||mc.player.getUuid().equals(victimId)))dev.sangwoo.celestialfall.client.integration.CinematicsBridge.nativeCutscene();
                }else{
                    var beat=BEATS.get(user);
                    if(beat!=null&&beat.scene&&Float.isNaN(beat.ended)){beat.ended=beat.age(0);beat.cut=cut;if(killed)beat.killed();beat.ready=ready;if(cut)beat.sounds.cut();}
                }
            });
        });
        ClientTickEvents.START_CLIENT_TICK.register(DiamondBeatdown::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear();heldG=false;}));
    }
    private static boolean finite(Vec3d v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean heard(MinecraftClient mc,Identifier dim){
        if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dim))return false;
        if(world!=mc.world){clear();world=mc.world;}
        return true;
    }
    private static Vec3d vec(net.minecraft.network.PacketByteBuf b){return new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void punch(UUID user,int type,long start,long now,float yaw,long ready,float aim,int met,boolean broke){
        var beat=BEATS.get(user);
        var mc=MinecraftClient.getInstance();
        boolean own=mc.player!=null&&mc.player.getUuid().equals(user)&&engine()&&mc.world!=null;
        switch(type){
            case CrazyDiamondBeatdown.GLOW->{
                // its presser's glow began there now: the glow predicted here is this one; one never drawn here is drawn
                // from the glow's own word (CutsceneFlash) and its punch from its word
                if(own&&PREDICTION.began(start,mc.world.getTime())==dev.sangwoo.celestialfall.engine.CastPrediction.NONE)PREDICTION.took(start,mc.world.getTime());
            }
            case CrazyDiamondBeatdown.OPEN->{
                // the local player's, thrown here as its glow ended: the punch drawn here now knows the server's start
                if(own){
                    if(awaited(beat)){beat.serverStart=start;beat.ready=ready;return;}
                    glowAt=Long.MIN_VALUE;
                }
                if(beat!=null)beat.opener.cut();
                beat=new Beat(user,start,now-start,yaw,aim);beat.ready=ready;BEATS.put(user,beat);opened(beat);
            }
            case CrazyDiamondBeatdown.LANDED->{
                if(beat==null||!beat.is(start)||beat.scene)return;
                beat.ready=ready;beat.landedAt=GoldCasts.when(beat.here,now,start,beat.age(0));beat.met=met;beat.broke=broke;
            }
            case CrazyDiamondBeatdown.STOPPED->{
                // the local player's glow cut short there: the glow on its way here is not thrown, the punch thrown here before
                // the word stops short; told, the cooldown
                if(own&&(glowAt!=Long.MIN_VALUE||awaited(beat))){
                    glowAt=Long.MIN_VALUE;
                    if(awaited(beat)){beat.ready=ready;stop(beat);return;}
                }
                // (the glow cut short tells only its cooldown: no punch was thrown)
                if(beat==null||beat.scene||!beat.is(start)){
                    if(beat==null||!beat.scene||beat.ended()){var only=new Beat(user,start,1000,yaw,Float.NaN);only.stopped=0;only.ready=ready;BEATS.put(user,only);}
                    return;
                }
                beat.ready=ready;stop(beat);
            }
            default->{}
        }
    }
    /**
     * An opening punch begins to be drawn; (2.238.0) time can be erased out of it (King Crimson's clone struck: TimeSkips),
     * once the server tells of it and until it is stopped short or its cutscene starts.
     */
    private static void opened(Beat b){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.blow(b.user,CrazyDiamondRules.BEAT_CUT,CrazyDiamondRules.BEAT_OPENER_LENGTH,()->b.scene||b.here&&b.serverStart==Long.MIN_VALUE||!Float.isNaN(b.stopped)||BEATS.get(b.user)!=b?-1:b.serverAge+ticks-b.received,n->{b.received-=n;b.skipped=true;});
    }
    /** Stopped short now: back to its guard, its shout fading. */
    private static void stop(Beat b){if(Float.isNaN(b.stopped))b.stopped=Math.max(0,b.age(0));if(b.age(0)<LANDS)b.opener.cut();}
    /** The rock's word: it closed round {@code victim} (ROCK) or crumbled (FREED). */
    private static void rock(UUID user,int type,int victim,UUID victimId,Vec3d at,long fused,long now,long until,float yaw,boolean early){
        var r=ROCKS.get(victim);
        if(type==CrazyDiamondBeatdown.ROCK){
            if(r!=null&&r.fused==fused)return;
            ROCKS.put(victim,new Rock(user,victim,victimId,at,fused,now-fused,until,yaw));
            return;
        }
        if(r==null||r.fused!=fused){r=new Rock(user,victim,victimId,at,fused,now-fused,until,yaw);ROCKS.put(victim,r);}
        // (crumbled here already: by its own player's evasive begun here, the earlier of the two kept)
        if(Float.isNaN(r.freedAt))crumble(r,(now-fused)/20f,early);
    }
    /** Rock {@code r} crumbles at {@code at} (seconds since it closed). */
    private static void crumble(Rock r,float at,boolean early){r.freedAt=at;r.early=early;}
    /** Whether {@code b} is an opening punch thrown here as its glow ended whose word (OPEN) has not come yet. */
    private static boolean awaited(Beat b){return b!=null&&b.here&&b.serverStart==Long.MIN_VALUE&&!b.scene&&b.age(0)<CrazyDiamondRules.BEAT_OPENER_LENGTH/20f;}
    static void clear(){
        var mc=MinecraftClient.getInstance();
        for(var b:BEATS.values()){b.opener.stop(mc);b.sounds.stop(mc);}
        BEATS.clear();ROCKS.clear();world=null;glowAt=Long.MIN_VALUE;DiamondHand.forget();
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null||!MapClient.enabled()){if(!BEATS.isEmpty()||!ROCKS.isEmpty()||world!=null)clear();return;}
        if(world!=mc.world){clear();world=mc.world;}
        if(mc.isPaused())return;
        ticks++;
        long now=mc.world.getTime();
        // the local player's predicted glow is over: its opening punch is thrown here now, the way they face
        if(glowAt!=Long.MIN_VALUE&&now>=glowAt+dev.sangwoo.celestialfall.combat.CutsceneGlow.TICKS){long at=glowAt;glowAt=Long.MIN_VALUE;throwHere(mc,at,now);}
        for(var b:BEATS.values()){
            float t=b.age(0);
            // its sounds: loud for its user and the one struck, fading out to 40 blocks for those near (where it is, where the rock is)
            var user=mc.world.getPlayerByUuid(b.user);
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(b.user)||b.victimId!=null&&mc.player.getUuid().equals(b.victimId));
            if(Float.isNaN(b.stopped)||b.stopped>=LANDS)b.opener.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos()));
            if(b.scene&&(Float.isNaN(b.ended)||!b.cut))b.sounds.tick(mc,t,GoldSounds.volume(mc,ours,b.from,b.wall));
            // the rock closing killed them (seen here as it closes: it holds no one)
            if(b.scene&&!b.killed&&t>=CLOSED&&t<END+1&&mc.world.getEntityById(b.victim) instanceof LivingEntity l&&l.isDead())b.killed();
        }
        // its own player out of their rock by an evasive begun here: it crumbles here at once (the server lets them out by
        // the same evasive as it comes; waiting for its word, they were held a moment and lost the start of it)
        if(mc.player!=null&&dev.sangwoo.celestialfall.client.engine.EngineClient.evadingHere()){
            var r=rockOf(mc.player);if(r!=null&&Float.isNaN(r.freedAt))crumble(r,Math.max(0,r.age(0)),true);
        }
        // one long over is let go once its cooldown is told and past (CooldownHud reads it from here)
        BEATS.values().removeIf(b->b.age(0)>b.over()+3f&&now>=b.ready);
        ROCKS.values().removeIf(r->r.age(0)>r.freed()+2.5f||r.age(0)>(r.until-r.fused)/20f+4);
    }

    // ───────────────────────────── who is in one ─────────────────────────────

    static java.util.Collection<Beat> all(){return BEATS.values();}
    static java.util.Collection<Rock> rocks(){return ROCKS.values();}
    /** This player's beatdown (as its user), while it shows. */
    public static Beat of(UUID user){var b=BEATS.get(user);return b!=null&&b.age(0)<=b.over()+2.5f?b:null;}
    /** The world tick this player's beatdown is ready again (0 if not known). */
    public static long ready(UUID id){var b=BEATS.get(id);return b==null?0:b.ready;}
    /** This player's stand is not Crazy Diamond: its cooldown is gone, as the server forgets it. */
    public static void forget(UUID id){var b=BEATS.get(id);if(b!=null)b.ready=0;}
    /** The cutscene that has this one (its user or the one struck), while it runs. */
    public static Beat running(Entity e){
        if(e==null)return null;
        for(var b:BEATS.values()){if(!b.scene)continue;float t=b.age(0);if(t>=LANDS&&t<b.over()&&(b.user.equals(e.getUuid())||b.victim==e.getId()&&b.victimId.equals(e.getUuid())))return b;}
        return null;
    }
    /** Whether this one is held where they are now: by a cutscene, or by the rock round them. */
    public static boolean holds(Entity e){return MapClient.enabled()&&(running(e)!=null||encased(e));}
    /** The cutscene the one struck is in, while it shows them (into the moments after it). */
    static Beat struck(Entity e){
        if(BEATS.isEmpty())return null;
        for(var b:BEATS.values())if(b.scene&&b.victim==e.getId()&&b.victimId.equals(e.getUuid())){float t=b.age(0);if(t>=LANDS-.05f&&t<=b.over()+2.5f)return b;}
        return null;
    }
    /** The rock that holds {@code e} now, or crumbled a moment ago (null if none). */
    static Rock rockOf(Entity e){
        if(e==null||ROCKS.isEmpty())return null;
        var r=ROCKS.get(e.getId());return r!=null&&r.victimId.equals(e.getUuid())&&r.age(0)<=r.freed()+.5f?r:null;
    }
    /** Whether a rock holds {@code e} now (as this client knows: from its word until it crumbles; through the cutscene from when it closes). */
    public static boolean encased(Entity e){
        if(e==null)return false;
        // its own player under way with an evasive begun here is out of it at once (as of HitStunClient.stunned)
        if(e==MinecraftClient.getInstance().player&&dev.sangwoo.celestialfall.client.engine.EngineClient.evadingHere())return false;
        var r=rockOf(e);if(r!=null)return !r.crumbled(0);
        var b=struck(e);if(b==null||b.killed||b.cut)return false;
        float t=b.age(0);return t>=CLOSED&&t<b.over()+.5f;
    }
    /** Whether this client's player holds back their cry of pain at the cutscene's blows on them: through the rush (the recording carries it), until the last blow. */
    public static boolean quietHurt(LivingEntity e){
        var mc=MinecraftClient.getInstance();if(mc.player==null||e!=mc.player)return false;
        for(var b:BEATS.values()){
            if(!b.scene||b.victim!=e.getId()||!b.victimId.equals(e.getUuid()))continue;
            float t=b.age(0);if(t<LANDS||t>b.over()+.5f)continue;
            return t<FINAL-.05f;
        }
        return false;
    }
    /** Whether the one struck shows none of the red of being hurt this frame: through the beating (every blow would keep them red), until the rock closes. */
    public static boolean unhurt(Entity e){
        var b=struck(e);if(b==null)return false;
        float t=b.age(MinecraftClient.getInstance().getTickDelta());return t>=LANDS&&t<CLOSED+.3f;
    }
    /** How white the one struck flashes this frame (0 to 1): the opening punch, the slam, its first great blow, each heavy fist of the rush, the last blow, the rock closing. */
    public static float flash(Entity e,float delta){
        var b=struck(e);if(b==null)return 0;
        float t=b.age(delta);if(t<LANDS-.05f||t>CLOSED+.4f||b.cut&&!Float.isNaN(b.ended)&&t>b.ended)return 0;
        float w=.7f*FxLib.kick(t,LANDS,.07f)+.35f*FxLib.kick(t,SLAMMED,.06f)+.55f*FxLib.kick(held(t,FIRST,FIRST_STOP),FIRST,.06f)+.8f*FxLib.kick(held(t,FINAL,FINAL_STOP),FINAL,.1f)+.45f*FxLib.kick(t,CLOSED,.08f);
        int n=fists(b,t);
        for(int k=Math.max(0,n-3);k<n;k++)if(DiamondRushHits.heavy(k,b.seed))w+=.6f*FxLib.kick(t,fistAt(b,k),.05f);
        return Math.min(1,w);
    }
    /** The cutscene the local player is in (its user, or the one struck), while its camera has them. */
    public static Beat cinematic(){
        var mc=MinecraftClient.getInstance();if(mc==null||mc.player==null||!mc.player.isAlive()||!MapClient.enabled()||!CelestialFall.CONFIG.cinematicCamera)return null;
        for(var b:BEATS.values()){
            if(!b.scene||!b.user.equals(mc.player.getUuid())&&!b.victimId.equals(mc.player.getUuid()))continue;
            float t=b.age(0);if(t>=LANDS&&t<b.over()+HANDBACK)return b;
        }
        return null;
    }

    // ───────────────────────────── the rush's fists ─────────────────────────────

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    static float kick(float t,float at,float tau){return FxLib.kick(t,at,tau);}
    /** The rush's fists as drawn: one every DiamondRush.HALF from FISTS_FROM until it draws back. */
    static final int FISTS=(int)Math.floor((DRAW-FISTS_FROM)/DiamondRush.HALF+1e-4);
    /** When the rush's fist {@code k} (from 0) lands (each snaps out and stops dead as it lands: DiamondRushHits). */
    static float fistAt(Beat b,int k){return FISTS_FROM+DiamondRushHits.lands(k,b.seed);}
    /** The rush's fists (from 0) that have landed by {@code t}, with {@code b}'s seed. */
    static int fists(Beat b,float t){
        if(t<FISTS_FROM)return 0;
        int n=Math.min(FISTS,(int)Math.floor((t-FISTS_FROM)/DiamondRush.HALF)+1);
        while(n>0&&fistAt(b,n-1)>t)n--;
        return n;
    }
    /** The stance fist {@code k} strikes in (DiamondRush.fist: left and right in turn, at the middle, high or low). */
    static int fistStance(Beat b,int k){return DiamondRush.fist(k,b.seed);}
    /** The stance it comes up into out of its great blow's lunge: its right fist still out at them (the left goes first). */
    static final int READY=RUSH_R;
    /**
     * Adds the rush's stances at {@code t} into {@code w} ({@code share} of them): up out of the great blow's lunge into
     * READY over RECOVER (its right arm out all the while), then its first fist out of that (the left), each next one out
     * as the one before comes back.
     */
    static void barrage(Beat b,float t,float[] w,float share){
        if(t<=BARRAGE_FROM){w[DORA]+=share;return;}
        if(t<FISTS_FROM){float r=smooth((t-BARRAGE_FROM)/RECOVER);w[DORA]+=share*(1-r);w[READY]+=share*r;return;}
        float u=(t-FISTS_FROM)/DiamondRush.HALF;
        int k=(int)Math.floor(u);float s=DiamondRushHits.out(u-k,DiamondRushHits.impact(k,b.seed));
        int from=k==0?READY:fistStance(b,k-1),to=fistStance(b,k);
        w[from]+=share*(1-s);w[to]+=share*s;
    }
    /** How much the barrage is on (0 to 1). */
    static float barrage(float t){return smooth((t-FISTS_FROM+.04f)/.08f)*(1-smooth((t-DRAW)/.12f));}

    // ───────────────────────────── where they are ─────────────────────────────

    /** The gap from the stand's feet to their middle along its way (blocks): its left hand holding their collar. */
    static double gripGap(DiamondSkin skin){return DiamondRush.grown(skin,GRIP,0,GRIP_ARMS)[0]+KNUCKLE_IN;}
    /** The gap as its first great blow lands in them (its right fist BITE into their front). */
    static double firstGap(DiamondSkin skin){return DiamondRush.grown(skin,DORA,1,FIRST_ARMS)[0]+SURFACE-BITE;}
    /** The gap through the rush (its fists BITE into their front at full stretch). */
    static double rushGap(DiamondSkin skin){return DiamondRush.fistReach(skin)+SURFACE-BITE;}
    /** The gap as its last blow lands in them. */
    static double finalGap(DiamondSkin skin){return DiamondRush.grown(skin,DORA,1,FINAL_ARMS)[0]+SURFACE-BITE;}
    /** How high over its feet each of its holds is (blocks): its left knuckles on their collar, its great blow's fist, the rush's middle fist. */
    static double gripUp(DiamondSkin skin){return DiamondRush.grown(skin,GRIP,0,GRIP_ARMS)[2];}
    static double doraUp(DiamondSkin skin,float size){return DiamondRush.grown(skin,DORA,1,size)[2];}
    static double rushUp(DiamondSkin skin){return .5*(DiamondRush.grown(skin,RUSH_L,0,ARMS)[2]+DiamondRush.grown(skin,RUSH_R,1,ARMS)[2]);}
    /** How far through its first great blow it is (0 cocked, 1 landed): quicker and quicker, fastest as it lands. */
    static float firstStrike(float t){return (float)Math.pow(Ease.unit(t,COCKED,FIRST),1.6);}
    /** How far through its last blow it is (0 loaded, 1 landed): the same. */
    static float lastStrike(float t){return (float)Math.pow(Ease.unit(t,LOADED,FINAL),1.6);}
    /** (2.181.0) How far the great blow drives them back from where they stood dazed to where they are pinned (0 to 1): off its fist at once, hitting the rock at SLAMMED. */
    static float slam(float t){return (float)Math.pow(Ease.unit(t,SLAM_FROM,SLAMMED),.75);}
    /** How far they are knocked back from where they stood to where they are knocked (0 to 1). */
    static float knock(float t){return Ease.out(t,LANDS+STOP,KNOCKED);}
    /** How far down their knees let them sag against the rock as it draws back (blocks). */
    static final double SAG=.07;
    /**
     * Where the one struck's feet are at {@code t} before its last blow (without the fists' jolts): knocked back to where
     * they are knocked first, standing there dazed as it glares and lunges, driven back against the rock by its great blow
     * to where they are pinned, sagging as it draws back.
     */
    static Vec3d base(Beat b,float t){
        if(t<KNOCKED)return b.victimFrom.lerp(b.hold,knock(t));
        if(t<SLAM_FROM)return b.hold;
        return b.hold.lerp(b.pin,slam(t)).add(0,-SAG*Ease.smooth(t,DRAW,DRAW+.25f),0);
    }
    /** How long they have flown with the rock's pieces by {@code t} (seconds): from BREAK; caught by the light (MEND), slowed to a halt over HANG (as fast as ever as it comes, none at the end). */
    static double thrown(float t){
        if(t<BREAK)return 0;
        if(t<MEND)return t-BREAK;
        return (MEND-BREAK)+HANG*(1-Math.exp(-(t-MEND)/HANG));
    }
    /** Where the burst throws them (their feet) after flying {@code tau} seconds: back along the blow and up, quick off it, slowing. */
    static Vec3d thrownTo(Beat b,double tau){
        return base(b,FINAL-.001f).add(b.f.multiply(.12+THROWN*(1-Math.exp(-tau/.13)))).add(0,THROWN_UP*(1-Math.exp(-tau/.18)),0);
    }
    /** Where the light holds them in the air (their feet), once it has stopped them. */
    static Vec3d hangAt(Beat b){return thrownTo(b,thrown(PULLED));}
    /** Where they are in the rock (their feet: sunk SUNK into the ground where they were pinned). */
    static Vec3d homeAt(Vec3d pin){return pin.add(0,-SUNK,0);}

    /** How far below their feet their lowest point is, lying {@code lean} degrees back (blocks, from 0 standing to 0.65 flat on their back), about their middle. */
    static double lowered(float lean){
        double th=Math.toRadians(MathHelper.clamp(MathHelper.wrapDegrees(lean),0,90));
        return MIDDLE*(1-Math.cos(th))-.25*Math.sin(th);
    }
    /** Where the one struck is shown at {@code t}, before it is over (jolted by each fist). */
    public static Body victim(Beat b,float t){return victim(b,t,true);}
    /**
     * Where the one struck is shown at {@code t}, with the fists' jolts or without them: held still through the punch's
     * hit-stop, turned to face its user; knocked back, bent back over the blow; dazed, swaying as it glares down at them
     * (the rock mended behind them unseen); cowering from the fist drawn back; driven back off the great blow against the
     * rock, their head snapping back into it, leaning back against it after; pounded against it through the rush,
     * wrenched by every fist (the face snapped back, the chest knocked back, doubled up over one to the belly, twisted
     * away from the side it comes in on; from its own eyes by the flurry's); sagging as it draws back; then the last
     * blow.
     */
    static Body victim(Beat b,float t,boolean jolted){
        float face=smooth((t-LANDS)/FACE);
        if(t<LANDS+STOP-.02f)return new Body(b.victimFrom,0,0,0,MIDDLE,face);
        if(t>=FINAL)return broken(b,t);
        double fw=0,up=0,rt=0;float lean=0,roll=0,spin=0,side=(b.seed&1)==0?1:-1;
        // bent back over the opening blow
        lean+=26*kick(t,LANDS+STOP,.35f);roll+=7*side*kick(t,LANDS+STOP,.3f);spin+=9*side*kick(t,LANDS+STOP,.4f);
        // dazed: swaying slowly, about to drop, as it glares down at them (2.181.0: no grip on their collar, the clip's)
        float daze=Ease.smooth(t,KNOCKED-.15f,KNOCKED+.1f)*(1-Ease.smooth(t,FIRST-.04f,FIRST));
        lean+=daze*(3.5f*(float)Math.sin(t*5.3)-2);roll+=daze*4.5f*(float)Math.sin(t*3.7+1);spin+=daze*5*(float)Math.sin(t*2.3);
        // cowering from the fist drawn back
        float flinch=Ease.smooth(t,COCK,COCKED)*(1-Ease.smooth(t,FIRST-.02f,FIRST));
        spin-=8*side*flinch;roll-=4*side*flinch;lean-=3*flinch;
        // the great blow: driven back off its fist (held as it lands: its hit-stop), against the rock (their shoulders
        // first), the head snapping back into it; leaning back against it after
        float great=kick(held(t,FIRST,FIRST_STOP),FIRST,.2f);
        fw+=.06*great;lean+=16*great;spin+=9*side*great;roll+=5*side*great;
        lean+=12*kick(t,SLAMMED,.14f);spin+=6*side*kick(t,SLAMMED,.2f);roll-=4*side*kick(t,SLAMMED,.18f);
        lean+=PINNED*Ease.smooth(t,SLAMMED-.03f,SLAMMED+.06f);
        // through the rush: pressed into the rock, wrenched by every fist
        float rushing=barrage(t);
        // (2.181.0) from its own eyes on this client's camera: wrenched by every fist of the flurry shot at them (DiamondFlurry)
        if(jolted&&pov(b,t)&&onCamera()==b){
            for(var w:DiamondFlurry.blows(b,t,5)){
                float j=w.heavy()?1.9f*kick(held(t,w.at(),HEAVY_HOLD),w.at(),.09f):.75f*kick(t,w.at(),.05f);if(j<=0)continue;
                int s=b.seed+w.k()*7919,h=w.height(),in=w.side();
                float x=(float)Ease.hash(s);
                fw+=(h==0?.035:h==1?.025:.03)*j;
                up+=(h==2?.03:.01)*j;
                lean+=(h==0?4.5f+2*x:h==1?5.5f+2.5f*x:-(8+4*x))*j;
                spin+=in*(h==1?6:8.5f)*(.75f+.5f*(float)Ease.hash(s+2))*j;
                roll-=in*(3+3*(float)Ease.hash(s+1))*j;
            }
        }
        else if(jolted&&t>=BARRAGE_FROM){
            int n=fists(b,t);
            for(int k=Math.max(0,n-4);k<n;k++){
                // a heavy one holds them where it drove them a moment (its hit-stop), harder
                boolean heavy=DiamondRushHits.heavy(k,b.seed);float at=fistAt(b,k);
                float j=heavy?2.1f*kick(held(t,at,HEAVY_HOLD),at,.09f):kick(t,at,.055f);if(j<=0)continue;
                int s=b.seed+k*7919,h=DiamondRushHits.height(fistStance(b,k)),in=DiamondRushHits.side(k);
                float x=(float)Ease.hash(s);
                fw+=(h==0?.035:h==1?.025:.03)*j;
                up+=(h==2?.03:.01)*j;
                lean+=(h==0?4.5f+2*x:h==1?5.5f+2.5f*x:-(8+4*x))*j;
                spin+=in*(h==1?6:8.5f)*(.75f+.5f*(float)Ease.hash(s+2))*j;
                roll-=in*(3+3*(float)Ease.hash(s+1))*j;
            }
        }
        lean+=rushing*(1.5f+1.5f*(float)Math.sin(t*61));roll+=rushing*1.6f*(float)Math.sin(t*47+1);
        // sagging against it as it draws back, their head dropped
        float slump=Ease.smooth(t,DRAW,DRAW+.16f);lean+=-14*slump*(1-rushing);
        Vec3d at=b.at(base(b,t),fw,up,rt);
        return new Body(at,lean,roll,spin,MIDDLE,face);
    }
    /** How far they lean back against the rock once pinned to it (degrees about their middle). */
    static final float PINNED=5;
    /**
     * From its last blow on: held on its fist (its hit-stop), driven back into the rock as it bursts; thrown back with its
     * pieces, turning over backwards a little, their limbs flung (quick off the fist, slowing); caught in its yellow light
     * (MEND) and stopped in the air, trembling; drawn back with the pieces (from PULLED, faster and faster, upright as they
     * come) to where they were pinned, the rock closing round them there (CLOSED): sunk SUNK into the ground, leaning
     * back a little, jolted as it closes.
     */
    static Body broken(Beat b,float t){
        float side=(b.seed&1)==0?1:-1;
        if(t<BREAK){
            // on its fist: driven back into the rock as it gives (over three frames: the blow's snap), held
            float k=Ease.smooth(t,FINAL,FINAL+.05f);
            return new Body(base(b,FINAL-.001f).add(b.f.multiply(.12*k)),-12+34*k,3*side*k,8*side*k,MIDDLE,1);
        }
        double tau=thrown(t);
        Vec3d out=thrownTo(b,tau);
        float spread=(float)(1-Math.exp(-tau/.16));
        float lean=22+36*spread,spin=8*side+10*side*spread,roll=3*side+5*side*spread;
        // caught in the light: trembling a little
        float trembling=Ease.smooth(t,MEND,MEND+.12f)*(1-Ease.smooth(t,PULLED,PULLED+.1f));
        if(trembling>0){
            out=out.add(.018*trembling*Math.sin(t*53),.014*trembling*Math.sin(t*47+1),.018*trembling*Math.sin(t*59+2));
            lean+=trembling*2.2f*(float)Math.sin(t*41);
        }
        if(t<PULLED)return new Body(out,lean,roll,spin,MIDDLE,1);
        Vec3d home=homeAt(b.pin);
        if(t>=CLOSED)return new Body(home,IN_ROCK+6*kick(t,CLOSED,.1f),0,0,MIDDLE,1);
        // drawn back home with the pieces: faster and faster, a little hump over the way, upright as they come
        float u=Ease.unit(t,PULLED,CLOSED),e=(float)Math.pow(u,1.7),s=Ease.smooth(u,0,1);
        Vec3d p=out.lerp(home,e).add(0,.22*Math.sin(Math.PI*u)*(1-u),0);
        return new Body(p,lean+(IN_ROCK-lean)*s,roll*(1-s),spin*(1-s),MIDDLE,1);
    }
    /** How far they lean back in the rock (degrees about their middle). */
    static final float IN_ROCK=5;
    /** How long the rock that killed them holds together after this client learns of it (seconds), before it falls apart. */
    static final float KILLED_HOLD=.3f;
    /** Sunk in the rock at {@code pin} (where they were pinned), {@code since} seconds after it closed; risen out of it as it crumbles ({@code freed}: NaN not yet). */
    static Body inRock(Vec3d pin,float since,float freed){
        float out=Float.isNaN(freed)?0:smooth((since-freed)/.3f);
        return new Body(homeAt(pin).add(0,SUNK*out,0),IN_ROCK*(1-out),0,0,MIDDLE,1-out);
    }
    static boolean dead(Entity e){return e instanceof LivingEntity l&&l.isDead();}
    /**
     * Where the one struck is shown this frame (null if none: as they really are): through the cutscene, where it puts
     * them; killed by the rock closing round them, in it; once it is over, in the rock until it crumbles and a moment
     * after (they come up out of it); cut short, from where it had them back to where they are.
     */
    public static Body shown(Entity e,float delta){
        var b=struck(e);
        if(b!=null){
            float t=b.age(delta),over=b.over();
            if((b.killed||dead(e))&&!b.cut&&t>=CLOSED){
                // killed as the rock closed round them: in it until it falls apart (KILLED_HOLD after this client learned of
                // it), up out of it as it does
                if(!b.killed)b.killed();
                var body=inRock(b.pin,t-CLOSED,b.crumbles()-CLOSED);
                return body.hold()<=.001f?null:new Body(body.feet().lerp(e.getLerpedPos(delta),1-body.hold()),body.lean(),body.roll(),body.spin(),body.pivot(),body.hold());
            }
            if(t<over)return victim(b,t);
            if(b.cut){
                float k=smooth((t-over)/.25f);if(k>=1)return null;
                var at=victim(b,over);
                return new Body(at.feet().lerp(e.getLerpedPos(delta),k),at.lean()*(1-k),at.roll()*(1-k),at.spin()*(1-k),at.pivot(),1-k);
            }
        }
        var r=rockOf(e);
        if(r!=null){
            float since=r.age(delta);
            var body=inRock(r.at,since,r.crumbled(delta)?r.freed():Float.NaN);
            if(body.hold()<=.001f)return null;
            // up out of it to where they really are as it crumbles (an evasive takes them off at once)
            if(body.hold()<1)body=new Body(body.feet().lerp(e.getLerpedPos(delta),1-body.hold()),body.lean(),body.roll(),body.spin(),body.pivot(),body.hold());
            return body;
        }
        // its word not come yet: held as the cutscene left them, a moment
        if(b!=null&&!b.killed&&!b.cut&&b.age(delta)<b.over()+.6f)return inRock(b.pin,b.age(delta)-CLOSED,Float.NaN);
        return null;
    }
    /**
     * How much farther out toward the camera than usual a number on {@code e} is put this frame (blocks: HitFeedback): out
     * of the rock as it closes round them, back as it crumbles (inside it, its pieces hid the number but for an edge).
     */
    public static double clearance(Entity e,float delta){
        var b=struck(e);
        if(b!=null){
            if(b.killed||dead(e))return 0;
            float t=b.age(delta);
            if(t<b.over())return ROCK_CLEAR*smooth((t-(CLOSED-.4f))/.4f);
            if(b.cut)return 0;
        }
        var r=rockOf(e);
        if(r!=null)return ROCK_CLEAR*(r.crumbled(delta)?1-smooth((r.age(delta)-r.freed())/.3f):1);
        return b!=null&&b.age(delta)<b.over()+.6f?ROCK_CLEAR:0;
    }
    /** How much farther out a number on one in the rock is put (blocks: past its pieces, from in front of them). */
    static final double ROCK_CLEAR=.6;
    /**
     * (2.180.0) Whether the damage number on {@code e} is kept off this frame: on its user's cutscene screen, from the cut to
     * them hanging among the pieces until the cutscene ends (over them as they hang and as the rock closes, it hid their head
     * and face). The rest of its damage, dealt as the rock closes, shows once the camera hands back.
     */
    public static boolean numberHidden(Entity e,float delta){
        var b=struck(e);if(b==null||b.cut||cinematic()!=b)return false;
        // (2.181.0) the clip's shots have none: from its glare (their face close, its own eyes, the burst, their hand)
        float t=b.age(delta);return t>=SURGE&&t<b.over();
    }
    /** How far from where the game has {@code e} this beatdown draws them this frame (null: as they are). */
    public static Vec3d offset(Entity e,float delta){
        var body=shown(e,delta);if(body==null)return null;
        return body.feet().subtract(e.getLerpedPos(delta));
    }
    /** The way the one struck faces (at its user), or null if nothing here has them. */
    public static Float facing(Entity e){
        var b=struck(e);if(b!=null)return b.yaw+180;
        var r=rockOf(e);if(r!=null)return r.yaw+180;
        return null;
    }
    /** A point of the one struck's body as shown: {@code along} blocks out of their front (negative: toward the stand) and {@code up} over their feet, tipped as they lean. */
    static Vec3d point(Beat b,Body v,double along,double up){
        double l=Math.toRadians(v.lean()),q=up-MIDDLE;
        return v.feet().add(0,MIDDLE+q*Math.cos(l)-along*Math.sin(l),0).add(b.f.multiply(along*Math.cos(l)+q*Math.sin(l)));
    }
    static Vec3d head(Beat b,Body v){return point(b,v,0,EYES);}
    static Vec3d chest(Beat b,Body v){return point(b,v,0,CHEST);}
    static Vec3d middle(Beat b,Body v){return point(b,v,0,MIDDLE);}

    // ───────────────────────────── the stand ─────────────────────────────

    /** How far wound up the opening punch is, and how far thrown (landing at LANDS, fastest as it lands). */
    static float wind(float t){return smooth(t/WOUND);}
    static float strike(float t){float u=MathHelper.clamp((t-LOAD)/(LANDS-LOAD),0,1);return (float)Math.pow(u,1.6);}
    /** How far back to its guard the opening punch is (nothing came of it, or it was stopped short). */
    static float back(Beat b,float t){
        float from=Float.isNaN(b.stopped)?HELD:b.stopped,time=Float.isNaN(b.stopped)?GUARDED-HELD:STOPPED;
        return smooth((t-from)/time);
    }
    /**
     * Adds its stances at {@code t} into {@code w}: the opening punch (wound up, thrown, held, its guard again); in the
     * cutscene its guard, its left hand out to seize them (and shove them back against the rock), its right fist drawn
     * back by its head, the great blow, the rush (E's fists), drawn back loaded, the last blow thrown into them and held
     * out as its light catches the pieces, yanked back as it calls them home (R's restoring pull), standing over the rock.
     */
    static void stances(Beat b,float t,float[] w){
        if(!b.scene||t<LANDS+STOP){
            float at=Float.isNaN(b.stopped)?t:Math.min(t,b.stopped);
            float wind=wind(at),strike=strike(at),back=b.scene?0:back(b,t);
            w[GUARD]+=(1-wind)*(1-strike)*(1-back)+back;
            w[DORA_WIND]+=wind*(1-strike)*(1-back);
            w[DORA]+=strike*(1-back);
            return;
        }
        // heard late: from its opening punch as this client drew it when the word came (as far back to its guard as it
        // had gone), over LATE: not with a jump
        float late=b.sceneAt>LANDS+STOP?1-smooth((t-b.sceneAt)/LATE):0;
        if(late>0){
            float[] scene=new float[w.length];scene(b,t,scene);
            for(int i=0;i<w.length;i++)w[i]+=scene[i]*(1-late);
            float gone=back(b,b.sceneAt);w[DORA]+=(1-gone)*late;w[GUARD]+=gone*late;
            return;
        }
        scene(b,t,w);
    }
    /** (How long a cutscene's word heard late takes to take over its stand's stances: seconds.) */
    static final float LATE=.25f;
    /**
     * (2.181.0) Its glare (the clip's first shot, its last half: its big swings are under the rock's shot): from its guard
     * as it surges in, into its "도라!" stance (HERO) before them, crouched over them glaring (swaying: standAlong), its
     * right drawn back by its head as it lunges (DORA_WIND, loaded by COCKED: the clip's wind-up as it cuts to the lunge).
     * {time, stance} each, eased between. (Its fists thrown at them in the glare came at the lens from so close: none.)
     */
    static final float[][] GLARE={{SURGE_FROM,GUARD},{SURGE-.04f,HERO},{COCK,HERO},{COCKED,DORA_WIND}};
    /** (2.181.0) When a fist thrown in its glare is out (the camera jolted by its wind): none now. */
    static final float[] GLARE_THROWS={};
    static void glare(float t,float[] w){
        if(t<=GLARE[0][0]){w[(int)GLARE[0][1]]+=1;return;}
        for(int i=1;i<GLARE.length;i++)if(t<=GLARE[i][0]){
            float s=smooth((t-GLARE[i-1][0])/(GLARE[i][0]-GLARE[i-1][0]));
            w[(int)GLARE[i-1][1]]+=1-s;w[(int)GLARE[i][1]]+=s;return;
        }
        w[(int)GLARE[GLARE.length-1][1]]+=1;
    }
    /** The cutscene's stances at {@code t} (from LANDS+STOP), added into {@code w}. */
    private static void scene(Beat b,float t,float[] w){
        float s;
        // its punch held as it lands, back to its guard
        if(t<SURGE_FROM){s=smooth((t-(LANDS+STOP+.05f))/.4f);w[DORA]+=1-s;w[GUARD]+=s;return;}
        // (2.181.0) surging in at them, glaring down at them, throwing fists at them short, its right drawn back to lunge
        if(t<COCKED){glare(t,w);return;}
        // the great blow, quicker and quicker, fastest as it lands; held as it lands
        if(t<FIRST){s=firstStrike(t);w[DORA_WIND]+=1-s;w[DORA]+=s;return;}
        if(t<DRAW){barrage(b,t,w,1);return;}
        // drawn back, loaded; its last blow, fastest as it lands; held out
        if(t<LOADED){s=Ease.smooth(t,DRAW,LOADED-.04f);barrage(b,DRAW,w,1-s);w[DORA_WIND]+=s;return;}
        if(t<FINAL){s=lastStrike(t);w[DORA_WIND]+=1-s;w[DORA]+=s;return;}
        if(t<GATHER){w[DORA]+=1;return;}
        // the pieces called back: its fist yanked back to its shoulder (as R's restoring pull: fastest as it starts), held
        // as they come; standing over what it did as the rock closes
        float y=1-Ease.unit(t,GATHER,GATHER+YANK);s=1-y*y;float pose=Ease.smooth(t,CLOSED,POSED);
        w[DORA]+=1-s;w[DORA_WIND]+=s*(1-pose);w[HERO]+=pose;
    }
    /** How long its fist takes to yank back as it calls the pieces home (seconds). */
    static final float YANK=.22f;
    /** Whether it shows (its beatdown's stances on it) at {@code t}. */
    static boolean shows(Beat b,float t){return t>=0&&t<=leaves(b)+RETURN+.05f;}
    /** When it starts back to its user's shoulder. */
    static float leaves(Beat b){
        if(!b.scene)return b.over()+LINGER;
        return Float.isNaN(b.ended)?LEAVE:Math.min(LEAVE,b.ended+.05f);
    }
    /** How far round to the front of its user it is (0 at their shoulder, 1 in front). */
    static float engage(Beat b,float t){return StandPunch.burst(t/DiamondRush.RISE)*(1-smooth((t-leaves(b))/RETURN));}
    /** How big its arms are at {@code t}: a little bigger for its punch, as they are as it holds them, bigger for its great blow and through the rush. */
    static float armSize(Beat b,float t){
        float punch=1+(DiamondPunch.ARMS-1)*smooth(t/DiamondRush.RISE);
        if(!b.scene||t<LANDS+STOP)return punch;
        float size=punch+(GRIP_ARMS-punch)*Ease.smooth(t,LANDS+.2f,SURGE+.1f);
        size+=(FIRST_ARMS-GRIP_ARMS)*Ease.smooth(t,COCKED,FIRST);
        size+=(ARMS-FIRST_ARMS)*Ease.smooth(t,BARRAGE_FROM-.02f,BARRAGE_FROM+.12f);
        size+=(FINAL_ARMS-ARMS)*Ease.smooth(t,DRAW,LOADED);
        size+=(1-FINAL_ARMS)*Ease.smooth(t,FINAL+.6f,FINAL+1.1f);
        return size;
    }
    /** How far in front of its user it stands for its opening punch (its fist goes BITE into the first one in its way). */
    static float place(Beat b){
        if(Float.isNaN(b.aim))return AHEAD;
        return (float)MathHelper.clamp(b.aim+BITE-DiamondPunch.fistReach(b.skin),NEAR,FAR);
    }
    /**
     * Where it stands along its way at {@code t} (blocks from its user's feet): where its punch stood until it surges in;
     * holding them by the collar; shoving them back against the rock with them (its hand on them); rearing back for its
     * first great blow if it is too close for its reach, and stepping into it; in the rush's reach as they are pinned;
     * rearing back to load its last blow and stepping into it; then where it stood as it landed.
     */
    static double standAlong(Beat b,float t){
        double held=b.holdAlong(),pinned=b.pinAlong(),opener=place(b);
        if(t<SURGE_FROM)return opener-.12*Ease.smooth(t,LANDS+STOP,LANDS+.5f);
        // (2.181.0) surging in to glare down at them (swaying a little), rearing back as it draws its fist, lunging into
        // its great blow where they stand dazed (it drives them back against the rock)
        double glare=held-GLARE_GAP,sway=.05*Math.sin((t-SURGE)*8.5)*Ease.smooth(t,SURGE-.1f,SURGE+.08f)*(1-Ease.smooth(t,COCK-.08f,COCK+.04f));
        if(t<SURGE)return opener-.12+(glare-(opener-.12))*Ease.smooth(t,SURGE_FROM,SURGE)+sway;
        double strike=held-firstGap(b.skin),cock=Math.min(glare,strike)-STEP_IN;
        if(t<COCK)return glare+sway;
        if(t<COCKED)return glare+(cock-glare)*Ease.smooth(t,COCK,COCKED)+sway;
        if(t<BARRAGE_FROM)return cock+(strike-cock)*Ease.in(t,COCKED,FIRST);
        double rush=pinned-rushGap(b.skin);
        if(t<DRAW)return strike+(rush-strike)*Ease.smooth(t,BARRAGE_FROM,SETTLED);
        // reared back to load, stepping into its last blow so its fist lands BITE into them as it lands
        double last=pinned-finalGap(b.skin),reared=last-STEP_IN;
        if(t<LOADED)return rush+(reared-rush)*Ease.smooth(t,DRAW,LOADED);
        return reared+(last-reared)*Ease.in(t,LOADED,FINAL);
    }
    /**
     * How high its feet float at {@code t} (blocks over its user's feet, over StandPresence.UP): as its punch's; with
     * them as it holds them (its knuckles on their collar), its fists at their chest for its blows and through the rush
     * (them on the ground against the rock); down again once its last blow is done.
     */
    static double standUp(Beat b,float t){
        double usual=DiamondRush.RAISE;
        if(t<SURGE_FROM)return usual;
        double ground=b.pin.y-b.from.y-StandPresence.UP,dazed=b.hold.y-b.from.y-StandPresence.UP;
        // (2.181.0) towering over them as it glares, down to their chest for its great blow
        double glare=dazed+GLARE_LIFT,first=dazed+CHEST-doraUp(b.skin,FIRST_ARMS),rush=ground+CHEST-rushUp(b.skin),last=ground+CHEST-SAG-doraUp(b.skin,FINAL_ARMS);
        double h=usual+(glare-usual)*Ease.smooth(t,SURGE_FROM,SURGE);
        h+=(first-glare)*Ease.smooth(t,COCK,FIRST);
        h+=(rush-first)*Ease.smooth(t,BARRAGE_FROM,SETTLED);
        h+=(last-rush)*Ease.smooth(t,DRAW,LOADED);
        h+=(usual-last)*Ease.smooth(t,FINAL+.6f,FINAL+1.4f);
        return Math.max(usual,h);
    }
    /** Where its feet are in the cutscene at {@code t}. */
    static Vec3d standFeet(Beat b,float t){
        return b.from.add(b.f.multiply(standAlong(b,t))).add(0,StandPresence.UP+standUp(b,t),0);
    }
    static Vec3d standChest(Beat b,float t){return standFeet(b,t).add(0,1.4,0);}
    static Vec3d standHead(Beat b,float t){return standFeet(b,t).add(0,1.78,0);}
    /** How far forward it leans at {@code t} (degrees about its waist): into its great blows, back a little as it loads its last, upright again after. */
    public static float lean(Beat b,float t){
        if(!b.scene)return 0;
        float first=LEAN*Ease.smooth(t,COCKED,FIRST)*(1-Ease.smooth(t,BARRAGE_FROM,SETTLED));
        float rush=4*barrage(t);
        float last=-6*Ease.smooth(t,DRAW,LOADED)*(1-Ease.smooth(t,LOADED,FINAL))+LEAN*Ease.smooth(t,LOADED,FINAL)*(1-Ease.smooth(t,FINAL+.4f,FINAL+.9f));
        return (first+rush+last)*(1-smooth((t-leaves(b))/RETURN));
    }
    /**
     * Beatdown {@code b} this frame on a look that already holds the stand's pose: its stances take over (and give way
     * again as it goes back), its arms grow, and {@code shape} says where it stands. Returns whether it shows.
     */
    static boolean pose(Beat b,float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch){
        float t=b.age(delta);if(!shows(b,t))return false;
        java.util.Arrays.fill(scratch,0);
        stances(b,t,scratch);
        float in=smooth(t/TAKE)*(1-smooth((t-leaves(b))/RETURN));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        float size=armSize(b,t);
        float left=DiamondRush.out(scratch,DiamondRush.LEFT),right=DiamondRush.out(scratch,DiamondRush.RIGHT);
        boolean rush=b.scene&&t>=FISTS_FROM&&t<DRAW+.1f;
        float driveL=rush?DiamondRushHits.drive(0,t-FISTS_FROM,b.seed,DRAW-FISTS_FROM):0;
        float driveR=rush?DiamondRushHits.drive(1,t-FISTS_FROM,b.seed,DRAW-FISTS_FROM):0;
        // (its arms stretch out to their fists from as it comes up out of its lunge: its right arm is out then)
        float stretch=b.scene?DiamondRush.STRETCH*smooth((t-BARRAGE_FROM)/RECOVER)*(1-smooth((t-DRAW)/.1f)):0;
        look.armL=look.armL*(1-in)+size*(1+stretch*left+driveL)*in;
        look.armR=look.armR*(1-in)+size*(1+stretch*right+driveR)*in;
        shape.engage=engage(b,t);shape.yaw=b.yaw;shape.side=0;shape.inward=0;
        float ahead=place(b),raise=DiamondRush.RAISE;
        if(b.scene){
            // from where its punch stood to where the cutscene has it (from when the cutscene's word came: heard late, it
            // takes over from there, not with a jump)
            float k=smooth((t-Math.max(LANDS,b.sceneAt))/.3f);
            ahead+=((float)standAlong(b,t)-ahead)*k;
            raise+=((float)standUp(b,t)-raise)*k;
        }
        shape.ahead=ahead;shape.raise=raise;
        return true;
    }
    /** How much brighter its aura burns at {@code t}: as it winds up its punch, as it surges in, through the rush, loading its last blow, as its light holds the pieces. */
    static float glow(Beat b,float t){
        float open=.5f*wind(t)*(1-smooth((t-LANDS)/.3f));
        if(!b.scene)return open;
        // (the cutscene's own from when its word came: heard late, it comes in from there, not with a jump)
        float heard=smooth((t-b.sceneAt)/.15f);
        return (open+heard*(.35f*Ease.smooth(t,SURGE_FROM,SURGE)*(1-Ease.smooth(t,FIRST,FIRST+.3f))+.7f*FxLib.kick(t,FIRST,.25f)+.5f*barrage(t)
            +.9f*Ease.smooth(t,DRAW,LOADED)*(1-Ease.smooth(t,FINAL,FINAL+.4f))+.6f*Ease.smooth(t,MEND,MEND+.2f)*(1-Ease.smooth(t,CLOSED,CLOSED+.4f))
            +.25f*Ease.smooth(t,CLOSED-.2f,POSED)))*(1-smooth((t-leaves(b))/RETURN));
    }
    /**
     * Afterimage {@code i} of its flying arms through the rush (DiamondRush's ten, pink, each throwing its fists a
     * little behind the body's): its stances and its arms' sizes into {@code into}, and how strongly it shows (0: not).
     */
    static float phantom(Beat b,int i,float delta,CrazyDiamondLook into){
        if(!b.scene||i>=DiamondRush.PHANTOMS.length)return 0;
        float t=b.age(delta);
        float show=smooth((t-FISTS_FROM-.06f)/.1f)*(1-smooth((t-DRAW)/.1f))*DiamondRush.PHANTOMS[i][4]*PHANTOM_SHOW;
        if(show<=0)return 0;
        var w=into.weights;java.util.Arrays.fill(w,0);
        DiamondRush.barrage(t-FISTS_FROM-DiamondRush.PHANTOMS[i][0],b.seed+101*(i+1),w,1);
        float left=DiamondRush.out(w,DiamondRush.LEFT),right=DiamondRush.out(w,DiamondRush.RIGHT);
        into.armL=ARMS*(1+DiamondRush.STRETCH*left);into.armR=ARMS*(1+DiamondRush.STRETCH*right);
        into.showL=smooth(left);into.showR=smooth(right);
        return show;
    }
    /** How strongly its flying arms show (of each one's own): faint, so its body is seen through them (laid over it at full strength they washed it out white). */
    static final float PHANTOM_SHOW=.3f;
    /** How far out from its body its flying arms stand (of the rush's): close by its shoulders, its own arms' many, not a cloud round it. */
    static final float SPREAD=.45f;
    /** Where afterimage {@code i} of its flying arms stands (DiamondRush's, drawn in close to its shoulders). */
    static StandPresence.Body phantomBody(StandPresence.Body body,int i){
        float[] p=DiamondRush.PHANTOMS[i];
        double r=Math.toRadians(body.yaw()),fx=-Math.sin(r),fz=Math.cos(r),right=p[1]*SPREAD;
        return new StandPresence.Body(body.at().add(-fz*right,p[2]*SPREAD,fx*right),body.yaw()+p[3]*SPREAD,body.scale());
    }

    // ───────────────────────────── its user and the one struck's limbs ─────────────────────────────

    static final R6.Pose STAND=R6.pose().rArm(-84,10).lArm(-84,-10);
    /** Its user points at them, the right arm thrust out. */
    static final R6.Pose POINT=R6.pose().rArm(2,6).lArm(-74,-20).head(0,-4,0);
    /** Through the rush: fists clenched at their sides, squared up. */
    static final R6.Pose SQUARED=R6.pose().rArm(-62,24).lArm(-62,-24).head(0,4,0);
    /** Its last blow: the right fist drawn back with the stand's, then thrust out level with it. */
    static final R6.Pose WINDING=R6.pose().rArm(-36,58).lArm(-50,-30).head(0,6,0);
    static final R6.Pose THRUST=R6.pose().rArm(-4,6).lArm(-56,-30).head(0,2,0);
    /** Calling the pieces home with it: the fist yanked back to the shoulder. */
    static final R6.Pose YANKED=R6.pose().rArm(-30,50).lArm(-52,-28).head(0,-2,0);
    /** It is over: the arms let fall, the chin up a little. */
    static final R6.Pose DONE=R6.pose().rArm(-84,8).lArm(-84,-8).head(0,10,0);
    static final Anim USER=Anim.of(
        Anim.k(LANDS+.05,STAND),Anim.k(LANDS+.35,POINT,Anim.Ease.OUT),Anim.k(FIRST-.05,POINT),Anim.k(SLAMMED+.04,SQUARED),
        Anim.k(DRAW,SQUARED),Anim.k(LOADED,WINDING),Anim.k(FINAL+.03,THRUST,Anim.Ease.OUT),Anim.k(GATHER,THRUST),
        Anim.k(GATHER+YANK,YANKED,Anim.Ease.OUT),Anim.k(CLOSED,YANKED),Anim.k(CLOSED+.4,DONE),Anim.k(END,STAND));
    /** Its user's elbows (degrees: their right, their left) at the keys: straight pointing, fists bent up squared, drawn back, straight thrusting, yanked back. */
    static final float[][] USER_ELBOW={{LANDS+.05f,0},{LANDS+.35f,-6},{FIRST-.05f,-6},{SLAMMED+.04f,-72},{DRAW,-72},{LOADED,-110},{FINAL+.03f,-6},{GATHER,-6},{GATHER+YANK,-96},{CLOSED,-96},{CLOSED+.4f,-10},{END,0}};
    static final float[][] USER_LEFT_ELBOW={{FIRST-.05f,0},{SLAMMED+.04f,-72},{DRAW,-72},{FINAL+.03f,-40},{CLOSED+.4f,-8},{END,0}};
    // the one struck
    /** Thrown out by the opening blow, swaying dazed. */
    static final R6.Pose STRUCK=R6.pose().rArm(-26,44).lArm(-26,-44).head(0,-14,0);
    static final R6.Pose DAZED=R6.pose().rArm(-70,16).lArm(-74,-12).head(4,20,5);
    /** (2.181.0) Cowering from the fist drawn back: arms half up before them, the head turned away. */
    static final R6.Pose COWER=R6.pose().rArm(-34,26).lArm(-30,-26).head(-24,6,6);
    /** Doubled over the great blow: arms thrown forward, head forward; hitting the rock: arms flung back against it, head thrown back. */
    static final R6.Pose SHOVED=R6.pose().rArm(-28,30).lArm(-32,-30).head(0,14,0);
    static final R6.Pose BACKED=R6.pose().rArm(-6,86).lArm(-10,-84).head(0,-24,0);
    /** Driven into the rock by its great blow: arms flung flat against it, head back. */
    static final R6.Pose CRUCIFIED=R6.pose().rArm(-14,100).lArm(-14,-100).head(0,-22,0);
    /** Through the rush: arms splayed on the rock. */
    static final R6.Pose RUSHED=R6.pose().rArm(-26,88).lArm(-26,-88).head(0,-8,0);
    /** Sagging against it as it draws back: arms hanging, head dropped. */
    static final R6.Pose LIMP=R6.pose().rArm(-62,22).lArm(-64,-20).head(0,28,0);
    /** The last blow: folded over it, arms and legs flung forward; then thrown back with the pieces, spread out; held in the light. */
    static final R6.Pose BLASTED=R6.pose().rArm(34,22).lArm(36,-20).head(0,30,0).rLeg(-38,10).lLeg(-34,-10);
    static final R6.Pose SPREAD_OUT=R6.pose().rArm(8,78).lArm(4,-82).head(0,-24,0).rLeg(-64,22).lLeg(-70,-20);
    static final R6.Pose CAUGHT=R6.pose().rArm(18,70).lArm(14,-74).head(0,-30,0).rLeg(-70,18).lLeg(-74,-16);
    /** Drawn back home: arms and legs trailing. */
    static final R6.Pose DRAWN=R6.pose().rArm(-50,48).lArm(-54,-46).head(0,-14,0).rLeg(-96,8).lLeg(-100,-8);
    /**
     * In the rock: (2.181.0, the clip's last shot) the right arm thrust up out of its top beside their head, its hand
     * clawing (DiamondHand) and its palm turned to its user; the left down in it, the head thrown back.
     */
    static final R6.Pose ENCASED=R6.pose().rArm(68,70).blade(0,0).lArm(-82,-10).head(0,-24,0);
    static final Anim STRUCK_BODY=Anim.of(
        Anim.k(LANDS,STAND),Anim.k(LANDS+STOP+.08,STRUCK,Anim.Ease.OUT),Anim.k(KNOCKED+.1,DAZED),Anim.k(COCK,DAZED),Anim.k(FIRST-.035,COWER),
        Anim.k(FIRST+.04,SHOVED,Anim.Ease.OUT),Anim.k(SLAMMED+.06,BACKED,Anim.Ease.OUT),Anim.k(SLAMMED+.16,CRUCIFIED),Anim.k(BARRAGE_FROM+.34,RUSHED),
        Anim.k(DRAW,RUSHED),Anim.k(DRAW+.18,LIMP),Anim.k(FINAL-.035,LIMP),Anim.k(FINAL+.04,BLASTED),
        Anim.k(BREAK+.25,SPREAD_OUT),Anim.k(MEND+.1,CAUGHT),Anim.k(PULLED,CAUGHT),Anim.k(PULLED+.35,DRAWN),Anim.k(CLOSED-.2,DRAWN),Anim.k(CLOSED+.06,ENCASED,Anim.Ease.OUT));
    static final float[][] STRUCK_ELBOW={{KNOCKED,0},{COCK,-8},{FIRST-.035f,-56},{FIRST+.04f,-30},{SLAMMED+.06f,-12},{SLAMMED+.16f,-14},{BARRAGE_FROM+.34f,-18},
        {DRAW+.18f,-24},{FINAL+.03f,-8},{BREAK+.25f,-20},{MEND+.1f,-14},{PULLED+.35f,-26},{CLOSED,-4}};
    static final float[][] STRUCK_KNEE={{COCK,0},{FIRST-.035f,8},{FIRST+.04f,14},{SLAMMED+.06f,16},{SLAMMED+.16f,30},{BARRAGE_FROM+.34f,18},{DRAW+.18f,34},{FINAL+.03f,60},
        {BREAK+.25f,36},{MEND+.1f,30},{PULLED+.35f,20},{CLOSED,6}};

    static float keyed(float[][] keys,float t){
        if(t<=keys[0][0])return keys[0][1];
        for(int i=1;i<keys.length;i++)if(t<=keys[i][0])return keys[i-1][1]+(keys[i][1]-keys[i-1][1])*smooth((t-keys[i-1][0])/(keys[i][0]-keys[i-1][0]));
        return keys[keys.length-1][1];
    }
    /** Its user's body at {@code t} on the beatdown's clock: watching the pieces fly and hang, and come home. */
    public static MotionPose user(float t){
        var p=USER.frame(t).joints();
        p.elbow[0]=keyed(USER_ELBOW,t);p.elbow[1]=keyed(USER_LEFT_ELBOW,t);
        // shaking with anger through the rush
        float shake=barrage(t);
        p.joint[MotionPose.RIGHT_ARM][0]+=shake*2.5f*(float)Math.sin(t*53);p.joint[MotionPose.LEFT_ARM][0]+=shake*2.5f*(float)Math.sin(t*49+1);
        float up=Ease.unit(t,BREAK,CLOSED);
        if(up>0&&up<1)p.joint[MotionPose.HEAD][0]-=7*(float)Math.sin(Math.PI*up);
        return p;
    }
    /** The one struck's limbs at {@code t}: jerked as they are slammed back, by each of the rush's fists as it lands, flailing as the rock bursts, trembling in the light, jolted as it closes. */
    public static MotionPose struck(Beat b,float t){
        var p=STRUCK_BODY.frame(t).joints();
        float e=keyed(STRUCK_ELBOW,t),k=keyed(STRUCK_KNEE,t);
        p.elbow[0]=p.elbow[1]=e;p.knee[0]=k;p.knee[1]=k*.85f;
        float jr=0,jl=0,lr=0,ll=0,pitch=0,yaw=0,roll=0;
        // slammed against the rock: arms flung, head snapped back
        float hit=kick(t,SLAMMED,.12f);jr+=26*hit;jl-=24*hit;pitch-=12*hit;
        int n=fists(b,t);
        for(int i=Math.max(0,n-3);i<n;i++){
            float at=fistAt(b,i);boolean heavy=DiamondRushHits.heavy(i,b.seed);
            float j=heavy?1.7f*kick(held(t,at,HEAVY_HOLD),at,.075f):kick(t,at,.06f);int s=b.seed+i*131;
            int side=DiamondRushHits.side(i),h=DiamondRushHits.height(fistStance(b,i));
            jr+=(float)(Ease.hash(s)-.5)*40*j;jl+=(float)(Ease.hash(s+1)-.5)*40*j;
            lr+=(float)(Ease.hash(s+2)-.5)*14*j;ll+=(float)(Ease.hash(s+3)-.5)*14*j;
            float x=(float)Ease.hash(s+4);
            if(h==1){yaw+=side*(14+6*x)*j;pitch-=(6+4*x)*j;roll-=side*(4+3*x)*j;}
            else if(h==0){pitch+=(6+5*x)*j;yaw+=side*5*j;}
            else{pitch+=(11+6*x)*j;yaw+=side*4*j;}
        }
        // flailing as the rock bursts; trembling in the light; jolted as it closes
        float fly=Ease.smooth(t,BREAK,BREAK+.15f)*(1-Ease.smooth(t,MEND,MEND+.15f));
        jr+=fly*16*(float)Math.sin(t*8.7);jl+=fly*16*(float)Math.sin(t*7.9+1.3);lr+=fly*12*(float)Math.sin(t*6.6+.4);ll+=fly*12*(float)Math.sin(t*7.1+2);
        float shiver=Ease.smooth(t,MEND,MEND+.15f)*(1-Ease.smooth(t,PULLED,PULLED+.15f));
        jr+=shiver*3*(float)Math.sin(t*43);jl+=shiver*3*(float)Math.sin(t*39+1);pitch+=shiver*2*(float)Math.sin(t*37);
        float closed=kick(t,CLOSED,.1f);jr+=10*closed;pitch-=8*closed;
        // (2.181.0) their arms kept to the rock while their face is beaten (the clip's: their face snaps, their arms lie)
        float calm=1-FACE_CALM*Ease.smooth(t,FACE1-.06f,FACE1)*(1-Ease.smooth(t,POV_FROM-.06f,POV_FROM));
        jr*=calm;jl*=calm;
        p.joint[MotionPose.RIGHT_ARM][0]+=jr;p.joint[MotionPose.LEFT_ARM][0]+=jl;
        p.joint[MotionPose.RIGHT_LEG][0]+=lr;p.joint[MotionPose.LEFT_LEG][0]+=ll;
        p.joint[MotionPose.HEAD][0]+=pitch;p.joint[MotionPose.HEAD][1]+=yaw;p.joint[MotionPose.HEAD][2]+=roll;
        return p;
    }
    /** How much of their arms' jolts is held off while their face is beaten. */
    static final float FACE_CALM=.65f;
    /** The one struck's limbs held in the rock ({@code since} seconds after it closed, {@code freed} when it crumbled or NaN): its pose, straining against it now and then, eased back to standing as they come out of it. */
    static MotionPose encasedPose(float since,float freed){
        var p=STRUCK_BODY.frame(CLOSED+1).joints();
        p.elbow[0]=p.elbow[1]=-4;p.knee[0]=p.knee[1]=6;
        float strain=(float)Math.max(0,Math.sin(since*2.3))*.6f;
        p.joint[MotionPose.RIGHT_ARM][0]+=4*strain*(float)Math.sin(since*31);p.joint[MotionPose.HEAD][1]+=8*strain*(float)Math.sin(since*1.7);
        if(Float.isNaN(freed))return p;
        float u=smooth((since-freed)/.35f);if(u<=0)return p;
        var stand=STRUCK_BODY.frame(LANDS).joints();
        for(int i=0;i<p.joint.length;i++)for(int j=0;j<3;j++)p.joint[i][j]+=MathHelper.wrapDegrees(stand.joint[i][j]-p.joint[i][j])*u;
        p.elbow[0]*=1-u;p.elbow[1]*=1-u;p.knee[0]*=1-u;p.knee[1]*=1-u;
        return p;
    }
    /**
     * (2.181.0, as 2.178.0's) The hand of the one struck out of the rock this frame (DiamondHand): {how open, how hard it
     * strains, seconds since the rock closed}, or null: bursting open as the rock closes round them, straining now and
     * then, closing as it crumbles.
     */
    static float[] handOut(Entity e,float delta){
        var s=struck(e);float since=Float.NaN,freed=Float.NaN;
        var r=rockOf(e);
        if(r!=null){since=r.age(delta);if(r.crumbled(delta))freed=r.freed();}
        else if(s!=null&&!s.cut){float t=s.age(delta);if(t>=CLOSED-.04f&&t<s.over()+.6f)since=t-CLOSED;}
        if(Float.isNaN(since)||since<-.04f)return null;
        // killed as it closed: open until the rock falls apart
        if(s!=null&&(s.killed||dead(e))&&!s.cut&&r==null)freed=s.crumbles()-CLOSED;
        float open=smooth((since+.04f)/.16f);
        if(!Float.isNaN(freed))open*=1-smooth((since-freed)/.3f);
        if(open<.01f)return null;
        float strain=(float)Math.max(0,Math.sin(since*2.3))*.6f;
        return new float[]{open,strain,since};
    }
    /** The body of {@code player} this frame if a beatdown has them (its user, or the one struck; null if none does). */
    public static MotionPose of(PlayerEntity player,float delta){
        var b=of(player.getUuid());
        if(b!=null&&b.scene){float t=b.age(delta);if(t>=LANDS+.02f&&t<b.over()+.1f)return user(t);}
        return struckOf(player,delta);
    }
    /** The body of {@code e} this frame if a beatdown has them as the one struck, or a rock holds them (null if none does). */
    public static MotionPose struckOf(Entity e,float delta){
        var s=struck(e);
        if(s!=null){
            float t=s.age(delta);
            if((s.killed||dead(e))&&!s.cut&&t>=CLOSED){
                // killed as it closed round them: held so until it falls apart, let go as it does
                float since=t-CLOSED,freed=s.crumbles()-CLOSED;
                return since>freed+.4f?null:encasedPose(since,freed);
            }
            if(t>=LANDS&&t<s.over())return struck(s,t);
            if(s.cut)return null;
        }
        var r=rockOf(e);
        if(r!=null){float since=r.age(delta);return encasedPose(since,r.crumbled(delta)?r.freed():Float.NaN);}
        if(s!=null&&!s.killed&&s.age(delta)<s.over()+.6f)return encasedPose(s.age(delta)-CLOSED,Float.NaN);
        return null;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /** A shot: where the eye is, what it looks at, its lens (degrees). */
    record Shot(Vec3d eye,Vec3d look,double fov){}
    /**
     * (2.181.0) When each shot begins (and the last ends: the cutscene's end), the clip's own (its time plus 0.8 s): the
     * rock mended behind them (2.180.0's, kept); its glare down at them, from their eyes; its lunge, its fists at the
     * lens, from their eyes; their face beaten, four cuts; from its own eyes (its last blow too, the burst over it from
     * FINAL until it is all white: HAND_FROM); their hand out of the rock (under the burst, then the shards from SHARDS).
     */
    static final float HAND_FROM=FINAL+.2f;
    static final float[] CUTS={LANDS,SURGE,LUNGE,FACE1,FACE2,FACE3,FACE4,POV_FROM,HAND_FROM,END};
    static float u(float t,float a,float b){return smooth((t-a)/(b-a));}
    /** The side its camera looks from (blocks of its right: its user's right, its punching arm toward the lens). */
    static final double SIDE=1;
    /** ① The glare's eye (their eyes: how far behind their middle along its way, how high over their feet) and its lens. */
    static final double EYE_IN=.42,GLARE_EYE=1.4,GLARE_FOV=44;
    /** ② The lunge's eye (further back behind their face: its fists coming at the lens stop short of it) and its lens. */
    static final double LUNGE_IN=.3,LUNGE_EYE=1.45,LUNGE_FOV=52;
    /**
     * ③ The face cuts' eyes (the clip's third shot: their face three-quarters on from its user's left, close, so that the
     * stand's fists come in on it from the frame's right; in front of them where the stand is, not drawn in these shots, so
     * that their arm spread on the rock stays behind the lens): {blocks to its user's left of their head, toward the stand, up;
     * where it looks off their head: toward the stand, up; its lens}. Level; from under the chin; from over them; level
     * and more in front, their face and chest (their head not cut by the frame's top).
     */
    static final double[][] FACES={
        {.6,.86,.05,.08,-.05,40},
        {.5,.85,-.45,.05,-.02,42},
        {.48,.88,.5,.06,-.12,44},
        {.5,.92,.04,.08,-.1,50}};
    /**
     * ⑦ The hand shot's eye: off their hand (blocks), its lens, the way it looks from (degrees up, round from their front
     * toward their right: from behind their left, high, looking forward, out and down onto the back of their clawing
     * hand, their head behind and under the frame; the clip's hand in the middle of the frame, half of it).
     */
    static final double HAND_OFF=1.0,HAND_FOV=32,HAND_EL=66,HAND_AZ=240;
    /**
     * The shot at {@code t} (its user's and the one struck's), the clip's shot for shot; what it looks at goes with the
     * bodies (the one struck without each fist's jolt, the stand where it stands).
     * <ol>
     * <li>(2.180.0's) Over its shoulder: they are knocked back and stand dazed, the ground behind them breaking and
     * mended into the rock in its yellow light; it surges in at them.</li>
     * <li>From their own eyes (they are not drawn), up at it glaring down at them, its fists thrown at them short.</li>
     * <li>Further back behind their eyes as it lunges, its great blow and the rush's fists at the lens.</li>
     * <li>Their face beaten, four cuts from its user's left: the stand's fists come in on it from the frame's right.</li>
     * <li>From its own eyes (povShot): the flurry, and its last blow (the burst laid over it: DiamondStage).</li>
     * <li>Over their hand clawing up out of the rock's top, looking down onto it (the shards laid over it at first);
     * closing in a little; then swung round its user back to the gameplay camera ({@link #orbit}).</li>
     * </ol>
     */
    static Shot at(Beat b,float t){
        Vec3d side=b.r.multiply(SIDE);
        if(t<CUTS[1]){
            // over its shoulder (its user's right): its fist with the light in it, the one struck knocked back before it, the
            // ground behind them broken and coming up into the rock; pushing in a little
            float k=u(t,CUTS[0],CUTS[1]);
            double at=standAlong(b,CUTS[0]);
            Vec3d eye=b.from.add(b.f.multiply(at-1.4+.25*k)).add(side.multiply(1.95-.1*k)).add(0,1.75,0);
            Vec3d look=b.hold.lerp(b.wall,.35).add(0,1.2,0);
            return new Shot(eye,look,54-3*k);
        }
        if(t<CUTS[2]){
            // ① their eyes: up at it glaring down at them; easing in a little
            float k=u(t,CUTS[1],CUTS[2]);
            Vec3d eye=b.at(b.hold,EYE_IN-.06*k,GLARE_EYE,0);
            return new Shot(eye,standFeet(b,t).add(0,1.6,0),GLARE_FOV-3*k);
        }
        if(t<CUTS[3]){
            // ② further back as it lunges in, its fists at the lens (the great blow driving them, and the eye, back against
            // the rock); the lens opening
            float k=u(t,CUTS[2],CUTS[3]);
            // thrown back against the rock with them, but eased (not each frame of their slam)
            Vec3d eye=b.at(b.hold.lerp(b.pin,Ease.smooth(t,SLAM_FROM,SLAMMED+.12f)),LUNGE_IN,LUNGE_EYE,0);
            return new Shot(eye,standFeet(b,Math.min(t,FIRST)).add(0,1.5,0),LUNGE_FOV+8*k);
        }
        if(t<CUTS[7]){
            // ③ their face beaten, four cuts: from its user's left, the stand's fists coming in on it from the frame's right
            int c=t<CUTS[4]?0:t<CUTS[5]?1:t<CUTS[6]?2:3;
            float k=u(t,CUTS[3+c],CUTS[4+c]);
            double[] q=FACES[c];
            Vec3d head=head(b,victim(b,t,false));
            // closing in a little through each
            Vec3d eye=head.add(side.multiply(-q[0])).add(b.f.multiply(-q[1])).add(0,q[2],0);
            eye=eye.lerp(head,.06*k);
            return new Shot(eye,head.add(b.f.multiply(-q[3])).add(0,q[4],0),q[5]-2*k);
        }
        // ④ from its own eyes (its last blow too, the burst over it)
        if(t<CUTS[8])return povShot(b,t);
        // ⑦ over their hand clawing up out of the rock's top, in the middle of the frame (the middle of its claw where it is
        // drawn, once it is: DiamondHandFeature), looking down onto its back from behind their left (their head behind and
        // under the frame); closing in
        float k=u(t,SHARDS,END);
        Vec3d hand=drawnHand(b,t);
        double[] q=tunedHand;
        double off=q!=null?q[0]:HAND_OFF,fov=q!=null?q[1]:HAND_FOV,el=q!=null?q[2]:HAND_EL,az=q!=null?q[3]:HAND_AZ;
        return new Shot(hand.add(world(b,R6.dir(el,az)).multiply(off*(1-.12*k))),hand,fov-3*k);
    }
    /**
     * (2.181.0, the shooting tool's "handcam=OFF/FOV/EL/AZ[/AIM]") The hand shot's eye tried so (HAND_OFF, HAND_FOV,
     * HAND_EL, HAND_AZ, and how far from the claw's middle toward its fingers' ends it looks, pixels: DiamondHandFeature)
     * before it goes in; null as it is.
     */
    static volatile double[] tunedHand;
    /**
     * (2.181.0, as 2.178.0's) Where the middle of the one struck's claw is, held up out of the rock's top (ENCASED, they
     * facing its user): blocks to their right, up and to their front off where they are pinned (sunk SUNK in the rock).
     */
    static Vec3d hand(Beat b){return b.pin.add(b.r.multiply(-CLAW_RT)).add(b.f.multiply(-CLAW_FW)).add(0,CLAW_UP-SUNK,0);}
    /** (2.181.0) {@code t} on {@code b}'s clock as seconds of this client's own clock (its ticks: {@link #clientSeconds(float)}). */
    static double clientSeconds(Beat b,float t){return t-(b.serverAge-b.received)/20.0;}
    /** (2.181.0) This client's own clock now (seconds of its ticks and the frame between them). */
    static double clientSeconds(float delta){return (ticks+Math.max(0,Math.min(1,delta)))/20.0;}
    /**
     * (2.181.0) Where the last shot looks: their hand where it was last drawn on this client (DiamondHand.held: smoothed,
     * eased in over its first moments: the frame is white then), else where it should be ({@link #hand}).
     */
    static Vec3d drawnHand(Beat b,float t){
        Vec3d at=hand(b);
        var held=DiamondHand.held(b.victim,clientSeconds(b,t));
        return held==null?at:at.lerp(held.at(),Ease.smooth(held.trust(),0,1));
    }
    static final double CLAW_RT=.46,CLAW_UP=1.90,CLAW_FW=.30;
    /** A way in the one struck's body's own terms (right, up, front: they face its user) in the world's. */
    static Vec3d world(Beat b,R6.Dir d){var n=d.norm();return b.r.multiply(-n.rt()).add(0,n.up(),0).add(b.f.multiply(-n.fw()));}
    /** Whether the shot at {@code t} is from inside the one struck (their own eyes: the glare and the lunge): they are not drawn while it is this client's camera. */
    static boolean inside(float t){return t>=SURGE&&t<FACE1;}
    /** Whether the shot at {@code t} is their hand out of the rock (from under the burst): no one else is in it, its stand neither. */
    static boolean handShot(Beat b,float t){return b.scene&&t>=HAND_FROM&&t<b.over();}

    // ───────────────────────────── (2.181.0) the rush from its own eyes ─────────────────────────────

    /**
     * (2.181.0, user requests: "처음에는 3인칭으로 꽂다가 1인칭으로 패게 그리고 1인칭으로 패는 연출 기존꺼 ㅈㄴ 기괴하니까 아예
     * 새로 만들어서", "팔을 더 작게하고 주먹이 2개 밖에 없잖아 러시 날린다는 느낌으로 엄청 빠르게 많은 주먹이 나가야해
     * 1인칭으로", "화면에서 쏜다는 느낌으로", "다 각도에서 쏘게 바꿔봐", then "이대로 다듬기"; the clip's fourth shot, its
     * time) From POV_FROM until the burst is all white its cutscene's camera is its own eyes: the flurry of its fists shot
     * out of the screen at them pinned to the rock (DiamondFlurry), then its last blow from the bottom of the frame.
     */
    static final float POV_TO=HAND_FROM;
    /**
     * Its eyes: how high over its feet (blocks, as it stands upright in its rush) and how far back of its middle; the
     * lens (degrees).
     */
    static final double POV_UP=1.84,POV_BACK=.04,POV_FOV=70;
    /** Whether its rush is seen from its own eyes at {@code t}. */
    static boolean pov(Beat b,float t){return b.scene&&t>=POV_FROM&&t<POV_TO;}
    /** Whether this client's cutscene camera is its own eyes this frame. */
    static boolean povOnCamera(Beat b,float delta){return b!=null&&onCamera()==b&&pov(b,b.age(delta));}
    /** Where its eyes are at {@code t}: over its feet, leaned as it leans about its waist. */
    static Vec3d eyes(Beat b,float t){
        double l=Math.toRadians(lean(b,t)),w=CrazyDiamondRenderer.WAIST,h=POV_UP-w;
        return standFeet(b,t).add(0,w+h*Math.cos(l),0).add(b.f.multiply(h*Math.sin(l)-POV_BACK));
    }
    /**
     * The shot from its own eyes: at them (their chest), pressing in a little through it, and in further as it loads its
     * last blow and throws it (the clip's: its arms close in on them), smoothly (not with it as it rears back to load: a
     * jerk of the whole frame); held on where they were as its last blow throws them.
     */
    static Shot povShot(Beat b,float t){
        float k=u(t,POV_FROM,DRAW);
        Body v=victim(b,Math.min(t,FINAL-.01f),false);
        double in=.08*k+POV_PRESS*Ease.smooth(t,DRAW,FINAL);
        return new Shot(eyes(b,Math.min(t,DRAW)).add(b.f.multiply(in)),point(b,v,0,1.2),POV_FOV-3*k);
    }
    /** How much further in its eyes press as it loads and throws its last blow (blocks). */
    static final double POV_PRESS=.2;
    /**
     * How much more its fists jolt the camera from its own eyes (each fist's recoil is its own); heavy ones close together
     * jolt it at the most this much (of one). (2.185.0) Harder ("이펙트가 너무 약하고").
     */
    static final float POV_JOLT=2f,POV_HEAVIES=1.3f;
    /** Over its cutscene's screen (CinematicHud): from its own eyes, lines rushing in from the screen's edges at them, a new set every frame of the lines' own clock; a heavy fist's burst of them. */
    public static void overlay(net.minecraft.client.gui.DrawContext c,float delta){
        var b=onCamera();if(b==null)return;
        // (2.181.0) its last blow's burst over everything, broken into shards (DiamondStage)
        DiamondStage.overlay(b,delta);
        float t=b.age(delta);if(!pov(b,t))return;
        float in=Ease.smooth(t,POV_FROM,POV_FROM+.05f)*(1-Ease.smooth(t,FINAL-.08f,FINAL));if(in<=.003f)return;
        var mc=MinecraftClient.getInstance();int w=mc.getWindow().getScaledWidth(),h=mc.getWindow().getScaledHeight();
        float heavy=0;
        for(var x:DiamondFlurry.blows(b,t,4))if(x.heavy())heavy=Math.max(heavy,kick(t,x.at(),.07f));
        lines(c,w,h,t,in,heavy,b.seed);
    }
    /** How often the lines change (a second); how many (a heavy fist's this many more). (2.185.0) More: "이펙트가 너무 약하고". */
    static final float LINES_RATE=24;static final int LINES=46,HEAVY_LINES=30;
    static void lines(net.minecraft.client.gui.DrawContext c,int w,int h,float t,float in,float heavy,int seed){
        int frame=(int)Math.floor(t*LINES_RATE),count=LINES+Math.round(HEAVY_LINES*heavy);
        var m=c.getMatrices();float cx=w*.5f,cy=h*.5f,reach=(float)Math.hypot(cx,cy);
        for(int k=0;k<count;k++){
            int s=seed*17+frame*613+k*41;
            float ang=(float)(Ease.hash(s)*Math.PI*2),inner=reach*(float)(.46+.32*Ease.hash(s+1)-.14*heavy),thick=(float)(1.2+2.8*Ease.hash(s+2));
            boolean pink=Ease.hash(s+3)<.35;int rgb=pink?0xff8fd8:0xffffff;float a=in*(.42f+.3f*(float)Ease.hash(s+4)+.25f*heavy);
            m.push();m.translate(cx,cy,0);m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotation(ang));
            float len=reach*1.05f-inner;
            // tapered toward the middle: three pieces, thinner and fainter inward
            for(int q=0;q<3;q++){
                float x0=inner+len*q/3f,x1=inner+len*(q+1)/3f,th=thick*(.45f+.28f*q);
                c.fill(Math.round(x0),-Math.max(1,Math.round(th*.5f)),Math.round(x1),Math.max(1,Math.round(th*.5f)),argb(rgb,a*(.45f+.28f*q)));
            }
            m.pop();
        }
    }
    static int argb(int rgb,float a){return Math.round(Math.max(0,Math.min(1,a))*255)<<24|(rgb&0xffffff);}

    /** A blow's jolt on the camera: the eye shaken (blocks, to the right and up of the view), its roll (degrees) and the lens closing in (degrees). */
    record Jolt(double right,double up,float roll,double lens){static final Jolt NONE=new Jolt(0,0,0,0);}
    /**
     * The jolts at {@code t}: the opening blow, the grip, the slam against the rock, the great blow (held through its
     * hit-stop), every fist of the rush (a little; a heavy one more, held), the last blow (hardest, held, tipping it a
     * little), the burst, the rock closing (tipping it). The eye moved only, no blow turning it (the user called Gold
     * Experience's dizzying once); only the last blow and the rock closing roll it.
     */
    static Jolt jolt(Beat b,float t){
        float open=kick(t,LANDS,.12f),grip=0,slam=kick(t,SLAMMED,.1f),first=kick(held(t,FIRST,FIRST_STOP),FIRST,.16f),
            last=kick(held(t,FINAL,FINAL_STOP),FINAL,.24f),burst=kick(t,BREAK,.14f),close=kick(t,CLOSED,.16f),rush=0,heavy=0;
        // (2.181.0) its fists thrown at them short as it glares: their wind on the lens
        for(float at:GLARE_THROWS)grip+=.8f*kick(t,at,.09f);
        // (2.181.0) from its own eyes, the flurry's fists, each recoiling into the lens
        if(pov(b,t)){
            // (each of the last four a little; a heavy one of the last two dozen: its kick is still felt after four more have landed)
            int i=0;
            for(var x:DiamondFlurry.blows(b,t,24)){
                if(x.heavy())heavy+=kick(held(t,x.at(),HEAVY_HOLD),x.at(),.07f);else if(i<4)rush+=kick(t,x.at(),.04f);
                i++;
            }
            // (heavy ones close together felt as one harder kick, not piled up)
            rush*=POV_JOLT;heavy=Math.min(heavy,POV_HEAVIES)*POV_JOLT;
        }else{
            int n=fists(b,t);
            for(int k=Math.max(0,n-3);k<n;k++){
                float at=fistAt(b,k);
                if(DiamondRushHits.heavy(k,b.seed))heavy+=kick(held(t,at,HEAVY_HOLD),at,.07f);else rush+=kick(t,at,.045f);
            }
        }
        if(open+grip+slam+first+last+burst+close+rush+heavy<.001f)return Jolt.NONE;
        double ph=t*71;
        double right=.06*open*Math.cos(ph)+.02*grip*Math.cos(ph*1.4)+.07*slam*Math.cos(ph*1.2)+.1*first*Math.cos(ph*.95)+.012*rush*Math.cos(ph*1.7)+.034*heavy*Math.cos(ph*1.3)
            +.16*last*Math.cos(ph*.9)+.09*burst*Math.cos(ph*1.1)+.08*close*Math.cos(ph*1.05);
        double up=.035*open*Math.sin(ph*1.2)+.02*grip*Math.sin(ph*1.6)+.05*slam*Math.sin(ph*1.3)+.07*first*Math.sin(ph*1.05)+.01*rush*Math.sin(ph*1.9)+.026*heavy*Math.sin(ph)
            +.12*last*Math.sin(ph*1.15)+.07*burst*Math.sin(ph*.95)+.1*close*Math.sin(ph*.85);
        float roll=2.6f*last*(float)Math.sin(ph*.6)+1.6f*close*(float)Math.sin(ph*.7);
        double lens=4*open+1.2*grip+2.5*slam+5*first+.5*rush+1.6*heavy+7*last+3*burst+4*close;
        return new Jolt(right,up,roll,lens);
    }
    /** A heavy fist's hit-stop: its recoil held at its height this long (seconds) before it eases off. */
    static final float HEAVY_HOLD=.05f;
    /** The time {@code t} as a kick landing at {@code at} sees it, held {@code hold} at its height (just after it lands). */
    static float held(float t,float at,float hold){
        float peak=at+.015f;
        if(t<peak)return t;
        return t<peak+hold?peak:t-hold;
    }
    /** The camera of its user and of the one struck this frame (its shots, every big blow jolting it), coming back to the gameplay camera over HANDBACK. Kept out of the walls. */
    public static CinematicDirector.Pose camera(Vec3d vanilla,float yaw,float pitch,float delta){
        var b=cinematic();if(b==null)return null;
        float t=b.age(delta),at=Math.min(t,b.over());
        var shot=at(b,at);var jolt=jolt(b,at);
        var mc=MinecraftClient.getInstance();
        Vec3d eye=StandBeatdown.clear(mc,shot.look(),shot.eye());
        Vec3d d=shot.look().subtract(eye);if(d.lengthSquared()<1e-6)d=b.f;d=d.normalize();
        float sy=(float)Math.toDegrees(Math.atan2(-d.x,d.z)),sp=(float)-Math.toDegrees(Math.asin(MathHelper.clamp(d.y,-1,1)));
        if(jolt!=Jolt.NONE){
            Vec3d right=d.crossProduct(new Vec3d(0,1,0));right=right.lengthSquared()<1e-6?b.r:right.normalize();
            Vec3d up=right.crossProduct(d);
            eye=eye.add(right.multiply(jolt.right())).add(up.multiply(jolt.up()));
        }
        float k=handback(b,t);
        if(k<=0){shotEye=eye;return new CinematicDirector.Pose(eye,sy,sp,jolt.roll());}
        shotEye=mc.player==null?eye.lerp(vanilla,k):orbit(eye,vanilla,k,mc.player.getLerpedPos(delta));
        return new CinematicDirector.Pose(shotEye,sy+MathHelper.wrapDegrees(yaw-sy)*k,sp+(pitch-sp)*k,jolt.roll()*(1-k));
    }
    /**
     * From {@code a} to {@code b} at {@code k} (0 to 1), swung round the upright line through {@code pivot} (the local
     * player, whom the gameplay camera is round): its way round and its distance out going over together, not straight
     * through what stands by them (its stand at its user's side: straight, the camera went through it as it came back);
     * straight if either is right over them.
     */
    static Vec3d orbit(Vec3d a,Vec3d b,float k,Vec3d pivot){
        double ax=a.x-pivot.x,az=a.z-pivot.z,bx=b.x-pivot.x,bz=b.z-pivot.z,ra=Math.hypot(ax,az),rb=Math.hypot(bx,bz);
        if(ra<ORBIT_MIN||rb<ORBIT_MIN)return a.lerp(b,k);
        double ta=Math.atan2(az,ax),turn=Math.toRadians(MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(bz,bx)-ta)));
        double th=ta+turn*k,rr=ra+(rb-ra)*k;
        return new Vec3d(pivot.x+Math.cos(th)*rr,a.y+(b.y-a.y)*k,pivot.z+Math.sin(th)*rr);
    }
    /** How far out from the local player both ends of the camera's way back must be for it to swing round them (blocks). */
    static final double ORBIT_MIN=.5;
    /** Where this client's cutscene camera was put last (to tell that the camera really is there: hidden). */
    private static Vec3d shotEye;
    /** The cutscene this client's camera really shows now (its shot's eye where the camera is), or null. */
    static Beat onCamera(){
        var b=cinematic();if(b==null||shotEye==null)return null;
        var mc=MinecraftClient.getInstance();
        if(mc.gameRenderer.getCamera().getPos().squaredDistanceTo(shotEye)>.05*.05)return null;
        return b;
    }
    /**
     * Whether {@code e} is not drawn this frame, its cutscene on this client's camera: one the eye is within (never one
     * of the two or its stand, the shots keep clear of them), and (2.181.0) everyone but the one struck through its
     * painted shots (only they and its stand are in them: DiamondStage).
     */
    public static boolean hidden(Entity e){
        var b=onCamera();if(b==null)return false;
        var mc=MinecraftClient.getInstance();
        if(e.getBoundingBox().expand(.1).contains(mc.gameRenderer.getCamera().getPos()))return true;
        float t=b.age(mc.getTickDelta());
        // (2.181.0) the one struck: not from their own eyes (the glare, the lunge); everyone else: not in its painted shots
        // nor in the one of their hand out of the rock
        if(b.victim==e.getId()&&b.victimId!=null&&b.victimId.equals(e.getUuid()))return inside(t);
        return painted(b,t)||handShot(b,t);
    }
    /**
     * (2.181.0, user requests: "이제 여기서 초기처럼 배경을 넣고", then with the clip "그냥 컷씬 전체를 이거랑 똑같이 만들면
     * 안되나?") Whether the shot at {@code t} paints its own backdrop, the clip's (the world not drawn: DiamondStage): from
     * its lunge until the burst over everything is whole. (2.185.0, the user: "처음 노려볼때는 실제 배경으로 해") Its
     * glare (from SURGE) is in the world itself, not painted (2.181.0 to 2.185.0's first build painted it from SURGE).
     */
    static boolean painted(Beat b,float t){return b.scene&&t>=LUNGE&&t<Math.min(HAND_FROM,b.over());}
    /**
     * (2.181.0) Whether {@code b}'s stand is not drawn on this client's camera this frame: in the shots of their face
     * beaten (the clip's: no fist to be seen, only their light: DiamondBeatdownFx.faceSmear) and of their hand out of the rock.
     */
    static boolean standHidden(Beat b,float delta){
        if(b==null||onCamera()!=b)return false;
        float t=b.age(delta);return handShot(b,t)||faceShot(b,t);
    }
    /** (2.181.0) Whether the shot at {@code t} is of their face beaten (the clip's third). */
    static boolean faceShot(Beat b,float t){return b.scene&&t>=FACE1&&t<POV_FROM&&!(b.cut&&!Float.isNaN(b.ended)&&t>=b.ended);}
    /** The lens this client's cutscene camera has this frame (degrees: its shot's, closed in by its jolts). */
    static double lens(Beat b,float delta){float at=Math.min(b.age(delta),b.over());return at(b,at).fov()-jolt(b,at).lens();}
    static float handback(Beat b,float t){return smooth((t-b.over())/HANDBACK);}
    public static double fov(double vanilla,float delta){
        var b=cinematic();if(b==null)return vanilla;
        float t=b.age(delta),at=Math.min(t,b.over());
        double fov=at(b,at).fov()-jolt(b,at).lens();
        return fov+(vanilla-fov)*handback(b,t);
    }
    public static float roll(float delta){
        var b=cinematic();if(b==null)return 0;
        float t=b.age(delta),at=Math.min(t,b.over());
        return jolt(b,at).roll()*(1-handback(b,t));
    }
    /** For the capture tools: this player's beatdown ("age,scene,ended,cut,landed,met,broke,stopped,killed"), or null. */
    public static String describe(PlayerEntity p,float delta){
        var b=BEATS.get(p.getUuid());if(b==null)return null;
        float t=b.age(delta);
        return String.format(java.util.Locale.ROOT,"%.3f,%d,%d,%d,%d,%d,%d,%d,%d",t,b.scene?1:0,Float.isNaN(b.ended)?0:1,b.cut?1:0,b.landed()?1:0,b.met,b.broke?1:0,Float.isNaN(b.stopped)?0:1,b.killed?1:0);
    }
    /** For the capture tools: the rock round {@code e} as this client knows it ("since,freed,encased": seconds since it closed, when it crumbles; "scene" in the cutscene; "none"). */
    public static String rockDescribe(Entity e,float delta){
        var r=rockOf(e);
        if(r!=null)return String.format(java.util.Locale.ROOT,"%.2f,%.2f,%d",r.age(delta),r.freed(),encased(e)?1:0);
        var b=struck(e);
        if(b!=null&&b.age(delta)>=CLOSED&&b.age(delta)<b.over()+.6f)return "scene";
        return "none";
    }

    // ───────────────────────────── the key ─────────────────────────────

    /** Whether the server takes this G (one of 2.176.0's says so, CrazyDiamondBeatdown.ENGINE) through the engine's input. */
    static boolean engine(){
        return dev.sangwoo.celestialfall.client.engine.EngineClient.canEngine()&&ClientPlayNetworking.canSend(CrazyDiamondBeatdown.ENGINE);
    }
    /** G for Crazy Diamond's user on the map: the beatdown, if the stand is out. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=GLFW.GLFW_KEY_G||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldG)return false;heldG=false;return true;}
        if(heldG)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.crazyDiamond(mc.player))return false;
        heldG=true;
        if(DiamondPresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            BotandCamera.prepareInteraction();
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            dev.sangwoo.celestialfall.client.engine.EngineClient.skill(PREDICTION,dev.sangwoo.celestialfall.engine.SkillKeys.G,0,null,predict(mc));
        }
        return true;
    }
    /**
     * G pressed here: the local player's glow begins at once if the beatdown may be begun as far as this client knows
     * (the stand out, its user free and none of its stand's other skills on, ready again: the cooldown's edge left to the
     * server). What it did.
     */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();var old=BEATS.get(pl.getUuid());
        boolean free=StandManager.crazyDiamond(pl)&&DiamondPresence.out(pl)&&dev.sangwoo.celestialfall.client.engine.EngineClient.free()
            &&(!dev.sangwoo.celestialfall.client.engine.EngineClient.attacking()||DiamondCombo.mine(mc))&&!StandRush.localRushing()&&!DiamondPunch.localPunching()
            &&!DiamondPunch.localRestoring()&&!DiamondBlood.localBusy()&&glowAt==Long.MIN_VALUE&&(old==null||!old.scene||old.ended())&&!localOpening();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
                DiamondCombo.yieldTo(now);
            dev.sangwoo.celestialfall.client.CutsceneFlash.predict(pl.getUuid());
            glowAt=now;glowPrior=old==null?0:old.ready;
        }
        return did;
    }
    /** The local player's glow predicted here is over (begun at {@code at}): the opening punch is thrown now, the way they face. */
    private static void throwHere(MinecraftClient mc,long at,long now){
        var pl=mc.player;if(pl==null||!pl.isAlive()||!DiamondPresence.out(pl))return;
        float yaw=MathHelper.wrapDegrees(pl.getYaw());UUID id=pl.getUuid();
        var old=BEATS.get(id);if(old!=null)old.opener.cut();
        var beat=new Beat(id,now,0,yaw,GoldCasts.aim(mc,yaw,false));
        beat.here=true;beat.pressedAt=at;beat.prior=glowPrior;beat.ready=glowPrior;
        BEATS.put(id,beat);opened(beat);
    }
    /** A beatdown predicted here that the server never began ({@code start} its press's tick here): its glow fades, its punch thrown here stops short, its cooldown as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        UUID id=mc.player.getUuid();
        if(glowAt==start){glowAt=Long.MIN_VALUE;dev.sangwoo.celestialfall.client.CutsceneFlash.unpredict(id);return;}
        var beat=BEATS.get(id);
        if(beat==null||!beat.here||beat.pressedAt!=start||beat.serverStart!=Long.MIN_VALUE||beat.scene)return;
        stop(beat);beat.ready=beat.prior;
    }
    /** Whether the local player's G holds them now as far as this client knows (the server's CrazyDiamondBeatdown.opening, and its glow). */
    public static boolean localOpening(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        if(glowAt!=Long.MIN_VALUE)return true;
        var b=BEATS.get(mc.player.getUuid());
        return b!=null&&!b.scene&&Float.isNaN(b.stopped)&&b.age(0)<CrazyDiamondRules.BEAT_OPENER_LENGTH/20f;
    }
    /** For the checks: this player's beatdown as drawn here or not and its prediction's counters. */
    public static String predictedDescribe(UUID id){
        var mc=MinecraftClient.getInstance();var b=BEATS.get(id);
        String what=mc.player!=null&&mc.player.getUuid().equals(id)&&glowAt!=Long.MIN_VALUE?"glow@"+glowAt
            :b==null?"none":String.format(java.util.Locale.ROOT,(b.here?(b.serverStart!=Long.MIN_VALUE?"bound":"here"):"word")+(b.scene?"-scene":"")+"@%.2f",b.age(0));
        return what+"["+GoldCasts.counters(PREDICTION)+"]";
    }
}
