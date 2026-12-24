package dev.sangwoo.celestialfall.client;

import dev.sangwoo.celestialfall.LongCooldowns;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.combat.CutsceneGlow;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.Prediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.KagenoRules;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * (2.160.0) Kageno's skills as his user's client predicts them (on the combat engine: one engine.CastPrediction for each
 * of his keys, as Star Platinum's are). A key's press goes in the engine's input with its number and this client's time
 * (KagenoManager.SKILLS), and begins its skill here the frame the key goes down if this client judges it may (his,
 * free as far as it knows, ready again as the server last told it: a press right at a cooldown's end is left to the
 * server): drawn as the server's word of it would be (a cast of this client's own, StandClient.Cast, under an id of its
 * own, as KagenoSwingClient draws his sword's hits). The server's word of a cast it began ({@link #heard}) is the cast
 * drawn here that it is (its targets and aims taken, its clock, look and sounds kept: its later words and its stop go
 * to it, {@link #stopped}); one this client never drew is drawn from the server's word, as before; one drawn here that
 * the server refused or never began is taken back ({@link #undo}: its sound fading, its drawing gone).
 * <p>
 * T's key: its hold is the presser's. The key going down begins the hold there (KagenoRules.T_PRESS: nothing drawn);
 * let go before HOLD ticks it is T, drawn as it is let go and the word (SkillKeys.TAP) sent; held HOLD ticks on this
 * client's clock it is T held, drawn then and the word (SkillKeys.HOLD) sent; the server casts what this client said.
 * T held's dash goes where its slashes struck: this client judges where they strike as the server will (where they
 * stood as it saw them) until the server's word of whom they struck comes ({@link #judge}). H glows first: its glow
 * begins here as the key goes down (CutsceneFlash.predict), bound by the server's word of the glow (CutsceneFlash tells
 * {@link #glow}), and its cast (the cutscene) is drawn here as the glow ends, those within its reach as this client
 * sees them its struck until the server's word says. Q (the overdrive) is no cast: its status is drawn here
 * ({@link #status}). G (the Atomic) is drawn here as AtomicClient draws it ({@link #atomic}).
 */
public final class KagenoCastClient {
    private KagenoCastClient(){}
    /** As CastPrediction's window: how far before (this client's clock ahead) and after its press here the server may have begun a cast. */
    static final int EARLY=5,LATE=40;
    /** One prediction for each of his keys (indexed by SkillKeys' code). */
    private static final CastPrediction[] KEYS=new CastPrediction[SkillKeys.P+1];
    static{
        for(int code:new int[]{SkillKeys.E,SkillKeys.R,SkillKeys.T,SkillKeys.Y,SkillKeys.Q,SkillKeys.H,SkillKeys.G,SkillKeys.P}){
            final int k=code;
            KEYS[k]=EngineClient.register(new CastPrediction("kageno_"+SkillKeys.name(k).toLowerCase(java.util.Locale.ROOT),start->undo(k,start)));
        }
    }
    /** A skill drawn here ahead of the server's word. */
    static final class Drawn {
        /** Its key, its skill, its press's tick here; its id here (null until drawn: H's as its glow ends) and the server's (null until told); whether it is bound (Q: no id), taken back or let go. */
        final int key,skill;final long pressed;UUID here,server;boolean bound,gone;
        /** T held: how far up each slash got and the slashes judged here so far (until the server's word of whom they struck). */
        final double[] slashEnd={KagenoRules.RUSH_RANGE,KagenoRules.RUSH_RANGE,KagenoRules.RUSH_RANGE};int judged=-1;
        /** Q: the overdrive's status before it was drawn here (put back if it is taken back), and when its glow began here. */
        StandClient.Status before;long glowAt;
        Drawn(int key,int skill,long pressed){this.key=key;this.skill=skill;this.pressed=pressed;}
    }
    private static final List<Drawn> DRAWN=new ArrayList<>();
    /** The server's casts of the local player's lately heard, by the server's id: the cast drawn here it is (null: its own), when, which skill. */
    private record Heard(UUID here,long at,int skill){}
    private static final Map<UUID,Heard> HEARD=new HashMap<>();
    /** T's hold here: on, when its key went down (this client's world tick), whether it was decided, whether another press gave it up there, and how sure its going down was (NO, MAYBE: left to the server, SURE). */
    private static boolean holding,decided,killed;private static long downAt;private static int downSure;
    private static final int NO=0,MAYBE=1,SURE=2;
    /** When the last pose was drawn here (this client's world tick): P's own short cooldown runs from it. */
    private static long lastPose=Long.MIN_VALUE/2;

    /** Registers the predictions (as the client starts). */
    static void initialize(){}
    static void clear(){DRAWN.clear();HEARD.clear();holding=decided=killed=false;lastPose=Long.MIN_VALUE/2;}
    /** Whether the server takes the engine's input (his keys then go in it). */
    static boolean engine(){return EngineClient.canEngine();}

    // ───────────────────────────── his keys ─────────────────────────────

    /** A key of his pressed on the engine ({@code action}: KagenoRules.E, R, T_DOWN, Y, Q, H, G or POSE). */
    static void press(MinecraftClient mc,int action){
        if(mc.player==null||mc.world==null)return;
        switch(action){
            case KagenoRules.E->cast(mc,SkillKeys.E,KagenoRules.E);
            case KagenoRules.R->cast(mc,SkillKeys.R,KagenoRules.R);
            case KagenoRules.Y->cast(mc,SkillKeys.Y,KagenoRules.Y);
            case KagenoRules.T_DOWN->tDown(mc);
            case KagenoRules.Q->overdrive(mc);
            case KagenoRules.H->highest(mc);
            case KagenoRules.G->atomic(mc);
            case KagenoRules.POSE->pose(mc);
            default->{}
        }
    }
    /** E, R or Y: begun here at once if it may be. */
    private static void cast(MinecraftClient mc,int key,int skill){
        long now=mc.world.getTime();releasePose(mc);
        boolean free=free(mc);
        int did=KEYS[key].press(now,free&&none(key),ready(mc,skill));
        if(did==Prediction.STARTED)drawn(mc,key,skill,now,List.of());
        EngineClient.skill(KEYS[key],key,0,null,did);
        // (the server gives up T's hold for a skill's press it takes: KagenoManager.input)
        if(free)kill();
    }
    /** T's key down: its hold begins there (nothing drawn until it is decided). */
    private static void tDown(MinecraftClient mc){
        long now=mc.world.getTime();releasePose(mc);
        var pred=KEYS[SkillKeys.T];long ready=ready(mc,KagenoRules.T);
        downSure=!free(mc)?NO:ready==Long.MIN_VALUE||now>=pred.surelyBy(ready)?SURE:now>=pred.perhapsBy(ready)?MAYBE:NO;
        holding=true;decided=killed=false;downAt=now;
        EngineClient.skill(pred,SkillKeys.T,KagenoRules.T_PRESS,null,Prediction.NOTHING);
    }
    /** T's key let go: a tap, if the hold was not decided yet. */
    static void tUp(MinecraftClient mc){if(!holding)return;holding=false;if(!decided)decide(mc,false);}
    /** T's hold given up (its window left, its character gone): the server gives it up too. */
    static void tCancel(){if(!holding)return;holding=false;if(!decided)EngineClient.skillUp(KEYS[SkillKeys.T],SkillKeys.T);}
    /** Whether T's key is held here (its hold not yet given up). */
    static boolean holding(){return holding;}
    /** T's hold decided: held HOLD ticks (T held) or let go before (T), drawn here if its going down was sure and it may still be, and the word sent. */
    private static void decide(MinecraftClient mc,boolean held){
        decided=true;long now=mc.world.getTime();var pred=KEYS[SkillKeys.T];
        int skill=held?KagenoRules.RUSH:KagenoRules.T,did;
        boolean free=!killed&&free(mc)&&none(SkillKeys.T);
        if(downSure==SURE)did=pred.press(now,free,ready(mc,KagenoRules.T));
        else did=downSure==MAYBE&&free?CastPrediction.LEFT:Prediction.NOTHING;
        // the way it goes is the way he faces now: the turn goes to the server before the word
        look(mc);
        if(did==Prediction.STARTED)drawn(mc,SkillKeys.T,skill,now,List.of());
        EngineClient.skill(pred,SkillKeys.T,held?SkillKeys.HOLD:SkillKeys.TAP,null,did);
    }
    /** Another press the server takes gives T's hold up there (KagenoManager: a hit's press, or a skill's it may cast). */
    private static void kill(){if(holding&&!decided)killed=true;}
    /** The attack key pressed (his sword's hit, KagenoSwingClient): the pose let go and T's hold given up, as the server does. */
    static void attacking(MinecraftClient mc){releasePose(mc);kill();}
    /** Q: the overdrive drawn here at once if it may be (its status as the server's word of it will be). */
    private static void overdrive(MinecraftClient mc){
        long now=mc.world.getTime();var me=mc.player.getUuid();var pred=KEYS[SkillKeys.Q];var st=StandClient.STATES.get(me);
        long ready=st==null?0:Math.max(st.ready()[KagenoRules.Q],st.until());
        int did=pred.press(now,free(mc)&&none(SkillKeys.Q),ready<=0?Long.MIN_VALUE:ready);
        if(did==Prediction.STARTED){
            var d=new Drawn(SkillKeys.Q,KagenoRules.Q,now);d.before=st;d.glowAt=now;DRAWN.add(d);
            long[] r=st==null?new long[9]:st.ready().clone();r[KagenoRules.Q]=now+KagenoRules.DURATION[KagenoRules.Q]+KagenoRules.COOLDOWN[KagenoRules.Q];
            StandClient.STATES.put(me,new StandClient.Status(now+KagenoRules.DURATION[KagenoRules.Q],.05f,r,st==null?List.of():st.marks()));
            StandClient.OVERDRIVE.put(me,now);
        }
        EngineClient.skill(pred,SkillKeys.Q,0,null,did);
    }
    /** H: its glow begins here at once if it may (its cast drawn as the glow ends, tick). */
    private static void highest(MinecraftClient mc){
        long now=mc.world.getTime();releasePose(mc);var pred=KEYS[SkillKeys.H];
        boolean free=free(mc);
        int did=pred.press(now,free&&none(SkillKeys.H),ready(mc,KagenoRules.H));
        if(did==Prediction.STARTED){CutsceneFlash.predict(mc.player.getUuid());DRAWN.add(new Drawn(SkillKeys.H,KagenoRules.H,now));}
        EngineClient.skill(pred,SkillKeys.H,0,null,did);
        if(free)kill();
    }
    /** G: the Atomic drawn here at once if it may be (AtomicManager.cast's checks as this client knows them). */
    private static void atomic(MinecraftClient mc){
        long now=mc.world.getTime();releasePose(mc);var p=mc.player;var pred=KEYS[SkillKeys.G];
        boolean free=free(mc)&&p.isOnGround()&&!p.hasVehicle()&&!p.isSubmergedInWater()&&mc.world.isSkyVisible(p.getBlockPos().up(2))
            &&AtomicClient.CASTS.isEmpty()&&HeavenClient.CASTS.isEmpty()&&none(SkillKeys.G);
        int did;
        // (its cooldown unknown yet, the server's to judge)
        if(!LongCooldownsClient.known())did=free?CastPrediction.LEFT:Prediction.NOTHING;
        else{long ready=LongCooldownsClient.ready(LongCooldowns.Skill.ATOMIC);did=pred.press(now,free,ready<=0?Long.MIN_VALUE:ready);}
        if(did==Prediction.STARTED){var d=new Drawn(SkillKeys.G,KagenoRules.G,now);d.here=AtomicClient.predict(mc,now);DRAWN.add(d);}
        EngineClient.skill(pred,SkillKeys.G,0,null,did);
    }
    /** P: the pose let go if he is in it (the press is the server's toggle), else drawn here at once if it may be. */
    private static void pose(MinecraftClient mc){
        long now=mc.world.getTime();var pred=KEYS[SkillKeys.P];var on=poseOn(mc.player.getUuid());int did=Prediction.NOTHING;
        if(on!=null)StandClient.dropPose(on.id());
        else did=pred.press(now,free(mc)&&now>=lastPose+KagenoRules.COOLDOWN[KagenoRules.P]&&none(SkillKeys.P));
        if(did==Prediction.STARTED){lastPose=now;drawn(mc,SkillKeys.P,KagenoRules.P,now,List.of());}
        EngineClient.skill(pred,SkillKeys.P,0,null,did);
    }
    /** The pose let go by walking (the old POSE_CANCEL): the server lets it go as the release comes. */
    static void poseUp(){EngineClient.skillUp(KEYS[SkillKeys.P],SkillKeys.P);}
    /** Any press of his but Q and P lets the pose go there first (KagenoManager.input): here too, at once. */
    private static void releasePose(MinecraftClient mc){var on=poseOn(mc.player.getUuid());if(on!=null)StandClient.dropPose(on.id());}
    private static StandClient.Cast poseOn(UUID me){
        for(var c:StandClient.CASTS.values())if(c.caster().equals(me)&&c.skill()==KagenoRules.P&&c.age(0)<KagenoRules.DURATION[KagenoRules.P])return c;
        return null;
    }
    /**
     * Whether he may cast as far as this client knows (KagenoManager.input's checks): Kageno's, his keys going through
     * (nothing holding him), free of a guard, a dash or a blow, not riding or asleep, and no cast of his still holding
     * its keys (KagenoManager.busy: one heard runs here up to the way behind the server's, so a press near its end is
     * left to the server rather than drawn).
     */
    private static boolean free(MinecraftClient mc){
        var p=mc.player;
        if(!CombatClient.combatInput()||!EngineClient.free()||!StandManager.kageno(p)||p.hasVehicle()||p.isSleeping())return false;
        for(var c:StandClient.CASTS.values())if(c.caster().equals(p.getUuid())&&c.age(0)<KagenoRules.inputEnd(c.skill()))return false;
        return true;
    }
    /** When skill {@code skill} is ready again as the server last said (its tick; MIN_VALUE: ready). */
    private static long ready(MinecraftClient mc,int skill){
        var st=StandClient.STATES.get(mc.player.getUuid());if(st==null)return Long.MIN_VALUE;
        long r=st.ready()[skill==KagenoRules.RUSH?KagenoRules.T:skill];return r<=0?Long.MIN_VALUE:r;
    }
    /** Whether no cast of key {@code key} drawn here waits for the server's word of it (its cooldown comes with that word). */
    private static boolean none(int key){for(var d:DRAWN)if(d.key==key&&!d.gone&&!d.bound)return false;return true;}
    /** The turn to where he faces goes to the server before a word made outside a key's press (T's decision). */
    private static void look(MinecraftClient mc){
        var p=mc.player;p.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(p.getYaw(),p.getPitch(),p.isOnGround()));
    }
    /** A cast of {@code skill} drawn here now, the way he faces, with {@code targets}: its id here. */
    private static UUID drawn(MinecraftClient mc,int key,int skill,long now,List<StandClient.Target> targets){
        var d=new Drawn(key,skill,now);d.here=UUID.randomUUID();DRAWN.add(d);
        var p=mc.player;
        StandClient.acceptCast(new StandClient.Cast(d.here,p.getUuid(),mc.world.getRegistryKey().getValue(),skill,0,now,now,StandClient.ticks(),p.getPos(),MathHelper.wrapDegrees(p.getYaw()),targets));
        return d.here;
    }
    /** (2.238.0) Whether the cast with this id is one drawn here that the server has not told of yet (time erased before its word is not out of it: engine/TimeSkips). */
    static boolean waiting(UUID id){for(var d:DRAWN)if(id.equals(d.here)&&!d.bound)return true;return false;}
    /** (2.238.0) Time was erased out of the cast with this id (now {@code age} ticks in): T held's slashes of the time gone were never thrown. */
    static void skipped(UUID id,int age){for(var d:DRAWN)if(id.equals(d.here))d.judged=Math.max(d.judged,age);}
    /** Whether the cast with this id is one drawn here ahead of the server's word (its sound may fade, KagenoAudio). */
    static boolean predicted(UUID id){for(var d:DRAWN)if(id.equals(d.here))return true;return false;}

    // ───────────────────────────── each tick ─────────────────────────────

    /** Each tick before the player moves: T's hold decided as it reaches HOLD; H's cast drawn as its glow ends; T held's slashes judged here. */
    static void tick(MinecraftClient mc){
        if(mc.world==null||mc.player==null)return;long now=mc.world.getTime();
        if(holding&&(!StandManager.kageno(mc.player)||mc.currentScreen!=null||!mc.isWindowFocused()))tCancel();
        if(holding&&!decided&&KagenoRules.heldBy(downAt,now))decide(mc,true);
        for(var d:new ArrayList<>(DRAWN)){
            if(d.gone)continue;
            if(d.skill==KagenoRules.H&&d.here==null&&d.server==null&&d.bound&&now>=d.pressed+CutsceneGlow.TICKS){
                // the glow over here, and the server's begun (its word of the glow come: a cutscene is not begun here for a press
                // the server may still refuse, over a line slower than the glow): its cast (the cutscene) begins, its struck
                // those within its reach as this client sees them
                var p=mc.player;d.here=UUID.randomUUID();
                StandClient.acceptCast(new StandClient.Cast(d.here,p.getUuid(),mc.world.getRegistryKey().getValue(),KagenoRules.H,0,now,now,StandClient.ticks(),p.getPos(),MathHelper.wrapDegrees(p.getYaw()),
                    near(mc,KagenoRules.HIGHEST_RADIUS)));
            }
            if(d.skill==KagenoRules.RUSH&&d.here!=null)judge(mc,d);
        }
        // (the world clock stepping back as the server's word of the time sets it back is no sign of another time: CastPrediction.over)
        HEARD.values().removeIf(h->CastPrediction.over(now,h.at(),KagenoRules.DURATION[h.skill()]+60));
        DRAWN.removeIf(d->CastPrediction.over(now,d.pressed,KagenoRules.DURATION[d.skill]+CutsceneGlow.TICKS+60)||d.gone&&now-d.pressed>LATE);
    }
    /** Those within {@code radius} of him as this client sees them (KagenoManager.near's own rule): H's struck before the server's word of them. */
    private static List<StandClient.Target> near(MinecraftClient mc,double radius){
        var p=mc.player;var out=new ArrayList<StandClient.Target>();
        for(var e:mc.world.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(radius+1),e->fair(mc,e)&&!(e instanceof dev.sangwoo.celestialfall.stand.GoldTreeEntity)
            &&KagenoRules.inside(e.getPos().squaredDistanceTo(p.getPos()),radius)))out.add(new StandClient.Target(e.getUuid(),e.getId(),e.getPos()));
        return out;
    }
    private static boolean fair(MinecraftClient mc,LivingEntity e){
        return e!=mc.player&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q))
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity);
    }
    /**
     * T held drawn here: its slashes judged on this client's ticks as the server judges them on its own (KagenoRules.rushSweep,
     * whom each first reaches as this client sees them: where the server will judge them, Rewind), so its dash goes to
     * the first one struck before the server's word of it comes (a slash the guard takes ends there and holds no one; so
     * does one King Crimson's heavy blows knock away from its user, 2.241.0).
     */
    private static void judge(MinecraftClient mc,Drawn d){
        var c=StandClient.CASTS.get(d.here);if(c==null)return;
        int age=(int)c.age(0);
        for(int a=d.judged+1;a<=age;a++){
            if(!c.targets().isEmpty())break;
            if(a<KagenoRules.RUSH_SLASHES[0]||a>KagenoRules.RUSH_ARRIVE)continue;
            for(int i=0;i<KagenoRules.RUSH_SLASHES.length;i++){
                var sweep=KagenoRules.rushSweep(i,a,d.slashEnd[i]);if(sweep==null)continue;
                float yaw=dev.sangwoo.celestialfall.client.kageno.RushAim.slash(c,i,0);
                Vec3d f=Vec3d.fromPolar(0,yaw),right=new Vec3d(-f.z,0,f.x),mid=c.origin().add(f.multiply((sweep[0]+sweep[1])/2));double r=(sweep[1]-sweep[0])/2+4;
                LivingEntity first=null;double reach=0;
                for(var e:mc.world.getEntitiesByClass(LivingEntity.class,new Box(mid,mid).expand(r+1),e->fair(mc,e)&&KagenoRules.inside(e.getPos().squaredDistanceTo(mid),r))){
                    Vec3d o=e.getPos().subtract(c.origin());double fw=o.dotProduct(f);
                    if(KagenoRules.rushPath(fw,o.dotProduct(right),o.y,sweep[0]-.5,sweep[1]+.5)&&(first==null||fw<reach)){first=e;reach=fw;}
                }
                if(first==null)continue;
                d.slashEnd[i]=Math.max(1,reach);
                boolean harms=!(first instanceof PlayerEntity q&&(!mc.player.shouldDamagePlayer(q)||CombatClient.snapshot(q.getUuid()).guard()))
                    &&!dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.bats(first,mc.player);
                if(harms){
                    StandClient.acceptCast(new StandClient.Cast(c.id(),c.caster(),c.dimension(),c.skill(),c.combo(),c.start(),c.serverNow(),c.received(),c.origin(),c.yaw(),
                        List.of(new StandClient.Target(first.getUuid(),first.getId(),first.getPos())),c.aims()));
                    c=StandClient.CASTS.get(d.here);if(c==null)return;
                    break;
                }
            }
        }
        d.judged=Math.max(d.judged,age);
    }

    // ───────────────────────────── the server's word ─────────────────────────────

    /** The key a skill's cast comes from (-1: none of these). */
    private static int keyOf(int skill){
        return switch(skill){
            case KagenoRules.E->SkillKeys.E;case KagenoRules.R->SkillKeys.R;case KagenoRules.T,KagenoRules.RUSH->SkillKeys.T;case KagenoRules.Y->SkillKeys.Y;
            case KagenoRules.H->SkillKeys.H;case KagenoRules.P->SkillKeys.P;default->-1;
        };
    }
    /**
     * The server's word of a cast (as it came): for the local player's own skills (not his sword's hits:
     * KagenoSwingClient's), the cast drawn here that it is (the server's id known for it from now on), or the server's
     * own to draw (one this client never drew, taken up), or none. Anything else as it came.
     */
    static StandClient.Cast heard(MinecraftClient mc,StandClient.Cast c){
        if(c==null||c.skill()==KagenoRules.M1||mc.player==null||mc.world==null||!mc.player.getUuid().equals(c.caster())||!engine())return c;
        int key=keyOf(c.skill());if(key<0)return c;
        long now=mc.world.getTime();
        var h=HEARD.get(c.id());
        if(h!=null)return h.here()==null?c:as(c,h.here());
        Drawn bound=null;
        if(c.skill()==KagenoRules.H){
            // (its prediction bound by the word of its glow, glow: the H drawn here whose press began the glow it ends)
            long press=c.start()-CutsceneGlow.TICKS;
            for(var d:DRAWN)if(d.skill==KagenoRules.H&&!d.gone&&d.server==null&&press>=d.pressed-EARLY&&press-d.pressed<=LATE){bound=d;break;}
        }else{
            long here=KEYS[key].began(c.start(),now);
            if(here==CastPrediction.NONE)KEYS[key].took(c.start(),now);
            else for(var d:DRAWN)if(d.key==key&&d.pressed==here&&!d.gone&&d.server==null){bound=d;break;}
        }
        // (T drawn here, T held there, or the other way: not this one)
        if(bound!=null&&bound.skill!=c.skill()){bound.gone=true;remove(mc,bound);bound=null;}
        if(bound==null||bound.here==null){
            if(bound!=null){bound.server=c.id();bound.bound=true;}
            HEARD.put(c.id(),new Heard(null,now,c.skill()));
            return c;
        }
        bound.server=c.id();bound.bound=true;
        HEARD.put(c.id(),new Heard(bound.here,now,c.skill()));
        return as(c,bound.here);
    }
    /** The server's word of a cast as the cast drawn here with id {@code here} (its targets and aims: T held's struck drawn here until the server has one). */
    private static StandClient.Cast as(StandClient.Cast c,UUID here){
        var targets=c.targets();
        if(c.skill()==KagenoRules.RUSH&&targets.isEmpty()){var old=StandClient.CASTS.get(here);if(old!=null)targets=old.targets();}
        return new StandClient.Cast(here,c.caster(),c.dimension(),c.skill(),c.combo(),c.start(),c.serverNow(),c.received(),c.origin(),c.yaw(),targets,c.aims());
    }
    /** The server stopped a cast (its id there): the id of the cast here it is. */
    static UUID stopped(UUID id){var h=HEARD.get(id);return h==null||h.here()==null?id:h.here();}
    /**
     * The server's word of the local player's glow for H (CutsceneFlash): it began (the H drawn here is the server's: its
     * press bound), or it was cut short (the H drawn here, or its cast to come, taken back).
     */
    static void glow(MinecraftClient mc,int event){
        if(!engine()||mc.world==null)return;long now=mc.world.getTime();
        if(event==CutsceneGlow.BEGIN){
            // (the server's glow began as this word was sent: its tick is this client's now, the world clock behind by the way here)
            long here=KEYS[SkillKeys.H].began(now,now);
            if(here==CastPrediction.NONE)KEYS[SkillKeys.H].took(now,now);
            else for(var d:DRAWN)if(d.skill==KagenoRules.H&&d.pressed==here&&!d.gone)d.bound=true;
            return;
        }
        if(event==CutsceneGlow.CUT)for(var d:DRAWN)if(d.skill==KagenoRules.H&&!d.gone&&d.server==null){d.gone=true;remove(mc,d);}
    }
    /**
     * The server's word of the local player's status ({@code st}; {@code old} the one held here): the overdrive drawn here
     * is the one it begins (bound), or one this client never drew is taken up; a word from before the server took the
     * press drawn here leaves it standing. The status to hold.
     */
    static StandClient.Status status(MinecraftClient mc,UUID id,StandClient.Status old,StandClient.Status st){
        if(mc.player==null||mc.world==null||!id.equals(mc.player.getUuid())||!engine())return st;
        long now=mc.world.getTime();
        Drawn q=null;for(var d:DRAWN)if(d.skill==KagenoRules.Q&&!d.gone&&!d.bound)q=d;
        int length=KagenoRules.DURATION[KagenoRules.Q];
        if(st.until()-now>=length-15&&(q!=null||old==null||old.until()<=now)){
            long start=st.until()-length,here=KEYS[SkillKeys.Q].began(start,now);
            if(here==CastPrediction.NONE)KEYS[SkillKeys.Q].took(start,now);
            else for(var d:DRAWN)if(d.skill==KagenoRules.Q&&d.pressed==here&&!d.gone)d.bound=true;
            return st;
        }
        if(q==null||old==null)return st;
        long[] r=st.ready().clone();r[KagenoRules.Q]=old.ready()[KagenoRules.Q];
        return new StandClient.Status(old.until(),old.boost(),r,st.marks());
    }
    /** The server's word of the local player's Atomic (its id, its start, its radius): the one drawn here answers to its id; false if none was (drawn from the word). */
    static boolean atomic(MinecraftClient mc,UUID server,long start,double radius){
        if(!engine()||mc.world==null)return false;long now=mc.world.getTime();
        long here=KEYS[SkillKeys.G].began(start,now);
        if(here==CastPrediction.NONE){KEYS[SkillKeys.G].took(start,now);return false;}
        for(var d:DRAWN)if(d.skill==KagenoRules.G&&d.pressed==here&&!d.gone&&d.here!=null){d.server=server;d.bound=true;return AtomicClient.bind(d.here,server,radius);}
        return false;
    }

    // ───────────────────────────── taken back ─────────────────────────────

    /** A cast of key {@code key} drawn here whose press was at {@code start} that the server refused or never began: taken back. */
    private static void undo(int key,long start){
        var mc=MinecraftClient.getInstance();
        for(var d:DRAWN)if(d.key==key&&d.pressed==start&&!d.gone&&d.server==null){d.gone=true;remove(mc,d);}
    }
    private static void remove(MinecraftClient mc,Drawn d){
        if(mc.player==null)return;var me=mc.player.getUuid();
        switch(d.skill){
            case KagenoRules.H->CutsceneFlash.unpredict(me);
            case KagenoRules.G->{if(d.here!=null)AtomicClient.unpredict(mc,d.here);return;}
            case KagenoRules.Q->{
                // its glow and its status as before (what else the server said since stands)
                StandClient.OVERDRIVE.remove(me,d.glowAt);
                var now=StandClient.STATES.get(me);
                if(now!=null){
                    long[] r=now.ready().clone();r[KagenoRules.Q]=d.before==null?0:d.before.ready()[KagenoRules.Q];
                    StandClient.STATES.put(me,new StandClient.Status(d.before==null?0:d.before.until(),d.before==null?0:d.before.boost(),r,now.marks()));
                }
                return;
            }
            default->{}
        }
        if(d.here!=null){StandClient.CASTS.remove(d.here);KagenoAudio.fade(d.here);}
    }
    /** For the checks: T's hold here and the casts drawn here waiting for the server's word ("" if none). */
    public static String describe(){
        var out=new StringBuilder();
        if(holding)out.append(String.format(java.util.Locale.ROOT,"; kageno T held since %d%s%s",downAt,decided?" decided":"",killed?" given up":""));
        int waiting=0;for(var d:DRAWN)if(!d.gone&&!d.bound)waiting++;
        if(waiting>0)out.append("; kageno drawn ahead ").append(waiting);
        return out.toString();
    }
}
