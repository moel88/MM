package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.client.kageno.HealNumbers;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StoneFreeBody;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/**
 * Stone Free's Y as it is seen, and its key (2.202.0; StoneFreeRules has the user's words, what was asked and answered,
 * and the numbers). The server runs both skills (StoneFreeBody); here is what everyone near sees of them, each on its own
 * clock:
 * <ul>
 * <li>Y tapped, the thread body. Its user's own body comes loose into thin thread in four places (StoneBodyFeature: one
 * for each basic attack that may still go through it, so what is left can be read off the body), and where a basic
 * attack comes a hole opens in it, the blow goes through, and the hole winds shut again. The body winds back whole as it
 * ends.</li>
 * <li>Y held, the sewing. Thread runs through their body stitch by stitch for a second, is drawn tight as it heals
 * them, and the stitches sink in. Cut short, the thread comes out again.</li>
 * </ul>
 * The key: Y down starts a count; let go within StoneFreeRules.Y_HOLD ticks it is the tap, still down then it is the
 * hold (Gold Experience's Y's way). Both begin here at once as the key says (engine.CastPrediction, one each: the
 * engine numbers every press), the server's word binding to what is drawn here; one the server never began is taken
 * back. Everything drawn is a function of these clocks.
 */
public final class StoneBody {
    /** The thread body, seconds: its thread comes loose as it begins, and winds back as it ends (or as one of its places is used up). */
    static final float LOOSEN=.5f,WIND=.45f;
    /**
     * (2.203.0) The whole body, seconds: it comes undone into thread from the neck down as it begins, and winds shut as it
     * ends; and as a basic attack goes through it, it is thrown wider for a moment (up, then settling).
     */
    static final float UNDO=.55f,REDO=.5f,PULSE_UP=.05f,PULSE_DOWN=.6f,FLUNG_OUT=.1f,FLUNG_BACK=.5f;
    /** A hole, seconds: it opens, stays open (longer while more blows of the same basic attack come through), and winds shut. */
    static final float HOLE_OPEN=.09f,HOLE_HELD=.45f,HOLE_SHUT=.6f,HOLE_AGAIN=.22f;
    /** The sewing, seconds: the last stitch is in (the rest of its second it is drawn tight), and how long the stitches take to sink in once healed, or to come out cut short. */
    static final float STITCHED=.78f,SEW_LENGTH=StoneFreeRules.SEW_LENGTH/20f,SINK=.6f,UNPICK=.3f;
    /** How long with no word of a thread body before it is taken to be over (ticks: the server tells of it each second). */
    static final int SILENT=50;

