package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonPunch;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * King Crimson's R on the client: its key, tapped and held, its cooldown, and the tap, its strong punch (2.235.0; the
 * server's KingCrimsonPunch judges it, and KingCrimsonRules has the user's words: "그냥 R을 누르면 적에게 강펀치를 날리고
 * 배가 동그라미 모양으로 뚫려 그리고 출혈"). Let go within R_HOLD ticks R is the tap, held that long the hold ({@link
 * CrimsonErase}); it begins here at once (the combat engine's prediction, one for both), everyone's are drawn from the
 * server's word, and all of it is a function of the punch's own clock:
 * <ul>
 * <li>the stand comes round to the front of its user and stands there, right before them on the line to the one it will
 * strike, facing straight down it and following them, wound up behind its right fist ({@link CrimsonMoves#PUNCH});
 * <li>it lunges, and its arm goes right through the middle of their belly as the server lands the blow
 * ({@link CrimsonMoves#MEETS}): where it stands is found from where they are, so that it is their very middle, however far
 * off, to a side, high or low they are;
 * <li>from there on it stays where it struck, its user free to walk off, while they hang on its arm and fly off it, and
 * tears its arm back out of the place; then it goes back to its user's shoulder.
 * </ul>
 * Stopped short (its user struck, the stand gone in, the server never threw it), it lets go of the blow where it is and
 * floats back.
 * <p>
 * The blow's sound is the mod's own strong punch's, as Stone Free's is, and with it, where it goes through them, blood's
 * (both of them recordings the mod had).
 */
public final class CrimsonPunch {
    /** Seconds: the pose it had gives way to it; it leaves its place at its user's shoulder and stands before them; it follows whom it is for only this long at first (its turn comes on over it). */
    static final float TAKE=.12f,RISE=.2f,TURNS=.16f;
    /** Seconds on its clock: the lunge (all but a last bit of it by MEETS), it goes back to its user's shoulder and is there. */
    static final float LUNGE=CrimsonMoves.GOES-.005f,LUNGED=.68f,BACK_FROM=1.02f,BACK=1.46f;
    /** Stopped short, seconds until it has let go of the blow and is back. */
    static final float CUT=.2f,CUT_BACK=.45f;
    /**
     * Where it strikes from, this and all it does with its hands before its user (its basic attack, its E): right before
     * them, on the line to whom it strikes, straight on down it, as every other stand does (2.244.1, user: "근데 다른
     * 스탠드들은 플레이어 바로 앞에 나와서 때리는데 킹크림슨만 옆에서 때리네"; until then it stood to their right front, turned 36 to 70
     * degrees in across their line). No nearer its user than NEAR blocks, as the others' rushes (someone close it strikes
     * on through), and no further out from them than FAR, a little more than those go, for its arms are shorter than theirs:
     * for someone further off still its hand only just comes to them.
     */
    static final float NEAR=StandRush.NEAR,FAR=StandRush.FAR+.3f;
    /** How far before its user it stands as a blow lands (blocks), where it would have to be {@code at} for its hand to be on them; no nearer its user than NEAR and the {@code least} of a step in from there, no further out than {@code most}. */
    static float before(double at,float least,float most){return (float)MathHelper.clamp(at,NEAR+least,most);}
    /** For this one: its arm is to be through them, so it may come nearer its user than NEAR as it lands (the other strong punches': their NEAR); wound up it is STEPS nearer them than where it strikes from, no nearer than WOUND_NEAR (its fist drawn back does not touch them), no further out than WOUND_AT (blocks). */
    static final float CLOSE=.85f,STEPS=1f,WOUND_NEAR=.9f,WOUND_AT=1.3f;
    /** With no one in its way it strikes this far ahead of its user (blocks, to where the middle of someone would be). */
    static final float NO_ONE=2.15f;
    /** How far up a body its arm goes through (of its height), and how far off its own height that may take it (blocks, down and up). */
    static final float BELLY=.537f,DOWN=-.45f,HIGH=1.6f;
    /** The blow's sound as Stone Free's strong punch has it (StonePunch.BLOW_LEAD), and how loud it and the blood's are. */
    static final float BLOW_LEAD=StonePunch.BLOW_LEAD,BLOW_VOLUME=1f,BLOOD_VOLUME=.9f;
    /** How hard its blow shakes the camera of its user and of whom it strikes (degrees; the other strong punches' 1.1: this one goes through them), how long it takes to die away, and how much of it a guard leaves. */
    static final float SHAKE=1.5f,SHAKE_TAU=.1f,SHAKE_GUARDED=.45f;

    /** A punch as heard. */
    public static final class Punch {
        public final long start;final long serverAge;long received;final float yaw,aim;final int seed;
        /** Its clock (seconds) when it was stopped short (NaN: it was not) and when its blow landed (NaN: not yet). */
        float stopped=Float.NaN,landedAt=Float.NaN;
        /** Whom its blow met (entity id, -1 no one), what it did (KingCrimsonPunch's), and where they stood as it landed. */
        int struck=-1,did;Vec3d struckFeet;
        /** Whom this client found first in its way as it began (entity id, -1 no one): it turns to them until the blow. */
        int target=-1;
        /** Where they last stood here (null: never seen), and their height. */
        Vec3d last;float height=1.8f;
        /** From the blow on: where it was struck from (its user's feet then), which way, how far they were from there and how much higher they stood (null: not yet). */
        Vec3d pin;float pinYaw,pinFar=NO_ONE;double pinUp;
        /** Where its blow landed (their belly, or where its fist went with no one there), fixed as it is first drawn landed: its burst plays there. */
        Vec3d hitAt;
        /** Its fist's knuckles and its shoulder this frame (the world's), and the frame they were set in. */
        Vec3d fist,shoulder;long frame=-1;
        StandAttack.Heavy blow;boolean blowAsked,blowJudged,bled;
        /** Which parts of its blood have been thrown here (CrimsonPunchFx). */
        int thrown;
        /** (2.236.0) Thrown in the time its user erased (CrimsonClone): on their own screen alone, through everyone. */
        boolean apart;
        /** Drawn here as its user's key went up (the local player's): its press's tick here, the server's start once told (MIN_VALUE: not yet). */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE;
        boolean is(long s){return start==s||serverStart==s;}
        Punch(long start,long serverAge,long received,float yaw,float aim,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.yaw=yaw;this.aim=aim;this.seed=seed;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        /** When it is back at its user's shoulder (seconds on its clock). */
        float end(){return Float.isNaN(stopped)?Math.max(BACK,CrimsonMoves.HOME):Math.min(Math.max(BACK,CrimsonMoves.HOME),stopped+CUT_BACK);}
        /** The way its stand faces and its arm goes (degrees). */
        float strikes(){return MathHelper.wrapDegrees(pin!=null||last!=null?pinYaw:yaw);}
        public boolean landed(){return !Float.isNaN(landedAt);}
        /** Whether it got through to whom it met (through them, or through their guard). */
        public boolean hit(){return did==KingCrimsonPunch.STRUCK||did==KingCrimsonPunch.GUARDED;}
        public boolean guarded(){return did==KingCrimsonPunch.GUARDED||did==KingCrimsonPunch.PERFECT;}
        public int struck(){return struck;}
        public int did(){return did;}
        public int seed(){return seed;}
        public float yaw(){return yaw;}
        public float stopped(){return stopped;}
        public float landedAt(){return landedAt;}
    }
    /** R's rest for one user as the server last told it: the world tick it is ready again, and whether it was the hold that began it. */
    private static final class Rest {long ready;boolean held;}
    private static final Map<UUID,Punch> PUNCHES=new HashMap<>();
    private static final Map<UUID,Rest> RESTS=new HashMap<>();
    /** R's, tapped and held: a press the server never took is taken back, whichever it was drawn as. */
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("king_crimson_r",CrimsonPunch::undo));
    private static Object world;
    private static boolean heldR,asked;private static long downAt;
    private static long frames;
    private CrimsonPunch(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(KingCrimsonPunch.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();
            UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat(),aim=b.readFloat();long ready=b.readLong();
            int struck=b.readInt(),did=b.readByte();
            if(!Float.isFinite(yaw))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                event(mc,user,type,start,serverNow,yaw,aim,ready,struck,did);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear(mc);world=null;}));
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonPunch::tick);
    }
    private static void clear(MinecraftClient mc){
        for(var p:PUNCHES.values())if(p.blow!=null)mc.getSoundManager().stop(p.blow);
        PUNCHES.clear();RESTS.clear();PREDICTION.clear();heldR=asked=false;
    }
    /** Another world than what is kept here was of: all of it is let go (asked every tick, as R goes down and as the server's word comes: StonePunch.changed says why). */
    static void changed(MinecraftClient mc){
        if(world==mc.world)return;
        clear(mc);world=mc.world;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null)return;
        changed(mc);
        // R held long enough is the hold: it is asked for at once, without waiting for the key to come up
        if(heldR&&!asked&&StandRush.ticks-downAt>=KingCrimsonRules.R_HOLD){asked=true;if(mc.player!=null&&mc.currentScreen==null&&usable(mc))send(mc,true);}
        if(heldR&&(mc.player==null||mc.currentScreen!=null))heldR=asked=false;
        if(mc.isPaused())return;
        for(var e:PUNCHES.entrySet()){
            var p=e.getValue();float t=p.age(0);if(t>CrimsonMoves.HOME+2)continue;
            var user=mc.world.getPlayerByUuid(e.getKey());
            boolean ours=mc.player!=null&&(mc.player.getUuid().equals(e.getKey())||mc.player.getId()==p.struck);
            float volume=GoldSounds.volume(mc,ours,user==null?null:user.getPos(),p.struckFeet);
            blow(mc,p,user,t,volume);
            // blood, as it goes through them and as its arm comes out of them
            if(!p.bled&&p.landed()&&p.did==KingCrimsonPunch.STRUCK&&t+.026f>=p.landedAt){
                p.bled=true;GoldSounds.play(mc,"crazy_diamond_blood_splat",volume*BLOOD_VOLUME,1);
            }
        }
    }
    /** The blow's sound on a punch's clock (StonePunch.blow): begun silent BLOW_LEAD before its fist lands, and heard if it strikes someone, by this client's own judgement a tick before and then by the server's word. */
    private static void blow(MinecraftClient mc,Punch p,PlayerEntity user,float t,float volume){
        if(!p.blowAsked&&t+.026f>=CrimsonMoves.MEETS-BLOW_LEAD){
            p.blowAsked=true;
            if(Float.isNaN(p.stopped)&&t<CrimsonMoves.MEETS&&volume*BLOW_VOLUME>.01f){
                p.blow=new StandAttack.Heavy(dev.sangwoo.celestialfall.CelestialFall.id("star_platinum_heavy_hit"),true,volume*BLOW_VOLUME);
                mc.getSoundManager().play(p.blow);
                if(p.landed())p.blow.strike(p.hit());
            }
        }
        if(p.blow!=null&&!p.blowJudged&&t+.026f>=CrimsonMoves.MEETS-.05f){
            p.blowJudged=true;
            if(!p.landed()&&Float.isNaN(p.stopped))p.blow.strike(first(mc,user,p.yaw)!=null);
        }
    }
    private static void event(MinecraftClient mc,UUID id,int type,long start,long serverNow,float yaw,float aim,long ready,int struck,int did){
        rest(id,ready,false);
        var p=PUNCHES.get(id);
        switch(type){
            case KingCrimsonPunch.PUNCH->{
                // the local player's, predicted here: the punch drawn here that it is now knows the server's start; one
                // this client never drew is drawn from the word, and the prediction takes it up
                if(own(mc,id)){
                    long here=PREDICTION.began(start,mc.world.getTime());
                    if(here==CastPrediction.NONE){PREDICTION.took(start,mc.world.getTime());p=PUNCHES.get(id);}
                    else if(p!=null&&p.here&&p.pressedAt==here){p.serverStart=start;return;}
                }
                if(p!=null&&p.blow!=null)p.blow.fade();
                p=new Punch(start,serverNow-start,StandRush.ticks,yaw,aim,(int)(start*31+id.getLeastSignificantBits()));
                var user=mc.world.getPlayerByUuid(id);var first=user==null?null:first(mc,user,yaw);
                p.target=first==null?-1:first.getId();
                PUNCHES.put(id,p);begun(id,p);
            }
            case KingCrimsonPunch.LANDED->{
                if(p==null||!p.is(start))return;
                p.landedAt=GoldCasts.when(p.here,serverNow,start,p.age(0));p.struck=struck;p.did=did;
                // its blow sounds if it got through to someone (this client's guess until now)
                if(p.blow!=null){p.blow.strike(p.hit());p.blowJudged=true;}
                if(mc.world.getEntityById(struck) instanceof LivingEntity e){p.struckFeet=e.getPos();p.height=e.getHeight();if(p.pin==null)p.target=struck;}
            }
            case KingCrimsonPunch.STOPPED->{
                if(p==null)return;
                if(Float.isNaN(p.stopped))p.stopped=Math.max(0,p.age(0));
                if(!p.landed()&&p.blow!=null)p.blow.fade();
            }
            default->{}
        }
    }

    /** A punch begins to be drawn; (2.238.0) time can be erased out of it (another King Crimson's clone struck: TimeSkips), once the server tells of it and until it is stopped short. */
    private static void begun(UUID id,Punch p){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.blow(id,dev.sangwoo.celestialfall.stand.KingCrimsonRules.PUNCH_CONTACT,dev.sangwoo.celestialfall.stand.KingCrimsonRules.PUNCH_LENGTH,
            ()->p.here&&p.serverStart==Long.MIN_VALUE||!Float.isNaN(p.stopped)||PUNCHES.get(id)!=p?-1:p.serverAge+StandRush.ticks-p.received,n->p.received-=n);
    }

    // ───────────────────────────── the cooldown (the hold's too) ─────────────────────────────

    static void rest(UUID id,long ready,boolean held){var r=RESTS.computeIfAbsent(id,k->new Rest());r.ready=ready;r.held=held;}
    /** The world tick this player's R is ready again (0 if none was used). */
    public static long ready(UUID id){var r=RESTS.get(id);return r==null?0:r.ready;}
    /** Whether it was the hold that their R last rested for. */
    public static boolean held(UUID id){var r=RESTS.get(id);return r!=null&&r.held;}
    /** This player's stand is not King Crimson: its cooldown is gone, as the server forgets it. */
    public static void forget(UUID id){var r=RESTS.get(id);if(r!=null)r.ready=0;}

    // ───────────────────────────── the pose ─────────────────────────────

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    static boolean shows(Punch p,float t){return t>=0&&t<=p.end();}
    /** How much of the skill it has {@code t} seconds in (0 to 1): on as it begins, let go of as it is over or was stopped at {@code stopped} (NaN: it was not). */
    static float has(float t,float stopped){
        float k=smooth(t/TAKE)*(1-smooth((t-CrimsonMoves.HOME+.2f)/.25f));
        return Float.isNaN(stopped)?k:Math.min(k,smooth(Math.min(t,stopped)/TAKE)*(1-smooth((t-stopped)/CUT)));
    }
    /** How far from its user's shoulder to its place for the punch it is (0 to 1). */
    static float engage(float t,float stopped){
        float k=StandPunch.burst(t/RISE)*(1-smooth((t-BACK_FROM)/(BACK-BACK_FROM)));
        return Float.isNaN(stopped)?k:Math.min(k,StandPunch.burst(Math.min(t,stopped)/RISE)*(1-smooth((t-stopped)/CUT_BACK)));
    }
    /** How far it has lunged from where it stood wound up to where it strikes from (0 to 1). */
    static float lunged(float t){return StandPunch.burst((t-LUNGE)/(LUNGED-LUNGE));}
    /** How far up from someone's feet its arm goes through them, {@code height} tall. */
    static double belly(double height){return height*BELLY;}
    /**
     * Where it stands {@code t} seconds in for one whose middle is {@code far} blocks from its user and whose feet are
     * {@code up} blocks above theirs, {@code height} tall: {blocks ahead of its user towards them, blocks to its user's
     * right, blocks above where it floats beside them}. It stands right before its user on their line ({@link #before}),
     * wound up a step back towards them; at the blow the point of its arm that is to be in their middle is there (its arm
     * is a little to its right, so it stands that much to their left).
     */
    static float[] stands(float t,float far,double up,double height){
        float[] through=CrimsonMoves.through(KingCrimsonStance.THROUGH);
        float strikes=MathHelper.clamp(far-through[0],CLOSE,FAR),wound=Math.min(strikes,MathHelper.clamp(strikes-STEPS,WOUND_NEAR,WOUND_AT));
        float raise=(float)MathHelper.clamp(up+belly(height)-through[2]-StandPresence.UP,DOWN,HIGH);
        return new float[]{strikes+(wound-strikes)*(1-lunged(t)),-through[1],raise*smooth((t-.26f)/(CrimsonMoves.MEETS-.26f))};
    }
    /** How strongly its light gathers and flares {@code t} seconds in (0 to 1): up as it winds up, most at the blow, dying after it. */
    static float gathers(float t,float stopped){
        float k=.75f*smooth((t-.06f)/.34f)*(1-smooth((t-CrimsonMoves.MEETS)/.5f))+.25f*StandPunch.kick(t,CrimsonMoves.MEETS,.16f);
        return Float.isNaN(stopped)?k:k*(1-smooth((t-stopped)/CUT));
    }
    /** How much brighter its aura burns for it than at rest. */
    static float glow(Punch p,float t){return .8f*gathers(t,p.stopped);}

    /** What the punch has the stand do this frame: its stances (its track) over the pose it had, and its place. Returns whether it shows. */
    static boolean pose(Punch p,PlayerEntity user,float delta,KingCrimsonLook look,GoldRush.Shape shape){
        float t=p.age(delta);if(!shows(p,t))return false;
        float has=has(t,p.stopped);
        take(look,CrimsonMoves.PUNCH,Float.isNaN(p.stopped)?t:Math.min(t,p.stopped),has);
        place(p,user,delta,t,shape);
        return true;
    }
    /** A skill's track on a look: whatever stance it had gives way to the one at rest, which the track turns, {@code has} of it ((2.244.0) over the skill it was at: KingCrimsonLook.lay). */
    static void take(KingCrimsonLook look,int skill,float into,float has){
        for(int i=0;i<look.weights.length;i++)look.weights[i]*=1-has;
        look.weights[KingCrimsonStance.IDLE]+=has;
        look.lay(skill,into,has);
    }
    private static void place(Punch p,PlayerEntity user,float delta,float t,GoldRush.Shape shape){
        var mc=MinecraftClient.getInstance();
        shape.engage=engage(t,p.stopped);shape.inward=0;shape.lean=0;shape.pin=0;
        boolean blow=t>=CrimsonMoves.MEETS&&Float.isNaN(p.stopped)||p.pin!=null;
        if(!blow){
            var home=user.getLerpedPos(delta);
            var e=p.target<0||mc.world==null?null:mc.world.getEntityById(p.target);
            if(e instanceof LivingEntity l&&l.isAlive()){p.last=l.getLerpedPos(delta);p.height=l.getHeight();}
            aim(p,home,t);
        }else if(p.pin==null){
            // the blow: where it is struck from, and at whom, is the world's from here on
            var home=user.getLerpedPos(delta);
            var e=p.target<0||mc.world==null?null:mc.world.getEntityById(p.target);
            if(e instanceof LivingEntity l){p.last=l.getLerpedPos(delta);p.height=l.getHeight();}
            aim(p,home,t);p.pin=home;
        }
        float[] at=stands(t,p.pinFar,p.pinUp,p.height);
        if(p.pin!=null)shape.pin(p.pin,1);
        shape.yaw=p.strikes();shape.ahead=(float)Math.hypot(at[0],at[1]);shape.side=(float)Math.toDegrees(Math.atan2(at[1],at[0]));shape.raise=at[2];
    }
    /** Which way and how far off whom it is for is from {@code home} (its user's feet), and how much higher: into the punch. */
    private static void aim(Punch p,Vec3d home,float t){
        if(p.last==null){p.pinYaw=p.yaw;p.pinFar=NO_ONE;p.pinUp=0;return;}
        double dx=p.last.x-home.x,dz=p.last.z-home.z,far=Math.hypot(dx,dz);
        float bearing=far<.3?p.yaw:(float)Math.toDegrees(Math.atan2(-dx,dz));
        p.pinYaw=p.yaw+MathHelper.clamp(MathHelper.wrapDegrees(bearing-p.yaw),-75,75)*smooth(t/TURNS);
        p.pinFar=(float)Math.min(far,StarPlatinumRules.REACH_BIG+1);p.pinUp=p.last.y-home.y;
    }
    /** Where its fist's knuckles and its shoulder are this frame, once its body is put where it stands (CrimsonPresence): for its light, and where its blow lands. */
    static void drawn(Punch p,float delta,Vec3d at,float yaw,float scale){
        float t=p.age(delta);p.frame=frames;
        float u=Float.isNaN(p.stopped)?t:Math.min(t,p.stopped);
        p.fist=world(at,yaw,scale,CrimsonMoves.along(CrimsonMoves.PUNCH,u,false));
        p.shoulder=world(at,yaw,scale,CrimsonMoves.along(CrimsonMoves.PUNCH,u,true));
        if(p.hitAt==null&&p.landed()&&t>=p.landedAt)p.hitAt=p.last!=null?p.last.add(0,belly(p.height),0):p.fist;
    }
    /** A place on its body ({blocks ahead of its feet, to its right, up from them, at its size 1}) in the world, its feet at {@code at}, facing {@code yaw}. */
    static Vec3d world(Vec3d at,float yaw,float scale,float[] on){
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
        return at.add((fx*on[0]-fz*on[1])*scale,on[2]*scale,(fz*on[0]+fx*on[1])*scale);
    }
    /** The first one in the punch's way as this client sees them (the server's KingCrimsonPunch.first, as they stand here now), or null. */
    static LivingEntity first(MinecraftClient mc,PlayerEntity user,float yaw){
        if(user==null||mc.world==null)return null;
        var at=user.getPos();var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StarPlatinumRules.REACH_BIG+2),e->
            e!=user&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            var d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!KingCrimsonRules.punchLane(ahead,d.dotProduct(right),d.y,half)||!user.canSee(e))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }

    // ───────────────────────────── whom it strikes ─────────────────────────────

    /**
     * The limbs of whom its fist went through (players and the training dummies, whose limbs are the motion rig's), on the
     * pose they had: folded over the arm for as long as they hang on it, their arms and legs flung out ahead of them, and so
     * they fly off it, their body opening again as they come down.
     */
    public static dev.sangwoo.celestialfall.combat.MotionPose limbs(LivingEntity e,dev.sangwoo.celestialfall.combat.MotionPose pose,float delta){
        if(PUNCHES.isEmpty()||e==null)return pose;
        for(var p:PUNCHES.values()){
            if(p.struck!=e.getId()||p.did!=KingCrimsonPunch.STRUCK||!p.landed())continue;
            float v=p.age(delta)-p.landedAt;if(v<0||v>FOLDED_OVER)continue;
            float off=KingCrimsonRules.PUNCH_THROWS/20f,time=(e.age+delta)/20f;
            var hit=dev.sangwoo.celestialfall.combat.MotionPose.blend(folded(time),flying(time),smooth((v-off)/.16f));
            return dev.sangwoo.celestialfall.combat.MotionPose.blend(pose,hit,smooth(v/.035f)*(1-smooth((v-FOLDED_OVER+.3f)/.3f)));
        }
        return pose;
    }
    /** How long (seconds from the blow) their limbs are its blow's. */
    static final float FOLDED_OVER=.95f;
    /** Folded over its arm: bent at the waist round it, the head down, the arms and the legs thrown forward along it. */
    static dev.sangwoo.celestialfall.combat.MotionPose folded(float time){
        float f=(float)Math.sin(time*47);
        var p=new dev.sangwoo.celestialfall.combat.MotionPose();
        p.rot(dev.sangwoo.celestialfall.combat.MotionPose.HEAD,28+2*f,3,0);
        p.rot(dev.sangwoo.celestialfall.combat.MotionPose.BODY,38,2,0);
        p.rot(dev.sangwoo.celestialfall.combat.MotionPose.RIGHT_ARM,-96+4*f,8,10).rot(dev.sangwoo.celestialfall.combat.MotionPose.LEFT_ARM,-86-4*f,-8,-14);
        p.elbow[0]=-12;p.elbow[1]=-18;
        p.rot(dev.sangwoo.celestialfall.combat.MotionPose.RIGHT_LEG,-46,3,4).rot(dev.sangwoo.celestialfall.combat.MotionPose.LEFT_LEG,-34,-3,-5);
        p.knee[0]=26;p.knee[1]=20;
        return p;
    }
    /** Flying off it: still bent round where it went through them, the arms and the legs trailing. */
    static dev.sangwoo.celestialfall.combat.MotionPose flying(float time){
        float a=(float)Math.sin(time*19),b=(float)Math.sin(time*23+1.4f);
        var p=new dev.sangwoo.celestialfall.combat.MotionPose();
        p.rot(dev.sangwoo.celestialfall.combat.MotionPose.HEAD,18+3*a,4,3*b);
        p.rot(dev.sangwoo.celestialfall.combat.MotionPose.BODY,24,3*a,2);
        p.rot(dev.sangwoo.celestialfall.combat.MotionPose.RIGHT_ARM,-72+7*a,0,26+4*b).rot(dev.sangwoo.celestialfall.combat.MotionPose.LEFT_ARM,-60+7*b,0,-30-4*a);
        p.elbow[0]=-16;p.elbow[1]=-24;
        p.rot(dev.sangwoo.celestialfall.combat.MotionPose.RIGHT_LEG,-52+5*b,4,7).rot(dev.sangwoo.celestialfall.combat.MotionPose.LEFT_LEG,-34+5*a,-4,-7);
        p.knee[0]=38+5*a;p.knee[1]=28+5*b;
        return p;
    }

    // ───────────────────────────── the camera ─────────────────────────────

    /** How hard this client's camera shakes for these now (degrees, 0 if none; KagenoCamera): its user's and whom it struck, as its blow lands on someone. */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return 0;
        float most=0;
        for(var e:PUNCHES.entrySet()){
            var p=e.getValue();
            if(!e.getKey().equals(mc.player.getUuid())&&p.struck!=mc.player.getId())continue;
            most=Math.max(most,shake(p.age(delta),p.landedAt,p.did,p.stopped));
        }
        return most;
    }
    static float shake(float t,float landedAt,int did,float stopped){
        if(Float.isNaN(landedAt)||did!=KingCrimsonPunch.STRUCK&&did!=KingCrimsonPunch.GUARDED||!Float.isNaN(stopped)&&stopped<landedAt||t>landedAt+.8f)return 0;
        return SHAKE*(did==KingCrimsonPunch.GUARDED?SHAKE_GUARDED:1)*DiamondRushHits.bump(t,landedAt,SHAKE_TAU);
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    /** A frame begins (CrimsonPresence): what {@link #drawn} sets is this frame's. */
    static void frame(){frames++;}
    static long frames(){return frames;}
    /** Whether its stand was drawn this frame (its {@code fist} and {@code shoulder} are this frame's). */
    static boolean drawn(Punch p){return p.frame==frames&&p.fist!=null;}
    public static Punch of(UUID id){return PUNCHES.get(id);}
    static Map<UUID,Punch> all(){return PUNCHES;}
    /** Whether the server takes King Crimson's R (KingCrimsonPunch.ENGINE) through the engine's input. */
    static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(KingCrimsonPunch.ENGINE);}
    /** Whether {@code id} is the local player's, its R predicted here. */
    static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&engine();}
    /** Whether the local player's stand is throwing this punch now as far as this client knows (the server's KingCrimsonPunch.punching). */
    public static boolean localPunching(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var p=PUNCHES.get(mc.player.getUuid());
        return p!=null&&Float.isNaN(p.stopped)&&p.age(0)<CrimsonMoves.HOME;
    }
    /** For the checks: this player's punch as "age,landed,struck,did,stopped", or null. */
    public static String describe(UUID id,float delta){
        var p=PUNCHES.get(id);if(p==null)return null;
        return String.format(java.util.Locale.ROOT,"%.2f,%d,%d,%d,%d",p.age(delta),p.landed()?1:0,p.struck,p.did,Float.isNaN(p.stopped)?0:1);
    }
    /** For the checks: this player's punch as drawn here or not and R's prediction's counters. */
    public static String predictedDescribe(UUID id){
        var p=PUNCHES.get(id);
        return (p==null?"none":String.format(java.util.Locale.ROOT,p.here?(p.serverStart!=Long.MIN_VALUE?"bound@%.2f":"here@%.2f"):"word@%.2f",p.age(0)))+"["+GoldCasts.counters(PREDICTION)+"]";
    }
    /** For the checks: this player's punch's knuckles, its shoulder and where its blow landed as last drawn (the world's; the last null if it has not), or null. */
    public static Vec3d[] drawnAt(UUID id){var p=PUNCHES.get(id);return p==null||p.fist==null?null:new Vec3d[]{p.fist,p.shoulder,p.hitAt};}

    // ───────────────────────────── R ─────────────────────────────

    /** R for King Crimson's user on the map: let go within R_HOLD ticks, the tap (its strong punch); held that long, the hold (the time erased). Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();
        if(key!=GLFW.GLFW_KEY_R||mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){
            if(!heldR)return false;
            if(!asked&&mc.currentScreen==null&&usable(mc))send(mc,false);
            heldR=asked=false;return true;
        }
        if(heldR)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.kingCrimson(mc.player))return false;
        heldR=true;asked=false;downAt=StandRush.ticks;return true;
    }
    private static boolean usable(MinecraftClient mc){return MapClient.enabled()&&StandManager.kingCrimson(mc.player)&&CrimsonPresence.out(mc.player)&&CombatClient.combatInput();}
    private static void send(MinecraftClient mc,boolean hold){
        if(!engine()||mc.player==null||mc.world==null)return;
        changed(mc);
        // (2.236.0) in the time they erased it is on their own screen alone: nothing is sent
        if(CrimsonClone.localAway()){if(!hold)apart(mc);return;}
        // the server judges it by the way they face as it takes the key: it is told that way first
        BotandCamera.prepareInteraction();
        mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
        EngineClient.skill(PREDICTION,SkillKeys.R,hold?SkillKeys.HOLD:SkillKeys.TAP,null,hold?CrimsonErase.predict(mc):predict(mc));
    }
    /**
     * (2.236.0) R tapped in the time they erased (CrimsonClone; user: "공격해도 주먹이나 스킬이 적을 관통해서 데미지가 안 들어감"):
     * their stand throws it before them on their own screen alone, through whoever is there; it meets no one, makes no sound
     * of meeting anyone, and spends no cooldown. Only one whose R is ready throws it.
     */
    private static void apart(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();
        if(!free(mc)||now<ready(id))return;
        BotandCamera.prepareInteraction();CrimsonCombo.yieldTo(now);
        float yaw=MathHelper.wrapDegrees(pl.getYaw());
        var old=PUNCHES.get(id);if(old!=null&&old.blow!=null)old.blow.fade();
        var p=new Punch(now,0,StandRush.ticks,yaw,0,(int)(now*31+id.getLeastSignificantBits()));
        p.apart=true;p.blowAsked=p.blowJudged=true;PUNCHES.put(id,p);
    }
    /** (2.236.0) They are out of the time they erased: a punch thrown in it stops where it is. */
    static void apartOver(){
        var mc=MinecraftClient.getInstance();var p=mc.player==null?null:PUNCHES.get(mc.player.getUuid());
        if(p!=null&&p.apart&&Float.isNaN(p.stopped)&&p.age(0)<CrimsonMoves.HOME)p.stopped=Math.max(0,p.age(0));
    }
    /** Whether R may begin here as far as this client knows (the stand out, its user free as the engine has it, a bare punch under way no hindrance, neither of the two on; the cooldown apart). */
    static boolean free(MinecraftClient mc){
        var p=mc.player;
        return StandManager.kingCrimson(p)&&CrimsonPresence.out(p)&&EngineClient.free()&&!StandRush.localRushing()&&!localPunching()&&!CrimsonErase.localErasing();
    }
    /** R tapped here: the punch begins at once if it may (the cooldown's edge left to the server). What it did. */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();
        int did=PREDICTION.press(now,free(mc),GoldCasts.ready(ready(id)));
        if(GoldCasts.started(did)){
            CrimsonCombo.yields();
            float yaw=MathHelper.wrapDegrees(pl.getYaw());
            var old=PUNCHES.get(id);if(old!=null&&old.blow!=null)old.blow.fade();
            var first=first(mc,pl,yaw);
            var p=new Punch(now,0,StandRush.ticks,yaw,StonePunch.aim(mc,pl,yaw,first),(int)(now*31+id.getLeastSignificantBits()));
            p.here=true;p.pressedAt=now;p.target=first==null?-1:first.getId();
            PUNCHES.put(id,p);begun(id,p);
        }
        return did;
    }
    /** An R predicted here that the server never began (CastPrediction: {@code start} its press's tick here): it stops short. */
    static void undo(long start){
        CrimsonErase.undo(start,false);
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var p=PUNCHES.get(mc.player.getUuid());
        if(p==null||!p.here||p.pressedAt!=start||p.serverStart!=Long.MIN_VALUE)return;
        if(Float.isNaN(p.stopped))p.stopped=Math.max(0,p.age(0));
        if(p.blow!=null)p.blow.fade();
    }
}
