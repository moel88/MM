package dev.sangwoo.celestialfall.xchara;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.combat.Stagger;
import dev.sangwoo.celestialfall.stand.KagenoManager;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.xchara.XCharaCombo.*;

/**
 * X Chara's basic attack, their knife's four swings (2.114.0; XCharaCombo for the timing and the reach). The attack key
 * on their client asks for a hit (xchara_attack_v1, no payload; a vanilla attack is taken the same way) and the server
 * decides, as for Lee So-sang's sword (IsosangAttack): the next hit of the combo starts now, or when it may if that is
 * near (a press made a little early is kept), or not at all while the attack rests. The swings and their rules are the
 * same with their hack on or off (2.118.0); a hit is told as one begun with the hack on (Q, XCharaHack: XCharaCombo's
 * hits 1 to 4, which the clients draw with a purple cut and what it leaves on whom it strikes) or with it off (hits 5
 * to 8, 2.117.0: the body and the knife only), and the combo goes on through either. Each hit goes the way its user
 * faces as it starts and holds them where they stand a moment (XCharaCombo.HOLD: no walking, guard, dash or other
 * move, CombatManager.busy); at its blow it strikes everyone in its way (XCharaCombo.lane, in sight) without knockback
 * and staggers them until the next blow could land (Stagger.xchara). The fourth, the lunge, takes no guard and sends
 * whom it strikes flying the way the hit went. Every viewer is told when a hit starts, whom its blow struck, and when
 * the attack rests or the hit stops short (xchara_attack_event_v1); the clients draw the body's motion and the cuts
 * (client/xchara/KnifeClient, KnifeCombo). A hit stops short when its user is struck, staggered, incapacitated, held in a
 * cutscene (their own G too), or is X Chara's no more; the attack then rests as after a broken combo.
 * <p>
 * Its sound is the clients' (KnifeClient: the one sound of every swing, the user's own, 2.118.0); the server plays none.
 */
public final class XCharaAttack {
    /** The attack key (no payload); and every viewer's news. */
    public static final Identifier INPUT=CelestialFall.id("xchara_attack_v1"),EVENT=CelestialFall.id("xchara_attack_event_v1");
    /** A hit starts; one of its blows lands (whom it struck); the attack rests until it is ready again; the hit in flight stops short. */
    public static final int HIT=0,LANDED=1,RESTS=2,STOPPED=3;
    /** (2.128.0) The slam's dive begins: where it comes down is settled (told with every event from then). */
    public static final int AIMED=4;
    /** At most this many presses a second are heard. */
    static final int RATE=40;
    /**
     * A player's knife: its combo machine (KnifeSwings, 2.158.0: the hit in flight or the last one, 1 to 8: the four
     * begun with the hack on, the plain four, or one of the knife's skills; when it began; a press kept; the attack's
     * rest), and what the server keeps of it besides.
     */
    private static final class State extends KnifeSwings {
        final ServerWorld world;State(ServerPlayerEntity p){world=p.getServerWorld();}
        /** The hit's id, the way it goes (degrees), and how many of its blows have landed. */
        UUID id=new UUID(0,0);float yaw;int blows;
        /*
         * The knife's skills' cooldowns (the jab's 2.124.0, the slam's, the three cuts', the knives shot's, the small
         * knives', the terrain delete's and the great X slash's) are the machine's since 2.160.0 (KnifeSwings: its user's
         * client predicts them on it): s.jabReady and the rest, as before.
         */
        /**
         * (2.128.0) The slam (G with the hack off): of the one in flight,
         * where its user stood as it began, how high they rise over it (blocks), where it comes down (null until its dive
         * begins), and the last their client told of where the middle of its screen points (and the tick it did).
         */
        Vec3d from;double rise;Vec3d land,aim;long aimAt;
        /** (2.128.4) How far forward of where they stood the top of its rise is ({x,z}: the way they faced, as far as they go). */
        double aheadX,aheadZ;
        /**
         * (2.129.0) The three cuts (E with the hack off): of one going forward first, where it ends (null: it cuts where
         * they stand) and whether they have been taken there. (2.130.0: the knives shot, 2.131.0: the small knives,
         * 2.133.0: the terrain delete, 2.134.0: the great X slash keep where their user stood as each began in
         * {@code from}, and the knives and the delete the last told aim in {@code aim}: a hit is one or the other.)
         */
        Vec3d to;boolean arrived;
        int window,presses;
    }
    private static final Map<UUID,State> STATES=new HashMap<>();
    private XCharaAttack(){}

