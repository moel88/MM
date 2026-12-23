package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.stand.StoneFreeAttack;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;

/**
 * Stone Free's punches as this client sees and hears them (2.222.0, its basic attack: StoneFreeRules has the user's words).
 * Crazy Diamond's (DiamondCombo), which this follows step for step, on this figure's stances and its own sounds, on the
 * same times (its numbers are Crazy Diamond's: "크레이지 다이아몬드와 같게"): the attack key of a user whose stand is out
 * asks the server for a punch (held, it keeps asking); the server says when each punch of every user nearby starts, whom
 * it struck and whose guard took it, and when the attack rests or stops (StoneFreeAttack). Each punch runs on its own clock
 * from when the client heard of it, and the local player's own are predicted here (the server's very machine,
 * StoneSwings).
 * <p>
 * The stand comes round to the front of its user, and from its guard each punch loads (coiled away from the blow), holds
 * the load a moment, strikes faster and faster to land on the server's tick, freezes there a few frames (the hit-stop),
 * holds the blow and goes back to the guard; a new punch takes over from the last over a few frames, and the stand dashes
 * on into each blow as far as it takes to meet whoever stands there. 1 a left jab, 2 a right straight, 3 a left hook, 4 a
 * right with the whole body behind it. No thread in them (asked and answered: "실 없이 주먹만"). Faint blue afterimages
 * follow each strike. Once the punches stop it stays a moment in front and goes back to its user's shoulder. Everything
 * is a function of the punches' clocks.
 * <p>
 * Its sounds (made from recordings, tools/stand/make_stone_m1_sounds.py from the mod's own recordings: nothing
 * synthesized): each punch whooshes through the air, loudest as it lands; whoever it lands on is struck with a blow of its
 * own, played as the server's word comes. No shout (asked and answered: "주먹 소리만 (추천)"). Loud for its user and whom it
 * strikes, fading to 40 blocks.
 */
public final class StoneCombo {
    // ───────────────────────────── the keys ─────────────────────────────

    static final int SMOOTH=0,HOLD=1,STRIKE=2;
    record Key(float at,int stance,int ease){}
    static Key k(float at,int stance,int ease){return new Key(at,stance,ease);}
    /** When each punch lands (seconds after it starts: the server's contact) and how long it then stands still (the hit-stop). */
    public static final float[] HIT=new float[5],FREEZE={0,.05f,.05f,.08f,.13f};
    static{for(int c=1;c<=4;c++)HIT[c]=StoneFreeRules.M1_CONTACT[c]/20f;}
    /**
     * Each punch's keys on its own clock with the hit-stop taken out (Crazy Diamond's, DiamondCombo.KEYS, its times being
     * this stand's, StoneFreeRules.M1_CONTACT and M1_LENGTH): the jab and the cross load in 0.08 s and land at 0.2 s; the hook
     * loads to 0.27 s, holds it and lands at 0.5 s; the fourth coils up and back to 0.27 s, holds it, and lands at 0.5 s,
     * held out long while whom it struck flies. Each is back in its guard before the server's punch is over.
     */
    static final Key[][] KEYS={null,
        {k(0,GUARD,SMOOTH),k(.08f,JAB_WIND,SMOOTH),k(.1f,JAB_WIND,HOLD),k(HIT[1],JAB,STRIKE),k(.25f,JAB,HOLD),k(.44f,GUARD,SMOOTH)},
        {k(0,GUARD,SMOOTH),k(.08f,CROSS_WIND,SMOOTH),k(.1f,CROSS_WIND,HOLD),k(HIT[2],CROSS,STRIKE),k(.25f,CROSS,HOLD),k(.44f,GUARD,SMOOTH)},
        {k(0,GUARD,SMOOTH),k(.27f,HOOK_WIND,SMOOTH),k(.37f,HOOK_WIND,HOLD),k(HIT[3],HOOK,STRIKE),k(.55f,HOOK,HOLD),k(.81f,GUARD,SMOOTH)},
        {k(0,GUARD,SMOOTH),k(.27f,FINISH_WIND,SMOOTH),k(.385f,FINISH_WIND,HOLD),k(HIT[4],FINISH,STRIKE),k(.78f,FINISH,HOLD),k(1.06f,GUARD,SMOOTH)}};
    /** The stance each punch loads in, the one it strikes in, and the fist it strikes with (true: the right). */
    static final int[] WINDS={0,JAB_WIND,CROSS_WIND,HOOK_WIND,FINISH_WIND},STRIKES={0,JAB,CROSS,HOOK,FINISH};
    static final boolean[] RIGHT={false,false,true,false,true};
    /** How far the stand dashes on into each punch as it lands (blocks): for its fist to sink BITE into its target, within these (it stays right in front of its user). */
    static final float[] LUNGE_MIN={0,.3f,.35f,.4f,.6f},LUNGE_MAX={0,.85f,.9f,.95f,1.3f};
    /** How far each blow shoves the stand on through its target as it lands (blocks, in over two frames and soon gone). */
    static final float[] DRIVE={0,.12f,.12f,.18f,.3f};
    /**
     * Where it stands to punch: right in front of its user, AHEAD blocks on along the punch, RAISE higher than at its
     * shoulder (its rush's and its overdrive's: its fists land on a body's face and chest).
     */
    static final float AHEAD=.95f,BITE=.15f,RAISE=StoneRush.RAISE;
    /** Seconds: the first punch brings it round to the front (as its rush does); it turns to a new way. */
    static final float RISE=StandRush.RISE,TURN=.12f;
    /** Seconds a new punch takes to take over from the last (Star Platinum's: the jab and the cross snap in, the hook and the fourth take longer). */
    static final float[] BLEND={0,.1f,.12f,.2f,.2f};
    /** Seconds its stances take to take over from the pose it had (beside its user, or another skill's). */
    static final float TAKE=.1f;
    /** It stays in front this long once a punch is over (seconds; less once one is stopped short), then goes back over RETURN. */
    static final float LINGER=.45f,LINGER_STOPPED=.15f,RETURN=.4f;
    /** Seconds a punch stopped short takes to turn back to its guard (StarPlatinumRules.STOP_RETURN). */
    static final float BACK=dev.sangwoo.celestialfall.stand.StarPlatinumRules.STOP_RETURN/20f;
    /** The afterimages of a strike: how far behind each is (seconds) and how strongly it shows. */
    static final float[] GHOST_BACK={.02f,.04f,.065f},GHOST_ALPHA={.34f,.22f,.12f};

