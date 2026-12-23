package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.GoldExperienceLook;
import dev.sangwoo.celestialfall.stand.GoldExperienceOverdrive;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import static dev.sangwoo.celestialfall.stand.GoldExperienceStance.*;

/**
 * Gold Experience's overdrive punch as it is drawn (2.148.0, R: GoldExperienceRules has the user's words). The server
 * throws it (GoldExperienceOverdrive: when it began, the way it goes, how far off the first one in its way stands, whom
 * it landed on); here is what the stand does through it, on the punch's own clock: it comes round to the front of its
 * user, and from its guard winds up (dropped low and back, the right fist drawn behind the hip, the left hand out at
 * whoever it is for), holds there a moment, loaded, then throws the right fist faster and faster with its whole body
 * behind it, landing as the server's blow does; it stops dead there at full stretch, holds, and goes back to its guard
 * and to its user's shoulder. Stopped short it turns back to the guard at once. Everything is a function of that clock.
 * R is the key (Gold Experience's user's on the map, as Star Platinum's heavy punch is its user's).
 * <p>
 * Its sound (2.153.0) is the user's recording, the stand's shout "mu-DA!" (tools/stand/cut_gold_sounds.py), its second
 * syllable on the frame the fist lands (SOUND_AT), whether it lands on anyone or not; stopped short before, it fades out.
 */
