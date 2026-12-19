package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.HitStunClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StoneFreeMobius;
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
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

/**
 * Stone Free's H on the client, the Möbius strip (2.210.0; the server's StoneFreeMobius judges it, and StoneFreeRules has
 * its numbers). Its user's chest comes undone into a strip of thread twisted once round them, and their stand wears the
 * same (StoneMobiusFeature, StoneFreeRenderer); its light is StoneMobiusFx's. Each strip is drawn on its own clock,
 * everything of it a function of that clock:
 * <ul>
 * <li>it spools out of the chest, round from the front both ways, a little past its size and back;</li>
 * <li>while it is on its twist goes slowly round it;</li>
 * <li>a blow that slides along it dents it where it came, and two swells run round it from there both ways, the twist
 * kicked round with them;</li>
 * <li>having taken something in, it is drawn tight as its time runs out (smaller, its twist going round fast), and is
 * flung out as a ring to its reach as it gives it back, coming apart as it goes;</li>
 * <li>having taken nothing in, or cut short (the stand gone in), it winds back into the chest.</li>
 * </ul>
 * The key: H tapped begins it here at once (the engine's prediction; it takes nothing of its user's hands), its rest's
 * edge left to the server; one the server never began winds back.
 */
public final class StoneMobius {
    /** Its length (seconds: StoneFreeRules.MOBIUS_LENGTH). */
    static final float LENGTH=StoneFreeRules.MOBIUS_LENGTH/20f;
    /**
     * Seconds: it spools out of the chest; is drawn tight before it gives back; is flung out to its reach as it does, and
     * is gone; winds back into the chest (nothing given back); and how long a blow's swells run round it.
     */
    static final float FORM=.36f,TIGHT=.36f,FLING=.24f,FLUNG=.6f,WIND=.45f,SLIDE=.9f;
    /** How long with no word of a strip before it is taken to be over (ticks: the server tells of it each second). */
    static final int SILENT=50;
    /** Its measures round its user's chest (blocks of the model): how far out its middle lies, how wide it is, and how many threads it is laid of (odd: one runs down its middle). */
    static final float RADIUS=.62f,WIDTH=.34f,INSIDE=.2f;
    static final int STRANDS=9;
    /** How fast its twist goes round it (radians a second), drawn tight, and how far a blow kicks it round. */
    static final float TURN=1.7f,TURN_TIGHT=11f,KICK=1.1f;
    /** How far its plane leans forward (radians: its front a little low, its back a little high). */
    static final float LEAN=.14f;
    /** How far a blow dents it and how far its swells stand out (blocks of the model), how fast they run round it (radians a second). */
    static final float DENT=.22f,SWELL=.15f,RUN=12.5f;