    // ───────────────────────────── the sounds ─────────────────────────────

    /** Where in each punch's whoosh its loudest moment is (seconds into its file: Gold Experience's, tools/stand/make_gold_sounds.py, played 5% slower by tools/stand/make_stone_m1_sounds.py), so when it is played: that moment as the fist lands. */
    static final float[] SWING_PEAK={0,.074f,.074f,.105f,.126f};
    /** Each punch's whoosh, and nothing more (asked and answered: "주먹 소리만 (추천)"). */
    static GoldSounds.Cue[] cues(int combo){return new GoldSounds.Cue[]{new GoldSounds.Cue(HIT[combo]-SWING_PEAK[combo],"stone_punch_swing_"+combo,1)};}
    /** The blow on whoever a punch lands on (one for each punch, the fourth the heaviest). */
    static String blow(int combo){return "stone_punch_hit_"+combo;}

    // ───────────────────────────── the punches heard ─────────────────────────────

    /**
     * A punch as heard: when it began, the server's age of it when it was sent and this client's tick then, which, its
     * way, how far ahead its target stood. (2.158.0) One of the local player's own that this client predicted (begun
     * here the frame its key went down) has the server's start once its news comes ({@link #start}: {@link #UNKNOWN}
     * till then) and its start on this client's clock ({@link #here}); {@link #id} is what it was first known by.
     */
    public static final class Punch {
        public long start;public final long id;long here=UNKNOWN;final long serverAge;long received;public final int combo;final float yaw,aim;
        /** Its clock (seconds) when it was stopped short (NaN: it was not) and when it landed (NaN: not yet). */
        float stopped=Float.NaN,landedAt=Float.NaN;
        /** Whom it struck and where they stood (their chest), whose guard took it. */
        int[] struck=new int[0],guarded=new int[0];Vec3d[] struckAt=new Vec3d[0],guardedAt=new Vec3d[0];
        final GoldSounds.Run sound;
        /** For the checks: how many blows were heard. */
        int blows;
        /** The server's word that it landed came before this client's clock of it reached its contact: its blow waits for that. */
        boolean blowDue;
        Punch(long start,long serverAge,long received,int combo,float yaw,float aim){this(start,start,serverAge,received,combo,yaw,aim);}
        Punch(long start,long id,long serverAge,long received,int combo,float yaw,float aim){
            this.start=start;this.id=id;this.serverAge=serverAge;this.received=received;this.combo=combo;this.yaw=yaw;this.aim=aim;sound=new GoldSounds.Run(cues(combo));
        }
        /** Whether this client predicted it (its own player's, begun here as the key went down). */
        public boolean predicted(){return here!=UNKNOWN;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        public boolean landed(){return !Float.isNaN(landedAt);}
        public float stopped(){return stopped;}
        public float yaw(){return yaw;}
        public int seed(){return (int)(id*31+combo*7919)&0x7fff;}
    }
    static final class User {final ArrayDeque<Punch> punches=new ArrayDeque<>();long ready;}
    /** A start not known (2.158.0: a predicted punch's server start before the server tells of it). */
    static final long UNKNOWN=Long.MIN_VALUE;
    /**
     * (2.158.0) The local player's punches as this client predicts them (engine.SwingPrediction, the server's very
     * machine, StandSwings.STONE): a press begins one here the frame the key goes down, a press kept begins its punch on
     * this client's tick; each is drawn as it begins ({@link #predicted}) and bound to the server's as its news comes.
     */
    static final dev.sangwoo.celestialfall.client.engine.SwingClient.Kind PREDICTED=dev.sangwoo.celestialfall.client.engine.SwingClient.register(new dev.sangwoo.celestialfall.client.engine.SwingClient.Kind(
        // StoneSwings: its punches give way to the stand's skills there (SwingPrediction.LEFT)
        "stone_free",new dev.sangwoo.celestialfall.stand.StoneSwings(),new dev.sangwoo.celestialfall.client.engine.SwingClient.Hooks(){
            @Override public boolean mine(){return StoneCombo.mine(MinecraftClient.getInstance());}
            // nor while one of the stand's skills holds its user (busy: the server's StoneFreeAttack.other, and the sewing)
            @Override public boolean able(){return CombatClient.combatInput()&&dev.sangwoo.celestialfall.client.engine.EngineClient.free()&&!busy();}
            // (a player the cooldowns are off for rests no less here: the server's word that it is ready sooner is taken, SwingPrediction.check)
            @Override public void prepare(dev.sangwoo.celestialfall.engine.Swings.Machine m){var s=(dev.sangwoo.celestialfall.stand.StandSwings)m;s.free=StandRush.localFreeAt();s.able=able();}
            @Override public void draw(int swing,long start){predicted(swing,start);}
            @Override public void stop(int swing,long start){undo(swing,start);}
            // (2.160.0) a punch left here for a skill's press (SwingPrediction.LEFT) the server kept to after all
            @Override public void adopt(int swing,long start,long startHere){fromWord(swing,start,startHere);}
        }));
    /** Whether one of the local player's Stone Free skills that use its hands holds them now as far as this client knows (the server's StoneFreeAttack.other, the sewing and the rush). */
    static boolean busy(){
        return StonePunch.localPunching()||StoneSever.localSevering()||StoneLasso.localLassoing()||StoneBeatdown.localOpening()||StoneBody.localSewing()||StandRush.localRushing();
    }
    private static final Map<UUID,User> USERS=new HashMap<>();
    private static Object world;
    private static long lastAsk=-100;
    /** (2.160.0) The world tick the attack key last asked here (StoneCombo.yieldTo: a punch begun this tick by a press, or by the machine's own turn). */
    private static long askedAt=Long.MIN_VALUE;
    private StoneCombo(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StoneFreeAttack.EVENT,(mc,handler,b,response)->{
            UUID user=b.readUuid();Identifier dimension=b.readIdentifier();int type=b.readUnsignedByte(),combo=b.readUnsignedByte();
            long start=b.readLong(),serverNow=b.readLong();float yaw=b.readFloat(),aim=b.readFloat();long ready=b.readLong();
            int n=b.readVarInt();if(n<0||n>256)return;
            int[] ids=new int[n];Vec3d[] at=new Vec3d[n];
            for(int i=0;i<n;i++){ids[i]=b.readInt();at[i]=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());}
            int m=b.readVarInt();if(m<0||m>256)return;
            int[] gids=new int[m];Vec3d[] gat=new Vec3d[m];
            for(int i=0;i<m;i++){gids[i]=b.readInt();gat[i]=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());}
            if(!Float.isFinite(yaw)||combo>4)return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                if(world!=mc.world){clear(mc);world=mc.world;}
                event(mc,user,type,combo,start,serverNow,yaw,aim,ready,ids,at,gids,gat);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(StoneCombo::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->clear(mc)));
    }
    private static void clear(MinecraftClient mc){for(var u:USERS.values())for(var p:u.punches)p.sound.stop(mc);USERS.clear();world=null;}
    private static void event(MinecraftClient mc,UUID id,int type,int combo,long start,long serverNow,float yaw,float aim,long ready,int[] ids,Vec3d[] at,int[] gids,Vec3d[] gat){
        var user=USERS.computeIfAbsent(id,k->new User());user.ready=ready;
        switch(type){
            case StoneFreeAttack.PUNCH->{
                if(combo<1)return;
                // (2.158.0) the local player's own, predicted here: bound to the punch drawn here that it is (or as it begins
                // here); one this client never drew is drawn from the server's word, as before, and the prediction takes it up
                boolean own=own(mc,id);
                if(own){
                    long here=PREDICTED.began(combo,start,ready,mc.world.getTime());
                    if(here==dev.sangwoo.celestialfall.engine.SwingPrediction.UPCOMING)return;
                    if(here!=dev.sangwoo.celestialfall.engine.SwingPrediction.NONE){var drawn=findHere(user,here,combo);if(drawn!=null)drawn.start=start;return;}
                }
                var punch=new Punch(start,serverNow-start,StandRush.ticks,combo,yaw,Float.isFinite(aim)?aim:Float.NaN);add(id,user,punch);
                if(own)PREDICTED.prediction.adopted(combo,PREDICTED.prediction.here(start),false,mc.world.getTime());
            }
            case StoneFreeAttack.LANDED->{
                var p=find(user,start);if(p==null)return;
                p.landedAt=(serverNow-start)/20f;p.struck=ids;p.struckAt=at;p.guarded=gids;p.guardedAt=gat;
                // the blow on whom it struck: now, as the fist lands on the punch's clock; but if the word came before this
                // client's clock of the punch is there (its start heard late, the first multiplayer check: the blow 0.1 s
                // before the fist), when it is (tick)
                if(ids.length>0&&!p.sound.wasCut()){if(p.age(0)+1e-4f>=HIT[p.combo])blow(mc,id,p);else p.blowDue=true;}
            }
            case StoneFreeAttack.STOPPED->{
                // (2.158.0) the local player's: the prediction rests from now as the server does, and every punch drawn
                // here past the one stopped stops too
                if(own(mc,id)){
                    PREDICTED.prediction.stopped(ready,mc.world.getTime());
                    for(var q:user.punches)if(q.predicted()&&(q.start==UNKNOWN||q.start>start))stop(q);
                }
                var p=find(user,start);if(p==null)return;
                stop(p);
            }
            case StoneFreeAttack.RESTS->{if(own(mc,id))PREDICTED.prediction.rests(ready,mc.world.getTime());}
            default->{}
        }
    }
    /** A punch begins to be drawn; (2.238.0) time can be erased out of it (King Crimson's clone struck: TimeSkips), once the server tells of it and until it is stopped short. */
    private static void add(UUID id,User user,Punch p){
        user.punches.addLast(p);while(user.punches.size()>3)user.punches.removeFirst();
        dev.sangwoo.celestialfall.client.engine.TimeSkips.motion(id,StoneFreeRules.M1_LENGTH[p.combo],()->p.start==UNKNOWN||!Float.isNaN(p.stopped)||USERS.get(id)!=user||!user.punches.contains(p)?-1:Math.round(p.age(0)*20),n->p.received-=n);
    }
    /** Whether {@code id} is the local player's, its punches predicted here (2.158.0: the server takes the engine's input). */
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&dev.sangwoo.celestialfall.client.engine.EngineClient.swinging()==PREDICTED;}
    /** A punch stops short now: its whoosh fades out with it if it had not landed. */
    private static void stop(Punch p){
        if(!Float.isNaN(p.stopped))return;
        p.stopped=Math.max(0,p.age(0));
        // stopped before it landed: its whoosh fades out with it
        if(!p.landed())p.sound.cut();
    }
    private static Punch find(User u,long start){if(start==UNKNOWN)return null;for(var p:u.punches)if(p.start==start)return p;return null;}
    /** (2.158.0) The local player's predicted punch {@code combo} begun at {@code here} on this client's clock (null if it no longer shows). */
    private static Punch findHere(User u,long here,int combo){for(var p:u.punches)if(p.here==here&&p.combo==combo)return p;return null;}
    /**
     * (2.158.0) A punch the prediction began here now at {@code start} on this client's world clock: drawn at once, the
     * way its user faces, as far out as whoever stands in its way (what the server will say as it begins it). Its server
     * start is the prediction's if the server began it already.
     */
    static void predicted(int combo,long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null||combo<1||combo>4)return;
        if(world!=mc.world){clear(mc);world=mc.world;}
        UUID id=mc.player.getUuid();var user=USERS.computeIfAbsent(id,k->new User());
        float yaw=net.minecraft.util.math.MathHelper.wrapDegrees(mc.player.getYaw());
        long now=mc.world.getTime();
        var punch=new Punch(UNKNOWN,start,Math.max(0,now-start),StandRush.ticks,combo,yaw,aim(mc,combo,yaw));punch.here=start;
        long bound=PREDICTED.prediction.boundFor(combo);
        if(bound!=dev.sangwoo.celestialfall.engine.SwingPrediction.NONE)punch.start=bound;
        add(id,user,punch);
    }
    /**
     * (2.160.0) One of the stand's skills begins here at {@code now} (its prediction): the punch in flight stops short (or
     * the combo is cut off, a press kept let go), as the server's StoneFreeAttack.yieldTo has it, the attack resting
     * from now. When the stand is back in its guard from a punch it stopped (the rush starts then, as on the server:
     * StarPlatinumRules.STOP_RETURN).
     */
    public static long yieldTo(long now){
        var m=(dev.sangwoo.celestialfall.stand.StandSwings)PREDICTED.prediction.shadow;
        // a punch the machine began by itself this very tick (a press kept: its turn here comes before this tick's keys,
        // SwingClient.Kind) was never begun there: the server takes the skill's press before its turn, cutting the combo
        // off, the punch's press let go. Not here either: it never shows (and the stand is back in its guard no later)
        boolean fresh=m.flying(now)&&m.start==now&&askedAt!=now;long was=m.stoppedAt;
        m.stop(now,false);
        // (the combo cut off there between punches: resting from now, whatever the fourth punch begun here would have rested for)
        if(fresh){m.stoppedAt=was;m.ready=m.noCooldown?now:now+m.rules.rest();}
        var mc=MinecraftClient.getInstance();
        if(mc.player!=null){
            var user=USERS.get(mc.player.getUuid());
            if(user!=null)for(var p:user.punches)if(Float.isNaN(p.stopped)&&p.age(0)<end(p)){
                if(fresh&&p.predicted()&&p.here==now){p.stopped=0;p.sound.cut();}
                else stop(p);
            }
        }
        return Math.max(now,m.stoppedAt+dev.sangwoo.celestialfall.stand.StarPlatinumRules.STOP_RETURN);
    }
    /**
     * (2.160.0) A punch of the local player's the prediction did not draw that the server kept to after all (one left,
     * SwingPrediction.LEFT, the server taking no skill from it): drawn from its word now, begun at {@code here} on this
     * client's clock, the way its user faces (as StandAttack.fromWord).
     */
    static void fromWord(int combo,long start,long here){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null||combo<1||combo>4)return;
        if(world!=mc.world){clear(mc);world=mc.world;}
        UUID id=mc.player.getUuid();var user=USERS.computeIfAbsent(id,k->new User());
        float yaw=net.minecraft.util.math.MathHelper.wrapDegrees(mc.player.getYaw());
        var punch=new Punch(start,Math.max(0,mc.world.getTime()-here),StandRush.ticks,combo,yaw,aim(mc,combo,yaw));
        add(id,user,punch);
    }
    /** (2.158.0) A punch drawn here the server never came to: it stops short. */
    static void undo(int combo,long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var user=USERS.get(mc.player.getUuid());if(user==null)return;
        var p=findHere(user,start,combo);if(p!=null)stop(p);
    }
    /** How far ahead the nearest one in its way stands as this client sees them, to the near side of their body, or NaN (the server's StoneFreeAttack.aim). */
    static float aim(MinecraftClient mc,int combo,float yaw){
        var user=mc.player;Vec3d at=user.getPos(),f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);
        double best=Double.NaN;
        for(var e:mc.world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,new net.minecraft.util.math.Box(at,at).expand(dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH_BIG+2),e->
            e!=user&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!StoneFreeRules.m1Lane(combo,ahead,d.dotProduct(r),d.y,half)||!user.canSee(e))continue;
            if(!(ahead-half>=best))best=ahead-half;
        }
        return (float)best;
    }
    /** The blow of punch {@code p} of user {@code id} on whom it struck: loud for its user and them, from where they were. */
    private static void blow(MinecraftClient mc,UUID id,Punch p){
        p.blowDue=false;
        var u=mc.world.getPlayerByUuid(id);boolean ours=mc.player!=null&&mc.player.getUuid().equals(id);
        for(int e:p.struck)if(mc.player!=null&&mc.player.getId()==e)ours=true;
        Vec3d[] from=new Vec3d[p.struckAt.length+1];System.arraycopy(p.struckAt,0,from,0,p.struckAt.length);from[p.struckAt.length]=u==null?null:u.getPos();
        if(GoldSounds.play(mc,blow(p.combo),GoldSounds.volume(mc,ours,from),1)!=null)p.blows++;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null||!MapClient.enabled()){if(!USERS.isEmpty()||world!=null)clear(mc);return;}
        if(world!=mc.world){clear(mc);world=mc.world;}
        if(mc.isPaused())return;
        for(var e:USERS.entrySet()){
            var user=mc.world.getPlayerByUuid(e.getKey());
            boolean mine=mc.player!=null&&mc.player.getUuid().equals(e.getKey());
            for(var p:e.getValue().punches){
                float t=p.age(0);if(t>length(p)+1)continue;
                if(p.blowDue&&t+1e-4f>=HIT[p.combo]){if(p.sound.wasCut())p.blowDue=false;else blow(mc,e.getKey(),p);}
                boolean ours=mine;for(int id:p.struck)if(mc.player!=null&&mc.player.getId()==id)ours=true;
                p.sound.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos()));
            }
        }
        // a punch long over is let go (its user gone from sight, or simply done)
        USERS.entrySet().removeIf(e->{
            e.getValue().punches.removeIf(p->p.age(0)>length(p)+1.5f);
            return e.getValue().punches.isEmpty()&&e.getValue().ready<=mc.world.getTime()&&mc.world.getPlayerByUuid(e.getKey())==null;
        });
        // held, the attack keeps asking: the server keeps a press made a little before the next punch may start
        if(mc.player!=null&&mc.options.attackKey.isPressed()&&StandRush.ticks-lastAsk>=2&&mine(mc)&&!dev.sangwoo.celestialfall.client.meteor.MeteorClient.pickaxeInHand()&&!dev.sangwoo.celestialfall.client.commerce.CommerceClient.fruitInHand())ask(mc);
    }

    // ───────────────────────────── the key ─────────────────────────────

    /** Whether the local player's attack is their Stone Free's punches now. */
    static boolean mine(MinecraftClient mc){return mc.player!=null&&StonePresence.out(mc.player);}
    /** The local player's attack is their stand's punches: the attack key breaks no blocks. */
    public static boolean punching(){return mine(MinecraftClient.getInstance());}
    /**
     * Whether the local player's stand is throwing a punch now as far as this client knows (its newest punch not over
     * nor stopped short: the server's StoneFreeAttack.punching, which its sewing waits for).
     */
    public static boolean localPunching(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return false;
        var u=USERS.get(mc.player.getUuid());if(u==null||u.punches.isEmpty())return false;
        var p=u.punches.peekLast();return p.age(0)<end(p);
    }
    /** The attack key, pressed: Stone Free punches if it is out (whatever the hand holds). Returns whether it took the press. */
    public static boolean punch(){
        var mc=MinecraftClient.getInstance();
        if(!mine(mc))return false;
        ask(mc);
        return true;
    }
    private static void ask(MinecraftClient mc){
        if(!CombatClient.combatInput()||!ClientPlayNetworking.canSend(StoneFreeAttack.INPUT))return;
        if(lastAsk==StandRush.ticks)return;
        BotandCamera.prepareInteraction();
        // the way it goes is the way the player faces now: the turn goes to the server before the press
        mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
        // (2.158.0) on the combat engine: the punch begun here at once, the press sent with its number and this client's time
        if(!dev.sangwoo.celestialfall.client.engine.EngineClient.swing(PREDICTED))ClientPlayNetworking.send(StoneFreeAttack.INPUT,PacketByteBufs.empty());
        lastAsk=StandRush.ticks;askedAt=mc.world==null?Long.MIN_VALUE:mc.world.getTime();
    }

    // ───────────────────────────── the pose ─────────────────────────────

    static float clamp(float v){return v<0?0:v>1?1:v;}
    static float smooth(float v){v=clamp(v);return v*v*(3-2*v);}
    /** Ease into a key: smoothly, holding the stance, or striking (faster and faster, at full speed as it lands). */
    static float ease(int ease,float x){x=clamp(x);return ease==STRIKE?(float)Math.pow(x,1.6):smooth(x);}
    /** The punch's own clock as its body moves on it: time stands still for the hit-stop. */
    static float warp(int combo,float t){float hit=HIT[combo];return t<hit?t:t<hit+FREEZE[combo]?hit:t-FREEZE[combo];}
    /** When a punch is over (seconds on its clock): its stand back in its guard, or stopped short. */
    static float end(Punch p){return Float.isNaN(p.stopped)?StoneFreeRules.M1_LENGTH[p.combo]/20f:p.stopped;}
    static float linger(Punch p){return Float.isNaN(p.stopped)?LINGER:LINGER_STOPPED;}
    /** How long a punch shows (seconds): its keys and its stand in front, then its way back. */
    static float length(Punch p){return end(p)+linger(p)+RETURN+.2f;}
    /** Adds the stances of punch {@code combo} at {@code u} seconds on its clock with the hit-stop taken out into {@code w}, {@code share} of them. */
    static void stances(int combo,float u,float[] w,float share){
        var keys=KEYS[combo];
        if(u<=keys[0].at){w[keys[0].stance]+=share;return;}
        for(int i=1;i<keys.length;i++){
            if(u>keys[i].at)continue;
            float s=ease(keys[i].ease,(u-keys[i-1].at)/(keys[i].at-keys[i-1].at));
            w[keys[i-1].stance]+=share*(1-s);w[keys[i].stance]+=share*s;return;
        }
        w[keys[keys.length-1].stance]+=share;
    }
    /** Adds the stances of punch {@code p} at {@code t} seconds on its clock: stopped short, from where it was back to the guard. */
    static void stances(Punch p,float t,float[] w,float share){
        if(!Float.isNaN(p.stopped)&&t>p.stopped){
            float back=smooth((t-p.stopped)/BACK);
            stances(p.combo,warp(p.combo,p.stopped),w,share*(1-back));w[GUARD]+=share*back;return;
        }
        stances(p.combo,warp(p.combo,Math.max(0,t)),w,share);
    }
    /** Off fast and settling in (StandPunch.burst). */
    static float burst(float u){return StandPunch.burst(u);}
    /** How far the stand is out in front for this punch: brought round as it starts, sent back once it is over. */
    static float envelope(Punch p,float t){return burst(t/RISE)*(1-smooth((t-end(p)-linger(p))/RETURN));}
    /** How far its stances have taken over from the pose it had (beside its user, or another skill's). */
    static float takeOver(Punch p,float t){return smooth(t/TAKE)*(1-smooth((t-end(p)-linger(p))/RETURN));}
    /** How strongly this punch strikes now (its striking stance's share): what the dash goes by. */
    static float striking(Punch p,float t){float[] w=new float[NAMES.size()];stances(p,t,w,1);return w[STRIKES[p.combo]];}
    /** How far the stand dashes on into this punch as it lands (blocks): for its fist to sink BITE into its target's near side. */
    static float lunge(Punch p){
        float min=LUNGE_MIN[p.combo],max=LUNGE_MAX[p.combo];
        if(Float.isNaN(p.aim))return min;
        float need=p.aim+BITE-(AHEAD+StoneRush.fists()[STRIKES[p.combo]][RIGHT[p.combo]?1:0][0]);
        return Math.max(min,Math.min(max,need));
    }
    /** The shove of a blow as it lands (blocks): in over two frames, gone in a few more (none for a punch stopped before it landed). */
    static float drive(Punch p,float t){
        if(!Float.isNaN(p.stopped)&&p.stopped<HIT[p.combo])return 0;
        return DRIVE[p.combo]*StandPunch.kick(t,HIT[p.combo],.07f);
    }
    /** When the punch's strike starts on its clock (seconds): the key before its striking one. */
    static float strikeFrom(int combo){var keys=KEYS[combo];for(int i=1;i<keys.length;i++)if(keys[i].ease==STRIKE)return keys[i-1].at;return HIT[combo];}
    /** The afterimages: from the moment the strike starts, through the blow and its hit-stop, gone soon after (not for a punch stopped before it landed). */
    static float ghost(Punch p,float t){
        float hit=HIT[p.combo];
        if(!Float.isNaN(p.stopped)&&p.stopped<hit)return 0;
        return smooth((t-strikeFrom(p.combo))/.03f)*(1-smooth((t-hit-FREEZE[p.combo])/.1f));
    }
    /** How much light has gathered in the fourth's drawn-back fist {@code t} seconds in (0 to 1; none for the others): up as it coils, gone as it strikes. */
    static float charge(Punch p,float t){
        if(p.combo!=4)return 0;
        float c=smooth((t-.05f)/.3f)*(1-smooth((t-strikeFrom(4))/(HIT[4]-strikeFrom(4))));
        return Float.isNaN(p.stopped)?c:c*(1-smooth((t-p.stopped)/BACK));
    }
    static float wrap(float degrees){degrees%=360;if(degrees>=180)degrees-=360;if(degrees<-180)degrees+=360;return degrees;}

    /** The newest punch of this player's and the one before it that still shows ({@code back} seconds ago): {now, before} (either may be null). */
    private static Punch[] pair(UUID id,float delta,float back){
        var u=USERS.get(id);if(u==null||u.punches.isEmpty())return null;
        Punch now=null,before=null;
        for(var p:u.punches){if(p.age(delta)-back<0)continue;before=now;now=p;}
        if(now==null)return null;
        if(now.age(delta)-back>length(now))return null;
        if(before!=null&&before.age(delta)-back>length(before))before=null;
        return new Punch[]{now,before};
    }
    /**
     * The punches this frame ({@code back} seconds ago: an afterimage) on a look that already holds the stand's pose
     * (beside its user, or another skill's): the newest punch's stances, and the last one's while the newest takes over
     * from it, take over from the look's as it comes round, and {@code shape} says where it stands. Returns whether
     * they show.
     */
    static boolean pose(UUID id,float delta,float back,StoneFreeLook look,GoldRush.Shape shape,float[] scratch){
        var pair=pair(id,delta,back);if(pair==null)return false;
        Punch now=pair[0],before=pair[1];
        float t=now.age(delta)-back,tb=before==null?0:before.age(delta)-back;
        Arrays.fill(scratch,0);
        float take=before==null?1:smooth(t/BLEND[now.combo]);
        stances(now,t,scratch,take);
        if(take<1)stances(before,tb,scratch,1-take);
        float in=Math.max(takeOver(now,t),before==null?0:takeOver(before,tb));
        for(int i=0;i<scratch.length;i++)look.weights[i]=look.weights[i]*(1-in)+scratch[i]*in;
        look.armL=look.armL*(1-in)+in;look.armR=look.armR*(1-in)+in;
        shape.engage=Math.max(envelope(now,t),before==null?0:envelope(before,tb));
        float turn=before==null?1:smooth(t/TURN);
        shape.yaw=before==null?now.yaw:before.yaw+wrap(now.yaw-before.yaw)*turn;
        shape.ahead=AHEAD+lunge(now)*striking(now,t)*take+(before==null?0:lunge(before)*striking(before,tb)*(1-take))+drive(now,t)+(before==null?0:drive(before,tb));
        shape.raise=RAISE;shape.side=0;shape.inward=0;
        return true;
    }
    /** How strongly this player's strike afterimages show this frame (0 when they do not). */
    static float ghost(UUID id,float delta){
        var pair=pair(id,delta,0);if(pair==null)return 0;
        float g=ghost(pair[0],pair[0].age(delta));
        if(pair[1]!=null)g=Math.max(g,ghost(pair[1],pair[1].age(delta)));
        return g;
    }
    /**
     * (2.222.0) How much of an afterimage {@code back} seconds behind shows for where the stand was then (0 to 1). The
     * first punch of a combo (none before it still showing) brings the stand round from beside its user, and its strike
     * starts before it is out in front: an afterimage of it then lies across its user, and its added light turned its
     * user white in the first film. None while it comes round, all once it is out ({@link #SETTLED} of the way: about
     * 0.14 s in); always all for the punches after the first, which strike from where the last one left it.
     */
    static float settled(UUID id,float delta,float back){
        var pair=pair(id,delta,back);if(pair==null)return 0;
        if(pair[1]!=null)return 1;
        return smooth((burst((pair[0].age(delta)-back)/RISE)-SETTLED)/(1-SETTLED));
    }
    /** How far round from its user's shoulder the stand is (StandPunch.burst of its rise) before a first punch's afterimages begin to show. */
    static final float SETTLED=.8f;
    /** How much light gathers in the fourth's fist this frame (its aura burns brighter with it). */
    static float charge(UUID id,float delta){var pair=pair(id,delta,0);return pair==null?0:charge(pair[0],pair[0].age(delta));}
    /** The age of this player's newest punch this frame (seconds), or NaN if none shows: the stand's skills are laid in the order they began. */
    static float newest(UUID id,float delta){var pair=pair(id,delta,0);return pair==null?Float.NaN:pair[0].age(delta);}
    /** Where punch {@code p}'s striking fist's knuckles are {@code t} seconds in (blocks ahead, to its right and up from the stand's feet, at its size 1). */
    static float[] fist(Punch p,float t){
        float[] w=new float[NAMES.size()];stances(p,t,w,1);float[] out=new float[3];int side=RIGHT[p.combo]?1:0;
        for(int s=0;s<w.length;s++){
            if(w[s]<=0)continue;
            float[] f=StoneRush.fists()[s][side];
            for(int i=0;i<3;i++)out[i]+=f[i]*w[s];
        }
        return out;
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    /** Everyone whose punches still show, with theirs (oldest first). */
    static Map<UUID,List<Punch>> all(){
        var out=new HashMap<UUID,List<Punch>>();
        for(var e:USERS.entrySet())if(!e.getValue().punches.isEmpty())out.put(e.getKey(),new ArrayList<>(e.getValue().punches));
        return out;
    }
    /** The world tick this player's attack is ready again after its rest (0 if it has not rested). */
    public static long ready(UUID id){var u=USERS.get(id);return u==null?0:u.ready;}
    /** This player's stand is not Stone Free: its rest is gone, as the server forgets it. */
    public static void forget(UUID id){var u=USERS.get(id);if(u!=null)u.ready=0;}
    /** For the checks: this player's newest punch as "combo,age,landed,struck,guarded,stopped,sounds,blows", or null. */
    public static String describe(UUID id,float delta){
        var u=USERS.get(id);if(u==null||u.punches.isEmpty())return null;var p=u.punches.peekLast();
        return String.format(java.util.Locale.ROOT,"%d,%.2f,%d,%d,%d,%d,%d,%d",p.combo,p.age(delta),p.landed()?1:0,p.struck.length,p.guarded.length,Float.isNaN(p.stopped)?0:1,p.sound.heard(),p.blows);
    }
    /** For the tests: a punch heard {@code serverAge} ticks after it began, at this client's tick {@code received}. */
    static Punch heard(int combo,long received,float yaw,float aim){return new Punch(0,0,received,combo,yaw,aim);}
    /** For the tests: this player's punches as heard. */
    static void put(UUID id,Punch... punches){var u=USERS.computeIfAbsent(id,k->new User());u.punches.clear();u.punches.addAll(Arrays.asList(punches));}
}
