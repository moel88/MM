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
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import dev.sangwoo.celestialfall.stand.StoneFreeBeatdown;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import dev.sangwoo.celestialfall.stand.StoneFreeStance;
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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;

/**
 * Stone Free's G, its beatdown, as this client draws it. (2.212.0, user request: "이제 G스킬 비트다운을 만들자 내가 아이디어가
 * 생각이 안 나서 그러는데 이 영상을 참고해서 너가 창작해서 비트다운을 만들어줘", with a clip; the storyboard I drew from it
 * answered "이대로 (추천)", its end "꿰매 붙이기만, 바로 풀림", its numbers Crazy Diamond's, its sound "영상 소리를 쓰는데
 * 자연스럽게".) The server says when its opening punch begins, whether anything came of it, when the cutscene starts (its
 * user, the one struck, where everyone is: where they are knocked, where they are sewn and the way out of what they are
 * sewn to) and ends (StoneFreeBeatdown); everything between is drawn from the beatdown's own clock (seconds from the
 * punch's start), every part of it on the clip's sound (stone_free_beatdown, tools/stand/cut_stone_beatdown.py).
 * <p>
 * Its scenes, the storyboard's: ① its user glows and the stand draws its right fist back, light swirling into it; ② its
 * forearm runs out on thread (R's) into their face, a white crescent of air and a little blood, and they are knocked back,
 * dazed; ③ its user names it, the stand leaning in on their shoulder (from in front, closing in slowly; (2.213.0, the
 * user: "불 이펙트는 넣지말고") no flame: the camera alone shaken on the boom); ④ its user's eyes, close; ⑤ the rush, its
 * fists and its pale arms run out on thread from every side pounding them, each fist jerking them, then (2.213.0, the
 * user: "크레이지 다이아몬드처럼 1인칭으로 때리게", "그 전부 1인칭으로 만들지말고 영상처럼 만들어") ⑤′ the clip's shot
 * of their face, from right in front of it, its fists shot into it out of every edge of the tipped frame (StoneFlurry);
 * ⑥ its user from where they are struck as the rush ends and both draw back for the last blow, the stand behind them (its
 * painted background: speed lines across it, StoneStage); ⑦ the last blow, its arm run out on thread, throws them up and
 * back, the camera going up with them (lines down it); ⑧ its threads chase them up and wind round them; ⑨ yanked down,
 * they are slammed into the wall behind them (none there: the ground) and sewn to it; ⑩ close by them bound, its user
 * beyond. They are let go there as it ends. StoneBeatdownRender draws its threads and stitches, StoneBeatdownFx its light.
 * <p>
 * (2.214.0, the user: "이 장면은 다 넣었으면 좋겠는데", with the clip's last 12 seconds; asked, "맞아, 이대로", "원작처럼
 * 길게, 대사 소리까지", "컷씬 화면에서만 가까이") ⑤ ⑥ ⑦ ⑧ ⑩ are the clip's own shots: ⑤ from its user's left, their face
 * large on the right, the stand (now at their right front, turned in to the one it pounds) in the middle, the one struck on
 * the left; ⑥ its user from where they are struck, the stand behind them at their left shoulder (drawn there on its
 * camera alone); ⑦ and ⑧ from in front of them, frontal all the way up their flight, their arms flung out (the stand,
 * behind the lens, not drawn), the lines down behind them; ⑩ their two faces, theirs large on the left from beside and
 * before it, its user's glaring up at them beyond on the right, its user (and the stand behind them) drawn standing close by them
 * on its camera alone, going back to where they are as the camera comes back; it runs on through its user's line to them
 * in the clip's sound ("이 교도소에 상하 관계가 있다면 따라야지"), and they are let go then.
 */
public final class StoneBeatdown {
    // ───────────────────────────── its moments (seconds from the punch's start) ─────────────────────────────

    /** The opening punch lands (the cutscene begins). */
    static final float LANDS=StoneFreeRules.BEAT_CUT/20f;
    /** The opening punch (R's, its wind-up slower: every moment after it R's own 0.2 s later): wound up, loaded, thrown out straight, its thread running out, held, wound back in, in its guard again. */
    static final float WOUND=.5f,LOAD=.54f,THROWN=.66f,RUN=.6f,HELD=1.04f,REELED=1.36f,GUARDED=StoneFreeRules.BEAT_OPENER_LENGTH/20f;
    /** Stopped short: back to its guard over STOPPED; it lingers LINGER before it goes back over RETURN; its stances take over over TAKE. */
    static final float STOPPED=.15f,LINGER=.12f,RETURN=.4f,TAKE=.1f;
    /** The opening blow's hit-stop, and when they have been knocked back to where they are held. */
    static final float STOP=.06f,KNOCKED=LANDS+.42f;
    /** The clip's sound begins (StoneFreeRules.BEAT_SOUND: the cut to ③). */
    static final float SOUND=StoneFreeRules.BEAT_SOUND/20f;
    /**
     * The clip's cuts on its sound: ③ its naming (NAME), its boom (FLARE: (2.213.0) the camera shaken), the name said (VOICE
     * to VOICED); ④ its user's eyes (EYES); ⑤ the rush (RUSH, and its face shot, ⑤′, from RUSH2); ⑥ the two from the side
     * (SIDE); ⑦ the last blow throwing them up (FLY); ⑧ its threads winding round them (SPIRAL); ⑨ yanked down and slammed
     * in (YANK, SLAM); ⑩ close by them bound (CLOSE). (2.217.0, the user's notes on the clip: its A, B and C as long as the
     * clip has them: ⑤ through the fence a second (before, 0.72), ⑤′ their face 0.7, ⑥ from beside its user to the last
     * blow's swing, cut on it (FLY just after FINAL: before, ⑥ ended on its rearing back, a beat before the last blow).)
     */
    static final float NAME=SOUND,FLARE=1.45f,VOICE=2.02f,VOICED=2.75f,EYES=2.91f,RUSH=3.53f,RUSH2=4.55f,SIDE_FROM=5.25f,FLY=6.58f,SPIRAL=7.97f,YANK=8.72f,SLAM=8.93f;
    /**
     * (2.216.0, the user: "너가 저 원본 영상을 보고 제대로 분석하고 처음부터 다시 만들어", the clip looked at again cut by cut)
     * The clip's own cuts after the rush: ⑦ and ⑧ are one shot (its D and E, 26.43 to 28.88 s: in front of them all the way
     * up their flight, its threads flying in round them, yanked down out of it); ⑨ its wide shot of them slammed in and
     * sewn (WIDE: its F, 28.88 s); ⑩ the two faces (CLOSE: its G, 29.83 s; before, 9.72). (2.217.0) ⑨ from the hall as
     * they are yanked face first into the fence (WIDE a moment before they hit it: before, 8.9).
     */
    static final float WIDE=8.85f,CLOSE=9.85f;
    /** The stand leant in on its user by LEANED, off to the rush by TO_RUSH. */
    static final float LEANED=1.62f,TO_RUSH=2.95f,AT_RUSH=3.45f;
    /**
     * (2.215.0) It goes back from its opening punch to its user's shoulder from MOVE_FROM to MOVE_TO (round the cut to ③:
     * there as ③ opens), floating up ARC (blocks) on the way.
     */
    static final float MOVE_FROM=NAME-.3f,MOVE_TO=NAME+.06f;static final double ARC=.12;
    /** (2.215.0) When it starts back to its user's shoulder: MOVE_FROM, or as late as the cutscene was heard of (it was in its punch until then). */
    static float moveFrom(Beat b){return Math.max(MOVE_FROM,b.sceneAt);}
    /** The rush's fists: from FISTS_FROM one every StoneRush.HALF (the first lands as the server's first blow does, FIRST), until it draws back. */
    static final float FIRST=StoneFreeRules.BEAT_RUSH_FIRST/20f,FISTS_FROM=FIRST-.074f;
    /**
     * Drawn back and loaded for its last blow; the last blow lands (FINAL), held a moment on it (its hit-stop). (2.217.0,
     * the user's notes: "7.00초 전후 보라색 동심원과 뜸 들이는 자세가 러시를 끊어 ... 강타를 예고하려면 마지막 팔을 한 번만
     * 더 깊이 당겨") Its fists fly on to the last quarter second and it draws back once, quickly and deeper, into the last
     * blow (before, 6.12 and 6.36: a third of a second drawn back, loading).
     */
    static final float DRAW=6.24f,LOADED=6.36f,FINAL=StoneFreeRules.BEAT_FINAL/20f,FINAL_STOP=.06f;
    /** Its threads thrown after them (from CAST_FROM, out by CAST); its pose once they are sewn (HERO_FROM to HERO_AT). */
    static final float CAST_FROM=7.7f,CAST=7.97f,HERO_FROM=9.2f,HERO_AT=9.6f;
    /** The server sews them (they are put there: StoneFreeRules.BEAT_SEWN). */
    static final float SEWN=StoneFreeRules.BEAT_SEWN/20f;
    /**
     * (2.214.0, the user: "원작처럼 길게, 대사 소리까지") Its user's line to them sewn there on the clip's sound, "이 교도소에
     * 상하 관계가 있다면 따라야지" (from LINE to LINE_END).
     */
    static final float LINE=10.78f,LINE_END=14.24f;
    /**
     * It is over (they are let go), the stand going back from LEAVE; (2.215.0, the user's pick: "끝은 날지 않고 바로
     * 제자리") the camera cut straight back to the gameplay one as it is over, its user and its stand where they are
     * (before, over 0.3 seconds the camera swung back and they slid through the air back to their places, its stand
     * with them), its stand back at its user's shoulder at once (CUT_BACK).
     */
    static final float END=StoneFreeRules.BEAT_END/20f,LEAVE=END-.4f;
    /** How long they take to be let go to where they are once it is over (seconds), and once it is cut short. */
    static final float RELEASE=.35f,CUT_RELEASE=.25f;

    // ───────────────────────────── its sizes (blocks) ─────────────────────────────

    static final float MIDDLE=StandBeatdown.MIDDLE,FACE=StandBeatdown.FACE;
    /**
     * (2.217.0, the user's notes: "1차로 이펙트를 꺼놓고 A, B, C, D, F, G의 자세와 카메라부터 잡아줘") For the capture tools
     * alone (-Dbotand.shots.nofx): its poses and its camera bare, its light, its threads, its afterimages, its lines and its
     * jolts left out, its painted shots plain.
     */
    static final boolean BARE=Boolean.getBoolean("botand.shots.nofx");
    static final double EYES_UP=1.62,CHEST=1.18;
    /** How far its fist bites into them. */
    static final float BITE=StonePunch.BITE;
    /** The arms' sizes: its punch's, its rush's, its last blow's. */
    static final float PUNCH_ARMS=StonePunch.ARMS,RUSH_ARMS=StoneRush.ARMS,FINAL_ARMS=1.12f;
    /**
     * Where its right fist rests on its user's left shoulder as it leans in on them (blocks: to their left, up, ahead).
     * (2.216.0) Their left, the clip's (before, its left fist on their right shoulder).
     */
    static final double SHOULDER_LT=.3,SHOULDER_UP=1.62,SHOULDER_FW=-.02;
    /** How far back it rears to load its last blow, how far in it steps throwing it. */
    static final double REAR=.35,LUNGE=.22;
    /** Its pose once they are sewn: round from its user's way to their right (degrees), how far out. */
    static final float HERO_SIDE=38,HERO_OUT=1.05f;
    /**
     * (2.214.0) Through the rush it stands this far to the right of the line from its user to them (blocks), turned in to
     * face them: the clip's first shot of the rush (⑤) is from its user's left, their face before the lens, it and the one
     * it pounds beyond it side by side (on the line, it hid them).
     */
    static final double RUSH_SIDE=.75;

    static final int IDLE=StoneFreeStance.IDLE,GUARD=StoneFreeStance.GUARD,HERO=StoneFreeStance.HERO,PUNCH_WIND=StoneFreeStance.PUNCH_WIND,PUNCH=StoneFreeStance.PUNCH,
        LEAN=StoneFreeStance.BEAT_LEAN_L,SEVER_CAST=StoneFreeStance.SEVER_CAST,SEVER_PULL=StoneFreeStance.SEVER_PULL;

    /** A beatdown as this client heard of it: its opening punch, and the cutscene if one came of it. */
    public static final class Beat {
        public final UUID user;public final long start;final long serverAge,received;public final float yaw,aim;final int seed;
        /** Its way and its right (its user's facing). */
        public final Vec3d f,r;
        /** The punch stopped short (its clock then; NaN: not), landed (NaN: not yet), whom it met (-1 no one) and whether it broke their guard. */
        float stopped=Float.NaN,landedAt=Float.NaN;int met=-1;boolean broke;
        /** The cutscene, once it started: the one struck, where everyone is, the way out of what they are sewn to, its damage. */
        boolean scene;public int victim=-1;public UUID victimId;public Vec3d from,victimFrom,hold,pin,normal;public float damage;
        /** The clock when the cutscene was heard of (its stances take over from the punch's from then). */
        float sceneAt;
        /** When it ended (seconds; NaN while it runs), whether it was cut short, whether they were killed. */
        float ended=Float.NaN;boolean cut,killed;
        /** The world tick G is ready again (0: not known). */
        long ready;
        /** Its opening punch drawn here as its user's glow ended (the local player's): its press's tick here, the server's start once told (MIN_VALUE: not yet), and the ready it had before. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** Its sounds: the opening punch's (R's), and the cutscene's (the clip's). */
        final GoldSounds.Run opener=new GoldSounds.Run(OPENER_SOUND),sounds=new GoldSounds.Run(SCENE_SOUNDS);
        /** The opening blow's sound (R's: StandAttack.Heavy), whether it was asked for, and whether this client judged if it strikes. */
        StandAttack.Heavy blow;boolean blowAsked,blowJudged;
        /** Whom this client found first in its way as it began (entity id, -1 no one). */
        int target=-1;
        /** The top of their flight (found once, under whatever is over them; null: not yet). */
        Vec3d apex;
        /** How far behind where the server has them sewn the face of the wall is (found once, at their chest; NaN: not yet). */
        double face=Double.NaN;
        /** This frame's (the stand's): its shoulder, where its fist is thrown to, its knuckles, how far out its thread has run; the frame they were set in. */
        Vec3d shoulder,to,fist;float reach;long frame=-1;
        /** Its right hand where it was last drawn (the world's: its threads go out of it), and the frame. */
        Vec3d hand;long handFrame=-1;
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
        public int seed(){return seed;}
        /** Whether they are sewn to a wall (else to the ground). */
        public boolean wall(){return normal!=null&&Math.abs(normal.y)<.5;}
        /** The way they face once sewn: out of the wall; on the ground, at its user. */
        public float sewnYaw(){return wall()?(float)Math.toDegrees(Math.atan2(-normal.x,normal.z)):yaw+180;}
        /** How far along its way where they are held, and where they are sewn, are from its user (blocks). */
        double holdAlong(){return hold.subtract(from).dotProduct(f);}
        double pinAlong(){return pin.subtract(from).dotProduct(f);}
    }
    private static final Map<UUID,Beat> BEATS=new HashMap<>();
    /**
     * The local player's G as this client predicts it (engine.CastPrediction): the glow begins here as G goes down if it
     * may (CutsceneFlash.predict), its opening punch is thrown here as the glow ends; the server's word binds both. The
     * cutscene is the server's, drawn from its word as for anyone.
     */
    static final dev.sangwoo.celestialfall.engine.CastPrediction PREDICTION=dev.sangwoo.celestialfall.client.engine.EngineClient.register(
        new dev.sangwoo.celestialfall.engine.CastPrediction("stone_free_beatdown",StoneBeatdown::undo));
    /** The world tick here the local player's predicted glow began (MIN_VALUE: none), and the ready G had before it. */
    private static long glowAt=Long.MIN_VALUE,glowPrior;
    static long ticks,frames;
    private static Object world;
    private static boolean heldG;
    private StoneBeatdown(){}

    // ───────────────────────────── its sounds ─────────────────────────────