    /** A blow that slid along it. */
    public static final class Slide {
        /** Its clock when it came, the way the blow went across the ground (a yaw, the world's), how high on its user it came (0 to 1), what harm it would have done, its striker (entity id, -1 none). */
        final float at,yaw,height,amount;final int striker,seed;
        /** Where round the strip it came: its angle about its user, 0 ahead of them and a right angle to their right (set as it is heard, by how they faced then). */
        final float round;
        Slide(float at,float yaw,float height,float amount,int striker,int seed,float round){this.at=at;this.yaw=yaw;this.height=height;this.amount=amount;this.striker=striker;this.seed=seed;this.round=round;}
        /** How hard it was (.55 to 1, by its harm). */
        float weight(){return .55f+.45f*Math.min(1,amount/10f);}
        public float round(){return round;}
        public float at(){return at;}
    }
    /** A strip as heard. */
    public static final class Strip {
        public final long start;final long serverAge,received;final int seed;
        /** Its clock (seconds) when it came undone (NaN: it is on), why (StoneFreeMobius's; -1 not told) and what it gave back (NaN: not told). */
        float ended=Float.NaN;int why=-1;float back=Float.NaN;
        /** What it has taken in as last told, and how many blows have slid along it. */
        float taken;int slid;
        final List<Slide> slides=new ArrayList<>();
        /** Whom its giving back reached, and what it did to each (StoneFreeMobius's). */
        int[] hit=new int[0],did=new int[0];
        /** The world tick it is ready again. */
        long ready;
        /** First heard of partway through (someone who came near): it is drawn out already. */
        boolean late;
        /** The client tick the server last told of it. */
        long heard;
        /** Drawn here as its user's key said it (the local player's): its press's tick here, the server's start once told (MIN_VALUE: not yet), and the ready it had before. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        boolean is(long s){return start==s||serverStart==s;}
        /**
         * Where it was drawn last on its user and on their stand: the strip's own space (blocks: its user's right, up and
         * forward from its middle) as the world has it, and the frame it was drawn in (StoneMobiusFeature,
         * StoneFreeRenderer; its light is drawn there, StoneMobiusFx).
         */
        final Matrix4f worn=new Matrix4f(),stand=new Matrix4f();long wornAt=Long.MIN_VALUE,standAt=Long.MIN_VALUE;
        /** How big its stand is drawn (its look's scale: the strip on it is that much bigger). */
        float standScale=1;
        Strip(long start,long serverAge,long received,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.seed=seed;this.heard=received;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        public boolean on(){return Float.isNaN(ended);}
        public int seed(){return seed;}
        public List<Slide> slides(){return slides;}
        /** When it ends on its clock: as told, or (on still) as its length runs out. */
        public float end(){return Float.isNaN(ended)?LENGTH:ended;}
        /** Whether it gives back as it ends: as told; not yet told, if it has taken anything in (its time running out there as here). */
        public boolean gives(){return !Float.isNaN(back)?back>0:taken>0&&(why<0||why==StoneFreeMobius.TIME);}
        /** What it gives back (as told; not yet told, what it has taken in, up to its most). */
        public float back(){return !Float.isNaN(back)?back:StoneFreeRules.mobiusBack(taken);}
        /** How far it has spooled out of the chest at {@code t} (0 to 1). */
        public float formed(float t){return late?1:clamp(t/FORM);}
        /** How far round from the front it has spooled at {@code t} (0 to 1: all the way round). */
        public float sweep(float t){return late?1:smooth(t/(FORM*.8f));}
        /** How tight it is drawn at {@code t} (0 to 1: as its time runs out, if it gives back). */
        public float tight(float t){return gives()?smooth((t-(end()-TIGHT))/TIGHT):0;}
        /** Seconds since it came undone at {@code t} (below 0: on still). */
        public float since(float t){return t-end();}
        /** How far it has been flung out as it gives back (0 to 1: to its reach), and how much of it is left (1 to 0). */
        public float flung(float t){float e=since(t);return gives()&&e>0?Ease.out(e,0,FLING):0;}
        /** How far it has wound back into the chest, giving nothing back (0 to 1). */
        public float wound(float t){float e=since(t);return !gives()&&e>0?smooth(e/WIND):0;}
        /** How much of it shows at {@code t} (0 to 1). */
        public float shown(float t){
            if(t<0)return 0;
            float e=since(t),in=late?1:smooth(t/.06f);
            if(e<=0)return in;
            if(gives())return in*(1-smooth((e-.08f)/(FLUNG-.08f)));
            return in*(1-smooth((e-WIND*.45f)/(WIND*.55f)));
        }
        /** Whether anything of it shows at {@code t}. */
        public boolean shows(float t){return t>=0&&(on()||since(t)<Math.max(FLUNG,WIND)+.02f);}
        /** How much light it holds at {@code t} (0 to 1): what it has taken in, coming in as each blow slides, and bright drawn tight. */
        public float charge(float t){
            float c=0;
            for(var s:slides){float a=t-s.at;if(a>=0)c+=s.amount*smooth(a/.12f);}
            c=Math.min(1,c/StoneFreeRules.MOBIUS_MOST);
            return Math.min(1,c+.35f*tight(t)*(c>0?1:0));
        }
        /** How far its twist has gone round it by {@code t} (radians): slowly while it is on, fast drawn tight, kicked round by each blow. */
        public float phase(float t){
            float p=TURN*Math.max(0,t);
            if(gives())p+=(TURN_TIGHT-TURN)*TIGHT*ramp((t-(end()-TIGHT))/TIGHT);
            else{float e=since(t);if(e>0)p+=9f*WIND*ramp(e/WIND);}
            for(var s:slides){
                float a=t-s.at;if(a<=0)continue;
                // (the way the blow went across it: a blow on its right goes round to the back the one way, on its left the other)
                float way=Math.sin(s.round)>=0?1:-1;if(Math.abs(Math.sin(s.round))<.2f)way=(s.seed&1)==0?1:-1;
                p+=way*KICK*s.weight()*(1-(float)Math.exp(-a/.2f));
            }
            return p+(seed&1023)*.0061f;
        }
        /** How far out from its middle it lies round the whole of it at {@code t} (blocks of the model), flung out to {@code reach}. */
        public float radius(float t,float reach){
            float g=late?1:overshoot(formed(t));
            float r=INSIDE+(RADIUS-INSIDE)*g;
            r*=1-.22f*tight(t);
            float k=flung(t);
            if(k>0)r+=(reach-r)*k;
            float w=wound(t);
            if(w>0)r+=(INSIDE*.8f-r)*w;
            return r;
        }
        /** How wide it is at {@code t} (blocks of the model). */
        public float width(float t){
            float g=late?1:smooth(formed(t)*1.3f);
            float w=WIDTH*(.35f+.65f*g)*(1-.3f*tight(t));
            float k=flung(t);if(k>0)w*=1+2.4f*k;
            return w*(1-wound(t));
        }
        /** How far its swells and its dents push it out at {@code round} round it at {@code t} (blocks of the model), and how far its threads are spread there (0 none): into {@code out}. */
        public void ripple(float round,float t,float[] out){
            float push=0,spread=0;
            for(var s:slides){
                float a=t-s.at;if(a<0||a>SLIDE)continue;
                float g=s.weight();
                float dent=Ease.smooth(a,0,.035f)*(float)Math.exp(-a/.14f);
                float d=gap(round,s.round);
                push-=DENT*g*dent*(float)Math.exp(-(d*d)/(.45f*.45f));
                float env=Ease.smooth(a,0,.05f)*(float)Math.exp(-a/.3f);
                float d1=gap(round,s.round+RUN*a),d2=gap(round,s.round-RUN*a);
                float swell=(float)(Math.exp(-(d1*d1)/(.5f*.5f))+Math.exp(-(d2*d2)/(.5f*.5f)));
                push+=SWELL*g*env*swell;
                spread+=g*env*swell;
            }
            out[0]=push;out[1]=Math.min(1.5f,spread);
        }
    }
    /** Where one point of a strip is at {@code t}: its user's right, up and forward of its middle (blocks of the model), and how much of it shows there (0 to 1). */
    static final class Point {float r,h,f,shown;}
    /**
     * Where along thread {@code k} (of STRANDS, 0 its one edge) a strip is at {@code u} round it (radians, 0 ahead of its
     * user, a right angle to their right; once round is 2π, and a thread off its middle comes back to it after twice
     * round, at the strip's other edge: it has but one side), at {@code t}; {@code radius}, {@code width}, {@code phase},
     * {@code flat} and {@code sweep} its measures then (Strip's, gathered once a frame).
     */
    static void point(Strip s,int k,float u,float t,float radius,float width,float phase,float flat,float sweep,float[] ripple,Point p){
        float across=STRANDS<2?0:-1+2f*k/(STRANDS-1);
        // (the threads are laid side by side, not quite straight: each weaves a little, its neighbours the other way)
        float weave=.013f*(float)Math.sin(u*6.5f+k*MathHelper.PI+t*3.1f);
        float wobble=k==STRANDS/2?0:.012f*(float)Math.sin(u*2.5f+k*1.7f+t*2.3f);
        place(s,across,weave,wobble,u,t,radius,width,phase,flat,sweep,ripple,p);
    }
    /** The same at {@code across} the strip (-1 its one edge, 1 its other), off it by {@code weave} and along across it by {@code wobble} (blocks of the model). */
    static void place(Strip s,float across,float weave,float wobble,float u,float t,float radius,float width,float phase,float flat,float sweep,float[] ripple,Point p){
        float round=u%(MathHelper.TAU);if(round<0)round+=MathHelper.TAU;
        s.ripple(round,t,ripple);
        float twist=u*.5f+phase,c=(float)Math.cos(twist),n=(float)Math.sin(twist);
        float off=across*(width*.5f)*(1+.9f*ripple[1])+wobble;
        float out=radius+ripple[0];
        // the strip's own frame there: out from its middle, and up
        float rx=(float)Math.sin(u),rz=(float)Math.cos(u);
        // (across it: turned by its twist; flung out, it lies flatter)
        float wr=c*rx,wh=n*(1-.75f*flat),wf=c*rz;
        float nr=-n*rx,nh=c*(1-.75f*flat),nf=-n*rz;
        float x=rx*out+wr*off+nr*weave,y=wh*off+nh*weave+.02f*(float)Math.sin(2*u+2.6f*t),z=rz*out+wf*off+nf*weave;
        // its plane leans forward a little
        float cl=(float)Math.cos(LEAN),sl=(float)Math.sin(LEAN);
        p.r=x;p.h=y*cl-z*sl;p.f=y*sl+z*cl;
        // spooled out round from the front both ways
        float from=Math.abs(gap(round,0));
        p.shown=sweep>=1?1:smooth((sweep*MathHelper.PI-from)/.35f+.5f);
    }

