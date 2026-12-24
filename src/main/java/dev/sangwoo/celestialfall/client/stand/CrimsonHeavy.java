package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.client.engine.TimeSkips;
import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.KingCrimsonHeavy;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.HEAVY;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.HEAVY_CUT;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.HOLDS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.RESTS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.STRIKES;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.WAITS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.lands;
import static dev.sangwoo.celestialfall.client.stand.CrimsonPunch.smooth;
import static dev.sangwoo.celestialfall.combat.MotionPose.*;
import static dev.sangwoo.celestialfall.stand.KingCrimsonStance.*;

/**
 * King Crimson's E on the client, its heavy blows (2.241.0; the server's KingCrimsonHeavy judges them, and
 * KingCrimsonRules has the user's words and the numbers): its key, held, its cooldown, and how they are drawn and heard. It
 * begins here at once as E goes down and stops at once as it comes up (the combat engine's prediction); everyone's are
 * drawn from the server's word, and all of it is a function of its own clock:
 * <ul>
 * <li>the stand comes round to the front of its user, right before them on the line to whoever is in its way, and strikes
 * them five times, each blow wound up a step back and driven in with a lunge ({@link CrimsonMoves#HEAVY}): a straight right
 * into the belly, a left hook to the head, the right brought down on them from over its head, a left uppercut;
 * <li>the fifth is wound up longest of all, trembling, and never seen to be thrown: as the server lands it, time has flown
 * (user: "마지막타만 시간이 날아가서 모션이 끊겨보이게"). From one frame to the next its arm is all the way through the place where they
 * stood ({@link CrimsonMoves#HEAVY_CUT}), they are gone from it, up in the air already and flying, and where it stood wound
 * up a red phantom of it is left and crumbles ({@link #left});
 * <li>let go of E, it lets the blow it was winding up go and floats back, but for one on its way in;
 * <li>something from far off knocked out of its way: a red phantom of it stands there for a moment, its arm flung out.
 * </ul>
 * Whom a blow meets is jolted by it the way it goes ({@link #limbs}, {@link #turn}, {@link #offset}). The sounds are the
 * mod's own strong punches', and for the time erased its user's own recording of it (king_crimson_erase).
 */
public final class CrimsonHeavy {
    /** Which hand each blow is, the stance it lands in, how far up whom it strikes (of their height), and how far beyond its knuckles their middle is then (blocks; the fifth goes further in). */
    static final boolean[] LEFT={false,true,false,true,false};
    static final int[] HITS={STRAIGHT,HOOK,CHOP,UPPER,LAST_THROUGH};
    static final float[] HIGH={.6f,.86f,.66f,.98f,.64f},BEYOND={.08f,.17f,.1f,.14f,-.35f};
    /** How far back from where it strikes from each is wound up (blocks), and the least of that with someone close to its user (CrimsonPunch.before); how much further from its user than NEAR it is then (the fifth's fist is drawn back past their head). */
    static final float[] STEPS={.5f,.45f,.45f,.5f,.95f},LEAST={.25f,.25f,.25f,.25f,.6f},CLEARS={0,0,0,0,.3f};
    /** How much of the way its fist is to a side of it as each lands it stands to the other side for it (2.244.1: it is right before its user; the rest its fist is off their middle). */
    static final float SWAYS=.5f;
    /** Seconds: its lunge as a blow lands; it follows another one it has turned to; the skill has it (on and off again); it has come round to the front of its user, and gone back. */
    static final float LUNGE=.09f,TURNS=.16f,TAKE=.12f,LETS_GO=.22f,RISE=.2f,BACK=.45f;
    /** Seconds after the cut that it stays at the place it struck, before it goes back to its user's shoulder. */
    static final float STAYS=.34f;
    /** How hard each blow shakes the camera of its user and of whom it strikes (degrees; the strong punch's 1.5), how long it takes to die away, and how much of it a guard leaves. */
    static final float[] SHAKES={.85f,.95f,1.15f,1.1f,2f};
    static final float SHAKE_TAU=.1f,SHAKE_GUARDED=.45f;
    /** How long whom each struck are jolted by it (seconds), and how long the last throws them about. */
    static final float[] JOLTS={.55f,.55f,.55f,.72f,1.05f};
    /** The phantom left where it was wound up: how strong at first, and how long it crumbles; the one that knocks something away. */
    static final float LEFT_BY=.95f,LEFT_LASTS=.7f,BAT=.9f,BAT_LASTS=.42f;
    /** No more of those are kept at a time. */
    private static final int BATS=3;
    /** How each blow's sound is pitched (one recording, lower for the heavier), and how loud they, the air before them and the time erased are. */
    static final float[] PITCH={.96f,1.02f,.9f,1.05f,.82f};
    static final float BLOW_VOLUME=.92f,AIR_VOLUME=.5f,TIME_VOLUME=.85f;
    /** How long before a blow lands its swing begins to be heard; the time erased: how long before the cut (from there on it comes, E let go of or not). */
    static final float AIR_LEAD=.19f,TIME_LEAD=KingCrimsonRules.HEAVY_GOES/20f;
    private static final int BLOWS=KingCrimsonRules.HEAVY_BLOWS,CUT=KingCrimsonRules.HEAVY_CUT;

    /** One that a blow met: what it did (KingCrimsonHeavy's), where they stood as it landed, where they are now (the fifth: thrown on their way already), and how tall. */
    record Met(int id,int did,Vec3d stood,Vec3d is,float tall){}
    /** A blow that landed here {@code at} seconds on its clock: whom it met, the nearest first; which way it went and where it struck the first of them (or its fist with no one there), as it is first drawn landed; and the way its fist came in. */
    static final class Blow {
        final int n;final float at;final List<Met> met;
        Vec3d hitAt,go;
        Blow(int n,float at,List<Met> met){this.n=n;this.at=at;this.met=met;}
        Met of(int id){for(var m:met)if(m.id==id)return m;return null;}
        boolean struck(){for(var m:met)if(m.did!=KingCrimsonHeavy.GUARDED)return true;return false;}
        boolean guarded(){return !met.isEmpty()&&!struck();}
    }
    /** Something knocked out of its way {@code at} seconds on its clock: where, the way it came from (degrees), how it is struck ({@link #how}), and how high the ground its user stands on is. */
    record Bat(float at,Vec3d place,float yaw,int how,double ground,int seed){}
    /**
     * How a phantom strikes something away: with the back of its right fist, or its right brought down on it, both from its
     * user's left; and with the back of its left, from their right. To the sides, for the stand itself is right before its
     * user (2.244.1), and there their camera sees it past them both.
     */
    static final int BACKHAND=0,DOWN=1,OTHER=2;
    /** The stance it does each in, and how far round from the way the thing came it is turned in to its user's front (degrees, to its right): the body stands clear of its user by that. */
    private static final int[] BATS_IN={SWAT_RIGHT,CHOP,SWAT_LEFT};private static final float[] BATS_TURNED={14,50,-14};
    /** Something that comes from so far round to a side of its user or more (degrees) is met from that side; from straight before them, from either side by turns. */
    static final float SIDE_FROM=5;