public final class GoldPunch {
    /** Seconds on the punch's clock: wound up, loaded until, the blow lands (the server's OVER_CONTACT), held out until, back in the guard, over. */
    static final float WOUND=.3f,LOAD=.44f,CONTACT=.6f,HELD=.9f,GUARDED=1.24f,LENGTH=1.4f;
    /** Seconds: stopped short it is back in its guard; it stays a moment in front once in its guard and then goes back. */
    static final float CUT=.15f,LINGER=.12f,RETURN=.4f;
    /** Seconds its stances take to take over from the pose it had. */
    static final float TAKE=.1f;
    /** How much higher than at its user's shoulder it floats in front (the rush's: its fist lands on a body's chest), and how big its arms are through it. */
    static final float RAISE=GoldRush.RAISE,ARMS=1.12f;
    /** How far in front of its user it stands with no one in its way, and no nearer than (blocks: no further than its skin's {@link GoldSkin#far}); how deep its fist goes into whom it meets. */
    static final float AHEAD=1.05f,NEAR=.75f,BITE=.15f;
    /** Where the shout's second syllable is in its file (seconds: tools/stand/cut_gold_sounds.py's DA_AT), so when it is played: that syllable as the fist lands. */
    static final float DA_AT=.2f,SOUND_AT=CONTACT-DA_AT;
    static final GoldSounds.Cue[] SOUND={new GoldSounds.Cue(SOUND_AT,"gold_experience_overdrive",1)};
    /** A punch as heard. */
    public static final class Punch {
        public final long start;final long serverAge;long received;final float yaw,aim;final int seed;
        /** (2.156.0) The skin its user's Gold Experience is drawn in (GoldSkin: its fists and size go by it); set as it begins and every frame it is drawn. */
        public GoldSkin skin=GoldSkin.ORIGINAL;
        /** Its clock (seconds) when it was stopped short (NaN: it was not) and when its blow landed (NaN: not yet). */
        float stopped=Float.NaN,landedAt=Float.NaN;
        /** Whom its blow met (entity id, -1 no one), whether their guard took it, whether it landed, and where they stood (their middle). */
        int struck=-1;boolean guarded,hit;Vec3d struckAt;
        /** The world tick it is ready again. */
        long ready;
        /** Its shout (2.153.0). */
        final GoldSounds.Run sound=new GoldSounds.Run(SOUND);
        /**
         * (2.160.0) Drawn here as its user's key went down (the local player's, GoldCasts): its press's tick here (its
         * {@link #start} too), the server's start once told (MIN_VALUE: not yet), and the ready it had before (back to it
         * if the server never threw it).
         */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        /** (2.160.0) Whether it is the punch the server began at {@code s} (its start there: one drawn here knows it once told). */
        boolean is(long s){return start==s||serverStart==s;}
        Punch(long start,long serverAge,long received,float yaw,float aim,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.aim=aim;this.seed=seed;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        /** When it is back in its guard (seconds on its clock). */
        float end(){return Float.isNaN(stopped)?GUARDED:Math.min(GUARDED,stopped+CUT);}
        public boolean landed(){return !Float.isNaN(landedAt);}
        public boolean hit(){return hit;}
        public boolean guarded(){return guarded;}
        public int struck(){return struck;}
        public int seed(){return seed;}
        public float yaw(){return yaw;}
    }
    private static final Map<UUID,Punch> PUNCHES=new HashMap<>();
    /**
     * (2.160.0) The local player's overdrive as this client predicts it (engine.CastPrediction): begun here as R goes down
     * if it may (the stand out, its user free, no other skill of the stand's on, it ready again), the press going in the
     * engine's input; the server's word binds to it, one the server never threw stops short.
     */
    static final dev.sangwoo.celestialfall.engine.CastPrediction PREDICTION=dev.sangwoo.celestialfall.client.engine.EngineClient.register(
        new dev.sangwoo.celestialfall.engine.CastPrediction("gold_experience_overdrive",GoldPunch::undo));
    private static Object world;
    private static boolean heldR;
    private GoldPunch(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(GoldExperienceOverdrive.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();
            if(type==GoldExperienceOverdrive.OUT||type==GoldExperienceOverdrive.BACK){
                int id=b.readInt();Identifier dimension=b.readIdentifier();long now=b.readLong(),until=b.readLong();
                mc.execute(()->{if(MapClient.enabled()&&mc.world!=null&&mc.world.getRegistryKey().getValue().equals(dimension))SoulClient.told(mc,type==GoldExperienceOverdrive.OUT,id,now,until);});
                return;
            }
            UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat(),aim=b.readFloat();long ready=b.readLong();
            int struck=b.readInt();boolean guarded=b.readBoolean();long until=b.readLong();
            if(!Float.isFinite(yaw))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                if(world!=mc.world){PUNCHES.clear();world=mc.world;}
                event(mc,user,type,start,serverNow,yaw,aim,ready,struck,guarded,until);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{for(var p:PUNCHES.values())p.sound.stop(mc);PUNCHES.clear();world=null;heldR=false;}));
        ClientTickEvents.END_CLIENT_TICK.register(GoldPunch::tick);
    }
    /** The shouts, on their punches' clocks: loud for its user and whom it lands on. */
    private static void tick(MinecraftClient mc){
        if(mc.world==null||mc.isPaused())return;
        for(var e:PUNCHES.entrySet()){
            var p=e.getValue();float t=p.age(0);if(t>LENGTH+2)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(e.getKey())||mc.player.getId()==p.struck);
            p.sound.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos(),p.struckAt));
        }
    }
    private static void event(MinecraftClient mc,UUID id,int type,long start,long serverNow,float yaw,float aim,long ready,int struck,boolean guarded,long until){
        var p=PUNCHES.get(id);
        switch(type){
            case GoldExperienceOverdrive.PUNCH->{
                // (2.160.0) the local player's, predicted here: the punch drawn here that it is now knows the server's start;
                // one this client never drew is drawn from the word, as before, and the prediction takes it up
                boolean own=own(mc,id);
                if(own){
                    long here=PREDICTION.began(start,mc.world.getTime());
                    if(here==dev.sangwoo.celestialfall.engine.CastPrediction.NONE){PREDICTION.took(start,mc.world.getTime());p=PUNCHES.get(id);}
                    else if(p!=null&&p.here&&p.pressedAt==here){p.serverStart=start;p.ready=ready;return;}
                }
                if(p!=null)p.sound.cut();
                p=new Punch(start,serverNow-start,StandRush.ticks,yaw,aim,(int)(start*31+id.getLeastSignificantBits()));
                p.ready=ready;p.skin=GoldSkin.of(id);PUNCHES.put(id,p);begun(id,p);
            }
            case GoldExperienceOverdrive.LANDED->{
                if(p==null||!p.is(start))return;
                p.ready=ready;p.landedAt=GoldCasts.when(p.here,serverNow,start,p.age(0));p.struck=struck;p.guarded=guarded;p.hit=until>0;
                if(mc.world.getEntityById(struck) instanceof LivingEntity e)p.struckAt=e.getPos().add(0,e.getHeight()*.6,0);
            }
            case GoldExperienceOverdrive.STOPPED->{
                if(p==null)return;
                p.ready=ready;if(Float.isNaN(p.stopped))p.stopped=Math.max(0,p.age(0));
                if(!p.landed())p.sound.cut();
            }
            default->{}
        }
    }

    // ───────────────────────────── the pose ─────────────────────────────

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    /** How far wound up it is {@code t} seconds in (0 in its guard, 1 wound up). */
    static float wind(float t){return smooth(t/WOUND);}
    /** How far thrown its fist is (0 wound up, 1 at full stretch as the blow lands): faster and faster, fastest as it lands. */
    static float strike(float t){float u=MathHelper.clamp((t-LOAD)/(CONTACT-LOAD),0,1);return (float)Math.pow(u,1.6);}
    /** How far back in its guard it is after the blow (0 held out, 1 in its guard), or after it was stopped short at {@code stopped} (NaN: it was not). */
    static float back(float t,float stopped){
        float k=smooth((t-HELD)/(GUARDED-HELD));
        return Float.isNaN(stopped)?k:Math.max(k,smooth((t-stopped)/CUT));
    }
    /**
     * Adds the punch's stances {@code t} seconds into it into {@code w}: the guard, wound up, thrown, the guard again.
     * Stopped short at {@code stopped} it turns back to the guard from the pose it had got to then.
     */
    public static void stances(float t,float stopped,float[] w){
        float at=Float.isNaN(stopped)?t:Math.min(t,stopped);
        float wind=wind(at),strike=strike(at),back=back(t,stopped);
        w[GUARD]+=(1-wind)*(1-strike)*(1-back)+back;
        w[OVER_WIND]+=wind*(1-strike)*(1-back);
        w[OVER_PUNCH]+=strike*(1-back);
    }
    /** Whether punch {@code p} shows {@code t} seconds into it. */
    static boolean shows(Punch p,float t){return t>=0&&t<=p.end()+LINGER+RETURN;}
    /** How far round to the front of its user it is (0 at their shoulder, 1 in front). */
    static float engage(Punch p,float t){return StandPunch.burst(t/StandRush.RISE)*(1-smooth((t-p.end()-LINGER)/RETURN));}
    /** How much its fist's light has gathered {@code t} seconds in (0 to 1): up as it winds up, gone as it is thrown. */
    static float charge(Punch p,float t){
        float c=smooth((t-.05f)/.3f)*(1-strike(t));
        return Float.isNaN(p.stopped)?c:c*(1-smooth((t-p.stopped)/CUT));
    }
    /** How far in front of its user it stands for this punch (blocks): so that its fist at full stretch goes BITE into the first one in its way. */
    static float place(Punch p){
        if(Float.isNaN(p.aim))return AHEAD;
        return MathHelper.clamp(p.aim+BITE-fistReach(p.skin),NEAR,p.skin.far);
    }
    /** How far ahead of the stand's feet its right fist reaches as the blow lands (blocks, at its size 1). */
    static float fistReach(GoldSkin skin){return GoldRush.grown(skin,OVER_PUNCH,1,ARMS)[0];}
    /** Where its right fist's knuckles are {@code t} seconds in (blocks ahead, to its right and up from its feet, at its size 1). */
    static float[] fist(Punch p,float t){
        float[] w=new float[NAMES.size()];stances(t,p.stopped,w);
        float size=arms(p,t);float[] out=new float[3];
        for(int s:new int[]{GUARD,OVER_WIND,OVER_PUNCH}){
            if(w[s]<=0)continue;
            float[] f=GoldRush.grown(p.skin,s,1,size);
            for(int i=0;i<3;i++)out[i]+=f[i]*w[s];
        }
        return out;
    }
    /** How big its arms are {@code t} seconds in. */
    static float arms(Punch p,float t){return 1+(ARMS-1)*smooth(t/StandRush.RISE)*(1-back(t,p.stopped));}
    /**
     * Punch {@code p} this frame on a look that already holds the stand's pose (beside its user, or its rush's): the
     * punch's stances take over from it (and give way again as it goes back), its arms grow, and {@code shape} says
     * where it stands. Returns whether the punch shows.
     */
    static boolean pose(Punch p,float delta,GoldExperienceLook look,GoldRush.Shape shape,float[] scratch){
        float t=p.age(delta);if(!shows(p,t))return false;
        java.util.Arrays.fill(scratch,0);
        stances(t,p.stopped,scratch);
        float in=smooth(t/TAKE)*(1-smooth((t-p.end()-LINGER)/RETURN));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        float size=arms(p,t);
        look.armL=look.armL*(1-in)+size*in;look.armR=look.armR*(1-in)+size*in;
        shape.engage=engage(p,t);shape.yaw=p.yaw;shape.ahead=place(p);shape.raise=RAISE;shape.side=0;shape.inward=0;
        return true;
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    /** A punch begins to be drawn; (2.238.0) time can be erased out of it (King Crimson's clone struck: TimeSkips), once the server tells of it and until it is stopped short. */
    private static void begun(UUID id,Punch p){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.blow(id,dev.sangwoo.celestialfall.stand.GoldExperienceRules.OVER_CONTACT,dev.sangwoo.celestialfall.stand.GoldExperienceRules.OVER_LENGTH,
            ()->PUNCHES.get(id)!=p||!Float.isNaN(p.stopped)||p.here&&p.serverStart==Long.MIN_VALUE?-1:p.serverAge+StandRush.ticks-p.received,n->p.received-=n);
    }
    /** (2.160.0) Whether {@code id} is the local player's, its overdrive predicted here (the server takes the engine's input). */
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&GoldCasts.engine();}
    /**
     * (2.160.0) R pressed here: the local player's overdrive begins at once if it may as far as this client knows (the
     * stand out, its user free and no other skill of the stand's on, it ready again: the cooldown's edge left to the
     * server); a punch in flight stops short, as the server's request has it. What it did.
     */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();var old=PUNCHES.get(pl.getUuid());
        boolean free=StandManager.goldExperience(pl)&&GoldPresence.out(pl)&&GoldCasts.free();
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            GoldCombo.yieldTo(now);
            float yaw=MathHelper.wrapDegrees(pl.getYaw());UUID id=pl.getUuid();
            if(old!=null)old.sound.cut();
            var p=new Punch(now,0,StandRush.ticks,yaw,GoldCasts.aim(mc,yaw,false),(int)(now*31+id.getLeastSignificantBits()));
            p.here=true;p.pressedAt=now;p.prior=old==null?0:old.ready;p.ready=p.prior;p.skin=GoldSkin.of(id);
            PUNCHES.put(id,p);begun(id,p);
        }
        return did;
    }
    /** (2.160.0) An overdrive predicted here that the server never threw (CastPrediction: {@code start} its press's tick here): it stops short, its shout cut, its cooldown as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var p=PUNCHES.get(mc.player.getUuid());
        if(p==null||!p.here||p.pressedAt!=start||p.serverStart!=Long.MIN_VALUE)return;
        if(Float.isNaN(p.stopped))p.stopped=Math.max(0,p.age(0));
        p.sound.cut();p.ready=p.prior;
    }
    /** (2.160.0) Whether the local player's stand is throwing its overdrive punch now as far as this client knows (GoldCasts.busy: the server's GoldExperienceOverdrive.punching). */
    public static boolean localPunching(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var p=PUNCHES.get(mc.player.getUuid());
        return p!=null&&Float.isNaN(p.stopped)&&p.age(0)<dev.sangwoo.celestialfall.stand.GoldExperienceRules.OVER_LENGTH/20f;
    }
    /** (2.160.0) For the checks: this player's punch as drawn here or not ("here/bound@age", "word@age", "none") and its prediction's counters. */
    static String predictedDescribe(UUID id){
        var p=PUNCHES.get(id);
        return (p==null?"none":String.format(java.util.Locale.ROOT,p.here?(p.serverStart!=Long.MIN_VALUE?"bound@%.2f":"here@%.2f"):"word@%.2f",p.age(0)))+"["+GoldCasts.counters(PREDICTION)+"]";
    }
    /** This player's punch (null if none was heard). */
    public static Punch of(UUID id){return PUNCHES.get(id);}
    /** Everyone's punches that still show, with theirs. */
    static Map<UUID,Punch> all(){return PUNCHES;}
    /** The world tick this player's overdrive is ready again (0 if none was thrown). */
    public static long ready(UUID id){var p=PUNCHES.get(id);return p==null?0:p.ready;}
    /** This player's stand is not Gold Experience: its cooldown is gone, as the server forgets it. */
    public static void forget(UUID id){var p=PUNCHES.get(id);if(p!=null)p.ready=0;}
    /** For the checks: this player's punch as "age,landed,struck,guarded,hit,stopped,sounds", or null. */
    public static String describe(UUID id,float delta){
        var p=PUNCHES.get(id);if(p==null)return null;
        return String.format(java.util.Locale.ROOT,"%.2f,%d,%d,%d,%d,%d,%d",p.age(delta),p.landed()?1:0,p.struck,p.guarded?1:0,p.hit?1:0,Float.isNaN(p.stopped)?0:1,p.sound.heard());
    }

    /** R for Gold Experience's user on the map: the overdrive punch, if the stand is out. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=GLFW.GLFW_KEY_R||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldR)return false;heldR=false;return true;}
        if(heldR)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.goldExperience(mc.player))return false;
        heldR=true;
        boolean engine=GoldCasts.engine();
        if(GoldPresence.out(mc.player)&&CombatClient.combatInput()&&(engine||ClientPlayNetworking.canSend(GoldExperienceOverdrive.INPUT))){
            BotandCamera.prepareInteraction();
            // the way it goes is the way the player faces now: the turn goes to the server before the press
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            // (2.160.0) on the combat engine: begun here at once, the press sent with its number and this client's time; a
            // server without it is asked as before
            if(engine)dev.sangwoo.celestialfall.client.engine.EngineClient.skill(PREDICTION,dev.sangwoo.celestialfall.engine.SkillKeys.R,0,null,predict(mc));
            else ClientPlayNetworking.send(GoldExperienceOverdrive.INPUT,PacketByteBufs.empty());
        }
        return true;
    }
}