    /** The opening punch's: R's own (its blow at its 0.1 s), BEAT_OPENER_SOUND ticks in. */
    static final GoldSounds.Cue[] OPENER_SOUND={new GoldSounds.Cue(StoneFreeRules.BEAT_OPENER_SOUND/20f,"stone_free_punch",1)};
    /** The cutscene's: the user's clip's own (the name, its boom, "오라오라…", the last blow, the slam), from the cut to ③. */
    static final GoldSounds.Cue[] SCENE_SOUNDS={new GoldSounds.Cue(SOUND,"stone_free_beatdown",1)};
    /** The opening blow's sound (R's: started BLOW_LEAD before it lands), how loud. */
    static final float BLOW_LEAD=StonePunch.BLOW_LEAD,BLOW_VOLUME=StonePunch.BLOW_VOLUME;

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StoneFreeBeatdown.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();UUID user=b.readUuid();Identifier dim=b.readIdentifier();
            long start=b.readLong(),now=b.readLong();float yaw=b.readFloat();long ready=b.readLong();
            if(!Float.isFinite(yaw))return;
            if(type<=StoneFreeBeatdown.STOPPED||type==StoneFreeBeatdown.GLOW){
                float aim=b.readFloat();int met=b.readInt();boolean broke=b.readBoolean();
                mc.execute(()->{if(heard(mc,dim))punch(user,type,start,now,yaw,ready,aim,met,broke);});
                return;
            }
            int victim=b.readInt();UUID victimId=b.readUuid();
            Vec3d from=vec(b),victimFrom=vec(b),hold=vec(b),pin=vec(b),normal=vec(b);
            float damage=b.readFloat();boolean cut=b.readBoolean(),killed=b.readBoolean();
            if(!finite(from)||!finite(victimFrom)||!finite(hold)||!finite(pin)||!finite(normal)||Math.abs(normal.length()-1)>.01
                ||pin.distanceTo(hold)>StoneFreeRules.BEAT_FLY_WALL+2||now<start||now-start>StoneFreeRules.BEAT_END+200)return;
            mc.execute(()->{
                if(!heard(mc,dim))return;
                if(type==StoneFreeBeatdown.START){
                    var beat=BEATS.get(user);
                    // the cutscene is the server's: one whose punch was drawn here is drawn from its word, as for anyone
                    if(beat==null||!beat.is(start)||beat.here){
                        var old=beat;beat=new Beat(user,start,now-start,yaw,old!=null&&old.is(start)?old.aim:Float.NaN);BEATS.put(user,beat);
                        if(old!=null&&old.is(start)){
                            // its opening punch's sounds go on (they came with the punch's word, or were thrown here)
                            beat.opener.played.or(old.opener.played);beat.blow=old.blow;beat.blowAsked=old.blowAsked;beat.blowJudged=old.blowJudged;beat.target=old.target;
                        }
                    }
                    beat.victim=victim;beat.victimId=victimId;beat.from=from;beat.victimFrom=victimFrom;beat.hold=hold;beat.pin=pin;beat.normal=normal;beat.damage=damage;
                    beat.scene=true;beat.sceneAt=Math.max(LANDS,beat.age(0));beat.landedAt=LANDS;beat.met=victim;
                    if(beat.blow!=null){beat.blow.strike(true);beat.blowJudged=true;}
                    if(mc.player!=null&&(mc.player.getUuid().equals(user)||mc.player.getUuid().equals(victimId)))dev.sangwoo.celestialfall.client.integration.CinematicsBridge.nativeCutscene();
                }else{
                    var beat=BEATS.get(user);
                    if(beat!=null&&beat.scene&&Float.isNaN(beat.ended)){beat.ended=beat.age(0);beat.cut=cut;beat.killed|=killed;beat.ready=ready;if(cut)beat.sounds.cut();}
                }
            });
        });
        ClientTickEvents.START_CLIENT_TICK.register(StoneBeatdown::tick);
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
            case StoneFreeBeatdown.GLOW->{
                if(own&&PREDICTION.began(start,mc.world.getTime())==dev.sangwoo.celestialfall.engine.CastPrediction.NONE)PREDICTION.took(start,mc.world.getTime());
            }
            case StoneFreeBeatdown.OPEN->{
                if(own){
                    if(awaited(beat)){beat.serverStart=start;beat.ready=ready;return;}
                    glowAt=Long.MIN_VALUE;
                }
                if(beat!=null){beat.opener.cut();if(beat.blow!=null)beat.blow.fade();}
                beat=new Beat(user,start,now-start,yaw,aim);beat.ready=ready;BEATS.put(user,beat);
                var p=mc.world==null?null:mc.world.getPlayerByUuid(user);var first=p==null?null:first(mc,p,yaw);
                beat.target=first==null?-1:first.getId();
            }
            case StoneFreeBeatdown.LANDED->{
                if(beat==null||!beat.is(start)||beat.scene)return;
                beat.ready=ready;beat.landedAt=GoldCasts.when(beat.here,now,start,beat.age(0));beat.met=met;beat.broke=broke;
                // its blow sounds on a broken guard, fades out on no one (this client's guess until now)
                if(beat.blow!=null){beat.blow.strike(broke||met>=0);beat.blowJudged=true;}
            }
            case StoneFreeBeatdown.STOPPED->{
                if(own&&(glowAt!=Long.MIN_VALUE||awaited(beat))){
                    glowAt=Long.MIN_VALUE;
                    if(awaited(beat)){beat.ready=ready;stop(beat);return;}
                }
                if(beat==null||beat.scene||!beat.is(start)){
                    if(beat==null||!beat.scene||beat.ended()){var only=new Beat(user,start,1000,yaw,Float.NaN);only.stopped=0;only.ready=ready;BEATS.put(user,only);}
                    return;
                }
                beat.ready=ready;stop(beat);
            }
            default->{}
        }
    }
    /** Stopped short now: back to its guard, its sounds fading. */
    private static void stop(Beat b){
        if(Float.isNaN(b.stopped))b.stopped=Math.max(0,b.age(0));
        if(b.age(0)<LANDS){b.opener.cut();if(b.blow!=null)b.blow.fade();}
    }
    /** Whether {@code b} is an opening punch thrown here as its glow ended whose word (OPEN) has not come yet. */
    private static boolean awaited(Beat b){return b!=null&&b.here&&b.serverStart==Long.MIN_VALUE&&!b.scene&&b.age(0)<GUARDED;}
    static void clear(){
        var mc=MinecraftClient.getInstance();
        for(var b:BEATS.values()){b.opener.stop(mc);b.sounds.stop(mc);if(b.blow!=null)mc.getSoundManager().stop(b.blow);}
        BEATS.clear();world=null;glowAt=Long.MIN_VALUE;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null||!MapClient.enabled()){if(!BEATS.isEmpty()||world!=null)clear();return;}
        if(world!=mc.world){clear();world=mc.world;}
        if(mc.isPaused())return;
        ticks++;
        long now=mc.world.getTime();
        if(glowAt!=Long.MIN_VALUE&&now>=glowAt+dev.sangwoo.celestialfall.combat.CutsceneGlow.TICKS){long at=glowAt;glowAt=Long.MIN_VALUE;throwHere(mc,at,now);}
        for(var b:BEATS.values()){
            float t=b.age(0);
            var user=mc.world.getPlayerByUuid(b.user);
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(b.user)||b.victimId!=null&&mc.player.getUuid().equals(b.victimId));
            float volume=GoldSounds.volume(mc,ours,user==null?null:user.getPos());
            if(Float.isNaN(b.stopped)||b.stopped>=LANDS)b.opener.tick(mc,t,volume);
            blow(mc,b,user,t,volume);
            if(b.scene&&(Float.isNaN(b.ended)||!b.cut))b.sounds.tick(mc,t,GoldSounds.volume(mc,ours,b.from,b.pin));
            // the slam killed them (seen here)
            if(b.scene&&!b.killed&&t>=SEWN&&t<END+1&&mc.world.getEntityById(b.victim) instanceof LivingEntity l&&l.isDead())b.killed=true;
        }
        BEATS.values().removeIf(b->b.age(0)>b.over()+3f&&now>=b.ready);
    }
    /** The opening blow's sound, R's way: begun (silent) BLOW_LEAD before it lands, judged a tick before (the server's word, once it has come, instead). */
    private static void blow(MinecraftClient mc,Beat b,PlayerEntity user,float t,float volume){
        if(!b.blowAsked&&t+.026f>=LANDS-BLOW_LEAD){
            b.blowAsked=true;
            if(Float.isNaN(b.stopped)&&t<LANDS&&volume*BLOW_VOLUME>.01f){
                b.blow=new StandAttack.Heavy(CelestialFall.id("star_platinum_heavy_hit"),true,volume*BLOW_VOLUME);
                mc.getSoundManager().play(b.blow);
                if(b.scene)b.blow.strike(true);else if(b.landed())b.blow.strike(b.broke||b.met>=0);
            }
        }
        if(b.blow!=null&&!b.blowJudged&&t+.026f>=LANDS-.05f){
            b.blowJudged=true;
            if(!b.landed()&&!b.scene&&Float.isNaN(b.stopped))b.blow.strike(first(mc,user,b.yaw)!=null);
        }
    }

    // ───────────────────────────── who is in one ─────────────────────────────

    static java.util.Collection<Beat> all(){return BEATS.values();}
    /** This player's beatdown (as its user), while it shows. */
    public static Beat of(UUID user){var b=BEATS.get(user);return b!=null&&b.age(0)<=b.over()+2.5f?b:null;}
    /** The world tick this player's beatdown is ready again (0 if not known). */
    public static long ready(UUID id){var b=BEATS.get(id);return b==null?0:b.ready;}
    /** This player's stand is not Stone Free: its cooldown is gone, as the server forgets it. */
    public static void forget(UUID id){var b=BEATS.get(id);if(b!=null)b.ready=0;}
    /** The cutscene that has this one (its user or the one struck), while it runs. */
    public static Beat running(Entity e){
        if(e==null||BEATS.isEmpty())return null;
        for(var b:BEATS.values()){if(!b.scene)continue;float t=b.age(0);if(t>=LANDS&&t<b.over()&&(b.user.equals(e.getUuid())||b.victim==e.getId()&&b.victimId.equals(e.getUuid())))return b;}
        return null;
    }
    /** Whether this one is held where they are now by a cutscene. */
    public static boolean holds(Entity e){return MapClient.enabled()&&running(e)!=null;}
    /** The cutscene the one struck is in, while it shows them (into the moments after it). */
    static Beat struck(Entity e){
        if(e==null||BEATS.isEmpty())return null;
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
    /** Whether the one struck shows none of the red of being hurt this frame: through the beating, until they are sewn. */
    public static boolean unhurt(Entity e){
        var b=struck(e);if(b==null)return false;
        float t=b.age(MinecraftClient.getInstance().getTickDelta());return t>=LANDS&&t<SLAM+.3f;
    }
    /** How white the one struck flashes this frame (0 to 1): the opening blow, each heavy fist of the rush, the last blow, the slam. */
    /**
     * (2.217.0) How white a heavy fist turns them through the fence on its cutscene's camera (of the game's white overlay);
     * (2.218.0, the user: "타격감이 너무 적고") harder and held through its hit-stop (before, .3 and gone in a frame or two,
     * every other fist none), and every other fist a little.
     */
    static final float FENCED_FLASH=.55f,FENCED_PLAIN_FLASH=.16f;
    public static float flash(Entity e,float delta){
        var b=struck(e);if(b==null||BARE)return 0;
        float t=b.age(delta);if(t<LANDS-.05f||t>SLAM+.4f||b.cut&&!Float.isNaN(b.ended)&&t>b.ended)return 0;
        float w=.7f*FxLib.kick(t,LANDS,.07f)+.8f*FxLib.kick(held(t,FINAL,FINAL_STOP),FINAL,.1f)+.55f*FxLib.kick(t,SLAM,.08f);
        // (2.213.0) from right in front of their face on this client's cutscene camera: its flurry's heavy fists (held
        // through their hit-stop, the last brightest)
        if(pov(b,t)&&onCamera()==b){
            for(var x:StoneFlurry.felt(b,t))if(x.heavy())w+=(x.k()>=StoneFlurry.BUTTON?.8f:.55f)*FxLib.kick(held(t,x.at(),StoneFlurry.hold(b,x.k())),x.at(),.05f);
            return Math.min(1,w);
        }
        int n=fists(b,t);
        // ((2.216.0) held through its hit-stop; (2.217.0, the user's notes: "번쩍임은 닿는 순간에만") through the fence on
        // this client's cutscene camera faint and gone in a frame or two: seen close through the long lens, held white
        // it greyed their face out)
        boolean fence=fenced(b,t)&&onCamera()==b;
        for(int k=Math.max(0,n-3);k<=Math.min(FISTS-1,n);k++){
            float at=fistAt(b,k);
            if(DiamondRushHits.heavy(k,b.seed))w+=(fence?FENCED_FLASH:.75f)*FxLib.kick(held(t,at,HEAVY_HOLD),at,fence?.05f:.06f);
            else if(fence)w+=FENCED_PLAIN_FLASH*FxLib.kick(t,at,.03f);
        }
        return Math.min(1,w);
    }
    /** The cutscene the local player is in (its user, or the one struck), while its camera has them: (2.215.0) cut back to the gameplay camera as it is over. */
    public static Beat cinematic(){
        var mc=MinecraftClient.getInstance();if(mc==null||mc.player==null||!mc.player.isAlive()||!MapClient.enabled()||!CelestialFall.CONFIG.cinematicCamera)return null;
        for(var b:BEATS.values()){
            if(!b.scene||!b.user.equals(mc.player.getUuid())&&!b.victimId.equals(mc.player.getUuid()))continue;
            float t=b.age(0);if(t>=LANDS&&t<b.over())return b;
        }
        return null;
    }

    // ───────────────────────────── the rush's fists ─────────────────────────────

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    static float kick(float t,float at,float tau){return FxLib.kick(t,at,tau);}
    /** The rush's fists as drawn: one every StoneRush.HALF from FISTS_FROM, the server's (2.217.0: its arms fly on after the last until it draws back). */
    static final int FISTS=StoneFreeRules.BEAT_RUSH_HITS;
    /** When the rush's fist {@code k} (from 0) lands. */
    static float fistAt(Beat b,int k){return FISTS_FROM+DiamondRushHits.lands(k,b.seed,StoneRush.HALF);}
    /** The rush's fists (from 0) that have landed by {@code t}. */
    static int fists(Beat b,float t){
        if(t<FISTS_FROM)return 0;
        int n=Math.min(FISTS,(int)Math.floor((t-FISTS_FROM)/StoneRush.HALF)+1);
        while(n>0&&fistAt(b,n-1)>t)n--;
        return n;
    }
    /** How much the barrage is on (0 to 1). */
    static float barrage(float t){return smooth((t-FISTS_FROM+.04f)/.08f)*(1-smooth((t-DRAW)/.12f));}
    /** The height fist {@code k} lands at (StoneRush.height: 0 the chest, 1 the face, 2 the belly) and the side it comes in on (-1 its left, 1 its right). */
    static int height(Beat b,int k){return StoneRush.height(k,b.seed);}
    static int side(int k){return DiamondRushHits.side(k);}

    // ───────────────────────────── where they are ─────────────────────────────

    /** How far they are knocked back from where they stood to where they are held (0 to 1). */
    static float knock(float t){return Ease.out(t,LANDS+STOP,KNOCKED);}
    /** When their flight begins (off the last blow's hit-stop), and how long it takes to slow to its top. */
    static final float FLIGHT=FINAL+FINAL_STOP,RISE_TAU=.3f;
    /** How high over where they were held their flight goes at most and at least, and how far under whatever is over them it stops (blocks). */
    static final double RISE_MOST=4,RISE_LEAST=1.2,CEILING_GAP=2;
    /** Of the way from where they were held to where they are sewn, how far along their flight's top is: to a wall, and on to the ground. */
    static final double APEX_WALL=.35,APEX_GROUND=.5;
    /** Where their flight's top is (their feet): along the blow's way and up, under whatever is over them (found once). */
    static Vec3d apex(Beat b){
        if(b.apex!=null)return b.apex;
        double along=(b.pinAlong()-b.holdAlong())*(b.wall()?APEX_WALL:APEX_GROUND);
        Vec3d base=b.hold.add(b.f.multiply(along));
        double rise=RISE_MOST;
        var mc=MinecraftClient.getInstance();
        if(mc!=null&&mc.world!=null){
            Vec3d head=base.add(0,1.8,0);
            var hit=mc.world.raycast(new RaycastContext(head,head.add(0,RISE_MOST+CEILING_GAP,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,mc.player));
            if(hit.getType()==HitResult.Type.BLOCK)rise=hit.getPos().y-head.y-CEILING_GAP+1.8;
        }
        b.apex=base.add(0,MathHelper.clamp(rise,RISE_LEAST,RISE_MOST),0);
        return b.apex;
    }
    /** How far up their flight they are {@code t} seconds in (0 off the blow, 1 at its top): quick off the fist, slowing. */
    static double rise(float t){return t<FLIGHT?0:1-Math.exp(-(t-FLIGHT)/RISE_TAU);}
    /**
     * How far they sink into what they are sewn to a moment as they are slammed in, and how far up the wall they are sewn
     * (blocks: their feet off the ground). (2.215.0) Lower (before, .7: their face three quarters of a block over its
     * user's, ⑩ could not have their two faces side by side, the clip's, without looking down on its user's hair).
     */
    static final double PRESSED=.04,UP_WALL=.4;
    /**
     * How far their middle is drawn off the wall they are sewn to (blocks): the back of their head a little into it, their
     * back near it (the server keeps them half their width and a gap off it, StoneFreeBeatdown.sewnAt, which would leave
     * them hanging in the air before it).
     */
    static final double SNUG=.2;
    /** How far they are shown lowered as they lie sewn to the ground on their back, their middle near it (blocks: StandBeatdown.LIE). */
    static final double LYING=StandBeatdown.LIE;
    /** How far behind where the server has them sewn the face of the wall is (found once, at their chest: its own half width and gap if it cannot be found). */
    static double face(Beat b){
        if(!Double.isNaN(b.face))return b.face;
        double face=StoneFreeRules.BEAT_FLY_GAP+.3;
        var mc=MinecraftClient.getInstance();
        if(mc!=null&&mc.world!=null&&b.wall()){
            Vec3d o=b.pin.add(0,UP_WALL+1.1,0);
            var hit=mc.world.raycast(new RaycastContext(o,o.subtract(b.normal.multiply(1.5)),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,mc.player));
            if(hit.getType()==HitResult.Type.BLOCK&&!hit.isInsideBlock())face=o.subtract(hit.getPos()).dotProduct(b.normal);
        }
        b.face=MathHelper.clamp(face,0,1.5);
        return b.face;
    }
    /** How much nearer the wall than the server has them they are drawn sewn to it (blocks). */
    static double snug(Beat b){return MathHelper.clamp(face(b)-SNUG,0,1);}
    /** A point on the face of the wall they are sewn to, behind their feet (StoneBeatdownRender: its stitches go into it). */
    static Vec3d wallAt(Beat b){return b.pin.add(0,UP_WALL,0).subtract(b.normal.multiply(face(b)));}
    /** Where they are sewn (their feet) and how they lie there. */
    static Body sewn(Beat b,float t){
        float slam=kick(t,SLAM,.12f);
        if(b.wall()){
            Vec3d at=b.pin.add(0,UP_WALL,0).subtract(b.normal.multiply(snug(b)+PRESSED*slam));
            return new Body(at,3+5*slam,0,0,MIDDLE,1);
        }
        return new Body(b.pin.add(0,-LYING-.04*slam,0),90,0,0,MIDDLE,1);
    }
    /** Where the one struck is shown at {@code t}, before it is over (jolted by each fist). */
    public static Body victim(Beat b,float t){return victim(b,t,true);}
    /**
     * Where the one struck is shown at {@code t}, with the fists' jolts or without them: held still through the opening
     * punch's hit-stop, turned to face its user; knocked back, bent back over the blow; dazed, swaying, as its user names
     * it; pounded through the rush, wrenched by every fist; sagging as it draws back; then the last blow ({@link #thrown}).
     */
    static Body victim(Beat b,float t,boolean jolted){
        float face=smooth((t-LANDS)/FACE);
        if(t<LANDS+STOP-.02f)return new Body(b.victimFrom,0,0,0,MIDDLE,face);
        if(t>=FINAL)return thrown(b,t,jolted);
        double fw=0,up=0,rt=0;float lean=0,roll=0,spin=0,side=(b.seed&1)==0?1:-1;
        // bent back over the opening blow to the face
        lean+=30*kick(t,LANDS+STOP,.35f);roll+=8*side*kick(t,LANDS+STOP,.3f);spin+=12*side*kick(t,LANDS+STOP,.4f);
        // dazed: swaying slowly, about to drop
        float daze=Ease.smooth(t,KNOCKED-.15f,KNOCKED+.1f)*(1-Ease.smooth(t,FIRST-.1f,FIRST));
        lean+=daze*(3.5f*(float)Math.sin(t*5.3)-2);roll+=daze*4.5f*(float)Math.sin(t*3.7+1);spin+=daze*5*(float)Math.sin(t*2.3);
        float rushing=barrage(t);
        // (2.213.0) from right in front of their face on this client's cutscene camera: snapped by every fist of the flurry
        // shot into it (StoneFlurry), round away from the side it comes from, back off one under the jaw, down off one on
        // the brow; a heavy one's held through its hit-stop
        if(jolted&&pov(b,t)&&onCamera()==b){
            var snap=povSnap(b,t);
            fw+=snap.fw();up+=snap.up();lean+=snap.lean();spin+=snap.spin();roll+=snap.roll();
        }
        else if(jolted&&t>=FISTS_FROM){
            int n=fists(b,t);
            // ((2.218.0, the user: "타격감이 너무 적고") through the fence on this client's cutscene camera FENCED_JOLT harder)
            float harder=fenced(b,t)&&onCamera()==b?FENCED_JOLT:1;
            for(int k=Math.max(0,n-4);k<n;k++){
                boolean heavy=DiamondRushHits.heavy(k,b.seed);float at=fistAt(b,k);
                float j=harder*(heavy?HEAVY_JOLT*kick(held(t,at,HEAVY_HOLD),at,.09f):OUTSIDE*kick(t,at,.055f));if(j<=0)continue;
                int s=b.seed+k*7919,h=height(b,k),in=side(k);
                float x=(float)Ease.hash(s);
                fw+=(h==0?.045:h==1?.035:.04)*j;
                up+=(h==2?.03:.01)*j;
                lean+=(h==0?4.5f+2*x:h==1?6.5f+2.5f*x:-(8+4*x))*j;
                spin+=in*(h==1?7:8.5f)*(.75f+.5f*(float)Ease.hash(s+2))*j;
                roll-=in*(3+3*(float)Ease.hash(s+1))*j;
            }
        }
        lean+=rushing*(1.5f+1.5f*(float)Math.sin(t*61));roll+=rushing*1.6f*(float)Math.sin(t*47+1);
        // (2.217.0, the clip's A) on this client's cutscene camera through the fence: held up against it, their head
        // knocked down a third of a second in and thrown up after, their body with it
        if(jolted&&fenced(b,t)&&onCamera()==b){
            float x=t-RUSH,down=bump(x,A_HEAD_DOWN,.08f),thrown=bump(x,A_HEAD_UP,.07f);
            up+=A_LIFT-.1*down+.12*thrown;lean+=-16*down+20*thrown;roll+=4*down-3*thrown;fw-=A_TO_FENCE;rt-=A_ASIDE;
        }
        // pushed back a little through the rush, their head dropping as it draws back
        fw+=.12*Ease.smooth(t,FISTS_FROM,DRAW);
        float slump=Ease.smooth(t,DRAW,DRAW+.16f);lean+=-12*slump*(1-rushing);
        Vec3d base=t<KNOCKED?b.victimFrom.lerp(b.hold,knock(t)):b.hold;
        return new Body(b.at(base,fw,up,rt),lean,roll,spin,MIDDLE,face);
    }
    /** A heavy fist's hit-stop: their jolt held at its height this long (seconds) before it eases off ((2.216.0) longer: before, .05). */
    static final float HEAVY_HOLD=.07f;
    /**
     * (2.215.0) How much harder the rush's plain fists jolt them seen from outside (in ⑤ they hardly moved), and a heavy
     * one ((2.216.0, the user: "타격감도") both harder: before, 1.35 and 2.1; their limbs, LIMB_JOLT of it, before 1.35 and 1.7).
     */
    static final float OUTSIDE=1.8f,HEAVY_JOLT=2.5f,LIMB_JOLT=.85f;
    /** (2.218.0) How much harder still through the fence (⑤) on its cutscene's camera: the camera closer, they hardly looked struck. */
    static final float FENCED_JOLT=1.35f;
    /**
     * (2.218.0, the user: "타격감이 너무 적고 때리는 이펙트도 너무 적어") Through the fence (⑤) on its cutscene's camera how far
     * its fists drive the fence back at {@code t} (blocks, away from its user: StoneCage), each fist a jolt that eases off,
     * a heavy one's held through its hit-stop; none before the first or once the fence is gone.
     */
    static double fenceShake(Beat b,float t){
        if(!fenced(b,t))return 0;
        int n=fists(b,t);double push=0;
        for(int k=Math.max(0,n-3);k<=Math.min(FISTS-1,n);k++){
            float at=fistAt(b,k);
            push+=DiamondRushHits.heavy(k,b.seed)?FENCE_HEAVY_PUSH*kick(held(t,at,HEAVY_HOLD),at,.08f):FENCE_PUSH*kick(t,at,.05f);
        }
        return push;
    }
    static final double FENCE_PUSH=.03,FENCE_HEAVY_PUSH=.07;
    /**
     * From its last blow on: held on its fist (its hit-stop), folded over it; thrown up and back, their limbs flung (quick
     * off the fist, slowing to the flight's top; (2.214.0) upright, facing its user's side all the way, as the clip shows
     * them from in front: before, they turned over backwards); hanging there a moment as its threads wind round them
     * (bobbing); yanked down, faster and faster, upright as they come, into where they are sewn (SLAM), slammed in.
     */
    static Body thrown(Beat b,float t,boolean jolted){
        // (2.217.0) on this client's cutscene camera, from the yank: yanked face first into the fence (gate)
        if(jolted&&gateOn(b,t))return gate(b,t);
        float side=(b.seed&1)==0?1:-1;
        Vec3d off=b.at(b.hold,.12,0,0);
        if(t<FLIGHT){float k=Ease.smooth(t,FINAL,FINAL+.04f);return new Body(off.add(b.f.multiply(.08*k)),-14+30*k,3*side*k,6*side*k,MIDDLE,1);}
        Vec3d top=apex(b);
        if(t<YANK){
            double g=rise(t);
            // the flight: up its arc (a little higher at first than the straight way, as one thrown)
            Vec3d p=off.lerp(top,g).add(0,.35*Math.sin(Math.PI*Math.min(1,g))*(1-g),0);
            float lean=10+6*(float)Math.exp(-(t-FLIGHT)/.3),spin=side*(6+2*(float)g),roll=side*(3-(float)g);
            // hanging at the top, bobbing as the threads wind round them
            float hang=Ease.smooth(t,SPIRAL-.4f,SPIRAL);
            if(hang>0){
                p=p.add(0,.06*hang*Math.sin((t-SPIRAL)*5.1),0);
                lean+=hang*(-2+5*(float)Math.sin((t-SPIRAL)*3.3));spin+=hang*4*(float)Math.sin((t-SPIRAL)*2.1);
                // drawn tighter as they wind: trembling
                float tight=Ease.smooth(t,SPIRAL+.3f,YANK);
                if(jolted&&tight>0){p=p.add(.012*tight*Math.sin(t*53),.01*tight*Math.sin(t*47+1),.012*tight*Math.sin(t*59+2));lean+=tight*2*(float)Math.sin(t*41);}
            }
            return new Body(p,lean,roll,spin,MIDDLE,1);
        }
        var to=sewn(b,t);
        if(t>=SLAM)return to;
        // yanked down: faster and faster, upright (or flat) as they come
        Body from=thrown(b,YANK-1e-4f,false);
        float u=Ease.unit(t,YANK,SLAM),e=(float)Math.pow(u,1.8),s=Ease.smooth(u,0,1);
        return new Body(from.feet().lerp(to.feet(),e),from.lean()+(to.lean()-from.lean())*s,from.roll()*(1-s),from.spin()*(1-s),MIDDLE,1);
    }
    static boolean dead(Entity e){return e instanceof LivingEntity l&&l.isDead();}
    /**
     * Where the one struck is shown this frame (null if none: as they really are): through the cutscene, where it puts
     * them; killed by the slam, as it sewed them; once it is over, let go to where they are over RELEASE; cut short, from
     * where it had them back to where they are.
     */
    public static Body shown(Entity e,float delta){
        var b=struck(e);if(b==null)return null;
        float t=b.age(delta),over=b.over();
        if(t<over)return victim(b,t);
        if(!b.cut&&(b.killed||dead(e)))return victim(b,Math.min(t,END-.001f));
        float k=smooth((t-over)/(b.cut?CUT_RELEASE:RELEASE));if(k>=1)return null;
        var at=victim(b,over-.001f);
        return new Body(at.feet().lerp(e.getLerpedPos(delta),k),at.lean()*(1-k),at.roll()*(1-k),at.spin()*(1-k),at.pivot(),1-k);
    }
    /** How far from where the game has {@code e} this beatdown draws them this frame (null: as they are): the one struck; (2.214.0) its user drawn close by them in ⑩ on its cutscene's camera. */
    public static Vec3d offset(Entity e,float delta){
        var body=shown(e,delta);if(body==null)return staged(e,delta);
        return body.feet().subtract(e.getLerpedPos(delta));
    }
    /** The way the one struck faces at {@code t}: at its user, turned to the way out of what they are sewn to as they are yanked into it. */
    static float facing(Beat b,float t){
        // (2.217.0) on this client's cutscene camera, at its user all the way into the fence (face first: gate)
        if(gateOn(b,t))return b.yaw+180;
        float k=Ease.smooth(t,YANK,SLAM);
        return b.yaw+180+MathHelper.wrapDegrees(b.sewnYaw()-(b.yaw+180))*k;
    }
    /** Whether the number on {@code e} is kept off this frame: on its cutscene's camera, from its naming until it is over. */
    public static boolean numberHidden(Entity e,float delta){
        var b=struck(e);if(b==null||b.cut||cinematic()!=b)return false;
        // (2.212.0: none on them sewn either, Crazy Diamond's way: its "55" stood over them in ⑨ and ⑩)
        float t=b.age(delta);return t>=NAME&&t<b.over();
    }
    /**
     * Turns the one struck's body as the cutscene shows them (after the renderer's own turn to where it faces): to face
     * its user (then out of what they are sewn to), leaning, rolling and spinning about their middle; dead, as it left them.
     */
    public static void turn(Entity e,float delta,float bodyYaw,MatrixStack m){
        var b=struck(e);if(b==null){userTurn(e,delta,bodyYaw,m);return;}
        var body=shown(e,delta);if(body==null)return;
        if(e instanceof LivingEntity l&&l.deathTime>0){
            float k=Math.min(1,MathHelper.sqrt((l.deathTime+delta-1)/20f*1.6f));
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-k*90));
        }
        float face=MathHelper.wrapDegrees(bodyYaw-facing(b,Math.min(b.age(delta),END)))*body.hold();
        if(face!=0)m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(face));
        if(body.lean()==0&&body.roll()==0&&body.spin()==0)return;
        m.translate(0,body.pivot(),0);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(body.spin()));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(body.lean()));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(body.roll()));
        m.translate(0,-body.pivot(),0);
    }
    /**
     * A point of the one struck's body as {@link #turn} draws it (their own right, up off their feet, and to their front)
     * in the world: about their middle by their roll, lean and spin, then the way they face, from their feet.
     */
    static Vec3d onBody(Body v,float facing,double rt,double up,double fw){
        double x=rt,y=up-v.pivot(),z=-fw;
        double a=Math.toRadians(v.roll()),c=Math.cos(a),s=Math.sin(a);
        double x1=x*c-y*s,y1=x*s+y*c;
        a=Math.toRadians(v.lean());c=Math.cos(a);s=Math.sin(a);
        double y2=y1*c-z*s,z2=y1*s+z*c;
        a=Math.toRadians(v.spin());c=Math.cos(a);s=Math.sin(a);
        double x3=x1*c+z2*s,z3=-x1*s+z2*c,y3=y2+v.pivot();
        a=Math.toRadians(180-facing);c=Math.cos(a);s=Math.sin(a);
        return v.feet().add(x3*c+z3*s,y3,-x3*s+z3*c);
    }
    static Vec3d point(Beat b,Body v,float t,double up){return onBody(v,facing(b,t),0,up,0);}
    static Vec3d head(Beat b,Body v,float t){return point(b,v,t,EYES_UP);}
    static Vec3d chest(Beat b,Body v,float t){return point(b,v,t,CHEST);}

    // ───────────────────────────── the stand ─────────────────────────────

    /** How far wound up the opening punch is, and thrown out straight (off fast, settling). */
    static float wind(float t){return smooth(t/WOUND);}
    static float thrownOut(float t){return StandPunch.burst((t-LOAD)/(THROWN-LOAD));}
    /** How far out its thread has run (0 none, 1 its fist where it lands): faster and faster, fastest as it lands. */
    static float run(float t){float u=MathHelper.clamp((t-RUN)/(LANDS-RUN),0,1);return (float)Math.pow(u,1.7);}
    /** How far its thread is wound back in after the opening blow: as they are knocked away (the cutscene's), or R's. */
    static float reel(Beat b,float t){return b.scene?Ease.smooth(t,LANDS+STOP+.04f,NAME-.04f):smooth((t-HELD)/(REELED-HELD));}
    /** How far back to its guard the opening punch is (nothing came of it, or it was stopped short). */
    static float back(Beat b,float t){
        float k=smooth((t-REELED)/(GUARDED-REELED));
        return Float.isNaN(b.stopped)?k:Math.max(k,smooth((t-b.stopped)/STOPPED));
    }
    /** How far its fist's light has gathered (0 to 1): up as it winds up, gone as it is thrown. */
    static float charge(Beat b,float t){
        float c=smooth((t-.05f)/.45f)*(1-thrownOut(t));
        return Float.isNaN(b.stopped)?c:c*(1-smooth((t-b.stopped)/STOPPED));
    }
    /** How far its last blow is thrown (0 drawn back, 1 landing): quicker and quicker, fastest as it lands. */
    static float strike(float t){return (float)Math.pow(Ease.unit(t,LOADED,FINAL),1.6);}
    /**
     * Adds its stances at {@code t} into {@code w}: the opening punch (R's: wound up, thrown, held, its guard again); in the
     * cutscene its punch held as they are knocked away, its guard, leaning in on its user's shoulder as it is named, the
     * rush, drawn back and loaded, its last blow thrown and held, its threads thrown after them, wrenched to yank them down,
     * standing over them sewn.
     */
    static void stances(Beat b,float t,float[] w){
        if(!b.scene||t<LANDS+STOP){
            float at=Float.isNaN(b.stopped)?t:Math.min(t,b.stopped);
            float wind=wind(at),thrown=thrownOut(at),back=b.scene?0:back(b,t);
            w[GUARD]+=(1-wind)*(1-thrown)*(1-back)+back;
            w[PUNCH_WIND]+=wind*(1-thrown)*(1-back);
            w[PUNCH]+=thrown*(1-back);
            return;
        }
        // heard late: from its opening punch as drawn when the word came, over LATE
        float late=b.sceneAt>LANDS+STOP?1-smooth((t-b.sceneAt)/LATE):0;
        if(late>0){
            float[] scene=new float[w.length];scene(b,t,scene);
            for(int i=0;i<w.length;i++)w[i]+=scene[i]*(1-late);
            float gone=back(b,b.sceneAt);w[PUNCH]+=(1-gone)*late;w[GUARD]+=gone*late;
            return;
        }
        scene(b,t,w);
    }
    static final float LATE=.25f;
    private static void scene(Beat b,float t,float[] w){
        float s;
        if(t<MOVE_FROM+.08f){s=Ease.smooth(t,LANDS+STOP+.04f,MOVE_FROM+.08f);w[PUNCH]+=1-s;w[GUARD]+=s;return;}
        if(t<TO_RUSH){s=Ease.smooth(t,MOVE_FROM+.08f,LEANED);w[GUARD]+=1-s;w[LEAN]+=s;return;}
        if(t<FISTS_FROM){s=Ease.smooth(t,TO_RUSH,TO_RUSH+.3f);w[LEAN]+=1-s;w[GUARD]+=s;return;}
        if(t<DRAW){StoneRush.barrage(t-FISTS_FROM,b.seed,w,1);return;}
        if(t<LOADED){s=Ease.smooth(t,DRAW,LOADED-.04f);StoneRush.barrage(DRAW-FISTS_FROM,b.seed,w,1-s);w[PUNCH_WIND]+=s;return;}
        if(t<FINAL){s=strike(t);w[PUNCH_WIND]+=1-s;w[PUNCH]+=s;return;}
        if(t<CAST_FROM){s=Ease.smooth(t,FINAL+.35f,FINAL+.8f);w[PUNCH]+=1-s;w[GUARD]+=s;return;}
        if(t<YANK){s=StandPunch.burst((t-CAST_FROM)/(CAST-CAST_FROM));w[GUARD]+=1-s;w[SEVER_CAST]+=s;return;}
        if(t<HERO_FROM){float y=1-Ease.unit(t,YANK,YANK+.12f);s=1-y*y;w[SEVER_CAST]+=1-s;w[SEVER_PULL]+=s;return;}
        // (2.215.0) at ease behind its user, its hand on its hip, watching them (its idle, alive: before, its fist thrown up, still)
        s=Ease.smooth(t,HERO_FROM,HERO_AT);w[SEVER_PULL]+=1-s;w[IDLE]+=s;
    }
    /** Whether it shows (its beatdown's stances on it) at {@code t}. */
    static boolean shows(Beat b,float t){return t>=0&&t<=leaves(b)+returning(b)+.05f;}
    /**
     * When it starts back to its user's shoulder; (2.214.0) ⑩ staged on its cutscene's camera, as it is over (it stands
     * behind its user drawn close by them until then, and goes back with them as the camera comes back).
     */
    static float leaves(Beat b){
        if(!b.scene)return b.over()+LINGER;
        if(stagedEnd(b))return b.over();
        return Float.isNaN(b.ended)?LEAVE:Math.min(LEAVE,b.ended+.05f);
    }
    /** How long it takes to go back: RETURN; (2.214.0) staged on its cutscene's camera, as long as the camera takes to come back. */
    static float returning(Beat b){return stagedEnd(b)?CUT_BACK:RETURN;}
    /** (2.215.0) How long its stand takes back to its user's shoulder as the cutscene's camera cuts back (seconds: at once). */
    static final float CUT_BACK=1e-3f;
    /** (2.214.0) Whether this client's cutscene camera ends it on ⑩ staged (its user and its stand drawn close by them). */
    static boolean stagedEnd(Beat b){return b.scene&&b.over()>CLOSE&&onCamera()==b;}
    /** How far round to the front of its user it is (0 at their shoulder, 1 where the beatdown has it). */
    static float engage(Beat b,float t){return StandPunch.burst(t/StandRush.RISE)*(1-smooth((t-leaves(b))/returning(b)));}
    /** How big its arms are at {@code t}. */
    static float armSize(Beat b,float t){
        float punch=1+(PUNCH_ARMS-1)*smooth(t/StandRush.RISE);
        if(!b.scene||t<LANDS+STOP)return b.scene?punch:punch-(punch-1)*back(b,t);
        float size=punch+(1-punch)*Ease.smooth(t,MOVE_FROM,LEANED);
        size+=(RUSH_ARMS-1)*Ease.smooth(t,TO_RUSH,AT_RUSH);
        size+=(FINAL_ARMS-RUSH_ARMS)*Ease.smooth(t,DRAW,LOADED);
        size+=(1-FINAL_ARMS)*Ease.smooth(t,FINAL+.5f,FINAL+1f);
        return size;
    }
    /** How far in front of its user it stands for its opening punch (its fist BITE into the first one in its way; further off, the thread does the rest). */
    static float place(Beat b){
        if(Float.isNaN(b.aim))return StonePunch.AHEAD;
        return MathHelper.clamp(b.aim+BITE-StonePunch.fistReach(),StonePunch.NEAR,StonePunch.AHEAD);
    }
    /** Where it stands for its opening punch (R's): blocks ahead of its user, to their right, and how far it turns in to face where its fist goes (degrees to its left). */
    static float[] opener(Beat b){
        float k=StonePunch.aside(b.aim),far=place(b)+(StonePunch.OUT-place(b))*k;
        double a=Math.toRadians(StonePunch.SIDE*k);
        float ahead=(float)(Math.cos(a)*far),right=(float)(Math.sin(a)*far);
        float to=Float.isNaN(b.aim)?(float)StarPlatinumRules.REACH_BIG:b.aim+BITE;
        float turn=right<1e-4f?0:(float)Math.toDegrees(Math.atan2(right,Math.max(.05f,to-ahead)));
        return new float[]{ahead,right,turn};
    }
    /** Where its feet are leaning in on its user (its right fist on their left shoulder), at its size {@code scale}. */
    static Vec3d leanFeet(Beat b,float scale){
        float[] fist=StoneRush.grown(LEAN,1,1);
        Vec3d on=b.at(b.from,SHOULDER_FW,SHOULDER_UP,-SHOULDER_LT);
        return on.subtract(b.f.multiply(fist[0]*scale)).subtract(b.r.multiply(fist[1]*scale)).subtract(0,fist[2]*scale,0);
    }
    /** How far its feet are from them through the rush, its fists reaching into them (blocks, at its size {@code scale}). */
    static double rushGap(float scale){return StoneRush.fistReach()*scale+.3-BITE;}
    /** (2.214.0) How far it turns in to face them through the rush (degrees to its left), standing RUSH_SIDE off the line to them. */
    static float rushTurn(){return (float)Math.toDegrees(Math.asin(Math.min(.9,RUSH_SIDE/rushGap(1))));}
    /** The way from it to them through the rush (level). */
    static Vec3d rushWay(Beat b){double a=Math.toRadians(rushTurn());return b.f.multiply(Math.cos(a)).subtract(b.r.multiply(Math.sin(a)));}
    /**
     * Where its feet are through the rush: before them, its fists reaching into them, its own fists' height at their chest;
     * (2.214.0) at its user's right of the line to them, turned in to face them.
     */
    static Vec3d rushFeet(Beat b,float scale){
        double gap=rushGap(scale),a=Math.toRadians(rushTurn()),side=b.hold.subtract(b.from).dotProduct(b.r);
        return b.at(b.from,b.holdAlong()-gap*Math.cos(a),b.hold.y-b.from.y+StandPresence.UP+StoneRush.RAISE,side+gap*Math.sin(a));
    }
    /** How far along its way to them it is drawn back (less than 0) to load its last blow and thrown in with it, settling after. */
    static double lunge(float t){
        if(t<DRAW)return 0;
        if(t<LOADED)return -REAR*Ease.smooth(t,DRAW,LOADED);
        if(t<FINAL)return -REAR+(REAR+LUNGE)*Ease.in(t,LOADED,FINAL);
        return LUNGE*(1-Ease.smooth(t,FINAL+.1f,FINAL+.6f));
    }
    /** Where its feet are standing over them sewn: at its user's right front. */
    static Vec3d heroFeet(Beat b){
        double a=Math.toRadians(HERO_SIDE);
        return b.at(b.from,Math.cos(a)*HERO_OUT,StandPresence.UP,Math.sin(a)*HERO_OUT);
    }
    /** Where its feet are in the cutscene at {@code t} (the world's), at its size {@code scale}. */
    static Vec3d standFeet(Beat b,float t,float scale){
        float[] o=opener(b);
        Vec3d open=b.at(b.from,o[0],StandPresence.UP+StoneRush.RAISE,o[1]);
        float from=moveFrom(b);if(t<from)return open;
        Vec3d lean=leanFeet(b,scale);
        // (2.215.0) back to its user's shoulder just before the cut to ③, floating up on the way (before, it glided
        // there through ③'s first quarter second, before the lens)
        if(t<TO_RUSH){float u=Ease.smooth(t,from,from+MOVE_TO-MOVE_FROM);return open.lerp(lean,u).add(0,ARC*Math.sin(Math.PI*u),0);}
        Vec3d rush=rushFeet(b,scale);
        if(t<DRAW)return lean.lerp(rush,Ease.smooth(t,TO_RUSH,AT_RUSH));
        // drawn back and thrown in along its way to them; off its last blow settling back, risen a little to throw its
        // threads after them; standing over them sewn
        Vec3d p=rush.add(rushWay(b).multiply(lunge(t)));
        if(t<FINAL)return p;
        return p.add(0,.35*Ease.smooth(t,FINAL+.4f,CAST),0).lerp(heroFeet(b),Ease.smooth(t,HERO_FROM-.25f,HERO_AT));
    }
    /** The way it faces at {@code t}: as its opening punch turned in, then its user's; (2.214.0) turned in to them through the rush, until it stands over them sewn. */
    static float standYaw(Beat b,float t){
        float in=opener(b)[2];
        float k=b.scene?Ease.smooth(t,Math.max(LANDS+STOP+.1f,b.sceneAt),moveFrom(b)+MOVE_TO-MOVE_FROM+.1f):0;
        float rush=b.scene?rushTurn()*Ease.smooth(t,TO_RUSH,AT_RUSH)*(1-Ease.smooth(t,HERO_FROM-.25f,HERO_AT)):0;
        return MathHelper.wrapDegrees(b.yaw-in*(1-k)-rush);
    }
    /**
     * (2.214.0) Where its feet are drawn at {@code t} on its cutscene's camera, its user really at {@code home} (null: it is
     * not drawn there): (2.217.0) through the fence (⑤) risen and a little nearer them; in ⑥ at its user's left shoulder,
     * close behind them (the clip's: from beside its user, its chin over their head), drawn back and thrown along their way
     * with its last blow; none in ⑦ and ⑧ (from in front of them: it is behind the lens); (2.217.0) in ⑨ where it pounded
     * them through the fence, its threads in its hands; in ⑩ further back in the cell on the far side of its user (out of
     * the frame); elsewhere, and once it is over, where it is (standFeet).
     */
    static Vec3d framedFeet(Beat b,float t,float scale,Vec3d home){
        Vec3d world=standFeet(b,t,scale);
        if(!b.scene||t>=b.over())return world;
        if(fenced(b,t))return fencedFeet(b);
        if(sideShot(b,t))return b.at(b.from,SIDE_STAND_FW+lunge(t),StandPresence.UP+StoneRush.RAISE+SIDE_STAND_UP,SIDE_STAND_RT);
        if(standOut(b,t))return null;
        if(t>=WIDE&&t<CLOSE)return rushFeet(b,scale).add(0,A_STAND_UP,0);
        if(t>=CLOSE)return set(b,H_STAND_ALONG,StandPresence.UP+StoneRush.RAISE,H_STAND_ACROSS);
        return world;
    }
    /**
     * (2.218.0, the clip's A and C: its arms blurs of light, the one it pounds seen through them) Whether its own arms are
     * drawn see-through this frame (BLUR_ARMS of it; StonePresence): through the fence (⑤) and beside its user (⑥) on its
     * cutscene's camera, all through each (not with its effects off).
     */
    static boolean blurred(Beat b,float delta){
        if(BARE||onCamera()!=b)return false;
        float t=Math.min(b.age(delta),b.over());
        return fenced(b,t)||sideShot(b,t);
    }
    static final float BLUR_ARMS=.5f;
    /** (2.218.0) Where its feet are drawn through the fence (⑤) on its cutscene's camera: in the cell before its user, close before the lens. */
    static Vec3d fencedFeet(Beat b){return set(b,A_STAND_ALONG,StandPresence.UP+StoneRush.RAISE+A_STAND_UP,A_STAND_ACROSS);}
    /** (2.214.0) The way it faces drawn at {@code t} on its cutscene's camera: its user's in ⑥; (2.217.0) turned in to them in ⑨, at them in ⑩. */
    static float framedYaw(Beat b,float t){
        float yaw=standYaw(b,t);
        if(!b.scene||t>=b.over())return yaw;
        if(sideShot(b,t))return b.yaw-SIDE_AIM;
        if(fenced(b,t))return yawTo(fencedFeet(b),fencedFace(b,t));
        if(t>=WIDE&&t<CLOSE)return MathHelper.wrapDegrees(b.yaw-rushTurn());
        if(t>=CLOSE)return yawTo(set(b,H_STAND_ALONG,0,H_STAND_ACROSS),set(b,GATE_ALONG,0,0));
        return yaw;
    }
    /** (2.214.0) Whether {@code t} is in ⑥ (the clip's shot of its user and the stand behind them). */
    static boolean sideShot(Beat b,float t){return b.scene&&t>=SIDE_FROM&&t<FLY;}
    /** (2.214.0) Whether its stand is left out of its cutscene's camera at {@code t}: ⑦ and ⑧, from in front of them (it is behind the lens); (2.216.0) till the wide shot, the two one shot held still through the yank. */
    static boolean standOut(Beat b,float t){return b.scene&&t>=FLY&&t<WIDE;}
    /** (2.214.0) Whether its stand is left out of this client's frame now (its cutscene on its camera, ⑦ or ⑧). */
    static boolean outOfFrame(Beat b,float delta){return b!=null&&onCamera()==b&&standOut(b,Math.min(b.age(delta),b.over()));}
    /** How far forward it leans at {@code t} (degrees about its waist): into the rush, back as it loads its last blow and into it, back as it yanks them down. */
    public static float lean(Beat b,float t){
        if(!b.scene)return 0;
        float rush=4*barrage(t);
        float last=-7*Ease.smooth(t,DRAW,LOADED)*(1-Ease.smooth(t,LOADED,FINAL))+12*Ease.smooth(t,LOADED,FINAL)*(1-Ease.smooth(t,FINAL+.3f,FINAL+.8f));
        // (thrown back on its heels as it wrenches its threads: over a few frames, easing off)
        float yank=-8*Ease.smooth(t,YANK,YANK+.08f)*(float)Math.exp(-Math.max(0,t-YANK-.08f)/.25f);
        return (rush+last+yank)*(1-smooth((t-leaves(b))/returning(b)));
    }
    /** How much brighter its aura burns at {@code t}: as it winds up its punch, on the boom as it is named, through the rush, loading its last blow (held into it), its threads out, the slam. */
    static float glow(Beat b,float t){
        if(BARE)return 0;
        float open=.55f*wind(t)*(1-smooth((t-LANDS)/.3f));
        if(!b.scene)return open*(Float.isNaN(b.stopped)?1:1-smooth((t-b.stopped)/STOPPED));
        float heard=smooth((t-b.sceneAt)/.15f);
        return (open+heard*(.5f*kick(t,FLARE,.5f)+.2f*Ease.smooth(t,FLARE,FLARE+.2f)*(1-Ease.smooth(t,TO_RUSH,AT_RUSH))+.45f*barrage(t)
            +.85f*Ease.smooth(t,DRAW,LOADED)*(1-Ease.smooth(t,FINAL,FINAL+.45f))+.6f*kick(t,FINAL,.3f)+.45f*Ease.smooth(t,CAST_FROM,CAST)*(1-Ease.smooth(t,SLAM,SLAM+.4f))+.5f*kick(t,SLAM,.3f)
            +.25f*Ease.smooth(t,HERO_FROM,HERO_AT)))*(1-smooth((t-leaves(b))/returning(b)));
    }
    /**
     * Beatdown {@code b} this frame on a look that already holds the stand's pose: its stances take over (and give way
     * again as it goes back), its arms grow, and {@code shape} says where it stands (round its user at {@code home}).
     * Returns whether it shows.
     */
    static boolean pose(Beat b,float delta,StoneFreeLook look,GoldRush.Shape shape,float[] scratch,Vec3d home){
        float t=b.age(delta);if(!shows(b,t))return false;
        java.util.Arrays.fill(scratch,0);
        stances(b,t,scratch);
        // (2.217.0) ⑤ on its cutscene's camera: every fist thrown high, at their face over the fence
        boolean fence=onCamera()==b&&fenced(b,Math.min(t,b.over()));
        if(fence)for(int[] arm:new int[][]{StoneRush.LEFT,StoneRush.RIGHT}){scratch[arm[1]]+=scratch[arm[0]]+scratch[arm[2]];scratch[arm[0]]=0;scratch[arm[2]]=0;}
        float in=smooth(t/TAKE)*(1-smooth((t-leaves(b))/returning(b)));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        // (2.215.0) its acting over them
        act(b,t,in,look.act);look.acted=b.scene;
        // (2.217.0) and its chest drawn up and back, its fists going up into their face (held up against the fence)
        if(fence){rot(look.act,StoneFreeLook.CHEST,-A_BACK,0,0,in);rot(look.act,StoneFreeLook.ARM,-A_RAISE,0,0,in);rot(look.act,StoneFreeLook.ARM+1,-A_RAISE,0,0,in);}
        float size=armSize(b,t);
        float left=StoneRush.out(scratch,StoneRush.LEFT),right=StoneRush.out(scratch,StoneRush.RIGHT);
        boolean rush=b.scene&&t>=FISTS_FROM&&t<DRAW+.1f;
        float driveL=rush?DiamondRushHits.drive(0,t-FISTS_FROM,b.seed,DRAW-FISTS_FROM,StoneRush.HALF):0;
        float driveR=rush?DiamondRushHits.drive(1,t-FISTS_FROM,b.seed,DRAW-FISTS_FROM,StoneRush.HALF):0;
        float stretch=rush?StoneRush.STRETCH:0;
        look.armL=look.armL*(1-in)+size*(1+stretch*left+driveL)*in;
        look.armR=look.armR*(1-in)+size*(1+stretch*right+driveR)*in;
        if(fence){look.armL*=A_REACH;look.armR*=A_REACH;}
        // ((2.217.0) ⑥ on its cutscene's camera, through the rush: its arms no longer than SIDE_ARM, its smears carrying
        // its fists on across the frame (grown longer they were thick blocks over its user's head, so near the lens)
        if(t<DRAW&&onCamera()==b&&sideShot(b,Math.min(t,b.over()))){look.armL=Math.min(look.armL,SIDE_ARM*size);look.armR=Math.min(look.armR,SIDE_ARM*size);}
        shape.engage=engage(b,t);shape.inward=0;
        if(!b.scene){
            float[] o=opener(b);
            shape.yaw=MathHelper.wrapDegrees(b.yaw-o[2]);shape.raise=StoneRush.RAISE;
            shape.ahead=(float)Math.hypot(o[0],o[1]);shape.side=(float)Math.toDegrees(Math.atan2(o[1],o[0]))+o[2];
            return true;
        }
        float yaw=standYaw(b,t);
        Vec3d feet=standFeet(b,t,look.scale);
        // (2.214.0) on its cutscene's camera, where its shot has it
        if(onCamera()==b){var framed=framedFeet(b,t,look.scale,home);if(framed!=null){feet=framed;yaw=framedYaw(b,t);}}
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r),dx=feet.x-home.x,dz=feet.z-home.z;
        double ahead=dx*fx+dz*fz,aside=-dx*fz+dz*fx;
        shape.yaw=yaw;shape.ahead=(float)Math.hypot(ahead,aside);shape.side=(float)Math.toDegrees(Math.atan2(aside,ahead));
        shape.raise=(float)(feet.y-home.y-StandPresence.UP);
        return true;
    }
    /** How much its right arm points at where its fist goes (0 its stance's, 1 straight at it), and how far of the way out its fist is: the opening punch, and its last blow. */
    static float aimOf(Beat b,float t){
        float at=Float.isNaN(b.stopped)?t:Math.min(t,b.stopped);
        float open=thrownOut(at)*(b.scene?1-Ease.smooth(t,LANDS+STOP+.1f,NAME):1-back(b,t));
        if(!b.scene)return open;
        float last=Ease.smooth(t,LOADED+.02f,LOADED+.1f)*(1-Ease.smooth(t,FINAL+.3f,FINAL+.7f));
        return Math.max(open,last);
    }
    static float reachOf(Beat b,float t){
        float at=Float.isNaN(b.stopped)?t:Math.min(t,b.stopped);
        float open=run(at)*(1-reel(b,t));
        if(!Float.isNaN(b.stopped))open*=1-smooth((t-b.stopped)/STOPPED);
        if(!b.scene)return open;
        // its last blow: its forearm runs out on thread to them, quicker and quicker, wound back in as they fly
        float out=(float)Math.pow(Ease.unit(t,LOADED+.06f,FINAL),1.7)*(1-Ease.smooth(t,FINAL+.12f,FINAL+.55f));
        return Math.max(open,out);
    }
    /**
     * Its thread arm this frame, once its body stands at {@code at} facing {@code yaw} (StonePunch.arm's way): where its fist
     * is thrown to (their face for its opening punch, their chest for its last blow; no one: on its user's line), how much its
     * arm points there and how far out its fist has gone, into {@code look}; and where its shoulder and knuckles are, for its light.
     */
    static void arm(MinecraftClient mc,Beat b,PlayerEntity user,float delta,StoneFreeLook look,Vec3d at,float yaw){
        float t=b.age(delta);b.frame=frames;
        float aim=aimOf(b,t),reach=reachOf(b,t);
        if(aim<=0&&reach<=0){look.aim=0;look.reach=0;look.quiver=0;look.ripple=0;b.reach=0;b.fist=null;return;}
        var shoulder=StonePunch.shoulder(at,yaw,look.scale);
        Vec3d to;
        if(b.scene&&t>=LOADED-.05f)to=chest(b,victim(b,Math.min(t,FINAL),false),Math.min(t,FINAL)).subtract(b.f.multiply(.25-BITE));
        // ((2.217.0) ⑥ on its cutscene's camera: thrown round past the lens over the frame's upper left, the clip's C: swingTo)
        if(b.scene&&t>=LOADED-.05f&&onCamera()==b&&sideShot(b,t))to=swingTo(b,t,shoulder);
        else if(b.scene)to=StonePunch.onBody(shoulder,b.victimFrom,.6f,1.8f);
        else{
            var e=b.met>=0&&mc.world!=null?mc.world.getEntityById(b.met):b.target<0||mc.world==null?null:mc.world.getEntityById(b.target);
            to=e instanceof LivingEntity l&&l.isAlive()?StonePunch.onBody(shoulder,l.getLerpedPos(delta),l.getWidth(),l.getHeight()):StonePunch.free(mc,user,user.getLerpedPos(delta),shoulder,b.yaw);
        }
        look.aim=aim;look.reach=reach;
        look.toX=(float)(to.x-at.x);look.toY=(float)(to.y-at.y);look.toZ=(float)(to.z-at.z);
        boolean last=b.scene&&t>=DRAW;
        float landedAt=last?FINAL:b.landed()?b.landedAt:Float.NaN;
        boolean met=b.scene||b.met>=0;
        look.slack=last?Ease.smooth(t,FINAL+.1f,FINAL+.3f):StonePunch.slack(Math.max(0,t-.2f),Float.isNaN(b.stopped)?Float.NaN:Math.max(0,b.stopped-.2f),b.landed()&&!met?Math.max(0,b.landedAt-.2f):Float.NaN);
        look.spin=t;
        look.quiver=StonePunch.quiver(t,landedAt,met,look.slack);
        look.ripple=last?Ease.smooth(t,LOADED+.06f,LOADED+.11f)*(1-(float)Math.pow(Ease.unit(t,LOADED+.06f,FINAL),1.7)):StonePunch.ripple(Math.max(0,t-.2f),Float.isNaN(b.stopped)?Float.NaN:Math.max(0,b.stopped-.2f));
        double far=to.distanceTo(shoulder),whole=look.armR*StoneThreads.knuckles()*look.scale;
        double along=far<1e-6?0:Math.min(1,(Math.min(whole,far)+reach*Math.max(0,far-whole))/far);
        b.shoulder=shoulder;b.to=to;b.fist=shoulder.lerp(to,along);b.reach=reach;
    }
    /** Its right hand where it was drawn this frame (StoneBeatdownRender: its threads go out of it). */
    static void hand(Beat b,Vec3d at,float yaw,float scale){
        float t=b.age(MinecraftClient.getInstance().getTickDelta());
        float[] w=new float[StoneFreeStance.NAMES.size()];stances(b,t,w);
        float[] out=new float[3];float sum=0;
        for(int s=0;s<w.length;s++){
            if(w[s]<=0)continue;
            float[] f=StoneRush.grown(s,1,1);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[s];
            sum+=w[s];
        }
        if(sum<=0)return;
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
        double ahead=out[0]/sum*scale,right=out[1]/sum*scale,up=out[2]/sum*scale;
        b.hand=at.add(fx*ahead-fz*right,up,fz*ahead+fx*right);b.handFrame=frames;
    }
    /** Afterimage {@code i} of its flying arms through the rush (pale blue, each throwing its fists a little behind the body's): into {@code into}, and how strongly it shows (0: not). */
    static float phantom(Beat b,int i,float delta,StoneFreeLook into){
        if(BARE||!b.scene||i>=BEAT_PHANTOMS)return 0;
        float t=b.age(delta);
        // (2.216.0, the clip's C) its own two arms alone in ⑥ on its cutscene's camera, its many arms' smears thrown across
        // the frame (StoneBeatdownFx): their bodies there piled up round it
        // ((2.218.0, the user: "러쉬 이펙트를 살려서") SIDE_PHANTOMS of them again, their arms no longer than its own there)
        boolean side=onCamera()==b&&sideShot(b,Math.min(t,b.over()));
        if(side&&i>=SIDE_PHANTOMS)return 0;
        // ((2.217.0, the user's notes on the clip's A: "잔상은 옅은 보라") ⑤ on its cutscene's camera: two, faint (seen
        // close through the long lens, six of them, light, piled up white over the face they pound and greyed it out);
        // (2.218.0, the user: "러쉬 이펙트를 엄청 강하고") from close behind it all of them again, stronger (the clip's arms
        // fill the frame between its user and them)
        boolean fence=onCamera()==b&&fenced(b,Math.min(t,b.over()));
        if(fence&&i>=FENCED_PHANTOMS)return 0;
        float show=smooth((t-FISTS_FROM-.06f)/.1f)*(1-smooth((t-DRAW)/.1f))*StoneRush.PHANTOMS[i][4]*StoneRush.PHANTOM_SHOW*PHANTOM_MORE*(fence?FENCED_PHANTOM:side?SIDE_PHANTOM:1);
        if(show<=0)return 0;
        var w=into.weights;java.util.Arrays.fill(w,0);
        StoneRush.barrage(t-FISTS_FROM-StoneRush.PHANTOMS[i][0],b.seed+101*(i+1),w,1);
        // ((2.217.0) ⑤ on its cutscene's camera: thrown high at their face, run out as far as its own)
        if(fence)for(int[] arm:new int[][]{StoneRush.LEFT,StoneRush.RIGHT}){w[arm[1]]+=w[arm[0]]+w[arm[2]];w[arm[0]]=0;w[arm[2]]=0;}
        float left=StoneRush.out(w,StoneRush.LEFT),right=StoneRush.out(w,StoneRush.RIGHT),reach=fence?A_REACH:1;
        into.armL=RUSH_ARMS*(1+StoneRush.STRETCH*left)*reach;into.armR=RUSH_ARMS*(1+StoneRush.STRETCH*right)*reach;
        if(side){into.armL=Math.min(into.armL,SIDE_ARM*RUSH_ARMS);into.armR=Math.min(into.armR,SIDE_ARM*RUSH_ARMS);}
        into.showL=smooth(left);into.showR=smooth(right);
        return show;
    }

    // ───────────────────────────── (2.215.0) its acting ─────────────────────────────

    /** (2.215.0) How much more its rush's afterimages show through its beatdown than through its own rush (the clip's many arms). */
    static final float PHANTOM_MORE=1.5f;
    /**
     * (2.216.0) How many of its rush's afterimages its beatdown shows (the first, the strongest, of StoneRush.PHANTOMS): all
     * ten piled up into a heap of arms that hid it and the one it pounds.
     */
    static final int BEAT_PHANTOMS=6;
    /** (2.217.0) How many of them ⑤ shows on its cutscene's camera, and how strongly (of theirs); (2.218.0) all, stronger (before, two, .35). */
    static final int FENCED_PHANTOMS=BEAT_PHANTOMS;static final float FENCED_PHANTOM=.85f;
    /** (2.218.0) How many of them ⑥ shows on its cutscene's camera, and how strongly (of theirs: 2.216.0 to 2.217.0, none). */
    static final int SIDE_PHANTOMS=4;static final float SIDE_PHANTOM=.7f;
    /**
     * (2.218.0, the user: "더 격하게 때려", "스톤프리가 너무 가만히 있는거 같아 더 격하게 움직이게") Through its beatdown's
     * rush: how far its chest twists round for each fist (degrees: its waist .45 of it, its head .4 and its neck .3 back
     * against it, kept on them), how far the shoulder that throws it is thrust out and how far its body is driven in
     * (units); how far its body sways, bobs (units) and rolls (degrees) with the rush's rhythm.
     */
    static final float RUSH_TWIST=14,RUSH_THRUST=1.8f,RUSH_DRIVE=2,RUSH_SWAY=.35f,RUSH_BOB=.7f,RUSH_ROLL=1.6f;
    /**
     * (2.218.0) How much more of it beside its user (⑥: of it), its shoulders' thrust no more than SIDE_THRUST of theirs;
     * (the user: "철망 장면은 … 더 격하게 때려") and through the fence (⑤: of it).
     */
    static final float SIDE_FURY=.95f,SIDE_THRUST=1.3f,FENCE_FURY=.45f;
    /** (2.215.0) One breath of it as it leans in on its user (seconds). */
    static final double STAND_BREATH=2.3;
    /**
     * (2.215.0, the user: "아직 너무 모션이 부자연스러워 그리고 전체적으로 너무너무 이상해"; what was off, as they picked it:
     * "사용자·스탠드가 굳어 있음"; the way: "순서는 두고 동작·구도 다시") Its acting at {@code t} over its stances, {@code in} of it,
     * into {@code a} (StoneFreeLook.act: for each part a turn in degrees as Blockbench writes it and an offset in units).
     * Its stances hold a pose and its own movement is stilled while it fights; this is how it moves through them: it
     * swoops back from its opening punch to its user's shoulder, its legs swung under it, and settles onto it; through ③
     * it breathes and floats there, its legs swinging, puffs up on the boom, leans in further, its head coming round from
     * its user to the front as it is named and nodding the name out; off to the rush leaning into the way; through the
     * rush it rides its fists, driven forward into each, the shoulder that throws it twisted forward and its head kept on
     * them, a heavy one crunching it, its legs trailing behind it fluttering (before, its left knee drawn up under it); the
     * yank throws it back on its heels, its legs kicked out; at ease behind its user once they are sewn (its idle, alive),
     * it watches them. Every part a smooth function of the clock.
     */
    static void act(Beat b,float t,float in,float[] a){
        java.util.Arrays.fill(a,0);
        if(!b.scene||t<LANDS||in<=0)return;
        // back to its user's shoulder: leaning back off the way it goes, its legs swung under it; settling onto it
        float from=moveFrom(b),go=(float)Math.sin(Math.PI*Ease.unit(t,from,from+MOVE_TO-MOVE_FROM)),settle=kick(t,from+MOVE_TO-MOVE_FROM,.22f);
        rot(a,StoneFreeLook.BODY,-7*go,0,0,in);
        rot(a,StoneFreeLook.LEG,-12*go,0,0,in);rot(a,StoneFreeLook.LEG+1,-16*go,0,0,in);rot(a,StoneFreeLook.SHIN+1,10*go,0,0,in);
        pos(a,StoneFreeLook.ROOT,0,-1.2f*settle,0,in);rot(a,StoneFreeLook.CHEST,3*settle,0,0,in);
        // ③ leaning in on its user's shoulder
        float lean=Ease.smooth(t,MOVE_TO-.1f,LEANED)*(1-Ease.smooth(t,TO_RUSH-.05f,TO_RUSH+.25f));
        if(lean>0){
            float k=lean*in,br=(float)Math.sin(2*Math.PI*(t-NAME)/STAND_BREATH),boom=kick(t,FLARE,.3f);
            float front=Ease.smooth(t,VOICE-.08f,VOICE+.3f),nod=kick(t,VOICE+.03f,.22f)+kick(t,VOICE+.38f,.22f),sink=Ease.smooth(t,LEANED-.2f,EYES);
            double w=2*Math.PI*(t-NAME)/STAND_BREATH;
            pos(a,StoneFreeLook.ROOT,.22f*(float)Math.sin(t*1.7+.4),.55f*br+1.3f*boom,.18f*(float)Math.sin(t*1.2),k);
            rot(a,StoneFreeLook.BODY,.4f*br,0,1.1f*(float)Math.sin(t*2.03+.6),k);
            rot(a,StoneFreeLook.WAIST,.5f*br+2.5f*sink,0,0,k);
            rot(a,StoneFreeLook.CHEST,-1.3f*br-5*boom,0,0,k);
            // ((2.216.0) at their left shoulder: its turns to the side the other way about, its limbs the other ones)
            rot(a,StoneFreeLook.NECK,.4f*br,-3*front,0,k);
            rot(a,StoneFreeLook.HEAD,.6f*br-4*boom+3.5f*nod+1.2f*(float)Math.sin(t*.9),-10*front+2*(float)Math.sin(t*1.1+.5)*(1-front),5*front,k);
            // its left hand on its hip, the elbow going out as it breathes in
            rot(a,StoneFreeLook.ARM+1,0,0,-1.5f*br,k);
            // its legs swinging under it, each part a little after the one above; kicked up by the boom
            rot(a,StoneFreeLook.LEG+1,2*(float)Math.sin(w-.4),0,0,k);rot(a,StoneFreeLook.LEG,3*(float)Math.sin(w-.9)-6*boom,0,0,k);
            rot(a,StoneFreeLook.SHIN+1,3*(float)Math.sin(w-1),0,0,k);rot(a,StoneFreeLook.SHIN,4*(float)Math.sin(w-1.5)+8*boom,0,0,k);
            rot(a,StoneFreeLook.FOOT+1,2.5f*(float)Math.sin(w-1.6),0,0,k);rot(a,StoneFreeLook.FOOT,3.5f*(float)Math.sin(w-2.1),0,0,k);
        }
        // off to the rush, leaning into the way it goes; its legs trailing behind it through the rush, fluttering
        float dash=(float)Math.sin(Math.PI*Ease.unit(t,TO_RUSH,AT_RUSH));
        rot(a,StoneFreeLook.BODY,9*dash,0,0,in);
        float trail=Ease.smooth(t,TO_RUSH,TO_RUSH+.25f)*(1-Ease.smooth(t,DRAW-.05f,LOADED));
        if(trail>0){
            float k=trail*in;
            rot(a,StoneFreeLook.LEG,14+3*(float)Math.sin(t*16.3),0,0,k);rot(a,StoneFreeLook.SHIN,4+4*(float)Math.sin(t*16.3-.8),0,0,k);rot(a,StoneFreeLook.FOOT,-4,0,0,k);
            rot(a,StoneFreeLook.LEG+1,40+3*(float)Math.sin(t*16.3+2.1),0,0,k);rot(a,StoneFreeLook.SHIN+1,-22+4*(float)Math.sin(t*16.3+1.3),0,0,k);rot(a,StoneFreeLook.FOOT+1,2,0,0,k);
        }
        float rushing=barrage(t);
        if(rushing>0){
            float k=rushing*in;
            // its head down on them, glaring, trembling; leaning into it, riding its rhythm; (2.218.0) its whole body
            // shuddering with it, swaying and bobbing
            // ((2.218.0, the user: "옆에서 때리는 장면도 … 스톤프리가 너무 가만히 있는거 같아 더 격하게 움직이게") beside its
            // user (⑥) wilder still: SIDE_FURY more of all of it but its body's drive; through the fence (⑤) FENCE_FURY
            // more, eased off over its cut to their face, where it is not seen)
            float fury=1+FENCE_FURY*Ease.smooth(t,RUSH-.08f,RUSH+.04f)*(1-Ease.smooth(t,RUSH2-.04f,RUSH2+.08f))+SIDE_FURY*Ease.smooth(t,SIDE_FROM-.08f,SIDE_FROM+.04f);
            rot(a,StoneFreeLook.HEAD,3+.7f*fury*(float)Math.sin(t*57),0,0,k);rot(a,StoneFreeLook.WAIST,2.5f*fury,0,0,k);
            pos(a,StoneFreeLook.ROOT,RUSH_SWAY*fury*(float)Math.sin(t*11.3),RUSH_BOB*fury*(float)Math.sin(t*16.3+.7),0,k);
            rot(a,StoneFreeLook.BODY,0,0,RUSH_ROLL*fury*(float)Math.sin(t*9.7+.3),k);
            // each fist (the next one too, as it begins): driven forward into it, the shoulder that throws it twisted
            // forward, its head kept on them; a heavy one crunching it, held through its hit-stop. (2.218.0, the user:
            // "더 격하게 때려", "스톤프리가 너무 가만히 있는거 같아 더 격하게 움직이게") Its whole upper body thrown into
            // each: its chest twisted round hard the other way about for each fist (RUSH_TWIST, its waist and its head
            // with it, each a part of it), hunched over it, the shoulder that throws it thrust on out (RUSH_THRUST), its
            // body driven in (RUSH_DRIVE) and bobbing; a heavy one crunching it right over (before, a twist of 5 degrees
            // and a nudge: it all but stood still behind its arms)
            int n=fists(b,t);
            for(int i=Math.max(0,n-3);i<=Math.min(FISTS-1,n);i++){
                float at=fistAt(b,i),drive=kick(t,at-.03f,.07f),s=side(i);
                if(drive<=0)continue;
                pos(a,StoneFreeLook.ROOT,0,.5f*drive,-RUSH_DRIVE*drive,k);
                float twist=RUSH_TWIST*fury*s*drive;
                rot(a,StoneFreeLook.WAIST,1.5f*fury*drive,-.45f*twist,0,k);
                rot(a,StoneFreeLook.CHEST,3*fury*drive,-twist,4*fury*s*drive,k);
                rot(a,StoneFreeLook.NECK,0,.3f*twist,0,k);
                rot(a,StoneFreeLook.HEAD,-2.5f*fury*drive,.4f*twist,0,k);
                pos(a,s<0?StoneFreeLook.ARM+1:StoneFreeLook.ARM,0,.3f*drive,-RUSH_THRUST*Math.min(fury,SIDE_THRUST)*drive,k);
                if(DiamondRushHits.heavy(i,b.seed)){
                    float h=kick(held(t,at,HEAVY_HOLD),at,.09f);
                    rot(a,StoneFreeLook.CHEST,9*h,0,0,k);rot(a,StoneFreeLook.HEAD,-4*h,0,0,k);pos(a,StoneFreeLook.ROOT,0,.6f*h,-2.5f*h,k);
                }
            }
        }
        // ⑨ thrown back on its heels by the yank, its legs kicked out before it
        float yank=kick(t,YANK+.03f,.3f);
        rot(a,StoneFreeLook.LEG,-14*yank,0,0,in);rot(a,StoneFreeLook.LEG+1,-10*yank,0,0,in);rot(a,StoneFreeLook.SHIN+1,8*yank,0,0,in);
        pos(a,StoneFreeLook.ROOT,0,.8f*yank,0,in);
        // ⑩ at ease behind its user, watching them (down at them on the ground)
        float watch=Ease.smooth(t,HERO_FROM,HERO_AT);
        if(watch>0){
            float k=watch*in;
            rot(a,StoneFreeLook.NECK,b.wall()?2:8,0,0,k);
            rot(a,StoneFreeLook.HEAD,(b.wall()?3:16)+2*(float)Math.sin(2*Math.PI*t/3.1),6*(float)Math.sin(2*Math.PI*t/4.3+.7),0,k);
            // ((2.216.0) a quicker swell on its slow float: never still for long)
            pos(a,StoneFreeLook.ROOT,0,.6f*(float)Math.sin(2*Math.PI*t/2.6+.3)+.22f*(float)Math.sin(2*Math.PI*t/1.15+1.7),0,k);
        }
    }
    private static void rot(float[] a,int part,float x,float y,float z,float k){int o=part*6;a[o]+=x*k;a[o+1]+=y*k;a[o+2]+=z*k;}
    private static void pos(float[] a,int part,float x,float y,float z,float k){int o=part*6+3;a[o]+=x*k;a[o+1]+=y*k;a[o+2]+=z*k;}

    // ───────────────────────────── its user and the one struck's limbs ─────────────────────────────

    static final R6.Pose STAND=R6.pose().rArm(-84,10).lArm(-84,-10);
    /** As its punch lands: fists clenched at their sides. */
    static final R6.Pose BRACED=R6.pose().rArm(-72,22).lArm(-72,-22).head(0,2,0);
    /** Naming it: squared up, chest out, chin up. */
    static final R6.Pose NAMED=R6.pose().rArm(-66,28).lArm(-68,-24).head(0,-10,0).body(0,-4,0);
    /** Through the rush: fists up at their sides, glaring. */
    static final R6.Pose GLARING=R6.pose().rArm(-58,26).lArm(-58,-26).head(0,4,0);
    /** Drawn back for the last blow with its stand (its torso turned away, the right shoulder back); thrown with it. */
    static final R6.Pose WINDING=R6.pose().rArm(-36,62).lArm(-48,-30).head(0,6,0).body(-22,0,0);
    static final R6.Pose THRUST=R6.pose().rArm(-2,6).lArm(-56,-30).head(0,2,0).body(14,0,0);
    /** Watching them thrown up, the right hand out after its threads; yanking them down; it is over. */
    static final R6.Pose WATCHING=R6.pose().rArm(12,26).lArm(-70,-22).head(0,-30,0);
    static final R6.Pose YANKED=R6.pose().rArm(-34,52).lArm(-60,-26).head(0,-6,0).body(-8,0,0);
    static final R6.Pose DONE=R6.pose().rArm(-84,8).lArm(-84,-8).head(0,-4,0);
    static final Anim USER=Anim.of(
        Anim.k(LANDS+.05,STAND),Anim.k(LANDS+.3,BRACED,Anim.Ease.OUT),Anim.k(NAME,BRACED),Anim.k(FLARE+.1,NAMED,Anim.Ease.OUT),Anim.k(EYES,NAMED),
        Anim.k(RUSH,GLARING),Anim.k(SIDE_FROM,GLARING),Anim.k(DRAW,GLARING),Anim.k(LOADED,WINDING),Anim.k(FINAL+.03,THRUST,Anim.Ease.OUT),
        Anim.k(FINAL+.5,THRUST),Anim.k(CAST,WATCHING),Anim.k(YANK,WATCHING),Anim.k(YANK+.12,YANKED,Anim.Ease.OUT),Anim.k(HERO_FROM,YANKED),Anim.k(HERO_AT,DONE),Anim.k(END-.35,DONE),Anim.k(END,STAND));
    static final float[][] USER_ELBOW={{LANDS+.05f,0},{LANDS+.3f,-40},{FLARE+.1f,-30},{RUSH,-70},{DRAW,-70},{LOADED,-110},{FINAL+.03f,-6},{FINAL+.5f,-6},{CAST,-10},{YANK+.12f,-90},{HERO_FROM,-90},{HERO_AT,-10},{END,0}};
    static final float[][] USER_LEFT_ELBOW={{LANDS+.05f,0},{LANDS+.3f,-40},{FLARE+.1f,-34},{RUSH,-70},{DRAW,-70},{FINAL+.03f,-40},{HERO_AT,-8},{END,0}};

    // the one struck
    /** (2.216.0) Knocked back by the opening blow: its arms flung down and back (before, up and out before them: into the lens of ②, beside them). */
    static final R6.Pose STRUCK=R6.pose().rArm(-62,128).lArm(-62,-128).head(0,-18,0);
    static final R6.Pose DAZED=R6.pose().rArm(-70,16).lArm(-74,-12).head(4,20,5);
    static final R6.Pose POUNDED=R6.pose().rArm(-60,30).lArm(-62,-30).head(0,-8,0).rLeg(-86,4).lLeg(-84,-4);
    static final R6.Pose LIMP=R6.pose().rArm(-62,22).lArm(-64,-20).head(0,28,0);
    /** Folded over the last blow; thrown up, spread out; wound round by the threads (arms pressed to their sides). */
    static final R6.Pose BLASTED=R6.pose().rArm(34,22).lArm(36,-20).head(0,30,0).rLeg(-38,10).lLeg(-34,-10);
    /**
     * (2.214.0) Thrown up, its arms flung out wide and its legs apart, its head forward (the clip's, from in front: before,
     * spread out with its head back). (2.217.0, the user's notes on the clip's D: "팔꿈치를 어깨보다 높고 넓게, 아래팔은
     * 바깥 아래로 꺾어 손은 화면 가장자리 가까이, 가슴은 접히고 머리는 한쪽으로 숙여, 무릎 높이는 서로 다르게") The upper
     * arms up and out over the shoulders, the chest folded, the head down to one side, one knee drawn up (before, the arms
     * level out to the sides, the forearms bent up: hands up by the ears).
     */
    static final R6.Pose FLUNG=R6.pose().rArm(34,100).lArm(30,-104).head(14,26,12).body(0,16,0).rLeg(-62,18).lLeg(-84,-12);
    static final R6.Pose WOUND_ROUND=R6.pose().rArm(-84,4).lArm(-84,-4).head(0,-10,0).rLeg(-88,2).lLeg(-88,-2);
    /** Sewn: to a wall, its arms spread flat on it, its legs apart, its head back; to the ground, flat on their back, spread out. */
    static final R6.Pose SEWN_WALL=R6.pose().rArm(6,96).lArm(6,-96).head(0,-16,0).rLeg(-80,14).lLeg(-80,-14);
    static final R6.Pose SEWN_GROUND=R6.pose().rArm(14,90).lArm(14,-90).head(0,-10,0).rLeg(-80,18).lLeg(-80,-18);
    /** (2.214.0) Sewn to the wall, its head dropping forward as its user speaks to it (⑩). */
    static final R6.Pose SEWN_SLUMPED=R6.pose().rArm(6,96).lArm(6,-96).head(0,6,0).rLeg(-80,14).lLeg(-80,-14);
    static Anim struckBody(R6.Pose sewn,R6.Pose spoken){
        return Anim.of(
            Anim.k(LANDS,STAND),Anim.k(LANDS+STOP+.08,STRUCK,Anim.Ease.OUT),Anim.k(KNOCKED+.1,DAZED),Anim.k(FIRST-.1,DAZED),Anim.k(FIRST+.1,POUNDED,Anim.Ease.OUT),
            Anim.k(DRAW,POUNDED),Anim.k(DRAW+.18,LIMP),Anim.k(FINAL-.035,LIMP),Anim.k(FINAL+.04,BLASTED),Anim.k(FLIGHT+.3,FLUNG,Anim.Ease.OUT),
            // ((2.217.0, the user's notes: "실이 조이는 그 순간에만 팔이 안으로 확 접히는가") spread until its threads draw tight, then clamped at once)
            Anim.k(YANK-.03,FLUNG),Anim.k(YANK+.04,WOUND_ROUND,Anim.Ease.OUT),Anim.k(YANK+.1,WOUND_ROUND),Anim.k(SLAM+.06,sewn,Anim.Ease.OUT),Anim.k(CLOSE,sewn),Anim.k(CLOSE+.5,spoken));
    }
    static final Anim STRUCK_WALL=struckBody(SEWN_WALL,SEWN_SLUMPED),STRUCK_GROUND=struckBody(SEWN_GROUND,SEWN_GROUND);
    /**
     * (2.215.0) Thrown up (⑦ ⑧, the clip's): their arms out to their sides and a little back, the hands clawed. (2.217.0)
     * The upper arms up over the shoulders, the forearms bent out and down (each arm's front turned down: the fingertips
     * under the elbows; before, bent up, the hands by the ears).
     */
    static final float[] CLAW_R=R6.angles(R6.limbTurn(R6.dir(34,100),R6.DOWN)),CLAW_L=R6.angles(R6.limbTurn(R6.dir(30,-104),R6.DOWN));
    static final float CLAW_ELBOW=-72;
    /**
     * (2.217.0, the user's notes on the clip's F and G) On its cutscene's camera, from the yank: snatched as its threads
     * draw tight (the arms clamped to the ribs, the hands behind the hips, the chest twisted, the head thrown back); at the
     * fence, hanging there, the hands hanging behind them and the legs crossed; ⑩ their head bent back and turned to the
     * lens.
     */
    static final R6.Pose CLAMPED=R6.pose().rArm(-76,150).lArm(-76,-150).head(-8,-30,-6).body(14,4,0).rLeg(-68,10).lLeg(-82,-6);
    static final R6.Pose HUNG=R6.pose().rArm(-80,158).lArm(-78,-156).head(0,-10,4).rLeg(-86,-12).lLeg(-84,14);
    static final R6.Pose FACED=R6.pose().rArm(-80,158).lArm(-78,-156).head(36,-18,-6).rLeg(-86,-12).lLeg(-84,14);
    static final R6.Pose DIVE=R6.pose().rArm(-74,152).lArm(-76,-150).head(0,-16,0).body(6,0,0).rLeg(-48,174).lLeg(-62,-172);
    static final Anim GATE_BODY=Anim.of(Anim.k(YANK-.03,FLUNG),Anim.k(YANK+.035,CLAMPED,Anim.Ease.OUT),Anim.k(WIDE-.012,CLAMPED),Anim.k(WIDE+.012,DIVE),Anim.k(SLAM,DIVE),
        Anim.k(SLAM+.07,HUNG,Anim.Ease.OUT),Anim.k(CLOSE-.05,HUNG),Anim.k(CLOSE+.35,FACED,Anim.Ease.OUT));
    /** (2.217.0) Whether the one struck is posed on this client's cutscene camera at {@code t}: from just before the yank (GATE_BODY). */
    static boolean gatePosed(Beat b,float t){return b.scene&&t>=YANK-.03f&&onCamera()==b;}
    static final float[][] STRUCK_ELBOW={{KNOCKED,0},{FIRST+.1f,-26},{DRAW+.18f,-24},{FINAL+.03f,-8},{FLIGHT+.35f,-32},{SPIRAL+.35f,-4},{SLAM+.06f,-6}};
    static final float[][] STRUCK_KNEE={{KNOCKED,0},{FIRST+.1f,14},{DRAW+.18f,30},{FINAL+.03f,58},{FLIGHT+.35f,28},{SPIRAL+.35f,6},{SLAM+.06f,4}};

    static float keyed(float[][] keys,float t){
        if(t<=keys[0][0])return keys[0][1];
        for(int i=1;i<keys.length;i++)if(t<=keys[i][0])return keys[i-1][1]+(keys[i][1]-keys[i-1][1])*smooth((t-keys[i-1][0])/(keys[i][0]-keys[i-1][0]));
        return keys[keys.length-1][1];
    }
    /** Its user's body at {@code t} on the beatdown's clock. */
    public static MotionPose user(float t){
        var f=USER.frame(t);var p=f.joints();
        // (2.215.0) the torso its keys turn (R6's way: its yaw to the left, its roll to the right), which the rig turns
        // about the hips: before, it was dropped (R6's frame leaves the torso to whoever turns the whole body), and its
        // user stood stiff from the waist as only their arms and head moved
        float[] body=p.joint[MotionPose.BODY];body[0]+=f.pitch();body[1]-=f.yaw();body[2]-=f.roll();
        p.elbow[0]=keyed(USER_ELBOW,t);p.elbow[1]=keyed(USER_LEFT_ELBOW,t);
        acting(t,p);
        return p;
    }
    /** (2.215.0) Its user's left hand on their hip in ⑩: the arm out and a little back from the shoulder, its front turned in to them, so its elbow lays the hand on the hip. */
    static final float[] HIP=R6.angles(R6.limbTurn(R6.dir(-50,-104),R6.dir(-10,80)));
    static final float HIP_ELBOW=-72;
    /** (2.215.0) The words of its user's line to them sewn there as the clip's sound has them (seconds on its clock). */
    static final float[] WORDS={10.84f,11.25f,11.84f,12.4f,12.72f,13.07f,13.62f,14f};
    /**
     * (2.215.0, the user: "사용자·스탠드가 굳어 있음") Its user's acting over its keys: alive all through it (breathing, hard
     * after the fight and slower through the line; the weight going from one leg to the other, the shoulders tipping
     * against the hips, the feet kept where they are; the head never quite still); a little lean into the opening blow;
     * ③ glancing round at the stand on their shoulder and back for the name, squared up on the boom (chest out, chin up,
     * arms flared), the name nodded out a syllable at a time; ④ all but still before the lens, glaring from under the
     * brow; ⑤ and ⑥ shouting with its rush, leaning into it, the head jerked by each shout and the shoulders working
     * (before, in ⑥ jabbing at the lens); thrown into its last blow with it; ⑩ a hand on the hip and the weight on one
     * leg, sizing them up (the head tipped and the chin up), leaning in to them through the line, nodding its words out,
     * the head tipped on its last.
     */
    static void acting(float t,MotionPose p){
        float[] head=p.joint[MotionPose.HEAD],body=p.joint[MotionPose.BODY],ra=p.joint[MotionPose.RIGHT_ARM],la=p.joint[MotionPose.LEFT_ARM],
            rl=p.joint[MotionPose.RIGHT_LEG],ll=p.joint[MotionPose.LEFT_LEG];
        float life=Ease.smooth(t,LANDS,LANDS+.3f)*(1-Ease.smooth(t,END-.35f,END));
        // (④ the lens at their eyes: nearly still there)
        float sway=life*(1-.75f*Ease.smooth(t,EYES-.12f,EYES)*(1-Ease.smooth(t,RUSH-.08f,RUSH)));
        float late=Ease.smooth(t,CLOSE,CLOSE+1.2f);
        float br=(1-late)*(float)Math.sin(2*Math.PI*t/1.5)+late*(1.2f-.4f*Ease.smooth(t,LINE,LINE_END))*(float)Math.sin(2*Math.PI*t/2.2+1);
        body[0]-=.9f*br*life;head[0]+=.4f*br*life;ra[2]+=1.2f*br*life;la[2]-=1.2f*br*life;p.bob-=.12f*br*life;
        float w=(float)Math.sin(2*Math.PI*t/3.7+.8)*sway;
        p.shift+=.45f*w;body[2]-=1.4f*w;head[2]-=.5f*w;
        float plant=(float)Math.toDegrees(Math.atan2(.45f*w,12));rl[2]+=plant;ll[2]+=plant;
        p.knee[0]+=6*Math.max(0,w);p.knee[1]+=6*Math.max(0,-w);
        head[1]+=sway*(1.1f*(float)Math.sin(t*1.13+.3)+.7f*(float)Math.sin(t*.53+1.9));
        head[0]+=sway*(.7f*(float)Math.sin(t*.91+1.1)+.4f*(float)Math.sin(t*1.77));
        float landed=kick(t,LANDS,.3f);body[0]+=4*landed;head[0]+=3*landed;
        // ③
        // ((2.216.0) round to their left, where it leans in now)
        float glance=Ease.smooth(t,NAME,NAME+.35f)*(1-Ease.smooth(t,VOICE-.35f,VOICE));
        head[1]-=10*glance;head[2]+=3*glance;
        float boom=kick(t,FLARE,.35f);body[0]-=4*boom;head[0]-=5*boom;ra[2]+=6*boom;la[2]-=6*boom;
        float said=kick(t,VOICE+.03f,.18f)+kick(t,VOICE+.38f,.2f);head[0]+=5*said;body[0]+=2*said;
        // ④
        head[0]+=4*Ease.smooth(t,EYES-.1f,RUSH)*(1-Ease.smooth(t,RUSH+.3f,RUSH+.6f));
        // ⑤ ⑥
        float shout=Ease.smooth(t,RUSH-.05f,RUSH+.12f)*(1-Ease.smooth(t,DRAW-.12f,DRAW+.04f));
        if(shout>0){
            float pulse=.5f+.5f*(float)Math.sin(2*Math.PI*6.5*t);pulse*=pulse;
            body[0]+=shout*(6+1.2f*pulse);head[0]+=shout*2.5f*pulse;head[2]+=shout*1.5f*(float)Math.sin(2*Math.PI*3.25*t);
            body[1]+=shout*3*(float)Math.sin(2*Math.PI*2.6*t);
            p.joint[MotionPose.RIGHT_ARM][0]+=shout*2.5f*(float)Math.sin(t*53);p.joint[MotionPose.LEFT_ARM][0]+=shout*2.5f*(float)Math.sin(t*49+1);
        }
        body[0]+=6*kick(t,FINAL,.3f);
        // ⑩
        float hip=Ease.smooth(t,CLOSE+.1f,CLOSE+.55f)*(1-Ease.smooth(t,END-.35f,END));
        if(hip>0){
            toward(la,HIP,hip);p.elbow[1]+=(HIP_ELBOW-p.elbow[1])*hip;
            p.shift+=.5f*hip;body[2]-=1.5f*hip;float lean=(float)Math.toDegrees(Math.atan2(.5f*hip,12));rl[2]+=lean;ll[2]+=lean;p.knee[0]+=8*hip;
            // sizing them up before they speak: the head tipped, turned a little, the chin up
            float up=Ease.smooth(t,CLOSE,LINE)*(1-Ease.smooth(t,LINE,LINE+.5f));head[2]+=4*up;head[1]-=5*up;head[0]-=3*up;
            body[0]+=4*hip*Ease.smooth(t,LINE-.2f,LINE_END)*(1-Ease.smooth(t,LINE_END+.05f,END));
            for(int i=0;i<WORDS.length;i++){float k=kick(t,WORDS[i]-.04f,.17f);head[0]+=3.5f*k;head[1]+=((i&1)==0?1.6f:-1.6f)*k;body[0]+=1.6f*k;body[1]+=((i&1)==0?-1.2f:1.2f)*k;}
            // swaying a little as they talk, the shoulders turning
            float talk=hip*Ease.smooth(t,LINE-.1f,LINE+.2f)*(1-Ease.smooth(t,LINE_END,END-.05f));
            body[1]+=1.8f*talk*(float)Math.sin(2*Math.PI*.85*t);body[2]+=1.1f*talk*(float)Math.sin(2*Math.PI*.6*t+1);
            // ((2.216.0) and rocking a little forward and back with it)
            body[0]+=1.3f*talk*(float)Math.sin(2*Math.PI*1.1*t+.4);
            float last=Ease.smooth(t,WORDS[6]-.12f,WORDS[6]+.13f)*(1-Ease.smooth(t,LINE_END,END-.05f));
            head[2]+=5*last;body[0]+=2*last;
        }
    }
    /** {@code joint} (pitch, yaw, roll in degrees, as the rig takes them) turned {@code k} of the way to {@code to}, the short way round. */
    static void toward(float[] joint,float[] to,float k){
        if(k<=0)return;
        float r=(float)Math.PI/180;
        var q=new org.joml.Quaternionf().rotationZYX(joint[2]*r,joint[1]*r,joint[0]*r);
        q.slerp(new org.joml.Quaternionf().rotationZYX(to[2]*r,to[1]*r,to[0]*r),Math.min(1,k));
        System.arraycopy(R6.angles(q),0,joint,0,3);
    }
    /** The one struck's limbs at {@code t}: jerked by each of the rush's fists as it lands, flailing as they fly, straining against the threads, jolted as they are slammed in. */
    public static MotionPose struck(Beat b,float t){
        boolean gate=gatePosed(b,t);
        var fr=(gate?GATE_BODY:b.wall()?STRUCK_WALL:STRUCK_GROUND).frame(t);var p=fr.joints();
        // ((2.217.0) the torso its keys turn, about the hips, as its user's: the chest folded as they are thrown up)
        float[] torso=p.joint[MotionPose.BODY];torso[0]+=fr.pitch();torso[1]-=fr.yaw();torso[2]-=fr.roll();
        float e=keyed(STRUCK_ELBOW,t),k=keyed(STRUCK_KNEE,t);
        p.elbow[0]=p.elbow[1]=e;p.knee[0]=k;p.knee[1]=k*.85f;
        // ((2.217.0) thrown up, one knee drawn up and the other hanging: the clip's)
        float flung=Ease.smooth(t,FLIGHT,FLIGHT+.25f)*(1-Ease.smooth(t,YANK-.03f,YANK+.04f));p.knee[0]+=22*flung;p.knee[1]-=14*flung;
        // ((2.217.0) on its camera, plunging into the fence: their knees bent, the feet trailing; straightening as their
        // hips swing on under them)
        if(gate){float dive=Ease.smooth(t,WIDE-.012f,WIDE+.012f)*(1-Ease.smooth(t,SLAM,SLAM+.12f));p.knee[0]+=58*dive;p.knee[1]+=40*dive;}
        // (2.215.0) their knees giving under the opening blow, their arms thrown up
        float knocked=kick(t,LANDS+STOP,.3f);p.knee[0]+=24*knocked;p.knee[1]+=20*knocked;p.elbow[0]-=18*knocked;p.elbow[1]-=18*knocked;
        float jr=0,jl=0,lr=0,ll=0,pitch=0,yaw=0,roll=0;
        // (2.213.0) from right in front of their face on this client's cutscene camera: their head whipped round by every
        // fist of the flurry (StoneFlurry), away from the side it comes from, back off one under the jaw
        boolean pov=pov(b,t)&&onCamera()==b;
        if(pov)for(var w:StoneFlurry.felt(b,t)){
            float j=w.heavy()?1.9f*StoneFlurry.snap(t,w.at(),.08f,StoneFlurry.hold(b,w.k()))*(w.k()>=StoneFlurry.BUTTON?1.3f:1):StoneFlurry.snap(t,w.at(),.055f,0);if(j==0)continue;
            int s=b.seed+w.k()*131;float x=(float)Ease.hash(s+4);
            jr+=(float)(Ease.hash(s)-.5)*36*j;jl+=(float)(Ease.hash(s+1)-.5)*36*j;
            yaw+=w.side()*(15+7*x)*j;pitch-=(5+5*x-7*w.high())*j;roll-=w.side()*(5+3*x)*j;
        }
        int n=pov?0:fists(b,t);
        for(int i=Math.max(0,n-3);i<n;i++){
            float at=fistAt(b,i);boolean heavy=DiamondRushHits.heavy(i,b.seed);
            float j=(heavy?HEAVY_JOLT*kick(held(t,at,HEAVY_HOLD),at,.075f):OUTSIDE*kick(t,at,.06f))*LIMB_JOLT;int s=b.seed+i*131;
            int side=side(i),h=height(b,i);
            jr+=(float)(Ease.hash(s)-.5)*40*j;jl+=(float)(Ease.hash(s+1)-.5)*40*j;
            lr+=(float)(Ease.hash(s+2)-.5)*14*j;ll+=(float)(Ease.hash(s+3)-.5)*14*j;
            float x=(float)Ease.hash(s+4);
            if(h==1){yaw+=side*(14+6*x)*j;pitch-=(6+4*x)*j;roll-=side*(4+3*x)*j;}
            else if(h==0){pitch+=(6+5*x)*j;yaw+=side*5*j;}
            else{pitch+=(11+6*x)*j;yaw+=side*4*j;}
        }
        // the opening blow snaps the head back
        pitch-=16*kick(t,LANDS,.18f);
        float fly=Ease.smooth(t,FLIGHT,FLIGHT+.15f)*(1-Ease.smooth(t,SPIRAL,SPIRAL+.2f));
        jr+=fly*16*(float)Math.sin(t*8.7);jl+=fly*16*(float)Math.sin(t*7.9+1.3);lr+=fly*12*(float)Math.sin(t*6.6+.4);ll+=fly*12*(float)Math.sin(t*7.1+2);
        float strain=Ease.smooth(t,SPIRAL+.3f,SPIRAL+.5f)*(1-Ease.smooth(t,YANK,YANK+.1f));
        jr+=strain*3*(float)Math.sin(t*43);jl+=strain*3*(float)Math.sin(t*39+1);pitch+=strain*4*(float)Math.sin(t*17);
        float slam=kick(t,SLAM,.1f);jr+=8*slam;jl-=8*slam;pitch-=10*slam;
        // (2.215.0) thrown up (the clip's): their arms out to their sides, the forearms bent up, the hands clawed (before,
        // straight out to their sides: a T), flailing
        // ((2.217.0, the user's notes on the clip's D: "날아갈 때 손끝이 팔꿈치보다 낮고") clawed from the last blow on,
        // all but there as they are cut to (FLY): before, from FLIGHT+.04 to FLIGHT+.3, their hands up by their ears as ⑦ began)
        float claw=Ease.smooth(t,FINAL,FLIGHT+.1f)*(1-Ease.smooth(t,YANK-.03f,YANK+.04f));
        if(claw>0){
            toward(p.joint[MotionPose.RIGHT_ARM],CLAW_R,claw);toward(p.joint[MotionPose.LEFT_ARM],CLAW_L,claw);
            p.elbow[0]+=(CLAW_ELBOW-p.elbow[0])*claw;p.elbow[1]+=(CLAW_ELBOW-p.elbow[1])*claw;
        }
        // (2.217.0) at the fence on this client's cutscene camera: trembling (its user still: the clip's)
        if(gate&&t>=SLAM){float tremble=Ease.smooth(t,SLAM+.2f,SLAM+.6f)*(b.killed?0:1);jr+=tremble*1.4f*(float)Math.sin(t*37);jl+=tremble*1.4f*(float)Math.sin(t*41+1);pitch+=tremble*.9f*(float)Math.sin(t*47+2);roll+=tremble*.7f*(float)Math.sin(t*43);}
        // (2.214.0) breathing hard, sewn there (⑩), unless it killed them
        float breathe=b.killed?0:Ease.smooth(t,CLOSE,CLOSE+.6f);
        if(breathe>0){
            float in=(float)Math.sin(t*2.6);pitch+=breathe*1.8f*in;jr+=breathe*1.2f*in;jl+=breathe*1.2f*in;
            // (2.215.0) their head lolling; flinching at its user's last words
            yaw+=breathe*5*(float)Math.sin(t*.8+.5);roll+=breathe*3*(float)Math.sin(t*.6+1.3);pitch-=breathe*5*kick(t,WORDS[6]-.02f,.25f);
        }
        p.joint[MotionPose.RIGHT_ARM][0]+=jr;p.joint[MotionPose.LEFT_ARM][0]+=jl;
        p.joint[MotionPose.RIGHT_LEG][0]+=lr;p.joint[MotionPose.LEFT_LEG][0]+=ll;
        p.joint[MotionPose.HEAD][0]+=pitch;p.joint[MotionPose.HEAD][1]+=yaw;p.joint[MotionPose.HEAD][2]+=roll;
        return p;
    }
    /** The body of {@code player} this frame if a beatdown has them (its user, or the one struck; null if none does). */
    public static MotionPose of(PlayerEntity player,float delta){
        var b=of(player.getUuid());
        if(b!=null&&b.scene){
            float t=b.age(delta);
            if(t>=LANDS+.02f&&t<b.over()+.1f){
                var p=user(t);
                // (2.217.0) drawn in the cell on its cutscene's camera: their head turned and tipped as it has them
                var st=onCamera()==b?posed(b,t):null;
                if(st!=null){p.joint[MotionPose.HEAD][0]+=st.headPitch();p.joint[MotionPose.HEAD][1]+=st.headYaw();}
                // ((2.217.0) ④ on its cutscene's camera: their eyes swung round to their right, off the frame's left,
                // toward where ⑤ has the one struck; cut off with ④, ⑤ drawing them in the cell)
                if(onCamera()==b)p.joint[MotionPose.HEAD][1]+=EYES_AIM*aim(t);
                return p;
            }
        }
        return struckOf(player,delta);
    }
    /** The body of {@code e} this frame if a beatdown has them as the one struck (null if none does): eased back to their own once it lets them go. */
    public static MotionPose struckOf(Entity e,float delta){
        var s=struck(e);if(s==null)return null;
        float t=s.age(delta),over=s.over();
        if(t>=LANDS&&t<over)return struck(s,t);
        if(t<LANDS)return null;
        if(!s.cut&&(s.killed||dead(e)))return struck(s,Math.min(t,END-.001f));
        float u=smooth((t-over)/(s.cut?CUT_RELEASE:RELEASE));if(u>=1)return null;
        var p=struck(s,over-.001f);var stand=(s.wall()?STRUCK_WALL:STRUCK_GROUND).frame(LANDS).joints();
        for(int i=0;i<p.joint.length;i++)for(int j=0;j<3;j++)p.joint[i][j]+=MathHelper.wrapDegrees(stand.joint[i][j]-p.joint[i][j])*u;
        p.elbow[0]*=1-u;p.elbow[1]*=1-u;p.knee[0]*=1-u;p.knee[1]*=1-u;
        return p;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /** A shot: where the eye is, what it looks at, its lens (degrees). */
    record Shot(Vec3d eye,Vec3d look,double fov){}
    static float u(float t,float a,float b){return smooth((t-a)/(b-a));}
    /**
     * The cuts: ② the opening blow on their face, ③ its naming, ④ its user's eyes, ⑤ the rush (two: (2.213.0) the second,
     * ⑤′, from right in front of their face), ⑥ its user and the stand from where they are struck, ⑦ thrown up, ⑧ the
     * threads, ⑨ sewn, ⑩ close by them. (2.214.0, the user: "이 장면은 다 넣었으면 좋겠는데", the clip's last 12 seconds:
     * ⑤ ⑥ ⑦ ⑧ ⑩ are the clip's own shots of them.)
     */
    static final float[] CUTS={LANDS,NAME,EYES,RUSH,RUSH2,SIDE_FROM,FLY,WIDE,CLOSE,END};
    /**
     * (2.216.0, the user: "너가 저 원본 영상을 보고 제대로 분석하고 처음부터 다시 만들어") ②, the clip's first shot of them
     * struck: from beside them on the side its fist comes in from (their left, its user's right, where it stands for its
     * opening punch: blocks) and before their face (toward its user), a little under their eyes, looking at their face: it
     * three-quarters on in the middle of the frame (the clip's is side on, from a little behind them: side on, a skin's head
     * is only its hair), the thread arm coming in from the frame's edge onto it, on the lens's side of it (from the far
     * side their head hid it), their shoulder at the bottom; its eye and what it looks at going with their head as it is
     * knocked back (B_FOLLOW of the way: left where it was, it went past the lens and the frame had the back of their head);
     * its lens, closing in a little. (2.217.0, the user's notes: "도입을 남긴다면 첫 타 때 상대가 왜 철창 반대편에 있게 되는지
     * 공간을 연결해 줘. 첫 타 직전부터 붉은 세로 창살 또는 철망 그림자를 넣고") Just beyond the fence (B_FORE: before, .6, in
     * the cell right at it, where its bars would have crossed their face this near the lens): its bars (StoneCage.BARS)
     * going off to the left of their face, the thread arm coming in between two of them, the yard beyond the fence behind
     * (the rush's backdrop: StoneStage); the cell's from the first blow (before it lands the server has not said whom it
     * hits).
     */
    /**
     * (2.217.0) ④: how far its user's head swings round to their right through it (degrees: their look off the frame's left,
     * as ③'s and ⑤'s cameras have the one struck on it; the lens straight before them, a lens round to their left was in
     * the stand leaning on that shoulder), between when (seconds into it), and how far its lens pans after it (blocks to
     * their right: their eyes kept right of the middle).
     */
    static final float EYES_AIM=28,EYES_AIM_FROM=.08f,EYES_AIM_TO=.32f;static final double EYES_LEAD=.16;
    /** How far its user's eyes have swung round in ④ at {@code t} (0 to 1; on its cutscene's camera alone, and only to its cut). */
    static float aim(float t){return t>=RUSH?0:Ease.smooth(t,EYES+EYES_AIM_FROM,EYES+EYES_AIM_TO);}
    static final double B_SIDE=.7,B_FORE=.38,B_LOW=.05,B_PAST=.15,B_FOLLOW=.9;static final float B_FOV=56,B_CLOSE=4;
    /**
     * (2.216.0) ③, the clip's: from in front of its user (blocks ahead, from far to near: closing in slowly, short of the one
     * struck behind it), a little to their left (their face turned a little to the frame's left), at their eyes' height;
     * looking a little to their left of their face (they left of the middle, its stand leaning in on their left shoulder on
     * the right) at their eyes' height; its lens, closing in.
     */
    static final double N_FAR=2.4,N_NEAR=1.8,N_SHORT=.95,N_SIDE=.35,N_UP=1.5,N_LOOK=.3,N_LOOK_UP=1.62;static final float N_FOV=44,N_CLOSE=6;
    /**
     * ⑤, the clip's first shot of the rush (its A). (2.217.0, the user: "붉은 철망에서 때리는 구도도 너무너무 이상함",
     * their notes on the clip's A and their drawing: "본체와 스탠드는 같은 쪽, 상대는 철망 건너편", "카메라를 스탠드 등
     * 뒤, 본체 쪽 어깨 가까이로 옮겨. 어깨 높이보다 살짝 낮은 곳에서 상대 얼굴을 비스듬히 올려다봐"; before, from its
     * user's left and before their face, the fence painted behind all three) From in the cell (StoneCage) behind the
     * stand's back at its left, a little under its shoulders (the cell's: along from the fence, up, across), looking up
     * through the fence at the one struck beyond it (degrees right of the way to them, up), the frame turned (degrees: the
     * bars' tops lean to the left) and its lens (degrees up and down: their face about a quarter of the way across, the
     * back of the stand's head and its broad shoulders past the middle, its user's face at the right edge, the stand's
     * waist under the frame). At the cut it is in close on their face and the fists coming in through the fence (A_IN
     * blocks toward it, its lens A_TIGHT narrower), easing out to the three of them over A_OPEN seconds. (2.218.0, the
     * user: "철망 장면은 원본 영상은 카메라가 더 가까이 있고 스톤프리의 상체만 보이고 더 격하게 때려") Close on the stand's
     * left, a little behind it (some 1.7 blocks from it, about 95 degrees round from the way it looks at them; straight
     * behind it, the back of its head and its back hid them whole), a little over its shoulders, near level, a wider lens:
     * its chest, head and arms big in the middle (its waist under the frame), its user's head as big at the right edge,
     * the one struck beyond the fence left of the middle and up, its fists thrown across the frame on into their face
     * (before, 3.3 blocks back from the fence through a long lens: the three heads small and alike, its whole body in the
     * frame).
     */
    static final double A_EYE_ALONG=-2.1,A_EYE_UP=1.75,A_EYE_ACROSS=.14,A_YAW=18.4,A_PITCH=2,A_IN=0;static final float A_ROLL=8,A_LENS=50,A_TIGHT=11,A_OPEN=.2f;
    /**
     * (2.217.0) ⑤ on its camera: its user drawn behind the stand at its right (the cell's: along, across), turned toward
     * them (degrees right of its way) with their head on round to the lens (degrees: their eye, the line of the nose and
     * the jaw seen) and their chin a little up; the stand drawn risen and a little nearer them (blocks); the one struck held up against the fence
     * (blocks), their head knocked down a third of a second in and thrown up after (seconds in: the clip's 0.5 and 0.85).
     * (2.218.0) The camera close behind the stand: the stand drawn in the cell before its user (the cell's: along,
     * across), risen till its shoulders are at their face (A_STAND_UP, the one struck held a little lower, A_LIFT), its
     * fists' reach from them (1.2 blocks), turned to it, its chest drawn back a little and its arms run out a little
     * further (A_BACK, A_REACH): its fists on their face; its user behind it at its right (their face at the frame's
     * right edge), turned to them with their head on round to the lens. Before, the stand stood at the fence beside them
     * (its world place, nearer them and to their right) and its user further on to the right, all three side by side
     * across the long lens, its fists thrown up from under their face.
     */
    static final double A_USER_ALONG=-1.25,A_USER_ACROSS=1.15,A_STAND_ALONG=-.7,A_STAND_ACROSS=1.1,A_STAND_UP=-.2,A_LIFT=.4,A_TO_FENCE=.18,A_ASIDE=-.1;static final float A_USER_TURN=-40,A_USER_LOOK=-35,A_USER_PITCH=-10,A_HEAD_DOWN=.3f,A_HEAD_UP=.5f,A_BACK=14,A_REACH=1.3f,A_RAISE=35;
    /** (2.218.0) ⑨: where its user is drawn in the cell (the cell's: along, across), still where ⑤ had them before (⑤'s own moved with its camera). */
    static final double G_USER_ALONG=-.8,G_USER_ACROSS=1.85;
    /** (2.217.0) Their face as ⑤ holds it up against the fence (their head drawn risen, nearer the fence and to the left: the jolt's A_LIFT, A_TO_FENCE, A_ASIDE). */
    static Vec3d fencedFace(Beat b,float t){return head(b,victim(b,t,false),t).add(0,A_LIFT,0).subtract(b.f.multiply(.25+A_TO_FENCE)).subtract(b.r.multiply(A_ASIDE));}
    /**
     * (2.216.0, the user: "6번이 원본과 너무 달라 원본은 측면에서 때리고") ⑥, the clip's C. (2.217.0, the user: "측면에서
     * 때리는게 너무 이상함 일단 너무 카메라가 멀리있고", their notes: "본체 앞쪽 사선에서 가슴 위를 잡고 약간 올려다봐.
     * 본체 얼굴 중심은 화면 가로 35~40%, 스탠드 고글은 55~65% 부근") Close, on the slant before its user to their left
     * (blocks ahead of them, up, to their right: before, 2.2 blocks out from their head, level with its top), a little
     * under their face, looking up at them and the stand close behind them (blocks ahead, up, to their right): from their
     * chest up, their face a little left of the middle, the stand's goggles right of it, their lower bodies out of the
     * frame; its lens (degrees), closing in.
     */
    static final double C_EYE_FW=1.15,C_EYE_RT=-1.46,C_UP=1.3,C_LOOK_FW=-.3,C_LOOK_UP=1.7,C_LOOK_RT=.25;static final float C_FOV=34,C_CLOSE=2;
    /**
     * (2.216.0) ⑥ on its camera: its stand behind its user over their left shoulder, risen (blocks ahead, to their right,
     * up). (2.217.0, the user's notes: "스탠드의 턱이 본체 머리 바로 위, 어깨가 본체 어깨 뒤에 겹치도록 거리를 줄여줘")
     * Close behind them, its chin just over their head (before, a block behind them and further out).
     */
    static final double SIDE_STAND_FW=-.8,SIDE_STAND_RT=-.2,SIDE_STAND_UP=-.05;static final float SIDE_AIM=20,SIDE_ARM=1.3f;
    /**
     * (2.217.0, the user's notes on the clip's C: "원본 4.05초처럼 마지막 팔이 어깨부터 크게 돌아 왼쪽 위로 프레임을 덮는
     * 순간 다음 컷으로 잘라줘") Where its last blow is thrown in ⑥ on its cutscene's camera, from its {@code shoulder}: on
     * past a point SWING_NEAR blocks before the lens, SWING_LEFT left of the middle of the frame and SWING_UP over it
     * (the frame's upper left, close), SWING_PAST as far as that from its shoulder: its arm over the upper left of the
     * frame as it lands and as it is cut (FLY), its fist past the lens (they are behind it, out of the frame). Before, at
     * their chest: its arm straight out across the middle of the frame to its left edge, thin.
     */
    static Vec3d swingTo(Beat b,float t,Vec3d shoulder){
        Vec3d eye=b.at(b.from,C_EYE_FW,C_UP,C_EYE_RT),d=b.at(b.from,C_LOOK_FW,C_LOOK_UP,C_LOOK_RT).subtract(eye).normalize();
        Vec3d rt=d.crossProduct(new Vec3d(0,1,0)).normalize(),upv=rt.crossProduct(d);
        Vec3d by=eye.add(d.multiply(SWING_NEAR)).subtract(rt.multiply(SWING_LEFT)).add(upv.multiply(SWING_UP));
        return shoulder.add(by.subtract(shoulder).multiply(SWING_PAST));
    }
    static final double SWING_NEAR=1.1,SWING_LEFT=.42,SWING_UP=.2,SWING_PAST=1.35;
    /**
     * (2.214.0) ⑦, the clip's: its eye in front of them (blocks toward its user) and a little under what it looks at; what
     * it looks at goes up them (blocks off their feet: their hips, then their shoulders, their head in the frame all the
     * way) and up their flight behind them (a little slower than they go: as long, of a second, to come most of the way);
     * its lens.
     */
    static final double D_FAR=1.55,D_DOWN=.1,D_LOW=.55,D_HIGH=1.3;static final float D_TAU=.36f,D_FOV=58;
    /**
     * (2.217.0, the user's notes on the clip's D: "다리에서 상체까지 0.2~0.3초 안에 잡아") What ⑦ looks at goes up them
     * (blocks off their feet): their knees as it cuts in, their chest D_KEYS seconds on, back down to graze their legs, and
     * settled on their chest (before, from their hips to their shoulders over half a second).
     */
    static final float[][] D_KEYS={{0,.35f},{.22f,1.3f},{.3f,1.12f},{.4f,1.25f}};
    /** (2.214.0) ⑧, the clip's: still in front of them, at their shoulders (blocks off their feet), closing in a little, a little under it; its lens. */
    static final double E_FAR=1.6,E_IN=.15,E_AT=1.3,E_DOWN=.12;static final float E_FOV=60,E_CLOSE=3;
    /** (2.216.0) ⑦ and ⑧ are one shot: how long before its threads catch them (SPIRAL) its framing goes over from ⑦'s to ⑧'s (seconds). */
    static final float D_TO_E=.45f;
    /**
     * (2.217.0, the user's notes on the clip's G, "여기가 최우선이야": "카메라를 복도 쪽, 상대 등 뒤 사선에 두고 허리보다
     * 낮은 곳에서 올려다봐. 철문은 화면 중앙보다 약간 오른쪽, 회색 복도와 소실점은 왼쪽") ⑨ from the hall (the cell's: along
     * from the fence, up, across), low behind them at its user's left of them, looking up through the fence into the cell
     * (at a point of the cell), still but for closing in a little (degrees of its lens). Before, a wide shot of them sewn to
     * the wall from out before it.
     */
    static final double G_EYE_ALONG=2,G_EYE_UP=.55,G_EYE_ACROSS=-2.6,G_AT_ALONG=.3,G_AT_UP=1.85,G_AT_ACROSS=-.3;static final float G_LENS=50,G_CLOSE=2;
    /**
     * (2.217.0, the user's notes: "마지막에 카메라를 두 얼굴 가까이로 바로 전환해 줘. 눈 사이를 굵은 세로 창살 하나가 가르고,
     * 가는 철망 너머로 본체 눈이 보이면 돼") ⑩ from the hall beside their face at the fence: H_ROUND degrees round from
     * behind their head to its right (toward the lens's side: its user's left), H_FAR blocks out from the middle of it
     * (closing in H_IN), H_UP over it; looking H_TURN of the way from its user's eyes to their face, its lens. Its user
     * drawn in the cell close under their face (along, across), its stand further back on the far side of them (out of the
     * frame).
     */
    static final double H_EYE_ALONG=.2,H_EYE_UP=2.3,H_EYE_ACROSS=-.5,H_IN=.1,H_TURN=.6,H_USER_ALONG=-.65,H_USER_ACROSS=.25,H_USER_UP=.2,H_STAND_ALONG=-1.6,H_STAND_ACROSS=-1.3;static final float H_LENS=46;
    /** The shot at {@code t}, the storyboard's shot for shot; what it looks at goes with the bodies (the one struck without each fist's jolt). */
    static Shot at(Beat b,float t){
        float k;
        if(t<CUTS[1]){
            // ② (2.216.0, the clip's) from beside them on the side its fist comes from, their head side on: its fist out on
            // its thread into their face from off the edge of the frame, knocking them back
            k=u(t,CUTS[0],CUTS[1]);
            Vec3d struck=head(b,victim(b,Math.min(t,LANDS+STOP),false),t),head=struck.lerp(head(b,victim(b,t,false),t),B_FOLLOW);
            Vec3d eye=head.add(b.r.multiply(B_SIDE-.06*k)).subtract(b.f.multiply(B_FORE)).add(0,-B_LOW,0);
            return new Shot(eye,head.subtract(b.f.multiply(B_PAST)),B_FOV-B_CLOSE*k);
        }
        if(t<CUTS[2]){
            // ③ (2.216.0, the clip's) its user from in front, a little to their left, the stand leaning in on their left
            // shoulder; closing in slowly (the red of the clip's room behind them: StoneStage)
            k=u(t,CUTS[1],CUTS[2]);
            double room=b.holdAlong()-N_SHORT,far=Math.min(N_FAR,room),near=Math.min(N_NEAR,room-.2);
            Vec3d eye=b.at(b.from,far+(near-far)*k,N_UP,-N_SIDE);
            return new Shot(eye,b.at(b.from,0,N_LOOK_UP,-N_LOOK),N_FOV-N_CLOSE*k);
        }
        if(t<CUTS[3]){
            // ④ its user's eyes, close: (2.217.0, the user's notes: "눈 확대에서 본체가 보는 방향을 다음 컷의 상대 위치와
            // 맞춰줘") their eyes swung round off the frame's left, where ⑤ has the one struck (drawn so on this camera: EYES_AIM), the
            // lens panning a little after them so they stay right of the middle
            k=u(t,CUTS[2],CUTS[3]);
            return new Shot(b.at(b.from,.77-.05*k,EYES_UP,0),b.at(b.from,0,EYES_UP,EYES_LEAD*aim(t)),30-3*k);
        }
        if(t<CUTS[4]){
            // ⑤ (2.217.0, the clip's A) from in the cell behind the stand's back, looking up through the fence at the one
            // struck beyond it, close in on their face at the cut and out to the three of them
            Vec3d eye=set(b,A_EYE_ALONG,A_EYE_UP,A_EYE_ACROSS);
            double yw=Math.toRadians(A_YAW),pt=Math.toRadians(A_PITCH);
            Vec3d way=b.f.multiply(Math.cos(pt)*Math.cos(yw)).add(b.r.multiply(Math.cos(pt)*Math.sin(yw))).add(0,Math.sin(pt),0);
            Vec3d face=fencedFace(b,t),to=face.subtract(eye).normalize();
            float open=Ease.smooth(t,RUSH,RUSH+A_OPEN);
            Vec3d e=eye.add(to.multiply(A_IN*(1-open)));
            return new Shot(e,e.add(to.multiply(1-open).add(way.multiply(open)).normalize()),A_LENS-A_TIGHT*(1-open));
        }
        // ⑤′ (2.213.0) their face beaten, from right in front of it: its fists shot into it out of every edge of the
        // frame (the clip's own shot of it; StoneFlurry)
        if(t<CUTS[5])return povShot(b,t);
        if(t<CUTS[6]){
            // ⑥ (2.217.0, the clip's C) its user from before them on the slant to their left, close, from the chest up and
            // a little under their face: their face left of the middle, its stand close behind their left shoulder on the
            // right (drawn there on this camera: framedFeet), its chin over their head; its fists across the frame to the
            // left past the lens (StoneBeatdownFx.fists), its last thrown over the frame's upper left as it is cut (swingTo)
            k=u(t,CUTS[5],CUTS[6]);
            return new Shot(b.at(b.from,C_EYE_FW,C_UP,C_EYE_RT),b.at(b.from,C_LOOK_FW,C_LOOK_UP,C_LOOK_RT),C_FOV-C_CLOSE*k);
        }
        if(t<CUTS[7]){
            // ⑦ ⑧ (2.216.0: one shot, the clip's D and E) from in front of them, low: struck, thrown up and back, the camera
            // going up after them and up them, never turning, their arms flung out; at the top of their flight closing in on
            // them as its threads fly in and wind round them; held still from the yank, they yanked down out of it
            float at=Math.min(t,YANK);
            double g=at<FLIGHT?0:1-Math.exp(-(at-FLIGHT)/D_TAU),h=keyed(D_KEYS,at-FLY);
            Vec3d up=b.at(b.hold,.12,0,0).lerp(apex(b),g).add(0,h,0);
            Shot d=new Shot(up.subtract(b.f.multiply(D_FAR)).add(0,-D_DOWN,0),up,D_FOV-2*u(at,FLY,SPIRAL));
            float e=Ease.smooth(at,SPIRAL-D_TO_E,SPIRAL);
            if(e<=0)return d;
            k=u(at,SPIRAL,YANK);
            Vec3d them=onBody(victim(b,at,false),facing(b,at),0,E_AT,0);
            Shot w=new Shot(them.subtract(b.f.multiply(E_FAR-E_IN*k)).add(0,-E_DOWN,0),them,E_FOV-E_CLOSE*k);
            return new Shot(d.eye().lerp(w.eye(),e),d.look().lerp(w.look(),e),d.fov()+(w.fov()-d.fov())*e);
        }
        if(t<CUTS[8]){
            // ⑨ (2.217.0, the clip's G: "여기가 최우선이야") from the hall, low behind them at their right: they yanked into
            // the fence face first, their back and the back of their head to the lens, their threads on into the cell
            return new Shot(set(b,G_EYE_ALONG,G_EYE_UP,G_EYE_ACROSS),set(b,G_AT_ALONG,G_AT_UP,G_AT_ACROSS),G_LENS-G_CLOSE*u(t,CUTS[7],CUTS[8]));
        }
        // ⑩ (2.217.0, the clip's last shot) from the hall beside their face: theirs on the left, bent back and turned to the
        // lens, its user's beyond the fence on the right, glaring up at them, a bar between
        k=u(t,CUTS[8],CUTS[9]);
        Body v=gate(b,Math.min(t,END-.001f));
        Vec3d face=onBody(v,b.yaw+180,0,EYES_UP,FACE_FRONT),user=set(b,H_USER_ALONG,EYES_UP+.08+H_USER_UP,H_USER_ACROSS);
        Vec3d look=face.multiply(H_TURN).add(user.multiply(1-H_TURN)),eye=set(b,H_EYE_ALONG,H_EYE_UP,H_EYE_ACROSS);
        eye=eye.add(look.subtract(eye).normalize().multiply(H_IN*k));
        return new Shot(eye,look,H_LENS-2*k);
    }
    /**
     * The lens (degrees up and down, the frame 16:9) that holds every one of {@code at} looking along {@code look} from
     * {@code eye}, each with its margin (radians) about it, up and down and to either side.
     */
    static double lens(Vec3d eye,Vec3d look,Vec3d[] at,double[] margin){
        Vec3d d=look.normalize(),right=d.crossProduct(new Vec3d(0,1,0));
        right=right.lengthSquared()<1e-8?new Vec3d(1,0,0):right.normalize();
        Vec3d up=right.crossProduct(d);
        double need=0;
        for(int i=0;i<at.length;i++){
            Vec3d v=at[i].subtract(eye);double z=Math.max(1e-3,v.dotProduct(d));
            double across=Math.min(Math.atan2(Math.abs(v.dotProduct(right)),z)+margin[i],1.5),high=Math.atan2(Math.abs(v.dotProduct(up)),z)+margin[i];
            need=Math.max(need,Math.max(2*high,2*Math.atan(Math.tan(across)/(16/9.0))));
        }
        return Math.toDegrees(need);
    }
    /** The middle of a head (blocks off the feet). */
    static final double HEAD_MID=1.72;

    // ───────────────────────────── (2.217.0) the cell its camera sees it in ─────────────────────────────

    /**
     * (2.217.0, the user's notes and their drawing: "철창은 그대로 두고, 카메라를 반대편으로 옮긴다", "붉은 창살은 두 장면을
     * 연결하는 공간 기준이다. 실제 맵의 블록을 바꿀 필요는 없다") Its cutscene's camera sees the rush through the fence (⑤) and
     * the one struck yanked into it and the two faces (⑨ ⑩) in a cell (StoneCage): a fence across the way from its user to
     * them, CAGE_IN blocks short of where they are held (their face a little beyond it), its user and its stand on the near
     * side, the hall beyond. Nothing of the world changes: the one struck is drawn at the fence, and its user and its stand
     * in the cell, on that camera alone.
     */
    static final double CAGE_IN=.5;
    /** The cell's origin: on the fence in line with them, on the ground where they are held. */
    static Vec3d cage(Beat b){return b.hold.subtract(b.f.multiply(CAGE_IN));}
    /** A point of the cell (blocks: along from the fence toward the hall, up, across to its user's right). */
    static Vec3d set(Beat b,double along,double up,double across){return b.at(cage(b),along,up,across);}
    /** Whether {@code t} is the rush through the fence (⑤), and from the one struck at the fence on (⑨ ⑩), while it runs. */
    static boolean fenced(Beat b,float t){return b.scene&&t>=RUSH&&t<RUSH2&&t<b.over();}
    static boolean gated(Beat b,float t){return b.scene&&t>=WIDE&&t<b.over();}
    /** (2.217.0) Whether {@code t} is the first blow's shot (②), while it runs: the fence's bars beside their face. */
    static boolean firstBlow(Beat b,float t){return b.scene&&t>=LANDS&&t<NAME&&t<b.over();}
    /** Which of the cell its camera's shot at {@code t} has (StoneCage: its fence, its walls, its hall; 0: none). */
    static int caged(Beat b,float t){return firstBlow(b,t)?StoneCage.BARS:fenced(b,t)?StoneCage.FENCE:gated(b,t)?StoneCage.FENCE|StoneCage.WALLS|StoneCage.HALL|StoneCage.DOOR:0;}
    /** A bump of height 1 at {@code at}, about {@code wide} seconds wide (a smooth function of the clock). */
    static float bump(float t,float at,float wide){float x=(t-at)/wide;return (float)Math.exp(-x*x);}
    /** Whether the one struck is on its way into the fence or at it at {@code t}, as this client's cutscene camera has them (gate). */
    static boolean gateOn(Beat b,float t){return b.scene&&t>=YANK&&onCamera()==b;}
    /**
     * (2.217.0, the user's notes on the clip's F and G, "여기가 최우선이야": "상대가 얼굴부터 철창으로 끌려가야 해. 현재는
     * 등부터 돌벽에 붙고 카메라를 보며 양팔을 벌려. 이 방향부터 고쳐줘", "상체가 먼저 도착하고 무릎과 발은 화면 왼쪽 뒤로
     * 날아가", "얼굴이 닿고 약 0.07초 뒤 멈춰", "골반과 다리는 더 나아갔다가 떨어지며 교차") Where the one struck is on this
     * client's cutscene camera from the yank: yanked out of the air by its threads, down first (GATE_DROP of the way) and in
     * to the fence faster and faster, their face and chest first (leaning into it, their head leading and their legs
     * trailing back), facing its user all the way (their face on the bars at SLAM: GATE along from the fence, up); stopped
     * there, pressed in a moment and sagging, their hips and legs swinging on under them and settling; hanging there by
     * its threads, swaying a little. (Elsewhere, and on every other camera, slammed into the wall behind them: sewn.)
     */
    static final double GATE_ALONG=.08,GATE_UP=2.17,GATE_SNATCH=1.3,GATE_TOWARD=.2,GATE_FROM=.45,GATE_LOW=.14;
    static final float GATE_DIVE=-34,GATE_HANG=-5,GATE_BACK=24,GATE_PLUNGE=-48;
    static Body gate(Beat b,float t){
        float facing=b.yaw+180;
        Vec3d face=set(b,GATE_ALONG,GATE_UP,0);
        if(t<WIDE){
            // F (the clip's 6.35 to 6.53): snatched down where they hang in ⑧'s frame, faster and faster, their hips and
            // shoulders first and their head last (thrown back), a little in toward its user: by the cut only the top of
            // their head is left at the frame's foot
            Body from=thrown(b,YANK-1e-4f,false);
            float u=Ease.unit(t,YANK,WIDE),down=u*u,back=Ease.smooth(u,0,.6f);
            Vec3d start=onBody(from,facing,0,EYES_UP,FACE_FRONT);
            Vec3d at=start.add(0,-GATE_SNATCH*down,0).subtract(b.f.multiply(GATE_TOWARD*down));
            return faced(at,from.lean()+(GATE_BACK-from.lean())*back,from.roll()*(1-back),from.spin()*(1-back),facing);
        }
        if(t<SLAM){
            // G (from the cut, the clip's 6.53): the last of it, from just out from the fence and a little under where
            // their face lands, faster and faster in, plunging into it face first (leaning in hard, their legs trailing
            // back toward the lens), their face on the bars at SLAM
            float u=Ease.unit(t,WIDE,SLAM),in=u*u*(1.6f-.6f*u);
            Vec3d start=face.add(b.f.multiply(GATE_FROM)).add(0,-GATE_LOW,0);
            Vec3d at=start.lerp(face,in);
            return faced(at,GATE_PLUNGE+(GATE_DIVE-GATE_PLUNGE)*u,6*u,0,facing);
        }
        float s=t-SLAM,settle=Ease.smooth(s,.3f,.8f);
        Vec3d at=face.subtract(b.f.multiply(.03*Ease.smooth(s,0,.07f))).add(0,-.12*Ease.smooth(s,.05f,.4f),0);
        float swing=(float)(Math.exp(-s/.11)*Math.cos(11*s));
        float lean=GATE_HANG+(GATE_DIVE-GATE_HANG)*swing+1.5f*settle*(float)Math.sin(t*2.1);
        float roll=6*(float)Math.exp(-s/.25)+1.2f*settle*(float)Math.sin(t*1.7+.5);
        return faced(at,lean,roll,0,facing);
    }
    /** How far before the middle of a head its face is (blocks). */
    static final double FACE_FRONT=.25;
    /** A body leaning, rolled and spun so, facing {@code facing}, its face (at its eyes, before its head) at {@code face}. */
    static Body faced(Vec3d face,float lean,float roll,float spin,float facing){
        Body o=new Body(Vec3d.ZERO,lean,roll,spin,MIDDLE,1);
        return new Body(face.subtract(onBody(o,facing,0,EYES_UP,FACE_FRONT)),lean,roll,spin,MIDDLE,1);
    }
    /**
     * (2.217.0) Its user as its cutscene's camera draws them: their feet, the way they face (MC yaw), and their head turned
     * on from it (degrees: to the left less than 0) and tipped (down more than 0).
     */
    record Posed(Vec3d feet,float yaw,float headYaw,float headPitch){}
    /**
     * Its user drawn at {@code t} on its cutscene's camera (null: where they are): through the fence (⑤) in the cell behind
     * the stand at its right, turned to them, their head round to the lens; as the one struck is yanked into the fence (⑨)
     * there still, facing them; the two faces (⑩) close under their face, looking up at it.
     */
    static Posed posed(Beat b,float t){
        if(!b.scene||t>=b.over())return null;
        if(fenced(b,t)){Vec3d feet=floor(b,set(b,A_USER_ALONG,0,A_USER_ACROSS));return new Posed(feet,b.yaw+A_USER_TURN,A_USER_LOOK,A_USER_PITCH);}
        if(t<WIDE)return null;
        Vec3d feet=t<CLOSE?floor(b,set(b,G_USER_ALONG,0,G_USER_ACROSS)):floor(b,set(b,H_USER_ALONG,0,H_USER_ACROSS)).add(0,H_USER_UP,0),face=set(b,GATE_ALONG,GATE_UP,0);
        Vec3d to=face.subtract(feet.add(0,EYES_UP,0));
        return new Posed(feet,yawTo(feet,face),0,(float)MathHelper.clamp(-Math.toDegrees(Math.atan2(to.y,Math.hypot(to.x,to.z))),-45,30));
    }
    /** {@code at} on the ground its user stands on. */
    static Vec3d floor(Beat b,Vec3d at){return new Vec3d(at.x,b.from.y,at.z);}
    /** The way (MC yaw, degrees) from {@code a} to {@code b}, level. */
    static float yawTo(Vec3d a,Vec3d b){return (float)Math.toDegrees(Math.atan2(-(b.x-a.x),b.z-a.z));}
    /** Where its user's feet are drawn at {@code t} on its cutscene's camera, they really at {@code home}: in the cell (posed); where they are once it is over. */
    static Vec3d framedUser(Beat b,float t,Vec3d home){var p=posed(b,t);return p==null?home:p.feet();}
    /** (2.214.0) How far from where the game has its user this client's cutscene camera draws them this frame (posed; null: where they are). */
    static Vec3d staged(Entity e,float delta){
        var b=onCamera();if(b==null||!b.user.equals(e.getUuid()))return null;
        var p=posed(b,b.age(delta));if(p==null)return null;
        return p.feet().subtract(e.getLerpedPos(delta));
    }
    /** (2.214.0) Turns its user drawn in the cell on this client's cutscene camera the way it has them face; (2.215.0) their own way once it is over. */
    static void userTurn(Entity e,float delta,float bodyYaw,MatrixStack m){
        var b=onCamera();if(b==null||!b.user.equals(e.getUuid()))return;
        var p=posed(b,b.age(delta));if(p==null)return;
        float face=MathHelper.wrapDegrees(bodyYaw-p.yaw());
        if(face!=0)m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(face));
    }
    // ───────────────────────────── (2.213.0) ⑤′ the rush from right in front of their face ─────────────────────────────

    /**
     * (2.213.0, user requests: "불 이펙트는 넣지말고 저것도 크레이지 다이아몬드처럼 1인칭으로 때리게 만들자", "그대신 타격감
     * 더 좋게", "그 전부 1인칭으로 만들지말고 영상처럼 만들어", "너가 본대로 만드는데 너 저렇게 만들 수 있어? 타격감 좋게?
     * 구도도 좋게?") The rush's second shot, the clip's shot of their face: from right in front of it (its own side), their
     * face filling the frame, tipped (a dutch angle, the clip's), pressing in on it through the shot; its fists shot into it
     * out of every edge of the frame (StoneFlurry), each snapping their head and kicking the camera, a heavy one held a
     * moment (its hit-stop), flashing them white and lighting the backdrop behind them (StoneStage: the clip's red stripes).
     * The world is left out of it (a painted shot); the rest of the rush (⑤ before it, ⑥ after) is from outside as it was.
     */
    static final float POV_FROM=RUSH2,POV_TO=SIDE_FROM;
    /**
     * Its eye: how far in front of the middle of their face (blocks: its face is a quarter of a block out of it) at the
     * cut and at its end (pressing in), how far toward its user's right (their left: a little of the side of their face),
     * how high; its lens (degrees) and how much it closes in through the shot; its tilt (degrees: the frame tipped to the
     * left) and how much further it turns through the shot. (2.217.0, the user's notes on the clip's B: "카메라를 상대 얼굴 바로
     * 앞까지 붙여 줘. 머리 윗부분이나 턱이 프레임을 벗어나도 돼. 가슴과 배경 면적을 줄이고") Right in front of their face:
     * their head some four fifths of the frame's height at the cut, more than all of it by the end, the top of it out of
     * the frame and their jaw still in it (before, .95 to .8 and then .8 to .66: their head about three fifths of it, their
     * chest under it and the backdrop round it).
     */
    static final double POV_FAR=.74,POV_NEAR=.62,POV_SIDE=.13,POV_UP=.02;
    static final float POV_FOV=60,POV_CLOSE=4,POV_TILT=-9,POV_TURN=-2.5f;
    /** Whether its rush is seen from right in front of their face at {@code t} (its shot, while it runs). */
    static boolean pov(Beat b,float t){return inPov(b,t)&&t<b.over();}
    /** Whether {@code t} is in its shot. */
    static boolean inPov(Beat b,float t){return b.scene&&t>=POV_FROM&&t<POV_TO;}
    /** Whether this client's cutscene camera is on it this frame. */
    static boolean povOnCamera(Beat b,float delta){return b!=null&&onCamera()==b&&pov(b,b.age(delta));}
    /**
     * The shot: in front of the middle of their face as they are held there (not as each fist jolts them nor as they
     * sway: those are theirs, in the frame), a little to its user's right, level with it, pressing in on it through the
     * shot, the lens closing in a little.
     */
    static Shot povShot(Beat b,float t){
        float k=u(t,POV_FROM,POV_TO);
        Vec3d face=b.at(b.hold,.12*Ease.smooth(t,FISTS_FROM,DRAW),StoneFlurry.FACE,0);
        double far=POV_FAR+(POV_NEAR-POV_FAR)*k;
        Vec3d eye=face.subtract(b.f.multiply(far)).add(b.r.multiply(POV_SIDE)).add(0,POV_UP,0);
        // (2.217.0) at the front of their face (before, at the middle of their head: with the lens closer, their face off
        // to the left of the frame)
        return new Shot(eye,face.subtract(b.f.multiply(.25)).add(b.r.multiply(.02)).add(0,-.02,0),POV_FOV-POV_CLOSE*k);
    }
    /** (2.213.0) The tilt of its shot at {@code t} (degrees of roll; 0 in every other shot): (2.217.0) through the fence too, the bars' tops leaning to the left. */
    static float tilt(Beat b,float t){return inPov(b,t)?POV_TILT+POV_TURN*u(t,POV_FROM,POV_TO):fenced(b,t)?A_ROLL:0;}
    /** How hard each of its fists snaps their head in it (of the rush's own from outside; (2.216.0) a plain one harder, fewer of them: before .95), a heavy one's held through its hit-stop; ((2.218.0) harder: before, 1.35 and 2.3). */
    static final float POV_SNAP=1.7f,POV_HEAVY_SNAP=2.8f;
    /** How every fist of its flurry snaps them at {@code t}: pushed back and lifted (blocks), leaned back, spun and rolled (degrees). */
    record Snap(double fw,double up,float lean,float spin,float roll){}
    /**
     * Every fist of its flurry felt at {@code t} snapping them: a plain one jerks their head round away from the side it
     * comes from and a little back (StoneFlurry.snap: jerked about, not bent ever further one way); a heavy one throws it
     * back and away (hardest off one under the jaw), held through its hit-stop, and it comes back (a kick: never thrown
     * forward past where it was, into the lens), the last hardest.
     */
    static Snap povSnap(Beat b,float t){
        double fw=0,up=0;float lean=0,spin=0,roll=0;
        for(var w:StoneFlurry.felt(b,t)){
            boolean heavy=w.heavy();
            float j=heavy?POV_HEAVY_SNAP*kick(held(t,w.at(),StoneFlurry.hold(b,w.k())),w.at(),.045f)*(w.k()>=StoneFlurry.BUTTON?1.5f:1):POV_SNAP*StoneFlurry.snap(t,w.at(),.045f,0);
            if(j==0)continue;
            int s=b.seed+w.k()*7919,in=w.side();
            float x=(float)Ease.hash(s),h=w.high();
            fw+=(heavy?.03:.01)*j;up+=(heavy?.008:0)*j;
            lean+=(w.k()>=StoneFlurry.BUTTON?10+2*x:heavy?7-3*h+3*x:1.2f-.8f*h+.8f*x)*j;
            spin+=in*(heavy?4.5f+2*(float)Ease.hash(s+2):3.5f+1.5f*(float)Ease.hash(s+2))*j;
            roll-=in*(heavy?2.5f+2.5f*(float)Ease.hash(s+1):1.5f+1.5f*(float)Ease.hash(s+1))*j;
        }
        return new Snap(fw,up,lean,spin,roll);
    }
    /** The lens this client's camera has this frame (degrees up and down). */
    static double lens(Beat b,float delta){float at=Math.min(b.age(delta),b.over());return at(b,at).fov()-jolt(b,at).lens();}
    /**
     * Over its cutscene's screen (CinematicHud): in its face shot, lines rushing in from the screen's edges at them (white
     * and its pale sky blue), a new set every frame of the lines' own clock, a heavy fist's burst of them.
     */
    public static void overlay(net.minecraft.client.gui.DrawContext c,float delta){
        var b=onCamera();if(b==null)return;
        float t=b.age(delta);
        var mc=MinecraftClient.getInstance();int w=mc.getWindow().getScaledWidth(),h=mc.getWindow().getScaledHeight();
        if(BARE)return;
        // (2.218.0, the clip's A; the user: "타격감과 때리는 이펙트 러쉬를 더 격하고 극명하게") through the fence: lines of
        // impact flung out over it all from where its fists land
        if(!pov(b,t)&&fenced(b,t)){
            float in=Ease.smooth(t,FISTS_FROM-.02f,FISTS_FROM+.04f);if(in<=.003f)return;
            float hit=0;int n=fists(b,t);
            for(int k=Math.max(0,n-3);k<=Math.min(FISTS-1,n);k++){boolean hv=DiamondRushHits.heavy(k,b.seed);float at=fistAt(b,k);hit+=(hv?1:.5f)*kick(hv?held(t,at,HEAVY_HOLD):t,at,hv?.09f:.05f);}
            var window=mc.getWindow();double aspect=window.getFramebufferWidth()/(double)Math.max(1,window.getFramebufferHeight());
            float[] f=faceInFrame(b,t,aspect),u=inFrame(b,t,aspect,posed(b,t).feet().add(0,EYES_UP,0));
            fenceLines(c,w,h,t,in,Math.min(1.3f,hit),b.seed,f[0]*w,(1-f[1])*h,u[0]*w,(1-u[1])*h);
            return;
        }
        if(!pov(b,t))return;
        float in=Ease.smooth(t,POV_FROM,POV_FROM+.04f);if(in<=.003f)return;
        float heavy=0;
        for(var x:StoneFlurry.felt(b,t))if(x.heavy())heavy=Math.max(heavy,kick(held(t,x.at(),StoneFlurry.hold(b,x.k())),x.at(),.07f)*(x.k()>=StoneFlurry.BUTTON?1.4f:1));
        lines(c,w,h,t,in,Math.min(1.4f,heavy),b.seed);
    }
    /** How often the lines change (a second); how many (a heavy fist's this many more; (2.218.0) more: before, 34 and 30). */
    static final float LINES_RATE=24;static final int LINES=40,HEAVY_LINES=44;
    static void lines(net.minecraft.client.gui.DrawContext c,int w,int h,float t,float in,float heavy,int seed){
        int frame=(int)Math.floor(t*LINES_RATE),count=LINES+Math.round(HEAVY_LINES*Math.min(1,heavy));
        var m=c.getMatrices();float cx=w*.5f,cy=h*.5f,reach=(float)Math.hypot(cx,cy);
        for(int k=0;k<count;k++){
            int s=seed*17+frame*613+k*41;
            float ang=(float)(Ease.hash(s)*Math.PI*2),inner=reach*(float)(.5+.3*Ease.hash(s+1)-.14*heavy),thick=(float)(1+2.6*Ease.hash(s+2));
            boolean sky=Ease.hash(s+3)<.45;int rgb=sky?0xb4e6ff:0xffffff;float a=in*(.36f+.3f*(float)Ease.hash(s+4)+.25f*heavy);
            m.push();m.translate(cx,cy,0);m.multiply(RotationAxis.POSITIVE_Z.rotation(ang));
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
    /**
     * (2.218.0) ⑤'s lines of impact: how many always and how many more as a fist lands (a heavy one's all), how near where
     * its fists land they start (of the screen's height: none over their face), and how far round its user's face none
     * are drawn (of the screen's height: the notes' "본체 옆얼굴 … 눈이 흔들리지 않게").
     */
    static final int FENCE_LINES=14,FENCE_HIT_LINES=30;static final float FENCE_INNER=.09f,FENCE_CLEAR=.21f;
    /**
     * (2.218.0) ⑤'s lines of impact (the clip's A: gold, white, a few orange), out from {@code fx},{@code fy} (where its
     * fists land) past the screen's edges, thinner and fainter toward it, a new set every frame of the lines' own clock;
     * more of them, nearer it, thicker and brighter as a fist lands ({@code hit}); none round its user's face at
     * {@code ux},{@code uy}.
     */
    static void fenceLines(net.minecraft.client.gui.DrawContext c,int w,int h,float t,float in,float hit,int seed,float fx,float fy,float ux,float uy){
        float on=Math.min(1,hit);
        int frame=(int)Math.floor(t*LINES_RATE),count=FENCE_LINES+Math.round(FENCE_HIT_LINES*on);
        var m=c.getMatrices();
        float reach=(float)Math.hypot(Math.max(fx,w-fx),Math.max(fy,h-fy))*1.05f;
        for(int k=0;k<count;k++){
            int s=seed*31+frame*613+k*41;
            float ang=(float)(Ease.hash(s)*Math.PI*2),inner=h*(FENCE_INNER+(float)(.3*Ease.hash(s+1))*(1-.55f*on));
            float thick=(float)(1+2.8*Ease.hash(s+2))*(1+.7f*on);
            double tone=Ease.hash(s+3);int rgb=tone<.5?0xffdf8a:tone<.82?0xffffff:0xffb46a;
            float a=in*(.38f+.3f*(float)Ease.hash(s+4)+.3f*Math.min(1,hit));
            float len=reach-inner;if(len<=0)continue;
            float cs=(float)Math.cos(ang),sn=(float)Math.sin(ang);
            m.push();m.translate(fx,fy,0);m.multiply(RotationAxis.POSITIVE_Z.rotation(ang));
            for(int q=0;q<4;q++){
                float x0=inner+len*q/4f,x1=inner+len*(q+1)/4f,xm=(x0+x1)/2;
                float clear=((float)Math.hypot(fx+cs*xm-ux,fy+sn*xm-uy)/(h*FENCE_CLEAR)-1)/.5f;if(clear<=0)continue;
                float th=thick*(.4f+.25f*q);
                c.fill(Math.round(x0),-Math.max(1,Math.round(th*.5f)),Math.round(x1),Math.max(1,Math.round(th*.5f)),argb(rgb,a*(.35f+.22f*q)*Math.min(1,clear)));
            }
            m.pop();
        }
    }
    /** A blow's jolt on the camera: the eye shaken (blocks, to the right and up of the view), its roll (degrees) and the lens closing in (degrees). */
    record Jolt(double right,double up,float roll,double lens){static final Jolt NONE=new Jolt(0,0,0,0);}
    /**
     * The jolts at {@code t}: the opening blow, the boom as its user names it (2.213.0: the flame's was; harder, the camera
     * alone, at the user's word), the rush's fists (a heavy one more, held; (2.213.0) harder from outside, and from right in
     * front of their face each of its flurry's recoiling into the lens), the last blow (hardest, held), the yank and the slam.
     */
    static Jolt jolt(Beat b,float t){
        if(BARE)return Jolt.NONE;
        float open=kick(t,LANDS,.12f),boom=kick(t,FLARE,.22f),last=kick(held(t,FINAL,FINAL_STOP),FINAL,.24f),yank=kick(t,YANK+.04f,.12f),slam=kick(t,SLAM,SLAM_TAU);
        // (2.217.0, the user's notes: "A와 C에서는 본체의 눈을 기준으로 구도를 잡고, 주먹이 화면을 움직이게 해. B는 강한 타에만
        // 충격 방향으로 짧게 밀었다가 빠르게 감쇠시켜. G는 얼굴이 창살에 닿는 한 번만 강하게 떨려야 해. 화면 전체에 지속적인
        // 무작위 흔들림이나 줌을 걸면 옆얼굴과 타점이 사라져") None for the rush's fists through the fence (⑤) nor beside its
        // user (⑥): its fists move the frame; in its face shot (⑤′) a heavy one's alone, pushed the way it goes and gone at
        // once (before, every fist shook the camera about in every shot of the rush)
        // (2.218.0, the user: "타격감이 너무 적고", "얼굴 연타도 똑같이 타격감이 부족해", "타격감을 엄청 신경써서 살려줘")
        // every fist now, through the fence (⑤), beside its user (⑥) and in its face shot (⑤′): pushed for a moment the
        // way it goes (⑤ to the side of the arm that throws it, a little up; ⑥ across the frame to the left; ⑤′ away
        // from the side it came from), a heavy one's harder and held through its hit-stop, its lens closing in and the
        // frame rolled a little with it; each gone before the next lands (no shaking about: the notes' still hold)
        double pushR=0,pushU=0;float heavy=0,turn=0;
        if(pov(b,t))for(var x:StoneFlurry.felt(b,t)){
            float k=x.heavy()?(x.k()>=StoneFlurry.BUTTON?1.4f:1)*kick(held(t,x.at(),StoneFlurry.hold(b,x.k())),x.at(),POV_PUSH_TAU):POV_PLAIN*kick(t,x.at(),POV_PLAIN_TAU);
            if(k<=0)continue;
            pushR-=x.side()*POV_PUSH*k;pushU+=(x.high()-.5f)*POV_PUSH*.6*k;
            if(x.heavy()){heavy+=k;turn-=x.side()*POV_ROLL*k;}
        }
        else if(fenced(b,t)||sideShot(b,t)){
            // (the next fist's too: its kick starts a moment before it lands)
            boolean across=sideShot(b,t);int n=fists(b,t);
            for(int k=Math.max(0,n-3);k<=Math.min(FISTS-1,n);k++){
                float at=fistAt(b,k);boolean hv=DiamondRushHits.heavy(k,b.seed);
                float j=hv?kick(held(t,at,HEAVY_HOLD),at,RUSH_PUSH_HEAVY_TAU):kick(t,at,RUSH_PUSH_TAU);if(j<=0)continue;
                int s=side(k);double push=(hv?RUSH_HEAVY_PUSH:RUSH_PUSH)*j,x=Ease.hash(b.seed+k*7919)-.5;
                if(across){pushR-=push;pushU+=push*(.35*x-.15*s);}
                else{pushR+=push*(.6*s-.3);pushU+=push*(.25+.35*x);}
                if(hv){heavy+=j*RUSH_LENS;turn+=(across?-1:s)*RUSH_ROLL_KICK*j;}
            }
        }
        if(open+boom+last+yank+slam+heavy<.001f&&pushR==0&&pushU==0)return Jolt.NONE;
        double ph=t*71;
        double right=.06*open*Math.cos(ph)+.075*boom*Math.cos(ph*.8)+pushR+.16*last*Math.cos(ph*.9)+.05*yank*Math.cos(ph*1.2)+SLAM_SHAKE*slam*Math.cos(ph*.55);
        double up=.035*open*Math.sin(ph*1.2)+.055*boom*Math.sin(ph*.9)+pushU+.12*last*Math.sin(ph*1.15)+.04*yank*Math.sin(ph*1.4)-SLAM_SHAKE*1.2*slam*Math.cos(ph*.55);
        float roll=2.6f*last*(float)Math.sin(ph*.6)+2.4f*slam*(float)Math.cos(ph*.55)+turn;
        double lens=4*open+3.5*boom+1.6*Math.min(heavy,1.4f)+7*last+1.5*yank+4*slam;
        return new Jolt(right,up,roll,lens);
    }
    /**
     * (2.217.0) A heavy fist's push of the camera in its face shot (blocks: the way the fist goes, a little up or down with
     * it) and how quickly it is gone (seconds); the slam's one shake (blocks) and how quickly it is gone.
     */
    static final double POV_PUSH=.045,SLAM_SHAKE=.11;static final float POV_PUSH_TAU=.05f,SLAM_TAU=.1f;
    /**
     * (2.218.0) Every other fist's push of the camera in its face shot (of a heavy one's) and how quickly it is gone; how far
     * a heavy one there rolls the frame (degrees). Through the fence (⑤) and beside its user (⑥): how far a fist pushes the
     * camera (blocks; a heavy one's), how quickly each is gone (seconds), how far a heavy one closes the lens in (degrees,
     * of the face shot's) and rolls the frame (degrees).
     */
    static final float POV_PLAIN=.35f,POV_PLAIN_TAU=.035f,POV_ROLL=1.6f;
    static final double RUSH_PUSH=.02,RUSH_HEAVY_PUSH=.055;static final float RUSH_PUSH_TAU=.04f,RUSH_PUSH_HEAVY_TAU=.07f,RUSH_LENS=1.1f,RUSH_ROLL_KICK=1.3f;
    /** The time {@code t} as a kick landing at {@code at} sees it, held {@code hold} at its height (just after it lands). */
    static float held(float t,float at,float hold){
        float peak=at+.015f;
        if(t<peak)return t;
        return t<peak+hold?peak:t-hold;
    }
    /** The camera of its user and of the one struck this frame (its shots, every big blow jolting it; (2.215.0) cut straight back to the gameplay camera as it is over). Kept out of the walls. */
    public static CinematicDirector.Pose camera(Vec3d vanilla,float yaw,float pitch,float delta){
        var b=cinematic();if(b==null)return null;
        float t=b.age(delta),at=Math.min(t,b.over());
        var shot=at(b,at);var jolt=jolt(b,at);
        var mc=MinecraftClient.getInstance();
        // (the painted shots have no world to keep out of)
        Vec3d eye=painted(b,at)?shot.eye():StandBeatdown.clear(mc,shot.look(),shot.eye());
        Vec3d d=shot.look().subtract(eye);if(d.lengthSquared()<1e-6)d=b.f;d=d.normalize();
        float sy=(float)Math.toDegrees(Math.atan2(-d.x,d.z)),sp=(float)-Math.toDegrees(Math.asin(MathHelper.clamp(d.y,-1,1)));
        if(jolt!=Jolt.NONE){
            Vec3d right=d.crossProduct(new Vec3d(0,1,0));right=right.lengthSquared()<1e-6?b.r:right.normalize();
            Vec3d up=right.crossProduct(d);
            eye=eye.add(right.multiply(jolt.right())).add(up.multiply(jolt.up()));
        }
        // (2.213.0) its face shot tipped (a dutch angle)
        shotEye=eye;
        return new CinematicDirector.Pose(eye,sy,sp,jolt.roll()+tilt(b,at));
    }
    /**
     * (2.217.0) Where the one struck's face is in ⑤'s frame (0 to 1 of the screen, from its bottom left; {@code aspect}
     * its width over its height), the frame turned as its camera turns it: its backdrop's lines are drawn in on it
     * (StoneStage).
     */
    static float[] faceInFrame(Beat b,float t,double aspect){return inFrame(b,t,aspect,head(b,victim(b,t,true),t).subtract(b.f.multiply(.25)));}
    /** (2.218.0) Where {@code at} is in this frame (0 to 1 of the screen, from its bottom left; faceInFrame's). */
    static float[] inFrame(Beat b,float t,double aspect,Vec3d at){
        var s=at(b,t);
        Vec3d d=s.look().subtract(s.eye());if(d.lengthSquared()<1e-6)return new float[]{.5f,.5f};d=d.normalize();
        Vec3d right=d.crossProduct(new Vec3d(0,1,0)).normalize(),up=right.crossProduct(d);
        Vec3d p=at.subtract(s.eye());
        double z=p.dotProduct(d);if(z<.05)return new float[]{.5f,.5f};
        double th=Math.tan(Math.toRadians(s.fov())/2),x=p.dotProduct(right)/z/(th*aspect),y=p.dotProduct(up)/z/th;
        double a=Math.toRadians(tilt(b,t)),xr=x*Math.cos(a)-y*Math.sin(a)/aspect,yr=x*Math.sin(a)*aspect+y*Math.cos(a);
        return new float[]{(float)(.5+.5*xr),(float)(.5+.5*yr)};
    }
    /** Where this client's cutscene camera was put last (to tell that the camera really is there). */
    private static Vec3d shotEye;
    /** The cutscene this client's camera really shows now (its shot's eye where the camera is), or null. */
    static Beat onCamera(){
        var b=cinematic();if(b==null||shotEye==null)return null;
        var mc=MinecraftClient.getInstance();
        if(mc.gameRenderer.getCamera().getPos().squaredDistanceTo(shotEye)>.05*.05)return null;
        return b;
    }
    /**
     * Whether {@code e} is not drawn this frame, its cutscene on this client's camera: one the eye is within, and everyone
     * but its two (and its stand) through its painted shots.
     */
    public static boolean hidden(Entity e){
        var b=onCamera();if(b==null)return false;
        var mc=MinecraftClient.getInstance();float delta=mc.getTickDelta();
        var off=offset(e,delta);var box=e.getBoundingBox();if(off!=null)box=box.offset(off);
        if(box.expand(.1).contains(mc.gameRenderer.getCamera().getPos()))return true;
        float t=b.age(delta);
        // (2.214.0) nor the one struck in ⑥ ((2.216.0) from beside its user, they are behind the lens)
        if(b.victim==e.getId()&&b.victimId!=null&&b.victimId.equals(e.getUuid()))return sideShot(b,Math.min(t,b.over()));
        if(b.user.equals(e.getUuid()))return false;
        return painted(b,t);
    }
    /** (2.216.0) Whether the stand of {@code user} and they are drawn without their aura now: its beatdown's shots on this client's cutscene camera. */
    static boolean unlit(java.util.UUID user,float delta){
        var b=onCamera();if(b==null||!b.scene||!b.user.equals(user))return false;
        float t=b.age(delta);return t>=LANDS&&t<b.over();
    }
    /**
     * Whether the shot at {@code t} paints its own background (the world not drawn: StoneStage): (2.216.0, the clip's)
     * its user named with the stand leaning in (③), the rush from beside them (⑤), (2.213.0) their face beaten (⑤′), its
     * user and its stand from beside them (⑥), them thrown up and (2.214.0) wound round and yanked down (⑦ ⑧); (2.217.0,
     * the user's notes: "컷 사이에 하늘이나 테스트 바닥이 한 프레임도 보이지 않게") every shot from the first blow on (②
     * too: the yard beyond the fence, as the cell's bars are seen beside their face), its user's eyes (④) and the cell's
     * (⑤ ⑨ ⑩: StoneCage) too.
     */
    static boolean painted(Beat b,float t){
        if(!b.scene||t>=b.over())return false;
        return t>=LANDS;
    }
    /**
     * The painted background at {@code t}: (2.216.0) 5 the clip's red room behind its user (③, (2.217.0) ④, and behind the
     * cell ⑨ ⑩), 4 behind the rush through the fence (⑤; (2.217.0) and the first blow, ②), 3 the red stripes behind their face (⑤′), 1 the speed lines across
     * (⑥), 2 the lines down (⑦ ⑧), 0 none; (2.217.0) bare (BARE), the red room plain.
     */
    static int painting(Beat b,float t){return !painted(b,t)?0:BARE?5:t<NAME?4:t<RUSH?5:t<POV_FROM?4:t<POV_TO?3:t<FLY?1:t<WIDE?2:5;}
    public static double fov(double vanilla,float delta){
        var b=cinematic();if(b==null)return vanilla;
        float at=Math.min(b.age(delta),b.over());
        return at(b,at).fov()-jolt(b,at).lens();
    }
    public static float roll(float delta){
        var b=cinematic();if(b==null)return 0;
        float at=Math.min(b.age(delta),b.over());
        return jolt(b,at).roll()+tilt(b,at);
    }
    /** For the capture tools: this player's beatdown ("age,scene,ended,cut,landed,met,broke,stopped,killed,wall"), or null. */
    public static String describe(PlayerEntity p,float delta){
        var b=BEATS.get(p.getUuid());if(b==null)return null;
        float t=b.age(delta);
        return String.format(java.util.Locale.ROOT,"%.3f,%d,%d,%d,%d,%d,%d,%d,%d,%d",t,b.scene?1:0,Float.isNaN(b.ended)?0:1,b.cut?1:0,b.landed()?1:0,b.met,b.broke?1:0,Float.isNaN(b.stopped)?0:1,b.killed?1:0,b.wall()?1:0);
    }

    // ───────────────────────────── the key ─────────────────────────────

    /** Whether the server takes this G (StoneFreeBeatdown.ENGINE says so) through the engine's input. */
    static boolean engine(){
        return dev.sangwoo.celestialfall.client.engine.EngineClient.canEngine()&&ClientPlayNetworking.canSend(StoneFreeBeatdown.ENGINE);
    }
    /** G for Stone Free's user on the map: the beatdown, if the stand is out. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=GLFW.GLFW_KEY_G||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldG)return false;heldG=false;return true;}
        if(heldG)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.stoneFree(mc.player))return false;
        heldG=true;
        if(StonePresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            BotandCamera.prepareInteraction();
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            dev.sangwoo.celestialfall.client.engine.EngineClient.skill(PREDICTION,dev.sangwoo.celestialfall.engine.SkillKeys.G,0,null,predict(mc));
        }
        return true;
    }
    /** G pressed here: the local player's glow begins at once if the beatdown may be begun as far as this client knows. What it did. */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();var old=BEATS.get(pl.getUuid());
        boolean free=StandManager.stoneFree(pl)&&StonePresence.out(pl)&&dev.sangwoo.celestialfall.client.engine.EngineClient.free()
            &&!dev.sangwoo.celestialfall.client.engine.EngineClient.attacking()&&!StandRush.localRushing()&&!StonePunch.localPunching()
            &&!StoneSever.localSevering()&&!StoneLasso.localLassoing()&&!StoneBody.localSewing()&&glowAt==Long.MIN_VALUE&&(old==null||!old.scene||old.ended())&&!localOpening();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            dev.sangwoo.celestialfall.client.CutsceneFlash.predict(pl.getUuid());
            glowAt=now;glowPrior=old==null?0:old.ready;
        }
        return did;
    }
    /** The local player's glow predicted here is over (begun at {@code at}): the opening punch is thrown now, the way they face. */
    private static void throwHere(MinecraftClient mc,long at,long now){
        var pl=mc.player;if(pl==null||!pl.isAlive()||!StonePresence.out(pl))return;
        float yaw=MathHelper.wrapDegrees(pl.getYaw());UUID id=pl.getUuid();
        var old=BEATS.get(id);if(old!=null){old.opener.cut();if(old.blow!=null)old.blow.fade();}
        var first=first(mc,pl,yaw);
        var beat=new Beat(id,now,0,yaw,aim(pl,yaw,first));
        beat.here=true;beat.pressedAt=at;beat.prior=glowPrior;beat.ready=glowPrior;beat.target=first==null?-1:first.getId();
        BEATS.put(id,beat);
    }
    /** The first one in the opening punch's way as this client sees them (the server's StoneFreeBeatdown.first, as they stand here now), or null. */
    static LivingEntity first(MinecraftClient mc,PlayerEntity user,float yaw){
        if(user==null||mc.world==null)return null;
        var at=user.getPos();var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StarPlatinumRules.REACH_BIG+2),e->
            e!=user&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            var d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!StoneFreeRules.beatLane(ahead,d.dotProduct(right),d.y,half)||!user.canSee(e))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    static float aim(PlayerEntity user,float yaw,LivingEntity first){
        if(first==null||user==null)return Float.NaN;
        return (float)(first.getPos().subtract(user.getPos()).dotProduct(Vec3d.fromPolar(0,yaw))-first.getWidth()*.5);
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
    /** Whether the local player's G holds them now as far as this client knows (the server's StoneFreeBeatdown.opening, and its glow). */
    public static boolean localOpening(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        if(glowAt!=Long.MIN_VALUE)return true;
        var b=BEATS.get(mc.player.getUuid());
        return b!=null&&!b.scene&&Float.isNaN(b.stopped)&&b.age(0)<GUARDED;
    }
    /** For the checks: this player's beatdown as drawn here or not and its prediction's counters. */
    public static String predictedDescribe(UUID id){
        var mc=MinecraftClient.getInstance();var b=BEATS.get(id);
        String what=mc.player!=null&&mc.player.getUuid().equals(id)&&glowAt!=Long.MIN_VALUE?"glow@"+glowAt
            :b==null?"none":String.format(java.util.Locale.ROOT,(b.here?(b.serverStart!=Long.MIN_VALUE?"bound":"here"):"word")+(b.scene?"-scene":"")+"@%.2f",b.age(0));
        return what+"["+GoldCasts.counters(PREDICTION)+"]";
    }
    /** Once a frame (StonePresence.render): the frame's count, for what was set this frame. */
    static void frame(){frames++;}
}