    /** The heavy blows as heard. */
    public static final class Heavy {
        public final long start;final long serverAge;long received;final float yaw;final int seed;
        /** On its clock (seconds): E was let go; it was cut short; the server said it was over; the fifth landed (each NaN: not yet). */
        float let=Float.NaN,stopped=Float.NaN,overAt=Float.NaN,cutAt=Float.NaN;
        /** When this client knew that E was let go (its clock): what is drawn lets go from there on. */
        float heard=Float.NaN;
        final Blow[] blows=new Blow[BLOWS];final List<Bat> bats=new ArrayList<>();
        /** Whom it is turned on now (entity id, -1 no one), and since when; how far, which way (degrees), how much higher and how tall they were as last drawn, and as it turned. */
        int target=-1;float aimedAt=-9;float[] aim,from;
        /** From the cut on: the place on the ground it struck from (its user's feet then). */
        Vec3d pin;
        /** The phantom where it was wound up as time was erased: its look, its feet, the way it faces. */
        KingCrimsonLook left;Vec3d leftAt;float leftYaw;
        /** Its body as it was last drawn: its feet, the way it faces, its size; its striking fist's knuckles and that shoulder (the world's); and the frame they were set in. */
        Vec3d at,fist,shoulder;float facing,scale=1;long frame=-1;
        /** The way each fist came in, once it has landed ({@link #swing}). */
        final Vec3d[][] swings=new Vec3d[BLOWS][];
        /** How many things it has struck away; when it last was on, as asked by what comes at its user (its clock). */
        int batted;float warded=-9;
        /** Which blows' swings and which blows' sounds have been begun, and the sounds. */
        int aired,sounded;final StandAttack.Heavy[] sounds=new StandAttack.Heavy[BLOWS];StandAttack.Heavy time;boolean timed;
        /** In the time its user erased (CrimsonClone): on their own screen alone, through everyone. */
        boolean apart;
        /** Drawn here as its user's key went down (the local player's): its press's tick here, the server's start once told (MIN_VALUE: not yet). */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE;
        /** (2.244.0) How many ticks of it time erased has taken out (TimeSkips), as the server counts them in. */
        long gone;
        Heavy(long start,long serverAge,long received,float yaw,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.seed=seed;}
        boolean is(long s){return start==s||serverStart==s;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        boolean isStopped(){return !Float.isNaN(stopped);}
        public boolean cut(){return !Float.isNaN(cutAt);}
        /** The last blow it throws, as far as is known (E still held: the fifth). */
        int last(){return Float.isNaN(let)?CUT:KingCrimsonRules.heavyLast(Math.round(let*20));}
        /** When the stand lets go of it (seconds on its clock). */
        float ends(){return CrimsonHeavy.ends(last(),heard,stopped,cutAt);}
        /** When it is back at its user's shoulder. */
        float end(){return cut()&&!isStopped()?cutAt+RESTS+.02f:ends()+BACK;}
        /** Whether it is still on as far as this client knows (its user walks slowly and does nothing else). */
        boolean on(){
            float t=age(0);if(isStopped()||!Float.isNaN(overAt))return false;
            if(cut())return t<cutAt+RESTS;
            return t<(last()<CUT?KingCrimsonRules.heavyOver(Math.round(let*20))/20f:lands(CUT)+WAITS);
        }
        /** The blow drawn landed last at {@code t} (null: none yet). */
        Blow landed(float t){Blow b=null;for(var x:blows)if(x!=null&&t>=x.at)b=x;return b;}
        public int seed(){return seed;}
        public float cutAt(){return cutAt;}
        public float let(){return let;}
        public float stopped(){return stopped;}
    }
    private static final Map<UUID,Heavy> HEAVIES=new HashMap<>();
    private static final Map<UUID,Long> RESTS_UNTIL=new HashMap<>();
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("king_crimson_e",CrimsonHeavy::undo));
    private static Object world;private static boolean heldE;
    private CrimsonHeavy(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(KingCrimsonHeavy.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();
            UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat();long ready=b.readLong();
            int blow=0;long held=0;Vec3d place=null;float from=0;List<Met> met=new ArrayList<>();
            switch(type){
                case KingCrimsonHeavy.LANDED->{
                    blow=b.readUnsignedByte();int n=b.readVarInt();
                    for(int i=0;i<n;i++)met.add(new Met(b.readInt(),b.readByte(),new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()),new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()),1.8f));
                }
                case KingCrimsonHeavy.LET_GO->held=b.readLong();
                case KingCrimsonHeavy.BATTED->{place=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());from=b.readFloat();}
                default->{}
            }
            if(!Float.isFinite(yaw)||!Float.isFinite(from)||blow>=BLOWS)return;
            int n=blow;long h=held;Vec3d at=place;float way=from;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                event(mc,user,type,start,serverNow,yaw,ready,n,met,h,at,way);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear(mc);world=null;}));
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonHeavy::tick);
    }
    private static void clear(MinecraftClient mc){
        for(var h:HEAVIES.values())silence(h);
        HEAVIES.clear();RESTS_UNTIL.clear();PREDICTION.clear();heldE=false;
    }
    private static void changed(MinecraftClient mc){if(world!=mc.world){clear(mc);world=mc.world;}}

    // ───────────────────────────── the server's word ─────────────────────────────

    private static void event(MinecraftClient mc,UUID id,int type,long start,long serverNow,float yaw,long ready,int blow,List<Met> met,long held,Vec3d place,float from){
        if(type==KingCrimsonHeavy.OVER||type==KingCrimsonHeavy.CUT)RESTS_UNTIL.put(id,ready);
        var h=HEAVIES.get(id);
        if(type==KingCrimsonHeavy.BEGUN){
            if(own(mc,id)){
                long here=PREDICTION.began(start,mc.world.getTime());
                if(here==CastPrediction.NONE){PREDICTION.took(start,mc.world.getTime());h=HEAVIES.get(id);}
                else if(h!=null&&h.here&&h.pressedAt==here){h.serverStart=start;return;}
            }
            if(h!=null)silence(h);
            h=new Heavy(start,serverNow-start,StandRush.ticks,yaw,(int)(start*31+id.getLeastSignificantBits()));
            HEAVIES.put(id,h);begun(id,h);aims(mc,id,h,mc.world.getPlayerByUuid(id));
            return;
        }
        if(h==null||!h.is(start))return;
        float now=h.age(0);
        switch(type){
            case KingCrimsonHeavy.LANDED->{
                float told=GoldCasts.when(h.here,serverNow,start,now);
                landed(mc,id,h,blow,blow==CUT?comes(told,h.age(mc.getTickDelta())):told,met);
            }
            case KingCrimsonHeavy.LET_GO->{if(Float.isNaN(h.heard))h.heard=Math.max(held/20f,now);h.let=held/20f;}
            case KingCrimsonHeavy.OVER->{if(Float.isNaN(h.overAt))h.overAt=now;}
            case KingCrimsonHeavy.CUT->{
                if(!h.isStopped())h.stopped=Math.max(0,now);
                for(int n=0;n<BLOWS;n++)if(h.sounds[n]!=null&&h.blows[n]==null)h.sounds[n].fade();
                if(h.time!=null&&!h.cut())h.time.fade();
            }
            case KingCrimsonHeavy.BATTED->bat(mc,id,h,GoldCasts.when(h.here,serverNow,start,now),place,from,yaw);
            default->{}
        }
    }
    /**
     * When the cut is drawn: as {@code told}, but no later than the frame the word of it comes in ({@code shown} on its clock).
     * Whom it throws are hurt and away in that frame already, and the word can be up to a tick ahead of this clock: the
     * stand still wound up beside where they had been, for a frame or two, spoilt the one moment that must be a single cut.
     */
    static float comes(float told,float shown){return Math.min(told,shown);}
    /** Blow {@code n} landed {@code at} seconds on its clock; the fifth: time has flown. */
    private static void landed(MinecraftClient mc,UUID id,Heavy h,int n,float at,List<Met> met){
        var those=new ArrayList<Met>();
        for(var m:met)those.add(mc.world.getEntityById(m.id) instanceof LivingEntity l?new Met(m.id,m.did,m.stood,m.is,l.getHeight()):m);
        var b=h.blows[n]=new Blow(n,at,those);
        if(h.sounds[n]!=null)h.sounds[n].strike(!those.isEmpty());
        if(n!=CUT)return;
        cut(mc,id,h,at);
        for(var m:those){
            if(m.did!=KingCrimsonHeavy.THROWN||!(mc.world.getEntityById(m.id) instanceof LivingEntity l))continue;
            // whom it threw are on their way at once, as the server has them: the local player by the server's own word of
            // where they are, but off the ground already (else the ground takes most of the throw)
            if(l==mc.player)l.setOnGround(false);
            else CrimsonErase.put(l,m.is,l.getYaw(),l.getPitch(),false);
        }
    }
    /** Time has flown {@code at} seconds on its clock: the stand is where it was wound up no more, a phantom of it is left there. */
    private static void cut(MinecraftClient mc,UUID id,Heavy h,float at){
        h.cutAt=at;
        var shown=CrimsonPresence.shown(id);var body=CrimsonPresence.lastDrawn(id);
        if(shown!=null&&body!=null){h.left=new KingCrimsonLook();h.left.set(shown);h.leftAt=body.at();h.leftYaw=body.yaw();}
        var user=mc.world.getPlayerByUuid(id);if(user!=null)h.pin=user.getPos();
        // it struck whom it met first where they stood
        var b=h.blows[CUT];
        if(b!=null&&!b.met.isEmpty()&&user!=null){
            var m=b.met.get(0);var d=m.stood.subtract(user.getPos());double far=Math.hypot(d.x,d.z);
            h.aim=new float[]{(float)Math.min(far,StarPlatinumRules.REACH_BIG+1),far<.3?look(user,1):bearing(user,d,1),(float)d.y,m.tall};h.target=m.id;
        }
        h.from=null;
    }
    private static void bat(MinecraftClient mc,UUID id,Heavy h,float at,Vec3d place,float from,float yaw){
        if(place==null)return;
        while(h.bats.size()>=BATS)h.bats.remove(0);
        int k=h.seed+Math.round(at*20)*7;
        var user=mc.world.getPlayerByUuid(id);
        h.bats.add(new Bat(at,place,from,how(from,yaw,h.batted++),user==null?place.y-1.12:user.getY(),k));
    }
    /** How the {@code nth} thing is struck away, come from {@code from} at one who faces {@code yaw}: from the side of them it comes from, on their left the one way and the other by turns; from straight before them, from their left and their right by turns. */
    static int how(float from,float yaw,int nth){
        float off=MathHelper.wrapDegrees(from-yaw);
        return off>=SIDE_FROM?OTHER:(nth&1)==0?BACKHAND:off<=-SIDE_FROM?DOWN:OTHER;
    }
    /** They begin to be drawn; time can be erased out of them (another King Crimson's clone struck: TimeSkips), once the server tells of them and until they are over. */
    private static void begun(UUID id,Heavy h){
        TimeSkips.motion(id,KingCrimsonRules.HEAVY_LENGTH,()->h.here&&h.serverStart==Long.MIN_VALUE||h.isStopped()||!Float.isNaN(h.overAt)||HEAVIES.get(id)!=h?-1:h.serverAge+StandRush.ticks-h.received,n->{h.received-=n;h.gone+=n;});
    }

    private static void tick(MinecraftClient mc){
        if(mc.world==null)return;
        changed(mc);
        if(heldE&&(mc.player==null||mc.currentScreen!=null))letGo(mc);
        if(mc.isPaused())return;
        HEAVIES.values().removeIf(h->h.age(0)>h.end()+3);
        for(var e:HEAVIES.entrySet()){
            var h=e.getValue();float t=h.age(0);var user=mc.world.getPlayerByUuid(e.getKey());
            // in the time its user erased nobody tells of it: its last blow comes by itself
            if(h.apart&&!h.cut()&&!h.isStopped()&&h.last()==CUT&&t>=lands(CUT)-1e-3f)cut(mc,e.getKey(),h,lands(CUT));
            if(t<h.end()&&user!=null)aims(mc,e.getKey(),h,user);
            sounds(mc,e.getKey(),h,user,t);
        }
    }

    // ───────────────────────────── the sounds ─────────────────────────────

    private static void silence(Heavy h){for(var s:h.sounds)if(s!=null)s.fade();if(h.time!=null)h.time.fade();}
    /** Each blow's: the air before it, and the blow itself, begun silent so that its crack is on the moment it lands, and heard if it strikes someone (this client's guess until the word comes); before the fifth no swing, but time being erased. */
    private static void sounds(MinecraftClient mc,UUID id,Heavy h,PlayerEntity user,float t){
        if(t>lands(CUT)+1||h.isStopped())return;
        boolean ours=mc.player!=null&&mc.player.getUuid().equals(id);
        for(var b:h.blows)if(b!=null&&mc.player!=null&&b.of(mc.player.getId())!=null)ours=true;
        float volume=GoldSounds.volume(mc,ours,user==null?null:user.getPos());int last=h.last();
        for(int n=0;n<=last;n++){
            float a=lands(n);
            if(n<CUT&&(h.aired&1<<n)==0&&t+.026f>=a-AIR_LEAD){h.aired|=1<<n;if(t<a)GoldSounds.play(mc,"stone_punch_swing_4",volume*AIR_VOLUME,.78f+.04f*(n%2));}
            if(!h.apart&&(h.sounded&1<<n)==0&&t+.026f>=a-StonePunch.BLOW_LEAD/PITCH[n]){
                h.sounded|=1<<n;
                if(t<a+.1f&&volume>.01f){
                    var s=h.sounds[n]=new StandAttack.Heavy(CelestialFall.id("star_platinum_heavy_hit"),true,volume*BLOW_VOLUME,PITCH[n]);
                    if(h.blows[n]!=null)s.strike(!h.blows[n].met.isEmpty());else if(first(mc,user,user==null?h.yaw:look(user,1))!=null)s.strike(true);
                    mc.getSoundManager().play(s);
                }
            }
        }
        if(last==CUT&&!h.timed&&t+.026f>=lands(CUT)-TIME_LEAD){
            h.timed=true;
            if(t<lands(CUT)+.1f&&volume>.01f){h.time=new StandAttack.Heavy(CelestialFall.id("king_crimson_erase"),false,volume*TIME_VOLUME);mc.getSoundManager().play(h.time);}
        }
    }

    // ───────────────────────────── the pose, and where it stands ─────────────────────────────

    /** When the stand lets go of it (seconds on its clock): as it was cut short; E let go (heard of at {@code heard}), once the {@code last} blow it throws has landed; the fifth never told of, after a wait; and after the cut, by its own track. */
    static float ends(int last,float heard,float stopped,float cutAt){
        if(!Float.isNaN(stopped))return stopped;
        if(!Float.isNaN(cutAt))return cutAt+RESTS;
        return last<CUT?Math.max(heard,lands(last)+HOLDS):lands(CUT)+WAITS;
    }
    static boolean shows(Heavy h,float t){return t>=0&&t<=h.end();}
    /** How much of the skill it has {@code t} seconds in (0 to 1). */
    static float has(float t,float ends,float cutAt,boolean stopped){
        if(!Float.isNaN(cutAt)&&t>=cutAt){
            float u=t-cutAt,k=1-smooth((u-RESTS+.2f)/.2f);
            return stopped?Math.min(k,1-smooth((t-ends)/LETS_GO)):k;
        }
        return smooth(Math.min(t,ends)/TAKE)*(1-smooth((t-ends)/LETS_GO));
    }
    /** How far from its user's shoulder to its place in front of them it is (0 to 1). */
    static float engage(float t,float ends,float cutAt,boolean stopped){
        if(!Float.isNaN(cutAt)&&t>=cutAt){
            float k=1-smooth((t-cutAt-STAYS)/(RESTS-STAYS));
            return stopped?Math.min(k,1-smooth((t-ends)/BACK)):k;
        }
        return StandPunch.burst(Math.min(t,ends)/RISE)*(1-smooth((t-ends)/BACK));
    }
    /** The blow it is at {@code t} seconds in (before the cut): winding it up, or holding it where it landed. */
    static int blow(float t){for(int n=0;n<CUT;n++)if(t<lands(n)+HOLDS)return n;return CUT;}
    /** When it begins to wind up blow {@code n}. */
    private static float winds(int n){return n==0?0:lands(n-1)+HOLDS;}
    /** How much of the step back from where it strikes from it is at {@code t} seconds in (0 to 1): out as it winds up, in at once with the blow (the fifth: it is never seen to go in). */
    static float back(float t){
        int n=blow(t);float a=lands(n);
        float out=n==0?1:smooth((t-winds(n))/((a-LUNGE-winds(n))*.8f));
        return out*(n==CUT?1:1-StandPunch.burst((t-a+LUNGE)/LUNGE));
    }
    /**
     * Where it stands to land blow {@code n} on one whose middle is {@code far} blocks from its user and whose feet are
     * {@code up} blocks above theirs, {@code tall} tall, {@code back} of its step back from there (0 to 1): {blocks ahead
     * of its user towards them, blocks to its user's right, blocks above where it floats beside them}. Its knuckles are then
     * BEYOND short of their middle, HIGH up them. It is right before its user and strikes straight on down their line, as
     * the strong punch does (CrimsonPunch.NEAR).
     */
    static float[] strikes(int n,float far,double up,double tall,float back){
        float[] k=LEFT[n]?CrimsonMoves.left(HITS[n]):CrimsonMoves.knuckles(HITS[n]);
        float in=CrimsonPunch.before(far-k[0]-BEYOND[n],CLEARS[n]+LEAST[n],CrimsonPunch.FAR),wound=Math.max(CrimsonPunch.NEAR+CLEARS[n],in-STEPS[n]);
        return new float[]{in+(wound-in)*back,-k[1]*SWAYS,
            (float)MathHelper.clamp(up+tall*HIGH[n]-k[2]-StandPresence.UP,CrimsonPunch.DOWN,CrimsonPunch.HIGH)};
    }
    /** The same {@code t} seconds in, before the cut: from one blow's place to the next as it winds that up. */
    static float[] stands(float t,float far,double up,double tall){
        int n=blow(t);float back=back(t);float[] to=strikes(n,far,up,tall,back);
        if(n==0)return to;
        float w=smooth((t-winds(n))/(lands(n)-.1f-winds(n)));if(w>=1)return to;
        float[] was=strikes(n-1,far,up,tall,back);
        for(int i=0;i<3;i++)to[i]=was[i]+(to[i]-was[i])*w;
        return to;
    }
    /** How strongly its light gathers and flares {@code t} seconds in (0 to 1): up as it winds each up, most of all for the fifth. */
    static float gathers(Heavy h,float t){
        float k;
        if(h.cut()&&t>=h.cutAt)k=1-smooth((t-h.cutAt)/.55f);
        else{int n=blow(t);k=(n==CUT?1:.6f)*smooth((t-winds(n)-.05f)/(lands(n)-winds(n)-.08f));for(int b=0;b<n;b++)k=Math.max(k,.75f*StandPunch.kick(t,lands(b),.14f));}
        return k*(1-smooth((t-h.ends())/LETS_GO));
    }
    /** How much brighter its aura burns for it than at rest. */
    static float glow(Heavy h,float t){return .85f*gathers(h,t);}

    /** What they have the stand do this frame: its stances (its track) over the pose it had, and its place. Returns whether they show. */
    static boolean pose(Heavy h,PlayerEntity user,float delta,KingCrimsonLook look,GoldRush.Shape shape){
        float t=h.age(delta);if(!shows(h,t))return false;
        boolean gone=h.cut()&&t>=h.cutAt;float ends=h.ends(),has=has(t,ends,h.cutAt,h.isStopped());
        float into=h.isStopped()?Math.min(t,h.stopped):t;
        if(gone)CrimsonPunch.take(look,HEAVY_CUT,Math.max(0,into-h.cutAt),has);else CrimsonPunch.take(look,HEAVY,Math.min(t,ends),has);
        place(h,user,delta,t,gone,shape);
        return true;
    }
    private static void place(Heavy h,PlayerEntity user,float delta,float t,boolean gone,GoldRush.Shape shape){
        shape.engage=engage(t,h.ends(),h.cutAt,h.isStopped());shape.inward=0;shape.lean=0;shape.pin=0;
        if(!gone||h.aim==null)aim(h,user,delta,t);
        float[] a=h.aim,at=gone?strikes(CUT,a[0],a[2],a[3],0):stands(Math.min(t,h.ends()),a[0],a[2],a[3]);
        if(gone&&h.pin!=null)shape.pin(h.pin,1);
        shape.yaw=MathHelper.wrapDegrees(a[1]);shape.ahead=(float)Math.hypot(at[0],at[1]);shape.side=(float)Math.toDegrees(Math.atan2(at[1],at[0]));shape.raise=at[2];
    }
    /** The way {@code user} looks: what the server lands the blows by. */
    private static float look(PlayerEntity user,float delta){
        return MathHelper.wrapDegrees(user==MinecraftClient.getInstance().player?user.getYaw(delta):MathHelper.lerpAngleDegrees(delta,user.prevHeadYaw,user.headYaw));
    }
    /** The way from {@code user} to something {@code d} from them (degrees), no further round from the way they look than the stand goes. */
    private static float bearing(PlayerEntity user,Vec3d d,float delta){
        float yaw=look(user,delta);
        return yaw+MathHelper.clamp(MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-d.x,d.z))-yaw),-75,75);
    }
    /** How far off, which way, how much higher and how tall whom it is turned on is this frame ({@code aim}): from whom it was turned on before to them over TURNS. */
    private static void aim(Heavy h,PlayerEntity user,float delta,float t){
        var mc=MinecraftClient.getInstance();float yaw=look(user,delta);float[] to={CrimsonPunch.NO_ONE,yaw,0,1.8f};
        if(h.target>=0&&mc.world!=null&&mc.world.getEntityById(h.target) instanceof LivingEntity l&&l.isAlive()){
            Vec3d d=l.getLerpedPos(delta).subtract(user.getLerpedPos(delta));double far=Math.hypot(d.x,d.z);
            to=new float[]{(float)Math.min(far,StarPlatinumRules.REACH_BIG+1),far<.3?yaw:bearing(user,d,delta),(float)d.y,l.getHeight()};
        }
        float k=h.from==null?1:smooth((t-h.aimedAt)/TURNS);
        if(k<1){for(int i=0;i<4;i++)to[i]=i==1?MathHelper.lerpAngleDegrees(k,h.from[1],to[1]):h.from[i]+(to[i]-h.from[i])*k;}
        h.aim=to;
    }
    /** Every tick: whom it is turned on, the first in its way as this client sees them now; not while a blow is landing, nor from the cut on. */
    private static void aims(MinecraftClient mc,UUID id,Heavy h,PlayerEntity user){
        if(user==null||h.cut()||h.isStopped())return;
        float t=h.age(0);int n=blow(t);
        if(n<CUT&&t>lands(n)-.06f||t>h.ends())return;
        var first=first(mc,user,look(user,1));int now=first==null||h.apart?-1:first.getId();
        if(now==h.target)return;
        h.from=h.aim;h.aimedAt=t;h.target=now;
    }
    /** The first one in its blows' way as this client sees them (the server's KingCrimsonHeavy.land, as they stand here now), or null. */
    static LivingEntity first(MinecraftClient mc,PlayerEntity user,float yaw){
        if(user==null||mc.world==null)return null;
        var at=user.getPos();var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StarPlatinumRules.REACH_BIG+2),e->
            e!=user&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            var d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!KingCrimsonRules.heavyLane(ahead,d.dotProduct(right),d.y,half)||!user.canSee(e))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** Where its striking fist's knuckles and that shoulder are this frame, once its body is put where it stands (CrimsonPresence): for its light, and where its blows land. */
    static void drawn(Heavy h,float delta,Vec3d at,float yaw,float scale){
        float t=h.age(delta),ends=h.ends();h.frame=CrimsonPunch.frames();h.at=at;h.facing=yaw;h.scale=scale;
        boolean gone=h.cut()&&t>=h.cutAt;int skill=gone?HEAVY_CUT:HEAVY;float u=gone?t-h.cutAt:Math.min(t,ends);boolean left=!gone&&LEFT[blow(u)];
        h.fist=CrimsonPunch.world(at,yaw,scale,CrimsonMoves.swung(skill,u,false,left));
        h.shoulder=CrimsonPunch.world(at,yaw,scale,CrimsonMoves.swung(skill,u,true,left));
        for(var b:h.blows)if(b!=null&&b.hitAt==null&&t>=b.at){
            var f=Vec3d.fromPolar(0,yaw);b.go=goes(b.n,f);
            b.hitAt=b.met.isEmpty()?h.fist:b.met.get(0).stood.add(0,b.met.get(0).tall*HIGH[b.n],0).subtract(f.multiply(BEYOND[b.n]));
        }
    }
    /** The way fist {@code n} goes in as far as it has come {@code t} seconds in: places along it, its tail first (the world's), kept once it has landed (null: its stand has not been drawn). */
    static Vec3d[] swing(Heavy h,int n,float t){
        if(h.swings[n]!=null)return h.swings[n];
        if(h.at==null||h.aim==null)return null;
        float from=lands(n)-STRIKES-.012f,to=Math.min(t,lands(n)+.012f);
        // (from where its body is now to where it was then, as it lunged)
        float[] a=h.aim,now=stands(Math.min(t,h.ends()),a[0],a[2],a[3]);
        Vec3d f=Vec3d.fromPolar(0,a[1]),r=new Vec3d(-f.z,0,f.x);var way=new Vec3d[CrimsonHeavyFx.PLACES];
        for(int i=0;i<way.length;i++){
            float u=from+(to-from)*i/(way.length-1);float[] then=stands(u,a[0],a[2],a[3]);
            var feet=h.at.add(f.multiply(then[0]-now[0])).add(r.multiply(then[1]-now[1])).add(0,then[2]-now[2],0);
            way[i]=CrimsonPunch.world(feet,h.facing,h.scale,CrimsonMoves.swung(HEAVY,u,false,LEFT[n]));
        }
        if(t>=lands(n)+.012f)h.swings[n]=way;
        return way;
    }
    /** Whether its stand was drawn this frame (what {@link #drawn} sets is this frame's). */
    static boolean drawn(Heavy h){return h.frame==CrimsonPunch.frames()&&h.fist!=null;}
    /** The way blow {@code n} goes, the stand facing {@code f} (level): straight on; round from its left; down from above; up; on through them. */
    static Vec3d goes(int n,Vec3d f){
        Vec3d r=new Vec3d(-f.z,0,f.x);
        return (switch(n){case 1->r.multiply(.82).add(f.multiply(.55));case 2->f.multiply(.52).add(0,-.85,0);case 3->f.multiply(.36).add(0,.93,0);case 4->f.multiply(.97).add(0,.25,0);default->f;}).normalize();
    }

    // ───────────────────────────── the phantoms ─────────────────────────────

    /** The bodies of the phantoms drawn in a frame, one each: GeckoLib poses a body once a frame. */
    private static final List<CrimsonPuppet> PHANTOMS=new ArrayList<>();
    /** The red phantoms of these: left where it was wound up as time was erased, crumbling; and those that knock something away (CrimsonPresence, with the stands themselves). */
    static void left(MinecraftClient mc,WorldRenderContext c){
        if(HEAVIES.isEmpty()||mc.world==null)return;
        float delta=c.tickDelta();int n=0;
        for(var h:HEAVIES.values()){
            float t=h.age(delta);
            if(h.left!=null&&h.cut()&&t>=h.cutAt&&t-h.cutAt<LEFT_LASTS)n=phantom(mc,c,n,h.left,h.leftAt,h.leftYaw,LEFT_BY*(1-smooth((t-h.cutAt)/LEFT_LASTS)));
            for(var b:h.bats){
                float v=t-b.at;if(v<0||v>=BAT_LASTS)continue;
                var look=new KingCrimsonLook();look.only(BATS_IN[b.how]);look.out=1;
                n=phantom(mc,c,n,look,swats(b),faces(b),BAT*(1-smooth(v/BAT_LASTS)));
            }
        }
    }
    /** The way the phantom that knocks {@code b} away faces. */
    static float faces(Bat b){return b.yaw+BATS_TURNED[b.how];}
    /** Its fist that does it, or that shoulder (blocks ahead of its feet, to its right, up from them). */
    static float[] arm(Bat b,boolean shoulder){
        int in=BATS_IN[b.how];
        return b.how==OTHER?shoulder?CrimsonMoves.leftShoulder(in):CrimsonMoves.left(in):shoulder?CrimsonMoves.shoulder(in):CrimsonMoves.knuckles(in);
    }
    /** Where it stands: its fist is on what it strikes (its feet no lower than its user's). */
    static Vec3d swats(Bat b){
        Vec3d at=b.place.subtract(CrimsonPunch.world(Vec3d.ZERO,faces(b),1,arm(b,false)));
        return at.y<b.ground?new Vec3d(at.x,b.ground,at.z):at;
    }
    /** The way its fist came round to it, its tail first: level, from before its other shoulder; or down from behind its head. */
    static Vec3d[] arc(Bat b){
        float[] k=arm(b,false),s=arm(b,true);double ahead=k[0]-s[0],right=k[1]-s[1],up=k[2]-s[2];
        Vec3d f=Vec3d.fromPolar(0,faces(b)),r=new Vec3d(-f.z,0,f.x),c=b.place.subtract(f.multiply(ahead)).subtract(r.multiply(right)).add(0,-up,0);
        var way=new Vec3d[CrimsonHeavyFx.PLACES];
        for(int i=0;i<way.length;i++){
            double u=i/(way.length-1.),near=.7+.3*u;
            if(b.how==DOWN){
                double a=Math.atan2(up,ahead)+Math.toRadians(140)*(1-u),far=Math.hypot(ahead,up)*near;
                way[i]=c.add(f.multiply(Math.cos(a)*far)).add(r.multiply(right)).add(0,Math.sin(a)*far,0);
            }else{
                double a=Math.atan2(right,ahead)-(b.how==OTHER?-1:1)*Math.toRadians(120)*(1-u),far=Math.hypot(ahead,right)*near;
                way[i]=c.add(f.multiply(Math.cos(a)*far)).add(r.multiply(Math.sin(a)*far)).add(0,up-.14*(1-u),0);
            }
        }
        return way;
    }
    private static int phantom(MinecraftClient mc,WorldRenderContext c,int n,KingCrimsonLook as,Vec3d at,float yaw,float alpha){
        if(alpha<.01f||at==null)return n;
        while(PHANTOMS.size()<=n)PHANTOMS.add(null);
        var body=PHANTOMS.get(n);
        if(body==null||body.getWorld()!=mc.world){body=new CrimsonPuppet(mc.world);body.bodiless=true;PHANTOMS.set(n,body);}
        var look=body.look;look.set(as);look.alpha=1;look.shadow=0;look.glow=0;look.afterimage=false;
        var shell=new KingCrimsonLook();shell.set(look);shell.alpha=alpha;
        body.phantoms.clear();body.phantoms.add(shell);body.place(at,yaw);
        if(c.frustum()!=null&&!c.frustum().isVisible(CrimsonPresence.bounds(body)))return n;
        CrimsonPresence.draw(body,at,yaw,c.tickDelta(),c.camera().getPos(),c);
        return n+1;
    }

    // ───────────────────────────── whom it strikes ─────────────────────────────

    /** The blow that last struck {@code id} at this moment, by whom (null: none, or its jolt is over). */
    private record Struck(Heavy h,Blow b,Met m,float since){}
    private static Struck struck(int id,float delta){
        if(HEAVIES.isEmpty())return null;
        Struck s=null;
        for(var h:HEAVIES.values()){
            float t=h.age(delta);
            for(var b:h.blows){
                if(b==null||t<b.at||t-b.at>JOLTS[b.n])continue;
                var m=b.of(id);if(m!=null&&m.did!=KingCrimsonHeavy.GUARDED&&(s==null||t-b.at<s.since))s=new Struck(h,b,m,t-b.at);
            }
        }
        return s;
    }
    /** The way the stand faced as it struck (degrees). */
    private static float facing(Struck s){return MathHelper.wrapDegrees(s.h.at==null?s.h.yaw:s.h.facing);}
    /** How much of blow {@code n}'s jolt they have {@code v} seconds after it (0 to 1): at once, held a moment, and let go of. */
    static float jolted(int n,float v){return v<0?0:smooth(v/(n==CUT?.02f:.04f))*(1-smooth((v-JOLTS[n]+.3f)/.3f));}
    /** Its limbs (players and the training dummies, whose limbs are the motion rig's), on the pose they had: jolted by each blow the way it goes; flying off after the last. */
    public static MotionPose limbs(LivingEntity e,MotionPose pose,float delta){
        var s=e==null?null:struck(e.getId(),delta);if(s==null)return pose;
        // turned to it, or their back
        float face=(float)Math.cos(Math.toRadians(MathHelper.wrapDegrees(MathHelper.lerpAngleDegrees(delta,e.prevBodyYaw,e.bodyYaw)-facing(s)-180)));
        return MotionPose.blend(pose,jolt(s.b.n,s.since,(e.age+delta)/20f,face),jolted(s.b.n,s.since));
    }
    /** The pose blow {@code n} has them in {@code v} seconds after it, on a clock of their own ({@code time}); {@code face}: 1 facing the stand, -1 their back to it. */
    static MotionPose jolt(int n,float v,float time,float face){
        if(n==CUT)return face<-.2f?CrimsonErase.pierced(time):CrimsonPunch.flying(time);
        // shuddering with it at first
        float s=(float)Math.exp(-v/.12f),a=(float)Math.sin(time*61)*s,b=(float)Math.sin(time*53+1.3f)*s;int way=face<0?-1:1;
        var p=new MotionPose();
        switch(n){
            case 0->{
                if(face<-.2f)return CrimsonErase.pierced(time);
                // doubled up over the fist in their belly
                p.bob=2.2f;p.lean=1.6f;
                p.rot(BODY,40+3*a,3*b,0).rot(HEAD,26+4*b,4,2*a);
                p.rot(RIGHT_ARM,-66+6*a,10,14).rot(LEFT_ARM,-58-6*b,-10,-16);p.elbow[0]=-52;p.elbow[1]=-60;
                MotionClips.plant(p,0,-2.6f,1.4f,0,-8);MotionClips.plant(p,1,2.6f,-.4f,0,8);
            }
            case 1->{
                // the head whipped round by the hook, and the shoulders after it
                p.bob=1.4f;p.shift=1.4f*way;
                p.rot(BODY,-3+2*a,-24*way,13*way+2*b).rot(HEAD,-6+4*a,-46*way,24*way+5*b);
                p.rot(RIGHT_ARM,-28+6*a,0,34).rot(LEFT_ARM,14-6*b,0,-38);p.elbow[0]=-30;p.elbow[1]=-24;
                MotionClips.plant(p,0,-3.4f,-.8f,0,-14);MotionClips.plant(p,1,3.2f,1.8f,0,18);
            }
            case 2->{
                // driven down: the knees give, the head goes down between the shoulders
                p.bob=5.4f;p.lean=.8f*way;
                p.rot(BODY,34*way+4*a,4*b,-4).rot(HEAD,30*way+5*a,0,-5+3*b);
                p.rot(RIGHT_ARM,-6+7*a,0,26).rot(LEFT_ARM,-2-7*b,0,-24);p.elbow[0]=-26;p.elbow[1]=-34;
                MotionClips.plant(p,0,-3.4f,2.2f,0,-16);MotionClips.plant(p,1,3.4f,-1.6f,0,14);
            }
            default->{
                // the chin driven up: arched back off their feet
                p.rot(BODY,-24*way+3*a,3*b,3).rot(HEAD,-44*way+5*a,5,4*b);
                p.rot(RIGHT_ARM,38+8*a,0,58).rot(LEFT_ARM,30-8*b,0,-62);p.elbow[0]=-14;p.elbow[1]=-20;
                p.rot(RIGHT_LEG,14+5*b,0,9).rot(LEFT_LEG,-12+5*a,0,-7);p.knee[0]=34;p.knee[1]=22;
            }
        }
        return p;
    }
    /** How far each blow moves them (blocks: back from the stand, up, to its right) and turns them (degrees: tipped back, spun, rolled) at the most. */
    private static final float[][] KNOCKS={{.2f,0,0,-7,0,0},{.05f,0,.2f,2,-20,8},{.05f,0,0,-9,6,-3},{.16f,.42f,0,13,0,4}};
    /** How they are knocked about at this moment (null: not at all): the fifth throws them truly. */
    private static DiamondRushHits.Knock knock(Entity e,float delta){
        var s=e==null?null:struck(e.getId(),delta);if(s==null||s.b.n==CUT)return null;
        return knock(s.b.n,s.since,facing(s));
    }
    static DiamondRushHits.Knock knock(int n,float v,float yaw){
        float[] k=KNOCKS[n];float on=jolted(n,v),shudder=(float)(Math.exp(-v/.07)*Math.sin(v*95))*on;
        // (thrown up off the ground they come down again as anything does)
        float air=.5f,up=v<air?4*v/air*(1-v/air):0;
        return new DiamondRushHits.Knock(k[0]*on+.05f*shudder,k[1]*up,k[2]*on+.03f*shudder,k[3]*on+2.2f*shudder,k[4]*on,k[5]*on+1.6f*shudder,yaw);
    }
    /** How far {@code e} is drawn from where the game has them (null: no way): knocked about by the blows that keep them where they are. */
    public static Vec3d offset(Entity e,float delta){
        var k=HEAVIES.isEmpty()?null:knock(e,delta);if(k==null)return null;
        Vec3d f=Vec3d.fromPolar(0,k.yaw()),right=new Vec3d(-f.z,0,f.x);
        return f.multiply(k.back()).add(right.multiply(k.aside())).add(0,k.up(),0);
    }
    /** Turns whom it strikes as it knocks them about (after the renderer's turn to where they face, before they are drawn; DiamondRushHits.turn). */
    public static void turn(Entity e,float delta,float bodyYaw,MatrixStack m){
        var k=HEAVIES.isEmpty()?null:knock(e,delta);if(k==null)return;
        float face=MathHelper.wrapDegrees(bodyYaw-(k.yaw()+180));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(face));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(k.spin()));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(k.lean()));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(k.roll()));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-face));
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /** How hard this client's camera shakes for these now (degrees, 0 if none; KagenoCamera): its user's and whom a blow struck, as it lands on someone. */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null||HEAVIES.isEmpty())return 0;
        float most=0;
        for(var e:HEAVIES.entrySet()){
            var h=e.getValue();boolean mine=e.getKey().equals(mc.player.getUuid());float t=h.age(delta);
            for(var b:h.blows)if(b!=null&&!b.met.isEmpty()&&(mine||b.of(mc.player.getId())!=null))
                most=Math.max(most,SHAKES[b.n]*(b.guarded()?SHAKE_GUARDED:1)*DiamondRushHits.bump(t,b.at,b.n==CUT?.15f:SHAKE_TAU));
        }
        return most;
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    public static Heavy of(UUID id){return HEAVIES.get(id);}
    static Map<UUID,Heavy> all(){return HEAVIES;}
    /** Whether this player's stand is at its heavy blows as far as this client knows (StandRush.rushing says so of it too). */
    public static boolean striking(UUID id){var h=HEAVIES.get(id);return h!=null&&h.on();}
    /**
     * Whether its fists would knock away, from {@code e}, its user, what {@code by} does to them from where they stand, as far
     * as this client knows (KingCrimsonHeavy.bats' own numbers; not asked of a G or an H, which they do not): for a skill
     * whose own user's client goes by whom it struck before the server's word of it (Kageno's held T, whose dash runs to
     * them: KagenoCastClient.judge).
     */
    public static boolean bats(LivingEntity e,LivingEntity by){
        var h=HEAVIES.get(e.getUuid());return h!=null&&h.on()&&h.age(0)*20>=KingCrimsonRules.HEAVY_BATS&&faces(e,by);
    }
    /** Whether {@code by} stands afar and in front of {@code e}. */
    private static boolean faces(LivingEntity e,LivingEntity by){
        double dx=by.getX()-e.getX(),dz=by.getZ()-e.getZ();
        return KingCrimsonRules.heavyFar(dx,dz)&&KingCrimsonRules.heavyFront(dx,dz,e.getYaw());
    }
    /** What was knocked away is still out there, on its way back, for this long (seconds): it goes on ending where it was struck, the blows over or not. */
    private static final float STILL_OUT=1.4f;
    /**
     * Where something that {@code by} reaches out with from afar ends as it is drawn, {@code from} where it leaves them:
     * {@code to}, or, headed for one whose heavy blows knock it away ({@link #bats}) or just now did, where their fists
     * meet it. For what is drawn going out to someone (Stone Free's long arm and its thread, the Star Finger, Crazy
     * Diamond's blood): without it the harm is refused all the same, but an arm would be seen in their face.
     */
    public static Vec3d before(LivingEntity by,Vec3d from,Vec3d to){
        var mc=MinecraftClient.getInstance();if(by==null||mc==null||mc.world==null||HEAVIES.isEmpty())return to;
        double least=1;float delta=mc.getTickDelta();
        for(var en:HEAVIES.entrySet()){
            var h=en.getValue();var e=mc.world.getPlayerByUuid(en.getKey());if(e==null||e==by)continue;
            float t=h.age(delta);boolean on=h.on()&&faces(e,by);if(on)h.warded=t;
            float k=batted(h,e,by)?1:stops(t,on,h.warded);if(k<=0)continue;
            Vec3d at=e.getLerpedPos(delta);
            double s=KingCrimsonRules.heavyStops(from.x-at.x,from.z-at.z,to.x-from.x,to.z-from.z);
            if(!Double.isNaN(s))least=Math.min(least,1+(s-1)*k);
        }
        return least<1?from.lerp(to,least):to;
    }
    /**
     * How far (0 to 1) what comes at them is drawn stopped at the fists, {@code t} seconds into the blows, {@code warded} when
     * they last were on: all the way from the tick they knock things away, in and out over a moment (the blows begun or over
     * while an arm is on its way: its fist is not moved in one frame).
     */
    static float stops(float t,boolean on,float warded){
        float from=KingCrimsonRules.HEAVY_BATS/20f;
        return on?smooth((t-from+STOPS_IN)/STOPS_IN):1-smooth((t-warded)/STOPS_IN);
    }
    private static final float STOPS_IN=.1f;
    /** Whether something come from where {@code by} is was knocked away from {@code e} a moment ago. */
    private static boolean batted(Heavy h,LivingEntity e,LivingEntity by){
        float t=h.age(0),from=(float)Math.toDegrees(Math.atan2(-(by.getX()-e.getX()),by.getZ()-e.getZ()));
        for(var b:h.bats)if(t-b.at<STILL_OUT&&Math.abs(MathHelper.wrapDegrees(b.yaw-from))<12)return true;
        return false;
    }
    /** Seconds since time was erased out of its last blow (its aura's clock breaks with it), KingCrimsonLook.NEVER: not yet, or stopped. */
    static float since(Heavy h,float delta){float t=h.age(delta);return h.cut()&&t>=h.cutAt&&!h.isStopped()?t-h.cutAt:KingCrimsonLook.NEVER;}
    /** The world tick this player's E is ready again (0 if it was not used). */
    public static long ready(UUID id){return RESTS_UNTIL.getOrDefault(id,0L);}
    /** This player's stand is not King Crimson: its cooldown is gone, as the server forgets it. */
    public static void forget(UUID id){RESTS_UNTIL.remove(id);}
    /** Whether the server takes King Crimson's E (KingCrimsonHeavy.ENGINE) through the engine's input. */
    static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(KingCrimsonHeavy.ENGINE);}
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&engine();}
    /** For the checks: this player's as "age,last blow landed (0: none),whom it met first,what it did to them,cut,let go,stopped", or null. */
    public static String describe(UUID id,float delta){
        var h=HEAVIES.get(id);if(h==null)return null;
        var b=h.landed(h.age(delta)+1);var m=b==null||b.met.isEmpty()?null:b.met.get(0);
        return String.format(java.util.Locale.ROOT,"%.2f,%d,%d,%d,%d,%.2f,%d",h.age(delta),b==null?0:b.n+1,m==null?-1:m.id,m==null?0:m.did,h.cut()?1:0,Float.isNaN(h.let)?-1:h.let,h.isStopped()?1:0);
    }
    /** For the checks: how it is predicted here, and its prediction's counters. */
    public static String predictedDescribe(UUID id){
        var h=HEAVIES.get(id);
        return (h==null?"none":String.format(java.util.Locale.ROOT,h.here?(h.serverStart!=Long.MIN_VALUE?"bound@%.2f":"here@%.2f"):"word@%.2f",h.age(0)))+"["+GoldCasts.counters(PREDICTION)+"]";
    }
    /** For the checks: how many things it has knocked away that still show, and where the last was. */
    public static String batsDescribe(UUID id){
        var h=HEAVIES.get(id);if(h==null||h.bats.isEmpty())return "none";
        var b=h.bats.get(h.bats.size()-1);return String.format(java.util.Locale.ROOT,"%d %.2f,%.2f,%.2f@%.2f",h.bats.size(),b.place.x,b.place.y,b.place.z,b.at);
    }

    // ───────────────────────────── E ─────────────────────────────

    /** E for King Crimson's user on the map: held, its fists come down one after another; let go, they stop. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();
        if(key!=GLFW.GLFW_KEY_E||mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){
            if(!heldE)return false;
            letGo(mc);return true;
        }
        if(heldE)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.kingCrimson(mc.player))return false;
        heldE=true;
        if(!CombatClient.combatInput()||!CrimsonPresence.out(mc.player)||!engine()||mc.world==null)return true;
        changed(mc);
        // in the time they erased it is on their own screen alone: nothing is sent
        if(CrimsonClone.localAway()){apart(mc);return true;}
        // the server judges it by the way they face as it takes the key: it is told that way first
        BotandCamera.prepareInteraction();
        mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
        EngineClient.skill(PREDICTION,SkillKeys.E,0,null,predict(mc));
        return true;
    }
    /** E comes up: what is drawn here stops at once (but for a blow on its way in), and the server is told. */
    private static void letGo(MinecraftClient mc){
        heldE=false;if(mc.player==null)return;
        var h=HEAVIES.get(mc.player.getUuid());
        if(h!=null&&(h.here||h.apart)&&Float.isNaN(h.let)&&!h.isStopped()&&Float.isNaN(h.overAt)){
            h.heard=Math.max(0,h.age(0));
            h.let=h.here&&mc.world!=null?held(mc.world.getTime(),h.pressedAt,h.serverStart,h.gone)/20f:h.heard;
        }
        if((h==null||!h.apart)&&engine())EngineClient.skillUp(PREDICTION,SkillKeys.E);
    }
    /**
     * (2.244.0) For how many ticks E was held, let go of at {@code now} on this client's clock, as the server counts them
     * (KingCrimsonHeavy.letGo): from the press as it was told of, or from when the server began it ({@code began}, MIN_VALUE:
     * not told yet) if that is earlier. Counted by its own drawn age, a tick off where the two clocks were, the blow on its
     * way in was let go here and thrown there: the stand turned back and came in again, and a basic attack held began in between.
     */
    static long held(long now,long pressed,long began,long gone){return Math.max(0,now-(began==Long.MIN_VALUE?pressed:Math.min(pressed,began))+gone);}
    /** E in the time they erased (CrimsonClone; user: "공격해도 주먹이나 스킬이 적을 관통해서 데미지가 안 들어감"): thrown on their own screen alone, through whoever is there, no cooldown spent. */
    private static void apart(MinecraftClient mc){
        var p=mc.player;long now=mc.world.getTime();UUID id=p.getUuid();
        if(!CrimsonPunch.free(mc)||now<ready(id))return;
        BotandCamera.prepareInteraction();CrimsonCombo.yieldTo(now);
        var h=new Heavy(now,0,StandRush.ticks,MathHelper.wrapDegrees(p.getYaw()),(int)(now*31+id.getLeastSignificantBits()));h.apart=true;
        var old=HEAVIES.put(id,h);if(old!=null)silence(old);
    }
    /** They are out of the time they erased: what is thrown in it stops where it is. */
    static void apartOver(){
        var mc=MinecraftClient.getInstance();var h=mc.player==null?null:HEAVIES.get(mc.player.getUuid());
        if(h!=null&&h.apart&&!h.isStopped()&&h.age(0)<h.end()){h.stopped=Math.max(0,h.age(0));silence(h);}
    }
    /** E pressed here: it begins at once if it may (the cooldown's edge left to the server). What it did. */
    private static int predict(MinecraftClient mc){
        var p=mc.player;long now=mc.world.getTime();UUID id=p.getUuid();
        int did=PREDICTION.press(now,CrimsonPunch.free(mc),GoldCasts.ready(ready(id)));
        if(GoldCasts.started(did)){
            CrimsonCombo.yields();
            var h=new Heavy(now,0,StandRush.ticks,MathHelper.wrapDegrees(p.getYaw()),(int)(now*31+id.getLeastSignificantBits()));
            h.here=true;h.pressedAt=now;
            var old=HEAVIES.put(id,h);if(old!=null)silence(old);
            begun(id,h);aims(mc,id,h,p);
        }
        return did;
    }
    /** An E predicted here that the server never began (CastPrediction: {@code start} its press's tick here): it stops short. */
    private static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var h=HEAVIES.get(mc.player.getUuid());
        if(h==null||!h.here||h.pressedAt!=start||h.serverStart!=Long.MIN_VALUE)return;
        if(!h.isStopped())h.stopped=Math.max(0,h.age(0));
        silence(h);
    }
}
