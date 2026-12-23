package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.HitStunClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * King Crimson's H, the Epitaph, on the client (2.239.0; the server's KingCrimsonEpitaph judges it, and KingCrimsonRules
 * has the user's words and the numbers): its key, who looks into the future and whom each has taken out of their own
 * hands ({@link Sight}), and what will be of these, a step for every tick a second on ({@link Future}).
 * <p>
 * It begins here at once for its user (the combat engine's prediction); whom it took comes with the server's word. The
 * Epitaph on their brow is CrimsonBrow's, for everyone; the red phantoms of the moment to come are CrimsonFuture's, for
 * their eyes alone.
 * <p>
 * Whom it took ({@link #localCaught}: this client's player) has no say over their body until it is over: no key of theirs
 * does anything (CombatClient.actionLocked, BotandCamera), only the view is theirs still. Their body goes by the plan the
 * server's mind made for it, step by step ({@link #drive}, {@link #steers}); while something else has hold of it (a blow
 * that threw it, a grab) it goes as that takes it.
 */
public final class CrimsonEpitaph {
    /** Its presses on their way, held to the server's word (engine.CastPrediction). */
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("king_crimson_h",CrimsonEpitaph::undo));
    /** Seconds this client waits past its time for the server's word that it is over; how long the last of it is seen once it is. */
    static final float LOST=1.5f,GOES=1.2f;
    /** Ticks without a word of it (one comes every second) before whom it took is let go of here. */
    private static final int SILENT=70;
    static final float LENGTH=KingCrimsonRules.EPITAPH_LENGTH/20f;

    /** One looking into the future, as heard (or as this client's player pressed it). */
    public static final class Sight {
        final UUID user;int entity;
        /** How far into it the server was as it told, this client's tick then; how far into a tick H was pressed here (0 to 1: its clock runs from the press itself). */
        private final long serverAge,received;final float late;final int seed;
        /** Drawn here as H was pressed: its press's tick here, the server's start once told (MIN_VALUE: not yet). */
        boolean here;long pressedAt=Long.MIN_VALUE,start;
        /** Its clock (seconds) as it was over (NaN: it is on). */
        float overAt=Float.NaN;boolean undone;
        /** Whom it has taken, and this client's tick it was last told of. */
        private UUID[] taken=new UUID[0];private int[] ids=new int[0];private long heard=StandRush.ticks;
        Sight(UUID user,int entity,long start,long serverAge,float late){
            this.user=user;this.entity=entity;this.start=start;this.serverAge=serverAge;this.late=late;received=StandRush.ticks;
            seed=(int)(start*31+user.getLeastSignificantBits());
        }
        /** Seconds since H was pressed, this frame. */
        public float age(float delta){return Math.max(0,(serverAge+StandRush.ticks-received-late+Math.max(0,Math.min(1,delta)))/20f);}
        public boolean on(){return Float.isNaN(overAt);}
        /** Seconds since it was over (less than 0: it is on). */
        public float over(float delta){return on()?-1:Math.max(0,age(delta)-overAt);}
        /** Seconds of it left. */
        public float left(float delta){return on()?Math.max(0,LENGTH-age(delta)):0;}
        public boolean has(UUID body){for(var id:taken)if(id.equals(body))return true;return false;}
        public int count(){return taken.length;}
        int[] ids(){return ids;}
        int seed(){return seed;}
    }
    private static final Map<UUID,Sight> SIGHTS=new HashMap<>();
    private static final Map<UUID,Long> READY=new HashMap<>();

    /** One tick of what will be (EpitaphMind.Step): where a body is as {@code tick} (the server's) ends, how it looks, what it does then; how far that reaches (and how wide to each side: degrees) and how many ticks on its first blow comes. */
    record Step(long tick,double x,double y,double z,float yaw,float pitch,boolean ground,boolean run,boolean blow,int act,int code,int swing,int flags,float reach,int wide,int contact){
        Vec3d at(){return new Vec3d(x,y,z);}
    }
    /** What will be of one body, as far as the server has told: a step for every tick. */
    static final class Future {
        final UUID user,body;final int entity,serial;
        final ArrayList<Step> steps=new ArrayList<>();
        /** The server's tick less this client's (StandRush.ticks) as its words come in, and how far they have drifted off it since (a word comes a little sooner or later than the last). */
        private long offset;private double drift;
        /** This client's tick it began to be told and was broken off (MIN_VALUE: it was not). */
        final long since=StandRush.ticks;long broken=Long.MIN_VALUE;
        /** This client's tick something threw the body here, before the server's word that the plan is broken by it (MIN_VALUE: nothing has). */
        long thrown=Long.MIN_VALUE;
        Future(UUID user,UUID body,int entity,int serial,long now){this.user=user;this.body=body;this.entity=entity;this.serial=serial;offset=now-StandRush.ticks;}
        /** The server's tick now, as this client has it. */
        long clock(){return StandRush.ticks+offset;}
        boolean whole(){return broken==Long.MIN_VALUE;}
        Step at(long tick){
            if(steps.isEmpty())return null;long i=tick-steps.get(0).tick;
            return i<0||i>=steps.size()?null:steps.get((int)i);
        }
        Step first(){return steps.isEmpty()?null:steps.get(0);}
        Step last(){return steps.isEmpty()?null:steps.get(steps.size()-1);}
        private void told(long now,List<Step> more){
            drift+=(now-StandRush.ticks-offset-drift)*.1;
            for(var s:more){
                var l=last();if(l!=null&&s.tick<=l.tick)continue;
                if(l!=null&&s.tick!=l.tick+1)steps.clear();
                steps.add(s);
            }
        }
        private void tick(){
            if(drift>1){offset++;drift--;}else if(drift<-1){offset--;drift++;}
            while(steps.size()>1&&steps.get(0).tick<clock()-KEPT)steps.remove(0);
        }
        /** Steps gone by are kept this long (ticks): what they left behind is seen till then. */
        private static final int KEPT=30;
    }
    private static final Map<UUID,Future> FUTURES=new HashMap<>();
    private static boolean heldH;private static Object world;
    private CrimsonEpitaph(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(KingCrimsonEpitaph.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte(),how=b.readUnsignedByte();UUID user=b.readUuid();int entity=b.readInt();Identifier dimension=b.readIdentifier();
            long now=b.readLong(),start=b.readLong(),end=b.readLong(),ready=b.readLong();
            int n=b.readVarInt();if(n<0||n>256)return;
            var taken=new UUID[n];var ids=new int[n];for(int i=0;i<n;i++){taken[i]=b.readUuid();ids[i]=b.readInt();}
            mc.execute(()->{
                if(mc.player==null||mc.world==null)return;
                boolean mine=mc.player.getUuid().equals(user);if(mine)READY.put(user,ready);
                // (its user hears that it is over wherever they are by now)
                if(!MapClient.enabled()||!mc.world.getRegistryKey().getValue().equals(dimension)){if(type==KingCrimsonEpitaph.ENDED)SIGHTS.remove(user);return;}
                changed(mc);heard(mc,type,user,entity,now,start,taken,ids);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(KingCrimsonEpitaph.PLAN,(mc,handler,b,response)->{
            int kind=b.readUnsignedByte();UUID user=b.readUuid(),body=b.readUuid();int entity=b.readInt(),serial=b.readVarInt();long now=b.readLong();
            int n=b.readVarInt();if(n<0||n>256)return;var steps=new ArrayList<Step>(n);
            for(int i=0;i<n;i++){
                long tick=b.readLong();double x=b.readDouble(),y=b.readDouble(),z=b.readDouble();float yaw=b.readFloat(),pitch=b.readFloat();
                int bits=b.readUnsignedByte(),act=b.readUnsignedByte(),code=0,swing=0,flags=0,wide=0,contact=0;float reach=0;
                if(act!=0){code=b.readUnsignedByte();swing=b.readUnsignedByte();flags=b.readUnsignedByte();reach=b.readFloat();wide=Math.min(180,b.readUnsignedByte());contact=b.readUnsignedByte();}
                if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Float.isFinite(yaw)||!Float.isFinite(pitch)||!Float.isFinite(reach))return;
                steps.add(new Step(tick,x,y,z,yaw,pitch,(bits&KingCrimsonEpitaph.GROUND)!=0,(bits&KingCrimsonEpitaph.RUNS)!=0,(bits&KingCrimsonEpitaph.BLOW)!=0,act,code,swing,flags,reach,wide,contact));
            }
            mc.execute(()->{
                if(mc.player==null||mc.world==null||!MapClient.enabled())return;
                changed(mc);var f=FUTURES.get(body);
                if(kind==KingCrimsonEpitaph.BROKEN){if(f!=null&&f.serial==serial&&f.whole())f.broken=StandRush.ticks;return;}
                if(f==null||f.serial!=serial||!f.user.equals(user)){
                    if(f!=null)CrimsonFuture.gone(f);
                    f=new Future(user,body,entity,serial,now);FUTURES.put(body,f);
                }
                f.told(now,steps);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{clear();READY.clear();world=null;heldH=false;}));
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonEpitaph::tick);
    }
    private static void clear(){SIGHTS.clear();FUTURES.clear();doing=null;caught=false;CrimsonFuture.clear();CrimsonWaveFx.clear();}
    private static void changed(MinecraftClient mc){if(world==mc.world)return;clear();world=mc.world;}

    // ───────────────────────────── the server's word ─────────────────────────────

    private static void heard(MinecraftClient mc,int type,UUID user,int entity,long now,long start,UUID[] taken,int[] ids){
        var s=SIGHTS.get(user);boolean mine=mc.player.getUuid().equals(user);
        if(type==KingCrimsonEpitaph.ENDED){
            if(s!=null&&s.start==start&&s.on())over(s,s.age(mc.getTickDelta()));
            for(var f:FUTURES.values())if(f.user.equals(user)&&f.whole())f.broken=StandRush.ticks;
            return;
        }
        if(type==KingCrimsonEpitaph.BEGAN&&mine){
            long here=PREDICTION.began(start,mc.world.getTime());
            if(here!=CastPrediction.NONE&&s!=null&&s.here&&s.pressedAt==here&&s.on())s.start=start;
            else if(here==CastPrediction.NONE)PREDICTION.took(start,mc.world.getTime());
        }
        if(s==null||s.start!=start||!s.on()){
            s=new Sight(user,entity,start,now-start,0);SIGHTS.put(user,s);
            if(s.age(0)<.5f)CrimsonWaveFx.began(mc,s);
        }
        s.entity=entity;s.taken=taken;s.ids=ids;s.heard=StandRush.ticks;
    }
    private static void over(Sight s,float at){s.overAt=at;}
    /** An H predicted here that the server never began (CastPrediction: {@code start} its press's tick here). */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;var s=SIGHTS.get(mc.player.getUuid());
        if(s==null||!s.here||s.pressedAt!=start||s.start!=Long.MIN_VALUE||!s.on())return;
        s.undone=true;over(s,s.age(mc.getTickDelta()));
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null){heldH=false;return;}
        changed(mc);if(mc.isPaused())return;
        if(heldH&&(mc.player==null||mc.currentScreen!=null))heldH=false;
        for(var it=SIGHTS.values().iterator();it.hasNext();){
            var s=it.next();
            // the server's word that it is over never came
            if(s.on()&&(s.age(0)>LENGTH+LOST||s.start!=Long.MIN_VALUE&&StandRush.ticks-s.heard>SILENT))over(s,s.age(0));
            if(!s.on()&&s.over(0)>GOES)it.remove();
        }
        for(var it=FUTURES.values().iterator();it.hasNext();){
            var f=it.next();f.tick();
            var s=SIGHTS.get(f.user);
            if(f.whole()&&(s==null||!s.on()||!s.has(f.body)))f.broken=StandRush.ticks;
            if(!f.whole()&&StandRush.ticks-f.broken>CrimsonFuture.KEPT)it.remove();
        }
        caught=mc.player!=null&&catcher(mc.player.getUuid())!=null;if(!caught)doing=null;
        CrimsonFuture.tick(mc);
    }

    // ───────────────────────────── what this client knows ─────────────────────────────

    /** This player's look into the future: on, or the last of it going (null: none). */
    public static Sight of(UUID user){return SIGHTS.get(user);}
    static Collection<Sight> all(){return SIGHTS.values();}
    /** This client's player's own. */
    public static Sight own(){var p=MinecraftClient.getInstance().player;return p==null?null:SIGHTS.get(p.getUuid());}
    /** Whether this client's player looks into the future now. */
    public static boolean localForesees(){var s=own();return s!=null&&s.on();}
    /** Whose Epitaph has {@code body} out of its own hands now (null: nobody's). */
    static Sight catcher(UUID body){
        if(SIGHTS.isEmpty())return null;
        for(var s:SIGHTS.values())if(s.on()&&s.has(body))return s;
        return null;
    }
    private static boolean caught;
    /** Whether this client's player is out of their own hands now: none of their keys do anything. */
    public static boolean localCaught(){return caught||!SIGHTS.isEmpty()&&MinecraftClient.getInstance().player!=null&&(caught=catcher(MinecraftClient.getInstance().player.getUuid())!=null);}
    static Future future(UUID body){return FUTURES.get(body);}
    static Collection<Future> futures(){return FUTURES.values();}
    /** The tick H is ready again as the server last told, for the cooldown list: none while it is on (it rests from when it is over). */
    public static long rests(UUID id){var s=SIGHTS.get(id);return s!=null&&s.on()?0:READY.getOrDefault(id,0L);}
    public static void forget(UUID id){READY.remove(id);}

    // ───────────────────────────── out of their own hands ─────────────────────────────

    /** The step their body does in the tick now under way (chosen as it begins, {@link #drive}; null: no mind has it now). */
    private static Step doing;
    /** The step this client's player's body does as this tick ends (null: no mind has it now). */
    private static Step now(PlayerEntity p){
        if(!localCaught())return null;var f=FUTURES.get(p.getUuid());
        if(f==null||!f.whole()||!p.isAlive()||p.hasVehicle()||p.isSpectator())return null;
        if(f.thrown!=Long.MIN_VALUE&&StandRush.ticks-f.thrown<8)return null;
        return f.at(f.clock());
    }
    /** Their body goes where its plan has it as this tick ends (StandClient's tick, before the player's own). */
    public static void drive(MinecraftClient mc){
        var p=mc.player;doing=null;if(p==null||mc.world==null||mc.isPaused())return;
        var st=doing=now(p);if(st==null)return;
        double dx=st.x-p.getX(),dy=st.y-p.getY(),dz=st.z-p.getZ();
        if(dx*dx+dy*dy+dz*dz>9){p.setPosition(st.x,st.y,st.z);dx=dy=dz=0;}
        // (on the ground it is walked there: pressed down as a body's weight does, up a step as Minecraft's own feet go)
        p.setVelocity(dx,st.ground&&Math.abs(dy)<.65?Math.min(dy,0)-.0784:dy,dz);p.fallDistance=0;
    }
    /** Something threw them (the server's word of their motion): their plan no longer moves them here, though the word that it is broken has yet to come. */
    public static void thrown(double x,double y,double z){
        var p=MinecraftClient.getInstance().player;if(p==null||!localCaught()||x*x+z*z<.01&&y<.1)return;
        var f=FUTURES.get(p.getUuid());if(f!=null)f.thrown=StandRush.ticks;
    }
    /** Their keys (BotandCamera.input): none of them moves their body while it is not theirs; it looks where its plan has it look. Returns whether it is so. */
    public static boolean steers(Input input){
        if(!localCaught())return false;
        input.movementForward=input.movementSideways=0;input.jumping=input.sneaking=false;
        input.pressingForward=input.pressingBack=input.pressingLeft=input.pressingRight=false;
        var p=MinecraftClient.getInstance().player;var st=doing;
        if(p!=null&&st!=null){
            p.setYaw(p.getYaw()+MathHelper.wrapDegrees(st.yaw-p.getYaw()));p.setHeadYaw(p.getYaw());p.setPitch(st.pitch);
        }
        return true;
    }
    /** Whether their body runs now (BotandCamera.sprinting). */
    public static boolean runs(){return doing!=null&&doing.run;}

    // ───────────────────────────── the key ─────────────────────────────

    private static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(KingCrimsonEpitaph.ENGINE);}
    /** H goes down or up (KeyboardMixin): King Crimson's user's is this. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();
        if(key!=GLFW.GLFW_KEY_H||mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldH)return false;heldH=false;return true;}
        if(heldH)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.kingCrimson(mc.player))return false;
        heldH=true;
        if(CrimsonPresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            changed(mc);
            // (it takes nothing of its user's hands: a punch in flight does not give way to it)
            EngineClient.skill(PREDICTION,SkillKeys.H,SkillKeys.TAP,null,predict(mc),false);
        }
        return true;
    }
    /** H pressed here: they look into the future at once if they may (the cooldown's edge left to the server). What it did. */
    private static int predict(MinecraftClient mc){
        var p=mc.player;long now=mc.world.getTime();UUID id=p.getUuid();var old=SIGHTS.get(id);
        boolean free=!localCaught()&&!CrimsonClone.localAway()&&!CrimsonErase.localErasing()&&!CrimsonErase.localHeld()&&!StandRush.localRushing()
            &&!HitStunClient.localStunned()&&!p.isSleeping()&&!StandTimeStop.stopped(p)&&!(old!=null&&old.on());
        int did=PREDICTION.press(now,free,GoldCasts.ready(rests(id)));
        if(GoldCasts.started(did)){
            var s=new Sight(id,p.getId(),Long.MIN_VALUE,0,mc.getTickDelta());s.here=true;s.pressedAt=now;SIGHTS.put(id,s);
            CrimsonWaveFx.began(mc,s);
        }
        return did;
    }

    /** For the checks: where the plan had {@code body} {@code back} of the server's ticks ago, as {that tick, x, y, z, what it did then}, or null (no plan of it holds, or it had none yet). */
    public static double[] foretold(UUID body,int back){
        var f=FUTURES.get(body);if(f==null||!f.whole())return null;var s=f.at(f.clock()-back);
        return s==null?null:new double[]{s.tick,s.x,s.y,s.z,s.act};
    }
    /** For the checks: the blows still to come of {@code body} as this client has been told, each as {the server's tick it lands, that of now, what it is (act, key, which of its row)}. */
    public static List<long[]> strikes(UUID body){
        var out=new ArrayList<long[]>();var f=FUTURES.get(body);if(f==null||!f.whole())return out;Step of=null;
        for(var s:f.steps){if(s.act!=0&&s.act!=KingCrimsonEpitaph.LET)of=s;if(s.blow&&s.tick>=f.clock())out.add(new long[]{s.tick,f.clock(),of==null?-1:of.act,of==null?-1:of.code,of==null?-1:of.swing});}
        return out;
    }
    /** For the checks: the ground each blow still to come of {@code body} passes over: {ticks until it lands, where its feet are then (x, z), the way it faces, how far it reaches, how wide to each side}; one held lands again until it is let go. */
    public static List<double[]> blows(UUID body){
        var out=new ArrayList<double[]>();var f=FUTURES.get(body);if(f==null||!f.whole())return out;Step of=null;boolean held=false;
        for(var s:f.steps){
            if(s.act==KingCrimsonEpitaph.LET)held=false;else if(s.act!=0){of=s;held=false;}
            if(s.blow)held=of!=null&&of.act==2&&of.code==dev.sangwoo.celestialfall.engine.SkillKeys.E;
            if(of!=null&&(s.blow||held)&&s.tick>=f.clock())out.add(new double[]{s.tick-f.clock(),s.x,s.z,s.yaw,of.reach,of.wide});
        }
        return out;
    }
    /** For the checks: who looks into the future ("user on/over age, how many taken"), whether this client's player is caught, what is known of each future, and the prediction's counters. */
    public static String describe(float delta){
        var out=new StringBuilder();
        for(var s:SIGHTS.values())out.append(String.format(java.util.Locale.ROOT,"%s %s %.2f s, %d taken; ",s.user.toString().substring(0,8),s.on()?"on":s.undone?"undone":"over",s.age(delta),s.count()));
        if(localCaught())out.append("caught here; ");
        for(var f:FUTURES.values()){var l=f.last();out.append(String.format(java.util.Locale.ROOT,"future %s #%d %s clock %d to %d; ",f.body.toString().substring(0,8),f.serial,f.whole()?"whole":"broken",f.clock(),l==null?-1:l.tick));}
        return out.append(GoldCasts.counters(PREDICTION)).toString();
    }
}
