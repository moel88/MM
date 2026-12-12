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
 * Crazy Diamond's G, its beatdown, as this client draws it. (2.179.0, user request: "소리만 이용하고 비트다운을 새로 만드는
 * 방법도 있어 여전히 너가 만든건 기괴해", the last blow sending them flying to crash into the ground: "날아가 처박힘", the rush
 * shot from outside, its whole body in the frame: "바깥에서만", and "진짜 찰지고 멋있게 만들어야함 비트다운으로 처형한다는
 * 느낌으로 대충 만들지말고". Only the user's clip's sound is kept: every shot and every motion is made here anew, in the
 * world as it is.) The server says when its opening punch begins, whether anything came of it, when the cutscene starts
 * (its user, the one struck, where everyone is: where they are held, how high the rush holds them up, how far it drives
 * them, where they come down and how high they may fly) and ends (CrazyDiamondBeatdown); everything between is drawn
 * from the beatdown's own clock (seconds from the punch's start), every part of it on the clip's sound.
 * <p>
 * An execution: its opening punch ("도라!", R's recording) knocks them back, dazed. It surges in, seizes them by the collar
 * and yanks them off their feet (the sound's first cracks), draws its right fist back by its head, and drives it into
 * them: the great blow the sound breaks on, held a moment as it lands, them hurled back into the air. The rush holds them
 * up there, every fist jerking them, driven back along the line. It draws back, loads its last blow with light and drives
 * it into them: the screen flashes, they are held on its fist a moment, then sent flying, turning over, the whine of the
 * sound rising with them, and crash into the ground on its boom, bounce, slide, lie still; get up (or not). It stands
 * over what it did, and goes back to its user.
 * <p>
 * Its camera, shot by shot (StandBeatdownCamera's way: each a steady eye moving slowly, shaken only by the blows, never
 * turned or tipped by them but the last two; none so close a body fills it): the impact from the side; low from the
 * side as it seizes them and draws back; the rush wide, its whole body in, three-quarters from in front of it; side on
 * as it drives them back; its face three-quarters on from a little over it, past their shoulder; low from the side
 * as it loads and lands its last blow; from over its shoulder as they fly away; low beyond where they come down, them
 * crashing in toward the lens; from beyond them as they lie, back at it and its user. DiamondBeatdownFx draws its light.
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
    /** The clip's sound begins (its 0.9 s: the end of the line before it left out). */
    static final float SOUND=CrazyDiamondRules.BEAT_SOUND/20f;
    /**
     * On the sound's first cracks: it surges in at them, seizes their collar with its left hand, yanks them up off their
     * feet, draws its right fist back by its head (from COCK, loaded by COCKED).
     */
    static final float SURGE=1.71f,GRAB=2.01f,YANK=2.08f,COCK=2.14f,COCKED=2.3f;
    /** Flung off its hand into its great blow's reach: from, settled there by (just before its fist lands in them). */
    static final float SHOVE=COCKED-.04f,SHOVED=CrazyDiamondRules.BEAT_RUSH_FIRST/20f-.02f;
    /** Its first great blow lands (the sound breaks on it; the server's first blow of the rush), held a moment (its hit-stop). */
    static final float FIRST=CrazyDiamondRules.BEAT_RUSH_FIRST/20f,FIRST_STOP=.06f;
    /**
     * Off its great blow's hit-stop from here: it comes up out of its lunge into the rush's stance over RECOVER (its body
     * back over its feet, its right fist still out at them), and from FISTS_FROM the rush's fists (each snaps out and
     * stops dead as it lands: DiamondRushHits) until it draws back. (Straight out of the lunge into the first fist its
     * body came back half a block within three frames.)
     */
    static final float BARRAGE_FROM=FIRST+FIRST_STOP,RECOVER=.12f,FISTS_FROM=BARRAGE_FROM+RECOVER,FOLLOWED=BARRAGE_FROM+.6f;
    /** Knocked on by its first blow: in the rush's reach and held up there by SETTLED. */
    static final float SETTLED=BARRAGE_FROM+.32f;
    /** It draws back for its last blow (the rush's fists end), loaded by LOADED, thrown over its last STRIKE seconds, landing at FINAL. */
    static final float DRAW=6.68f,LOADED=6.85f,FINAL=CrazyDiamondRules.BEAT_FINAL/20f,STRIKE=FINAL-LOADED;
    /** The last blow holds them on its fist this long (its hit-stop): they are sent flying from LAUNCH. */
    static final float FINAL_STOP=.14f,LAUNCH=FINAL+FINAL_STOP;
    /** They crash into the ground (the sound's boom), bounce and come down again, slide to a stop, lie still, get up from GETUP. */
    static final float CRASH=8.62f,BOUNCED=8.84f,STILL=9.08f,GETUP=9.3f;
    /** Where the server puts them (where they are shown already), and the cutscene's end. */
    static final float LAND=CrazyDiamondRules.BEAT_LAND/20f,END=CrazyDiamondRules.BEAT_END/20f,STOOD=END;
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
    /** How far it yanks them in toward it as it seizes them, and how high it lifts them off their feet (at most: the rush lifts them as high as there is room). */
    static final double YANK_IN=.12,DANGLE=.45;
    /** Its knuckles in front of their middle as it holds their collar; the front of them from their middle; how far into them a fist goes as it lands. */
    static final double KNUCKLE_IN=.16,SURFACE=.3,BITE=.15;
    /** How far it steps in to each great blow (blocks). */
    static final double STEP_IN=.14;
    /** How far they slide on along the ground once they crash (blocks, at most a quarter of their flight). */
    static final double SKID=1.1;
    /** How big its arms are as it holds them, for its first blow, through the rush, for its last blow. */
    static final float GRIP_ARMS=1f,FIRST_ARMS=1.08f,ARMS=DiamondRush.ARMS,FINAL_ARMS=1.15f;
    /** How far in front of its user it stands for its opening punch with no one in its way, and no nearer or further than. */
    static final float AHEAD=1.05f,NEAR=.75f,FAR=2.1f;
    /** How far forward it leans into its great blows (degrees about its waist). */
    static final float LEAN=12;
    /** Its stances (CrazyDiamondStance). */
    static final int GUARD=CrazyDiamondStance.GUARD,HERO=CrazyDiamondStance.HERO,DORA_WIND=CrazyDiamondStance.DORA_WIND,DORA=CrazyDiamondStance.DORA,
        GRIP=CrazyDiamondStance.GRAB,GRIP_COCK=CrazyDiamondStance.GRAB_COCK,RUSH_L=CrazyDiamondStance.RUSH_L,RUSH_R=CrazyDiamondStance.RUSH_R;

    /** A beatdown as this client heard of it: its opening punch, and the cutscene if one came of it. */
    public static final class Beat {
        public final UUID user;public final long start;final long serverAge,received;public final float yaw,aim;final int seed;
        /** Its way and its right (its user's facing). */
        public final Vec3d f,r;
        /** The punch stopped short (its clock then; NaN: not), landed (NaN: not yet), whom it met (-1 no one) and whether it broke their guard. */
        float stopped=Float.NaN,landedAt=Float.NaN;int met=-1;boolean broke;
        /**
         * The cutscene, once it started: the one struck, where everyone is (its user, the one struck as it began, where they
         * are held), how high the rush holds them up and how far it drives them, where they come down and how high they may
         * fly, its damage.
         */
        boolean scene;public int victim=-1;public UUID victimId;public Vec3d from,victimFrom,hold,land;public double drift,lift,arc;public float damage;
        /** The clock when the cutscene was heard of (its stances take over from the punch's from then). */
        float sceneAt;
        /** When it ended (seconds; NaN while it runs), whether it was cut short, whether they were killed (the server's word, or seen here). */
        float ended=Float.NaN;boolean cut,killed;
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
            this.user=user;this.start=start;this.serverAge=serverAge;received=ticks;this.yaw=yaw;this.aim=aim;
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
        /** How far along its way where they are held is from its user (blocks). */
        double holdAlong(){return hold.subtract(from).dotProduct(f);}
    }
    private static final Map<UUID,Beat> BEATS=new HashMap<>();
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
     * left out, tools/stand/cut_diamond_beatdown.py): its cracks as it seizes them, the great blow, "도라라라…" through the
     * rush, the last shout and the whine rising as they fly, the boom as they crash.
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
            int victim=b.readInt();UUID victimId=b.readUuid();
            Vec3d from=vec(b),victimFrom=vec(b),hold=vec(b);double drift=b.readDouble(),lift=b.readDouble(),arc=b.readDouble();Vec3d land=vec(b);
            float damage=b.readFloat();boolean cut=b.readBoolean(),killed=b.readBoolean();
            if(!Double.isFinite(drift)||!Double.isFinite(lift)||!Double.isFinite(arc)||!finite(from)||!finite(victimFrom)||!finite(hold)||!finite(land)
                ||drift<0||drift>CrazyDiamondRules.BEAT_DRIFT+.01||lift<0||lift>CrazyDiamondRules.BEAT_LIFT+.01||arc<0||arc>CrazyDiamondRules.BEAT_ARC+.01
                ||land.distanceTo(hold)>CrazyDiamondRules.BEAT_FLY+CrazyDiamondRules.BEAT_DRIFT+30||now<start||now-start>CrazyDiamondRules.BEAT_END+200)return;
            mc.execute(()->{
                if(!heard(mc,dim))return;
                if(type==CrazyDiamondBeatdown.START){
                    var beat=BEATS.get(user);
                    // the cutscene is the server's: one whose punch was drawn here is drawn from its word, as for anyone
                    if(beat==null||!beat.is(start)||beat.here){
                        // (where its punch stood: the one thrown here aimed as this one did, so the stand does not jump as it takes over)
                        var old=beat;beat=new Beat(user,start,now-start,yaw,old!=null&&old.is(start)?old.aim:Float.NaN);BEATS.put(user,beat);
                        // its opening shout goes on (it came with the punch's word, or was thrown here)
                        if(old!=null&&old.is(start))beat.opener.played.or(old.opener.played);
                    }
                    beat.victim=victim;beat.victimId=victimId;beat.from=from;beat.victimFrom=victimFrom;beat.hold=hold;
                    beat.drift=drift;beat.lift=lift;beat.arc=arc;beat.land=land;beat.damage=damage;
                    beat.scene=true;beat.sceneAt=Math.max(LANDS,beat.age(0));beat.landedAt=LANDS;beat.met=victim;
                    if(mc.player!=null&&(mc.player.getUuid().equals(user)||mc.player.getUuid().equals(victimId)))dev.sangwoo.celestialfall.client.integration.CinematicsBridge.nativeCutscene();
                }else{
                    var beat=BEATS.get(user);
                    if(beat!=null&&beat.scene&&Float.isNaN(beat.ended)){beat.ended=beat.age(0);beat.cut=cut;beat.killed|=killed;beat.ready=ready;if(cut)beat.sounds.cut();}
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
                beat=new Beat(user,start,now-start,yaw,aim);beat.ready=ready;BEATS.put(user,beat);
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
    /** Stopped short now: back to its guard, its shout fading. */
    private static void stop(Beat b){if(Float.isNaN(b.stopped))b.stopped=Math.max(0,b.age(0));if(b.age(0)<LANDS)b.opener.cut();}
    /** Whether {@code b} is an opening punch thrown here as its glow ended whose word (OPEN) has not come yet. */
    private static boolean awaited(Beat b){return b!=null&&b.here&&b.serverStart==Long.MIN_VALUE&&!b.scene&&b.age(0)<CrazyDiamondRules.BEAT_OPENER_LENGTH/20f;}
    static void clear(){
        var mc=MinecraftClient.getInstance();
        for(var b:BEATS.values()){b.opener.stop(mc);b.sounds.stop(mc);}
        BEATS.clear();world=null;glowAt=Long.MIN_VALUE;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null||!MapClient.enabled()){if(!BEATS.isEmpty()||world!=null)clear();return;}
        if(world!=mc.world){clear();world=mc.world;}
        if(mc.isPaused())return;
        ticks++;
        long now=mc.world.getTime();
        // the local player's predicted glow is over: its opening punch is thrown here now, the way they face
        if(glowAt!=Long.MIN_VALUE&&now>=glowAt+dev.sangwoo.celestialfall.combat.CutsceneGlow.TICKS){long at=glowAt;glowAt=Long.MIN_VALUE;throwHere(mc,at,now);}
        for(var b:BEATS.values()){
            float t=b.age(0);
            // its sounds: loud for its user and the one struck, fading out to 40 blocks for those near (where it is, where they come down)
            var user=mc.world.getPlayerByUuid(b.user);
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(b.user)||b.victimId!=null&&mc.player.getUuid().equals(b.victimId));
            if(Float.isNaN(b.stopped)||b.stopped>=LANDS)b.opener.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos()));
            if(b.scene&&(Float.isNaN(b.ended)||!b.cut))b.sounds.tick(mc,t,GoldSounds.volume(mc,ours,b.from,b.land));
            // the crash killed them (seen here as they come down: they lie where they came down)
            if(b.scene&&!b.killed&&t>=CRASH&&t<END+1&&mc.world.getEntityById(b.victim) instanceof LivingEntity l&&l.isDead())b.killed=true;
        }
        // one long over is let go once its cooldown is told and past (CooldownHud reads it from here)
        BEATS.values().removeIf(b->b.age(0)>b.over()+3f&&now>=b.ready);
    }

    // ───────────────────────────── who is in one ─────────────────────────────

    static java.util.Collection<Beat> all(){return BEATS.values();}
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
    /** Whether this one is held where they are now (by a cutscene). */
    public static boolean holds(Entity e){return MapClient.enabled()&&running(e)!=null;}
    /** The cutscene the one struck is in, while it shows them (into the moments after it). */
    static Beat struck(Entity e){
        if(BEATS.isEmpty())return null;
        for(var b:BEATS.values())if(b.scene&&b.victim==e.getId()&&b.victimId.equals(e.getUuid())){float t=b.age(0);if(t>=LANDS-.05f&&t<=b.over()+2.5f)return b;}
        return null;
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
    /** Whether the one struck shows none of the red of being hurt this frame: through the beating (every blow would keep them red), until they crash. */
    public static boolean unhurt(Entity e){
        var b=struck(e);if(b==null)return false;
        float t=b.age(MinecraftClient.getInstance().getTickDelta());return t>=LANDS&&t<CRASH;
    }
    /** How white the one struck flashes this frame (0 to 1): the opening punch, its first great blow, each heavy fist of the rush, the last blow, the crash. */
    public static float flash(Entity e,float delta){
        var b=struck(e);if(b==null)return 0;
        float t=b.age(delta);if(t<LANDS-.05f||t>CRASH+.4f||b.cut&&!Float.isNaN(b.ended)&&t>b.ended)return 0;
        float w=.7f*FxLib.kick(t,LANDS,.07f)+.55f*FxLib.kick(held(t,FIRST,FIRST_STOP),FIRST,.06f)+.8f*FxLib.kick(held(t,FINAL,FINAL_STOP),FINAL,.1f)+.35f*FxLib.kick(t,CRASH,.07f);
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
    static double gripGap(){return DiamondRush.grown(GRIP,0,GRIP_ARMS)[0]+KNUCKLE_IN;}
    /** The gap as its first great blow lands in them (its right fist BITE into their front). */
    static double firstGap(){return DiamondRush.grown(DORA,1,FIRST_ARMS)[0]+SURFACE-BITE;}
    /** The gap through the rush (its fists BITE into their front at full stretch). */
    static double rushGap(){return DiamondRush.fistReach()+SURFACE-BITE;}
    /** The gap as its last blow lands in them. */
    static double finalGap(){return DiamondRush.grown(DORA,1,FINAL_ARMS)[0]+SURFACE-BITE;}
    /** How high over its feet each of its holds is (blocks): its left knuckles on their collar, its great blow's fist, the rush's middle fist. */
    static double gripUp(){return DiamondRush.grown(GRIP,0,GRIP_ARMS)[2];}
    static double doraUp(float size){return DiamondRush.grown(DORA,1,size)[2];}
    static double rushUp(){return .5*(DiamondRush.grown(RUSH_L,0,ARMS)[2]+DiamondRush.grown(RUSH_R,1,ARMS)[2]);}
    /** How far through its first great blow it is (0 cocked, 1 landed): quicker and quicker, fastest as it lands. */
    static float firstStrike(float t){return (float)Math.pow(Ease.unit(t,COCKED,FIRST),1.6);}
    /** How far through its last blow it is (0 loaded, 1 landed): the same. */
    static float lastStrike(float t){return (float)Math.pow(Ease.unit(t,LOADED,FINAL),1.6);}
    /**
     * Where the stand stands as it holds them (along its way from where they are held: blocks), as it rears back with them
     * for its first blow when there is no room behind them for its reach, and as that blow lands.
     */
    static double gripStand(Beat b){return -YANK_IN-gripGap();}
    static double strikeStand(Beat b){return Math.min(gripStand(b)+STEP_IN,b.drift-firstGap());}
    static double cockStand(Beat b){return Math.min(gripStand(b),strikeStand(b)-STEP_IN);}
    /** Where its first great blow leaves them (along its way from where they are held). */
    static double struckAlong(Beat b){return strikeStand(b)+firstGap();}
    /** Where it knocks them on to (in the rush's reach: the rest of the way the rush drives them). */
    static double knockedAlong(Beat b){return Math.min(b.drift,struckAlong(b)+.25);}
    /**
     * How far along its way from where they are held the one struck is at {@code t}, before its last blow sends them
     * flying (without the fists' jolts): yanked in as it seizes them, drawn back with it if it rears back, flung off its
     * hand as it throws its great blow (its left hand torn back from their collar, its fist going further than its hand
     * held them: they are where it lands as it lands), knocked on, driven back through the rush.
     */
    static double along(Beat b,float t){
        double grip=-YANK_IN*Ease.out(t,GRAB,YANK+.03f),rear=(cockStand(b)-gripStand(b))*Ease.smooth(t,COCK,COCKED);
        double held=grip+rear;
        if(t<SHOVE)return held;
        if(t<BARRAGE_FROM)return held+(struckAlong(b)-held)*Ease.smooth(t,SHOVE,SHOVED);
        double on=struckAlong(b)+(knockedAlong(b)-struckAlong(b))*Ease.out(t,BARRAGE_FROM,SETTLED);
        return on+(b.drift-knockedAlong(b))*Ease.smooth(t,SETTLED,DRAW);
    }
    /** How high off the ground the one struck is held at {@code t} (blocks over where they are held): yanked up, knocked higher, sagging before its last blow. */
    static double held(Beat b,float t){return held(b,t,SETTLED);}
    /** The same, knocked up higher by {@code by} (the stand floats up after them by FOLLOWED: a little slower than they are knocked up). */
    static double held(Beat b,float t,float by){
        double dangle=Math.min(DANGLE,b.lift);
        double up=dangle*Ease.out(t,GRAB+.02f,YANK+.06f)+(b.lift-dangle)*Ease.out(t,BARRAGE_FROM,by);
        // bobbing in the air through the rush, sagging as it draws back
        up+=.035*barrage(t)*Math.sin(t*9.5);
        up-=.06*Ease.smooth(t,DRAW,FINAL);
        return up;
    }
    /** Where the one struck's feet are at {@code t} before its last blow sends them flying (without the fists' jolts): the knock back to where they are held first. */
    static Vec3d base(Beat b,float t){
        if(t<KNOCKED)return b.victimFrom.lerp(b.hold,knock(t));
        return b.hold.add(b.f.multiply(along(b,t))).add(0,held(b,t),0);
    }
    /** How far they are knocked back from where they stood to where they are held (0 to 1). */
    static float knock(float t){return Ease.out(t,LANDS+STOP,KNOCKED);}
    /** Where its last blow sends them flying from (the server's: where they are held, up, driven back). */
    static Vec3d launch(Beat b){return b.hold.add(0,b.lift-.06,0).add(b.f.multiply(b.drift));}
    /** Where they crash into the ground: short of where they come to rest by their slide (none down a drop). */
    static Vec3d crashAt(Beat b){return b.land.subtract(b.f.multiply(skid(b)));}
    static double skid(Beat b){
        Vec3d l=launch(b);double dist=Math.hypot(b.land.x-l.x,b.land.z-l.z);
        return Math.abs(b.land.y-l.y)>2?0:Math.min(SKID,dist*.25);
    }
    /** How high they fly over their way (blocks over the straight line from where they leave to where they crash). */
    static double arc(Beat b){Vec3d l=launch(b);double dist=Math.hypot(b.land.x-l.x,b.land.z-l.z);return Math.min(b.arc,.6+dist*.25);}

    /** How far below their feet their lowest point is, lying {@code lean} degrees back (blocks, from 0 standing to 0.65 flat on their back), about their middle. */
    static double lowered(float lean){
        double th=Math.toRadians(MathHelper.clamp(MathHelper.wrapDegrees(lean),0,90));
        return MIDDLE*(1-Math.cos(th))-.25*Math.sin(th);
    }
    /** Where the one struck is shown at {@code t}, before it is over (jolted by each fist). */
    public static Body victim(Beat b,float t){return victim(b,t,true);}
    /**
     * Where the one struck is shown at {@code t}, with the fists' jolts or without them: held still through the punch's
     * hit-stop, turned to face its user; knocked back to where they are held, bent back over the blow; dazed, swaying;
     * yanked up by the collar, dangling, flinching from the fist drawn back; folded and hurled back by the great blow; held
     * up through the rush, wrenched by every fist (the face snapped back, the chest knocked back, doubled up over one to
     * the belly, twisted away from the side it comes in on), driven back; slumped as it draws back; then the last blow.
     */
    static Body victim(Beat b,float t,boolean jolted){
        float face=smooth((t-LANDS)/FACE);
        if(t<LANDS+STOP-.02f)return new Body(b.victimFrom,0,0,0,MIDDLE,face);
        if(t>=FINAL)return flight(b,t,jolted);
        double fw=0,up=0,rt=0;float lean=0,roll=0,spin=0,side=(b.seed&1)==0?1:-1;
        // bent back over the opening blow
        lean+=26*kick(t,LANDS+STOP,.35f);roll+=7*side*kick(t,LANDS+STOP,.3f);spin+=9*side*kick(t,LANDS+STOP,.4f);
        // dazed: swaying slowly, about to drop
        float daze=Ease.smooth(t,KNOCKED-.15f,KNOCKED+.1f)*(1-Ease.smooth(t,GRAB,GRAB+.06f));
        lean+=daze*(3.5f*(float)Math.sin(t*5.3)-2);roll+=daze*4.5f*(float)Math.sin(t*3.7+1);spin+=daze*5*(float)Math.sin(t*2.3);
        // seized: jerked forward by it as it yanks them up, the collar holding their chin up; a flinch from the fist drawn back
        lean-=10*kick(t,GRAB,.12f)+6*kick(t,YANK,.12f);
        float grip=Ease.smooth(t,GRAB,YANK)*(1-Ease.smooth(t,SHOVE,SHOVE+.06f));
        lean-=3*grip;roll+=grip*1.5f*(float)Math.sin(t*19);
        float flinch=Ease.smooth(t,COCK,COCKED)*(1-Ease.smooth(t,FIRST-.02f,FIRST));
        spin-=8*side*flinch;roll-=4*side*flinch;
        // the great blow: folded over the fist and hurled back (held as it lands: its hit-stop)
        float great=kick(held(t,FIRST,FIRST_STOP),FIRST,.2f);
        lean+=30*great;spin+=12*side*great;roll+=6*side*great;up+=.04*great;
        // through the rush: bobbing, wrenched by every fist
        float rushing=barrage(t);
        if(jolted&&t>=BARRAGE_FROM){
            int n=fists(b,t);
            for(int k=Math.max(0,n-4);k<n;k++){
                // a heavy one holds them where it knocked them a moment (its hit-stop), harder
                boolean heavy=DiamondRushHits.heavy(k,b.seed);float at=fistAt(b,k);
                float j=heavy?2.1f*kick(held(t,at,HEAVY_HOLD),at,.09f):kick(t,at,.055f);if(j<=0)continue;
                int s=b.seed+k*7919,h=DiamondRushHits.height(fistStance(b,k)),in=DiamondRushHits.side(k);
                float x=(float)Ease.hash(s);
                fw+=(h==0?.08:h==1?.055:.065)*j;
                up+=(h==2?.05:.015)*j;
                lean+=(h==0?7+3*x:h==1?4+2*x:-(8+4*x))*j;
                spin+=in*(h==1?5.5f:8.5f)*(.75f+.5f*(float)Ease.hash(s+2))*j;
                roll-=in*(3+3*(float)Ease.hash(s+1))*j;
            }
        }
        lean+=rushing*(6+2.5f*(float)Math.sin(t*61));roll+=rushing*1.8f*(float)Math.sin(t*47+1);
        // slumped as it draws back, hanging there
        float slump=Ease.smooth(t,DRAW,DRAW+.16f);lean+=-14*slump*(1-rushing);
        Vec3d at=b.at(base(b,t),fw,up,rt);
        return new Body(at,lean,roll,spin,MIDDLE,face);
    }
    /**
     * From the last blow on: held on its fist (its hit-stop), bent back over it; then flying, turning over backwards
     * once and more, along a high arc (quick off the fist, slowing over its top, falling fast); crashing in on their
     * back, bouncing, sliding on to where they come to rest, lying still; up again from GETUP (killed, not).
     */
    static Body flight(Beat b,float t,boolean jolted){
        float side=(b.seed&1)==0?1:-1;
        Vec3d from=launch(b),to=crashAt(b);
        if(t<LAUNCH){
            // on its fist: bent back hard over it (over three frames: the blow's snap), held
            float k=Ease.smooth(t,FINAL,FINAL+.06f);
            return new Body(from,-14+50*k,4*side*k,10*side*k,MIDDLE,1);
        }
        boolean down=b.killed;
        float u=Ease.unit(t,LAUNCH,CRASH);
        // off the fist fast, slowing as they fly (not to a stop: they come in still going)
        double h=.55*u+.45*(1-(1-u)*(1-u));
        double x=from.x+(to.x-from.x)*h,z=from.z+(to.z-from.z)*h;
        double y=from.y+(to.y-from.y)*Math.pow(u,1.5)+arc(b)*4*u*(1-u);
        // over and over backwards, steadily all the way (a little quicker off the fist): never hanging upright in the air
        float lean=36+394*(.6f*(1-(float)Math.pow(1-u,1.3))+.4f*u);
        float spin=10*side*(1-u)+26*side*(float)Math.sin(Math.PI*u),roll=4*side*(1-u)+9*side*(float)Math.sin(Math.PI*u*.8f);
        // lowered as they come down onto the ground (about their middle, their lowest point kept on it)
        float ground=Ease.smooth(t,CRASH-.12f,CRASH);
        if(t>=CRASH){
            // in on their back: slammed flat, a bounce (their shoulders off the ground and down again), a slide on to rest
            float slam=Ease.out(t,CRASH,CRASH+.06f);
            lean=430+20*slam;
            float bu=Ease.unit(t,CRASH+.04f,BOUNCED);
            double bounce=t<BOUNCED?.34*Math.sin(Math.PI*bu)*(1-.25*bu):0;
            lean-=24*(float)Math.sin(Math.PI*bu)*(t<BOUNCED?1:0);
            float slide=Ease.out(t,CRASH+.02f,STILL);
            Vec3d rest=to.lerp(b.land,slide);
            x=rest.x;z=rest.z;y=rest.y+bounce;
            // (from how they were turned as they came in: twisted a little as they lie)
            float came=9*side*(float)Math.sin(Math.PI*.8);
            spin=14*side*slide;
            roll=came*(1-Ease.out(t,CRASH,CRASH+.1f))+6*side*(float)Math.sin(Math.PI*bu)*(t<BOUNCED?1:0)+5*side*slide;
            // limp a moment, then up again: from lying on the back (450 degrees: over once and a quarter) to standing (360)
            if(!down){
                float rise=Ease.smooth(t,GETUP,STOOD);
                lean=lean+(360-lean)*rise;spin*=1-rise;roll*=1-rise;
            }
        }
        y-=ground*lowered(lean);
        return new Body(new Vec3d(x,y,z),lean,roll,spin,MIDDLE,1);
    }
    static boolean dead(Entity e){return e instanceof LivingEntity l&&l.isDead();}
    /**
     * Where the one struck is shown this frame (null if none: as they really are): through the cutscene, where it puts
     * them; killed, lying where they came down; once it is over, where it left them (standing where they came to rest)
     * until the server has them there too; cut short, from where it had them back to where they are.
     */
    public static Body shown(Entity e,float delta){
        var b=struck(e);if(b==null)return null;
        float t=b.age(delta),over=b.over();
        if((b.killed||dead(e))&&t>=CRASH-.05f&&!b.cut){if(!b.killed&&dead(e))b.killed=true;return victim(b,Math.min(t,END));}
        if(t<over)return victim(b,t);
        Vec3d real=e.getLerpedPos(delta);
        if(b.cut){
            float k=smooth((t-over)/.25f);if(k>=1)return null;
            var at=victim(b,over);
            return new Body(at.feet().lerp(real,k),at.lean()*(1-k),at.roll()*(1-k),at.spin()*(1-k),at.pivot(),1-k);
        }
        // over: standing where they came to rest until they really are there (the server put them there as they crashed)
        if(real.squaredDistanceTo(b.land)<.04||t>over+2)return null;
        return new Body(b.land,0,0,0,MIDDLE,1);
    }
    /** How far from where the game has {@code e} this beatdown draws them this frame (null: as they are). */
    public static Vec3d offset(Entity e,float delta){
        var body=shown(e,delta);if(body==null)return null;
        return body.feet().subtract(e.getLerpedPos(delta));
    }
    /** The way the one struck faces (at its user), or null if nothing here has them. */
    public static Float facing(Entity e){
        var b=struck(e);return b==null?null:b.yaw+180;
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
     * cutscene its guard, its left hand out to seize them, its right fist drawn back by its head, the great blow, the
     * rush (E's fists), drawn back loaded, the last blow thrown into them and held, its guard, standing over them.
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
    /** The cutscene's stances at {@code t} (from LANDS+STOP), added into {@code w}. */
    private static void scene(Beat b,float t,float[] w){
        float s;
        // its punch held as it lands, back to its guard
        if(t<SURGE){s=smooth((t-(LANDS+STOP+.05f))/.4f);w[DORA]+=1-s;w[GUARD]+=s;return;}
        // surging in, its left hand out at them, closing on their collar as it arrives
        if(t<GRAB){s=Ease.smooth(t,SURGE+.05f,GRAB);w[GUARD]+=1-s;w[GRIP]+=s;return;}
        if(t<COCK){w[GRIP]+=1;return;}
        // its right fist drawn back by its head, loaded
        if(t<COCKED){s=Ease.smooth(t,COCK,COCKED);w[GRIP]+=1-s;w[GRIP_COCK]+=s;return;}
        // the great blow, quicker and quicker, fastest as it lands; held as it lands
        if(t<FIRST){s=firstStrike(t);w[GRIP_COCK]+=1-s;w[DORA]+=s;return;}
        if(t<DRAW){barrage(b,t,w,1);return;}
        // drawn back, loaded; its last blow, fastest as it lands; held out
        if(t<LOADED){s=Ease.smooth(t,DRAW,LOADED-.04f);barrage(b,DRAW,w,1-s);w[DORA_WIND]+=s;return;}
        if(t<FINAL){s=lastStrike(t);w[DORA_WIND]+=1-s;w[DORA]+=s;return;}
        if(t<FINAL+.55f){w[DORA]+=1;return;}
        // its guard as they fly; standing over what it did as they crash
        s=Ease.smooth(t,FINAL+.55f,FINAL+1.05f);float pose=Ease.smooth(t,CRASH-.15f,POSED);
        w[DORA]+=(1-s);w[GUARD]+=s*(1-pose);w[HERO]+=s*pose;
    }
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
        return (float)MathHelper.clamp(b.aim+BITE-DiamondPunch.fistReach(),NEAR,FAR);
    }
    /**
     * Where it stands along its way at {@code t} (blocks from its user's feet): where its punch stood until it surges in;
     * holding them by the collar (reared back with them if there is no room behind them for its reach); stepping into its
     * first great blow; pressing in after them into the rush's reach and after them as they are driven back; rearing back
     * to load its last blow and stepping into it; then where it stood as it landed.
     */
    static double standAlong(Beat b,float t){
        double hold=b.holdAlong(),opener=place(b);
        if(t<SURGE)return opener-.12*Ease.smooth(t,LANDS+STOP,LANDS+.5f);
        double grip=hold+gripStand(b);
        if(t<GRAB)return opener-.12+(grip-(opener-.12))*Ease.smooth(t,SURGE,GRAB-.02f);
        double cock=hold+cockStand(b),strike=hold+strikeStand(b);
        if(t<COCKED)return grip+(cock-grip)*Ease.smooth(t,COCK,COCKED);
        if(t<BARRAGE_FROM)return cock+(strike-cock)*Ease.in(t,COCKED,FIRST);
        double rush=hold+along(b,t)-rushGap();
        if(t<DRAW)return strike+(rush-strike)*Ease.smooth(t,BARRAGE_FROM,SETTLED);
        // reared back to load, stepping into its last blow so its fist lands BITE into them as it lands
        double last=hold+b.drift-finalGap(),reared=last-STEP_IN,drawn=hold+along(b,DRAW)-rushGap();
        if(t<LOADED)return drawn+(reared-drawn)*Ease.smooth(t,DRAW,LOADED);
        return reared+(last-reared)*Ease.in(t,LOADED,FINAL);
    }
    /**
     * How high its feet float at {@code t} (blocks over its user's feet, over StandPresence.UP): as its punch's; with
     * them as it holds them (its knuckles on their collar), its fists at their chest for its blows and through the rush;
     * down again once they are gone.
     */
    static double standUp(Beat b,float t){
        double usual=DiamondRush.RAISE;
        if(t<SURGE)return usual;
        double ground=b.hold.y-b.from.y-StandPresence.UP;
        double lift=t<FIRST?Math.min(DANGLE,b.lift)*Ease.smooth(t,GRAB,YANK+.16f):held(b,Math.min(t,FINAL),FOLLOWED);
        double grip=ground+lift+COLLAR-gripUp(),first=ground+lift+CHEST-doraUp(FIRST_ARMS),rush=ground+lift+CHEST-rushUp(),last=ground+lift+CHEST-doraUp(FINAL_ARMS);
        double h=usual+(grip-usual)*Ease.smooth(t,SURGE,GRAB-.02f);
        h+=(first-grip)*Ease.smooth(t,COCKED,FIRST);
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
    /** How much brighter its aura burns at {@code t}: as it winds up its punch, as it seizes them, through the rush, loading its last blow. */
    static float glow(Beat b,float t){
        float open=.5f*wind(t)*(1-smooth((t-LANDS)/.3f));
        if(!b.scene)return open;
        // (the cutscene's own from when its word came: heard late, it comes in from there, not with a jump)
        float heard=smooth((t-b.sceneAt)/.15f);
        return (open+heard*(.35f*Ease.smooth(t,SURGE,GRAB)*(1-Ease.smooth(t,FIRST,FIRST+.3f))+.7f*FxLib.kick(t,FIRST,.25f)+.5f*barrage(t)
            +.9f*Ease.smooth(t,DRAW,LOADED)*(1-Ease.smooth(t,FINAL,FINAL+.4f))+.25f*Ease.smooth(t,CRASH-.2f,POSED)))*(1-smooth((t-leaves(b))/RETURN));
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
    /** Watching them fly, and it is over: the arm let fall, the chin down a little. */
    static final R6.Pose WATCH=R6.pose().rArm(-78,12).lArm(-82,-10).head(0,-6,0);
    static final R6.Pose DONE=R6.pose().rArm(-84,8).lArm(-84,-8).head(0,10,0);
    static final Anim USER=Anim.of(
        Anim.k(LANDS+.05,STAND),Anim.k(LANDS+.35,POINT,Anim.Ease.OUT),Anim.k(GRAB-.05,POINT),Anim.k(YANK+.06,SQUARED),
        Anim.k(DRAW,SQUARED),Anim.k(LOADED,WINDING),Anim.k(FINAL+.03,THRUST,Anim.Ease.OUT),Anim.k(FINAL+.5,THRUST),
        Anim.k(FINAL+.95,WATCH),Anim.k(CRASH+.1,WATCH),Anim.k(POSED+.1,DONE),Anim.k(END,STAND));
    /** Its user's elbows (degrees: their right, their left) at the keys: straight pointing, fists bent up squared, drawn back, straight thrusting. */
    static final float[][] USER_ELBOW={{LANDS+.05f,0},{LANDS+.35f,-6},{GRAB-.05f,-6},{YANK+.06f,-72},{DRAW,-72},{LOADED,-110},{FINAL+.03f,-6},{FINAL+.5f,-6},{FINAL+.95f,-10},{END,0}};
    static final float[][] USER_LEFT_ELBOW={{GRAB-.05f,0},{YANK+.06f,-72},{DRAW,-72},{FINAL+.03f,-40},{FINAL+.95f,-8},{END,0}};
    // the one struck
    /** Thrown out by the opening blow, swaying dazed, hands up at its wrist as it holds them by the collar (their legs dangling). */
    static final R6.Pose STRUCK=R6.pose().rArm(-26,44).lArm(-26,-44).head(0,-14,0);
    static final R6.Pose DAZED=R6.pose().rArm(-70,16).lArm(-74,-12).head(4,20,5);
    /** Their hands come up at its wrist by SEIZE: over the yank, not snapped up at once (an arm turned 42 degrees in a frame). */
    static final float SEIZE=COCK+.04f;
    static final R6.Pose SEIZED=R6.pose().rArm(14,-28).lArm(18,26).head(0,-18,0).rLeg(-78,6).lLeg(-84,-7);
    /** Flinching from the fist drawn back: the head turned away. */
    static final R6.Pose FLINCH=SEIZED.head(-26,4,6);
    /** The great blow: folded over it, arms and legs flung forward as they are hurled back. */
    static final R6.Pose FOLDED=R6.pose().rArm(22,24).lArm(24,-22).head(0,26,0).rLeg(-50,8).lLeg(-46,-8);
    /** Through the rush: arms flung out, legs dangling apart. */
    static final R6.Pose RUSHED=R6.pose().rArm(-22,92).lArm(-22,-92).head(0,-10,0).rLeg(-80,10).lLeg(-82,-10);
    /** Slumped as it draws back: arms hanging, head dropped. */
    static final R6.Pose LIMP=R6.pose().rArm(-58,12).lArm(-60,-10).head(0,26,0).rLeg(-84,4).lLeg(-82,-5);
    /** The last blow: folded over it, arms and legs flung forward; then flying, spread out, head thrown back. */
    static final R6.Pose BLASTED=R6.pose().rArm(34,22).lArm(36,-20).head(0,30,0).rLeg(-38,10).lLeg(-34,-10);
    static final R6.Pose SPREAD_OUT=R6.pose().rArm(8,78).lArm(4,-82).head(0,-24,0).rLeg(-64,22).lLeg(-70,-20);
    /** Crashing in: flung out flat; lying: loose. */
    static final R6.Pose SLAMMED=R6.pose().rArm(-12,104).lArm(-16,-100).head(0,-30,0).rLeg(-76,18).lLeg(-80,-16);
    static final R6.Pose LYING=R6.pose().rArm(-34,62).lArm(-40,-58).head(28,-8,0).rLeg(-82,12).lLeg(-84,-10);
    static final Anim STRUCK_BODY=Anim.of(
        Anim.k(LANDS,STAND),Anim.k(LANDS+STOP+.08,STRUCK,Anim.Ease.OUT),Anim.k(KNOCKED+.1,DAZED),Anim.k(GRAB,DAZED),
        Anim.k(SEIZE,SEIZED),Anim.k(COCKED,FLINCH),Anim.k(FIRST-.035,FLINCH),Anim.k(FIRST+.04,FOLDED),
        Anim.k(BARRAGE_FROM+.14,RUSHED),Anim.k(DRAW,RUSHED),Anim.k(DRAW+.18,LIMP),Anim.k(FINAL-.035,LIMP),Anim.k(FINAL+.04,BLASTED),
        Anim.k(LAUNCH+.3,SPREAD_OUT),Anim.k(CRASH-.02,SPREAD_OUT),Anim.k(CRASH+.04,SLAMMED,Anim.Ease.OUT),Anim.k(BOUNCED+.1,SLAMMED),Anim.k(STILL,LYING),
        Anim.k(GETUP,LYING),Anim.k(STOOD,STAND));
    static final float[][] STRUCK_ELBOW={{KNOCKED,0},{GRAB,-8},{SEIZE,-104},{FIRST-.035f,-104},{FIRST+.04f,-14},{BARRAGE_FROM+.14f,-18},{DRAW+.18f,-24},{FINAL+.03f,-8},{LAUNCH+.3f,-20},{CRASH+.04f,-6},{STILL,-30},{GETUP,-30},{STOOD,0}};
    static final float[][] STRUCK_KNEE={{GRAB,0},{SEIZE,22},{FIRST-.035f,26},{FIRST+.04f,58},{BARRAGE_FROM+.14f,24},{DRAW+.18f,18},{FINAL+.03f,64},{LAUNCH+.3f,36},{CRASH+.04f,10},{STILL,24},{GETUP,24},{STOOD,0}};

    static float keyed(float[][] keys,float t){
        if(t<=keys[0][0])return keys[0][1];
        for(int i=1;i<keys.length;i++)if(t<=keys[i][0])return keys[i-1][1]+(keys[i][1]-keys[i-1][1])*smooth((t-keys[i-1][0])/(keys[i][0]-keys[i-1][0]));
        return keys[keys.length-1][1];
    }
    /** Its user's body at {@code t} on the beatdown's clock: watching them fly up and come down. */
    public static MotionPose user(float t){
        var p=USER.frame(t).joints();
        p.elbow[0]=keyed(USER_ELBOW,t);p.elbow[1]=keyed(USER_LEFT_ELBOW,t);
        // shaking with anger through the rush
        float shake=barrage(t);
        p.joint[MotionPose.RIGHT_ARM][0]+=shake*2.5f*(float)Math.sin(t*53);p.joint[MotionPose.LEFT_ARM][0]+=shake*2.5f*(float)Math.sin(t*49+1);
        float flying=Ease.unit(t,LAUNCH,CRASH);
        if(flying>0&&flying<1)p.joint[MotionPose.HEAD][0]-=10*(float)Math.sin(Math.PI*flying);
        return p;
    }
    /** The one struck's limbs at {@code t}: their arms, legs and head jerked by each of the rush's fists as it lands, flailing as they fly, flung out as they crash. */
    public static MotionPose struck(Beat b,float t){
        var p=STRUCK_BODY.frame(t).joints();
        float e=keyed(STRUCK_ELBOW,t),k=keyed(STRUCK_KNEE,t);
        p.elbow[0]=p.elbow[1]=e;p.knee[0]=k;p.knee[1]=k*.85f;
        float jr=0,jl=0,lr=0,ll=0,pitch=0,yaw=0,roll=0;
        // dangling: their legs swinging a little, kicking as it draws back its fist
        float dangle=Ease.smooth(t,GRAB,YANK+.05f)*(1-Ease.smooth(t,FIRST-.02f,FIRST));
        lr+=dangle*(6*(float)Math.sin(t*6.1)+9*kick(t,COCK+.02f,.1f));ll+=dangle*(6*(float)Math.sin(t*5.3+1.2)-7*kick(t,COCK+.06f,.1f));
        int n=fists(b,t);
        for(int i=Math.max(0,n-3);i<n;i++){
            float at=fistAt(b,i);boolean heavy=DiamondRushHits.heavy(i,b.seed);
            float j=heavy?1.7f*kick(held(t,at,HEAVY_HOLD),at,.075f):kick(t,at,.06f);int s=b.seed+i*131;
            int side=DiamondRushHits.side(i),h=DiamondRushHits.height(fistStance(b,i));
            jr+=(float)(Ease.hash(s)-.5)*44*j;jl+=(float)(Ease.hash(s+1)-.5)*44*j;
            lr+=(float)(Ease.hash(s+2)-.5)*22*j;ll+=(float)(Ease.hash(s+3)-.5)*22*j;
            float x=(float)Ease.hash(s+4);
            if(h==1){yaw+=side*(14+6*x)*j;pitch-=(6+4*x)*j;roll-=side*(4+3*x)*j;}
            else if(h==0){pitch+=(6+5*x)*j;yaw+=side*5*j;}
            else{pitch+=(11+6*x)*j;yaw+=side*4*j;}
        }
        // flailing as they fly; flung out as they crash, bouncing
        float fly=Ease.smooth(t,LAUNCH,LAUNCH+.2f)*(1-Ease.smooth(t,CRASH-.05f,CRASH));
        jr+=fly*16*(float)Math.sin(t*8.7);jl+=fly*16*(float)Math.sin(t*7.9+1.3);lr+=fly*12*(float)Math.sin(t*6.6+.4);ll+=fly*12*(float)Math.sin(t*7.1+2);
        float crash=kick(t,CRASH,.12f),bounce=kick(t,BOUNCED,.1f);
        jr+=34*crash+14*bounce;jl-=30*crash+12*bounce;lr+=18*crash;ll-=16*crash;pitch-=30*crash-10*bounce;
        p.joint[MotionPose.RIGHT_ARM][0]+=jr;p.joint[MotionPose.LEFT_ARM][0]+=jl;
        p.joint[MotionPose.RIGHT_LEG][0]+=lr;p.joint[MotionPose.LEFT_LEG][0]+=ll;
        p.joint[MotionPose.HEAD][0]+=pitch;p.joint[MotionPose.HEAD][1]+=yaw;p.joint[MotionPose.HEAD][2]+=roll;
        return p;
    }
    /** The body of {@code player} this frame if a beatdown has them (its user, or the one struck; null if none does). */
    public static MotionPose of(PlayerEntity player,float delta){
        var b=of(player.getUuid());
        if(b!=null&&b.scene){float t=b.age(delta);if(t>=LANDS+.02f&&t<b.over()+.1f)return user(t);}
        return struckOf(player,delta);
    }
    /** The body of {@code e} this frame if a beatdown has them as the one struck (null if none does). */
    public static MotionPose struckOf(Entity e,float delta){
        var s=struck(e);if(s==null)return null;
        float t=s.age(delta);
        if((s.killed||dead(e))&&t>=CRASH-.05f&&!s.cut)return struck(s,Math.min(t,GETUP));
        if(t>=LANDS&&t<s.over())return struck(s,t);
        return null;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /** A shot: where the eye is, what it looks at, its lens (degrees). */
    record Shot(Vec3d eye,Vec3d look,double fov){}
    /**
     * When each shot begins (and the last ends: the cutscene's end): the impact; seizing them; the rush from in front of
     * it; side on; over their shoulder; its last blow; their flight; their crash; them lying.
     */
    static final float[] CUTS={LANDS,SURGE,BARRAGE_FROM,3.85f,5.3f,DRAW,LAUNCH+.16f,8.05f,8.95f,END};
    static float u(float t,float a,float b){return smooth((t-a)/(b-a));}
    /** The side its camera looks from (blocks of its right: its user's right, its punching arm toward the lens). */
    static final double SIDE=1;
    /**
     * The shot at {@code t} (its user's and the one struck's); what it looks at goes with the bodies (the one struck
     * without each fist's jolt, the stand where it stands).
     * <ol>
     * <li>The impact, from the side (its user's right), the two in the middle: they are knocked back, dazed; slowly pulling back.</li>
     * <li>Low from the side, a little in front of it (its face three-quarters on), both their upper bodies in, as it surges
     * in, seizes them by the collar and yanks them up, draws back its fist: its great blow and its hit-stop.</li>
     * <li>The rush wide, three-quarters on from in front of it beyond them, its whole body in, them nearer at the side, a
     * little closer through it.</li>
     * <li>Side on as it drives them back through the air, its arms flying, a little closer through it.</li>
     * <li>Its face three-quarters on from a little over it, past their shoulder, pounding them: its fists pouring in below
     * its face, them nearer at the side, its user behind it.</li>
     * <li>Low from the side as it draws back, loads, lands its last blow; they are sent out of the frame.</li>
     * <li>From over its shoulder as they fly away, the lens closing on them as they go.</li>
     * <li>Low beyond where they come down, looking back up at them coming: they crash in toward the lens.</li>
     * <li>From beyond them as they lie, back at it and its user standing over it; then swung round its user back to the
     * gameplay camera ({@link #orbit}).</li>
     * </ol>
     */
    static Shot at(Beat b,float t){
        Vec3d side=b.r.multiply(SIDE);
        if(t<CUTS[1]){
            float k=u(t,CUTS[0],CUTS[1]);
            Vec3d vc=chest(b,victim(b,t,false)),sc=standChest(b,Math.min(t,SURGE));
            Vec3d mid=sc.lerp(vc,.58);
            return new Shot(mid.add(side.multiply(3.3+.6*k)).add(0,.2,0).subtract(b.f.multiply(.3)),mid.add(0,.02,0),50);
        }
        if(t<CUTS[2]){
            float k=u(t,CUTS[1],CUTS[2]);
            // framed on where it holds them (its head where it will be once it has them: it surges in to it), held there
            // through its great blow (they are hurled across the frame)
            Vec3d vh=head(b,victim(b,Math.min(Math.max(t,YANK+.06f),COCKED),false)),sh=standHead(b,Math.min(Math.max(t,GRAB),COCKED));
            Vec3d mid=sh.lerp(vh,.5);
            return new Shot(mid.add(side.multiply(3.8-.3*k)).add(b.f.multiply(.45)).add(0,-.45,0),mid.add(0,-.04,0),50-4*k);
        }
        if(t<CUTS[3]){
            float k=u(t,CUTS[2],CUTS[3]);
            Vec3d vc=chest(b,victim(b,t,false)),sc=standChest(b,t);
            Vec3d eye=vc.add(b.f.multiply(1.5-.2*k)).add(side.multiply(4.1-.3*k)).add(0,.25,0);
            return new Shot(eye,sc.lerp(vc,.3).add(0,-.2,0),52-3*k);
        }
        if(t<CUTS[4]){
            float k=u(t,CUTS[3],CUTS[4]);
            Vec3d vc=chest(b,victim(b,t,false)),sc=standChest(b,t),mid=sc.lerp(vc,.5);
            return new Shot(mid.add(side.multiply(4.4-.5*k)).add(0,.08,0),mid,44-2*k);
        }
        if(t<CUTS[5]){
            float k=u(t,CUTS[4],CUTS[5]);
            // its face three-quarters on from a little over it, past their shoulder: its fists pouring in below its face
            // at them, them nearer at the side, its user behind it. (From low beside them its own arms, at their height,
            // hid its face, from in front as from the side.)
            Vec3d sh=standHead(b,t);
            Vec3d eye=sh.add(b.f.multiply(2.35-.2*k)).add(side.multiply(1.65-.1*k)).add(0,.3,0);
            return new Shot(eye,sh.lerp(head(b,victim(b,t,false)),.3),50-3*k);
        }
        if(t<CUTS[6]){
            float k=u(t,CUTS[5],CUTS[6]);
            Vec3d vc=chest(b,victim(b,Math.min(t,FINAL),false)),sc=standChest(b,t),mid=sc.lerp(vc,.5);
            // after them a little as they are sent out of the frame
            Vec3d look=mid.add(0,.12,0).add(b.f.multiply(.5*u(t,LAUNCH-.02f,CUTS[6])));
            return new Shot(mid.add(side.multiply(3.0-.2*k)).add(0,-.5,0).subtract(b.f.multiply(.2)),look,50-2*k);
        }
        if(t<CUTS[7]){
            // from over its shoulder, after them as they go: the lens closing on them
            Vec3d eye=standFeet(b,t).add(0,2.65,0).subtract(b.f.multiply(1.5)).add(side.multiply(.85));
            Vec3d them=middle(b,victim(b,Math.max(LAUNCH,t-.06f),false));
            return new Shot(eye,them,45-18*u(t,CUTS[6],CUTS[7]));
        }
        Vec3d c=crashAt(b);
        if(t<CUTS[8]){
            // low where they come down, back up at them coming; down onto them as they crash
            Vec3d eye=c.add(b.f.multiply(4.6)).add(side.multiply(2.2)).add(0,.8,0);
            Vec3d them=middle(b,victim(b,t-.04f,false));
            return new Shot(eye,them.lerp(c.add(0,.42,0),u(t,CRASH-.05f,CRASH+.3f)),52);
        }
        // from beyond them as they lie, back at it and its user standing over it
        float k=u(t,CUTS[8],END);
        Vec3d l=b.land,eye=l.add(b.f.multiply(3.9+.3*k)).add(side.multiply(1.9)).add(0,1.35,0);
        Vec3d sc=standChest(b,t),look=sc.lerp(l.add(0,.35,0),.5);
        return new Shot(eye,look,46-3*k);
    }

    /** A blow's jolt on the camera: the eye shaken (blocks, to the right and up of the view), its roll (degrees) and the lens closing in (degrees). */
    record Jolt(double right,double up,float roll,double lens){static final Jolt NONE=new Jolt(0,0,0,0);}
    /**
     * The jolts at {@code t}: the opening blow, the grip, the great blow (held through its hit-stop), every fist of the
     * rush (a little; a heavy one more, held), the last blow (hardest, held, tipping it a little), the crash (hard,
     * tipping it), the bounce. The eye moved only, no blow turning it (the user called Gold Experience's dizzying once);
     * only the last blow and the crash roll it.
     */
    static Jolt jolt(Beat b,float t){
        float open=kick(t,LANDS,.12f),grip=kick(t,GRAB,.08f)+.6f*kick(t,YANK,.08f),first=kick(held(t,FIRST,FIRST_STOP),FIRST,.16f),
            last=kick(held(t,FINAL,FINAL_STOP),FINAL,.24f),crash=kick(t,CRASH,.2f),bounce=kick(t,BOUNCED,.1f),rush=0,heavy=0;
        int n=fists(b,t);
        for(int k=Math.max(0,n-3);k<n;k++){
            float at=fistAt(b,k);
            if(DiamondRushHits.heavy(k,b.seed))heavy+=kick(held(t,at,HEAVY_HOLD),at,.07f);else rush+=kick(t,at,.045f);
        }
        if(open+grip+first+last+crash+bounce+rush+heavy<.001f)return Jolt.NONE;
        double ph=t*71;
        double right=.06*open*Math.cos(ph)+.02*grip*Math.cos(ph*1.4)+.1*first*Math.cos(ph*.95)+.012*rush*Math.cos(ph*1.7)+.034*heavy*Math.cos(ph*1.3)
            +.16*last*Math.cos(ph*.9)+.07*crash*Math.cos(ph*1.1)+.03*bounce*Math.cos(ph*1.25);
        double up=.035*open*Math.sin(ph*1.2)+.02*grip*Math.sin(ph*1.6)+.07*first*Math.sin(ph*1.05)+.01*rush*Math.sin(ph*1.9)+.026*heavy*Math.sin(ph)
            +.12*last*Math.sin(ph*1.15)+.13*crash*Math.sin(ph*.85)+.04*bounce*Math.sin(ph*.9);
        float roll=2.6f*last*(float)Math.sin(ph*.6)+2.2f*crash*(float)Math.sin(ph*.7);
        double lens=4*open+1.2*grip+5*first+.5*rush+1.6*heavy+7*last+4.5*crash+1.5*bounce;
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
    /** Whether {@code e} is not drawn this frame, its cutscene on this client's camera: one the eye is within (never one of the two or its stand, the shots keep clear of them). */
    public static boolean hidden(Entity e){
        var b=onCamera();if(b==null)return false;
        return e.getBoundingBox().expand(.1).contains(MinecraftClient.getInstance().gameRenderer.getCamera().getPos());
    }
    /** Whether {@code owner}'s stand is not drawn this frame (never: every shot has it). */
    public static boolean standHidden(java.util.UUID owner){return false;}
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
            &&!dev.sangwoo.celestialfall.client.engine.EngineClient.attacking()&&!StandRush.localRushing()&&!DiamondPunch.localPunching()
            &&!DiamondPunch.localRestoring()&&!DiamondBlood.localBusy()&&glowAt==Long.MIN_VALUE&&(old==null||!old.scene||old.ended())&&!localOpening();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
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
        BEATS.put(id,beat);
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
