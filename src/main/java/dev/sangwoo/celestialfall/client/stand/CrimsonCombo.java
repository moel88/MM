package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.client.engine.SwingClient;
import dev.sangwoo.celestialfall.client.engine.TimeSkips;
import dev.sangwoo.celestialfall.engine.SwingPrediction;
import dev.sangwoo.celestialfall.engine.Swings;
import dev.sangwoo.celestialfall.stand.CrimsonSwings;
import dev.sangwoo.celestialfall.stand.KingCrimsonAttack;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.StandSwings;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.CrimsonPunch.smooth;
import static dev.sangwoo.celestialfall.stand.KingCrimsonStance.*;

/**
 * King Crimson's basic attack as this client sees and hears it (2.244.0; user: "평타를 만들자", and of the four ways asked
 * about "손날을 섞은 4타 (추천)": the server's KingCrimsonAttack judges it, KingCrimsonRules has the numbers, which are Star
 * Platinum's: "스타플래티나와 같게"). The attack key of a user whose stand is out asks the server for a blow (held, it keeps
 * asking); the server says when each blow of every user nearby starts, whom it struck and whose guard took it, and when the
 * attack rests or stops. Each runs on its own clock from when the client heard of it, and the local player's own are
 * predicted here (the server's very machine, CrimsonSwings).
 * <ul>
 * <li>The stand comes round to the front of its user, right before them on the line to whoever is first in the way of the
 * blow, facing straight down it (as in its E, {@link CrimsonHeavy}, and as every other stand does), and strikes: 1 the back of
 * its left hand across their face, 2 its right fist into their chest, 3 the edge of its left hand, level, through their
 * neck, 4 the edge of its right hand from over its shoulder down across them with its whole body behind it. Each is wound up
 * a step back and driven in with a lunge, freezes a few frames as it lands (the hit-stop), and goes on past them; the next
 * comes out of where it ended ({@link CrimsonMoves#COMBO}, one laid over the other).
 * <li>Once they stop it stays a moment in front and goes back to its user's shoulder. From the fourth on, which throws them,
 * it stays where it struck whom it threw.
 * <li>Into the back of one its user's Epitaph has caught it is the great blow instead ({@link CrimsonErase#strike}).
 * <li>In the time its user erased (Y, {@link CrimsonClone}) they are on their own screen alone, through whoever is there.
 * </ul>
 * All of it is a function of the blows' clocks. Its sounds are made of recordings the mod has
 * (tools/stand/make_crimson_m1_sounds.py; user: "모드에 있는 타격음으로 (추천)"): each blow's swing, loudest as it lands, and the
 * blow on whoever it lands on, played as the server's word comes. No shout. Loud for its user and whom it strikes, fading
 * to 40 blocks.
 */
public final class CrimsonCombo {
    /** When each blow lands (seconds after it starts: the server's contact) and how long it then stands still (the hit-stop), by blow from 1. */
    public static final float[] HIT=new float[5],FREEZE={0,.05f,.05f,.08f,.13f};
    static{for(int c=1;c<=4;c++)HIT[c]=KingCrimsonRules.M1_CONTACT[c]/20f;}
    /** Which hand each is (true: the left), and the stance it lands in. */
    static final boolean[] LEFT={false,true,false,true,false};
    static final int[] HITS={0,BACKHAND,FIST,EDGE,HEW};
    /** How far up whom it strikes each lands (of their height), and where their middle is then from its knuckles (blocks on, and to the stand's right): the sweeping ones have only just come to them. */
    static final float[] HIGH={0,.87f,.72f,.8f,.78f},BEYOND={0,.14f,.1f,.12f,.1f},BESIDE={0,.12f,-.1f,.2f,-.22f};
    /** How much of the way whom it strikes would be to a side of it as each lands it stands to the other side for that (2.244.1: it is right before its user; its hand is off their middle by the rest). */
    static final float SWAYS=.5f;
    /** No further out from its user than this for these (blocks): about as far as the others go for theirs, whose arms are longer. */
    static final float FAR=2.5f;
    /** How far back from where it strikes from each is wound up (blocks), the least of that with someone close to its user (CrimsonPunch.before), and how far the blow shoves it on through them as it lands (in over two frames and soon gone). */
    static final float[] STEPS={0,.25f,.2f,.3f,.55f},LEAST={0,.2f,.15f,.25f,.4f},DRIVE={0,.1f,.12f,.12f,.25f};
    /** Seconds: its lunge as a blow lands; it follows another one it has turned to. */
    static final float LUNGE=.09f,TURNS=.1f;
    /**
     * By when (seconds into a blow, from the first frame it is drawn in on, {@link #done}): the first has brought it round
     * to the front of its user; it has come from the last one's place to this one's; its stances have taken over from
     * whatever the stand was at (the blow before it, another skill, or at rest beside its user).
     */
    static final float RISE=.2f;
    static final float[] OVER={0,.14f,.14f,.3f,.3f},BLEND={0,.135f,.135f,.2f,.2f};
    /** It stays in front this long once a blow is over (seconds; less once one is stopped short), then goes back over RETURN; one stopped short is let go of over BACK. */
    static final float LINGER=.45f,LINGER_STOPPED=.15f,RETURN=.4f,BACK=StarPlatinumRules.STOP_RETURN/20f;

