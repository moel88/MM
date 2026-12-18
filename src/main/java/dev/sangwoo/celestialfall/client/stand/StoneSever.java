package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.training.TrainingDummyEntity;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import dev.sangwoo.celestialfall.stand.StoneFreeSever;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import static dev.sangwoo.celestialfall.combat.MotionPose.*;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;

/**
 * Stone Free's T on the client, its severing thread (2.205.0; the server's StoneFreeSever judges it, and StoneFreeRules
 * has the user's words and what was asked and answered): "T스킬 실을 날려서 적을 맞추면 묶고 팔이나 다리를 절단후 출혈 데미지
 * 5초 절단당한 상대는 다리가 절단당했으면 이속이 30%느려지고 팔이 절단 당했으면 공격력이 30% 감소해 절단당한 부위는 10초뒤에
 * 돌아와 이것도 고퀄리티로 만들어줘". The key begins it here at once (the combat engine's prediction, as its R), everyone's
 * are drawn from the server's word, and all of it is a function of the cast's own clock and of the severed one's (no step
 * of it is counted in frames or ticks):
 * <ul>
 * <li>T let go within {@link StoneFreeRules#T_HOLD} ticks is the tap (an arm), T held that long the hold (a leg), as Y's
 * two;</li>
 * <li>the stand comes to its user's right front, winds its right hand back and throws it out ({@code sever_cast}): a
 * single thread flies from its fingers, level, to the first one in its way, rippling as it runs out;</li>
 * <li>caught, it goes taut and winds round them (their arms pinned to their sides, or their legs bound together) and a
 * noose of it draws tight on the joint; a second later the stand snatches its hand back ({@code sever_pull}) and the
 * limb is off: the coils spring away, the thread whips home;</li>
 * <li>the part that is off is not drawn on them (below the elbow or the knee on a body with joints: a player, a boss,
 * the dummy; a whole arm or leg on the game's own two-legged mobs; nothing is taken off a body of another shape), it
 * lies where it fell (StoneSeverRender), the stump bleeds for five seconds (StoneSeverFx), and ten seconds after the cut
 * it is back with a pop (2.206.0, user request: "적은 왜 실로 돌아오는데 그냥 뿅 하고 다시 생기게": no thread fetches it;
 * the piece on the floor is gone and the limb is on the body at once, springing out of the stump, {@link #pop});</li>
 * <li>(2.206.0, the same request: "소리는 너가 새로 만들어 걍 어디서 다운로드 받아서") its sounds are its own, cut from
 * recordings that were downloaded: the thread thrown, its coils, the cut, each second of the bleeding, the pop.</li>
 * </ul>
 * The thread and the pieces are drawn by StoneSeverRender, the light and the blood by StoneSeverFx.
 */
public final class StoneSever {
    private StoneSever(){}

    // ───────────────────────────── the cast's clock (seconds) ─────────────────────────────

    /** Its thread leaves the stand's fingers. */
    static final float THROW=.14f;
    /** Its thread reaches the one in its way (the server's SEVER_CONTACT). */
    static final float CONTACT=StoneFreeRules.SEVER_CONTACT/20f;
    /** Caught until cut (SEVER_BIND). */
    static final float BIND=StoneFreeRules.SEVER_BIND/20f;
    /** Cut until the cast is over (SEVER_REEL): the thread comes home. */
    static final float REEL=StoneFreeRules.SEVER_REEL/20f;
    /** A cast that catches and cuts (SEVER_LENGTH). */
    static final float LENGTH=StoneFreeRules.SEVER_LENGTH/20f;
    /** A cast that meets no one (SEVER_MISSED). */
    static final float MISSED=StoneFreeRules.SEVER_MISSED/20f;
    /** The thread hangs this long at its end before it starts home. */
    static final float HANG=.07f;
    /**
     * With no one foreseen in its way and the server's word not yet come, it hangs this much longer at its reach: if the
     * server did catch someone (they stepped into its way), the word comes to a thread still out, not to one already
     * on its way home.
     */
    static final float WAIT=.2f;
    /** A snapped thread is home in this long. */
    static final float SNAP=.3f;
    /** The coils take this long to run round the body, and this long to spring off it. */
    static final float WRAP=.36f,LOOSE=.28f;
    /** The stand snatches its hand back this long before the cut, and holds it there this long after. */
    static final float SNATCH=.07f,HELD=.26f;
    /** The stances come over the pose it had in this long; after the cast it lingers and goes back (as its R). */
    static final float TAKE=.1f,LINGER=.1f,RETURN=.4f;
    /** Where it stands through the cast: this far from its user, this many degrees to the right of the way they face (their own line to the one in the way stays clear). */
    static final float OUT=1.25f,SIDE=46;
    /** How much it floats lower than beside its user (as its rush and its R). */
    static final float RAISE=StoneRush.RAISE;
    /** How many times the thread winds round the one it has caught. */
    static final float TURNS=4.5f;
    /** How hard the camera is shaken as the limb comes off (degrees), and how long the shake rings. */
    static final float SHAKE=1.7f,SHAKE_TAU=.16f;
    /**
     * Its sounds (2.206.0, user request: "소리는 너가 새로 만들어 걍 어디서 다운로드 받아서"): its own, cut from recordings
     * that were downloaded (tools/stand/make_stone_t_sounds.py; third_party/stone-free-t-sounds/SOURCES.md), none of them
     * another skill's. How loud each is: the thread thrown, wound round the one it caught, the limb coming off, a second
     * of the bleeding, and the part popping back.
     */
    static final float THROW_VOLUME=.9f,BIND_VOLUME=.85f,CUT_VOLUME=1,BLEED_VOLUME=.8f,RETURN_VOLUME=.9f;
    static final String THROW_SOUND="stone_free_sever_throw",BIND_SOUND="stone_free_sever_bind",CUT_SOUND="stone_free_sever_cut",BLEED_SOUND="stone_free_sever_bleed",RETURN_SOUND="stone_free_sever_return";
    /** The thrown thread's snap is this far into its sound (seconds): the sound begins that long before the thread leaves the fingers. */
    static final float THROW_LEAD=.04f;
    /** The thread's snap and hiss as it leaves the hand (the rest are played as the server's word of them comes). */
    static final GoldSounds.Cue[] SOUND={new GoldSounds.Cue(THROW-THROW_LEAD,THROW_SOUND,THROW_VOLUME)};

    // ───────────────────────────── a cast ─────────────────────────────

    /** One cast of the thread, as this client has it. */
    static final class Cast {
        final long start,serverAge,received;final float yaw;final boolean held;final int seed;
        /** How far ahead of its user the first one in the way stood as it began (NaN: no one). */
        float aim;
        /** Whom it flies at, and then has (their id here; -1: no one). */
        int target=-1;
        /** When it caught them, cut, met no one, or snapped (seconds on its clock; NaN: not yet). */
        float caughtAt=Float.NaN,cutAt=Float.NaN,missedAt=Float.NaN,snappedAt=Float.NaN;
        /** The part it takes (StoneFreeRules.ARM or LEG: what was asked until the server says; a guard makes it the arm) and why it snapped. */
        int part,why=-1;
        /** When a guard turned it from the leg asked to the arm, as it was learned here (seconds on its clock; NaN: it takes what was asked): its end and coils go up from there over {@link #TURN}, never in one frame however late the server's word comes. */
        float turnedAt=Float.NaN;
        void take(int now){now=now==StoneFreeRules.LEG?StoneFreeRules.LEG:StoneFreeRules.ARM;if(now!=part){turnedAt=age(0);part=now;}}
        long ready;
        /** Begun here ahead of the server's word (the engine's prediction): the tick of its key here, the server's start once told, and the cooldown as it was. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        final GoldSounds.Run sound=new GoldSounds.Run(SOUND);
        /** The sound of its coils on the one it caught (null: none, or out of hearing): hushed if the thread snaps or the cast is thrown over. */
        GoldSounds.Sound bound;
        void hush(){if(bound!=null){bound.fade();bound=null;}}
        /** This frame, in the world: the stand's fingers, where the thread's end is, and the frame they were found in. */
        Vec3d hand,tip;long frame=-1;
        /** The one it has, as they were last seen: where the first coil lies on them, the joint the noose is on, and whether these are this frame's. */
        Vec3d anchor,joint;long seen=-1;
        Cast(long start,long serverAge,long received,float yaw,boolean held,float aim,int seed){
            this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.held=held;this.aim=aim;this.seed=seed;
            part=held?StoneFreeRules.LEG:StoneFreeRules.ARM;
        }
        boolean is(long s){return start==s||serverStart==s;}
        /** Seconds since it began, at this frame. */
        float age(float delta){return (serverAge+StandRush.ticks-received+MathHelper.clamp(delta,0,1))/20f;}
        boolean caught(){return !Float.isNaN(caughtAt);}
        boolean cut(){return !Float.isNaN(cutAt);}
        boolean snapped(){return !Float.isNaN(snappedAt);}
        /** When its thread starts home (seconds): snapped, at once; cut, after a moment's hang; no one met, after a moment at its full reach. */
        float backAt(){return StoneSever.backAt(caughtAt,cutAt,missedAt,snappedAt,aim);}
        /** How long its thread takes to come home. */
        float backFor(){return StoneSever.backFor(caughtAt,cutAt,missedAt,snappedAt,aim);}
        /** When the cast is over: its thread home. */
        float end(){return backAt()+backFor();}
        /**
         * The moment its hand is snatched back for (the cut): the server's second after the catch, or the cut itself if
         * its word came sooner than that. A cut told later than the second does not take the hand back out to snatch it
         * again: it was snatched on the beat.
         */
        float snatchAt(){return cut()?Math.min(cutAt,caughtAt+BIND):caughtAt+BIND;}
    }