    private static final Map<UUID,Strip> STRIPS=new HashMap<>();
    /** The local player's H as this client predicts it: begun here as the key says, the press going in the engine's input. */
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("stone_free_mobius",StoneMobius::undo));
    private static Object world;
    private static boolean heldH;
    /** Frames drawn (the strip's places noted in a frame are good for that frame). */
    private static long frames;
    private StoneMobius(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StoneFreeMobius.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            long now=b.readLong();boolean on=b.readBoolean();long start=b.readLong(),ready=b.readLong();float taken=b.readFloat();int slid=b.readVarInt();
            int what=b.readUnsignedByte();float a=b.readFloat(),c=b.readFloat(),d=b.readFloat();int other=b.readInt();
            int n=Math.min(64,b.readVarInt());int[] ids=new int[n],did=new int[n];
            for(int i=0;i<n;i++){ids[i]=b.readInt();did[i]=b.readUnsignedByte();}
            if(!Float.isFinite(a)||!Float.isFinite(c)||!Float.isFinite(d)||!Float.isFinite(taken))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                event(mc,user,type,now,on,start,ready,taken,slid,what,a,c,d,other,ids,did);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{STRIPS.clear();PREDICTION.clear();world=null;heldH=false;StoneMobiusFx.clear();}));
        ClientTickEvents.END_CLIENT_TICK.register(StoneMobius::tick);
        // (a frame begins: places noted before it are of the last one)
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(c->frames++);
    }
    private static void changed(MinecraftClient mc){
        if(world==mc.world)return;
        STRIPS.clear();PREDICTION.clear();world=mc.world;StoneMobiusFx.clear();
    }
    private static int seed(long start,UUID id){return (int)(start*31+id.getLeastSignificantBits())^0x3b91;}
    private static void event(MinecraftClient mc,UUID id,int type,long now,boolean on,long start,long ready,float taken,int slid,int what,float a,float c,float d,int other,int[] ids,int[] did){
        long time=mc.world.getTime();
        var s=STRIPS.get(id);
        switch(type){
            case StoneFreeMobius.MADE->{
                if(what==0){
                    // the local player's, predicted here: the strip drawn here that it is now knows the server's start;
                    // one this client never drew is drawn from the word, and the prediction takes it up
                    if(own(mc,id)){
                        long here=PREDICTION.began(start,time);
                        if(here==CastPrediction.NONE){PREDICTION.took(start,time);s=STRIPS.get(id);}
                        else if(s!=null&&s.here&&s.pressedAt==here){s.serverStart=start;s.heard=StandRush.ticks;s.ready=ready;return;}
                    }
                    s=new Strip(start,now-start,StandRush.ticks,seed(start,id));s.ready=ready;STRIPS.put(id,s);
                }else if(s!=null&&s.is(start)){
                    // told again: it is on still
                    s.heard=StandRush.ticks;s.taken=Math.max(s.taken,taken);s.slid=Math.max(s.slid,slid);
                }else if(on){
                    // someone who came near since it began: drawn out already
                    s=late(id,start,now,ready,taken,slid);
                }
            }
            case StoneFreeMobius.SLID->{
                if(s==null||!s.is(start)){if(!on)return;s=late(id,start,now,ready,taken,Math.max(0,slid-1));}
                s.heard=StandRush.ticks;s.taken=Math.max(s.taken,taken);s.slid=Math.max(s.slid,slid);
                float t=Math.max(0,s.age(0));
                var user=mc.world.getPlayerByUuid(id);
                float body=user==null?a+180:user.bodyYaw;
                s.slides.add(new Slide(t,a,c,d,other,s.seed*131+s.slides.size()*17+7,round(body,a)));
                while(s.slides.size()>12)s.slides.remove(0);
            }
            case StoneFreeMobius.UNDONE->{
                if(s==null||!s.is(start))return;
                s.heard=StandRush.ticks;s.ready=ready;s.why=what;s.back=d;s.hit=ids;s.did=did;s.taken=Math.max(s.taken,taken);
                if(s.on()){
                    // (its time run out: it ends at its length on its clock, as drawn here already; cut short: now)
                    float t=Math.max(0,s.age(0));
                    s.ended=what==StoneFreeMobius.TIME?Math.min(t,LENGTH):GoldCasts.when(s.here,now,start,t);
                }
            }
            default->{}
        }
    }
    /** A strip first heard of partway through. */
    private static Strip late(UUID id,long start,long now,long ready,float taken,int slid){
        var s=new Strip(start,now-start,StandRush.ticks,seed(start,id));
        s.late=now-start>2;s.ready=ready;s.taken=taken;s.slid=slid;
        STRIPS.put(id,s);
        return s;
    }
    /** Where round its user a blow going {@code way} (a yaw) came to them, facing {@code body} (a yaw): 0 ahead, a right angle to their right. */
    static float round(float body,float way){
        double b=Math.toRadians(body),w=Math.toRadians(way);
        // toward its striker, against the way the blow went; their forward and their right
        double sx=Math.sin(w),sz=-Math.cos(w),fx=-Math.sin(b),fz=Math.cos(b),rx=-Math.cos(b),rz=-Math.sin(b);
        return (float)Math.atan2(sx*rx+sz*rz,sx*fx+sz*fz);
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null||mc.isPaused())return;
        changed(mc);
        for(var it=STRIPS.entrySet().iterator();it.hasNext();){
            var s=it.next().getValue();float t=s.age(0);
            // no word of it for long (its user went far off, or it ended unheard): it winds back
            if(s.on()&&(t>LENGTH+1.5f||StandRush.ticks-s.heard>SILENT&&!(s.here&&s.serverStart==Long.MIN_VALUE))){s.ended=Math.max(0,Math.min(t,LENGTH));if(Float.isNaN(s.back))s.back=0;}
            s.slides.removeIf(x->t>x.at+SLIDE+1);
        }
        if(heldH&&(mc.player==null||mc.currentScreen!=null))heldH=false;
    }
    /** The frame being drawn (counted as each begins: a strip's place noted in it is good for it alone). */
    static long frames(){return frames;}

    // ───────────────────────────── the key ─────────────────────────────

    /** Whether the server takes Stone Free's H as the Möbius strip (StoneFreeMobius.ENGINE) through the engine's input. */
    static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(StoneFreeMobius.ENGINE);}
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&engine();}
    /** H: the Möbius strip. Whether the key was this skill's (Stone Free's user's on the map). */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();
        if(key!=GLFW.GLFW_KEY_H||mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldH)return false;heldH=false;return true;}
        if(heldH)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.stoneFree(mc.player))return false;
        heldH=true;
        if(StonePresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            changed(mc);
            // (it takes nothing of its user's hands: a punch in flight does not give way to it)
            EngineClient.skill(PREDICTION,SkillKeys.H,SkillKeys.TAP,null,predict(mc),false);
        }
        return true;
    }
    /**
     * H pressed here: the strip is made at once if it may be as far as this client knows (the stand out, its user not
     * held, staggered or riding, it not on; it ready again: the rest's edge left to the server). What it did.
     */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();var old=STRIPS.get(id);
        boolean free=StandManager.stoneFree(pl)&&StonePresence.out(pl)&&!pl.hasVehicle()&&!pl.isSleeping()&&!HitStunClient.localStunned()&&!(old!=null&&old.on());
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            var s=new Strip(now,0,StandRush.ticks,seed(now,id));
            s.here=true;s.pressedAt=now;s.prior=old==null?0:old.ready;s.ready=s.prior;
            STRIPS.put(id,s);
        }
        return did;
    }
    /** A strip predicted here that the server never began (CastPrediction: {@code start} its press's tick here): it winds back, its rest as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var s=STRIPS.get(mc.player.getUuid());
        if(s==null||!s.here||s.pressedAt!=start||s.serverStart!=Long.MIN_VALUE)return;
        if(s.on()){s.ended=Math.max(0,s.age(0));s.why=StoneFreeMobius.AWAY;s.back=0;}
        s.ready=s.prior;
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    /** This player's strip (null if none was heard). */
    public static Strip of(UUID id){return STRIPS.get(id);}
    /** Every strip heard of (StoneMobiusFx draws their light). */
    static Map<UUID,Strip> all(){return STRIPS;}
    /** Whether this player's chest is a Möbius strip now (as far as this client knows). */
    public static boolean wearing(UUID id){var s=STRIPS.get(id);return s!=null&&s.on()&&s.age(0)>=0;}
    /** Whether this client's player wears it now: nothing of a blow moves them (their own client moves them: the server's pushes are let go by). */
    public static boolean localWearing(){var p=MinecraftClient.getInstance().player;return p!=null&&wearing(p.getUuid());}
    /** The world tick this player's strip is ready again (0 if it was not made, or it is on still: its rest runs from its end). */
    public static long ready(UUID id){var s=STRIPS.get(id);return s==null||s.on()?0:s.ready;}
    /** This player's stand is not Stone Free: its rest is gone, as the server forgets it. */
    public static void forget(UUID id){var s=STRIPS.get(id);if(s!=null)s.ready=0;}
    /** How far this player's chest has come undone into thread for their strip this frame (StoneBodyHoles: the body's shader; 0 none). */
    public static float chest(UUID id,float delta){
        var s=STRIPS.get(id);if(s==null)return 0;
        float t=s.age(delta);if(!s.shows(t))return 0;
        float in=s.late?1:smooth(t/(FORM*.7f));
        float e=s.since(t),out=e<=0?1:s.gives()?1-smooth((e-.05f)/.4f):1-smooth(e/WIND);
        return CHEST*in*out;
    }
    /** How far its user's body comes undone for it (the shader's own measure: its upper body thread, its legs whole). */
    static final float CHEST=.46f;
    /** How hard a blow sliding along it throws its user's threads out (the shader's pulse, 0 to 1). */
    public static float pulse(UUID id,float delta){
        var s=STRIPS.get(id);if(s==null)return 0;
        float t=s.age(delta),p=0;
        for(var x:s.slides){float a=t-x.at;if(a<0)continue;p=Math.max(p,smooth(a/.05f)*(1-smooth((a-.05f)/.5f)));}
        return p;
    }
    /**
     * How much the strip shakes this client's camera now (degrees, 0 if none; KagenoCamera): its user's, a small jolt as
     * each blow slides along it and the giving back; whom the giving back struck and everyone near it, the giving back,
     * less the farther off.
     */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null||STRIPS.isEmpty())return 0;
        float most=0;UUID me=mc.player.getUuid();int mine=mc.player.getId();
        for(var entry:STRIPS.entrySet()){
            var s=entry.getValue();float t=s.age(delta);if(!s.shows(t))continue;
            boolean own=entry.getKey().equals(me);
            if(own)for(var x:s.slides)most=Math.max(most,.9f*x.weight()*DiamondRushHits.bump(t,x.at,.09f));
            if(!s.gives())continue;
            float burst=DiamondRushHits.bump(t,s.end(),.14f)*(.6f+.4f*Math.min(1,s.back()/30f));
            if(burst<=0)continue;
            if(own){most=Math.max(most,2.4f*burst);continue;}
            boolean struck=false;for(int id:s.hit)if(id==mine)struck=true;
            if(struck){most=Math.max(most,3f*burst);continue;}
            var user=mc.world.getPlayerByUuid(entry.getKey());if(user==null)continue;
            float near=MathHelper.clamp((float)(1-(mc.player.distanceTo(user)-4)/10),0,1);
            most=Math.max(most,1.6f*burst*near);
        }
        return most;
    }
    /** For the checks: this player's strip as "on,age,taken,slid,slides,gives,ended,why,back,hit", or "none". */
    public static String describe(UUID id,float delta){
        var s=STRIPS.get(id);if(s==null)return "none";
        float t=s.age(delta);
        return String.format(java.util.Locale.ROOT,"%d,%.2f,%.1f,%d,%d,%d,%.2f,%d,%.1f,%d",s.on()?1:0,t,s.taken,s.slid,s.slides.size(),s.gives()?1:0,Float.isNaN(s.ended)?-1f:s.ended,s.why,Float.isNaN(s.back)?-1f:s.back,s.hit.length);
    }
    /** For the checks: the local player's strip as drawn here or not, and its prediction's counters. */
    public static String predictedDescribe(UUID id){
        var s=STRIPS.get(id);
        return (s==null?"none":s.here?(s.serverStart!=Long.MIN_VALUE?"bound":"here"):"word")+"["+GoldCasts.counters(PREDICTION)+"]";
    }

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    static float clamp(float v){return v<0?0:v>1?1:v;}
    /** Past its end a little and back (0 at 0, about 1.05 on the way, 1 at 1). */
    static float overshoot(float v){
        if(v<=0)return 0;if(v>=1)return 1;
        float x=v-1;
        return 1+2.2f*x*x*x+1.2f*x*x;
    }
    /** What a speed rising smoothly from 0 to 1 over 0..1 has covered by {@code x} (0 before; on at 1 after). */
    static float ramp(float x){
        if(x<=0)return 0;
        if(x<1)return x*x*x-x*x*x*x*.5f;
        return .5f+(x-1);
    }
    /** The way round from {@code b} to {@code a} (radians, -π to π). */
    static float gap(float a,float b){
        float d=(a-b)%MathHelper.TAU;
        if(d>MathHelper.PI)d-=MathHelper.TAU;else if(d<-MathHelper.PI)d+=MathHelper.TAU;
        return d;
    }
}