    // ───────────────────────────── the sounds ─────────────────────────────

    /** Where in each blow's swing its loudest moment is (seconds into its file, tools/stand/make_crimson_m1_sounds.py), so when it is played: that moment as the hand lands. */
    static final float[] SWING_PEAK={0,.098f,.08f,.138f,.145f};
    /** Each blow's swing, and nothing more. */
    static GoldSounds.Cue[] cues(int combo){return new GoldSounds.Cue[]{new GoldSounds.Cue(HIT[combo]-SWING_PEAK[combo],"crimson_punch_swing_"+combo,1)};}
    /** The blow on whoever one lands on (each its own, the fourth the heaviest). */
    static String blow(int combo){return "crimson_punch_hit_"+combo;}

    // ───────────────────────────── the blows heard ─────────────────────────────

    /**
     * A blow as heard: when it began, the server's age of it when it was sent and this client's tick then, which, its way,
     * how far ahead its target stood. One of the local player's own that this client predicted (begun here the frame its key
     * went down) has the server's start once its news comes ({@link #start}: {@link #UNKNOWN} till then) and its start on
     * this client's clock ({@link #here}); {@link #id} is what it was first known by.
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
        /** In the time its user erased: on their own screen alone, through everyone. */
        boolean apart;
        /** Its clock the first time its stand was posed for it (NaN: not yet). */
        float shown=Float.NaN;
        /** Where its hand was as it landed and the way it went then (the world's), as first drawn landed (null: not yet); and the way the hand came through them, once it has ({@link #swing}). */
        Vec3d hitAt,go;Vec3d[] swung;
        /** The way its stand faced then, and whether someone was in its way as this client saw it (whom it struck is the server's word: what it does to them waits for that). */
        float faced;boolean someone;
        /** Its clock as the word of whom it met is first drawn (seconds; NaN: not yet): what it does to them begins then (CrimsonComboFx). */
        float told=Float.NaN;
        Punch(long start,long serverAge,long received,int combo,float yaw,float aim){this(start,start,serverAge,received,combo,yaw,aim);}
        Punch(long start,long id,long serverAge,long received,int combo,float yaw,float aim){
            this.start=start;this.id=id;this.serverAge=serverAge;this.received=received;this.combo=combo;this.yaw=yaw;this.aim=aim;sound=new GoldSounds.Run(cues(combo));
        }
        /** Whether this client predicted it (its own player's, begun here as the key went down). */
        public boolean predicted(){return here!=UNKNOWN;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        public boolean landed(){return !Float.isNaN(landedAt);}
        /** Whether it struck someone, or a guard took it (the server's word). */
        boolean met(){return struck.length+guarded.length>0;}
        /** Whether it was stopped short before it landed. */
        boolean cut(){return stopped<HIT[combo];}
        public float stopped(){return stopped;}
        public float yaw(){return yaw;}
        public int seed(){return (int)(id*31+combo*7919)&0x7fff;}
    }
    /** One user's blows, the last few, and whom their stand is turned on through them: one object while they go on, so that it goes from one blow's place to the next's by itself. */
    static final class User {
        final ArrayDeque<Punch> punches=new ArrayDeque<>();long ready;
        /** Whom it is turned on (entity id, -1 no one) and since when (seconds on this client's clock; NaN: from the next frame drawn on); it stays turned where it is (the fourth has landed). */
        int target=-1;double aimedAt=-9;boolean held;
        /** How far, which way (degrees), how much higher and how tall they were as last drawn, and as it turned to them (null: it was at rest). */
        float[] aim,from;
        /** Its body as it was last drawn: its feet, the way it faces, its size, and the frame. */
        Vec3d at;float facing,scale=1;long frame=-1;
        /** Seconds since its newest blow began this frame (NaN: none has). */
        float age(float delta){float a=Float.NaN;for(var p:punches){float t=p.age(delta);if(t>=0)a=t;}return a;}
    }
    /** A start not known (a predicted blow's server start before the server tells of it). */
    static final long UNKNOWN=Long.MIN_VALUE;
    /**
     * The local player's blows as this client predicts them (engine.SwingPrediction, the server's very machine,
     * StandSwings.CRIMSON): a press begins one here the frame the key goes down, a press kept begins its blow on this
     * client's tick; each is drawn as it begins ({@link #predicted}) and bound to the server's as its news comes.
     */
    static final SwingClient.Kind PREDICTED=SwingClient.register(new SwingClient.Kind("king_crimson",new CrimsonSwings(),new SwingClient.Hooks(){
        @Override public boolean mine(){return CrimsonCombo.mine(MinecraftClient.getInstance());}
        @Override public boolean able(){return CombatClient.combatInput()&&EngineClient.free()&&!busy();}
        // (a player the cooldowns are off for rests no less here: the server's word that it is ready sooner is taken, SwingPrediction.check)
        @Override public void prepare(Swings.Machine m){((StandSwings)m).able=able();}
        @Override public void draw(int swing,long start){predicted(swing,start);}
        @Override public void stop(int swing,long start){undo(swing,start);}
        // a blow left here for a skill's press (SwingPrediction.LEFT) the server kept to after all
        @Override public void adopt(int swing,long start,long startHere){fromWord(swing,start,startHere);}
    }));
    /** Whether one of the local player's other King Crimson skills holds them now as far as this client knows (R, tapped and held, E, T and the second after it failed, a blow into a branded back; H holds no hands, and Y's time is their own). */
    static boolean busy(){return CrimsonPunch.localPunching()||CrimsonErase.localErasing()||CrimsonErase.localHeld()||StandRush.localRushing();}
    private static final Map<UUID,User> USERS=new HashMap<>();
    private static Object world;
    private static long lastAsk=-100;
    /** The world tick the attack key last asked here ({@link #yieldTo}: a blow begun this tick by a press, or by the machine's own turn). */
    private static long askedAt=Long.MIN_VALUE;
    private CrimsonCombo(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(KingCrimsonAttack.EVENT,(mc,handler,b,response)->{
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
                changed(mc);
                event(mc,user,type,combo,start,serverNow,yaw,aim,ready,ids,at,gids,gat);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonCombo::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->clear(mc)));
    }
    private static void clear(MinecraftClient mc){for(var u:USERS.values())for(var p:u.punches)p.sound.stop(mc);USERS.clear();world=null;}
    private static void changed(MinecraftClient mc){if(world!=mc.world){clear(mc);world=mc.world;}}
    private static void event(MinecraftClient mc,UUID id,int type,int combo,long start,long serverNow,float yaw,float aim,long ready,int[] ids,Vec3d[] at,int[] gids,Vec3d[] gat){
        var user=USERS.computeIfAbsent(id,k->new User());user.ready=ready;
        boolean own=own(mc,id);long now=mc.world.getTime();
        switch(type){
            case KingCrimsonAttack.PUNCH->{
                if(combo<1)return;
                // the local player's own, predicted here: bound to the blow drawn here that it is (or as it begins here); one
                // this client never drew is drawn from the server's word, and the prediction takes it up
                if(own){
                    long here=PREDICTED.began(combo,start,ready,now);
                    if(here==SwingPrediction.UPCOMING)return;
                    if(here!=SwingPrediction.NONE){var drawn=findHere(user,here,combo);if(drawn!=null)drawn.start=start;return;}
                    // (away in the time they erased, what they do there is not the server's word's: it was thrown before that)
                    if(PREDICTED.prediction.apart())return;
                }
                add(mc,id,user,new Punch(start,serverNow-start,StandRush.ticks,combo,yaw,Float.isFinite(aim)?aim:Float.NaN));
                if(own)PREDICTED.prediction.adopted(combo,PREDICTED.prediction.here(start),false,now);
            }
            case KingCrimsonAttack.LANDED->{
                var p=find(user,start);if(p==null)return;
                p.landedAt=(serverNow-start)/20f;p.struck=ids;p.struckAt=at;p.guarded=gids;p.guardedAt=gat;
                // the blow on whom it struck: now, as the hand lands on its clock; but if the word came before this client's
                // clock of it is there, when it is (tick)
                if(ids.length>0&&!p.sound.wasCut()){if(p.age(0)+1e-4f>=HIT[p.combo])blow(mc,id,p);else p.blowDue=true;}
            }
            case KingCrimsonAttack.STOPPED->{
                // the local player's: the prediction rests from now as the server does, and every blow drawn here past the one
                // stopped stops too (not away in the time they erased, which stopped it there: it goes on on their own screen)
                if(own){
                    PREDICTED.prediction.stopped(ready,now);
                    if(PREDICTED.prediction.apart())return;
                    for(var q:user.punches)if(q.predicted()&&(q.start==UNKNOWN||q.start>start))stop(q);
                }
                var p=find(user,start);if(p!=null)stop(p);
            }
            case KingCrimsonAttack.RESTS->{if(own)PREDICTED.prediction.rests(ready,now);}
            default->{}
        }
    }
    /** A blow begins to be drawn, its stand turning to whoever is first in its way; time can be erased out of it (another King Crimson's clone struck: TimeSkips), once the server tells of it and until it is stopped short. */
    private static void add(MinecraftClient mc,UUID id,User user,Punch p){
        boolean fresh=pair(user,0)==null;
        user.punches.addLast(p);while(user.punches.size()>3)user.punches.removeFirst();
        if(fresh)user.aim=null;
        user.held=false;user.target=-1;user.from=user.aim;user.aimedAt=Double.NaN;aims(mc,user,mc.world.getPlayerByUuid(id));
        TimeSkips.motion(id,KingCrimsonRules.M1_LENGTH[p.combo],()->p.start==UNKNOWN||!Float.isNaN(p.stopped)||USERS.get(id)!=user||!user.punches.contains(p)?-1:Math.round(p.age(0)*20),n->p.received-=n);
    }
    /** Whether {@code id} is the local player's, its blows predicted here (the server takes the engine's input). */
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&EngineClient.swinging()==PREDICTED;}
    /** A blow stops short now: its swing fades out with it if it had not landed. */
    private static void stop(Punch p){
        if(!Float.isNaN(p.stopped))return;
        p.stopped=Math.max(0,p.age(0));
        if(!p.landed())p.sound.cut();
    }
    private static Punch find(User u,long start){if(start==UNKNOWN)return null;for(var p:u.punches)if(p.start==start)return p;return null;}
    /** The local player's predicted blow {@code combo} begun at {@code here} on this client's clock (null if it no longer shows). */
    private static Punch findHere(User u,long here,int combo){for(var p:u.punches)if(p.here==here&&p.combo==combo)return p;return null;}
    /** A blow the prediction began here now at {@code start} on this client's world clock: drawn at once, the way its user faces. Its server start is the prediction's if the server began it already. */
    static void predicted(int combo,long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null||combo<1||combo>4)return;
        changed(mc);
        UUID id=mc.player.getUuid();var user=USERS.computeIfAbsent(id,k->new User());
        float yaw=MathHelper.wrapDegrees(mc.player.getYaw());long now=mc.world.getTime();
        var punch=new Punch(UNKNOWN,start,Math.max(0,now-start),StandRush.ticks,combo,yaw,Float.NaN);punch.here=start;punch.apart=PREDICTED.prediction.apart();
        long bound=PREDICTED.prediction.boundFor(combo);
        if(bound!=SwingPrediction.NONE)punch.start=bound;
        add(mc,id,user,punch);
    }
    /**
     * One of the stand's skills begins here now (its prediction), or the blow into a branded back: the blow in flight stops
     * short (or the combo is cut off, a press kept let go), as the server's CombatManager.stopPunch has it, the attack
     * resting from now; and a punch of their bare hands, thrown before the stand came out, with it.
     */
    static void yields(){var mc=MinecraftClient.getInstance();EngineClient.breakOff();if(mc.world!=null)yieldTo(mc.world.getTime());}
    static void yieldTo(long now){
        var m=(StandSwings)PREDICTED.prediction.shadow;
        // a blow the machine began by itself this very tick (a press kept: its turn here comes before this tick's keys,
        // SwingClient.Kind) was never begun there: the server takes the skill's press before its turn, cutting the combo off,
        // the blow's press let go. Not here either: it never shows
        boolean fresh=m.flying(now)&&m.start==now&&askedAt!=now;long was=m.stoppedAt;
        m.stop(now,false);
        // (the combo cut off there between blows: resting from now, whatever the fourth begun here would have rested for)
        if(fresh){m.stoppedAt=was;m.ready=m.noCooldown?now:now+m.rules.rest();}
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var user=USERS.get(mc.player.getUuid());if(user==null)return;
        for(var p:user.punches)if(Float.isNaN(p.stopped)&&p.age(0)<end(p)){
            if(fresh&&p.predicted()&&p.here==now){p.stopped=0;p.sound.cut();}
            else stop(p);
        }
    }
    /** They are out of the time they erased: a blow thrown in it, on their own screen alone, stops where it is. */
    static void apartOver(){
        var mc=MinecraftClient.getInstance();var user=mc.player==null?null:USERS.get(mc.player.getUuid());if(user==null)return;
        for(var p:user.punches)if(p.age(0)<end(p))stop(p);
    }
    /** A blow of the local player's the prediction did not draw that the server kept to after all (one left, SwingPrediction.LEFT, the server taking no skill from it): drawn from its word now, begun at {@code here} on this client's clock, the way its user faces. */
    static void fromWord(int combo,long start,long here){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null||combo<1||combo>4)return;
        changed(mc);
        UUID id=mc.player.getUuid();var user=USERS.computeIfAbsent(id,k->new User());
        add(mc,id,user,new Punch(start,Math.max(0,mc.world.getTime()-here),StandRush.ticks,combo,MathHelper.wrapDegrees(mc.player.getYaw()),Float.NaN));
    }
    /** A blow drawn here the server never came to: it stops short. */
    static void undo(int combo,long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var user=USERS.get(mc.player.getUuid());if(user==null)return;
        var p=findHere(user,start,combo);if(p!=null)stop(p);
    }
    /** The blow {@code p} of user {@code id} on whom it struck: loud for its user and them, from where they were. */
    private static void blow(MinecraftClient mc,UUID id,Punch p){
        p.blowDue=false;
        var u=mc.world.getPlayerByUuid(id);boolean ours=mc.player!=null&&mc.player.getUuid().equals(id);
        for(int e:p.struck)if(mc.player!=null&&mc.player.getId()==e)ours=true;
        Vec3d[] from=Arrays.copyOf(p.struckAt,p.struckAt.length+1);from[p.struckAt.length]=u==null?null:u.getPos();
        if(GoldSounds.play(mc,blow(p.combo),GoldSounds.volume(mc,ours,from),1)!=null)p.blows++;
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null||!MapClient.enabled()){if(!USERS.isEmpty()||world!=null)clear(mc);return;}
        changed(mc);
        if(mc.isPaused())return;
        for(var e:USERS.entrySet()){
            var u=e.getValue();var user=mc.world.getPlayerByUuid(e.getKey());
            boolean mine=mc.player!=null&&mc.player.getUuid().equals(e.getKey());
            for(var p:u.punches){
                float t=p.age(0);if(t>length(p)+1)continue;
                if(p.blowDue&&t+1e-4f>=HIT[p.combo]){if(p.sound.wasCut())p.blowDue=false;else blow(mc,e.getKey(),p);}
                boolean ours=mine;for(int id:p.struck)if(mc.player!=null&&mc.player.getId()==id)ours=true;
                p.sound.tick(mc,t,GoldSounds.volume(mc,ours,user==null?null:user.getPos()));
            }
            aims(mc,u,user);
        }
        // a blow long over is let go (its user gone from sight, or simply done)
        USERS.entrySet().removeIf(e->{
            e.getValue().punches.removeIf(p->p.age(0)>length(p)+1.5f);
            return e.getValue().punches.isEmpty()&&e.getValue().ready<=mc.world.getTime()&&mc.world.getPlayerByUuid(e.getKey())==null;
        });
        // held, the attack keeps asking: the server keeps a press made a little before the next blow may start
        if(mc.player!=null&&mc.options.attackKey.isPressed()&&StandRush.ticks-lastAsk>=2&&mine(mc)&&!dev.sangwoo.celestialfall.client.meteor.MeteorClient.pickaxeInHand()&&!dev.sangwoo.celestialfall.client.commerce.CommerceClient.fruitInHand())ask(mc);
    }

    // ───────────────────────────── the key ─────────────────────────────

    /** Whether the local player's attack is their King Crimson's now. */
    static boolean mine(MinecraftClient mc){return mc.player!=null&&CrimsonPresence.out(mc.player);}
    /** The local player's attack is their stand's: the attack key breaks no blocks. */
    public static boolean punching(){return mine(MinecraftClient.getInstance());}
    /** The attack key, pressed: King Crimson strikes if it is out (whatever the hand holds). Returns whether it took the press. */
    public static boolean punch(){
        var mc=MinecraftClient.getInstance();
        if(!mine(mc))return false;
        ask(mc);
        return true;
    }
    private static void ask(MinecraftClient mc){
        if(!CombatClient.combatInput()||!ClientPlayNetworking.canSend(KingCrimsonAttack.INPUT))return;
        if(lastAsk==StandRush.ticks)return;
        BotandCamera.prepareInteraction();
        // the way it goes is the way the player faces now: the turn goes to the server before the press
        mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
        lastAsk=StandRush.ticks;askedAt=mc.world==null?Long.MIN_VALUE:mc.world.getTime();
        // (2.240.0) into the back of one their Epitaph has caught, it is the great blow
        if(CrimsonErase.strike())return;
        // on the combat engine: the blow begun here at once, the press sent with its number and this client's time (away in
        // the time they erased: begun here alone, nothing sent)
        if(!EngineClient.swing(PREDICTED))ClientPlayNetworking.send(KingCrimsonAttack.INPUT,PacketByteBufs.empty());
    }

    // ───────────────────────────── the pose ─────────────────────────────

    /** The blow's own clock as its body moves on it: time stands still for the hit-stop. */
    static float warp(int combo,float t){float hit=HIT[combo];return t<hit?t:t<hit+FREEZE[combo]?hit:t-FREEZE[combo];}
    /** When a blow is over (seconds on its clock): the server's end of it, or stopped short. */
    static float end(Punch p){return Float.isNaN(p.stopped)?KingCrimsonRules.M1_LENGTH[p.combo]/20f:p.stopped;}
    static float linger(Punch p){return Float.isNaN(p.stopped)?LINGER:LINGER_STOPPED;}
    /** How long a blow shows (seconds): the stand in front, then its way back. */
    static float length(Punch p){return end(p)+linger(p)+RETURN+.2f;}
    /** How far into its track ({@link CrimsonMoves}) blow {@code p} is {@code t} seconds in: where it was as it was stopped short, from then on. */
    static float into(Punch p,float t){return warp(p.combo,Math.max(0,Float.isNaN(p.stopped)?t:Math.min(t,p.stopped)));}
    /**
     * How far (0 to 1) something that is to be done {@code by} seconds into blow {@code p} is {@code t} seconds in: from the
     * first frame it was drawn in on, and never in less than SOONEST. A blow of the local player's begins in a client tick
     * and is first drawn a twentieth of a second old already, or two (so that it lands as the server's does): gone by its age
     * alone, half of the way to it went in that one frame.
     */
    static float done(Punch p,float t,float by){
        float from=Float.isNaN(p.shown)?0:Math.min(p.shown,.1f);return Math.max(0,Math.min(1,(t-from)/(Math.max(by,from+SOONEST)-from)));
    }
    static final float SOONEST=.085f;
    /** How much of it the stand has (0 to 1): over what it was at as it begins, let go of as its track is home, or it is stopped short. */
    static float has(Punch p,float t){
        float in=smooth(done(p,Float.isNaN(p.stopped)?t:Math.min(t,p.stopped),BLEND[p.combo]))*(1-smooth((warp(p.combo,t)-CrimsonMoves.M1_HOME[p.combo-1]+.1f)/.25f));
        return Float.isNaN(p.stopped)?in:in*(1-smooth((t-p.stopped)/BACK));
    }
    /** How far the stand is out in front for this blow: brought round as it starts from as far as it was out then ({@code was}: for the one before it), sent back once it is over. */
    static float envelope(Punch p,float t,float was){return (was+(1-was)*StandPunch.burst(done(p,Float.isNaN(p.stopped)?t:Math.min(t,p.stopped),RISE)))*(1-smooth((t-end(p)-linger(p))/RETURN));}

    /** The newest blow of theirs that has begun, and the one before it if that still showed as it began: {now, before} (before may be null), or null if the newest no longer shows. */
    private static Punch[] pair(User u,float delta){
        Punch now=null,before=null;
        for(var p:u.punches){if(p.age(delta)<0)continue;before=now;now=p;}
        if(now==null||now.age(delta)>length(now))return null;
        if(before!=null&&before.age(delta)-now.age(delta)>length(before))before=null;
        return new Punch[]{now,before};
    }
    /** What their blows have the stand do this frame: each one's stances (its track) over the pose it had, the newest last, and its place. Returns whether they show. */
    static boolean pose(User u,PlayerEntity user,float delta,KingCrimsonLook look,GoldRush.Shape shape){
        var pair=pair(u,delta);if(pair==null)return false;
        Punch now=pair[0],before=pair[1];float t=now.age(delta),tb=before==null?0:before.age(delta);
        if(Float.isNaN(now.shown))now.shown=t;
        if(before!=null){
            // (as it was as this one came: KingCrimsonLook.came)
            float has=has(before,tb),then=tb-t;
            if(has>1e-4f){CrimsonPunch.take(look,CrimsonMoves.COMBO+before.combo-1,into(before,tb),has);look.came(into(before,then),has(before,then));}
        }
        CrimsonPunch.take(look,CrimsonMoves.COMBO+now.combo-1,into(now,t),has(now,t));
        aim(u,now,t,user,delta);
        float[] a=u.aim,at=stands(now,t,before,tb,a[0],a[2],a[3]);
        shape.engage=envelope(now,t,before==null?0:envelope(before,tb-t,0));shape.inward=0;shape.lean=0;shape.pin=0;
        shape.yaw=MathHelper.wrapDegrees(a[1]);shape.ahead=(float)Math.hypot(at[0],at[1]);shape.side=(float)Math.toDegrees(Math.atan2(at[1],at[0]));shape.raise=at[2];
        return true;
    }

    // ───────────────────────────── where it stands ─────────────────────────────

    /**
     * Where it stands for blow {@code c}, {@code t} seconds in, on one whose middle is {@code far} blocks from its user and
     * whose feet are {@code up} blocks above theirs, {@code tall} tall: {blocks ahead of its user towards them, blocks to its
     * user's right, blocks above where it floats beside them}. It is right before its user and faces straight down that line
     * (CrimsonPunch.NEAR). As the blow lands its hand is on them (HIGH, BEYOND, BESIDE); wound up it is a step back from
     * there ({@code first}: it comes round from its user's shoulder to there), and lunges in. {@code stopped}: where it was
     * as it was stopped short (seconds; NaN: it was not).
     */
    static float[] spot(int c,float t,boolean first,float stopped,float far,double up,double tall){
        boolean cut=stopped<HIT[c];float u=cut?Math.min(t,stopped):t;
        float out=first?1:smooth(u/((HIT[c]-LUNGE)*.8f)),back=out*(1-StandPunch.burst((u-HIT[c]+LUNGE)/LUNGE));
        float[] k=LEFT[c]?CrimsonMoves.left(HITS[c]):CrimsonMoves.knuckles(HITS[c]);
        float in=CrimsonPunch.before(far-k[0]-BEYOND[c],LEAST[c],FAR),wound=Math.max(CrimsonPunch.NEAR,in-STEPS[c]);
        return new float[]{in+(wound-in)*back+(cut?0:DRIVE[c]*StandPunch.kick(t,HIT[c],.07f)),-(k[1]+BESIDE[c])*SWAYS,
            (float)MathHelper.clamp(up+tall*HIGH[c]-k[2]-StandPresence.UP,CrimsonPunch.DOWN,CrimsonPunch.HIGH)};
    }
    /** The same for blow {@code now} after {@code before} (null: none still showed): from that one's place to its own as it is wound up. */
    static float[] stands(Punch now,float t,Punch before,float tb,float far,double up,double tall){
        float[] to=spot(now.combo,t,before==null,now.stopped,far,up,tall);
        float w=before==null?1:smooth(done(now,t,OVER[now.combo]));if(w>=1)return to;
        float[] was=spot(before.combo,tb,false,before.stopped,far,up,tall);
        for(int i=0;i<to.length;i++)to[i]=was[i]+(to[i]-was[i])*w;
        return to;
    }
    private static double clock(float delta){return (StandRush.ticks+delta)/20d;}
    /**
     * How far off, which way, how much higher and how tall whom it is turned on is this frame ({@link User#aim}): from whom
     * it was turned on before to them over TURNS; no one: the way of the blow, NO_ONE off. Once the fourth has landed it is
     * left as it is: whom that struck fly, and the stand does not go after them.
     */
    private static void aim(User u,Punch now,float t,PlayerEntity user,float delta){
        if(u.held&&u.aim!=null)return;
        // (no one here in its way: as far off as whom the server found there, or no one)
        var mc=MinecraftClient.getInstance();float[] to={Float.isNaN(now.aim)?CrimsonPunch.NO_ONE:(float)Math.min(now.aim+.3,StarPlatinumRules.REACH_BIG+1),now.yaw,0,1.8f};
        if(u.target>=0){
            if(mc.world!=null&&mc.world.getEntityById(u.target) instanceof LivingEntity l&&l.isAlive()){
                Vec3d d=l.getLerpedPos(delta).subtract(user.getLerpedPos(delta));double far=Math.hypot(d.x,d.z);
                float way=far<.3?now.yaw:now.yaw+MathHelper.clamp(MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-d.x,d.z))-now.yaw),-75,75);
                to=new float[]{(float)Math.min(far,StarPlatinumRules.REACH_BIG+1),way,(float)d.y,l.getHeight()};
            }else if(u.aim!=null)return;    // (gone: it stays turned to where they were)
        }
        if(Double.isNaN(u.aimedAt))u.aimedAt=clock(delta);
        float k=u.from==null?1:smooth((float)(clock(delta)-u.aimedAt)/TURNS);
        if(k<1)for(int i=0;i<4;i++)to[i]=i==1?MathHelper.lerpAngleDegrees(k,u.from[1],to[1]):u.from[i]+(to[i]-u.from[i])*k;
        u.aim=to;
        if(now.combo==4&&t>=HIT[4]&&!now.cut())u.held=true;
    }
    /** Every tick, and as a blow begins: whom it is turned on, the first in the blow's way as this client sees them now; not once it is about to land. */
    private static void aims(MinecraftClient mc,User u,PlayerEntity user){
        if(user==null||u.held||u.punches.isEmpty())return;
        var p=u.punches.peekLast();if(!Float.isNaN(p.stopped)||p.age(0)>HIT[p.combo]-.06f)return;
        var first=p.apart?null:first(mc,user,p.combo,p.yaw);int now=first==null?-1:first.getId();
        if(now==u.target)return;
        if(u.aim!=null){u.from=u.aim;u.aimedAt=Double.NaN;}
        u.target=now;
    }
    /** The first one in the way of blow {@code combo} going {@code yaw} as this client sees them (the server's KingCrimsonAttack.way, as they stand here now), or null. */
    static LivingEntity first(MinecraftClient mc,PlayerEntity user,int combo,float yaw){
        if(mc.world==null)return null;
        var at=user.getPos();var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StarPlatinumRules.REACH_BIG+2),e->
            e!=user&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            var d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!KingCrimsonRules.m1Lane(combo,ahead,d.dotProduct(right),d.y,half)||!user.canSee(e))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }

    // ───────────────────────────── what its light goes by ─────────────────────────────

    /** Where its striking hand is as each blow lands, once its body is put where it stands (CrimsonPresence). */
    static void drawn(User u,float delta,Vec3d at,float yaw,float scale){
        u.frame=CrimsonPunch.frames();u.at=at;u.facing=yaw;u.scale=scale;
        for(var p:u.punches){
            float t=p.age(delta);if(p.hitAt!=null||t<HIT[p.combo]||p.cut())continue;
            p.hitAt=hand(u,p,HIT[p.combo]);p.go=goes(p.combo,yaw);p.faced=yaw;p.someone=u.target>=0;
        }
    }
    /** Whether its stand was drawn this frame (what {@link #drawn} sets is this frame's). */
    static boolean drawn(User u){return u.frame==CrimsonPunch.frames()&&u.at!=null;}
    /** Blow {@code p}'s striking hand with the body where it is now, {@code into} seconds into its track (the world's). */
    static Vec3d hand(User u,Punch p,float into){return CrimsonPunch.world(u.at,u.facing,u.scale,CrimsonMoves.swung(CrimsonMoves.COMBO+p.combo-1,into,false,LEFT[p.combo]));}
    /** The way blow {@code c} goes, the stand facing {@code yaw}: across them to its left; straight on; across to its right; down across them, on and to its left. */
    static Vec3d goes(int c,float yaw){
        Vec3d f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);
        return (switch(c){case 1->r.multiply(-.86).add(f.multiply(.5));case 3->r.multiply(.86).add(f.multiply(.5));case 4->r.multiply(-.36).add(f.multiply(.55)).add(0,-.75,0);default->f;}).normalize();
    }
    /** How many places along its way are looked up, and how far on past where it lands it is followed (seconds on the track). */
    static final int PLACES=CrimsonHeavyFx.PLACES;
    /** From when on the way of blow {@code c}'s hand is followed: as it sets off; the fist's (2) from where it comes up straight, not as it swings up past its hip (a ring there). */
    static float begins(int c){return HIT[c]-(c==2?.066f:CrimsonMoves.M1_GOES[c-1]+.012f);}
    static float through(int c){return HIT[c]+CrimsonMoves.M1_THRU[c-1]+(c==2?.004f:.012f);}
    /**
     * The way blow {@code p}'s hand goes as far as it has come {@code t} seconds in: places along it, its tail first (the
     * world's), kept once it is through them (null: it has not begun, or its stand has not been drawn).
     */
    static Vec3d[] swing(User u,Punch p,float t){
        if(p.swung!=null)return p.swung;
        int c=p.combo;float from=begins(c),to=Math.min(into(p,t),through(c));
        if(u.at==null||u.aim==null||to<=from)return null;
        var before=pair(u,0);Punch was=before==null||before[0]!=p?null:before[1];float gap=was==null?0:was.age(0)-p.age(0);
        // (from where its body is now to where it was then, as it lunged)
        float[] a=u.aim,now=stands(p,t,was,t+gap,a[0],a[2],a[3]);
        Vec3d f=Vec3d.fromPolar(0,a[1]),r=new Vec3d(-f.z,0,f.x);var way=new Vec3d[PLACES];
        for(int i=0;i<way.length;i++){
            float v=from+(to-from)*i/(way.length-1),real=v<=HIT[c]?v:v+FREEZE[c];float[] then=stands(p,real,was,real+gap,a[0],a[2],a[3]);
            var feet=u.at.add(f.multiply(then[0]-now[0])).add(r.multiply(then[1]-now[1])).add(0,then[2]-now[2],0);
            way[i]=CrimsonPunch.world(feet,u.facing,u.scale,CrimsonMoves.swung(CrimsonMoves.COMBO+c-1,v,false,LEFT[c]));
        }
        if(to>=through(c)-1e-4f)p.swung=way;
        return way;
    }
    /** How strongly its light gathers and flares {@code t} seconds into blow {@code p} (0 to 1): a flash as it lands; in the fourth's raised hand as it is wound up. */
    static float gathers(Punch p,float t){
        float k=p.cut()?0:(p.combo==4?1:.55f)*StandPunch.kick(t,HIT[p.combo],.12f);
        if(p.combo==4)k=Math.max(k,.8f*smooth((t-.06f)/.3f)*(1-smooth((t-HIT[4])/.2f)));
        return Float.isNaN(p.stopped)?k:k*(1-smooth((t-p.stopped)/BACK));
    }
    /** How much brighter its aura burns for them than at rest. */
    static float glow(User u,float delta){float most=0;for(var p:u.punches){float t=p.age(delta);if(t>=0)most=Math.max(most,gathers(p,t));}return .6f*most;}

    // ───────────────────────────── what others ask ─────────────────────────────

    /** This player's blows (null: none). */
    static User of(UUID id){return USERS.get(id);}
    static Map<UUID,User> all(){return USERS;}
    /** The world tick this player's attack is ready again after its rest (0 if it has not rested; in the time the local player erased nothing of theirs rests that the server says). */
    public static long ready(UUID id){
        var u=USERS.get(id);if(u==null)return 0;
        var mc=MinecraftClient.getInstance();return PREDICTED.prediction.apart()&&mc.player!=null&&mc.player.getUuid().equals(id)?0:u.ready;
    }
    /** This player's stand is not King Crimson: its rest is gone, as the server forgets it. */
    public static void forget(UUID id){var u=USERS.get(id);if(u!=null)u.ready=0;}
    /** For the checks: this player's newest blow as "combo,age,landed,struck,guarded,stopped,sounds,blows", or null. */
    public static String describe(UUID id,float delta){
        var u=USERS.get(id);if(u==null||u.punches.isEmpty())return null;var p=u.punches.peekLast();
        return String.format(java.util.Locale.ROOT,"%d,%.2f,%d,%d,%d,%d,%d,%d",p.combo,p.age(delta),p.landed()?1:0,p.struck.length,p.guarded.length,Float.isNaN(p.stopped)?0:1,p.sound.heard(),p.blows);
    }
    /** For the tests: a blow heard at this client's tick {@code received}, as it began. */
    static Punch heard(int combo,long received,float yaw){return new Punch(0,0,received,combo,yaw,Float.NaN);}
    /** For the tests: one with these blows, turned on someone {@code far} off ({@code yaw}: which way). */
    static User with(float far,float yaw,Punch... punches){var u=new User();u.punches.addAll(Arrays.asList(punches));u.aim=new float[]{far,yaw,0,1.8f};u.held=true;return u;}
}