    public static void initialize(){
        ServerPlayNetworking.registerGlobalReceiver(INPUT,(server,player,handler,buf,response)->{
            if(buf.readableBytes()!=0)return;
            server.execute(()->{
                var s=state(player);int second=server.getTicks()/20;
                if(s.window!=second){s.window=second;s.presses=0;}
                if(++s.presses>RATE)return;
                request(player);
            });
        });
        // (2.158.0) its hits on the combat engine: presses come in the engine's input, counted as their presser made them
        dev.sangwoo.celestialfall.engine.Attacks.register(ENGINE);
        // (2.160.0) and its skills with the hack off
        dev.sangwoo.celestialfall.engine.Attacks.register(KNIFE);
        dev.sangwoo.celestialfall.engine.TimeSkip.register(XCharaAttack::skip);
        ServerTickEvents.END_SERVER_TICK.register(XCharaAttack::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->STATES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->STATES.clear());
    }
    /** Whether this player's attack is X Chara's knife: theirs, alive, on the map. */
    public static boolean attacks(PlayerEntity p){return p!=null&&StandManager.xChara(p);}
    /** Free to start a hit: nothing else holds them (a blow, a guard, a dash, a skill, a cutscene); a hit's own hold aside. */
    public static boolean able(ServerPlayerEntity p){return attacks(p)&&!p.isSleeping()&&!p.hasVehicle()&&!CombatManager.busyOtherwise(p)&&!CombatManager.cinematic(p)&&!XCharaHeal.busy(p);}
    /** Whether one of this player's hits holds them now (XCharaCombo.HOLD): CombatManager.busy and actionLocked count it. */
    public static boolean busy(PlayerEntity p){
        var s=p==null?null:STATES.get(p.getUuid());
        return s!=null&&s.world==p.getWorld()&&holding(s.combo,s.start,p.getWorld().getTime());
    }
    /** This player's hit as a boss reads it: which, begun at {@code start}, the way {@code yaw}, {@code blows} of its blows landed. */
    public record Hit(int combo,long start,float yaw,int blows){}
    /** This player's hit now (null if they have swung none). */
    public static Hit hit(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?null:new Hit(s.combo,s.start,s.yaw,s.blows);}
    /** The tick this player's attack is ready again after its rest (0 if it is not resting). */
    public static long ready(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?0:s.ready;}
    /** Whether one of this player's knife's skills is in flight now (its motion not over): their hack's key is not heard through it (2.121.0: the cleave's, gone in 2.133.0; the jab's and the others' since). */
    public static boolean cleaving(PlayerEntity p){
        var s=p==null?null:STATES.get(p.getUuid());
        return s!=null&&s.world==p.getWorld()&&skill(s.combo)&&p.getWorld().getTime()<s.start+LENGTH[s.combo];
    }
    /** This player is X Chara's no more: the attack's rest is gone, so it is ready if they are again (StandManager.forgetOthers). */
    public static void forget(PlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null){s.ready=0;s.jabReady=0;s.slamReady=0;s.cutterReady=0;s.shotReady=0;s.knivesReady=0;s.eraseReady=0;s.xslashReady=0;}}
    /** The attack's rest is gone (a player the cooldowns are off for, /botand nocooldown). */
    public static void cool(PlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null){s.ready=0;s.jabReady=0;s.slamReady=0;s.cutterReady=0;s.shotReady=0;s.knivesReady=0;s.eraseReady=0;s.xslashReady=0;}}
    /** (2.124.0) The tick this player's jab is ready again (0 if it is). */
    public static long jabReady(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?0:s.jabReady;}
    /** (2.129.0) The tick this player's three cuts are ready again (0 if they are). */
    public static long cutterReady(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?0:s.cutterReady;}
    /** (2.130.0) The tick this player's knives shot are ready again (0 if they are). */
    public static long shotReady(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?0:s.shotReady;}
    /** (2.130.0) For the multiplayer check: this player's knives shot in flight as {start, knives let go, where the last told aim is or null}, or null. */
    public static Object[] describeShot(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null||s.combo!=SHOT&&s.combo!=KNIVES?null:new Object[]{s.start,s.blows,s.aim};}
    /** (2.131.0) The tick this player's small knives are ready again (0 if they are). */
    public static long knivesReady(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?0:s.knivesReady;}
    /** (2.133.0) The tick this player's terrain delete is ready again (0 if it is). */
    public static long eraseReady(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?0:s.eraseReady;}
    /** (2.134.0) The tick this player's great X slash is ready again (0 if it is). */
    public static long xslashReady(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?0:s.xslashReady;}
    /** (2.134.0) For the checks: this player's great X slash in flight as {start, whether its X has gone}, or null. */
    public static Object[] describeXSlash(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null||s.combo!=XSLASH?null:new Object[]{s.start,s.blows>0};}
    /** (2.133.0) For the checks: this player's terrain delete in flight as {start, where they stood, where they aimed (null: none told), whether its grounds are marked}, or null. */
    public static Object[] describeErase(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null||!XCharaCombo.erase(s.combo)?null:new Object[]{s.start,s.from,s.aim,s.blows>0};}
    /** (2.129.0) Where this player's three cuts in flight are struck from: where their going forward ends until they are there, then where they stand. */
    public static Vec3d cutsFrom(PlayerEntity p){
        var s=p==null?null:STATES.get(p.getUuid());
        return s!=null&&s.combo==CUTTER_DASH&&s.to!=null&&!s.arrived?s.to:p==null?null:p.getPos();
    }
    /** (2.129.0) For the multiplayer check: this player's three cuts in flight as {start, kind, where the going ends or null, blows landed}, or null. */
    public static Object[] describeCutter(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null||!XCharaCombo.cutter(s.combo)?null:new Object[]{s.start,s.combo,s.to,s.blows};}
    /** (2.128.0) The tick this player's slam is ready again (0 if it is). */
    public static long slamReady(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null?0:s.slamReady;}
    /** (2.128.0) Whether this one is in the air of their slam now (drawn up there, standing where they began): nothing harms them, and no one's skill takes them. */
    public static boolean airborne(LivingEntity e){
        var s=e==null||e.getWorld().isClient?null:STATES.get(e.getUuid());
        if(s==null||s.world!=e.getWorld())return false;
        long age=e.getWorld().getTime()-s.start;
        return s.combo==SLAM&&SlamRules.airborne(age);
    }
    /** (2.128.0) Where this player's slam in flight comes down, once its dive has begun (null before, or with none). */
    public static Vec3d landing(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null||s.combo!=SLAM?null:s.land;}
    /** (2.128.0) For the multiplayer check: this player's slam in flight as {start, rise, where it comes down or null, blows landed}, or null. */
    public static Object[] describeSlam(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s==null||s.combo!=SLAM?null:new Object[]{s.start,s.rise,s.land,s.blows};}
    private static State state(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new State(p);STATES.put(p.getUuid(),s);}
        return s;
    }

    /** The player asks for a hit (Minecraft's own attack, or a press with no time): counted as it comes. Returns whether one starts now or is kept for when it may. */
    public static boolean request(ServerPlayerEntity p){return press(p,p.getWorld().getTime(),-1);}
    /**
     * (2.158.0) A press of the attack key counted at {@code t} (engine.Swings.at: as its presser made it; {@code pressed}
     * the tick on their clock, negative for none): the next hit begins at {@code t}, or when it may if that is near (a
     * press a little early is kept), or not at all while the attack rests or a hit's own hold or a skill runs
     * (KnifeSwings). Returns whether one begins or is kept.
     */
    public static boolean press(ServerPlayerEntity p,long t,long pressed){
        if(!able(p))return false;
        var s=state(p);ready(p,s);
        return s.pressed(t,pressed,()->send(p,s,RESTS,-1,null),()->began(p,s))!=dev.sangwoo.celestialfall.engine.Swings.NOTHING;
    }
    /** (2.158.0) X Chara's hits on the combat engine (engine.Attacks): presses counted as their presser made them. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Attack ENGINE=new dev.sangwoo.celestialfall.engine.Attacks.Attack(){
        @Override public boolean attacks(ServerPlayerEntity p){return XCharaAttack.attacks(p)&&dev.sangwoo.celestialfall.map.MapGate.enabled(p.getWorld());}
        @Override public long[] anchor(ServerPlayerEntity p,long now){var s=STATES.get(p.getUuid());return s==null?null:s.anchor(now);}
        @Override public boolean press(ServerPlayerEntity p,long t,long pressed){return XCharaAttack.press(p,t,pressed);}
        @Override public dev.sangwoo.celestialfall.engine.Swings.Told told(ServerPlayerEntity p){var s=STATES.get(p.getUuid());return s==null?dev.sangwoo.celestialfall.engine.Swings.Told.NONE:s.told();}
    };
    /** What the machine needs from the player before a turn: whether the cooldowns are off for them, whether the hack is on as a hit begins. */
    private static void ready(ServerPlayerEntity p,State s){s.noCooldown=dev.sangwoo.celestialfall.NoCooldownState.enabled(p);s.plain=!XCharaHack.on(p);}
    /**
     * R with the hack off, the jab (2.124.0, XCharaCombo.JAB). Returns whether it began: with the hack off, nothing
     * holding them (a hit of the knife's own holds too), and its cooldown over. As every skill of the knife's, it ends
     * the combo and adds no rest of its own.
     */
    public static boolean jab(ServerPlayerEntity p){return skillAt(p,JAB,p.getWorld().getTime(),-1,null);}
    /**
     * G with the hack off, the slam (2.128.0, XCharaCombo.SLAM, SlamRules). Returns whether it began: with the hack off,
     * standing on the ground, nothing holding them (a hit of the knife's own holds too), and its cooldown over. As the
     * jab, it ends the combo and adds no rest of its own. How high they rise is settled now: SlamRules.RISE,
     * or as far as nothing is over their head.
     */
    public static boolean slam(ServerPlayerEntity p){return skillAt(p,SLAM,p.getWorld().getTime(),-1,null);}
    /**
     * E with the hack off, the three cuts (2.129.0, XCharaCombo.CUTTER, CutterRules). Returns whether they began: with the
     * hack off, nothing holding them (a hit of the knife's own holds too), and their cooldown over. Whether they go
     * forward first is settled now: not with someone right ahead (CutterRules.CLOSE); else as far as CutterRules.dash
     * lets them, to a floor they can stand on. As the other skills, it ends the combo and adds no rest of its own.
     */
    public static boolean cutter(ServerPlayerEntity p){return skillAt(p,CUTTER,p.getWorld().getTime(),-1,null);}
    /**
     * Y with the hack off, the four knives shot (2.130.0, XCharaCombo.SHOT, ShotRules). Returns whether it began: with the
     * hack off, nothing holding them (a hit of the knife's own holds too), and its cooldown over. As the other skills,
     * it ends the combo and adds no rest of its own. Its knives are let go at its "blows" ({@link #fire}).
     */
    public static boolean shot(ServerPlayerEntity p){return skillAt(p,SHOT,p.getWorld().getTime(),-1,null);}
    /**
     * T with the hack off, the three small knives thrown (2.131.0, XCharaCombo.KNIVES, KnivesRules). Returns whether it
     * began: with the hack off, nothing holding them (a hit of the knife's own holds too), and its cooldown over. As the
     * other skills, it ends the combo and adds no rest of its own. Its knives leave the hand at its "blows" ({@link #fire}).
     */
    public static boolean knives(ServerPlayerEntity p){return skillAt(p,KNIVES,p.getWorld().getTime(),-1,null);}
    /**
     * H with the hack on, the terrain delete (2.133.0, XCharaCombo.ERASE, EraseRules). Returns whether it began: with the
     * hack on, nothing holding them (a hit of the knife's own holds too), and its cooldown over. As the other skills, it
     * ends the combo and adds no rest of its own. {@code aim} is their client's word of where the middle of its screen
     * points as they pressed H (null: none); its one "blow", the press of the panel, marks the grounds from there
     * (XCharaErase); before it, struck or held (or the hack turned off), none is marked.
     */
    public static boolean erase(ServerPlayerEntity p,Vec3d aim){return skillAt(p,ERASE,p.getWorld().getTime(),-1,aim);}
    /**
     * H with the hack off, the great X slash (2.134.0, XCharaCombo.XSLASH, XSlashRules). Returns whether it began: with
     * the hack off, nothing holding them (a hit of the knife's own holds too), and its cooldown over. As the other
     * skills, it ends the combo and adds no rest of its own. Its one "blow" lets its X go the way they face now
     * (XCharaXSlash); before it, struck or held, there is no X and its cooldown runs from then.
     */
    public static boolean xslash(ServerPlayerEntity p){return skillAt(p,XSLASH,p.getWorld().getTime(),-1,null);}
    /**
     * (2.160.0) One of the knife's skills pressed at {@code pressed} on its presser's clock (negative: none, a boss's or
     * a press from a client before the engine's skills), counted at {@code t} (engine.Swings.at: against the hit under
     * way, as an attack's press is): as at its key before (KnifeSwings.may: its user free for it, no hit's hold on, its
     * cooldown over; the hack off, or on for the terrain delete; the slam on the ground), it begins at {@code t} or not
     * at all. The machine's own turn at {@code t} first (a late combo breaks, a press kept that comes due begins its hit:
     * its presser's client takes its own turn each tick before its keys). The three cuts go forward first or not by who
     * stood ahead where their presser saw them; the skill's blows are judged so too (its presser's clock kept with it).
     * {@code aim}: the terrain delete's (the middle of the screen as H was pressed). Returns whether it began.
     */
    static boolean skillAt(ServerPlayerEntity p,int skill,long t,long pressed,Vec3d aim){
        boolean hack=XCharaHack.on(p);
        if(!able(p)||(XCharaCombo.erase(skill)?!hack:hack)||XCharaHack.held(p)||CombatManager.actionLocked(p)||skill==SLAM&&!p.isOnGround())return false;
        var s=state(p);ready(p,s);long now=p.getWorld().getTime();
        // (not counted before the hit on began: as an attack's press)
        t=Math.max(t,Math.min(s.start,now));
        turn(p,s,t);
        s.skillAble=true;s.grounded=p.isOnGround();
        float yaw=MathHelper.wrapDegrees(p.getYaw());
        Vec3d to=null;
        if(XCharaCombo.cutter(skill)){
            if(!s.may(t,CUTTER))return false;
            // (whether they go forward first: who stood ahead as their presser saw it, Rewind)
            // (2.239.0: a mind that plays them, King Crimson's H, uses it where they stand: their body goes by its plan alone)
            to=dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph.drives(p)?null:goes(p,yaw,dev.sangwoo.celestialfall.engine.Rewind.back(now,dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed)));
            skill=to==null?CUTTER:CUTTER_DASH;
        }
        if(s.startSkill(t,skill)!=dev.sangwoo.celestialfall.engine.Swings.STARTED)return false;
        s.timed=pressed>=0;s.delta=s.timed?t-pressed:0;
        s.id=UUID.randomUUID();s.yaw=yaw;s.blows=0;
        if(skill==SLAM){
            s.from=p.getPos();s.rise=SlamGround.headroom(p.getWorld(),p);s.land=null;s.aim=null;s.aimAt=0;
            Vec3d way=Vec3d.fromPolar(0,s.yaw);double far=SlamGround.forward(p.getWorld(),p,s.rise,way);s.aheadX=way.x*far;s.aheadZ=way.z*far;
        }
        else if(XCharaCombo.cutter(skill)){s.from=p.getPos();s.to=to;s.arrived=false;}
        else if(skill==SHOT||skill==KNIVES||skill==XSLASH){s.from=p.getPos();s.aim=null;s.aimAt=0;}
        else if(XCharaCombo.erase(skill)){s.from=p.getPos();s.rise=0;s.aim=aim;s.aimAt=now;}
        p.clearActiveItem();p.setSprinting(false);CombatManager.interrupt(p);
        send(p,s,HIT,-1,null);
        return true;
    }
    /**
     * (2.160.0) The machine's own turn at {@code t} before a skill's press there, as an attack's press has it
     * (engine.Swings.Combo.pressed): a late combo breaks, a press kept that comes due by then begins its hit first.
     */
    private static void turn(ServerPlayerEntity p,State s,long t){
        if(s.settle(t)>=0)send(p,s,RESTS,-1,null);
        if(s.due()<=t){s.able=able(p);if(s.startKept(t)>0)began(p,s);}
    }
    /**
     * (2.160.0) The knife's skills with the hack off (R the jab, G the slam, E the three cuts, Y the knives shot, T the
     * small knives) on the combat engine (engine.Attacks.Skill): pressed with their presser's time, counted against the
     * hit under way as an attack's press is (as Star Platinum's heavy punch, Star Finger and beatdown, 2.159.0). Heard as
     * at the old key (XCharaUltimate's rate).
     */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill KNIFE=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return KnifeSwings.skillOf(code)>0&&attacks(p)&&!XCharaHack.on(p)&&dev.sangwoo.celestialfall.map.MapGate.enabled(p.getWorld());}
        @Override public boolean anchored(){return true;}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            return XCharaUltimate.heard(p)&&skillAt(p,KnifeSwings.skillOf(code),t,pressed,null);
        }
    };
    /**
     * Knife {@code k} of the knives shot is let go: at where the middle of their screen points (their client's word, if
     * it told within the last ticks and it is no further than the knives fly; else where their look meets the world).
     */
    private static void fire(ServerPlayerEntity p,State s,int k,long now){
        if(s.combo==KNIVES){
            XCharaShot.throwKnife(p,s.id,k,s.from,s.yaw,s.aim!=null&&now-s.aimAt<=8?s.aim:XCharaShot.looked(p,KnivesRules.RANGE),s.timed?s.delta:-1);
            return;
        }
        Vec3d want=s.aim!=null&&now-s.aimAt<=8?s.aim:XCharaShot.looked(p);
        XCharaShot.fire(p,s.id,k,s.from,s.yaw,want,s.timed?s.delta:-1);
    }
    /** Whom {@code p}'s knife may strike at all: alive, to be struck, no merchant, and (a player) one they may harm. */
    private static boolean foe(ServerPlayerEntity p,LivingEntity e){
        return e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity)
            &&!(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other));
    }
    /**
     * Where the three cuts' going forward ends for {@code p} facing {@code yaw}, or null if they cut where they stand:
     * the near side of the first one in their way (in sight) decides how far (CutterRules.dash), less where a block
     * stands in the way; the floor there, a low step up or a drop they can take (CutterRules.UP, DOWN); none, nearer.
     */
    private static Vec3d goes(ServerPlayerEntity p,float yaw,long then){
        var world=p.getServerWorld();
        // (2.160.0) those ahead where its presser saw them as they pressed (Rewind, {@code then}: now for an untimed press)
        return goes(world,p,yaw,e->dev.sangwoo.celestialfall.engine.Rewind.feet(e,then),e->foe(p,e),.6*(world.getTime()-then));
    }
    /**
     * (2.160.0) {@link #goes} for any world: the server's (those ahead where their presser saw them, {@code feet}), or its
     * user's client's as it predicts E (those ahead where it shows them): who {@code foe} counts, the search grown by
     * {@code moved} blocks (as far as they may have gone since).
     */
    public static Vec3d goes(net.minecraft.world.World world,PlayerEntity p,float yaw,java.util.function.Function<LivingEntity,Vec3d> feet,java.util.function.Predicate<LivingEntity> foe,double moved){
        Vec3d f=Vec3d.fromPolar(0,yaw),right=new Vec3d(-f.z,0,f.x),at=p.getPos();
        double ahead=Double.NaN,most=CutterRules.DASH+CutterRules.REACH[1];
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(most+3+moved),foe)){
            Vec3d d=feet.apply(e).subtract(at);double half=e.getWidth()*.5,fw=d.dotProduct(f)-half;
            if(fw<-2*half||fw>most||Math.abs(d.dotProduct(right))>CutterRules.PATH+half||d.y<LOW||d.y>HIGH||!p.canSee(e))continue;
            if(Double.isNaN(ahead)||fw<ahead)ahead=Math.max(0,fw);
        }
        double clear=CutterRules.DASH;
        for(double up:new double[]{CutterRules.UP+.05,1.0,p.getHeight()-.1}){
            Vec3d a=at.add(0,up,0);
            var hit=world.raycast(new net.minecraft.world.RaycastContext(a,a.add(f.multiply(CutterRules.DASH+.5)),net.minecraft.world.RaycastContext.ShapeType.COLLIDER,net.minecraft.world.RaycastContext.FluidHandling.NONE,p));
            if(hit.getType()!=net.minecraft.util.hit.HitResult.Type.MISS)clear=Math.min(clear,Math.max(0,hit.getPos().distanceTo(a)-.5));
        }
        for(double far=CutterRules.dash(ahead,clear);far>=CutterRules.LEAST;far-=.5){
            double x=at.x+f.x*far,z=at.z+f.z*far;
            double y=SlamGround.floor(world,p,x,z,at.y+CutterRules.UP,at.y-CutterRules.DOWN);
            if(!Double.isNaN(y))return new Vec3d(x,y,z);
            // (off the ground as they begin, with no floor under where it ends: as high as they are, if they fit there)
            if(!p.isOnGround()&&world.isSpaceEmpty(p,p.getDimensions(net.minecraft.entity.EntityPose.STANDING).getBoxAt(x,at.y,z).contract(1e-4,0,1e-4)))return new Vec3d(x,at.y,z);
        }
        return null;
    }
    /** The three cuts' going forward is over: their user is where it ends, from now (looking as they look: the turn is their client's). */
    private static void arrive(ServerPlayerEntity p,State s){
        s.arrived=true;Vec3d to=s.to;
        if(to.squaredDistanceTo(p.getPos())<1e-6)return;
        // (2.138.0: their own look asked for, the turn left relative, so the packet's turn is none. Asked for 0, as it was
        // from 2.129.0, the server had them look south and their client was turned by as much)
        p.networkHandler.requestTeleport(to.x,to.y,to.z,p.getYaw(),p.getPitch(),java.util.EnumSet.of(net.minecraft.network.packet.s2c.play.PositionFlag.X_ROT,net.minecraft.network.packet.s2c.play.PositionFlag.Y_ROT));
        p.setVelocity(Vec3d.ZERO);p.fallDistance=0;p.velocityModified=true;
    }
    /**
     * (2.128.0) Their client's word of where the middle of its screen points (xchara_skill_v1's AIM), up in the air of
     * their slam before its dive: kept, the last of them, for when the dive begins.
     */
    public static void aim(ServerPlayerEntity p,Vec3d at){
        var s=STATES.get(p.getUuid());if(s==null||s.world!=p.getWorld())return;
        long age=p.getWorld().getTime()-s.start;
        // (2.130.0) their knives shot, until the last is let go: where each goes as it is (a point no further than they fly, and a little)
        if(s.combo==SHOT){
            if(age<0||age>ShotRules.FIRE[ShotRules.BLADES-1]||!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z))return;
            if(at.squaredDistanceTo(p.getEyePos())>(ShotRules.RANGE+8)*(ShotRules.RANGE+8))return;
            s.aim=at;s.aimAt=p.getWorld().getTime();return;
        }
        // (2.131.0) and their small knives, until the last has left the hand
        if(s.combo==KNIVES){
            if(age<0||age>KnivesRules.FIRE[KnivesRules.KNIVES-1]||!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z))return;
            if(at.squaredDistanceTo(p.getEyePos())>(KnivesRules.RANGE+8)*(KnivesRules.RANGE+8))return;
            s.aim=at;s.aimAt=p.getWorld().getTime();return;
        }
        if(s.combo!=SLAM||s.land!=null)return;
        if(age<SlamRules.AIM_FROM-4||age>SlamRules.DIVE||!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z))return;
        s.aim=at;s.aimAt=p.getWorld().getTime();
    }
    /**
     * The slam's dive begins: where it comes down. The ground the middle of their screen points at (their client's
     * word, if it told within the last ticks; else where their look from up there meets the world; the sky, as far out
     * the way they look as the circle goes), brought within the circle, on the floor found there (the first one down
     * from there they can stand on; none, where they stood).
     */
    private static void dive(ServerPlayerEntity p,State s,long now){
        var world=p.getServerWorld();Vec3d from=s.from;
        Vec3d want=s.aim!=null&&now-s.aimAt<=8?s.aim
            :SlamGround.aimed(world,p,from,new Vec3d(from.x+s.aheadX,from.y+s.rise+p.getStandingEyeHeight(),from.z+s.aheadZ),p.getRotationVec(1));
        s.land=SlamGround.landing(world,p,from,s.rise,want);
        send(p,s,AIMED,-1,null);
    }
    /** The slam lands: its user is where it came down, from now. */
    private static void touchDown(ServerPlayerEntity p,State s){
        Vec3d to=s.land==null?s.from:s.land;
        if(p.hasVehicle())p.stopRiding();
        // (they face the way they dived, as every client drew them turning to it)
        Vec3d d=to.subtract(s.from);float yaw=d.horizontalLengthSquared()<.25?p.getYaw():(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        p.networkHandler.requestTeleport(to.x,to.y,to.z,yaw,p.getPitch());p.setHeadYaw(yaw);p.setBodyYaw(yaw);
        p.setVelocity(Vec3d.ZERO);p.fallDistance=0;p.velocityModified=true;
    }
    /** (2.125.0) Another skill of theirs began (the double, XCharaClone): the combo is over (the next hit is the first), no rest added. */
    public static void skillUsed(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());if(s==null||s.world!=p.getServerWorld())return;
        settle(p,s,p.getWorld().getTime());
        s.skillUsed();
    }
    /**
     * The combo broke (the next hit is late): the attack rests and starts again from the first hit; a rest over ends the
     * combo (KnifeSwings.settle; none for a player the cooldowns are off for, /botand nocooldown: the list shows no rest).
     */
    private static void settle(ServerPlayerEntity p,State s,long now){ready(p,s);if(s.settle(now)>=0)send(p,s,RESTS,-1,null);}
    /** (2.158.0) How long past a combo's last chance the server's own turn waits to break it: as late as a press made in time may come (StarPlatinumAttack's). */
    static final int SETTLE_SLACK=dev.sangwoo.celestialfall.engine.Swings.SLACK/2;
    /**
     * A hit has begun (KnifeSwings.begin: the hack off as it begins, a plain swing, 2.117.0; on, the same swing drawn
     * with its purple cut, 2.118.0: the combo goes on from the one to the other; the fourth's rest set): it goes the way
     * its user faces now, and every viewer is told.
     */
    private static void began(ServerPlayerEntity p,State s){
        s.id=UUID.randomUUID();s.yaw=MathHelper.wrapDegrees(p.getYaw());s.blows=0;
        p.clearActiveItem();p.setSprinting(false);p.swingHand(Hand.MAIN_HAND,true);CombatManager.interrupt(p);
        send(p,s,HIT,-1,null);
    }
    /** Whatever ends the hit in flight: its user struck, held, or no longer able to fight with the knife. */
    private static boolean held(ServerPlayerEntity p){
        return !attacks(p)||p.isSleeping()||p.hasVehicle()||HitStun.stunned(p)||CombatManager.incapacitated(p)||CombatManager.cinematic(p)||KagenoManager.frozen(p);
    }
    /** The user was struck (staggered or incapacitated, CombatManager): the hit in flight stops short. */
    public static void struck(ServerPlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null)stop(p,s,p.getWorld().getTime());}
    private static void tick(MinecraftServer server){
        for(var e:new ArrayList<>(STATES.entrySet())){
            var p=server.getPlayerManager().getPlayer(e.getKey());var s=e.getValue();
            if(p==null||p.getServerWorld()!=s.world){STATES.remove(e.getKey());continue;}
            long now=p.getWorld().getTime();
            // (the terrain delete is the hack's: the hack gone before its grounds are marked, it stops short)
            if(held(p)||s.combo==ERASE&&s.blows==0&&!XCharaHack.on(p)){stop(p,s,now);continue;}
            // (2.158.0) a combo's last chance waited past as long as a press made in time may come
            settle(p,s,now-SETTLE_SLACK);
            // a press kept: its hit begins once it may (at the tick it may: a press that came late there is begun as its presser saw it)
            if(s.due()<=now){ready(p,s);s.able=able(p);if(s.startKept(now)>0)began(p,s);}
            if(!valid(s.combo))continue;
            // (2.128.0) the slam's dive begins: where it comes down is settled, and told
            if(s.combo==SLAM&&s.land==null&&s.blows==0&&now>=s.start+SlamRules.DIVE)dive(p,s,now);
            // (2.129.0) the three cuts' going forward is over: they are there
            if(s.combo==CUTTER_DASH&&s.to!=null&&!s.arrived&&now>=s.start+CutterRules.DASH_TO)arrive(p,s);
            while(s.blows<blows(s.combo)&&now>=s.start+blowAt(s.combo,s.blows))blow(p,s,now);
        }
    }
    /**
     * (2.238.0) Its user's time is erased (engine.TimeSkip): a skill of the knife's goes on from its last fifth, or from just
     * short of the last of its blows (XCharaCombo.span), as if it had begun that much sooner (its hold, its end and its
     * cooldown with it), and none of the blows between comes. The three cuts' going forward, or a dive, under way then is
     * over: they are where it was to end. What a skill let go or marked keeps its own time; of a basic attack only the
     * picture is cut (KnifeClient). AIMED tells when it is ready.
     */
    private static void skip(ServerPlayerEntity p,long now){
        var s=STATES.get(p.getUuid());if(s==null||s.world!=p.getServerWorld()||!skill(s.combo))return;
        int n=dev.sangwoo.celestialfall.engine.TimeSkip.ticks(now-s.start,span(s.combo));if(n==0)return;
        if(s.combo==CUTTER_DASH&&s.to!=null&&!s.arrived)arrive(p,s);
        if(s.combo==SLAM&&s.land!=null&&s.blows==0)touchDown(p,s);
        ready(p,s);s.beginSkill(s.start-n,s.combo);
        while(s.blows<blows(s.combo)&&now>=s.start+blowAt(s.combo,s.blows))s.blows++;
        send(p,s,AIMED,-1,null);
    }
    /** The hit in flight stops short (or the combo is cut off between hits): the attack rests from now. */
    private static void stop(ServerPlayerEntity p,State s,long now){
        boolean moving=valid(s.combo)&&now-s.start<LENGTH[s.combo],open=valid(s.combo)&&!last(s.combo)&&!skill(s.combo)&&broken(s.combo,s.start,now)<0;
        if(skill(s.combo)){
            // a skill cut short: before its blow its cooldown runs from now; after it, it keeps the one set as it began. No
            // rest of the basic attack's.
            if(!moving)return;
            ready(p,s);s.stopSkill(now,s.blows==0);s.blows=0;
            send(p,s,STOPPED,-1,null);
            return;
        }
        // (KnifeSwings.stop: the hit in flight or the combo open, or a press kept, rests from now)
        ready(p,s);
        if(!s.stop(now))return;
        s.blows=0;
        send(p,s,STOPPED,-1,null);
    }
    /**
     * The hit's blow lands: everyone in its way in front of its user, in sight, is struck without knockback and staggered
     * until the next blow could land; the fourth takes no guard and sends them flying.
     */
    private static void blow(ServerPlayerEntity p,State s,long now){
        int combo=s.combo,i=s.blows++;
        // (2.130.0) the knives shot: this "blow" is a knife let go; whom it strikes is its own to find (XCharaShot)
        // (2.131.0: and the small knives thrown, each leaving the hand)
        if(combo==SHOT||combo==KNIVES){fire(p,s,i,now);send(p,s,LANDED,i,null);return;}
        // (2.133.0) the terrain delete: its "blow", the press of the panel, marks its grounds (XCharaErase)
        if(combo==ERASE){XCharaErase.start(p,s.id,s.from,s.aim!=null&&now-s.aimAt<=8?s.aim:null);send(p,s,LANDED,i,null);return;}
        // (2.134.0) the great X slash: its "blow" lets the X go from where they stood, the way they faced as it began (XCharaXSlash)
        if(combo==XSLASH){XCharaXSlash.fire(p,s.id,s.from,s.yaw);send(p,s,LANDED,i,null);return;}
        // (2.128.0) the slam's blow is its landing: its user is where it came down as it strikes round them
        if(combo==SLAM){if(s.land==null)dive(p,s,now);touchDown(p,s);}
        var world=p.getServerWorld();var source=world.getDamageSources().playerAttack(p);float amount=damage(combo,i);
        Vec3d f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x),at=p.getPos();
        List<LivingEntity> struck=new ArrayList<>();
        // (2.158.0) the four hits judged against where their targets stood as their presser saw them as the blow landed
        // there (engine.Swings.seen, Rewind); (2.160.0) the knife's skills so too (the jab's lane, the three cuts, the
        // slam's landing: begun on the engine's input, their presser's clock kept with them)
        boolean hit=!skill(combo);
        long then=dev.sangwoo.celestialfall.engine.Swings.seen(now,s.startPressed(),blowAt(combo,i),s.timed);
        var inWay=world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(MAX_REACH+3+.6*(now-then)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity));
        List<LivingEntity> judged=new ArrayList<>();
        // (2.124.0) the jab is a thrust at one: the nearest of them only
        if(single(combo))inWay.sort(java.util.Comparator.comparingDouble(e->e.squaredDistanceTo(p)));
        for(var e:inWay){
            if(single(combo)&&!struck.isEmpty())break;
            Vec3d d=dev.sangwoo.celestialfall.engine.Rewind.feet(e,then).subtract(at);
            // (the slam strikes round where it landed, whichever way they are: seen from there or not)
            if(!lane(combo,i,d.dotProduct(f),d.dotProduct(right),d.y,e.getWidth()*.5)||combo!=SLAM&&!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            judged.add(e);
            // (2.202.0) Stone Free's Y: a basic attack (not the knife's skills) goes through a body come undone into
            // thread, and nothing comes of it
            if(hit&&dev.sangwoo.celestialfall.stand.StoneFreeBody.passes(e,source,!unblockable(combo),dev.sangwoo.celestialfall.stand.StoneFreeRules.swing(s.start,combo)))continue;
            if(unblockable(combo))CombatManager.interrupt(e);
            e.timeUntilRegen=0;
            if(!CombatManager.damageWithoutKnockback(e,source,amount))continue;
            struck.add(e);
            // every blow staggers whom it strikes a moment (2.68.0's rule for basic attacks); one stopped in Star Platinum's
            // stopped time is staggered as time moves again
            if(combo==SLAM){
                // (2.128.0) the slam: whom it strikes can do nothing for a moment (the video's 0.45 s)
                CombatManager.incapacitate(e,SlamRules.STUN,SlamRules.STUN,SlamRules.SLOW);
            }
            else if(combo==JAB){
                // (2.124.0) the jab: whom it strikes stands there and can do nothing for eight seconds
                CombatManager.incapacitate(e,JAB_STUN,JAB_STUN,JAB_SLOW);
            }
            // (2.129.0: the three cuts' blows stagger as these do, drawn as a first strike's flinch and a last's)
            else if(!KagenoManager.frozen(e)||StarPlatinumTimeStop.stopped(e))HitStun.stagger(p,e,XCharaCombo.cutter(combo)?(i==2?4:1):combo,Stagger.xchara(combo,i,s.start,now));
            // the finisher's last cut throws them the way it went, told to a struck player's client once, through the
            // tracker; one stopped in a time stop is thrown as time moves again
            if(launches(combo,i)){
                Vec3d fly=f.multiply(FLY).add(0,FLY_UP,0);
                if(!StarPlatinumTimeStop.deferLaunch(e,fly)){e.setVelocity(fly);e.velocityModified=true;}
            }
            // the user's own hit feedback (the damage number and the blood), as the other characters'
            if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,s.yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
                var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(s.yaw);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
            }
        }
        if(hit)dev.sangwoo.celestialfall.engine.EngineDebug.lane(p,dev.sangwoo.celestialfall.engine.Moves.KNIFE.move(place(combo)),now,(int)(now-then),at,s.yaw,dev.sangwoo.celestialfall.engine.Moves.knifeLane(combo),judged,dev.sangwoo.celestialfall.engine.EngineDebug.near(p,at,then,MAX_REACH));
        if(!struck.isEmpty()){
            p.onAttacking(struck.get(0));p.addExhaustion(.1f);
        }
        send(p,s,LANDED,i,struck);
    }
    /**
     * Tells every viewer near the user (and the user) of the event: whose, the kind, the hit's id, which hit and which
     * blow, when the hit began and the server's time now, where its user stands and the way it goes, when the attack is
     * ready again, and whom the blow struck (each with where they stand).
     */
    private static void send(ServerPlayerEntity p,State s,int type,int blow,List<LivingEntity> struck){
        var world=p.getServerWorld();long now=world.getTime();
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer.squaredDistanceTo(p)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeUuid(p.getUuid());b.writeIdentifier(world.getRegistryKey().getValue());b.writeByte(type);b.writeUuid(s.id);b.writeByte(s.combo);b.writeByte(blow);
            b.writeLong(s.start);b.writeLong(now);b.writeDouble(p.getX());b.writeDouble(p.getY());b.writeDouble(p.getZ());b.writeFloat(s.yaw);b.writeLong(s.ready);
            b.writeVarInt(struck==null?0:struck.size());
            if(struck!=null)for(var e:struck){b.writeUuid(e.getUuid());b.writeInt(e.getId());b.writeDouble(e.getX());b.writeDouble(e.getY());b.writeDouble(e.getZ());}
            // (2.121.0) when the cleave was ready again (a 2.120 client stops reading before it): 2.133.0, the cleave gone, none
            b.writeLong(0);
            // (2.124.0) and the jab
            b.writeLong(s.jabReady);
            // (2.128.0) and the slam; and of one in flight how high it rises and, once its dive began, where it comes down
            b.writeLong(s.slamReady);
            boolean slam=s.combo==SLAM;
            b.writeFloat(slam?(float)s.rise:0);
            // (2.128.4) and how far forward the top of its rise is
            b.writeFloat(slam?(float)s.aheadX:0);b.writeFloat(slam?(float)s.aheadZ:0);
            // (2.129.0) of the three cuts going forward first, where that ends (in the slam's place: a hit is one or the other)
            Vec3d land=slam?s.land:s.combo==CUTTER_DASH?s.to:null;
            b.writeBoolean(land!=null);
            if(land!=null){b.writeDouble(land.x);b.writeDouble(land.y);b.writeDouble(land.z);}
            // (2.129.0) when the three cuts are ready again (a 2.128 client stops reading before it)
            b.writeLong(s.cutterReady);
            // (2.130.0) and the knives shot (a 2.129 client stops reading before it)
            b.writeLong(s.shotReady);
            // (2.131.0) and the small knives thrown (a 2.130 client stops reading before it)
            b.writeLong(s.knivesReady);
            // (2.132.0) and the rain of knives (a 2.131 client stops reading before it); 2.133.0: the terrain delete, in its place
            b.writeLong(s.eraseReady);
            // (2.134.0) and the great X slash (a 2.133 client stops reading before it)
            b.writeLong(s.xslashReady);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
}
