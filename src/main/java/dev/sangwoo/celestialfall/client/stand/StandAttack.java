package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.StarPlatinumAttack;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Star Platinum's punches as this client sees them (2.54.0). The attack key of a user whose stand is out asks the server
 * for a punch (held, it keeps asking); the server says when each punch of every user nearby starts, whom it struck and
 * when the attack rests or stops (StarPlatinumAttack). Each punch runs on its own clock from when the client heard of
 * it, the way Kageno's casts do (KagenoCastClock): the server's age when it was sent, plus this client's ticks since,
 * plus the frame's part of a tick. Its shout from the user's recording starts LEAD ticks into it, so that its "RA"
 * lands on the punch's contact (tools/stand/cut_ora.py). StandPresence draws the stand through the punches
 * (StandPunch) and StandPunchFx the light of them.
 * <p>
 * R is the heavy punch (2.59.0, user request: "이번에는 R 강펀치 맞으면 날아가고 가드 브레이커야"), a fifth punch: R
 * asks the server for it (stand_heavy_v1) and it comes back as a punch like the others. Its sound is the user's two
 * recordings (tools/stand/cut_heavy.py), started HEAVY_LEAD ticks into it so the blow's crack comes as the fist lands:
 * the voice, and the blow on it, in at once as the fist lands if it strikes someone (this client's own judgement a
 * tick before, the server's word after) and faded out if it struck no one, so that striking someone it is the
 * recording with the blow and striking no one the voice alone.
 * <p>
 * T is the Star Finger (2.60.0, user request: "이번에는 스타 핑거 손가락 2개를 엄청 늘려서 5블록까지 적을 찌를 수
 * 있음"), a sixth punch: T asks the server for it (stand_finger_v1) and it comes back as a punch like the others. Its
 * sound is the user's recording (tools/stand/cut_finger.py), started FINGER_LEAD ticks into it so the crack in it comes
 * as the fingers strike. Whoever its fingers go to is the server's word once it lands, and until then whoever this
 * client sees first in its way ({@link #fingerTip}).
 * <p>
 * G is the beatdown (2.64.0, user request: "이제 G 비트다운을 만들어야해 이건 컷씬이 나와야하고"), its blow a seventh
 * punch: G asks the server for it (stand_beatdown_v1) and it comes back as a punch like the others, its "ORA!" from the
 * user's recording (tools/stand/cut_beatdown.py) StarPlatinumRules.BEAT_OPENER_SOUND ticks in (2.65.0: its big wind-up
 * goes before), as a shout, so that its "RA" comes as the fist lands. If it strikes someone with no guard up, its
 * cutscene follows (StandBeatdown).
 */
public final class StandAttack {
    /** Ticks into a punch its shout starts: a sound held back a tick starts on a client tick, the grid this clock counts on. */
    public static final int LEAD=1;
    /** The shouts are a little louder than the game's other attack sounds (about -9 LUFS against -11 to -15). */
    static final float VOICE=.8f;
    /** Ticks a shout takes to fade out when the next one comes, or when its punch stops before it lands. */
    static final int FADE=3;
    /** Ticks into the heavy punch its two sounds start: the blow's crack is two ticks into them (tools/stand/cut_heavy.py), on its contact. */
    public static final int HEAVY_LEAD=StarPlatinumRules.CONTACT[StarPlatinumRules.HEAVY]-2;
    /** The heavy punch's recordings are at their own level (the one with the blow peaks 1 dB under full scale), as the rush's. */
    static final float HEAVY_VOLUME=1f;
    /**
     * Ticks into the Star Finger its sound starts (2.60.0): the crack in the user's recording is eight ticks into the
     * file (tools/stand/cut_finger.py), on its contact.
     */
    public static final int FINGER_LEAD=StarPlatinumRules.CONTACT[StarPlatinumRules.FINGER]-8;
    /** The Star Finger's recording is at its own level too (it peaks 1 dB under full scale). */
    static final float FINGER_VOLUME=1f;
    /**
     * The heavy punch's sound (2.59.0): its voice, or the blow on it, as loud as the punch strikes someone (in at once,
     * as the crack comes where the fist lands; out over FADE ticks once it is known to have struck no one). Told to fade
     * before it began (the punch stopped short before its sound), it never plays.
     */
    public static final class Heavy extends net.minecraft.client.sound.AbstractSoundInstance implements net.minecraft.client.sound.TickableSoundInstance {
        private final boolean blow;private final float full;float level,target;private int fading=-1;private boolean done,begun;
        Heavy(Identifier id,boolean blow,float volume){
            super(id,SoundCategory.PLAYERS,net.minecraft.util.math.random.Random.create());
            this.blow=blow;full=volume;level=target=blow?0:1;this.volume=full*level;pitch=1;attenuationType=SoundInstance.AttenuationType.NONE;relative=true;x=y=z=0;
        }
        /** (2.241.0) The same pitched: played {@code pitch} times as fast (its crack that much sooner after it begins). */
        Heavy(Identifier id,boolean blow,float volume,float pitch){this(id,blow,volume);this.pitch=pitch;}
        /** The blow sounds (it struck someone) or not. */
        void strike(boolean on){target=on?1:0;}
        void fade(){if(fading<0)fading=0;}
        /** How loud it is now (before the game's own volume settings). */
        public float loudness(){return volume;}
        /** Told to fade before it began, it never plays; playing, it fades out (the game stops a playing sound at once on a tick it cannot play). */
        @Override public boolean canPlay(){return !done&&(fading<0||begun);}
        /** The blow starts silent (not known yet whether it strikes): the game skips a sound that starts at no loudness unless it must play. */
        @Override public boolean shouldAlwaysPlay(){return blow;}
        @Override public boolean isDone(){return done;}
        @Override public void tick(){
            begun=true;
            level=target>level?target:Math.max(target,level-1f/FADE);
            float v=full*level;
            if(fading>=0){fading++;v*=Math.max(0,1-fading/(float)FADE);if(fading>=FADE)done=true;}
            volume=v;
        }
    }
    /**
     * A shout: played like any other sound until it is told to fade, then quieter tick by tick to nothing (the game
     * sets a playing sound's loudness once a tick, so a fade has no click where a stop would).
     */
    public static final class Shout extends net.minecraft.client.sound.AbstractSoundInstance implements net.minecraft.client.sound.TickableSoundInstance {
        private final float full;private int fading=-1;private boolean done;
        Shout(Identifier id,float volume){
            super(id,SoundCategory.PLAYERS,net.minecraft.util.math.random.Random.create());
            this.volume=full=volume;pitch=1;attenuationType=SoundInstance.AttenuationType.NONE;relative=true;x=y=z=0;
        }
        /** Fades it out over FADE ticks (if it is not already fading). */
        void fade(){if(fading<0)fading=0;}
        /** How loud it is now (before the game's own volume settings). */
        float loudness(){return volume;}
        public boolean fading(){return fading>=0;}
        @Override public boolean isDone(){return done;}
        @Override public void tick(){
            if(fading<0)return;
            fading++;volume=full*Math.max(0,1-fading/(float)FADE);
            if(fading>=FADE)done=true;
        }
    }
    /**
     * A punch as heard: the server's age of it when it was sent and this client's tick then, whom it struck (entity ids
     * and where they stood) once it landed. (2.158.0) One of the local player's own that this client predicted (began
     * here the frame its key went down, SwingClient) has the server's start once the server's news of it comes
     * ({@link #start}: unknown till then, {@link #UNKNOWN}), and its start on this client's clock ({@link #here}).
     */
    public static final class Seen {
        /** The server's start of it ({@link #UNKNOWN}: a punch predicted here the server has not told of yet), and what it is known by, as it was first (the effects' seeds). */
        public long start;public final long id;
        /** (2.158.0) Its start on this client's world clock if it was predicted here ({@link #UNKNOWN} if heard from the server). */
        long here=UNKNOWN;
        public final StandPunch.Punch punch;final long serverAge;long received;
        public int[] struck=new int[0];public Vec3d[] struckAt=new Vec3d[0];public boolean landed;
        /** Whose guard it broke (2.59.0: the heavy punch's, from the server's word as it lands). */
        public int[] broke=new int[0];
        Shout voice;
        /** The heavy punch's two sounds (2.59.0), and whether this client has judged yet whether it strikes. */
        Heavy heavyVoice,heavyBlow;boolean judged;
        Seen(long start,StandPunch.Punch punch,long serverAge,long received){this(start,start,punch,serverAge,received);}
        Seen(long start,long id,StandPunch.Punch punch,long serverAge,long received){this.start=start;this.id=id;this.punch=punch;this.serverAge=serverAge;this.received=received;}
        /** Whether this client predicted it (its own player's, begun here as the key went down). */
        public boolean predicted(){return here!=UNKNOWN;}
        /** Seconds on the punch's clock this frame (less than nought for a heavy punch whose start is a few ticks on, 2.59.0). */
        public float age(float delta){return (serverAge+ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        /** Whole ticks on the punch's clock since it started (the frames after this tick show this much and the frame's part of a tick). */
        public long ticksIn(){return Math.max(0,serverAge+ticks-received);}
        /** Its shout, once asked for (null if it has none: the jab's and the cross's, or too far, or heard too late). */
        public SoundInstance voice(){return voice;}
        /** The heavy punch's voice and its blow (2.59.0), once asked for (null for the other punches, or too far, or heard too late). */
        public Heavy heavyVoice(){return heavyVoice;}
        public Heavy heavyBlow(){return heavyBlow;}
    }
    static final class User {final ArrayDeque<Seen> punches=new ArrayDeque<>();long ready,heavyReady,fingerReady,beatdownReady;Seen stopped;}
    /** A start not known (2.158.0: a predicted punch's server start before the server tells of it). */
    static final long UNKNOWN=Long.MIN_VALUE;
    /**
     * (2.158.0) The local player's punches as this client predicts them (engine.SwingPrediction, the server's very
     * machine, StandSwings.STAR): a press begins one here the frame the key goes down, and a press kept begins its punch
     * on this client's tick; each is drawn as it begins ({@link #predicted}) and bound to the server's as its news comes
     * ({@link #event}). Its heavy punch, Star Finger and beatdown are the server's to begin: drawn from its word, as before.
     */
    static final dev.sangwoo.celestialfall.client.engine.SwingClient.Kind PREDICTED=dev.sangwoo.celestialfall.client.engine.SwingClient.register(new dev.sangwoo.celestialfall.client.engine.SwingClient.Kind(
        "star_platinum",new dev.sangwoo.celestialfall.stand.StandSwings(dev.sangwoo.celestialfall.stand.StandSwings.STAR),new dev.sangwoo.celestialfall.client.engine.SwingClient.Hooks(){
            @Override public boolean mine(){return StandAttack.mine(MinecraftClient.getInstance());}
            @Override public boolean able(){return CombatClient.combatInput()&&dev.sangwoo.celestialfall.client.engine.EngineClient.free()&&!StandInhale.localInhaling();}
            @Override public void prepare(dev.sangwoo.celestialfall.engine.Swings.Machine m){
                var s=(dev.sangwoo.celestialfall.stand.StandSwings)m;s.free=StandRush.localFreeAt();s.able=able();
                // (2.159.0) the beatdown's punch as its glow ends: its user free of all but the glow itself
                var mc=MinecraftClient.getInstance();s.glowAble=StandAttack.mine(mc)&&dev.sangwoo.celestialfall.client.engine.EngineClient.free()&&!StandInhale.localInhaling()&&!StandRush.localRushing();
            }
            @Override public void draw(int swing,long start){predicted(swing,start);}
            @Override public void stop(int swing,long start){undo(swing,start);}
            @Override public void skill(int code,int did,long now){skillHere(code,did,now);}
            @Override public void refused(int code,int did,long at){skillRefused(code,did,at);}
            @Override public void adopt(int swing,long start,long startHere){fromWord(swing,start,startHere);}
        }));
    private static dev.sangwoo.celestialfall.stand.StandSwings machine(){return (dev.sangwoo.celestialfall.stand.StandSwings)PREDICTED.machine;}
    private static final Map<UUID,User> USERS=new HashMap<>();
    /** This client's ticks while the game runs (counted as each tick begins). */
    static long ticks;
    private static Object world;
    private static long lastAsk=-100;
    private StandAttack(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StarPlatinumAttack.EVENT,(mc,handler,b,response)->{
            UUID user=b.readUuid();Identifier dimension=b.readIdentifier();int type=b.readUnsignedByte(),combo=b.readUnsignedByte();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat(),aim=b.readFloat();long ready=b.readLong();
            int n=b.readVarInt();if(n<0||n>256)return;
            int[] ids=new int[n];Vec3d[] at=new Vec3d[n];
            for(int i=0;i<n;i++){ids[i]=b.readInt();at[i]=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());}
            // 2.59.0: when the heavy punch is ready again, and whose guard it broke as it landed
            long heavyReady=b.readLong();int m=b.readVarInt();if(m<0||m>256)return;
            int[] broke=new int[m];for(int i=0;i<m;i++)broke[i]=b.readInt();
            // 2.60.0: when the Star Finger is ready again; 2.64.0: when the beatdown is
            long fingerReady=b.readableBytes()>=8?b.readLong():0,beatdownReady=b.readableBytes()>=8?b.readLong():0;
            // 2.159.0: why a punch stopped (StarPlatinumAttack.STRUCK, GAVE_WAY)
            int cause=b.readableBytes()>=1?b.readUnsignedByte():StarPlatinumAttack.STRUCK;
            if(!Float.isFinite(yaw)||combo>StarPlatinumRules.BEATDOWN)return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                if(world!=mc.world){USERS.clear();world=mc.world;}
                var u=USERS.computeIfAbsent(user,k->new User());u.fingerReady=fingerReady;u.beatdownReady=beatdownReady;
                event(mc,user,type,combo,start,serverNow,yaw,aim,ready,ids,at,heavyReady,broke,cause);
            });
        });
        ClientTickEvents.START_CLIENT_TICK.register(StandAttack::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(StandAttack::clear));
    }
    static void clear(){
        var mc=MinecraftClient.getInstance();FADING.clear();
        for(var u:USERS.values())for(var s:u.punches){
            if(s.voice!=null&&!s.voice.isDone())mc.getSoundManager().stop(s.voice);
            if(s.heavyVoice!=null&&!s.heavyVoice.isDone())mc.getSoundManager().stop(s.heavyVoice);
            if(s.heavyBlow!=null&&!s.heavyBlow.isDone())mc.getSoundManager().stop(s.heavyBlow);
        }
        USERS.clear();world=null;
    }
    private static void event(MinecraftClient mc,UUID id,int type,int combo,long start,long serverNow,float yaw,float aim,long ready,int[] ids,Vec3d[] at,long heavyReady,int[] broke,int cause){
        var user=USERS.computeIfAbsent(id,k->new User());user.ready=ready;user.heavyReady=heavyReady;
        // (2.159.0) the skills' cooldowns as the server has them, for the local player's prediction once none of its presses
        // is on its way (not for one kept here, to begin here by itself: StandSwings.heard)
        if(own(mc,id)&&PREDICTED.prediction.settled()){
            var pr=PREDICTED.prediction;
            machine().heard(pr.here(heavyReady),pr.here(user.fingerReady),pr.here(user.beatdownReady));
        }
        switch(type){
            case StarPlatinumAttack.PUNCH->{
                if(combo<1)return;
                // (2.158.0) the local player's own, predicted here: the punch drawn here that it is now knows the server's
                // start; one soon to begin here on this client's tick is bound as it does; one this client never drew is
                // drawn from the server's word, as before, and the prediction takes it up
                boolean own=own(mc,id);
                if(own){
                    long now=mc.world.getTime();long here=PREDICTED.began(combo,start,ready,now);
                    // (2.159.0) one left (a skill drawn here takes over from it there at once): not drawn
                    if(here==dev.sangwoo.celestialfall.engine.SwingPrediction.UPCOMING||here==dev.sangwoo.celestialfall.engine.SwingPrediction.LEFT)return;
                    if(here!=dev.sangwoo.celestialfall.engine.SwingPrediction.NONE){var drawn=findHere(user,here,combo);if(drawn!=null)drawn.start=start;return;}
                }
                // (the heavy punch's start may be a few ticks on: a punch it stopped short turns back to the guard first)
                var seen=new Seen(start,new StandPunch.Punch(combo,yaw,Float.isFinite(aim)?aim:Float.NaN,Float.NaN),serverNow-start,ticks);
                if(own)PREDICTED.prediction.adopted(combo,PREDICTED.prediction.here(start),false,mc.world.getTime());
                var before=user.punches.peekLast();
                add(id,user,seen);
                if(combo==StarPlatinumRules.HEAVY)heavySound(mc,id,seen,before);
                else if(combo==StarPlatinumRules.FINGER)fingerSound(mc,id,seen,before);
                // (the beatdown glows before its blow since 2.109.0: the glow is the server's news, CutsceneGlow)
                else if(combo==StarPlatinumRules.BEATDOWN)beatdownSound(mc,id,seen,before);
                else shout(mc,id,seen,before);
            }
            case StarPlatinumAttack.LANDED->{
                var seen=find(user,start);if(seen==null)return;
                seen.landed=true;seen.struck=ids;seen.struckAt=at;seen.broke=broke;
                // the server's word on the heavy punch's blow: it struck someone or no one
                if(seen.heavyBlow!=null){seen.heavyBlow.strike(ids.length>0);seen.judged=true;}
            }
            case StarPlatinumAttack.STOPPED->{
                // (2.159.0) one that gave way to a skill or the rush: the local player's client began those itself, its
                // punch stopped short there already
                if(cause==StarPlatinumAttack.GAVE_WAY&&own(mc,id)){PREDICTED.prediction.gaveWay(start);var seen=find(user,start);if(seen!=null)stop(user,seen);return;}
                // (2.158.0) the local player's: the prediction rests from now as the server does, and every punch it drew
                // past the one stopped stops too (the server comes to none of them)
                if(own(mc,id)){
                    PREDICTED.prediction.stopped(ready,mc.world.getTime());
                    // (2.159.0) a skill kept goes with it, as there (StandSwings.stopAll)
                    var m=machine();m.heavyKept=m.fingerKept=m.beatdownKept=false;
                    for(var s:new ArrayList<>(user.punches))if(s.predicted()&&(s.start==UNKNOWN||s.start>start))stop(user,s);
                }
                var seen=find(user,start);if(seen==null)return;
                stop(user,seen);
            }
            case StarPlatinumAttack.RESTS->{if(own(mc,id))PREDICTED.prediction.rests(ready,mc.world.getTime());}
            default->{}
        }
    }
    /** A punch begins to be drawn; (2.238.0) time can be erased out of it (King Crimson's clone struck: TimeSkips), once the server tells of it and until it is stopped short. */
    private static void add(UUID id,User user,Seen seen){
        user.punches.addLast(seen);while(user.punches.size()>3)user.punches.removeFirst();
        dev.sangwoo.celestialfall.client.engine.TimeSkips.motion(id,StarPlatinumRules.LENGTH[seen.punch.combo()],()->seen.start==UNKNOWN||!user.punches.contains(seen)?-1:seen.ticksIn(),n->seen.received-=n);
    }
    /** Whether {@code id} is the local player's, its punches predicted here (2.158.0: the server takes the engine's input). */
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&dev.sangwoo.celestialfall.client.engine.EngineClient.swinging()==PREDICTED;}
    /** A punch stops short now (the server's word, or a predicted one the server never came to): from where it is back to the guard, its shout with it if it had not landed. */
    private static void stop(User user,Seen seen){
        if(!Float.isNaN(seen.punch.stopped()))return;
        float age=Math.max(0,seen.age(0));
        var stopped=new Seen(seen.start,seen.id,seen.punch.stop(age),seen.serverAge,seen.received);stopped.here=seen.here;
        stopped.struck=seen.struck;stopped.struckAt=seen.struckAt;stopped.landed=seen.landed;stopped.voice=seen.voice;
        stopped.broke=seen.broke;stopped.heavyVoice=seen.heavyVoice;stopped.heavyBlow=seen.heavyBlow;stopped.judged=seen.judged;
        replace(user,seen,stopped);
        // a punch stopped before it landed takes its shout with it (the heavy punch its voice and its blow)
        if(!seen.landed&&seen.voice!=null)seen.voice.fade();
        if(!seen.landed&&seen.heavyVoice!=null){seen.heavyVoice.fade();seen.heavyBlow.fade();}
    }
    /** (2.158.0) The local player's predicted punch {@code combo} begun at {@code here} on this client's clock (null if it no longer shows). */
    private static Seen findHere(User u,long here,int combo){for(var s:u.punches)if(s.here==here&&s.punch.combo()==combo)return s;return null;}
    /**
     * (2.158.0) A punch the prediction began here now (the key went down, or a press kept came due on this client's
     * tick), at {@code start} on this client's world clock: drawn at once, the way its user faces, as far out as
     * whoever stands in its way (what the server will say as it begins it), its shout as for any punch. Its server
     * start is the prediction's if the server began it already ({@link dev.sangwoo.celestialfall.engine.SwingPrediction#boundFor}).
     */
    static void predicted(int combo,long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null||combo<1||combo>StarPlatinumRules.BEATDOWN)return;
        if(world!=mc.world){USERS.clear();world=mc.world;}
        UUID id=mc.player.getUuid();var user=USERS.computeIfAbsent(id,k->new User());
        float yaw=net.minecraft.util.math.MathHelper.wrapDegrees(mc.player.getYaw());
        long now=mc.world.getTime();
        // (2.159.0) a skill's start may be a few ticks on (a punch it stopped turning back to the guard first)
        var seen=new Seen(UNKNOWN,start,new StandPunch.Punch(combo,yaw,aim(mc,combo,yaw),Float.NaN),now-start,ticks);seen.here=start;
        long bound=PREDICTED.prediction.boundFor(combo);
        if(bound!=dev.sangwoo.celestialfall.engine.SwingPrediction.NONE)seen.start=bound;
        var before=user.punches.peekLast();
        // (2.159.0) a skill takes over from the punch in flight (it stops short: the server tells of it as having given way)
        if(StarPlatinumRules.skill(combo))giveWay(user);
        add(id,user,seen);
        if(combo==StarPlatinumRules.HEAVY)heavySound(mc,id,seen,before);
        else if(combo==StarPlatinumRules.FINGER)fingerSound(mc,id,seen,before);
        else if(combo==StarPlatinumRules.BEATDOWN)beatdownSound(mc,id,seen,before);
        else shout(mc,id,seen,before);
    }
    /**
     * (2.159.0) A punch of the local player's the prediction did not draw that the server kept to after all (one left,
     * SwingPrediction.LEFT, the server taking no skill from it; or one to begin here by itself that this client's own
     * turn dropped): drawn from its word now, begun at {@code here} on this client's clock (its sounds as for any punch's:
     * too late for them by now, mostly).
     */
    static void fromWord(int combo,long start,long here){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null||combo<1||combo>StarPlatinumRules.BEATDOWN)return;
        if(world!=mc.world){USERS.clear();world=mc.world;}
        UUID id=mc.player.getUuid();var user=USERS.computeIfAbsent(id,k->new User());
        float yaw=net.minecraft.util.math.MathHelper.wrapDegrees(mc.player.getYaw());
        var seen=new Seen(start,new StandPunch.Punch(combo,yaw,aim(mc,combo,yaw),Float.NaN),Math.max(0,mc.world.getTime()-here),ticks);
        var before=user.punches.peekLast();
        add(id,user,seen);
        if(combo==StarPlatinumRules.HEAVY)heavySound(mc,id,seen,before);
        else if(combo==StarPlatinumRules.FINGER)fingerSound(mc,id,seen,before);
        else if(combo==StarPlatinumRules.BEATDOWN)beatdownSound(mc,id,seen,before);
        else shout(mc,id,seen,before);
    }
    /**
     * (2.159.0) For the checks: the local player's machine as the beatdown's glow goes (when it glowed here, whether it
     * may throw its punch and why: the player free, the stand out, no inhale or rush of theirs, the beatdown ready).
     */
    public static String describeGlow(){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null)return "none";
        var m=machine();long now=mc.world.getTime();
        return String.format(java.util.Locale.ROOT,"glow %d, kept %b, mine %b, free %b, inhaling %b, rushing %b, beatdown ready %d (may %b), swing %d@%d",
            m.glowAt,m.glowAt>-1000,mine(mc),dev.sangwoo.celestialfall.client.engine.EngineClient.free(),StandInhale.localInhaling(),StandRush.localRushing(),
            m.beatdownReady,m.may(now,StarPlatinumRules.BEATDOWN),m.swing(),m.start());
    }
    /** (2.159.0) The local player's punch in flight drawn here stops short: a skill takes over from it (or the beatdown's glow begins). */
    private static void giveWay(User user){
        var last=user.punches.peekLast();
        if(last!=null&&last.age(0)<StandPunch.length(last.punch))stop(user,last);
    }
    /**
     * (2.159.0) A skill key's press here did {@code did} (StandSwings.requestSkill): the beatdown's glow begins (its
     * punch in flight stopping short now, its opening punch thrown as the glow ends, the machine's own turn).
     */
    private static void skillHere(int code,int did,long now){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        if(code==dev.sangwoo.celestialfall.engine.SkillKeys.G&&did==dev.sangwoo.celestialfall.engine.Swings.KEPT&&machine().glowing(now)){
            var user=USERS.computeIfAbsent(mc.player.getUuid(),k->new User());giveWay(user);
            dev.sangwoo.celestialfall.client.CutsceneFlash.predict(mc.player.getUuid());
        }
    }
    /** (2.159.0) The server did not take a skill key's press: the glow it began here fades out, a skill it kept is not. */
    private static void skillRefused(int code,int did,long at){
        var mc=MinecraftClient.getInstance();var m=machine();
        if(code==dev.sangwoo.celestialfall.engine.SkillKeys.G){m.glowAt=-1000;m.beatdownKept=false;if(mc.player!=null)dev.sangwoo.celestialfall.client.CutsceneFlash.unpredict(mc.player.getUuid());}
        else if(code==dev.sangwoo.celestialfall.engine.SkillKeys.R)m.heavyKept=false;
        else if(code==dev.sangwoo.celestialfall.engine.SkillKeys.T)m.fingerKept=false;
    }
    /** (2.159.0) Whether one of the stand's skills is in flight here at {@code now} (or the beatdown's glow on): the rush and the inhale wait for it there. */
    public static boolean skillBusy(long now){var m=machine();return m.skillFlying(now)||m.glowing(now);}
    /**
     * (2.159.0) A skill held down (the rush, the inhale) begins here at {@code now} (their prediction): the punch in flight
     * stops short (or the combo is cut off), as the server's StarPlatinumAttack.yieldTo has it. When it starts: once the
     * stand has turned back to its guard from a punch it stopped.
     */
    public static long yieldTo(long now){
        var mc=MinecraftClient.getInstance();var m=machine();
        m.stopAll(now,false);
        if(mc.player!=null){var user=USERS.get(mc.player.getUuid());if(user!=null)giveWay(user);}
        return Math.max(now,m.stoppedAt+StarPlatinumRules.STOP_RETURN);
    }
    /** (2.159.0) The local player's beatdown glow was cut short there (CutsceneFlash): its opening punch is not thrown here either. */
    public static void glowCut(){var m=machine();m.glowAt=-1000;}
    /** (2.158.0) A punch drawn here the server never came to (SwingPrediction): it stops short. */
    static void undo(int combo,long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var user=USERS.get(mc.player.getUuid());if(user==null)return;
        var seen=findHere(user,start,combo);if(seen!=null)stop(user,seen);
    }
    /**
     * How far ahead (blocks along the punch) the nearest one in its way stands as this client sees them, to the near
     * side of their body, or NaN (2.158.0: the server's StarPlatinumAttack.aim, for a punch predicted here before its word).
     */
    static float aim(MinecraftClient mc,int combo,float yaw){
        var user=mc.player;Vec3d at=user.getPos(),f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);
        double best=Double.NaN;
        for(var e:mc.world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,new net.minecraft.util.math.Box(at,at).expand(StarPlatinumRules.REACH_BIG+2),e->
            e!=user&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!StarPlatinumRules.lane(combo,ahead,d.dotProduct(r),d.y,half)||!user.canSee(e))continue;
            if(!(ahead-half>=best))best=ahead-half;
        }
        return (float)best;
    }
    private static Seen find(User u,long start){if(start==UNKNOWN)return null;for(var s:u.punches)if(s.start==start)return s;return null;}
    private static void replace(User u,Seen old,Seen now){var list=new ArrayList<>(u.punches);list.set(list.indexOf(old),now);u.punches.clear();u.punches.addAll(list);}
    /**
     * The punch's shout, LEAD ticks into it (the hook's and the finisher's; 2.56.0: the jab and the cross have none):
     * loud for its user and those near, fading out to 40 blocks. The one its user shouted before fades out as it starts.
     */
    private static void shout(MinecraftClient mc,UUID id,Seen seen,Seen before){
        if(!StarPlatinumRules.shouts(seen.punch.combo())||mc.player==null||seen.serverAge>LEAD)return;
        var user=mc.world.getPlayerByUuid(id);
        double far=user==null||user==mc.player?0:user.getPos().distanceTo(mc.player.getPos());
        float volume=(float)(CelestialFall.CONFIG.effectVolume*VOICE*Math.max(0,1-far/40));if(volume<=.01f)return;
        var sound=new Shout(CelestialFall.id("star_platinum_ora_"+seen.punch.combo()),volume);
        seen.voice=sound;
        int delay=(int)(LEAD-seen.serverAge);
        if(delay>0)mc.getSoundManager().play(sound,delay);else mc.getSoundManager().play(sound);
        if(before!=null&&before.voice!=null)FADING.add(new Object[]{before.voice,ticks+Math.max(0,delay)});
    }
    /**
     * The heavy punch's two sounds, HEAVY_LEAD ticks into it (loud for its user and those near, fading out to 40
     * blocks; none if it was heard too late): the voice, and the blow on it, silent until this client judges, a tick
     * before the fist lands, whether it strikes someone. The shout its user shouted before fades out as they start.
     */
    private static void heavySound(MinecraftClient mc,UUID id,Seen seen,Seen before){
        if(mc.player==null||seen.serverAge>HEAVY_LEAD)return;
        var user=mc.world.getPlayerByUuid(id);
        double far=user==null||user==mc.player?0:user.getPos().distanceTo(mc.player.getPos());
        float volume=(float)(CelestialFall.CONFIG.effectVolume*HEAVY_VOLUME*Math.max(0,1-far/40));if(volume<=.01f)return;
        seen.heavyVoice=new Heavy(CelestialFall.id("star_platinum_heavy"),false,volume);
        seen.heavyBlow=new Heavy(CelestialFall.id("star_platinum_heavy_hit"),true,volume);
        int delay=(int)(HEAVY_LEAD-seen.serverAge);
        if(delay>0){mc.getSoundManager().play(seen.heavyVoice,delay);mc.getSoundManager().play(seen.heavyBlow,delay);}
        else{mc.getSoundManager().play(seen.heavyVoice);mc.getSoundManager().play(seen.heavyBlow);}
        if(before!=null&&before.voice!=null)FADING.add(new Object[]{before.voice,ticks+Math.max(0,delay)});
    }
    /**
     * The Star Finger's sound, FINGER_LEAD ticks into it (2.60.0; loud for its user and those near, fading out to 40
     * blocks; none if it was heard too late): the user's recording as it is. The shout its user shouted before fades
     * out as it starts; it fades itself if the Star Finger is stopped before it strikes.
     */
    private static void fingerSound(MinecraftClient mc,UUID id,Seen seen,Seen before){
        if(mc.player==null||seen.serverAge>FINGER_LEAD)return;
        var user=mc.world.getPlayerByUuid(id);
        double far=user==null||user==mc.player?0:user.getPos().distanceTo(mc.player.getPos());
        float volume=(float)(CelestialFall.CONFIG.effectVolume*FINGER_VOLUME*Math.max(0,1-far/40));if(volume<=.01f)return;
        var sound=new Shout(CelestialFall.id("star_platinum_finger"),volume);
        seen.voice=sound;
        int delay=(int)(FINGER_LEAD-seen.serverAge);
        if(delay>0)mc.getSoundManager().play(sound,delay);else mc.getSoundManager().play(sound);
        if(before!=null&&before.voice!=null)FADING.add(new Object[]{before.voice,ticks+Math.max(0,delay)});
    }
    /**
     * The beatdown's "ORA!" (2.64.0), StarPlatinumRules.BEAT_OPENER_SOUND ticks into its blow (2.65.0: after the first of
     * its wind-up): the user's recording as it is, loud for its user and those near, fading out to 40 blocks; none if it
     * was heard too late. The shout its user shouted before fades out as it starts; it fades itself if the blow is stopped
     * before it lands.
     */
    private static void beatdownSound(MinecraftClient mc,UUID id,Seen seen,Seen before){
        if(mc.player==null||seen.serverAge>StarPlatinumRules.BEAT_OPENER_SOUND)return;
        var user=mc.world.getPlayerByUuid(id);
        double far=user==null||user==mc.player?0:user.getPos().distanceTo(mc.player.getPos());
        float volume=(float)(CelestialFall.CONFIG.effectVolume*FINGER_VOLUME*Math.max(0,1-far/40));if(volume<=.01f)return;
        var sound=new Shout(CelestialFall.id("star_platinum_beatdown_ora"),volume);
        seen.voice=sound;
        int delay=(int)(StarPlatinumRules.BEAT_OPENER_SOUND-seen.serverAge);
        if(delay>0)mc.getSoundManager().play(sound,delay);else mc.getSoundManager().play(sound);
        if(before!=null&&before.voice!=null)FADING.add(new Object[]{before.voice,ticks+Math.max(0,delay)});
    }
    /**
     * Whom the Star Finger {@code s} of {@code user} goes to (2.60.0): the one it struck once the server says (null if
     * it struck no one), and until then the first one this client sees in its way now (the nearest, as the server picks).
     */
    public static net.minecraft.entity.LivingEntity fingerTarget(MinecraftClient mc,PlayerEntity user,Seen s,float delta){
        if(mc.world==null||user==null)return null;
        if(s.landed){
            for(int id:s.struck)if(mc.world.getEntityById(id) instanceof net.minecraft.entity.LivingEntity l)return l;
            // a guard took it: they end at the guard
            var first=fingerAt(mc,user,s,delta);
            return first!=null&&StandPunchFx.guarding(first,mc.world.getTime())?first:null;
        }
        return fingerAt(mc,user,s,delta);
    }
    /** Whoever this client sees first in the Star Finger's way now (the nearest to its near side, as the server picks), or null. */
    public static net.minecraft.entity.LivingEntity fingerAt(MinecraftClient mc,PlayerEntity user,Seen s,float delta){
        if(mc.world==null||user==null)return null;
        Vec3d at=user.getLerpedPos(delta),f=Vec3d.fromPolar(0,s.punch.yaw()),r=new Vec3d(-f.z,0,f.x);
        net.minecraft.entity.LivingEntity best=null;double near=Double.MAX_VALUE;
        // (2.239.0) a double of someone a second ahead of them does not strike them
        UUID own=dev.sangwoo.celestialfall.client.CombatClient.doubleOf(user.getUuid());
        for(var e:mc.world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,new net.minecraft.util.math.Box(at,at).expand(StarPlatinumRules.FINGER_REACH+2),e->
            e!=user&&!e.getUuid().equals(own)&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=e.getLerpedPos(delta).subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!StarPlatinumRules.lane(StarPlatinumRules.FINGER,ahead,d.dotProduct(r),d.y,half)||!user.canSee(e))continue;
            if(ahead-half<near){near=ahead-half;best=e;}
        }
        return best;
    }
    /** How far into whoever it strikes the Star Finger's fingers sink (blocks past the near side of their body). */
    static final double FINGER_BITE=.3;
    /** How high over its user's feet its fingers go when they strike no one (blocks: about where a chest would be). */
    static final double FINGER_HEIGHT=1.35;
    /**
     * Where the fingertips of the Star Finger {@code s} of {@code user} go this frame (2.60.0): into the chest of whoever
     * it goes to, a little past the near side of their body, from the side its user stands; or, if no one, as far as
     * they reach ahead of its user (StarPlatinumRules.FINGER_REACH) at a chest's height.
     */
    public static Vec3d fingerTip(MinecraftClient mc,PlayerEntity user,Seen s,float delta){
        Vec3d home=user.getLerpedPos(delta),f=Vec3d.fromPolar(0,s.punch.yaw());
        var target=fingerTarget(mc,user,s,delta);
        // (2.241.0) knocked away by King Crimson's heavy blows: they end at the fists, short of the body
        if(target==null)return CrimsonHeavy.before(user,home.add(0,FINGER_HEIGHT,0),home.add(f.multiply(StarPlatinumRules.FINGER_REACH)).add(0,FINGER_HEIGHT,0));
        Vec3d c=target.getLerpedPos(delta).add(0,target.getHeight()*.6,0);
        Vec3d in=new Vec3d(c.x-home.x,0,c.z-home.z);in=in.lengthSquared()<1e-6?f:in.normalize();
        return CrimsonHeavy.before(user,new Vec3d(home.x,c.y,home.z),c.subtract(in.multiply(Math.max(0,target.getWidth()*.5-FINGER_BITE))));
    }
    /** This player's Star Finger that shows now (the newest one among their punches heard), or null. */
    public static Seen finger(UUID id){
        var u=USERS.get(id);if(u==null)return null;
        Seen out=null;for(var s:u.punches)if(s.punch.combo()==StarPlatinumRules.FINGER)out=s;
        return out;
    }
    /**
     * Whether whoever is in this punch's way now would be struck (as the server judges it as the punch lands,
     * StarPlatinumRules.lane, in sight): what the heavy punch's blow sounds by until the server's word comes.
     */
    static boolean anyoneInWay(MinecraftClient mc,UUID id,StandPunch.Punch p){
        var user=mc.world.getPlayerByUuid(id);if(user==null)return false;
        Vec3d at=user.getPos(),f=Vec3d.fromPolar(0,p.yaw()),r=new Vec3d(-f.z,0,f.x);
        return !mc.world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,new net.minecraft.util.math.Box(at,at).expand(StarPlatinumRules.REACH_BIG+2),e->{
            if(e==user||!e.isAlive()||e.isSpectator()||!e.canHit()||e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity)return false;
            Vec3d d=e.getPos().subtract(at);
            return StarPlatinumRules.lane(p.combo(),d.dotProduct(f),d.dotProduct(r),d.y,e.getWidth()*.5)&&user.canSee(e);
        }).isEmpty();
    }
    /** Shouts to fade out once the next one starts: {the shout, the tick it fades from}. */
    private static final java.util.List<Object[]> FADING=new java.util.ArrayList<>();
    private static void tick(MinecraftClient mc){
        if(mc.world==null||!MapClient.enabled()){if(!USERS.isEmpty()||world!=null)clear();return;}
        if(world!=mc.world){clear();world=mc.world;}
        if(mc.isPaused())return;
        ticks++;
        // the shout before fades as the next one starts (the next starts this tick or later, held back to its punch's tick)
        FADING.removeIf(f->{if(ticks<(long)f[1])return false;((Shout)f[0]).fade();return true;});
        // the heavy punch's blow, a tick before the fist lands: this client's own judgement of whether it strikes
        for(var e:USERS.entrySet())for(var s:e.getValue().punches)
            if(s.heavyBlow!=null&&!s.judged&&Float.isNaN(s.punch.stopped())&&s.ticksIn()>=StarPlatinumRules.CONTACT[StarPlatinumRules.HEAVY]-1){
                s.heavyBlow.strike(anyoneInWay(mc,e.getKey(),s.punch));s.judged=true;
            }
        // a punch long over is let go (its user gone from sight, or simply done)
        USERS.entrySet().removeIf(e->{
            e.getValue().punches.removeIf(s->s.age(0)>StandPunch.length(s.punch)+1);
            return e.getValue().punches.isEmpty()&&e.getValue().ready<=mc.world.getTime()&&mc.world.getPlayerByUuid(e.getKey())==null;
        });
        // held, the attack keeps asking: the server keeps a press made a little before the next punch may start
        if(mc.player!=null&&mc.options.attackKey.isPressed()&&ticks-lastAsk>=2&&mine(mc)&&!dev.sangwoo.celestialfall.client.meteor.MeteorClient.pickaxeInHand()&&!dev.sangwoo.celestialfall.client.commerce.CommerceClient.fruitInHand())ask(mc);
    }
    /** Whether the local player's attack is their stand's punches now. */
    static boolean mine(MinecraftClient mc){return mc.player!=null&&StandPresence.out(mc.player);}
    /** The local player's attack is their stand's punches: the attack key breaks no blocks (2.54.0). */
    public static boolean punching(){return mine(MinecraftClient.getInstance());}
    /** The attack key, pressed: Star Platinum punches if it is out (whatever the hand holds). Returns whether it took the press. */
    public static boolean punch(){
        var mc=MinecraftClient.getInstance();
        if(!mine(mc))return false;
        ask(mc);
        return true;
    }
    private static void ask(MinecraftClient mc){
        if(!CombatClient.combatInput()||!ClientPlayNetworking.canSend(StarPlatinumAttack.INPUT))return;
        if(lastAsk==ticks)return;
        BotandCamera.prepareInteraction();
        // the way it goes is the way the player faces now: the turn goes to the server before the press
        mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
        // (2.158.0) on the combat engine: the punch begun here at once, the press sent with its number and this client's
        // time (judged on that clock there); a server without it is asked as before
        if(!dev.sangwoo.celestialfall.client.engine.EngineClient.swing(PREDICTED))ClientPlayNetworking.send(StarPlatinumAttack.INPUT,PacketByteBufs.empty());
        lastAsk=ticks;
    }
    /** This player's punches heard, oldest first (none if none). */
    public static List<Seen> punches(UUID id){var u=USERS.get(id);return u==null?List.of():List.copyOf(u.punches);}
    /** This player's newest punch heard (null if none shows). */
    public static Seen newest(UUID id){var u=USERS.get(id);return u==null?null:u.punches.peekLast();}
    /** The world tick this player's attack is ready again after its rest (0 if it has not rested). */
    public static long ready(UUID id){var u=USERS.get(id);return u==null?0:u.ready;}
    /** The world tick this player's heavy punch is ready again (2.59.0; 0 if they have not thrown one). */
    public static long heavyReady(UUID id){var u=USERS.get(id);return u==null?0:u.heavyReady;}
    /** The world tick this player's Star Finger is ready again (2.60.0; 0 if they have not used it). */
    public static long fingerReady(UUID id){var u=USERS.get(id);return u==null?0:u.fingerReady;}
    /** The world tick this player's beatdown is ready again (2.64.0; 0 if they have not used it). */
    public static long beatdownReady(UUID id){var u=USERS.get(id);return u==null?0:u.beatdownReady;}
    /**
     * This player's stand is not Star Platinum (2.74.2): the punches' rest, the heavy punch's and the Star Finger's
     * cooldowns are gone, as the server forgets them (StandManager); the beatdown's, a long one, is the server's to keep
     * (LongCooldowns).
     */
    public static void forget(UUID id){var u=USERS.get(id);if(u!=null)u.ready=u.heavyReady=u.fingerReady=0;}
    private static boolean heldR;
    /**
     * R for Star Platinum's user on the map (2.59.0): asks for the heavy punch if the stand is out. R is the map's use
     * key there (MapControls), and it is always the heavy punch's for Star Platinum's user, as it is a skill's for
     * Kageno's. Returns whether it took the key.
     */
    public static boolean heavyKey(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=org.lwjgl.glfw.GLFW.GLFW_KEY_R||window!=mc.getWindow().getHandle())return false;
        if(action==org.lwjgl.glfw.GLFW.GLFW_RELEASE){if(!heldR)return false;heldR=false;return true;}
        if(heldR)return true;
        if(action!=org.lwjgl.glfw.GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!dev.sangwoo.celestialfall.stand.StandManager.starPlatinum(mc.player))return false;
        heldR=true;
        skillKey(mc,dev.sangwoo.celestialfall.engine.SkillKeys.R,StarPlatinumAttack.HEAVY_INPUT);
        return true;
    }
    private static boolean heldT;
    /**
     * T for Star Platinum's user on the map (2.60.0): asks for the Star Finger if the stand is out. T is always the Star
     * Finger's for Star Platinum's user there, as it is a skill's for Kageno's, so chat is on Enter for them as for
     * Kageno's user (StandClient). Returns whether it took the key.
     */
    public static boolean fingerKey(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(window!=mc.getWindow().getHandle())return false;
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER&&action==org.lwjgl.glfw.GLFW.GLFW_PRESS&&mc.currentScreen==null&&MapClient.enabled()&&dev.sangwoo.celestialfall.stand.StandManager.starPlatinum(mc.player)){
            mc.setScreen(new net.minecraft.client.gui.screen.ChatScreen(""));return true;
        }
        if(key!=org.lwjgl.glfw.GLFW.GLFW_KEY_T)return false;
        if(action==org.lwjgl.glfw.GLFW.GLFW_RELEASE){if(!heldT)return false;heldT=false;return true;}
        if(heldT)return true;
        if(action!=org.lwjgl.glfw.GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!dev.sangwoo.celestialfall.stand.StandManager.starPlatinum(mc.player))return false;
        heldT=true;
        skillKey(mc,dev.sangwoo.celestialfall.engine.SkillKeys.T,StarPlatinumAttack.FINGER_INPUT);
        return true;
    }
    private static boolean heldG;
    /**
     * G for Star Platinum's user on the map (2.64.0): asks for the beatdown if the stand is out. G is always the
     * beatdown's for Star Platinum's user there, as it is a skill's for Kageno's. Returns whether it took the key.
     */
    public static boolean beatdownKey(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=org.lwjgl.glfw.GLFW.GLFW_KEY_G||window!=mc.getWindow().getHandle())return false;
        if(action==org.lwjgl.glfw.GLFW.GLFW_RELEASE){if(!heldG)return false;heldG=false;return true;}
        if(heldG)return true;
        if(action!=org.lwjgl.glfw.GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!dev.sangwoo.celestialfall.stand.StandManager.starPlatinum(mc.player))return false;
        heldG=true;
        skillKey(mc,dev.sangwoo.celestialfall.engine.SkillKeys.G,StarPlatinumAttack.BEATDOWN_INPUT);
        return true;
    }
    /**
     * (2.159.0) A skill key in its punches' line pressed (R, T, G) with the stand out: the way it goes is the way the
     * player faces now (the turn goes to the server before the press). On the combat engine it begins here at once (its
     * punch, or the beatdown's glow; SwingClient.Kind.pressSkill) and the press goes with its number and this client's
     * time; a server without it is asked as before ({@code old}).
     */
    private static void skillKey(MinecraftClient mc,int code,Identifier old){
        if(!mine(mc)||!CombatClient.combatInput())return;
        BotandCamera.prepareInteraction();
        mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
        if(!dev.sangwoo.celestialfall.client.engine.EngineClient.swingSkill(PREDICTED,code,0)&&ClientPlayNetworking.canSend(old))ClientPlayNetworking.send(old,PacketByteBufs.empty());
    }
    /** Everyone whose punches still show, with theirs. */
    public static Map<UUID,List<Seen>> all(){
        var out=new HashMap<UUID,List<Seen>>();
        for(var e:USERS.entrySet())if(!e.getValue().punches.isEmpty())out.put(e.getKey(),List.copyOf(e.getValue().punches));
        return out;
    }
    /**
     * The shape of this player's stand through its punches this frame, {@code back} seconds ago (its afterimages), or
     * null if no punch shows.
     */
    public static StandPunch.Shape shape(UUID id,float delta,float back,StandPunch.Shape into){
        var u=USERS.get(id);if(u==null||u.punches.isEmpty())return null;
        Seen now=u.punches.peekLast(),before=null;
        for(var s:u.punches)if(s!=now)before=s;
        float t=now.age(delta)-back;
        // (in the order they began: 2.158.0, a predicted punch's server start is not known at first)
        if(t<0){if(before==null)return null;now=before;before=null;t=now.age(delta)-back;for(var s:u.punches){if(s==now)break;before=s;}}
        if(t>StandPunch.length(now.punch))return null;
        return StandPunch.at(StarPlatinumSkin.of(id),now.punch,t,before==null?null:before.punch,before==null?0:before.age(delta)-back,into);
    }
    /** For the capture tools: the player's last punch, its age (seconds), whether it landed and on how many, and its whole ticks in. */
    public static String describe(PlayerEntity p,float delta){
        var u=USERS.get(p.getUuid());if(u==null||u.punches.isEmpty())return null;var s=u.punches.peekLast();
        return String.format(java.util.Locale.ROOT,"%d,%.3f,%d,%d,%d",s.punch.combo(),s.age(delta),s.landed?1:0,s.struck.length,s.ticksIn());
    }
}
