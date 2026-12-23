package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.KingCrimsonWound;
import dev.sangwoo.celestialfall.training.TrainingDummyEntity;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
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
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What King Crimson's arm leaves in whom it goes through, on the client (2.235.0, user request: "배가 동그라미 모양으로 뚫려
 * 그리고 출혈"; the server's KingCrimsonWound has it): a round hole through the belly, front to back, that what is behind
 * them is seen through, for as long as they bleed.
 * <p>
 * The hole is cut out of the body itself as it is drawn (StoneBodyHoles' shader: any player's body and a training dummy's;
 * other bodies only bleed), its flesh and the blood on the body are {@link CrimsonWoundFeature}'s, the blood that leaves it
 * {@link CrimsonBloodFx}'s. It is a function of the wound's own clock, the server's ticks as this client counts them. As
 * the last of the bleeding is dealt the hole is gone from one frame to the next, with nothing to be seen of its going;
 * sewn (Stone Free's Y held), it is drawn shut; one who dies of it, or with it, keeps it while they lie there.
 */
public final class CrimsonWound {
    /** Where the hole's middle is, down from the neck (blocks, on the torso's own measure), and its radius: the arm that makes it fills it (tools/stand/make_crimson_wound.py paints round it: HOLE_Y, HOLE_R, in skin pixels). */
    public static final float DOWN=8.16f/16,RADIUS=2.35f/16;
    /** (2.240.0) So for the one struck through the Epitaph's brand on their back (CrimsonBrand lies about it): between the shoulder blades (BACK_Y there). */
    public static final float BACK=5.25f/16;
    /** The neck of a body of the game's own shape, up from its feet (blocks). */
    static final float NECK=1.5f;
    /** Seconds: it bursts open in this long, a little wider than it stays, and settles in this long; sewn, it is drawn shut in this long; the blood on the body is gone this long after it is over. */
    static final float OPENS=.05f,SETTLES=.16f,SHUTS=.24f,CLEARS=.4f;
    /** How much wider it bursts open than it stays (of its radius). */
    static final float BURSTS=.13f;
    /** The blood on the body has run down between these (seconds from its opening; the second picture over the first). */
    static final float RUN0=.35f,RUN1=3.2f;
    /** How far over its place on the chest a damage number is, clear of the hole (blocks): one through the belly, one through the back (over their head: they are on their knees). */
    static final double NUMBER_UP=.31,NUMBER_OVER=.75;
    static final long NONE=KingCrimsonWound.NEVER/2;

    /** One who has it. */
    static final class Wound {
        final int id;
        /** The server's clock less this client's own count of ticks. */
        long offset;
        /** Since when it is open, since when and until when they bleed (the server's ticks; at or below NONE: not). */
        final long since;long bleedSince=KingCrimsonWound.NEVER,until=KingCrimsonWound.NEVER;
        /** The way the arm went through them, and whose stand's it was (their id here; -1 not known). */
        float yaw;int by=-1;
        /** Whether it is through the back, where the brand lies (BACK), not through the belly (DOWN). */
        boolean back;
        /** One opened again while it was still open: how far open it was, and how far its blood had run (0 to 1). */
        final float from,ran;
        /** When it was sewn shut and when it was over, on its own clock (NaN: not). */
        double staunchedAt=Double.NaN,endedAt=Double.NaN;
        /** Its middle in the world as it was last drawn, the way straight out of the belly from there and the way down along the body, how big the body is, and the tick that was. */
        Vec3d at,out,down;float big=1;long seen=Long.MIN_VALUE/2;
        Wound(int id,long offset,long since,float from,float ran){this.id=id;this.offset=offset;this.since=since;this.from=from;this.ran=ran;}
        /** The server's clock now (ticks, this frame). */
        double now(float delta){return StandRush.ticks+offset+MathHelper.clamp(delta,0,1);}
        /** Seconds since it was opened. */
        float age(float delta){return (float)((now(delta)-since)/20);}
        boolean ended(){return !Double.isNaN(endedAt);}
        /** Whether they bleed now. */
        boolean bleeds(float delta){double n=now(delta);return !ended()&&bleedSince>NONE&&n>=bleedSince&&n<until;}
    }
    private static final Map<Integer,Wound> WOUNDS=new HashMap<>();
    private static Object world;
    private CrimsonWound(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(KingCrimsonWound.STATE,(mc,handler,b,response)->{
            int kind=b.readUnsignedByte();Identifier dimension=b.readIdentifier();int entity=b.readInt();
            long now=b.readLong(),since=b.readLong(),bleedSince=b.readLong(),until=b.readLong();float yaw=b.readFloat();int by=b.readInt();boolean back=b.readBoolean();
            if(!Float.isFinite(yaw))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                state(kind,entity,now,since,bleedSince,until,yaw,by,back);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear();world=null;}));
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonWound::tick);
    }
    private static void clear(){WOUNDS.clear();CrimsonBloodFx.clear();}
    private static void changed(MinecraftClient mc){if(world==mc.world)return;clear();world=mc.world;}
    /** The server's word of one. */
    static void state(int kind,int entity,long serverNow,long since,long bleedSince,long until,float yaw,int by,boolean back){
        var w=WOUNDS.get(entity);long offset=serverNow-StandRush.ticks;
        if(kind==KingCrimsonWound.ENDED||kind==KingCrimsonWound.STAUNCHED){
            if(w!=null&&!w.ended()){w.endedAt=w.now(0);if(kind==KingCrimsonWound.STAUNCHED)w.staunchedAt=w.endedAt;}
            return;
        }
        if(since<=NONE)return;
        if(w==null||w.ended()||w.since!=since){
            float from=w==null||w.ended()?0:open(w,0),ran=w==null||w.ended()?0:run(w,0);
            w=new Wound(entity,offset,since,from,ran);WOUNDS.put(entity,w);
        // (its clock runs on by itself: a word that comes a little early or late moves nothing)
        }else if(Math.abs(offset-w.offset)>5)w.offset=offset;
        w.bleedSince=bleedSince;w.until=until;w.yaw=yaw;w.by=by;w.back=back;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null)return;
        changed(mc);
        WOUNDS.values().removeIf(w->{
            var e=mc.world.getEntityById(w.id);
            // its owner gone from this world without a word, or lost with no word of its end
            if(e==null)return true;
            if(!w.ended()&&w.bleedSince>NONE&&w.now(0)>w.until+40)w.endedAt=w.now(0);
            return w.ended()&&(w.now(0)-w.endedAt)/20>Math.max(SHUTS,CLEARS)+.3&&!lies(w,e);
        });
        CrimsonBloodFx.tick(mc);
    }
    /** Whether one whose wound is over lies dead with it (it stays on them while they do; not one sewn). */
    private static boolean lies(Wound w,Entity e){return Double.isNaN(w.staunchedAt)&&e instanceof LivingEntity l&&(l.isDead()||l.deathTime>0);}

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    /** How far open it is {@code t} seconds after it was opened (of its radius): burst open a little wider than it stays. */
    static float opens(float t){return t<=0?0:smooth(t/OPENS)*(1+BURSTS*(1-smooth((t-OPENS)/SETTLES)));}
    private static float open(Wound w,float delta){
        float o=Math.max(w.from,opens(w.age(delta)));
        if(!w.ended())return o;
        double n=w.now(delta);
        if(!Double.isNaN(w.staunchedAt))return o*(1-smooth((float)((n-w.staunchedAt)/20/SHUTS)));
        // (two ticks more: the word that they are dead comes just after the word that it is over)
        var mc=MinecraftClient.getInstance();var e=mc.world==null?null:mc.world.getEntityById(w.id);
        return n<w.endedAt+2||e!=null&&lies(w,e)?o:0;
    }
    /** How far the blood on the body has run (0 to 1). */
    private static float run(Wound w,float delta){return Math.max(w.ran,smooth((w.age(delta)-RUN0)/(RUN1-RUN0)));}
    /** How far open the hole through {@code e} is this frame (0: none; 1 as it stays). */
    public static float open(Entity e,float delta){
        if(WOUNDS.isEmpty()||e==null)return 0;
        var w=WOUNDS.get(e.getId());return w==null?0:open(w,delta);
    }
    /** How far up the damage number over {@code e} is to be from where it is on others (blocks), not to hide the hole (HitFeedback). */
    public static double clear(Entity e,float delta){if(!holed(e))return 0;var w=WOUNDS.get(e.getId());return w==null?0:(w.back?NUMBER_OVER:NUMBER_UP)*Math.min(1,open(w,delta));}
    static Wound of(int id){return WOUNDS.get(id);}
    /** How far down from the neck its middle is (blocks): through the belly, or through the back. */
    static float down(Wound w){return w!=null&&w.back?BACK:DOWN;}
    static float down(Entity e){return down(e==null?null:WOUNDS.get(e.getId()));}
    static Collection<Wound> all(){return WOUNDS.values();}
    static float opened(Wound w,float delta){return open(w,delta);}
    static float ran(Wound w,float delta){return run(w,delta);}
    /** How strongly the blood on the body shows (0 to 1): there as the hole is, gone soon after it. */
    static float stained(Wound w,float delta){
        float a=w.from>0?1:smooth(w.age(delta)/OPENS);if(!w.ended())return a;
        var mc=MinecraftClient.getInstance();var e=mc.world==null?null:mc.world.getEntityById(w.id);
        return e!=null&&lies(w,e)?a:a*(1-smooth((float)((w.now(delta)-w.endedAt)/20/CLEARS)));
    }
    /** Whether a hole can be cut in {@code e}'s body here: a player's, or a training dummy's. */
    static boolean holed(Entity e){return e instanceof PlayerEntity||e instanceof TrainingDummyEntity;}

    // ───────────────────────────── where it is ─────────────────────────────

    /**
     * As the body is drawn: {@code place}, where the hole's middle is as seen (x across the body, y down it, z out of its
     * back, in blocks), tells where in the world it is.
     */
    static void note(Wound w,Entity e,Matrix4f place){
        var mc=MinecraftClient.getInstance();var back=RenderSystem.getInverseViewRotationMatrix();
        var cam=mc.gameRenderer.getCamera().getPos();
        var p=place.transformPosition(new Vector3f());back.transform(p);
        var at=new Vec3d(cam.x+p.x,cam.y+p.y,cam.z+p.z);
        // (a body drawn elsewhere than in the world, in a menu, tells nothing)
        if(at.squaredDistanceTo(e.getLerpedPos(mc.getTickDelta()))>25)return;
        var out=place.transformDirection(new Vector3f(0,0,-1));float big=out.length();if(big<1e-6f)return;back.transform(out.div(big));
        var down=place.transformDirection(new Vector3f(0,1,0));back.transform(down.normalize());
        w.at=at;w.out=new Vec3d(out.x,out.y,out.z);w.down=new Vec3d(down.x,down.y,down.z);w.big=big;w.seen=StandRush.ticks;
    }
    /** Where its middle is, straight out of the belly from there, and down along the body; as last drawn, or (not drawn now) from where they stand. */
    static Vec3d[] place(Wound w,Entity e,float delta){
        if(w.at!=null&&StandRush.ticks-w.seen<=1)return new Vec3d[]{w.at,w.out,w.down};
        float yaw=e instanceof LivingEntity l?MathHelper.lerpAngleDegrees(delta,l.prevBodyYaw,l.bodyYaw):e.getYaw();
        return new Vec3d[]{e.getLerpedPos(delta).add(0,w.back?e.getHeight()*.5:CrimsonPunch.belly(e.getHeight()),0),Vec3d.fromPolar(0,yaw),new Vec3d(0,-1,0)};
    }

    /** For the checks: how much blood there is (CrimsonBloodFx.count: drops, marks among them, bursts). */
    public static int[] blood(){return CrimsonBloodFx.count();}
    /** For the checks: {@code e}'s hole as "open,run,bleeding,ended" (this frame), or "none". */
    public static String describe(Entity e,float delta){
        var w=e==null?null:WOUNDS.get(e.getId());
        return w==null?"none":String.format(java.util.Locale.ROOT,"%.2f,%.2f,%d,%d",open(w,delta),run(w,delta),w.bleeds(delta)?1:0,w.ended()?1:0);
    }
}