    static float backAt(float caughtAt,float cutAt,float missedAt,float snappedAt,float aim){
        if(!Float.isNaN(snappedAt))return snappedAt;
        if(!Float.isNaN(cutAt))return cutAt+HANG;
        if(!Float.isNaN(missedAt))return Math.max(missedAt,CONTACT)+HANG;
        if(!Float.isNaN(caughtAt))return caughtAt+BIND+HANG;
        // not told yet: no one in its way here, it comes back as a miss does (after waiting a moment for the word); someone, it is taken to catch them as it arrives
        return Float.isNaN(aim)?CONTACT+HANG+WAIT:CONTACT+BIND+HANG;
    }
    static float backFor(float caughtAt,float cutAt,float missedAt,float snappedAt,float aim){
        if(!Float.isNaN(snappedAt))return SNAP;
        if(!Float.isNaN(cutAt)||!Float.isNaN(caughtAt))return REEL-HANG;
        if(!Float.isNaN(missedAt)||Float.isNaN(aim))return MISSED-CONTACT-HANG;
        return REEL-HANG;
    }

    private static final Map<UUID,Cast> CASTS=new HashMap<>();
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("stone_free_sever",StoneSever::undo));
    private static Object world;
    private static boolean heldT,asked;private static long downAt;
    private static long frames;

    // ───────────────────────────── one with a part off ─────────────────────────────

    /** No time (the server's own is as far back; anything this far back is none). */
    static final long NONE=Long.MIN_VALUE/8;
    /**
     * (2.206.0, user request: "적은 왜 실로 돌아오는데 그냥 뿅 하고 다시 생기게") A part that is off comes back with a pop: no
     * thread fetches its piece. At its time the piece lying on the floor is gone, and the limb is there on the body at
     * once, springing out of the stump over {@code POP} seconds: from {@code POP_FROM} of its size, a little over it
     * ({@code POP_OVER}) by {@code POP_PEAK} of that time, and its own size after.
     */
    static final float POP=.22f,POP_FROM=.3f,POP_OVER=1.2f,POP_PEAK=.4f;
    /** How big a part is drawn {@code back} seconds after it came back (1: as it is; before it is back, and once it has settled). */
    static float pop(float back){
        if(!(back>=0)||back>=POP)return 1;
        float x=back/POP;
        if(x<POP_PEAK){float u=1-x/POP_PEAK;return POP_FROM+(POP_OVER-POP_FROM)*(1-u*u*u);}
        float u=(x-POP_PEAK)/(1-POP_PEAK);
        return 1+(POP_OVER-1)*(1-u*u*(3-2*u));
    }
    /** Whether a part's coming back is heard now: it was off, its time is up, its owner is still there, and it has not been heard yet. */
    static boolean pops(double now,long since,long until,boolean ended,boolean heard){
        return !heard&&!ended&&since>NONE&&until>NONE&&now>=until;
    }
    /** The pitch of the {@code beat}th second of the bleeding: no two in a row quite alike. */
    static float bleedPitch(int beat){return .96f+.04f*Math.floorMod(beat*2,5)/2f;}
    /** A piece whose owner is gone or dead fades in this long. */
    static final float FADE=.4f;

    /** Where a stump is, as the body was posed the last time it was drawn. */
    static final class Stump {
        /** The middle of the cut on the body, the middle of the piece were it still on, and the frame they were found in. */
        Vec3d joint,centre;long frame=-1;
        /** How the limb above the cut and the piece below it are turned in the world, and how big the body is drawn. */
        final Quaternionf upper=new Quaternionf(),lower=new Quaternionf();float scale=1;
        /** Whether the whole limb is the piece (a body with no joint in it). */
        boolean whole;
        /** How far across the limb is and how long the piece (model pixels), and where the piece's middle lies in its own part (to its side and down it). */
        float across=4,length=6,aside,middle=3;
    }
    /** A part that is off, lying where it fell. */
    static final class Piece {
        final int part;final boolean whole;
        /** When it came off (the server's tick), where its middle was, how it was turned and how big it is. */
        final long since;final Vec3d from;final Quaternionf turn;final float scale,across,length,aside,middle;
        /** Its flight and its tumble: it turns over {@code spins} times about {@code axis} and comes to lie flat ({@code flat}). */
        final FxToss toss;final Vector3f axis;final float spins;final Quaternionf flat;final double floor;
        final int seed;
        Piece(int part,boolean whole,long since,Vec3d from,Quaternionf turn,float scale,float across,float length,float aside,float middle,Vec3d velocity,double floor,int seed){
            this.part=part;this.whole=whole;this.since=since;this.from=from;this.turn=new Quaternionf(turn);this.scale=scale;this.across=across;this.length=length;this.aside=aside;this.middle=middle;this.floor=floor;this.seed=seed;
            // it lies on its side: its middle half its thickness over the floor
            double rest=floor+across*.5/16*scale;
            toss=FxToss.over(from,velocity,.5,17,Math.min(rest,from.y),.3,.55);
            var flight=new Vector3f((float)velocity.x,0,(float)velocity.z);
            if(flight.lengthSquared()<1e-6f)flight.set(1,0,0);
            flight.normalize();
            // it tumbles end over end, about the level line square to its flight
            axis=new Vector3f(flight.z,0,-flight.x);
            spins=1+(hash(seed,3)>.5f?1:0);
            // laid flat: its length level, the way it was already leaning (or along its flight if it stood upright)
            var along=this.turn.transform(new Vector3f(0,1,0));
            var level=new Vector3f(along.x,0,along.z);
            if(level.lengthSquared()<.02f)level.set(flight);
            level.normalize();
            flat=new Quaternionf().rotationTo(along,level);
            // and rolled about its length to the nearest of its four sides: it lies on a side, not on an edge
            var across0=new Quaternionf(flat).mul(this.turn).transform(new Vector3f(1,0,0));
            var out=new Vector3f(level).cross(new Vector3f(0,1,0));
            double lean=Math.atan2(across0.dot(out),across0.y),square=Math.round(lean/(Math.PI/2))*(Math.PI/2)-lean;
            var a=new Quaternionf().rotationAxis((float)square,level).mul(flat,new Quaternionf());
            var b=new Quaternionf().rotationAxis((float)-square,level).mul(flat,new Quaternionf());
            flat.set(edge(a,this.turn)<=edge(b,this.turn)?a:b);
        }
    }
    /** How far from lying on a side a piece turned by {@code flat} is (0: one of its sides is level). */
    private static float edge(Quaternionf flat,Quaternionf turn){
        float y=Math.abs(new Quaternionf(flat).mul(turn).transform(new Vector3f(1,0,0)).y);
        return Math.min(y,1-y);
    }
    /** One with a part off, as the server tells it (StoneFreeSever's STATE). */
    static final class Severed {
        final int id;
        /** The server's clock less this client's own count of ticks, as its word came. */
        long offset;
        /** Since when and until when each part is off (the server's ticks; [ARM], [LEG]), and they bleed. */
        final long[] since={NONE,NONE},until={NONE,NONE};long bleedSince=NONE,bleedUntil=NONE;
        /** The way the cut was made (the caster's yaw) and who made it (their id here; -1 unknown). */
        float yaw;int by=-1;
        final Piece[] pieces=new Piece[2];final Stump[] stumps={new Stump(),new Stump()};
        /** When its bleeding was sewn shut and when it was over (died, gone: its pieces fade), on its own clock (NaN: not). */
        double staunchedAt=Double.NaN,endedAt=Double.NaN;
        /** The last second of bleeding whose drops were heard. */
        int beat;
        /** Whether each part's coming back has been heard ([ARM], [LEG]). */
        final boolean[] popped=new boolean[2];
        /** Where the owner was last seen (for one no longer here). */
        Vec3d last;
        Severed(int id,long offset){this.id=id;this.offset=offset;}
        /** The server's clock now (ticks, this frame). */
        double now(float delta){return StandRush.ticks+offset+MathHelper.clamp(delta,0,1);}
        boolean ended(){return !Double.isNaN(endedAt);}
        /** Whether {@code part} is off now. */
        boolean off(int part,float delta){double n=now(delta);return !ended()&&since[part]>NONE&&n>=since[part]&&n<until[part];}
        /** How big {@code part} is drawn just now: it springs out of the stump as it comes back ({@link StoneSever#pop}; 1: as it is). */
        float pop(int part,float delta){return ended()||since[part]<=NONE||until[part]<=NONE?1:StoneSever.pop((float)((now(delta)-until[part])/20));}
        /** Whether it bleeds now. */
        boolean bleeds(float delta){double n=now(delta);return !ended()&&bleedSince>NONE&&n>=bleedSince&&n<bleedUntil;}
        /** Whether anything of it is left to show. */
        boolean over(){
            double n=now(0);
            if(ended())return n>endedAt+FADE*20+2;
            return n>Math.max(Math.max(until[0],until[1]),bleedUntil)+40;
        }
    }
    private static final Map<Integer,Severed> SEVERED=new HashMap<>();
    /** The parts of models this has hidden (a child of a limb stays hidden until it is shown again: only what this hid is shown again by it). */
    private static final Set<ModelPart> HIDDEN=Collections.newSetFromMap(new IdentityHashMap<>());
    /** The parts of models this draws bigger or smaller just now (a part popping back: only what this sized is put back to its own size by it). */
    private static final Set<ModelPart> SIZED=Collections.newSetFromMap(new IdentityHashMap<>());

    // ───────────────────────────── the server's word ─────────────────────────────

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StoneFreeSever.EVENT,(mc,handler,b,response)->{
            int type=b.readByte();UUID id=b.readUuid();Identifier dimension=b.readIdentifier();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat();boolean held=b.readBoolean();
            long end=b.readLong(),ready=b.readLong();int other=b.readInt();long caught=b.readLong();int part=b.readByte(),why=b.readByte();float aim=b.readFloat();
            if(!Float.isFinite(yaw))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                event(mc,type,id,start,serverNow,yaw,held,ready,other,part,why,aim);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(StoneFreeSever.STATE,(mc,handler,b,response)->{
            int kind=b.readByte();Identifier dimension=b.readIdentifier();int entity=b.readInt(),part=b.readByte();long serverNow=b.readLong();
            long[] times=new long[6];for(int i=0;i<6;i++)times[i]=b.readLong();
            float yaw=b.readFloat();int by=b.readInt();
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                state(mc,kind,entity,part,serverNow,times,Float.isFinite(yaw)?yaw:0,by);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear(mc);world=null;}));
        ClientTickEvents.END_CLIENT_TICK.register(StoneSever::tick);
    }
    private static void clear(MinecraftClient mc){
        for(var c:CASTS.values()){c.sound.stop(mc);if(c.bound!=null){mc.getSoundManager().stop(c.bound);c.bound=null;}}
        CASTS.clear();SEVERED.clear();PREDICTION.clear();StoneSeverFx.clear();
        for(var part:HIDDEN)part.visible=true;
        HIDDEN.clear();
        for(var part:SIZED)part.xScale=part.yScale=part.zScale=1;
        SIZED.clear();
        heldT=asked=false;
    }
    private static void changed(MinecraftClient mc){
        if(world==mc.world)return;
        clear(mc);world=mc.world;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null)return;
        changed(mc);
        // T held long enough is the hold: it is asked for at once, without waiting for the key to come up
        if(heldT&&!asked&&StandRush.ticks-downAt>=StoneFreeRules.T_HOLD){asked=true;if(mc.player!=null&&mc.currentScreen==null&&usable(mc))send(mc,true);}
        if(heldT&&(mc.player==null||mc.currentScreen!=null))heldT=asked=false;
        if(mc.isPaused())return;
        for(var entry:CASTS.entrySet()){
            UUID id=entry.getKey();var c=entry.getValue();float t=c.age(0);
            var user=mc.world.getPlayerByUuid(id);
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(id)||mc.player.getId()==c.target);
            c.sound.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos(),c.anchor));
        }
        for(var it=SEVERED.values().iterator();it.hasNext();){
            var s=it.next();
            if(s.over()){it.remove();continue;}
            var e=mc.world.getEntityById(s.id);
            if(e!=null)s.last=e.getPos();
            // its owner gone from this world without a word (out of sight): what is left of it fades
            if(e==null&&!s.ended()&&s.last!=null)s.endedAt=s.now(0);
            if(e instanceof LivingEntity l&&bleedBeat(s)>s.beat){
                // each second of bleeding, its spurt and drops are heard (quietly; the harm itself is the server's)
                s.beat=bleedBeat(s);
                boolean ours=mc.player!=null&&(mc.player.getId()==s.id||mc.player.getId()==s.by);
                GoldSounds.play(mc,BLEED_SOUND,BLEED_VOLUME*GoldSounds.volume(mc,ours,l.getPos()),bleedPitch(s.beat));
            }
            for(int p=0;p<2;p++){
                if(!pops(s.now(0),s.since[p],s.until[p],s.ended(),s.popped[p]))continue;
                // the part is back: its pop (once; nothing is heard of one whose owner is dead or gone)
                s.popped[p]=true;
                if(!(e instanceof LivingEntity l)||!l.isAlive())continue;
                boolean ours=mc.player!=null&&(mc.player.getId()==s.id||mc.player.getId()==s.by);
                GoldSounds.play(mc,RETURN_SOUND,RETURN_VOLUME*GoldSounds.volume(mc,ours,l.getPos()),1);
            }
        }
        StoneSeverFx.tick(mc);
    }

    /** How many of its seconds of bleeding have come by now: the last one comes on the tick the bleeding is over (the
     * server's last harm is on that tick: {@code StoneFreeSever}'s bleeding lasts to its end's tick), so its drops are
     * heard as the others' are. None is counted once it was sewn shut or is over (nothing more is heard of it). */
    static int bleedBeat(Severed s){return bleedBeat(s.now(0),s.bleedSince,s.bleedUntil,s.ended()||!Double.isNaN(s.staunchedAt));}
    static int bleedBeat(double now,long since,long until,boolean stopped){
        if(stopped||since<=NONE||until<=NONE||now<since)return 0;
        return (int)Math.floor((Math.min(now,until)-since)/StoneFreeRules.BLEED_EVERY);
    }

    private static void event(MinecraftClient mc,int type,UUID id,long start,long serverNow,float yaw,boolean held,long ready,int other,int part,int why,float aim){
        var c=CASTS.get(id);
        if(type==StoneFreeSever.CAST){
            if(own(mc,id)){
                long here=PREDICTION.began(start,mc.world.getTime());
                if(here==CastPrediction.NONE){PREDICTION.took(start,mc.world.getTime());c=CASTS.get(id);}
                else if(c!=null&&c.here&&c.pressedAt==here){
                    // the one drawn here since the key: it is the server's now (its clock stays this client's own)
                    c.serverStart=start;c.ready=ready;
                    if(Float.isNaN(aim)){c.aim=Float.NaN;c.target=-1;}
                    return;
                }
            }
            if(c!=null){c.sound.cut();c.hush();}
            c=new Cast(start,serverNow-start,StandRush.ticks,yaw,held,aim,(int)(start*31+id.getLeastSignificantBits()));
            c.ready=ready;
            if(!Float.isNaN(aim)){var first=first(mc,mc.world.getPlayerByUuid(id),yaw);c.target=first==null?-1:first.getId();}
            CASTS.put(id,c);
            return;
        }
        if(c==null||!c.is(start))return;
        c.ready=ready;
        float at=GoldCasts.when(c.here,serverNow,start,c.age(0));
        var user=mc.world.getPlayerByUuid(id);
        boolean ours=mc.player!=null&&(mc.player.getUuid().equals(id)||mc.player.getId()==other);
        switch(type){
            case StoneFreeSever.CAUGHT->{
                // the coils run round them and are drawn tight, until the cut (heard once, as the catch is first told)
                if(!c.caught()&&!c.snapped()){
                    var caught=mc.world.getEntityById(other);
                    c.bound=GoldSounds.play(mc,BIND_SOUND,BIND_VOLUME*GoldSounds.volume(mc,ours,user==null?null:user.getPos(),caught==null?null:caught.getPos()),1);
                }
                c.caughtAt=at;c.target=other;c.take(part);c.missedAt=Float.NaN;
            }
            case StoneFreeSever.MISSED->{if(!c.caught())c.missedAt=at;}
            case StoneFreeSever.CUT->{
                if(!c.caught())c.caughtAt=Math.max(0,at-BIND);
                c.cutAt=at;c.target=other;c.take(part);
                // the limb comes off: the taut thread drawn through it, and the wet of it
                GoldSounds.play(mc,CUT_SOUND,CUT_VOLUME*GoldSounds.volume(mc,ours,user==null?null:user.getPos(),c.anchor),1);
            }
            case StoneFreeSever.SNAPPED->{if(!c.snapped()&&!c.cut()){c.snappedAt=at;c.why=why;c.hush();}}
            default->{}
        }
    }

    private static void state(MinecraftClient mc,int kind,int entity,int part,long serverNow,long[] times,float yaw,int by){
        var s=SEVERED.get(entity);
        long offset=serverNow-StandRush.ticks;
        if(kind==StoneFreeSever.ENDED){if(s!=null&&!s.ended())s.endedAt=s.now(0);return;}
        if(s==null||s.ended()){
            if(kind==StoneFreeSever.RETURNED||kind==StoneFreeSever.STAUNCHED)return;
            s=new Severed(entity,offset);SEVERED.put(entity,s);
            // (the stumps found while the thread was on them go with it: the piece starts where the limb was)
            var found=WATCHED.remove(entity);
            if(found!=null){s.stumps[0]=found[0];s.stumps[1]=found[1];}
        }else if(Math.abs(offset-s.offset)>2)s.offset=offset;
        double now=s.now(0);
        if(kind==StoneFreeSever.RETURNED){
            // (its own clock brings the part back at its time: the server's word only makes sure of it)
            int p=part==StoneFreeRules.LEG?1:0;
            if(s.until[p]>now)s.until[p]=(long)Math.floor(now);
            return;
        }
        if(kind==StoneFreeSever.STAUNCHED){
            if(s.bleedSince>NONE&&s.bleedUntil>now){s.bleedUntil=(long)Math.floor(now);s.staunchedAt=now;}
            return;
        }
        s.yaw=yaw;if(by>=0)s.by=by;
        var e=mc.world.getEntityById(entity) instanceof LivingEntity l?l:null;
        for(int p=0;p<2;p++){
            long since=times[p*2],until=times[p*2+1];
            if(since<=NONE||until<=NONE){if(s.until[p]>now)s.until[p]=(long)Math.floor(now);continue;}
            boolean was=s.since[p]>NONE&&now<s.until[p];
            s.since[p]=was?Math.min(s.since[p],since):since;s.until[p]=until;
            // (off again: its coming back is to be heard again)
            s.popped[p]=false;
            // a piece for a part newly off (one already off and cut again only stays off longer: its piece lies where it is)
            if(!was&&e!=null)s.pieces[p]=piece(mc,s,e,p,since);
        }
        long bleedSince=times[4],bleedUntil=times[5];
        if(bleedSince>NONE&&bleedUntil>NONE){
            if(bleedSince!=s.bleedSince){s.beat=(int)Math.max(0,Math.floor((now-bleedSince)/StoneFreeRules.BLEED_EVERY));s.staunchedAt=Double.NaN;}
            s.bleedSince=bleedSince;s.bleedUntil=bleedUntil;
        }else if(s.bleedUntil>now)s.bleedUntil=(long)Math.floor(now);
        if(kind==StoneFreeSever.SEVERED&&e!=null)StoneSeverFx.cut(mc,s,e,part==StoneFreeRules.LEG?1:0);
    }

    // ───────────────────────────── the key ─────────────────────────────

    /** T: let go within T_HOLD ticks, the tap (an arm); held that long, the hold (a leg). Whether the key was this skill's. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();
        if(key!=GLFW.GLFW_KEY_T||mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){
            if(!heldT)return false;
            if(!asked&&mc.currentScreen==null&&usable(mc))send(mc,false);
            heldT=asked=false;return true;
        }
        if(heldT)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.stoneFree(mc.player))return false;
        heldT=true;asked=false;downAt=StandRush.ticks;return true;
    }
    private static boolean usable(MinecraftClient mc){return MapClient.enabled()&&StandManager.stoneFree(mc.player)&&StonePresence.out(mc.player)&&CombatClient.combatInput();}
    private static void send(MinecraftClient mc,boolean hold){
        if(!engine()||mc.player==null||mc.world==null)return;
        changed(mc);
        // the server throws it the way they face as it takes the key: it is told that way first
        BotandCamera.prepareInteraction();
        mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
        EngineClient.skill(PREDICTION,SkillKeys.T,hold?SkillKeys.HOLD:SkillKeys.TAP,null,predict(mc,hold));
    }
    /**
     * T asked for here: the cast begins at once if it may as far as this client knows (the stand out, its user free as
     * the engine has it, no rush, no strong punch, no sewing and no other cast of the stand's on, it ready again: the
     * cooldown's edge left to the server). What it did.
     */
    private static int predict(MinecraftClient mc,boolean hold){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();var old=CASTS.get(id);
        boolean free=StandManager.stoneFree(pl)&&StonePresence.out(pl)&&EngineClient.free()&&!EngineClient.attacking()&&!StandRush.localRushing()&&!StonePunch.localPunching()&&!StoneBody.localSewing()&&!localSevering();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            float yaw=MathHelper.wrapDegrees(pl.getYaw());
            if(old!=null){old.sound.cut();old.hush();}
            var first=first(mc,pl,yaw);
            var c=new Cast(now,0,StandRush.ticks,yaw,hold,aim(pl,yaw,first),(int)(now*31+id.getLeastSignificantBits()));
            c.here=true;c.pressedAt=now;c.prior=old==null?0:old.ready;c.ready=c.prior;c.target=first==null?-1:first.getId();
            CASTS.put(id,c);
        }
        return did;
    }
    /** A cast predicted here that the server never began (CastPrediction: {@code start} its key's tick here): its thread falls home, its cooldown as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var c=CASTS.get(mc.player.getUuid());
        if(c==null||!c.here||c.pressedAt!=start||c.serverStart!=Long.MIN_VALUE)return;
        if(!c.snapped())c.snappedAt=Math.max(0,c.age(0));
        c.sound.cut();c.hush();c.ready=c.prior;
    }
    static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(StoneFreeSever.ENGINE);}
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&engine();}

    /** Whether this client's player has a cast on (as far as this client knows). */
    public static boolean localSevering(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var c=CASTS.get(mc.player.getUuid());
        return c!=null&&c.age(0)<c.end();
    }
    static Cast of(UUID id){return CASTS.get(id);}
    static Collection<Cast> all(){return CASTS.values();}
    static Set<Map.Entry<UUID,Cast>> casts(){return CASTS.entrySet();}
    static Collection<Severed> severed(){return SEVERED.values();}
    static Severed severed(int id){return SEVERED.get(id);}
    /** When {@code id}'s T is ready again (the server's tick; 0 unknown). */
    public static long ready(UUID id){var c=CASTS.get(id);return c==null?0:c.ready;}
    /** {@code id} no longer has this stand: nothing of its cast is kept. */
    public static void forget(UUID id){var c=CASTS.get(id);if(c!=null)c.ready=0;}
    static long frames(){return frames;}
    /** A frame begins (StonePresence.render). */
    static void frame(){frames++;}
    /** For the checks: what this client has of {@code id}'s cast and of the one it struck. */
    public static String describe(UUID id){
        var c=CASTS.get(id);if(c==null)return "none";
        var s=SEVERED.get(c.target);
        return "t="+c.age(0)+" held="+c.held+" part="+c.part+" target="+c.target+" caught="+c.caughtAt+" cut="+c.cutAt+" missed="+c.missedAt+" snapped="+c.snappedAt+" why="+c.why+" here="+c.here+" ready="+c.ready
            +" hand="+(c.hand!=null&&frames-c.frame<=2)+" tip="+(c.tip!=null)+" sounds="+c.sound.heard()
            +(s==null?" severed=none":" severed=arm:"+s.off(0,0)+",leg:"+s.off(1,0)+",bleeds:"+s.bleeds(0)+",pieces:"+(s.pieces[0]!=null)+"/"+(s.pieces[1]!=null)+",stump:"+(frames-s.stumps[0].frame<=2)+"/"+(frames-s.stumps[1].frame<=2));
    }

    // ───────────────────────────── whom it flies at ─────────────────────────────

    /** The first one in the thread's way as this client sees them (the server's StoneFreeSever.first, as they stand here now), or null. */
    static LivingEntity first(MinecraftClient mc,PlayerEntity user,float yaw){
        if(user==null||mc.world==null)return null;
        var at=user.getPos();var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StoneFreeRules.SEVER_REACH+2),e->
            e!=user&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            var d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!StoneFreeRules.severLane(ahead,d.dotProduct(right),d.y,half)||!user.canSee(e))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** How far ahead (blocks along {@code yaw}) the first one in the way stands here, to the near side of their body, or NaN. */
    static float aim(PlayerEntity user,float yaw,LivingEntity first){
        if(first==null||user==null)return Float.NaN;
        return (float)(first.getPos().subtract(user.getPos()).dotProduct(Vec3d.fromPolar(0,yaw))-first.getWidth()*.5);
    }
    /**
     * With no one in its way: level from the stand's hand, to the place the thread's full reach ahead of its user on
     * their own line, or just short of the first block in the way.
     */
    static Vec3d free(MinecraftClient mc,PlayerEntity user,Vec3d home,Vec3d hand,float yaw){
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
        var from=new Vec3d(home.x,hand.y,home.z);
        var end=from.add(fx*StoneFreeRules.SEVER_REACH,0,fz*StoneFreeRules.SEVER_REACH);
        if(user==null||mc==null||mc.world==null)return end;
        var hit=mc.world.raycast(new RaycastContext(from,end,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,user));
        if(hit.getType()==HitResult.Type.MISS)return end;
        double far=Math.max(0,hit.getPos().distanceTo(from)-.1);
        return from.add(fx*far,0,fz*far);
    }

    // ───────────────────────────── the thread, as a function of the cast's clock ─────────────────────────────

    static float smooth(float v){v=MathHelper.clamp(v,0,1);return v*v*(3-2*v);}
    /** How far out along its way the thread's end has flown {@code t} seconds in (0 in the hand, 1 arrived): quick off the fingers, a little slower in. */
    static float fly(float t){float x=MathHelper.clamp((t-THROW)/(CONTACT-THROW),0,1);return x+.3f*x*(1-x);}
    /** How far home the thread has come (0 out, 1 home): slowly off, then quick, as a cord whipped back. */
    static float back(float t,float backAt,float backFor){float x=MathHelper.clamp((t-backAt)/backFor,0,1);return x*x*(3-2*x);}
    /** How far out the thread's end is, of the way from the hand to where it goes (0 to 1). */
    static float out(Cast c,float t){return fly(t)*(1-back(t,c.backAt(),c.backFor()));}
    /** Whether the cast shows {@code t} seconds in. */
    static boolean shows(Cast c,float t){return t>=0&&t<=c.end()+LINGER+RETURN;}
    /** Whether its thread shows. */
    static boolean threaded(Cast c,float t){return t>=THROW&&t<c.end();}
    /** How much of the coils has run round the body (0 to 1). */
    static float wound(Cast c,float t){return c.caught()?smooth((t-c.caughtAt)/WRAP):0;}
    /** How long its end and coils take to go from the part asked to the part a guard made it (seconds). */
    static final float TURN=.32f;
    /** How far its end and coils have gone over to the part it takes (0: still where it was asked to; 1: there, as a cast that takes what was asked always is). */
    static float turned(Cast c,float t){return Float.isNaN(c.turnedAt)?1:smooth((t-c.turnedAt)/TURN);}
    /** How far the coils have drawn tight (0 to 1): as they wind, and all the way as the hand is snatched back. */
    static float tight(Cast c,float t){
        if(!c.caught())return 0;
        float cutAt=c.snatchAt();
        // (snapped before it cut: no tighter than they were that moment)
        if(c.snapped()&&!c.cut())t=Math.min(t,c.snappedAt);
        return .55f*smooth((t-c.caughtAt-WRAP*.5f)/.4f)+.45f*smooth((t-(cutAt-SNATCH))/SNATCH);
    }
    /** How far the coils have sprung off the body (0 on it, 1 gone): from the cut, or from the thread's snapping. */
    static float loose(Cast c,float t){
        float from=c.cut()?c.cutAt:c.snapped()?c.snappedAt:Float.NaN;
        return Float.isNaN(from)?0:MathHelper.clamp((t-from)/LOOSE,0,1);
    }
    /** How strongly the one caught is held ({@code t} seconds in; 0 to 1): from the catch, until the cut or the snap. */
    static float bound(Cast c,float t){
        if(!c.caught())return 0;
        float until=c.cut()?c.cutAt:c.snapped()?c.snappedAt:c.caughtAt+BIND+.3f;
        return smooth((t-c.caughtAt)/.12f)*(1-smooth((t-until)/.22f));
    }
    /**
     * How far the thread stands off its straight line at {@code s} of its length (0 the hand, 1 its end), {@code t}
     * seconds in: to its side and upward (blocks). It ripples as it runs out (waves running down it from the hand,
     * dying as it arrives), rings as it goes taut on the one caught, trembles with the strain through the bind, rings
     * again as the limb comes off, and hangs slack and whips as it comes home.
     */
    static void wave(Cast c,float t,float s,float far,float[] into){
        float hump=(float)Math.sin(Math.PI*MathHelper.clamp(s,0,1));
        float flight=1-smooth((t-CONTACT+.06f)/.12f),phase=(c.seed&255)*.0245f;
        // running out: waves from the hand down the thread
        float amp=.11f*flight*Math.min(1,far/4f)*hump;
        float side=amp*(float)Math.sin(2*Math.PI*(s*2.4f*Math.max(1,far/6f)-t*7.5f)+phase);
        float up=amp*.7f*(float)Math.cos(2*Math.PI*(s*1.9f*Math.max(1,far/6f)-t*6.1f)+phase*1.7f);
        if(c.caught()){
            float since=t-c.caughtAt;
            if(since>0){
                // taut on them: it rings, and then trembles with the strain
                float ring=.085f*(float)Math.exp(-since/.16f);
                side+=ring*hump*(float)Math.sin(2*Math.PI*13*since);
                up+=ring*.6f*hump*(float)Math.sin(2*Math.PI*17*since+1.1f);
                float strain=.012f*smooth(since/.2f)*(c.cut()?1-smooth((t-c.cutAt)/.05f):1)*(c.snapped()?1-smooth((t-c.snappedAt)/.05f):1);
                side+=strain*hump*(float)Math.sin(2*Math.PI*31*t+s*9);
                up+=strain*hump*(float)Math.sin(2*Math.PI*27*t+s*7+.7f);
            }
        }
        if(c.cut()){
            float since=t-c.cutAt;
            if(since>0){float ring=.1f*(float)Math.exp(-since/.11f);side+=ring*hump*(float)Math.sin(2*Math.PI*11*since+.4f);up+=ring*hump*(float)Math.cos(2*Math.PI*9*since);}
        }
        // coming home: slack in the middle, a wave running back up it
        float home=back(t,c.backAt(),c.backFor()),slack=4*home*(1-home);
        up-=.32f*slack*hump*Math.min(1,far/5f);
        side+=.14f*slack*hump*(float)Math.sin(2*Math.PI*(s*1.6f+t*5.2f)+phase);
        into[0]=side;into[1]=up;
    }

    // ───────────────────────────── the stand through the cast ─────────────────────────────

    /** How far round to where it casts from the stand is (0 beside its user, 1 there). */
    static float engage(Cast c,float t){return StandPunch.burst(t/StandRush.RISE)*(1-smooth((t-c.end()-LINGER)/RETURN));}
    /**
     * The cast's stances {@code t} seconds in (each stance's weight added to {@code w}; they sum to 1): its right hand
     * wound back, thrown out with its fingers spread, straining a little against the one caught, snatched back as the
     * limb comes off and held there a moment, and back to its guard as the thread comes home.
     */
    static void stances(Cast c,float t,float[] w){
        float wind=smooth(t/.07f),cast=StandPunch.burst((t-(THROW-.05f))/.13f);
        float home=smooth((t-(c.cut()?c.cutAt+HELD:c.backAt()+.05f))/.3f);
        float pull=0;
        if(c.caught()){
            // (snapped before it cut, even as its hand was being snatched back: its hand stays as it was that moment and goes home with the thread)
            float cutAt=c.snatchAt(),at=c.snapped()&&!c.cut()?Math.min(t,c.snappedAt):t;
            pull=.14f*smooth((at-c.caughtAt)/.25f)+.86f*StandPunch.burst((at-(cutAt-SNATCH))/(SNATCH+.03f));
        }
        float thrown=cast*(1-home);
        w[PUNCH_WIND]+=wind*(1-cast);
        w[SEVER_CAST]+=thrown*(1-pull);
        w[SEVER_PULL]+=thrown*pull;
        w[GUARD]+=1-wind*(1-cast)-thrown;
    }
    /** Where it stands for this cast, from its user's feet and the way they face: blocks ahead of them, blocks to their right, and how far it turns in (degrees to its left) to face where its thread goes. */
    static float[] stand(Cast c){
        double a=Math.toRadians(SIDE);
        float ahead=(float)(Math.cos(a)*OUT),right=(float)(Math.sin(a)*OUT);
        float to=Float.isNaN(c.aim)?(float)StoneFreeRules.SEVER_REACH:Math.max(c.aim+.3f,ahead+.6f);
        float turn=(float)Math.toDegrees(Math.atan2(right,Math.max(.05f,to-ahead)));
        return new float[]{ahead,right,turn};
    }
    /**
     * Cast {@code c} this frame on a look that already holds the stand's pose beside its user: the cast's stances take
     * over from it (and give way to it again as it goes back), and {@code shape} says where it stands. Returns whether
     * the cast shows.
     */
    static boolean pose(Cast c,float delta,StoneFreeLook look,GoldRush.Shape shape,float[] scratch){
        float t=c.age(delta);if(!shows(c,t))return false;
        java.util.Arrays.fill(scratch,0);
        stances(c,t,scratch);
        float in=smooth(t/TAKE)*(1-smooth((t-c.end()-LINGER)/RETURN));
        for(int i=0;i<look.weights.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        look.armL=look.armL*(1-in)+in;look.armR=look.armR*(1-in)+in;
        float[] stand=stand(c);
        shape.engage=engage(c,t);shape.yaw=MathHelper.wrapDegrees(c.yaw-stand[2]);shape.raise=RAISE;shape.inward=0;
        shape.ahead=(float)Math.hypot(stand[0],stand[1]);shape.side=(float)Math.toDegrees(Math.atan2(stand[1],stand[0]))+stand[2];
        return true;
    }
    /** How much brighter its aura burns through the cast (0 to 1): as the thread runs out, and again as it cuts. */
    static float glow(Cast c,float t){
        float thrown=smooth((t-THROW+.04f)/.08f)*(1-smooth((t-CONTACT)/.3f));
        float cut=c.cut()?DiamondRushHits.bump(t,c.cutAt,.2f):0;
        return Math.max(thrown*.6f,cut);
    }
    /**
     * Where the fingers of its right hand are this frame, from where its body now stands ({@code at} its feet, facing
     * {@code yaw}, {@code look.scale} big): its stances' own, each as far as it is in (StonePresence, once the body is
     * put). The thread is drawn from there (StoneSeverRender).
     */
    static void hand(Cast c,StoneFreeLook look,Vec3d at,float yaw){
        float[][][] fists=StoneRush.fists();
        float f=0,r=0,u=0,sum=0;
        for(int i=0;i<look.weights.length&&i<fists.length;i++){
            float w=look.weights[i];if(w<=0||fists[i]==null||fists[i][1]==null)continue;
            f+=fists[i][1][0]*w;r+=fists[i][1][1]*w;u+=fists[i][1][2]*w;sum+=w;
        }
        if(sum<1e-4f)return;
        f/=sum;r/=sum;u/=sum;
        double a=Math.toRadians(yaw),fx=-Math.sin(a),fz=Math.cos(a);
        c.hand=at.add((fx*f-fz*r)*look.scale,u*look.scale,(fz*f+fx*r)*look.scale);
        c.frame=frames;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /**
     * How hard the severing shakes this client's camera now (degrees, 0 if none; KagenoCamera): its user's and the one
     * whose limb comes off, as it comes off; a tug as the thread goes taut on them.
     */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null||CASTS.isEmpty())return 0;
        float most=0;int me=mc.player.getId();UUID id=mc.player.getUuid();
        for(var entry:CASTS.entrySet()){
            var c=entry.getValue();
            if(!entry.getKey().equals(id)&&c.target!=me)continue;
            float t=c.age(delta);
            most=Math.max(most,shake(t,c.caughtAt,c.cutAt));
        }
        return most;
    }
    static float shake(float t,float caughtAt,float cutAt){
        float tug=Float.isNaN(caughtAt)?0:.35f*SHAKE*DiamondRushHits.bump(t,caughtAt,.1f);
        float cut=Float.isNaN(cutAt)?0:SHAKE*DiamondRushHits.bump(t,cutAt,SHAKE_TAU);
        return Math.max(tug,cut);
    }

    // ───────────────────────────── the one caught, and the one with a part off ─────────────────────────────

    /** Whether {@code e}'s {@code part} (StoneFreeRules.ARM or LEG) is off as this client has it. */
    public static boolean off(Entity e,int part){
        if(SEVERED.isEmpty()||e==null)return false;
        var s=SEVERED.get(e.getId());
        return s!=null&&s.off(part==StoneFreeRules.LEG?1:0,MinecraftClient.getInstance().getTickDelta());
    }
    /** What part of the harm {@code dealer} deals is left with an arm off (1: all of it; the numbers shown here go by it, as X Chara's weakening). */
    public static float dealt(Entity dealer){return off(dealer,StoneFreeRules.ARM)?StoneFreeRules.SEVER_DEALT:1;}
    /** Whether what the hand {@code arm} of {@code e} holds is not drawn: it is off (the right one is the one taken). */
    public static boolean handHides(LivingEntity e,Arm arm){return arm==Arm.RIGHT&&off(e,StoneFreeRules.ARM);}
    /** The cast that has {@code id} caught now, or null. */
    static Cast binding(int id){
        Cast newest=null;
        for(var c:CASTS.values())if(c.target==id&&c.caught()&&(newest==null||c.age(0)<newest.age(0)))newest=c;
        return newest;
    }
    private static boolean watched(int id){
        if(SEVERED.containsKey(id))return true;
        for(var c:CASTS.values())if(c.target==id&&c.age(0)<c.end()+1)return true;
        return false;
    }
    private static final Map<Integer,Stump[]> WATCHED=new HashMap<>();
    /** The stumps kept for {@code id}: the severed one's own, or those of one a thread is on (found before the cut, so that the piece starts where the limb was). */
    private static Stump[] stumps(int id){
        var s=SEVERED.get(id);if(s!=null&&!s.ended())return s.stumps;
        return WATCHED.computeIfAbsent(id,k->new Stump[]{new Stump(),new Stump()});
    }

    private static void show(ModelPart part,boolean shown){
        if(shown){if(HIDDEN.remove(part))part.visible=true;}
        else if(part.visible){part.visible=false;HIDDEN.add(part);}
    }
    private static void size(ModelPart part,float k){
        if(k!=1){part.xScale=part.yScale=part.zScale=k;SIZED.add(part);}
        else if(SIZED.remove(part))part.xScale=part.yScale=part.zScale=1;
    }
    /** How big {@code e}'s {@code part} (StoneFreeRules.ARM or LEG) is drawn just now: it springs out of the stump as it pops back (1: as it is). */
    public static float popped(Entity e,int part){
        if(SEVERED.isEmpty()||e==null)return 1;
        var s=SEVERED.get(e.getId());
        return s==null?1:s.pop(part==StoneFreeRules.LEG?1:0,MinecraftClient.getInstance().getTickDelta());
    }
    /**
     * A model about to be drawn for {@code e}, posed: the part of it that is off is not drawn (below its joint where the
     * model has one, the whole limb where it has none), a part just back is drawn springing out of its stump
     * ({@link #pop}), and where its stumps are is taken from the pose (for the piece, the blood and the light of its
     * coming back). Called wherever a body or its armour is posed.
     */
    public static void hide(BipedEntityModel<?> model,Entity e){hide(model,e,false);}
    /**
     * As {@link #hide}, for what a body wears (its armour's model, whose limbs the game itself shows and hides piece by
     * piece each time it draws one): hidden the same, but a whole limb is never shown again by this (the game's own choice
     * stands), and the stumps are the body's own, not its armour's.
     */
    public static void hideWorn(BipedEntityModel<?> model,Entity e){hide(model,e,true);}
    private static void hide(BipedEntityModel<?> model,Entity e,boolean worn){
        if(e==null||(SEVERED.isEmpty()&&CASTS.isEmpty()&&HIDDEN.isEmpty()&&SIZED.isEmpty()))return;
        float delta=MinecraftClient.getInstance().getTickDelta();
        var s=SEVERED.get(e.getId());
        boolean arm=s!=null&&s.off(0,delta),leg=s!=null&&s.off(1,delta);
        float armPop=s==null?1:s.pop(0,delta),legPop=s==null?1:s.pop(1,delta);
        boolean jointed=model.rightArm.hasChild("elbow")&&model.rightLeg.hasChild("knee");
        if(jointed){
            show(model.rightArm.getChild("elbow"),!arm);show(model.rightLeg.getChild("knee"),!leg);
            size(model.rightArm.getChild("elbow"),armPop);size(model.rightLeg.getChild("knee"),legPop);
            if(model instanceof PlayerEntityModel<?> pm){
                if(pm.rightSleeve.hasChild("elbow")){show(pm.rightSleeve.getChild("elbow"),!arm);size(pm.rightSleeve.getChild("elbow"),armPop);}
                if(pm.rightPants.hasChild("knee")){show(pm.rightPants.getChild("knee"),!leg);size(pm.rightPants.getChild("knee"),legPop);}
            }
        }else if(worn){
            // (what it wears takes its limbs' sizes from the body's own each time the game draws it)
            if(arm)model.rightArm.visible=false;
            if(leg)model.rightLeg.visible=false;
        }else{
            show(model.rightArm,!arm);show(model.rightLeg,!leg);
            size(model.rightArm,armPop);size(model.rightLeg,legPop);
            if(model instanceof PlayerEntityModel<?> pm){show(pm.rightSleeve,!arm);show(pm.rightPants,!leg);size(pm.rightSleeve,armPop);size(pm.rightPants,legPop);}
        }
        if(!worn&&e instanceof LivingEntity l&&watched(e.getId()))capture(model,l,jointed,delta);
    }
    /** As {@link #hide}, for the dummy, whose own model only poses it (GeckoDummyModel hides its bones). */
    public static void capture(BipedEntityModel<?> model,LivingEntity e){
        if(e==null||(SEVERED.isEmpty()&&CASTS.isEmpty())||!watched(e.getId()))return;
        capture(model,e,model.rightArm.hasChild("elbow")&&model.rightLeg.hasChild("knee"),MinecraftClient.getInstance().getTickDelta());
    }
    /** How big the game draws {@code e}'s model (a player's is a little smaller than its model; a child's half). */
    static float drawn(LivingEntity e){return e instanceof PlayerEntity?.9375f:1;}
    private static void capture(BipedEntityModel<?> model,LivingEntity e,boolean jointed,float delta){
        var feet=e.getLerpedPos(delta);float yaw=MathHelper.lerpAngleDegrees(delta,e.prevBodyYaw,e.bodyYaw),scale=drawn(e);
        // the model's space into the world: turned to face as the body does, upside down as the game draws models
        var base=new Quaternionf().rotationY((float)Math.toRadians(180-yaw)).rotateZ((float)Math.PI);
        boolean small=model.child&&!jointed;
        boolean slim=e instanceof AbstractClientPlayerEntity p&&"slim".equals(p.getModel());
        var stumps=stumps(e.getId());
        for(int part=0;part<2;part++){
            ModelPart limb=part==0?model.rightArm:model.rightLeg;
            ModelPart lower=jointed?limb.getChild(part==0?"elbow":"knee"):null;
            var st=stumps[part];
            var upper=new Quaternionf().rotationZYX(limb.roll,limb.yaw,limb.pitch);
            // the limb's own line runs down the middle of its box: an arm's box hangs a little outside its shoulder's pivot
            float cx=part==0?(slim?-.5f:-1):0;
            var joint=new Vector3f();var centre=new Vector3f();var turn=new Quaternionf(upper);
            if(jointed){
                joint.set(cx,lower.pivotY,0).rotate(upper).add(limb.pivotX,limb.pivotY,limb.pivotZ);
                turn.mul(new Quaternionf().rotationZYX(lower.roll,lower.yaw,lower.pitch));
                centre.set(cx,3,0).rotate(turn).add(new Vector3f(lower.pivotX,lower.pivotY,lower.pivotZ).rotate(upper)).add(limb.pivotX,limb.pivotY,limb.pivotZ);
                st.length=6;st.aside=cx;st.middle=3;
            }else{
                // a limb with no joint in it comes off whole, at its pivot
                float half=part==0?4:6;
                joint.set(limb.pivotX,limb.pivotY,limb.pivotZ);
                centre.set(cx,half,0).rotate(upper).add(limb.pivotX,limb.pivotY,limb.pivotZ);
                st.length=12;st.aside=cx;st.middle=half;
            }
            st.across=part==0&&slim?3:4;st.whole=!jointed;
            float k=small?.5f:1;
            st.joint=placed(feet,base,joint,scale,small);st.centre=placed(feet,base,centre,scale,small);
            st.upper.set(base).mul(upper);st.lower.set(base).mul(turn);st.scale=scale*k;st.frame=frames;
        }
    }
    /** A point of the model (pixels) in the world: the body's feet at {@code feet}, turned by {@code base}, drawn {@code scale} big (a child's body half as big again, and lower: the game's own way). */
    private static Vec3d placed(Vec3d feet,Quaternionf base,Vector3f p,float scale,boolean small){
        float x=p.x,y=p.y,z=p.z;
        if(small){x*=.5f;y=y*.5f+12;z*=.5f;}
        var v=new Vector3f(x/16f*scale,(y/16f-1.501f)*scale,z/16f*scale).rotate(base);
        return feet.add(v.x,v.y,v.z);
    }
    /**
     * Where {@code e}'s stump of {@code part} is this frame: as its model was posed if it was drawn this frame, else a
     * place on a body of its size (an elbow at its right side, a knee under its right hip; a body of another shape has
     * the wound there too). Never null.
     */
    static Stump stump(LivingEntity e,int part,float delta){
        var stumps=stumps(e.getId());var st=stumps[part];
        if(frames-st.frame<=2&&st.joint!=null)return st;
        var at=e.getLerpedPos(delta);float yaw=MathHelper.lerpAngleDegrees(delta,e.prevBodyYaw,e.bodyYaw);
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r),h=e.getHeight(),w=e.getWidth();
        // (a limb with no joint in it is off at its shoulder or its hip)
        boolean whole=limbs(MinecraftClient.getInstance(),e)==1;
        double side=part==0?.56*w:.18*w,up=part==0?(whole?.78:.59)*h:(whole?.42:.2)*h;
        var guess=new Stump();
        guess.joint=at.add(-fz*side,up,fx*side);
        guess.upper.rotationY((float)Math.toRadians(180-yaw)).rotateZ((float)Math.PI);guess.lower.set(guess.upper);
        guess.scale=(float)Math.max(.3,h/1.8);guess.whole=whole;guess.frame=-1;
        guess.across=4;guess.length=whole?12:6;guess.aside=part==0?-1:0;guess.middle=whole?(part==0?4:6):3;
        guess.centre=guess.joint.add(0,-guess.middle/16.0*guess.scale,0);
        return guess;
    }
    /** What kind of limbs the game draws {@code e} with: 2 with joints in them (a player, a boss, the dummy), 1 whole (the game's two-legged mobs), 0 neither (nothing of it is taken off). */
    static int limbs(MinecraftClient mc,Entity e){
        if(e instanceof TrainingDummyEntity)return 2;
        if(!(e instanceof LivingEntity l))return 0;
        if(mc.getEntityRenderDispatcher().getRenderer(l) instanceof net.minecraft.client.render.entity.LivingEntityRenderer<?,?> renderer&&renderer.getModel() instanceof BipedEntityModel<?> biped)
            return biped.rightArm.hasChild("elbow")&&biped.rightLeg.hasChild("knee")?2:1;
        return 0;
    }
    private static Piece piece(MinecraftClient mc,Severed s,LivingEntity e,int part,long since){
        if(limbs(mc,e)==0)return null;
        float delta=mc.getTickDelta();
        var st=stump(e,part,delta);
        int seed=e.getId()*7919+(int)since*31+part;
        // it is snatched off toward the one who cut it, and out from the side it was on
        double r=Math.toRadians(s.yaw),bx=Math.sin(r),bz=-Math.cos(r);
        var caster=s.by>=0?mc.world.getEntityById(s.by):null;
        if(caster!=null){var d=caster.getPos().subtract(e.getPos());double far=Math.hypot(d.x,d.z);if(far>.2){bx=d.x/far;bz=d.z/far;}}
        float yaw=MathHelper.lerpAngleDegrees(delta,e.prevBodyYaw,e.bodyYaw);
        double a=Math.toRadians(yaw),rx=-Math.cos(a),rz=-Math.sin(a);
        double toward=2.6+1.0*hash(seed,1),aside=1.0+.8*hash(seed,2),up=part==0?4.0+.7*hash(seed,4):3.4+.6*hash(seed,4);
        var velocity=new Vec3d(bx*toward+rx*aside,up,bz*toward+rz*aside);
        // one already lying (told of a part that came off before this client saw them): it starts where it would lie by now
        double floor=FxSolids.groundY(mc.world,st.centre);
        return new Piece(part,st.whole,since,st.centre,st.lower,st.scale,st.across,st.length,st.aside,st.middle,velocity,floor,seed);
    }
    static float hash(int seed,int n){
        int h=seed*0x9E3779B1+n*0x85EBCA6B;h^=h>>>15;h*=0x2C1B3C6D;h^=h>>>12;h*=0x297A2D39;h^=h>>>15;
        return (h&0xFFFFFF)/(float)0x1000000;
    }

    /**
     * The limbs of one a thread has caught ({@code e}, on the pose they had): bound, their arms pinned to their sides and
     * their shoulders drawn in (the thread is on their arm), or their legs lashed together and their arms out for
     * balance (on their leg), straining against it; and the jolt through their body as the limb comes off.
     */
    public static MotionPose limbs(LivingEntity e,MotionPose pose,float delta){
        if(CASTS.isEmpty()||e==null)return pose;
        var c=binding(e.getId());if(c==null)return pose;
        float t=c.age(delta),bound=bound(c,t),jolt=c.cut()?DiamondRushHits.bump(t,c.cutAt,.2f):0;
        if(bound<.001f&&jolt<.001f)return pose;
        float time=(e.age+delta)/20f;
        MotionPose p=bound>0?MotionPose.blend(pose,tied(c.part,time,tight(c,t)),bound):pose.copy();
        if(jolt>0){
            p.joint[BODY][0]+=9*jolt;p.joint[HEAD][0]+=13*jolt;p.joint[BODY][2]+=(c.part==StoneFreeRules.ARM?-7:-4)*jolt;
            p.joint[LEFT_ARM][2]-=24*jolt;p.knee[1]+=14*jolt;
        }
        return p;
    }
    /** Bound by the thread ({@code part}: where it is on them), straining: {@code tight} how far it has drawn tight. */
    static MotionPose tied(int part,float time,float tight){
        float f1=(float)Math.sin(time*23),f2=(float)Math.sin(time*31+1.3f),f3=(float)Math.sin(time*17+2.1f);
        float strain=.5f+.5f*tight;
        MotionPose p=new MotionPose();
        if(part==StoneFreeRules.ARM){
            p.rot(HEAD,-9+3*f2*strain,6*f1*strain,2*f3);
            p.rot(BODY,3+1.5f*f3*strain,2.5f*f1*strain,1.5f*f2*strain);
            p.rot(RIGHT_ARM,7+2*f1*strain,0,-5-3*tight).rot(LEFT_ARM,6+2*f3*strain,0,5+3*tight);
            p.elbow[0]=-9-4*tight+2*f2*strain;p.elbow[1]=-7-4*tight+2*f1*strain;
            p.rot(RIGHT_LEG,-5+2*f3*strain,0,3).rot(LEFT_LEG,6+2*f1*strain,0,-4);
            p.knee[0]=9;p.knee[1]=12+3*f2*strain;
        }else{
            p.rot(HEAD,5+3*f2*strain,7*f1*strain,2*f3);
            p.rot(BODY,7+2*f3*strain,2*f1*strain,2*f2*strain);
            p.rot(RIGHT_ARM,-24+7*f1*strain,6,46+7*f2*strain).rot(LEFT_ARM,-18+7*f3*strain,-6,-52-7*f1*strain);
            p.elbow[0]=-22+5*f2;p.elbow[1]=-26+5*f3;
            p.rot(RIGHT_LEG,2+1.5f*f1*strain,0,-3.5f*tight).rot(LEFT_LEG,-1+1.5f*f3*strain,0,3.5f*tight);
            p.knee[0]=7+3*tight+2*f2*strain;p.knee[1]=6+3*tight+2*f1*strain;
        }
        return p;
    }
    /** Called once a frame by the world's pass (StoneSeverRender): the stumps kept for ones no thread is on any more are let go. */
    static void tidy(){
        if(WATCHED.isEmpty())return;
        WATCHED.keySet().removeIf(id->{for(var c:CASTS.values())if(c.target==id&&c.age(0)<c.end()+1)return false;return true;});
    }
}