    /** A hole a basic attack went through. */
    public static final class Hole {
        /** Which of the body's passes it took (from 0), the body's clock as it opened and until when it stays open. */
        public final int pass;final float at;float until;
        /** The way the blow went across the ground (a yaw, the world's), how high on the body it came (0 to 1), and its striker (entity id, -1 none). */
        final float yaw,height;final int striker;final int seed;
        /** (2.203.0) Opened by another blow of a basic attack already gone through (its burst was the first one's). */
        boolean again;
        /** (2.203.0) Where its middle was drawn last, in the body's own space (blocks of the model, as StoneBodyFeature laid it), and in which tick: its light is drawn there (StoneBodyFx). */
        float rx=Float.NaN,ry,rz;long seen=Long.MIN_VALUE;
        Hole(int pass,float at,float yaw,float height,int striker,int seed){this.pass=pass;this.at=at;this.until=at+HOLE_OPEN+HOLE_HELD;this.yaw=yaw;this.height=height;this.striker=striker;this.seed=seed;}
        /** How far open it is at {@code t} on the body's clock (0 shut, 1 open). */
        public float open(float t){
            if(t<at)return 0;
            if(t<until)return burst((t-at)/HOLE_OPEN);
            return 1-smooth((t-until)/HOLE_SHUT);
        }
        /** How far it has wound shut again (0 until it starts to, 1 shut). */
        public float shut(float t){return t<until?0:Math.min(1,(t-until)/HOLE_SHUT);}
        public boolean shows(float t){return t>=at&&t<until+HOLE_SHUT;}
        public float yaw(){return yaw;}
        public float height(){return height;}
    }
    /** A thread body as heard. */
    public static final class Body {
        public final long start;final long serverAge,received;final int seed;
        /** Its clock (seconds) when it wound back (NaN: it is on), and why (StoneFreeBody's; -1 not told). */
        float ended=Float.NaN;int why=-1;
        /** How many basic attacks have gone through it, and its clock as each of its places was used up (NaN: not yet). */
        int used;final float[] usedAt={Float.NaN,Float.NaN,Float.NaN,Float.NaN};
        final List<Hole> holes=new ArrayList<>();
        /** The world tick it is ready again (its cooldown runs from its end). */
        long ready;
        /** First heard of partway through (someone who came near): it is drawn loose already. */
        boolean late;
        /** The client tick the server last told of it. */
        long heard;
        /** Drawn here as its user's key said it (the local player's): its press's tick here, the server's start once told (MIN_VALUE: not yet), and the ready it had before. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        boolean is(long s){return start==s||serverStart==s;}
        /** (2.203.0) The tick it was last drawn on its user's body in (StoneBodyFeature): where it is not drawn, its light is not either (StoneBodyFx). */
        long drawn=Long.MIN_VALUE;
        Body(long start,long serverAge,long received,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.seed=seed;this.heard=received;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        public boolean on(){return Float.isNaN(ended);}
        /** How many more basic attacks go through it (0: it is over). */
        public int left(){return on()?Math.max(0,StoneFreeRules.BODY_PASSES-used):0;}
        public int used(){return used;}
        public int seed(){return seed;}
        public List<Hole> holes(){return holes;}
        /** How loose place {@code k} of its thread is at {@code t} on its clock (0 wound on the body, 1 loose): out as it begins, back as a basic attack uses it up or as the body ends. */
        public float loose(int k,float t){
            float in=late?1:smooth(t/LOOSEN);
            float back=Float.NaN;
            if(k>=0&&k<usedAt.length&&!Float.isNaN(usedAt[k]))back=usedAt[k];
            if(!Float.isNaN(ended)&&(Float.isNaN(back)||ended<back))back=ended;
            return Float.isNaN(back)?in:in*(1-smooth((t-back)/WIND));
        }
        /** (2.203.0) How far the whole body has come undone into thread at {@code t} (0 the body as it is, 1 thread): as it begins, and wound shut as it ends. */
        public float undone(float t){
            if(t<0)return 0;
            float in=late?1:smooth(t/UNDO);
            return Float.isNaN(ended)?in:in*(1-smooth((t-ended)/REDO));
        }
        /** (2.203.0) How wide a basic attack going through it has thrown its thread at {@code t} (0 to 1): up at once as a hole opens, then settling. */
        public float pulse(float t){
            float p=0;
            for(var h:holes){float s=t-h.at;if(s<0||h.again)continue;p=Math.max(p,smooth(s/PULSE_UP)*(1-smooth((s-PULSE_UP)/PULSE_DOWN)));}
            return p;
        }
        /** (2.203.0) How far its threads are flung out from the body as it comes undone at {@code t} (0 to 1): out at once, then settling round it. */
        public float flung(float t){
            if(t<0||late)return 0;
            return smooth(t/FLUNG_OUT)*(1-smooth((t-FLUNG_OUT)/FLUNG_BACK));
        }
        /** Its clock when it began to wind back (NaN: it is on). */
        public float ended(){return ended;}
        /** Why it wound back (StoneFreeBody's; -1 not told). */
        public int why(){return why;}
        /** Whether anything of it shows at {@code t}. */
        public boolean shows(float t){
            if(t<0)return false;
            if(on()||t<ended+Math.max(WIND,REDO))return true;
            for(var h:holes)if(h.shows(t))return true;
            return false;
        }
    }
    /** A sewing as heard. */
    public static final class Sewing {
        public final long start;final long serverAge,received;final int seed;
        /** Its clock (seconds) when it healed (NaN: not), when it was cut short (NaN: not), and what it healed. */
        float healedAt=Float.NaN,stopped=Float.NaN,healed;
        /** (2.203.0) Where each seam's needle was drawn last and where the seam's two ends are, in the body's own space (blocks of the model), and in which tick: their light is drawn there (StoneBodyFx). */
        final float[] heads=new float[StoneBodyShapes.SEAMS*3],ends=new float[StoneBodyShapes.SEAMS*6];long seen=Long.MIN_VALUE;
        long ready;
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        boolean is(long s){return start==s||serverStart==s;}
        Sewing(long start,long serverAge,long received,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.seed=seed;}
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        /** Whether it is still going (neither healed nor cut short, and its second not long over). */
        public boolean on(){return Float.isNaN(healedAt)&&Float.isNaN(stopped)&&age(0)<SEW_LENGTH+.25f;}
        public int seed(){return seed;}
        /** How far its stitches are in at {@code t} (0 none, 1 the last one in): cut short, as far as they had come. */
        public float stitched(float t){return MathHelper.clamp(Math.min(t,Float.isNaN(stopped)?t:stopped)/STITCHED,0,1);}
        /** How tight they are drawn (0 loose, 1 tight): over the rest of its second after the last is in. */
        public float tight(float t){return Float.isNaN(stopped)?smooth((t-STITCHED)/(SEW_LENGTH-STITCHED)):0;}
        /** How much of it shows (1 while it sews; healed, sinking in; cut short, coming out). */
        public float shown(float t){
            if(t<0)return 0;
            if(!Float.isNaN(stopped))return 1-smooth((t-stopped)/UNPICK);
            float end=Float.isNaN(healedAt)?SEW_LENGTH:Math.min(healedAt,SEW_LENGTH);
            return 1-smooth((t-end-.12f)/SINK);
        }
        public boolean healedYet(){return !Float.isNaN(healedAt);}
    }
    private static final Map<UUID,Body> BODIES=new HashMap<>();
    private static final Map<UUID,Sewing> SEWINGS=new HashMap<>();
    /** The local player's tap and hold as this client predicts them: each begun here as the key says, the press going in the engine's input. */
    static final CastPrediction BODY_PREDICTION=EngineClient.register(new CastPrediction("stone_free_body",StoneBody::undoBody));
    static final CastPrediction SEW_PREDICTION=EngineClient.register(new CastPrediction("stone_free_sew",StoneBody::undoSew));
    private static Object world;
    /** Y is down (the key is ours until it comes up), since which client tick, and whether the hold has been asked for. */
    private static boolean heldY,asked;private static long downAt;
    private StoneBody(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StoneFreeBody.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            long now=b.readLong();boolean on=b.readBoolean();long start=b.readLong();int used=b.readUnsignedByte();long ready=b.readLong();
            boolean sewing=b.readBoolean();long sewStart=b.readLong(),sewReady=b.readLong();
            int what=b.readUnsignedByte();float a=b.readFloat(),c=b.readFloat();int other=b.readInt();
            if(!Float.isFinite(a)||!Float.isFinite(c))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                event(mc,user,type,now,on,start,used,ready,sewStart,sewReady,what,a,c,other);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{BODIES.clear();SEWINGS.clear();world=null;heldY=asked=false;}));
        ClientTickEvents.END_CLIENT_TICK.register(StoneBody::tick);
    }
    private static void changed(MinecraftClient mc){
        if(world==mc.world)return;
        BODIES.clear();SEWINGS.clear();world=mc.world;
    }
    private static int seed(long start,UUID id){return (int)(start*31+id.getLeastSignificantBits());}
    private static void event(MinecraftClient mc,UUID id,int type,long now,boolean on,long start,int used,long ready,long sewStart,long sewReady,int what,float a,float c,int other){
        long time=mc.world.getTime();
        var body=BODIES.get(id);var sewing=SEWINGS.get(id);
        switch(type){
            case StoneFreeBody.UNRAVEL->{
                if(what==0){
                    // the local player's, predicted here: the body drawn here that it is now knows the server's start;
                    // one this client never drew is drawn from the word, and the prediction takes it up
                    if(own(mc,id)){
                        long here=BODY_PREDICTION.began(start,time);
                        if(here==CastPrediction.NONE){BODY_PREDICTION.took(start,time);body=BODIES.get(id);}
                        else if(body!=null&&body.here&&body.pressedAt==here){body.serverStart=start;body.heard=StandRush.ticks;return;}
                    }
                    body=new Body(start,now-start,StandRush.ticks,seed(start,id));body.ready=ready;BODIES.put(id,body);
                }else if(body!=null&&body.is(start)){
                    // told again: it is on still
                    body.heard=StandRush.ticks;if(body.on())note(body,used,body.age(0));
                }else if(on){
                    // someone who came near since it began: drawn loose already
                    body=late(id,start,now,used,ready);
                }
            }
            case StoneFreeBody.PASS->{
                if(body==null||!body.is(start)){
                    // (a blow of a basic attack still going through a body that has wound back is told with that body's start: one never heard of is not made for it)
                    if(!on&&what==1)return;
                    body=late(id,start,now,Math.max(0,used-1),ready);
                }
                body.heard=StandRush.ticks;float t=Math.max(0,body.age(0));
                if(what==1){
                    // another blow of a basic attack gone through already: its hole stays open for it
                    Hole last=null;
                    for(var h:body.holes)if(h.striker==other&&h.shows(t))last=h;
                    if(last!=null){last.until=Math.max(last.until,Math.min(t,last.until)+HOLE_AGAIN);return;}
                    var more=new Hole(Math.max(0,body.used-1),t,a,c,other,body.seed*131+body.holes.size()*17+7);more.again=true;
                    body.holes.add(more);
                    return;
                }
                note(body,used,t);
                body.holes.add(new Hole(Math.max(0,used-1),t,a,c,other,body.seed*131+body.holes.size()*17+7));
                while(body.holes.size()>8)body.holes.remove(0);
            }
            case StoneFreeBody.RAVEL->{
                if(body==null||!body.is(start))return;
                body.heard=StandRush.ticks;body.ready=ready;
                if(body.on()){body.ended=Math.max(0,body.age(0));body.why=what;}
            }
            case StoneFreeBody.SEW->{
                if(own(mc,id)){
                    long here=SEW_PREDICTION.began(sewStart,time);
                    if(here==CastPrediction.NONE){SEW_PREDICTION.took(sewStart,time);sewing=SEWINGS.get(id);}
                    else if(sewing!=null&&sewing.here&&sewing.pressedAt==here){sewing.serverStart=sewStart;return;}
                }
                sewing=new Sewing(sewStart,now-sewStart,StandRush.ticks,seed(sewStart,id)^0x5e3);sewing.ready=sewReady;SEWINGS.put(id,sewing);
            }
            case StoneFreeBody.SEWN->{
                if(sewing==null||!sewing.is(sewStart))return;
                sewing.ready=sewReady;sewing.healed=a;
                if(Float.isNaN(sewing.healedAt)&&Float.isNaN(sewing.stopped))sewing.healedAt=GoldCasts.when(sewing.here,now,sewStart,Math.max(0,sewing.age(0)));
                if(a>.05f)HealNumbers.show(id,a,time);
            }
            case StoneFreeBody.CUT->{
                if(sewing==null||!sewing.is(sewStart))return;
                sewing.ready=sewReady;
                if(Float.isNaN(sewing.healedAt)&&Float.isNaN(sewing.stopped))sewing.stopped=Math.max(0,sewing.age(0));
            }
            default->{}
        }
    }
    /** A thread body first heard of partway through. */
    private static Body late(UUID id,long start,long now,int used,long ready){
        var body=new Body(start,now-start,StandRush.ticks,seed(start,id));
        body.late=true;body.ready=ready;
        for(int k=0;k<Math.min(used,body.usedAt.length);k++)body.usedAt[k]=-10;
        body.used=used;BODIES.put(id,body);
        return body;
    }
    /** {@code used} basic attacks have gone through this body by {@code t} on its clock: the places used up since last told are, now. */
    private static void note(Body body,int used,float t){
        used=Math.min(used,body.usedAt.length);
        for(int k=body.used;k<used;k++)if(Float.isNaN(body.usedAt[k]))body.usedAt[k]=t;
        if(used>body.used)body.used=used;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world!=null&&!mc.isPaused()){
            changed(mc);
            for(var it=BODIES.entrySet().iterator();it.hasNext();){
                var body=it.next().getValue();float t=body.age(0);
                // no word of it for long (its user went far off, or it ended unheard): it winds back
                if(body.on()&&(t>StoneFreeRules.BODY_LENGTH/20f+.5f||StandRush.ticks-body.heard>SILENT&&!(body.here&&body.serverStart==Long.MIN_VALUE)))body.ended=Math.max(0,t);
                body.holes.removeIf(h->t>h.until+HOLE_SHUT+1);
            }
        }
        // Y still down Y_HOLD ticks on: it is the hold
        if(heldY&&!asked&&StandRush.ticks-downAt>=StoneFreeRules.Y_HOLD){
            asked=true;
            if(mc.player!=null&&mc.currentScreen==null&&usable(mc))send(mc,true);
        }
        if(heldY&&(mc.player==null||mc.currentScreen!=null)){
            // a screen came up over the key: it is let go (its release would never be heard)
            if(asked&&engine())EngineClient.skillUp(SEW_PREDICTION,SkillKeys.Y);
            heldY=asked=false;
        }
    }
    private static boolean usable(MinecraftClient mc){return MapClient.enabled()&&StandManager.stoneFree(mc.player)&&StonePresence.out(mc.player)&&CombatClient.combatInput();}
    /** Whether the server takes Stone Free's Y (one of 2.202.0's says so, StoneFreeBody.ENGINE) through the engine's input. */
    static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(StoneFreeBody.ENGINE);}
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&engine();}
    /** Y said here (tapped, or held): begun here at once if it may be, and sent with its number. A server that does not take it is not asked. */
    private static void send(MinecraftClient mc,boolean hold){
        if(!engine()||mc.player==null||mc.world==null)return;
        changed(mc);
        if(hold)EngineClient.skill(SEW_PREDICTION,SkillKeys.Y,SkillKeys.HOLD,null,predictSew(mc));
        // (the thread body takes nothing of its user's hands: a punch in flight does not give way to it)
        else EngineClient.skill(BODY_PREDICTION,SkillKeys.Y,SkillKeys.TAP,null,predictBody(mc),false);
    }
    /**
     * Y tapped here: the thread body begins at once if it may as far as this client knows (the stand out, its user free
     * as the engine has it, it not on and no sewing going, it ready again: the cooldown's edge left to the server; the
     * server begins it mid-blow or on their guard too, and one it begins that was not drawn here is taken up from its word).
     * What it did.
     */
    private static int predictBody(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();var old=BODIES.get(id);
        boolean free=StandManager.stoneFree(pl)&&StonePresence.out(pl)&&EngineClient.free()&&!(old!=null&&old.on())&&!localSewing();
        int did=BODY_PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            var body=new Body(now,0,StandRush.ticks,seed(now,id));
            body.here=true;body.pressedAt=now;body.prior=old==null?0:old.ready;body.ready=body.prior;
            BODIES.put(id,body);
        }
        return did;
    }
    /**
     * Y held here: the sewing begins at once if it may as far as this client knows (as the tap, and no rush and no strong
     * punch of the stand's on; (2.222.0) nor a punch of its basic attack, which the server's sewing waits for:
     * StoneFreeBody.sew). What it did.
     */
    private static int predictSew(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();var old=SEWINGS.get(id);
        boolean free=StandManager.stoneFree(pl)&&StonePresence.out(pl)&&EngineClient.free()&&!EngineClient.attacking()&&!StandRush.localRushing()&&!StonePunch.localPunching()&&!localSewing()&&!StoneSever.localSevering()&&!StoneLasso.localLassoing()&&!StoneBeatdown.localOpening()
            &&!StoneCombo.localPunching();
        int did=SEW_PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            var sewing=new Sewing(now,0,StandRush.ticks,seed(now,id)^0x5e3);
            sewing.here=true;sewing.pressedAt=now;sewing.prior=old==null?0:old.ready;sewing.ready=sewing.prior;
            SEWINGS.put(id,sewing);
        }
        return did;
    }
    /** A thread body predicted here that the server never began (CastPrediction: {@code start} its press's tick here): it winds back, its cooldown as it was. */
    static void undoBody(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var body=BODIES.get(mc.player.getUuid());
        if(body==null||!body.here||body.pressedAt!=start||body.serverStart!=Long.MIN_VALUE)return;
        if(body.on())body.ended=Math.max(0,body.age(0));
        body.ready=body.prior;
    }
    /** A sewing predicted here that the server never began: its thread comes out, its cooldown as it was. */
    static void undoSew(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var sewing=SEWINGS.get(mc.player.getUuid());
        if(sewing==null||!sewing.here||sewing.pressedAt!=start||sewing.serverStart!=Long.MIN_VALUE)return;
        if(Float.isNaN(sewing.stopped)&&Float.isNaN(sewing.healedAt))sewing.stopped=Math.max(0,sewing.age(0));
        sewing.ready=sewing.prior;
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    /**
     * The sewing's arm (angles {pitch, yaw, roll, elbow}, degrees, as a right arm's: DiamondBlood.apply): the hand to the
     * far hip, up across the body to the chest as the stitches go in, then out and up to its own side as they are drawn
     * tight, and down again.
     */
    static final dev.sangwoo.celestialfall.client.meteor.MiningPose.Track SEW_ARM=new dev.sangwoo.celestialfall.client.meteor.MiningPose.Track(
        new float[]{0,.12f,.3f,.48f,.66f,STITCHED+.02f,SEW_LENGTH,SEW_LENGTH+.25f},new float[][]{
        {-20,-30,0,-80},{-18,-52,0,-102},{-30,-50,0,-108},{-42,-46,0,-112},{-54,-40,0,-116},{-62,-30,0,-120},{-78,18,0,-58},{-40,8,0,-40}});
    /** How much the sewing holds its user's arm {@code t} seconds in (cut short at {@code stopped}, NaN: not). */
    static float sewWeight(float t,float stopped){
        if(t<=0)return 0;
        float w=smooth(t/.12f)*(1-smooth((t-SEW_LENGTH-.02f)/.28f));
        if(!Float.isNaN(stopped))w*=1-smooth((t-stopped)/.2f);
        return w;
    }
    /** Lays the sewing's arm over a player's body as it is posed (their main arm). */
    public static void arms(net.minecraft.client.render.entity.model.PlayerEntityModel<?> model,net.minecraft.entity.player.PlayerEntity player,float delta){
        if(SEWINGS.isEmpty())return;
        var s=SEWINGS.get(player.getUuid());if(s==null)return;
        float t=s.age(delta),w=sewWeight(t,s.stopped);if(w<=0)return;
        boolean right=player.getMainArm()!=net.minecraft.util.Arm.LEFT;
        DiamondBlood.apply(right?model.rightArm:model.leftArm,SEW_ARM.at(Math.min(t,SEW_LENGTH+.25f)),w,!right);
    }
    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    /** A quick opening: past its end and back (0 at 0, a little over 1 on the way, 1 from 1 on). */
    static float burst(float v){
        if(v<=0)return 0;if(v>=1)return 1;
        float s=smooth(v);
        return s+.16f*(float)Math.sin(Math.PI*v)*v;
    }
    /** This player's thread body (null if none was heard). */
    public static Body of(UUID id){return BODIES.get(id);}
    /** Every thread body and every sewing heard of (StoneBodyFx draws their light). */
    static Map<UUID,Body> bodies(){return BODIES;}
    static Map<UUID,Sewing> sewings(){return SEWINGS;}
    /** This player's sewing (null if none was heard). */
    public static Sewing sewing(UUID id){return SEWINGS.get(id);}
    /** Whether this player is sewing their body now (Y held): they walk slowly and do nothing else. */
    public static boolean sewingNow(UUID id){var s=SEWINGS.get(id);return s!=null&&s.on();}
    public static boolean localSewing(){var p=MinecraftClient.getInstance().player;return p!=null&&sewingNow(p.getUuid());}
    /** Whether this player's body is come undone into thread now. */
    public static boolean unravelled(UUID id){var b=BODIES.get(id);return b!=null&&b.on();}
    /** The world tick this player's thread body is ready again (0 if it was not used, or it is on still: its cooldown runs from its end). */
    public static long ready(UUID id){var b=BODIES.get(id);return b==null||b.on()?0:b.ready;}
    /** The world tick this player's sewing is ready again (0 if it was not used, or it is going still). */
    public static long sewReady(UUID id){var s=SEWINGS.get(id);return s==null||s.on()?0:s.ready;}
    /** This player's stand is not Stone Free: its Y's cooldowns are gone, as the server forgets them. */
    public static void forget(UUID id){var b=BODIES.get(id);if(b!=null)b.ready=0;var s=SEWINGS.get(id);if(s!=null)s.ready=0;}
    /** For the checks: this player's thread body as "on,age,used,left,holes,open,ended,why" and their sewing as "on,age,stitched,healed,stopped", or "none" for either. */
    public static String describe(UUID id,float delta){
        var b=BODIES.get(id);var s=SEWINGS.get(id);
        String body="none",sew="none";
        if(b!=null){
            float t=b.age(delta),open=0;for(var h:b.holes)open=Math.max(open,h.open(t));
            body=String.format(java.util.Locale.ROOT,"%d,%.2f,%d,%d,%d,%.2f,%d,%d",b.on()?1:0,t,b.used,b.left(),b.holes.size(),open,Float.isNaN(b.ended)?0:1,b.why);
        }
        if(s!=null){
            float t=s.age(delta);
            sew=String.format(java.util.Locale.ROOT,"%d,%.2f,%.2f,%.1f,%d",s.on()?1:0,t,s.stitched(t),s.healed,Float.isNaN(s.stopped)?0:1);
        }
        return "body="+body+" sew="+sew;
    }
    /** For the checks: the local player's Y as drawn here or not, and its predictions' counters. */
    public static String predictedDescribe(UUID id){
        var b=BODIES.get(id);var s=SEWINGS.get(id);
        return "body="+(b==null?"none":b.here?(b.serverStart!=Long.MIN_VALUE?"bound":"here"):"word")+"["+GoldCasts.counters(BODY_PREDICTION)+"] sew="
            +(s==null?"none":s.here?(s.serverStart!=Long.MIN_VALUE?"bound":"here"):"word")+"["+GoldCasts.counters(SEW_PREDICTION)+"]";
    }

    /** Y for Stone Free's user on the map: tapped, the thread body; held, the sewing. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=GLFW.GLFW_KEY_Y||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){
            if(!heldY)return false;
            // let go before the hold was asked for: the tap; after: said (the sewing goes on by itself)
            if(asked){if(engine())EngineClient.skillUp(SEW_PREDICTION,SkillKeys.Y);}
            else if(usable(mc))send(mc,false);
            heldY=asked=false;return true;
        }
        if(heldY)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.stoneFree(mc.player))return false;
        heldY=true;asked=false;downAt=StandRush.ticks;
        return true;
    }
}
