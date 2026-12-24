package dev.sangwoo.celestialfall.client.engine;

import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.HitStunClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.combat.CombatState;
import dev.sangwoo.celestialfall.engine.Defense;
import dev.sangwoo.celestialfall.engine.EngineNet;
import dev.sangwoo.celestialfall.engine.Prediction;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/**
 * The combat engine on the client (2.157.0): its own player's moves start the frame their key is pressed, not when the
 * server's answer comes back a round trip later.
 * <p>
 * The client runs a combat state of its own for its player ({@link #shadow}: the very class the server runs, on this
 * client's clock), and every press goes through it first: an attack it starts or keeps, a dash or an evasive it begins,
 * the guard as it goes. Each press goes to the server with a number and the world time this client showed
 * ({@link #send}); the server judges it on that clock and sends its state back with the number of the last press it went
 * through and whether it went through. Where the two disagree the prediction is held to the server's word
 * (engine.Prediction: a dash or evasive by its press, the punches by the server's punches). What others do to this
 * player (a blow's stagger, an incapacitation, a broken guard, the guard's pressure) is the server's alone: it is taken
 * from each state as it comes. This client's player is drawn by the prediction ({@link #merged}); everyone else as the
 * server tells.
 * <p>
 * A dash or evasive this client predicts it runs itself ({@link #tick}: its speed set each tick before the player
 * moves, as the server pushed it before), stopped by a wall or water; the server pushes none for it.
 */
public final class EngineClient {
    private EngineClient(){}
    /** The prediction of this client's player's combat state, on this client's clock. */
    private static final CombatState shadow=new CombatState();
    /** The presses sent and not yet answered, and what an answer does (engine.Prediction: apart from the client, checked). */
    private static final Prediction PREDICTION=new Prediction(shadow);
    private static Object world;
    /** The dash or evasive this client runs: which (DASH, EVADE or none), since when (this client's ticks), the way, the way it faced. */
    private static int drive=-1;private static long driveStart;private static float driveYaw,driveForward,driveSide;
    /** (2.158.0) The character's basic attack this client last predicted for its player (SwingClient; null: bare hands, or none). */
    private static SwingClient.Kind swinging;
    /** (2.159.0) The characters' skills' predictions this client has (engine.CastPrediction): an answer to a press goes to the one whose press it is. */
    private static final java.util.List<dev.sangwoo.celestialfall.engine.CastPrediction> CASTS=new java.util.ArrayList<>();
    /** (2.159.0) Registers a skill's prediction (as its character's client starts). */
    public static dev.sangwoo.celestialfall.engine.CastPrediction register(dev.sangwoo.celestialfall.engine.CastPrediction c){CASTS.add(c);return c;}

