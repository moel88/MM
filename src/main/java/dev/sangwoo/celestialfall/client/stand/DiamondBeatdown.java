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
 * Crazy Diamond's G, its beatdown, as this client draws it (2.176.0, user request: "G스킬 비트다운을 만들어줘 도라라라
 * 소리나 비트다운 소리는 너가 알아서 다운받고 나 자러갈거니까 질문하지 말고 만들어놔 그냥": every part of it chosen
 * here, CrazyDiamondRules has the script). The server says when its opening punch begins, whether anything came of
 * it, when a cutscene starts (its user, the one struck, where everyone is, how far the rush drives them, where the rock
 * closes) and ends, and when the rock closes round the one struck and crumbles (CrazyDiamondBeatdown); everything
 * between is drawn from the beatdown's own clock (seconds from the punch's start).
 * <p>
 * The original's best known beating (Angelo, chapters 272-273): smashed by Crazy Diamond's fists, then "restored" into a
 * rock. Its opening punch ("도라!", R's recording): the stand comes round to the front of its user, winds its right fist
 * back and drives it in. Landing, the cutscene: the one struck knocked back to where they are held; the stand glares at
 * them in the pose it strikes ("도라!" pose), then rushes them where they stand on E's "도라라라…" recording, its arms
 * bigger, afterimages of them all round it, driving them back along the ground; on the recording's last shout it rises
 * over them and draws back, and on its boom drives one blow down into them, into the ground (it breaks: chunks thrown
 * up out of it). Then it mends the ground it smashed: the restoring light (yellow, R's and Y's), the chunks rising and
 * flying back, and the ground is whole again round them: a rock with them in it to the shoulders, one arm stuck out,
 * holding them a while after the cutscene until it crumbles. Killed by the last blow, the ground is only mended.
 * <p>
 * Its camera (its user's and the one struck's): steady shots, each moving slowly within itself and cut on the beats of
 * the sound (the user called Gold Experience's dizzying once: no shot spins or rolls), black bars in and out; every big
 * blow jolts it. DiamondBeatdownFx draws its light, the broken ground and the rock.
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
    /** It glares at them (its sound with it), and the rush's sound (E's recording) begins. */
    static final float GLARE=CrazyDiamondRules.BEAT_GLARE/20f,RUSH_SOUND=CrazyDiamondRules.BEAT_RUSH_SOUND/20f;
    /** The rush's first blow on the server; its drawn fists begin so that their first lands then (DiamondRushHits.lands). */
    static final float RUSH_FIRST=CrazyDiamondRules.BEAT_RUSH_FIRST/20f,BARRAGE_FROM=RUSH_FIRST-DiamondRushHits.IMPACT*DiamondRush.HALF;
    /** It draws back for its last blow (the recording's last shout), and drives it down into them (its boom). */
    static final float WIND=CrazyDiamondRules.BEAT_WIND/20f,FINAL=CrazyDiamondRules.BEAT_FINAL/20f;
    /** The last blow thrown over its last STRIKE seconds, fastest as it lands. */
    static final float STRIKE=.16f;
    /** The ground mended round them: the restoring light, the chunks flying back, the rock whole; the cutscene's end. */
    static final float MEND=CrazyDiamondRules.BEAT_MEND/20f,FUSE=CrazyDiamondRules.BEAT_FUSE/20f,FUSED=CrazyDiamondRules.BEAT_FUSED/20f,END=CrazyDiamondRules.BEAT_END/20f;
    /** The stand goes back to its user's shoulder from LEAVE. */
    static final float LEAVE=END-.55f;
    /** The camera comes back to its user over this long once it is over (or cut short); the black bars' share of the screen, in and out. */
    static final float HANDBACK=.3f,BAR=.11f,BARS_IN=.3f,BARS_OUT=.3f;

    // ───────────────────────────── the bodies ─────────────────────────────

    /** The one struck's middle (about which they lean), how long they take to face its user, their eyes. */
    static final float MIDDLE=StandBeatdown.MIDDLE,FACE=StandBeatdown.FACE;
    static final double EYES=1.62;
    /** How far the last blow drives them down into the ground at once, and how deep they stay in it (blocks: the rock holds them from there). */
    static final double SLAM=.55,SUNK=.25;
    /** How big its arms are through the rush (E's), and how far in front of where its fists land it stands (into whom they meet). */
    static final float ARMS=DiamondRush.ARMS,BITE=.15f;
    /** How far in front of its user it stands for its punch with no one in its way, and no nearer or further than. */
    static final float AHEAD=1.05f,NEAR=.75f,FAR=2.1f;
    /** How high it rises over them for its last blow (blocks over where it floats), and how far forward it leans into it (degrees about its waist). */
    static final float RISE=.6f,LEAN=38;
    /** Its stances (CrazyDiamondStance). */
    static final int GUARD=CrazyDiamondStance.GUARD,HERO=CrazyDiamondStance.HERO,DORA_WIND=CrazyDiamondStance.DORA_WIND,DORA=CrazyDiamondStance.DORA;

    /** A beatdown as this client heard of it: its opening punch, and the cutscene if one came of it. */
    public static final class Beat {
        public final UUID user;public final long start;final long serverAge,received;public final float yaw,aim;final int seed;
        /** Its way and its right (its user's facing). */
        public final Vec3d f,r;
        /** The punch stopped short (its clock then; NaN: not), landed (NaN: not yet), whom it met (-1 no one) and whether it broke their guard. */
        float stopped=Float.NaN,landedAt=Float.NaN;int met=-1;boolean broke;
        /** The cutscene, once it started: the one struck, where everyone is, how far the rush drives them, where the rock closes, its damage. */
        boolean scene;public int victim=-1;public UUID victimId;public Vec3d from,victimFrom,hold,rock;public double drift;public float damage;
        /** The clock when the cutscene was heard of (its stances take over from the punch's from then). */
        float sceneAt;
        /** When it ended (seconds; NaN while it runs), whether it was cut short, whether the last blow killed them (the server's word, or seen here). */
        float ended=Float.NaN;boolean cut,killed;
        /** The world tick G is ready again (0: not known). */
        long ready;
        /**
         * Its opening punch drawn here as its user's glow ended (the local player's): the tick here G went down (its glow's,
         * the prediction's), the server's start of the punch once told (MIN_VALUE: not yet), and the ready it had before.
         */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** Its sounds: the opening punch's shout, and the cutscene's (its glare, the rush, the slam, the mending). */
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
        /** The tick the rock closes round them on the server (the rock's seed goes by it, as the rock's own word's). */
        long fusedTick(){return start+CrazyDiamondRules.BEAT_FUSED;}
    }
    /**
     * A rock closed round someone (the server's word: CrazyDiamondBeatdown.ROCK and FREED): whose, whom, where, when it
     * closed (its clock: seconds since) and when it crumbled (NaN: it holds them still). Every client draws it the same
     * (DiamondBeatdownFx.rock), from where it closed and its seed.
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
     * The cutscene's: its glare (a low swell, a rumble), the rush (E's recording, "도라라라…", its last shout as it draws
     * back and its boom on the last blow), the ground breaking under the last blow (its impact .05 s in), the restoring
     * light (Y's "HEAL", its first sound .1 s in) and the ground closing into the rock (its close .6 s in).
     */
    static final GoldSounds.Cue[] SCENE_SOUNDS={
        new GoldSounds.Cue(GLARE,"crazy_diamond_beatdown_glare",1),
        new GoldSounds.Cue(RUSH_SOUND,"crazy_diamond_dora",1),
        new GoldSounds.Cue(FINAL-.05f,"crazy_diamond_beatdown_slam",1),
        new GoldSounds.Cue(FUSE-.1f,"crazy_diamond_mode",.9f),
        new GoldSounds.Cue(FUSE,"crazy_diamond_beatdown_mend",1)};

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
                if(!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z)||now<start||until<start||until-start>CrazyDiamondRules.ROCK_HOLD+40)return;
                mc.execute(()->{if(heard(mc,dim))rock(user,type,victim,victimId,at,start,now,until,yaw,early);});
                return;
            }
            int victim=b.readInt();UUID victimId=b.readUuid();
            Vec3d from=vec(b),victimFrom=vec(b),hold=vec(b);double drift=b.readDouble();Vec3d rock=vec(b);
            float damage=b.readFloat();boolean cut=b.readBoolean(),killed=b.readBoolean();
            if(!Double.isFinite(drift)||!finite(from)||!finite(victimFrom)||!finite(hold)||!finite(rock)||now<start||now-start>CrazyDiamondRules.BEAT_END+200)return;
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
                    beat.victim=victim;beat.victimId=victimId;beat.from=from;beat.victimFrom=victimFrom;beat.hold=hold;beat.drift=drift;beat.rock=rock;beat.damage=damage;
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
    /** Rock {@code r} crumbles at {@code at} (seconds since it closed): heard where it stood. */
    private static void crumble(Rock r,float at,boolean early){
        r.freedAt=at;r.early=early;
        var mc=MinecraftClient.getInstance();
        GoldSounds.play(mc,"crazy_diamond_beatdown_crumble",GoldSounds.volume(mc,mc.player!=null&&(mc.player.getUuid().equals(r.user)||mc.player.getUuid().equals(r.victimId)),r.at),1);
    }
    /** Whether {@code b} is an opening punch thrown here as its glow ended whose word (OPEN) has not come yet. */
    private static boolean awaited(Beat b){return b!=null&&b.here&&b.serverStart==Long.MIN_VALUE&&!b.scene&&b.age(0)<CrazyDiamondRules.BEAT_OPENER_LENGTH/20f;}
    static void clear(){
        var mc=MinecraftClient.getInstance();
        for(var b:BEATS.values()){b.opener.stop(mc);b.sounds.stop(mc);}
        BEATS.clear();ROCKS.clear();world=null;glowAt=Long.MIN_VALUE;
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
            // its sounds: loud for its user and the one struck, fading out to 40 blocks for those near
            var user=mc.world.getPlayerByUuid(b.user);
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(b.user)||b.victimId!=null&&mc.player.getUuid().equals(b.victimId));
            if(Float.isNaN(b.stopped)||b.stopped>=LANDS)b.opener.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos()));
            if(b.scene&&(Float.isNaN(b.ended)||!b.cut))b.sounds.tick(mc,t,GoldSounds.volume(mc,ours,b.from,b.rock));
            // the last blow killed them (seen here as it lands: the rock never closes, the ground is only mended)
            if(b.scene&&!b.killed&&t>=FINAL&&t<FUSED&&mc.world.getEntityById(b.victim) instanceof LivingEntity l&&l.isDead())b.killed=true;
        }
        // (2.176.0) its own player out of their rock by an evasive begun here: it crumbles here at once (the server lets
        // them out by the same evasive as it comes; waiting for its word, they were held a moment and lost the start of it)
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
        // (2.176.0) its own player under way with an evasive begun here is out of it at once (as of HitStunClient.stunned)
        if(e==MinecraftClient.getInstance().player&&dev.sangwoo.celestialfall.client.engine.EngineClient.evadingHere())return false;
        var r=rockOf(e);if(r!=null)return !r.crumbled(0);
        var b=struck(e);if(b==null||b.killed||b.cut)return false;
        float t=b.age(0);return t>=FUSED&&t<b.over()+.5f;
    }
    /** Whether this client's player holds back their cry of pain at the cutscene's blows on them: through the rush (the recording carries it), until the last blow. */
    public static boolean quietHurt(LivingEntity e){
        var mc=MinecraftClient.getInstance();if(mc.player==null||e!=mc.player)return false;
        for(var b:BEATS.values()){
            if(!b.scene||b.victim!=e.getId()||!b.victimId.equals(e.getUuid()))continue;
            float t=b.age(0);if(t<LANDS||t>b.over()+.5f)continue;
            return t<(WIND+FINAL)*.5f;
        }
        return false;
    }
    /** Whether the one struck shows none of the red of being hurt this frame: through the rush (every blow would keep them red), until the last blow. */
    public static boolean unhurt(Entity e){
        var b=struck(e);if(b==null)return false;
        float t=b.age(MinecraftClient.getInstance().getTickDelta());return t>=LANDS&&t<FINAL;
    }
    /** How white the one struck flashes this frame (0 to 1): the opening punch, each heavy fist of the rush and the last blow. */
    public static float flash(Entity e,float delta){
        var b=struck(e);if(b==null)return 0;
        float t=b.age(delta);if(t<LANDS-.05f||t>FINAL+.4f||b.cut&&!Float.isNaN(b.ended)&&t>b.ended)return 0;
        float w=.8f*FxLib.kick(t,LANDS,.07f)+FxLib.kick(t,FINAL,.12f);
        int n=fists(t);
        for(int k=Math.max(0,n-3);k<n;k++)if(DiamondRushHits.heavy(k,b.seed))w+=.8f*FxLib.kick(t,fistAt(b,k),.05f);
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
    /** The rush's fists as drawn: one every DiamondRush.HALF from BARRAGE_FROM until it draws back. */
    static final int FISTS=(int)Math.floor((WIND-BARRAGE_FROM)/DiamondRush.HALF+1e-4);
    /** When the rush's fist {@code k} (from 0) lands (each snaps out and stops dead as it lands: DiamondRushHits). */
    static float fistAt(Beat b,int k){return BARRAGE_FROM+DiamondRushHits.lands(k,b.seed);}
    /** The rush's fists (from 0) that have landed by {@code t}, with {@code b}'s seed. */
    static int fists(Beat b,float t){
        if(t<BARRAGE_FROM)return 0;
        int n=Math.min(FISTS,(int)Math.floor((t-BARRAGE_FROM)/DiamondRush.HALF)+1);
        while(n>0&&fistAt(b,n-1)>t)n--;
        return n;
    }
    /** (without a seed: the latest fists by their time alone, for the flash's count; it checks each against its own landing) */
    static int fists(float t){return t<BARRAGE_FROM?0:Math.min(FISTS,(int)Math.floor((t-BARRAGE_FROM)/DiamondRush.HALF)+1);}
    /** The stance fist {@code k} strikes in (DiamondRush.fist: left and right in turn, at the middle, high or low). */
    static int fistStance(Beat b,int k){return DiamondRush.fist(k,b.seed);}
    /** How much the barrage is on (0 to 1). */
    static float barrage(float t){return smooth((t-BARRAGE_FROM)/.1f)*(1-smooth((t-WIND)/.12f));}

    // ───────────────────────────── the one struck ─────────────────────────────

    /** How far they are knocked back from where they stood to where they are held (0 to 1). */
    static float knock(float t){return Ease.out(t,LANDS+STOP,KNOCKED);}
    /** How far along its way the rush has driven them (0 to 1 of its drift). */
    static float driven(float t){return Ease.smooth(t,RUSH_FIRST+.1f,WIND);}
    /** Where the one struck stands at {@code t} before its last blow, without the fists' jolts (the stand keeps its place by this). */
    static Vec3d base(Beat b,float t){
        Vec3d held=b.victimFrom.lerp(b.hold,knock(t)).add(b.f.multiply(b.drift*driven(t)));
        // onto where the rock will close (where the server puts them as the last blow lands) as it draws back
        return held.lerp(b.rock,smooth((t-WIND)/(FINAL-WIND)));
    }
    /** How far they are driven down into the ground at {@code t} (blocks): at once by the last blow, settling to SUNK. */
    static double sink(float t){
        if(t<FINAL)return 0;
        double down=SLAM*Ease.out(t,FINAL+STOP*.5f,FINAL+STOP*.5f+.08f);
        return down-(SLAM-SUNK)*Ease.smooth(t,FINAL+.2f,FINAL+.6f);
    }
    /** Where the one struck is shown at {@code t}, before it is over (jolted by each fist). */
    public static Body victim(Beat b,float t){return victim(b,t,true);}
    /**
     * Where the one struck is shown at {@code t}, with the fists' jolts or without them: held still through the punch's
     * hit-stop, turned to face its user; knocked back to where they are held, bent back over the blow; cowering under its
     * glare; wrenched by every fist of the rush (the face snapped back, the chest knocked back, doubled up over one to the
     * belly, twisted away from the side it comes in on), driven back along the ground; slumped as it draws back; driven
     * down into the ground by its last blow, a bounce, and held there, sunk to the knees, as the ground closes round them.
     */
    static Body victim(Beat b,float t,boolean jolted){
        float face=smooth((t-LANDS)/FACE);
        if(t<LANDS+STOP-.02f)return new Body(b.victimFrom,0,0,0,MIDDLE,face);
        double fw=0,up=0,rt=0;float lean=0,roll=0,spin=0,side=(b.seed&1)==0?1:-1;
        // bent back over the opening blow
        lean+=26*kick(t,LANDS+STOP,.35f);roll+=7*side*kick(t,LANDS+STOP,.3f);spin+=9*side*kick(t,LANDS+STOP,.4f);
        // cowering under its glare: bent a little forward, trembling
        float cower=smooth((t-(GLARE-.1f))/.3f)*(1-smooth((t-(BARRAGE_FROM-.05f))/.15f));
        lean-=6*cower;roll+=cower*1.2f*(float)Math.sin(t*41);
        // through the rush: bobbing, wrenched by every fist
        float rushing=barrage(t);
        if(jolted&&t>=BARRAGE_FROM){
            int n=fists(b,t);
            for(int k=Math.max(0,n-4);k<n;k++){
                float j=kick(t,fistAt(b,k),DiamondRushHits.heavy(k,b.seed)?.085f:.055f)*(DiamondRushHits.heavy(k,b.seed)?1.9f:1);if(j<=0)continue;
                int s=b.seed+k*7919,h=DiamondRushHits.height(fistStance(b,k)),in=DiamondRushHits.side(k);
                float x=(float)Ease.hash(s);
                fw+=(h==0?.075:h==1?.05:.06)*j;
                up+=(h==2?.04:0)*j;
                lean+=(h==0?6+3*x:h==1?3+2*x:-(7+4*x))*j;
                spin+=in*(h==1?5:9)*(.75f+.5f*(float)Ease.hash(s+2))*j;
                roll-=in*(3+3*(float)Ease.hash(s+1))*j;
            }
        }
        lean+=rushing*2.5f*(float)Math.sin(t*61);roll+=rushing*1.6f*(float)Math.sin(t*47+1);
        // slumped as it draws back
        float hang=smooth((t-(WIND+.05f))/.3f)*(1-smooth((t-FINAL)/.05f));
        lean-=9*hang;up-=.08*hang;
        // driven down by the last blow (its hit-stop first), bent back, then held sunk where the rock closes
        if(t>=FINAL){
            lean+=24*kick(t,FINAL+STOP*.5f,.3f)+8*smooth((t-FINAL)/.3f);
            roll+=6*side*kick(t,FINAL+STOP*.5f,.25f);
            up-=sink(t);
            // the rock holds them as it closes: no sway
            float still=smooth((t-FUSE)/.4f);lean*=1-.4f*still;
        }
        Vec3d at=b.at(base(b,t),fw,up,rt);
        return new Body(at,lean,roll,spin,MIDDLE,face);
    }
    /** Killed by the last blow: they go down where it drove them, onto their back in the broken ground. */
    static Body lying(Beat b,float t){
        Body v=victim(b,Math.min(t,FINAL+.12f));
        float u=Ease.smooth(t,FINAL+.12f,FINAL+.7f);
        float lean=v.lean()+(80-v.lean())*u;
        double theta=Math.toRadians(lean);
        Vec3d feet=b.rock.add(0,-SUNK*.5-u*(MIDDLE*(1-Math.cos(theta))-.25*Math.sin(theta)),0);
        return new Body(v.feet().lerp(feet,u),lean,v.roll()*(1-u),v.spin()*(1-u),MIDDLE,1);
    }
    /** Sunk in the rock at {@code at} (blocks: SUNK down, a little leaned back); risen out of it as it crumbles. */
    static Body inRock(Vec3d at,float since,float freed){
        float out=Float.isNaN(freed)?0:smooth((since-freed)/.3f);
        return new Body(at.add(0,-SUNK*(1-out),0),5*(1-out),0,0,MIDDLE,1-out);
    }
    static boolean dead(Entity e){return e instanceof LivingEntity l&&l.isDead();}
    /**
     * Where the one struck is shown this frame (null if none: as they really are): through the cutscene, where it puts
     * them; killed by its last blow, lying where it drove them; once it is over, sunk in the rock until it crumbles and
     * a moment after (they come up out of it); cut short, from where it had them back to where they are.
     */
    public static Body shown(Entity e,float delta){
        var b=struck(e);
        if(b!=null){
            float t=b.age(delta),over=b.over();
            if((b.killed||dead(e))&&t>=FINAL-.05f)return lying(b,Math.min(t,FINAL+1));
            if(t<over)return victim(b,t);
            Vec3d real=e.getLerpedPos(delta);
            if(b.cut){
                float k=smooth((t-over)/.25f);if(k>=1)return null;
                var at=victim(b,over);
                return new Body(at.feet().lerp(real,k),at.lean()*(1-k),at.roll()*(1-k),at.spin()*(1-k),at.pivot(),1-k);
            }
        }
        var r=rockOf(e);
        if(r!=null){
            float since=r.age(delta);
            var body=inRock(r.at,since,r.crumbled(delta)?r.freed():Float.NaN);
            if(body.hold()<=.001f)return null;
            // (2.176.0) up out of it to where they really are as it crumbles (an evasive takes them off at once)
            if(body.hold()<1)body=new Body(body.feet().lerp(e.getLerpedPos(delta),1-body.hold()),body.lean(),body.roll(),body.spin(),body.pivot(),body.hold());
            return body;
        }
        // its word not come yet: held as the cutscene left them, a moment
        if(b!=null&&!b.killed&&b.age(delta)<b.over()+.6f)return inRock(b.rock,b.age(delta)-FUSED,Float.NaN);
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
            if(t<b.over())return ROCK_CLEAR*smooth((t-FUSE)/(FUSED-FUSE));
            if(b.cut)return 0;
        }
        var r=rockOf(e);
        if(r!=null)return ROCK_CLEAR*(r.crumbled(delta)?1-smooth((r.age(delta)-r.freed())/.3f):1);
        return b!=null&&b.age(delta)<b.over()+.6f?ROCK_CLEAR:0;
    }
    /** How much farther out a number on one in the rock is put (blocks: past its pieces, from in front of them). */
    static final double ROCK_CLEAR=.6;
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
    static Vec3d chest(Beat b,Body v){return point(b,v,0,1.15);}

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
     * cutscene the punch held as it lands, its guard, the pose it strikes as it glares at them, the rush (E's fists),
     * drawn back loaded (its fist by its head), the last blow thrown down into them and held, reaching its fist out over
     * them as it mends the ground, its guard.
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
        float s;
        if(t<GLARE-.12f){
            // from its punch held as it lands, or as far back to its guard as it had gone when the cutscene's word came (late)
            float gone=b.sceneAt>LANDS?back(b,b.sceneAt):0;
            s=smooth((t-Math.max(LANDS+STOP,b.sceneAt))/.3f);w[DORA]+=(1-gone)*(1-s);w[GUARD]+=gone*(1-s)+s;return;
        }
        if(t<RUSH_FIRST-.32f){s=smooth((t-(GLARE-.12f))/.34f);w[GUARD]+=1-s;w[HERO]+=s;return;}
        if(t<BARRAGE_FROM){s=smooth((t-(RUSH_FIRST-.32f))/(BARRAGE_FROM-(RUSH_FIRST-.32f)));w[HERO]+=1-s;w[GUARD]+=s;return;}
        if(t<WIND){DiamondRush.barrage(t-BARRAGE_FROM,b.seed,w,1);return;}
        if(t<FINAL-STRIKE){s=smooth((t-WIND)/.25f);DiamondRush.barrage(WIND-BARRAGE_FROM,b.seed,w,1-s);w[DORA_WIND]+=s;return;}
        if(t<FINAL){s=(float)Math.pow((t-(FINAL-STRIKE))/STRIKE,1.6);w[DORA_WIND]+=1-s;w[DORA]+=s;return;}
        if(t<FINAL+.45f){w[DORA]+=1;return;}
        // as it mends the ground: its fist held out over them, opened a little to its guard, then its guard
        s=smooth((t-(FINAL+.45f))/.4f);float g=smooth((t-(FUSED+.15f))/.35f);
        w[DORA]+=(1-.35f*s)*(1-g);w[GUARD]+=.35f*s*(1-g)+g;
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
    /** How big its arms are at {@code t}: a little bigger for its punch, bigger through the rush. */
    static float armSize(Beat b,float t){
        float punch=1+(DiamondPunch.ARMS-1)*smooth(t/DiamondRush.RISE);
        if(!b.scene)return punch;
        float rush=smooth((t-(BARRAGE_FROM-.15f))/.2f)*(1-smooth((t-WIND)/.3f));
        return punch+(ARMS-punch)*rush;
    }
    /** How far in front of its user it stands for its opening punch (its fist goes BITE into the first one in its way). */
    static float place(Beat b){
        if(Float.isNaN(b.aim))return AHEAD;
        return MathHelper.clamp(b.aim+BITE-DiamondPunch.fistReach(),NEAR,FAR);
    }
    /** How far it rises over them for its last blow at {@code t} (blocks), and back down as it mends the ground. */
    static float rise(float t){return RISE*smooth((t-WIND)/.35f)*(1-smooth((t-(FINAL+.35f))/.5f));}
    /** How far forward it leans at {@code t} (degrees about its waist): into its last blow, upright again after. */
    public static float lean(Beat b,float t){
        if(!b.scene)return 0;
        float in=smooth((t-(WIND+.1f))/(FINAL-STRIKE-(WIND+.1f)))*.55f+.45f*smooth((t-(FINAL-STRIKE))/STRIKE);
        // (and upright again as it goes back, cut short: it stops showing then)
        return LEAN*in*(1-smooth((t-(FINAL+.4f))/.5f))*(1-smooth((t-leaves(b))/RETURN));
    }
    /** How far ahead of its feet its fists land (blocks along its way, at its size 1): the rush's, or its last blow's leaned into them. */
    static double reach(Beat b,float t){
        double rush=DiamondRush.fistReach();
        float[] f=DiamondRush.grown(DORA,1,DiamondPunch.ARMS);
        double l=Math.toRadians(lean(b,t)),waist=CrazyDiamondRenderer.WAIST,dora=f[0]*Math.cos(l)+(f[2]-waist)*Math.sin(l);
        float k=smooth((t-WIND)/.4f);
        return rush+(dora-rush)*k;
    }
    /** How far ahead of its user it stands in the cutscene at {@code t}: so that its fists land BITE into the one struck. */
    static double ahead(Beat b,float t){
        double v=base(b,Math.min(t,FINAL)).subtract(b.from).dotProduct(b.f)-.3;
        return Math.max(NEAR,v-reach(b,t)+BITE);
    }
    /** Where its feet are in the cutscene at {@code t} (its user's feet, its way). */
    static Vec3d standFeet(Beat b,float t){
        return b.from.add(b.f.multiply(ahead(b,t))).add(0,StandPresence.UP+DiamondRush.RAISE+rise(t),0);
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
        float driveL=b.scene&&t>=BARRAGE_FROM&&t<WIND+.1f?DiamondRushHits.drive(0,t-BARRAGE_FROM,b.seed,WIND-BARRAGE_FROM):0;
        float driveR=b.scene&&t>=BARRAGE_FROM&&t<WIND+.1f?DiamondRushHits.drive(1,t-BARRAGE_FROM,b.seed,WIND-BARRAGE_FROM):0;
        look.armL=look.armL*(1-in)+size*(1+DiamondRush.STRETCH*left+driveL)*in;
        look.armR=look.armR*(1-in)+size*(1+DiamondRush.STRETCH*right+driveR)*in;
        shape.engage=engage(b,t);shape.yaw=b.yaw;shape.side=0;shape.inward=0;
        float ahead=place(b),raise=DiamondRush.RAISE;
        if(b.scene){
            // from where its punch landed to where the cutscene has it, as the one struck is knocked back (from when the
            // cutscene's word came: heard late, it takes over from there, not with a jump)
            float k=smooth((t-Math.max(LANDS,b.sceneAt))/.3f);
            ahead+=((float)ahead(b,t)-ahead)*k;
            raise+=rise(t)*k;
        }
        shape.ahead=ahead;shape.raise=raise;
        return true;
    }
    /** How much brighter its aura burns at {@code t}: as it winds up its punch, through the rush, loading its last blow, mending. */
    static float glow(Beat b,float t){
        float open=.5f*wind(t)*(1-smooth((t-LANDS)/.3f));
        if(!b.scene)return open;
        return (open+.45f*barrage(t)+.3f*smooth((t-(GLARE-.1f))/.3f)*(1-smooth((t-BARRAGE_FROM)/.2f))
            +.8f*smooth((t-WIND)/.45f)*(1-smooth((t-FINAL)/.3f))+.55f*smooth((t-MEND)/.2f)*(1-smooth((t-FUSED)/.4f)))*(1-smooth((t-leaves(b))/RETURN));
    }
    /**
     * Afterimage {@code i} of its flying arms through the rush (DiamondRush's ten, pink, each throwing its fists a
     * little behind the body's): its stances and its arms' sizes into {@code into}, and how strongly it shows (0: not).
     */
    static float phantom(Beat b,int i,float delta,CrazyDiamondLook into){
        if(!b.scene||i>=DiamondRush.PHANTOMS.length)return 0;
        float t=b.age(delta);
        float show=smooth((t-BARRAGE_FROM-.08f)/.1f)*(1-smooth((t-WIND)/.1f))*DiamondRush.PHANTOMS[i][4]*.85f;
        if(show<=0)return 0;
        var w=into.weights;java.util.Arrays.fill(w,0);
        DiamondRush.barrage(t-BARRAGE_FROM-DiamondRush.PHANTOMS[i][0],b.seed+101*(i+1),w,1);
        float left=DiamondRush.out(w,DiamondRush.LEFT),right=DiamondRush.out(w,DiamondRush.RIGHT);
        into.armL=ARMS*(1+DiamondRush.STRETCH*left);into.armR=ARMS*(1+DiamondRush.STRETCH*right);
        into.showL=smooth(left);into.showR=smooth(right);
        return show;
    }

    // ───────────────────────────── its user and the one struck's limbs ─────────────────────────────

    static final R6.Pose STAND=R6.pose().rArm(-84,10).lArm(-84,-10);
    /** Its user glares too, the right arm thrust out pointing at them. */
    static final R6.Pose POINT=R6.pose().rArm(2,6).lArm(-74,-20).head(0,-4,0);
    /** Through the rush: fists clenched at their sides, squared up. */
    static final R6.Pose SQUARED=R6.pose().rArm(-62,24).lArm(-62,-24).head(0,4,0);
    /** The last blow: the right fist thrust down and out with the stand's. */
    static final R6.Pose THRUST=R6.pose().rArm(-16,8).lArm(-58,-30).head(0,10,0);
    /** Mending: the right hand held out low over them, open. */
    static final R6.Pose MENDING=R6.pose().rArm(-28,14).lArm(-80,-12).head(0,8,0);
    static final Anim USER=Anim.of(
        Anim.k(LANDS+.1,STAND),Anim.k(GLARE-.1,STAND),Anim.k(GLARE+.22,POINT,Anim.Ease.OUT),Anim.k(RUSH_FIRST-.3,POINT),Anim.k(RUSH_FIRST+.05,SQUARED),
        Anim.k(WIND,SQUARED),Anim.k(FINAL-.12,SQUARED.rArm(-40,30)),Anim.k(FINAL+.05,THRUST,Anim.Ease.OUT),Anim.k(FINAL+.45,THRUST),
        Anim.k(MEND+.1,MENDING),Anim.k(FUSED+.2,MENDING),Anim.k(END,STAND));
    /** Its user's elbows (degrees: their right, their left) at the keys: fists bent up squared, straight thrusting. */
    static final float[][] USER_ELBOW={{GLARE-.1f,0},{GLARE+.22f,-6},{RUSH_FIRST-.3f,-6},{RUSH_FIRST+.05f,-72},{WIND,-72},{FINAL-.12f,-95},{FINAL+.05f,-8},{FINAL+.45f,-8},{MEND+.1f,-20},{FUSED+.2f,-20},{END,0}};
    static final float[][] USER_LEFT_ELBOW={{RUSH_FIRST-.3f,0},{RUSH_FIRST+.05f,-72},{WIND,-72},{FINAL+.05f,-40},{MEND+.1f,0}};
    // the one struck
    static final R6.Pose STRUCK=R6.pose().rArm(-26,44).lArm(-26,-44).head(0,-14,0);
    static final R6.Pose COWER=R6.pose().rArm(-6,-26).lArm(-6,26).head(0,16,0);
    static final R6.Pose RUSHED=R6.pose().rArm(-22,92).lArm(-22,-92).head(0,-10,0);
    static final R6.Pose LIMP=R6.pose().rArm(-80,18).lArm(-80,-18).head(0,26,0);
    static final R6.Pose SLAMMED=R6.pose().rArm(30,110).lArm(30,-110).head(0,-22,0);
    /** In the rock: the right arm stuck out to the side, the left down in it, the head thrown back. */
    static final R6.Pose ENCASED=R6.pose().rArm(8,96).lArm(-82,-10).head(0,-24,0);
    static final Anim STRUCK_BODY=Anim.of(
        Anim.k(LANDS,STAND),Anim.k(LANDS+STOP+.08,STRUCK,Anim.Ease.OUT),Anim.k(GLARE-.1,STRUCK),Anim.k(GLARE+.25,COWER),Anim.k(BARRAGE_FROM,COWER),
        Anim.k(BARRAGE_FROM+.2,RUSHED),Anim.k(WIND,RUSHED),Anim.k(WIND+.3,LIMP),Anim.k(FINAL,LIMP),Anim.k(FINAL+.15,SLAMMED,Anim.Ease.OUT),
        Anim.k(FUSE,SLAMMED),Anim.k(FUSED,ENCASED));
    static final float[][] STRUCK_ELBOW={{GLARE-.1f,0},{GLARE+.25f,-110},{BARRAGE_FROM,-110},{BARRAGE_FROM+.2f,-18},{WIND,-18},{WIND+.3f,-6},{FINAL+.1f,-14},{FUSED,-4}};
    static final float[][] STRUCK_KNEE={{WIND,0},{WIND+.3f,14},{FINAL,14},{FINAL+.1f,48},{FUSE,40},{FUSED,0}};

    static float keyed(float[][] keys,float t){
        if(t<=keys[0][0])return keys[0][1];
        for(int i=1;i<keys.length;i++)if(t<=keys[i][0])return keys[i-1][1]+(keys[i][1]-keys[i-1][1])*smooth((t-keys[i-1][0])/(keys[i][0]-keys[i-1][0]));
        return keys[keys.length-1][1];
    }
    /** Its user's body at {@code t} on the beatdown's clock. */
    public static MotionPose user(float t){
        var p=USER.frame(t).joints();
        p.elbow[0]=keyed(USER_ELBOW,t);p.elbow[1]=keyed(USER_LEFT_ELBOW,t);
        // shaking with anger through the rush
        float shake=barrage(t);
        p.joint[MotionPose.RIGHT_ARM][0]+=shake*2.5f*(float)Math.sin(t*53);p.joint[MotionPose.LEFT_ARM][0]+=shake*2.5f*(float)Math.sin(t*49+1);
        return p;
    }
    /** The one struck's limbs at {@code t}: their arms, legs and head jerked by each of the rush's fists as it lands. */
    public static MotionPose struck(Beat b,float t){
        var p=STRUCK_BODY.frame(t).joints();
        float e=keyed(STRUCK_ELBOW,t),k=keyed(STRUCK_KNEE,t);
        p.elbow[0]=p.elbow[1]=e;p.knee[0]=k;p.knee[1]=k*.85f;
        float jr=0,jl=0,lr=0,ll=0,pitch=0,yaw=0,roll=0;
        int n=fists(b,t);
        for(int i=Math.max(0,n-3);i<n;i++){
            float j=kick(t,fistAt(b,i),.06f)*(DiamondRushHits.heavy(i,b.seed)?1.5f:1);int s=b.seed+i*131;
            int side=DiamondRushHits.side(i),h=DiamondRushHits.height(fistStance(b,i));
            jr+=(float)(Ease.hash(s)-.5)*44*j;jl+=(float)(Ease.hash(s+1)-.5)*44*j;
            lr+=(float)(Ease.hash(s+2)-.5)*22*j;ll+=(float)(Ease.hash(s+3)-.5)*22*j;
            float x=(float)Ease.hash(s+4);
            if(h==1){yaw+=side*(16+8*x)*j;pitch-=(7+5*x)*j;roll-=side*(5+4*x)*j;}
            else if(h==0){pitch+=(6+5*x)*j;yaw+=side*5*j;}
            else{pitch+=(11+6*x)*j;yaw+=side*4*j;}
        }
        p.joint[MotionPose.RIGHT_ARM][0]+=jr;p.joint[MotionPose.LEFT_ARM][0]+=jl;
        p.joint[MotionPose.RIGHT_LEG][0]+=lr;p.joint[MotionPose.LEFT_LEG][0]+=ll;
        p.joint[MotionPose.HEAD][0]+=pitch;p.joint[MotionPose.HEAD][1]+=yaw;p.joint[MotionPose.HEAD][2]+=roll;
        return p;
    }
    /** The one struck's limbs held in the rock ({@code since} seconds after it closed, {@code freed} when it crumbled or NaN): its pose, eased back to standing as they come out of it. */
    static MotionPose encasedPose(float since,float freed){
        var p=STRUCK_BODY.frame(FUSED+1).joints();
        p.elbow[0]=p.elbow[1]=-4;
        // straining against it now and then
        float strain=(float)Math.max(0,Math.sin(since*2.3))*.6f;
        p.joint[MotionPose.RIGHT_ARM][0]+=4*strain*(float)Math.sin(since*31);p.joint[MotionPose.HEAD][1]+=8*strain*(float)Math.sin(since*1.7);
        if(Float.isNaN(freed))return p;
        float u=smooth((since-freed)/.35f);if(u<=0)return p;
        var stand=STRUCK_BODY.frame(LANDS).joints();
        for(int i=0;i<p.joint.length;i++)for(int j=0;j<3;j++)p.joint[i][j]+=MathHelper.wrapDegrees(stand.joint[i][j]-p.joint[i][j])*u;
        p.elbow[0]*=1-u;p.elbow[1]*=1-u;
        return p;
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
            if((s.killed||dead(e))&&t>=FINAL-.05f)return struck(s,Math.min(t,FINAL+.3f));
            if(t>=LANDS&&t<s.over())return struck(s,t);
            if(s.cut)return null;
        }
        var r=rockOf(e);
        if(r!=null){float since=r.age(delta);return encasedPose(since,r.crumbled(delta)?r.freed():Float.NaN);}
        if(s!=null&&!s.killed&&s.age(delta)<s.over()+.6f)return encasedPose(s.age(delta)-FUSED,Float.NaN);
        return null;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /** A shot: where the eye is, what it looks at, its lens (degrees). */
    record Shot(Vec3d eye,Vec3d look,double fov){}
    /** When each shot begins (and the last ends: the cutscene's end). */
    static final float[] CUTS={LANDS,GLARE,RUSH_SOUND,3.7f,5f,WIND,FINAL-.06f,MEND+.05f,FUSED+.1f};
    static float u(float t,float a,float b){return smooth((t-a)/(b-a));}
    /**
     * The shot at {@code t} (its user's and the one struck's): steady, each moving slowly within itself and cut on the
     * beats of the sound; what it looks at goes with the bodies (the one struck without each fist's jolt, the stand where
     * it stands).
     * <ol>
     * <li>The blow lands: low beside the one struck as they are knocked back, pushing in.</li>
     * <li>The glare: from the one struck's own eyes (they are not drawn), up at the stand's face as it strikes its pose over them.</li>
     * <li>The rush: wide from the side, the two across the frame, the stand's fists and their afterimages, drifting along.</li>
     * <li>High off the stand's right side, down past its head at the one struck's face under its fists (its back clear of them).</li>
     * <li>Low on the ground beside the one struck, up the line at the stand's fists coming in.</li>
     * <li>It draws back: from the side, low, between the two, at its wind-up with the one struck in the frame.</li>
     * <li>The last blow: high over the one struck, down at them as it drives them into the ground.</li>
     * <li>The mending: well off to their front and side, high enough that the chunks flying back pass clear of the lens, slowly round.</li>
     * <li>The rock: off to its front, the one struck in it to the shoulders, the stand going back; then swung round its
     * user (or the one struck) back to the gameplay camera ({@link #orbit}).</li>
     * </ol>
     */
    static Shot at(Beat b,float t){
        Vec3d v=base(b,Math.min(t,FINAL+1)),s=standFeet(b,t),mid=v.lerp(s,.5);
        double h=StandPresence.UP;
        if(t<CUTS[1]){float k=u(t,CUTS[0],CUTS[1]);
            return new Shot(b.at(v,-1.25-.2*k,.62,2.7-.35*k),b.at(v,-.65,1.12,0),60-6*k);}
        if(t<CUTS[2]){float k=u(t,CUTS[1],CUTS[2]);
            // from the one struck's own eyes (not drawn: hidden), a little under them, up at its face as it strikes its pose over them
            return new Shot(point(b,victim(b,t,false),0,GLARE_EYE),b.at(s,0,1.5+h,0),56-6*k);}
        if(t<CUTS[3]){float k=u(t,CUTS[2],CUTS[3]);
            return new Shot(b.at(mid,-.55+1.1*k,1.25,4.3),b.at(mid,-.2+.4*k,1.12,0),54);}
        if(t<CUTS[4]){float k=u(t,CUTS[3],CUTS[4]);
            return new Shot(b.at(s,-1.45+.2*k,2.85+h,2.55),b.at(v,0,1.3,0),46-3*k);}
        if(t<CUTS[5]){float k=u(t,CUTS[4],CUTS[5]);
            return new Shot(b.at(v,-.25-.25*k,.55,-2.7),b.at(mid,0,1.3,0),56-3*k);}
        if(t<CUTS[6]){float k=u(t,CUTS[5],CUTS[6]);
            return new Shot(b.at(mid,.25,.7+.2*k,3.75-.25*k),b.at(s,.6,1.3+h,0).lerp(b.at(v,0,1.35,0),.25),52-4*k);}
        if(t<CUTS[7]){float k=u(t,CUTS[6],CUTS[7]);
            return new Shot(b.at(v,2.4+.2*k,3.7+.2*k,2.0),b.at(v,-.9,.95,0),62);}
        if(t<CUTS[8]){float k=u(t,CUTS[7],CUTS[8]);
            return new Shot(b.at(v,-4.15-.3*k,2.6+.1*k,3.8-.35*k),b.at(v,0,1.05,0),48);}
        float k=u(t,CUTS[8],END);
        return new Shot(b.at(v,-2.9-.45*k,1.5+.15*k,3.05+.35*k),b.at(v,0,.78,0),52-2*k);
    }
    /** How high on the one struck's body the glare's eye is (blocks over their feet, as they lean): their throat, under their eyes, looking up. */
    static final double GLARE_EYE=1.4;
    /** Whether the shot at {@code t} is from inside the one struck (the glare's, from their own eyes): they are not drawn while it is this client's camera. */
    static boolean inside(float t){return t>=CUTS[1]&&t<CUTS[2];}
    /** A blow's jolt on the camera: the eye shaken (blocks, to the right and up of the view), its roll (degrees) and the lens closing in (degrees). */
    record Jolt(double right,double up,float roll,double lens){static final Jolt NONE=new Jolt(0,0,0,0);}
    /** The jolts at {@code t}: the opening blow, each heavy fist of the rush, the last blow (hardest) and the rock closing. */
    static Jolt jolt(Beat b,float t){
        float open=kick(t,LANDS,.12f),last=kick(t,FINAL,.22f),closed=kick(t,FUSED,.14f),rush=0;
        int n=fists(b,t);
        for(int k=Math.max(0,n-3);k<n;k++)if(DiamondRushHits.heavy(k,b.seed))rush+=kick(t,fistAt(b,k),.07f);
        double ph=t*71;
        double right=.06*open*Math.cos(ph)+.022*rush*Math.cos(ph*1.3)+.15*last*Math.cos(ph*.9)+.035*closed*Math.cos(ph*1.1);
        double up=.035*open*Math.sin(ph*1.2)+.016*rush*Math.sin(ph)+.11*last*Math.sin(ph*1.15)+.025*closed*Math.sin(ph*.8);
        float roll=1.4f*open*(float)Math.sin(ph*.7)+2.8f*last*(float)Math.sin(ph*.6);
        double lens=4*open+1.2*rush+9*last+2*closed;
        if(open+last+closed+rush<.001f)return Jolt.NONE;
        return new Jolt(right,up,roll,lens);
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
            sy+=(float)(jolt.right()*StandBeatdown.JOLT_TURN);sp-=(float)(jolt.up()*StandBeatdown.JOLT_TURN);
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
    /**
     * Whether {@code e} is not drawn this frame: the one struck while this client's camera is the cutscene's and its shot
     * is from inside them (the glare's, from their own eyes).
     */
    public static boolean hidden(Entity e){
        var b=cinematic();if(b==null||shotEye==null||b.victimId==null)return false;
        if(b.victim!=e.getId()||!b.victimId.equals(e.getUuid()))return false;
        var mc=MinecraftClient.getInstance();float t=b.age(mc.getTickDelta());
        if(t>=b.over()||mc.gameRenderer.getCamera().getPos().squaredDistanceTo(shotEye)>.05*.05)return false;
        return inside(t);
    }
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
    /** How high the black bars are this frame (share of the screen's height each): in as its blow lands, out as it ends. */
    public static float bars(float delta){
        var b=cinematic();if(b==null)return 0;
        return bars(b,b.age(delta));
    }
    static float bars(Beat b,float t){
        float in=Ease.unit(t,LANDS,LANDS+BARS_IN);
        float c=1.7f,w=in-1,ein=in>=1?1:1+w*w*((c+1)*w+c);
        float out=smooth((t-(b.over()-BARS_OUT+.05f))/BARS_OUT);
        return Math.max(0,BAR*ein*(1-out));
    }
    /** For the capture tools: this player's beatdown ("age,scene,ended,cut,landed,met,broke,stopped,killed"), or null. */
    public static String describe(PlayerEntity p,float delta){
        var b=BEATS.get(p.getUuid());if(b==null)return null;
        float t=b.age(delta);
        return String.format(java.util.Locale.ROOT,"%.3f,%d,%d,%d,%d,%d,%d,%d,%d",t,b.scene?1:0,Float.isNaN(b.ended)?0:1,b.cut?1:0,b.landed()?1:0,b.met,b.broke?1:0,Float.isNaN(b.stopped)?0:1,b.killed?1:0);
    }
    /** For the capture tools: the rock round {@code e} ("since,freed,crumbled") or "none". */
    public static String rockDescribe(Entity e,float delta){
        var r=rockOf(e);if(r==null)return encased(e)?"scene":"none";
        return String.format(java.util.Locale.ROOT,"%.2f,%.2f,%d",r.age(delta),r.freed(),r.crumbled(delta)?1:0);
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