    public static void clear(){
        PREDICTION.clear();drive=-1;world=null;
        for(var k:SwingClient.kinds())k.clear();swinging=null;
        for(var c:CASTS)c.clear();
        var fresh=new CombatState();
        shadow.attack=shadow.combo=0;shadow.attackStart=shadow.startPressed=-1000;shadow.comboUntil=0;shadow.queued=shadow.queuedFresh=false;shadow.guarding=false;
        shadow.dashStart=-1000;shadow.dashReady=0;shadow.evadeStart=-1000;shadow.evadeReady=0;shadow.lastRequest=-1000;
        shadow.staggerUntil=shadow.disabledUntil=shadow.brokenUntil=shadow.slowUntil=shadow.sealedUntil=0;shadow.pressure=0;
        shadow.guardUpAt=fresh.guardUpAt;shadow.perfectAt=fresh.perfectAt;
    }
    private static long now(MinecraftClient mc){return mc.world.getTime();}
    /** Sends a press: its number, the world time this client shows, the two ways pressed; what it did here and the punch under way before it. */
    private static void send(int action,int a,int b,int did,int attack){
        // (2.236.0) away in the time King Crimson erased: what they do is on their own screen alone
        if(PREDICTION.apart()||!ClientPlayNetworking.canSend(EngineNet.INPUT))return;
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        int seq=PREDICTION.sent(action,did,attack,now(mc));
        var buf=PacketByteBufs.create();EngineNet.writeInput(buf,action,seq,now(mc),a,b);
        ClientPlayNetworking.send(EngineNet.INPUT,buf);
    }
    /**
     * (2.236.0) This client's player is away in the time King Crimson erased (CrimsonClone): their fists, their dash and the
     * rest go on here as ever, on their own screen alone. None of it is sent (the server has their clone stand there), and
     * the server's word on the clone's fists is not theirs. {@link #back}: they are there again. A blow of theirs under way
     * is let go of and a dash stops, and the server's cooldowns are theirs again (what they did meanwhile spent none).
     */
    public static void apart(){PREDICTION.apart(true);if(swinging!=null)swinging.prediction.apart(true);}
    /** (2.236.0) A skill begins over this client's player's bare punch, which is broken off (Prediction.breakOff; the server: CombatManager.stopPunch). */
    public static void breakOff(){var mc=MinecraftClient.getInstance();if(mc.world!=null)PREDICTION.breakOff(now(mc));}
    public static void back(){
        if(!PREDICTION.apart())return;
        PREDICTION.apart(false);if(swinging!=null)swinging.prediction.apart(false);
        var mc=MinecraftClient.getInstance();if(mc.world==null||mc.player==null)return;
        long now=now(mc);
        if(shadow.dashing(now))shadow.stopDash(now);
        drive=-1;shadow.dashReady=CombatClient.told(mc.player.getUuid()).dashReady();
    }
    private static void send(int action,int a,int b,boolean took){send(action,a,b,took?Prediction.STARTED:Prediction.NOTHING,PREDICTION.on());}
    private static void sound(SoundEvent sound,float volume,float pitch){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null)return;
        mc.world.playSound(mc.player,mc.player.getX(),mc.player.getY(),mc.player.getZ(),sound,SoundCategory.PLAYERS,volume,pitch);
    }

    // ───────────────────────────── presses ─────────────────────────────

    /** A press of the attack key with bare hands: a punch started or kept here at once, and sent. */
    public static void attack(){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        long now=now(mc);int before=PREDICTION.on();
        // a punch started here, a press kept for the next (newly or as it was: the server reckons it the same), or nothing
        int did=PREDICTION.attack(now);
        // the swing's sound as the punch starts (the server plays it for everyone else)
        if(did==Prediction.STARTED)sound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,.23f,1.0f+(4-shadow.attack)*.13f);
        send(EngineNet.ATTACK,0,0,did,before);
    }
    /**
     * (2.158.0) A press of the attack key for a character's basic attack (SwingClient, engine.Swings): a swing begun or
     * kept here at once (the character's client draws it), and sent with its number and this client's time. False if the
     * server takes no engine input (one before 2.157.0): the character's client asks as before. (2.244.0) Away in the time
     * King Crimson erased ({@link #apart}) it is begun here alone, and nothing is sent.
     */
    public static boolean swing(SwingClient.Kind k){
        if(k==null||!ClientPlayNetworking.canSend(EngineNet.INPUT))return false;
        var mc=MinecraftClient.getInstance();if(mc.world==null)return false;
        long now=now(mc);
        if(swinging!=k){if(swinging!=null)swinging.clear();swinging=k;}
        k.prediction.apart(PREDICTION.apart());
        int did=k.press(now);
        if(PREDICTION.apart())return true;
        int seq=PREDICTION.number();k.prediction.sent(seq,did,now);
        var buf=PacketByteBufs.create();EngineNet.writeInput(buf,EngineNet.ATTACK,seq,now,0,0);
        ClientPlayNetworking.send(EngineNet.INPUT,buf);
        return true;
    }
    /**
     * (2.159.0) A press of a skill's key ({@code code}, SkillKeys; its {@code flags}, and what it aims at,
     * {@code payload}, null for none): what it did here is {@code owner}'s (the skill's prediction: {@code did}
     * STARTED if it began the cast here), and it goes to the server with its number and this client's time, its answer
     * coming back to {@code owner}. False if the server takes no engine input (one before 2.159.0's skills: the
     * character's client asks as before).
     */
    public static boolean skill(dev.sangwoo.celestialfall.engine.CastPrediction owner,int code,int flags,byte[] payload,int did){return skill(owner,code,flags,payload,did,true);}
    /**
     * (2.160.0) The same, {@code yields} false for a cast begun here that the punches in flight do not give way to on the
     * server (Gold Experience's frog: a punch the server begins before its press comes there goes on, and is taken up
     * here as any, not left, SwingPrediction.LEFT).
     */
    public static boolean skill(dev.sangwoo.celestialfall.engine.CastPrediction owner,int code,int flags,byte[] payload,int did,boolean yields){
        if(!ClientPlayNetworking.canSend(EngineNet.INPUT))return false;
        var mc=MinecraftClient.getInstance();if(mc.world==null)return false;
        long now=now(mc);int seq=PREDICTION.number();
        if(owner!=null)owner.sent(seq,did,now);
        // (a skill begun here that the punches in flight give way to, a stand's rush say: a punch the server begins
        // before this press comes there gives way to it there, and is not taken up here: SwingPrediction.LEFT)
        if(yields&&did==Prediction.STARTED&&swinging!=null)swinging.prediction.yielding(seq);
        var buf=PacketByteBufs.create();EngineNet.writeSkill(buf,false,seq,now,code,flags,payload);
        ClientPlayNetworking.send(EngineNet.INPUT,buf);
        return true;
    }
    /** (2.159.0) Whether the server takes the engine's input (its skills' presses go in it, with their numbers and this client's time). */
    public static boolean canEngine(){return ClientPlayNetworking.canSend(EngineNet.INPUT);}
    /** (2.159.0) A held skill's key let go ({@code code}): sent with its number and this client's time, its answer {@code owner}'s (nothing to undo). */
    public static boolean skillUp(dev.sangwoo.celestialfall.engine.CastPrediction owner,int code){
        if(!ClientPlayNetworking.canSend(EngineNet.INPUT))return false;
        var mc=MinecraftClient.getInstance();if(mc.world==null)return false;
        long now=now(mc);int seq=PREDICTION.number();
        if(owner!=null)owner.sent(seq,dev.sangwoo.celestialfall.engine.CastPrediction.RELEASED,now);
        var buf=PacketByteBufs.create();EngineNet.writeSkill(buf,true,seq,now,code,0,null);
        ClientPlayNetworking.send(EngineNet.INPUT,buf);
        return true;
    }
    /**
     * (2.159.0) A press of a skill's key that is part of a character's basic attack's line ({@code k}: a stand's skills
     * its punches give way to, Swings.Machine.requestSkill): begun or kept here at once (the character's client draws
     * it), and sent with its number and this client's time, its answer {@code k}'s. False if the server takes no engine input.
     */
    public static boolean swingSkill(SwingClient.Kind k,int code,int flags){
        if(k==null||!ClientPlayNetworking.canSend(EngineNet.INPUT))return false;
        var mc=MinecraftClient.getInstance();if(mc.world==null)return false;
        long now=now(mc);
        if(swinging!=k){if(swinging!=null)swinging.clear();swinging=k;}
        int did=k.pressSkill(now,code);
        int seq=PREDICTION.number();k.prediction.sent(seq,did,now,code);
        var buf=PacketByteBufs.create();EngineNet.writeSkill(buf,false,seq,now,code,flags,null);
        ClientPlayNetworking.send(EngineNet.INPUT,buf);
        return true;
    }
    /**
     * (2.160.0) As {@link #swingSkill(SwingClient.Kind,int,int)}, the press carrying {@code payload} after it (null for
     * none) and, {@code yields}, marked as one a swing the server begins by itself before it comes gives way to there
     * (SwingPrediction.yielding: Lee So-sang's line skills, E, R, H and G). What the
     * machine did with it here (Swings.NOTHING if it was not sent).
     */
    public static int swingSkill(SwingClient.Kind k,int code,int flags,byte[] payload,boolean yields){
        if(k==null||!ClientPlayNetworking.canSend(EngineNet.INPUT))return Prediction.NOTHING;
        var mc=MinecraftClient.getInstance();if(mc.world==null)return Prediction.NOTHING;
        long now=now(mc);
        if(swinging!=k){if(swinging!=null)swinging.clear();swinging=k;}
        int did=k.pressSkill(now,code);
        int seq=PREDICTION.number();k.prediction.sent(seq,did,now,code);
        if(yields&&did!=Prediction.NOTHING)k.prediction.yielding(seq);
        var buf=PacketByteBufs.create();EngineNet.writeSkill(buf,false,seq,now,code,flags,payload);
        ClientPlayNetworking.send(EngineNet.INPUT,buf);
        return did;
    }
    /**
     * (2.158.0) Whether this client's player is free to begin a swing as far as the engine here knows: no guard up, no
     * dash or evasive under way, nothing holding them (a blow, an incapacitation, a broken guard).
     */
    /** (2.170.0) Whether this player is in a punch of their bare hands now, as this client runs it (the server's busy counts it: no rush starts in one). */
    public static boolean attacking(){var mc=MinecraftClient.getInstance();return mc.world!=null&&shadow.attacking(now(mc));}
    public static boolean free(){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return false;
        long now=now(mc);
        return !shadow.guarding&&!shadow.dashing(now)&&!shadow.evading(now)&&!shadow.locked(now)&&!HitStunClient.localStunned()
            // (2.238.0) nor held by the server to the end of a blow whose own was erased here (King Crimson's clone struck)
            &&!(mc.player!=null&&TimeSkips.held(mc.player.getUuid()));
    }
    /** The guard key held or let go (sent as it changes and every few ticks while held, as before). */
    public static void guard(boolean held,boolean send){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        // in effect if the guard is now as asked (the server answers the same of its own)
        int did=PREDICTION.guard(held,now(mc));
        if(send)send(held?EngineNet.GUARD_UP:EngineNet.GUARD_DOWN,0,0,did,PREDICTION.on());
    }
    /** Whether the dash key now means the evasive: something holds this player and it is ready (as far as this client knows). */
    public static boolean evades(){
        var mc=MinecraftClient.getInstance();if(mc.world==null||mc.player==null)return false;
        long now=now(mc);
        return now>=shadow.evadeReady&&!shadow.evading(now)&&(shadow.locked(now)||HitStunClient.localStunned());
    }
    /** A press of the dash key: the evasive if something holds them ({@link #evades}), else the dash; begun here at once, and sent. */
    public static void dash(int forward,int side){
        var mc=MinecraftClient.getInstance();if(mc.world==null||mc.player==null)return;
        long now=now(mc);
        if(evades()){
            boolean took=shadow.evade(now,forward,side,HitStunClient.localStunned());
            if(took){
                shadow.evadeYaw=mc.player.getYaw();start(EngineNet.EVADE,shadow.evadeYaw,shadow.evadeForward,shadow.evadeSide);
                sound(SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE,.7f,1.35f);sound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,.45f,1.55f);
                DefenseFx.evadedHere(mc.player);
            }
            send(EngineNet.EVADE,forward,side,took);
            return;
        }
        if(mc.player.isTouchingWater()){send(EngineNet.DASH,forward,side,false);return;}
        boolean took=shadow.dash(now,forward,side);
        if(took){
            shadow.dashYaw=mc.player.getYaw();start(EngineNet.DASH,shadow.dashYaw,shadow.dashForward,shadow.dashSide);
            sound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,.35f,1.25f);
        }
        send(EngineNet.DASH,forward,side,took);
    }
    private static void start(int kind,float yaw,float forward,float side){
        var mc=MinecraftClient.getInstance();
        drive=kind;driveStart=now(mc);driveYaw=yaw;driveForward=forward;driveSide=side;
        if(mc.player!=null)mc.player.setSprinting(false);
    }

    // ───────────────────────────── each tick ─────────────────────────────

    /**
     * Before the player moves this tick: the prediction's own turns (an attack ends, a kept press starts the next), and
     * the dash or evasive this client runs, its speed set as the server set it.
     */
    public static void tick(MinecraftClient mc){
        if(mc.world==null||mc.player==null||!MapClient.enabled()){if(world!=null)clear();return;}
        if(world!=mc.world){clear();world=mc.world;}
        if(mc.isPaused())return;
        long now=now(mc);
        shadow.tick(now);
        // the punches held to the server's last word (engine.Prediction.check)
        PREDICTION.check(now);
        // (2.158.0) the character's basic attack: its machine's own turn here (a press kept begins its swing), held to
        // the server's word; another character's (the stand changed, or put away) starts afresh
        var k=SwingClient.active();
        if(k!=swinging){if(swinging!=null)swinging.clear();swinging=k;}
        if(k!=null){k.prediction.apart(PREDICTION.apart());k.tick(now);}
        // (2.159.0) the skills' casts held to the server's word
        for(var c:CASTS)c.check(now);
        if(drive<0)return;
        ClientPlayerEntity p=mc.player;int age=(int)(now-driveStart);
        int length=drive==EngineNet.EVADE?Defense.EVADE_TICKS:CombatState.DASH_TICKS;
        if(age<0||age>=length||!p.isAlive()){drive=-1;return;}
        // a wall or water ends a dash (its cooldown from there, as the server has it); an evasive goes on against it
        if(drive==EngineNet.DASH&&(p.horizontalCollision||p.isTouchingWater())){shadow.stopDash(now);drive=-1;return;}
        double v=drive==EngineNet.EVADE?Defense.evadeSpeed(age):CombatState.dashSpeed(age);
        double yaw=Math.toRadians(driveYaw);
        Vec3d way=new Vec3d(-Math.sin(yaw)*driveForward+Math.cos(yaw)*driveSide,0,Math.cos(yaw)*driveForward+Math.sin(yaw)*driveSide);
        if(drive==EngineNet.EVADE&&p.horizontalCollision)return;
        p.setVelocity(way.multiply(v).add(0,p.getVelocity().y,0));
    }

    // ───────────────────────────── the server's word ─────────────────────────────

    /**
     * The server's state of this client's player came: what others did to them is taken as it is; a press it answered
     * is kept if it went through and undone here if not.
     */
    public static void server(CombatClient.Snapshot s){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        long now=now(mc);
        // what holds them, and the guard's wear: the server's alone
        shadow.staggerUntil=s.staggerUntil();shadow.disabledUntil=s.disabledUntil();shadow.disabledAt=s.disabledAt();
        shadow.brokenUntil=s.brokenUntil();shadow.brokenAt=s.brokenAt();shadow.sealedUntil=s.sealedUntil();shadow.pressure=s.pressure();
        shadow.combatUntil=Math.max(shadow.combatUntil,s.combatUntil());
        // (2.158.0) an answer to a press of a character's basic attack is that attack's prediction's (SwingPrediction); the
        // swing the server is on comes with every state for it to check itself against
        var k=swinging;boolean swung=k!=null&&s.ackSeq()>=0&&k.prediction.mine(s.ackSeq());
        // (2.159.0) an answer to a skill's press is that skill's prediction's
        dev.sangwoo.celestialfall.engine.CastPrediction cast=null;
        if(!swung&&s.ackSeq()>=0)for(var c:CASTS)if(c.mine(s.ackSeq())){cast=c;break;}
        if(cast!=null)cast.answer(s.ackSeq(),s.ackOk(),now);
        if(k!=null&&s.ackSeq()>=0)k.prediction.yieldAnswered(s.ackSeq(),s.ackOk());
        var answer=PREDICTION.answer(swung||cast!=null?-1:s.ackSeq(),s.ackOk(),new Prediction.Told(s.attack(),s.attackStart(),s.queued(),s.dashStart(),s.forward(),s.side(),s.dashReady(),
            s.evadeStart(),s.evadeForward(),s.evadeSide(),s.evadeReady()),now);
        // (2.159.0) the machine's own turn for this tick first, as for a press: the server's word of a swing the machine
        // begins by itself this tick (the beatdown's opening punch as its glow ends, a press kept) may come before this
        // client's tick has turned it (the server a tick ahead, the line quick): it is the one drawn here, not one to take up
        if(k!=null){k.tick(now);k.prediction.answer(swung?s.ackSeq():-1,s.ackOk(),s.swing(),now);}
        // a dash or evasive undone stops here; one taken up runs here from when the server began it (the server pushes none
        // for a client of the engine's: CombatState.driven)
        if(answer.undone()==drive&&!PREDICTION.apart())drive=-1;
        if(mc.player!=null&&!PREDICTION.apart()&&(answer.adopted()==EngineNet.DASH||answer.adopted()==EngineNet.EVADE)){
            boolean evade=answer.adopted()==EngineNet.EVADE;float yaw=mc.player.getYaw();
            if(evade)shadow.evadeYaw=yaw;else shadow.dashYaw=yaw;
            start(answer.adopted(),yaw,evade?s.evadeForward():s.forward(),evade?s.evadeSide():s.side());
            driveStart=evade?s.evadeStart():s.dashStart();
        }
        // a blow cut off what they were doing (the server holds them): so does the prediction
        if(s.locked(now)&&!shadow.evading(now)){
            if(shadow.attack>0||shadow.dashing(now)){shadow.attack=shadow.combo=0;shadow.queued=false;if(shadow.dashing(now))shadow.stopDash(now);}
            if(drive==EngineNet.DASH)drive=-1;
        }
        // the cooldowns as the server has them once nothing of theirs is on its way
        if(PREDICTION.settled()&&!PREDICTION.apart()){
            if(!shadow.dashing(now))shadow.dashReady=Math.max(shadow.dashReady,s.dashReady());
            if(!shadow.evading(now))shadow.evadeReady=s.evadeReady();
        }
    }
    /**
     * This client's player's state to draw and to judge its keys by: the server's, with what this player does
     * themselves (their attack, guard, dash and evasive) as predicted.
     */
    public static CombatClient.Snapshot merged(CombatClient.Snapshot s){
        if(!ClientPlayNetworking.canSend(EngineNet.INPUT))return s;
        boolean evading=shadow.evadeStart>s.evadeStart();
        return new CombatClient.Snapshot(s.serial(),shadow.attack,shadow.attackStart,shadow.guarding,s.pressure(),
            evading?Math.min(s.brokenUntil(),shadow.evadeStart):s.brokenUntil(),shadow.dashStart,Math.max(shadow.dashReady,0),shadow.dashForward,shadow.dashSide,Math.max(s.combatUntil(),shadow.combatUntil),
            s.brokenAt(),evading?Math.min(s.disabledUntil(),shadow.evadeStart):s.disabledUntil(),s.disabledAt(),evading?Math.min(s.staggerUntil(),shadow.evadeStart):s.staggerUntil(),s.sealedUntil(),
            shadow.guardUpAt,shadow.perfectAt,shadow.evadeStart,shadow.evadeReady,shadow.evadeForward,shadow.evadeSide,s.ackSeq(),s.ackOk(),shadow.queued,s.swing());
    }
    /** The way of the evasive this client predicted: the way faced, forward and side (DefenseFx draws it from the press). */
    static float[] evadeWay(){return new float[]{shadow.evadeYaw,shadow.evadeForward,shadow.evadeSide};}
    /** Whether this client's player is under way with an evasive it predicted (a barrage's hold lets go of them here at once). */
    public static boolean evadingHere(){var mc=MinecraftClient.getInstance();return mc.world!=null&&shadow.evading(now(mc));}
    /** For the capture tools and the checks: the prediction and what is on its way. */
    public static String describe(){
        var mc=MinecraftClient.getInstance();long now=mc.world==null?0:now(mc);
        return String.format(java.util.Locale.ROOT,"attack %d@%d dash %d evade %d (ready %d) guard %b pending %d drive %d acked %d undone %d adopted %d",
            shadow.attack,shadow.attackStart,shadow.dashStart,shadow.evadeStart,shadow.evadeReady,shadow.guarding,PREDICTION.waiting(),drive,PREDICTION.acked,PREDICTION.undone,PREDICTION.adopted)+(shadow.locked(now)?" locked":"")
            +(PREDICTION.last.isEmpty()?"":"; last: "+PREDICTION.last)+swingDescribe()+castDescribe();
    }
    /** (2.158.0) The character's basic attack's prediction, for the capture tools and the checks ("" if none). */
    private static String swingDescribe(){
        var k=swinging;if(k==null)return "";
        var m=k.machine;var p=k.prediction;
        return String.format(java.util.Locale.ROOT,"; %s %d@%d%s ready %d pending %d offset %d acked %d undone %d adopted %d",k.name,m.swing(),m.start(),m.queued()?" kept":"",m.ready(),
            p.waiting(),p.offset(),p.acked,p.undone,p.adopted)+(p.left>0?" left "+p.left:"")+(p.last.isEmpty()?"":"; swing last: "+p.last);
    }
    /** (2.159.0) The skills' predictions, for the capture tools and the checks: each with a press on its way or anything done. */
    public static String castDescribe(){
        var out=new StringBuilder();
        for(var c:CASTS)if(c.acked>0||c.waiting()>0)out.append(String.format(java.util.Locale.ROOT,"; %s pending %d offset %d acked %d undone %d adopted %d",c.name,c.waiting(),c.offset(),c.acked,c.undone,c.adopted))
            .append(c.last.isEmpty()?"":" ("+c.last+")");
        return out.toString();
    }
    /** (2.158.0) The character's basic attack this client predicts for its player now (null: bare hands, or none). */
    public static SwingClient.Kind swinging(){return swinging;}
}
