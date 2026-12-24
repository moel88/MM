package dev.sangwoo.celestialfall.client;

import dev.sangwoo.celestialfall.combat.*;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public final class CombatClient {
    /**
     * A player's combat state as the server last told it. Since 2.60.0 also when their guard last broke and their
     * incapacitation (until when and since when: Star Platinum's Star Finger), since 2.68.0 until when a basic attack's
     * blow staggers them (Stagger).
     */
    public record Snapshot(int serial,int attack,long attackStart,boolean guard,float pressure,long brokenUntil,long dashStart,long dashReady,float forward,float side,long combatUntil,
                           long brokenAt,long disabledUntil,long disabledAt,long staggerUntil,long sealedUntil,
                           long guardUpAt,long perfectAt,long evadeStart,long evadeReady,float evadeForward,float evadeSide,int ackSeq,boolean ackOk,boolean queued,
                           dev.sangwoo.celestialfall.engine.Swings.Told swing) {
        /** As before 2.60.0: the guard broken for BREAK_TICKS, never incapacitated. */
        public Snapshot(int serial,int attack,long attackStart,boolean guard,float pressure,long brokenUntil,long dashStart,long dashReady,float forward,float side,long combatUntil){
            this(serial,attack,attackStart,guard,pressure,brokenUntil,dashStart,dashReady,forward,side,combatUntil,brokenUntil-CombatState.BREAK_TICKS,0,-1000,0,0);
        }
        /** As before 2.157.0: no perfect guard or evasive, no input answered. */
        public Snapshot(int serial,int attack,long attackStart,boolean guard,float pressure,long brokenUntil,long dashStart,long dashReady,float forward,float side,long combatUntil,
                        long brokenAt,long disabledUntil,long disabledAt,long staggerUntil,long sealedUntil){
            this(serial,attack,attackStart,guard,pressure,brokenUntil,dashStart,dashReady,forward,side,combatUntil,brokenAt,disabledUntil,disabledAt,staggerUntil,sealedUntil,-1000,-1000,-1000,0,-1,0,-1,false,false,
                dev.sangwoo.celestialfall.engine.Swings.Told.NONE);
        }
        /** (2.157.0) Under way with the evasive's dash (Defense). */
        public boolean evading(double now){return now>=evadeStart&&now<evadeStart+dev.sangwoo.celestialfall.engine.Defense.EVADE_TICKS;}
        public float evadeAge(double now){return (float)(now-evadeStart);}
        /** (2.134.0) Glitched by X Chara's great X slash: no guard can be raised. */
        public boolean sealed(double now){return now<sealedUntil;}
        public boolean broken(double now){return now<brokenUntil;}
        /** Incapacitated (2.60.0): no skill, attack, dash or guard. */
        public boolean disabled(double now){return now<disabledUntil;}
        /** Staggered by a basic attack's blow (2.68.0): a moment as incapacitated, without the dazed look. */
        public boolean staggered(double now){return now<staggerUntil;}
        /** Able to do nothing but walk: incapacitated, staggered, or the guard broken (2.60.0: "가드 브레이커 개념이 2초 무력화"). */
        public boolean locked(double now){return broken(now)||disabled(now)||staggered(now);}
        public float attackAge(double now){return (float)(now-attackStart);}
        public float dashAge(double now){return (float)(now-dashStart);}
    }
    public static final Snapshot EMPTY=new Snapshot(0,0,-1000,false,0,0,-1000,0,1,0,0,-1000,0,-1000,0,0,-1000,-1000,-1000,0,-1,0,-1,false,false,dev.sangwoo.celestialfall.engine.Swings.Told.NONE);
    private static final Map<UUID,Snapshot> STATES=new HashMap<>();
    private static final Map<UUID,Movement> MOVEMENT=new HashMap<>();
    private static final class Movement {
        double x,y,z;float phase,previousPhase,amount,previousAmount,forward,side,sprint,combat,guard,previousGuard;
        /** (2.105.0) How fast the body goes over the ground, in the air too (0 still, 1 at walking pace or faster): Lee So-sang's stance at rest eases out with it. */
        float travel,previousTravel;
        boolean ready,grounded=true;float smoothPressure;
        /** Vertical speed (blocks per tick), how airborne the body looks (0..1), the fastest fall since leaving the ground. */
        float vy,previousVy,air,previousAir,fall;
        /** World tick of the last landing and how hard it was (0..1). */
        long landAt=-1000;float landPower;
    }
    private static KeyBinding DASH,GUARD;
    private static final DashInput DASH_INPUT=new DashInput();
    private static boolean guardHeld;
    private static int ticks,lastPunch=-100;
    private static Object world;
    private CombatClient() {}
    /** (2.240.0) The keys of the guard and the dash (CrimsonDelay tells what they will do). */
    public static KeyBinding guardKey(){return GUARD;}
    public static KeyBinding dashKey(){return DASH;}
    public static void initialize() {
        HitStunClient.initialize();
        BotandCamera.initialize();
        DASH=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.botand.dash",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_C,"category.botand"));
        GUARD=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.botand.guard",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_F,"category.botand"));
        ClientPlayNetworking.registerGlobalReceiver(CombatManager.STATE,(mc,handler,b,response)->{
            UUID id=b.readUuid();var dimension=b.readIdentifier();
            int serial=b.readInt(),attack=b.readUnsignedByte();long attackStart=b.readLong();boolean guard=b.readBoolean();float pressure=b.readFloat();
            long brokenUntil=b.readLong(),dashStart=b.readLong(),dashReady=b.readLong();float forward=b.readFloat(),side=b.readFloat();long combatUntil=b.readLong();
            // 2.60.0: when the guard broke and the incapacitation (a server before it sends none)
            boolean more=b.readableBytes()>=24;
            long brokenAt=more?b.readLong():brokenUntil-CombatState.BREAK_TICKS,disabledUntil=more?b.readLong():0,disabledAt=more?b.readLong():-1000;
            // 2.68.0: the stagger of a basic attack's blow (a server before it sends none)
            long staggerUntil=b.readableBytes()>=8?b.readLong():0;
            // 2.134.0: until when they are glitched and can raise no guard (a server before it sends none)
            long sealedUntil=b.readableBytes()>=8?b.readLong():0;
            // 2.157.0: the engine's: the guard's going up and its perfect window, the evasive, the last input answered
            boolean engine=b.readableBytes()>=8*4+4*2+4+1;
            long guardUpAt=engine?b.readLong():-1000,perfectAt=engine?b.readLong():-1000,evadeStart=engine?b.readLong():-1000,evadeReady=engine?b.readLong():0;
            float evadeForward=engine?b.readFloat():-1,evadeSide=engine?b.readFloat():0;int ackSeq=engine?b.readInt():-1;boolean ackOk=engine&&b.readBoolean();
            // whether a press is kept for the next punch (the client's prediction holds its punches to the server's: engine.Prediction)
            boolean queued=engine&&b.readableBytes()>=1&&b.readBoolean();
            // 2.158.0: (its own player's) the character's basic attack as the server has it: the swing it is on, when it began, a press kept, its rest (engine.Swings)
            var swing=dev.sangwoo.celestialfall.engine.Swings.Told.NONE;
            if(engine&&b.readableBytes()>=1+8+1+8){int number=b.readUnsignedByte();long start=b.readLong();boolean kept=b.readBoolean();long ready=b.readLong();swing=new dev.sangwoo.celestialfall.engine.Swings.Told(number,start,kept,ready);}
            Snapshot s=new Snapshot(serial,attack,attackStart,guard,pressure,brokenUntil,dashStart,dashReady,forward,side,combatUntil,brokenAt,disabledUntil,disabledAt,staggerUntil,sealedUntil,
                guardUpAt,perfectAt,evadeStart,evadeReady,evadeForward,evadeSide,ackSeq,ackOk,queued,swing);
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                var was=STATES.put(id,s);
                if(s.attack()>0&&s.attack()<=4&&(was==null||was.attackStart()!=s.attackStart()))begun(id,s);
                // (2.157.0) its own player's: the prediction checks itself against it
                if(mc.player!=null&&mc.player.getUuid().equals(id))dev.sangwoo.celestialfall.client.engine.EngineClient.server(s);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(CombatClient::tick);
        // (2.157.0) the prediction's own turns and the dash or evasive it runs, before the player moves
        ClientTickEvents.START_CLIENT_TICK.register(dev.sangwoo.celestialfall.client.engine.EngineClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->clear());
        HudRenderCallback.EVENT.register(CombatClient::hud);
    }
    /** (2.238.0) How far on time erased has taken the motion of someone's bare punch, the one that began (as drawn here) at {@code start}. */
    private record Ahead(long start,int ticks){}
    private static final Map<UUID,Ahead> AHEAD=new HashMap<>();
    /**
     * A bare punch the server tells of; (2.238.0) time can be erased out of its motion (King Crimson's clone struck:
     * engine.TimeSkips), drawn here from the server's word or, its own player's, as predicted: that one if it is the same
     * punch (one pressed since began after the time erased). The motion alone: the next punch begins when it would have.
     */
    private static void begun(UUID id,Snapshot punch){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.motion(id,CombatState.DURATION[punch.attack()],()->{
            var mc=MinecraftClient.getInstance();var told=STATES.get(id);
            if(mc.world==null||told==null||told.attack()==0||told.attackStart()!=punch.attackStart())return -1;
            var drawn=snapshot(id);
            // (told, so begun on the server: the world's clock here may run a few ticks behind it, and has it still to come)
            return drawn.attack()==told.attack()?(long)Math.max(0,attackAge(id,drawn,mc.world.getTime())):-1;
        },n->AHEAD.put(id,new Ahead(snapshot(id).attackStart(),n)));
    }
    /** How far into its motion a player's bare punch is (ticks). */
    private static float attackAge(UUID id,Snapshot s,double now){
        var a=AHEAD.get(id);
        return s.attackAge(now)+(a!=null&&a.start==s.attackStart()?a.ticks:0);
    }
    public static void clear(){STATES.clear();MOVEMENT.clear();AHEAD.clear();DASH_INPUT.clear();guardHeld=false;world=null;PoseBlend.clear();dev.sangwoo.celestialfall.client.engine.EngineClient.clear();}
    public static void dashKey(long window,int key,int scanCode,int action) {
        var mc=MinecraftClient.getInstance();
        if(DASH==null||window!=mc.getWindow().getHandle()||!DASH.matchesKey(key,scanCode))return;
        if(action==GLFW.GLFW_PRESS||action==GLFW.GLFW_RELEASE)
            DASH_INPUT.key(action==GLFW.GLFW_PRESS,dashInput());
    }
    /**
     * The server's last word of this player's combat state. (2.157.0) This client's own player's is its prediction of
     * what they do themselves over the server's (EngineClient.merged): their punch, guard, dash and evasive from the
     * frame they press.
     */
    /** (2.157.0) The combat state as the server last told it, without this client's prediction (CombatClient.snapshot has it for the player's own). */
    public static Snapshot told(UUID id){return STATES.getOrDefault(id,EMPTY);}
    public static Snapshot snapshot(UUID id){
        var s=STATES.getOrDefault(id,EMPTY);
        var mc=MinecraftClient.getInstance();
        return mc.player!=null&&mc.player.getUuid().equals(id)&&MapClient.enabled()?dev.sangwoo.celestialfall.client.engine.EngineClient.merged(s):s;
    }
    /** The server's guard or guard-break slowdown is on this player's speed (it arrives and leaves a tick or two after the guard flag). */
    public static boolean slowed(net.minecraft.entity.player.PlayerEntity p){
        var speed=p.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
        return speed!=null&&speed.getModifier(CombatManager.SLOW)!=null;
    }
    public static boolean connected(){return MapClient.enabled()&&ClientPlayNetworking.canSend(CombatManager.INPUT);}
    /** Nothing but walking goes through (and, dead and waiting to come back, DeathView, 2.107.0, not even that: only the view moves). */
    public static boolean actionLocked(){var mc=MinecraftClient.getInstance();return MapClient.enabled()&&(DeathView.active()||CutsceneFlash.localGlowing()||StandClient.locked()||dev.sangwoo.celestialfall.client.stand.StandRush.localRushing()||dev.sangwoo.celestialfall.client.stand.StandInhale.localInhaling()||dev.sangwoo.celestialfall.client.stand.GoldHeal.localSelfing()||dev.sangwoo.celestialfall.client.stand.StoneBody.localSewing()||dev.sangwoo.celestialfall.client.stand.GoldTree.localHolding()||dev.sangwoo.celestialfall.client.stand.StandInhale.localHeld()||dev.sangwoo.celestialfall.client.stand.DiamondPunch.localHeld()||dev.sangwoo.celestialfall.client.stand.DiamondBreak.localHolding()||dev.sangwoo.celestialfall.client.stand.DiamondBreak.localLifted()||dev.sangwoo.celestialfall.client.stand.StoneLasso.localHolding()||dev.sangwoo.celestialfall.client.stand.StoneLasso.localHeld()||dev.sangwoo.celestialfall.client.stand.CrimsonErase.localErasing()||dev.sangwoo.celestialfall.client.stand.CrimsonErase.localHeld()||HitStunClient.localStunned()||mc.player!=null&&mc.world!=null&&snapshot(mc.player.getUuid()).locked(mc.world.getTime()));}
    /** The articulated rig drives this player (on the ground and in a jump or fall; not for sneaking, swimming, gliding, sleeping or riding). */
    public static boolean animate(AbstractClientPlayerEntity p) {
        return MapClient.enabled()&&p.isAlive()&&!p.isSpectator()&&!p.isSneaking()&&!p.isInSneakingPose()&&!p.isSwimming()&&!p.isFallFlying()&&!p.isSleeping()&&!p.hasVehicle()
            &&(p.isOnGround()||!p.isClimbing()&&!p.isTouchingWater())&&AtomicClient.actor(p.getUuid())==null&&HeavenClient.actor(p.getUuid())==null
            // (2.110.0) one in their vanilla mode moves as Minecraft's body (VanillaMode, as their server tells)
            &&!dev.sangwoo.celestialfall.map.VanillaMode.on(p);
    }
    public static boolean combatInput() {
        if(dev.sangwoo.celestialfall.client.integration.CinematicsBridge.active())return false;
        var mc=MinecraftClient.getInstance();return mc.player!=null&&mc.world!=null&&connected()&&mc.currentScreen==null&&!CinematicDirector.isActive()&&!actionLocked()&&mc.player.isAlive()&&!mc.player.isSpectator();
    }
    /**
     * Whether the dash key goes through now (2.157.0): as every combat key, or, held by a combo or a blow, as the evasive
     * (EngineClient.evades: not in a cutscene or dead, the rest the server checks).
     */
    public static boolean dashInput() {
        if(combatInput())return true;
        if(dev.sangwoo.celestialfall.client.integration.CinematicsBridge.active())return false;
        var mc=MinecraftClient.getInstance();
        return mc.player!=null&&mc.world!=null&&connected()&&mc.currentScreen==null&&!CinematicDirector.isActive()&&mc.player.isAlive()&&!mc.player.isSpectator()
            &&!DeathView.active()&&dev.sangwoo.celestialfall.client.engine.EngineClient.evades()
            // (2.180.0) not while Crazy Diamond's beatdown cutscene has them, though its rock is closed round them before it
            // ends (the server lets none out of a cutscene: CombatManager.evadeValid); out of the rock once it has ended
            &&dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.running(mc.player)==null
            // (2.212.0) nor while Stone Free's has them (sewn to the wall as it ends)
            &&dev.sangwoo.celestialfall.client.stand.StoneBeatdown.running(mc.player)==null
            // (2.235.0) nor on King Crimson's arm (a grab: the server lets none evade off it)
            &&!dev.sangwoo.celestialfall.client.stand.CrimsonErase.localHeld()
            // (2.242.0) nor in the second after King Crimson's T has failed them (the user's words: "가드 대시도 안되게")
            &&!dev.sangwoo.celestialfall.client.stand.CrimsonCounter.localFailing();
    }
    public static boolean punch() {
        var mc=MinecraftClient.getInstance();
        if(!combatInput()||!CombatManager.bare(mc.player))return false;
        // (2.236.0: in the time King Crimson erased nothing is mined, nor is what they look at in their fists' way)
        if(!dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway()&&!HitStunClient.aimCapturedTarget()&&mc.crosshairTarget!=null&&mc.crosshairTarget.getType()==HitResult.Type.BLOCK)return false;
        if(ticks-lastPunch>=3) {
            BotandCamera.aim();
            // Rotation is sent before the custom attack so its contact uses the same aim.
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
            // (2.240.0) into the back of one King Crimson's Epitaph has caught, it is the stand's
            if(dev.sangwoo.celestialfall.client.stand.CrimsonErase.strike()){lastPunch=ticks;return true;}
            // (2.157.0) the punch starts here at once and goes to the server with its number (EngineClient)
            dev.sangwoo.celestialfall.client.engine.EngineClient.attack();lastPunch=ticks;
        }
        return true;
    }
    private static void tick(MinecraftClient mc) {
        if(!MapClient.enabled()){clear();return;}
        if(world!=mc.world){clear();world=mc.world;}
        ticks++;
        // (2.236.0: no guard in the time King Crimson erased: there is nothing to guard from, and it is not their body there)
        boolean pressed=combatInput()&&GUARD.isPressed()&&!dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway();
        // (2.157.0) the guard goes up here at once (EngineClient); sent as it changes and every few ticks while held, as before
        boolean sendGuard=pressed!=guardHeld||pressed&&ticks%5==0;
        if(sendGuard&&pressed){BotandCamera.aim();sendLook();}
        if(connected())dev.sangwoo.celestialfall.client.engine.EngineClient.guard(pressed,sendGuard);
        guardHeld=pressed;
        boolean dashQueued=false;while(DASH.wasPressed())dashQueued=true;
        // (2.157.0: held by a combo or a blow, the dash key is the evasive, dashInput)
        if(DASH_INPUT.consume(DASH.isPressed(),dashQueued,dashInput()&&!mc.isPaused())) {
            if(BotandCamera.controls()) {
                BotandCamera.faceCamera();sendLook();
                dev.sangwoo.celestialfall.client.engine.EngineClient.dash((mc.options.forwardKey.isPressed()?1:0)-(mc.options.backKey.isPressed()?1:0),(mc.options.leftKey.isPressed()?1:0)-(mc.options.rightKey.isPressed()?1:0));
            } else dev.sangwoo.celestialfall.client.engine.EngineClient.dash((int)Math.signum(mc.player.input.movementForward),(int)Math.signum(mc.player.input.movementSideways));
        }
        if(combatInput()&&mc.options.attackKey.isPressed()&&ticks-lastPunch>=4)punch();
        if(mc.isPaused())return;
        long now=mc.world.getTime();Set<UUID> alive=new HashSet<>();
        for(var p:mc.world.getPlayers()) {
            alive.add(p.getUuid());
            // stopped in Star Platinum's time stop (2.67.0): its stride, its landing and its guard's ease stay where they
            // were, to go on as time moves again (the body holds its pose meanwhile, MotionPlayerModel)
            if(dev.sangwoo.celestialfall.client.stand.StandTimeStop.stopped(p))continue;
            stride(p,now);
        }
        alive.addAll(DOUBLES.keySet());
        if(ticks%100==0){MOVEMENT.keySet().retainAll(alive);STATES.keySet().retainAll(alive);AHEAD.keySet().retainAll(alive);}
    }
    /** One tick of how a body goes: its stride, its landings, its fists up. */
    private static void stride(AbstractClientPlayerEntity p,long now){
        Movement m=MOVEMENT.computeIfAbsent(p.getUuid(),id->new Movement());
        double dx=m.ready?p.getX()-m.x:0,dz=m.ready?p.getZ()-m.z:0,dy=m.ready?p.getY()-m.y:0;
        m.x=p.getX();m.y=p.getY();m.z=p.getZ();m.ready=true;
        // Airborne look and landings: a landing after a real fall dips the body, harder for a faster fall.
        boolean ground=p.isOnGround();
        m.previousVy=m.vy;m.vy=Math.abs(dy)>3?0:(float)dy;m.previousAir=m.air;m.air=approach(m.air,ground?0:1,.5f);
        if(!ground)m.fall=Math.min(m.fall,m.vy);
        else{if(!m.grounded&&m.fall<-.3f){m.landAt=now;m.landPower=Math.min(1,.35f+(-m.fall-.3f)/.6f);}m.fall=0;}
        m.grounded=ground;
        double distance=Math.hypot(dx,dz);if(distance>1.5)distance=0;
        double yaw=Math.toRadians(p.getYaw()),f=-Math.sin(yaw)*dx+Math.cos(yaw)*dz,side=Math.cos(yaw)*dx+Math.sin(yaw)*dz;
        m.previousPhase=m.phase;m.previousAmount=m.amount;m.previousGuard=m.guard;m.previousTravel=m.travel;
        float speed=(float)Math.min(1,distance/.2);
        m.amount=approach(m.amount,p.isOnGround()?speed:0,.35f);
        m.travel=approach(m.travel,speed,.35f);
        if(distance>.005) {m.forward=approach(m.forward,(float)(f/Math.max(distance,.001)),.35f);m.side=approach(m.side,(float)(side/Math.max(distance,.001)),.35f);}
        m.sprint=approach(m.sprint,p.isSprinting()?1:0,.25f);
        if(p.isOnGround())m.phase+=(float)(distance/(1.7+.6*m.sprint)*Math.PI*2);
        Snapshot s=snapshot(p.getUuid());m.combat=approach(m.combat,now<s.combatUntil?1:0,.18f);m.guard=approach(m.guard,s.guard?1:0,.45f);
        m.smoothPressure=approach(m.smoothPressure,s.pressure,.25f);
        // (2.142.0) the body faces the way the player does, whichever way they walk (Roblox's characters: no head
        // turning on a body left behind, no body turned the way it sidesteps): the legs step sideways and back
        // (MotionClips.locomotion's forward and side are by this same yaw). 2.141.0 and before eased it 40% a tick
        // toward that and left Minecraft turning it toward the way walked, so a sidestep stood about 45° round.
        if(animate(p))p.bodyYaw=p.getYaw();
    }

    // ───────────────────────────── a body of someone's that is not in the world ─────────────────────────────

    /** (2.239.0) The doubles King Crimson's Epitaph shows a second ahead (client.stand.CrimsonGhost), by an id of their own: they walk and strike as the bodies they are of do. */
    private static final Map<UUID,UUID> DOUBLES=new HashMap<>();
    /** Whom {@code id}'s body is the double of (null: it is their own). */
    public static UUID doubleOf(UUID id){return DOUBLES.get(id);}
    /** A double of {@code of}'s body: it goes on from the stride that body is in. */
    public static void doubled(UUID id,UUID of){
        DOUBLES.put(id,of);var m=MOVEMENT.get(of);if(m==null)return;
        var n=new Movement();n.phase=m.phase;n.previousPhase=m.previousPhase;n.amount=m.amount;n.previousAmount=m.previousAmount;n.forward=m.forward;n.side=m.side;n.sprint=m.sprint;n.combat=m.combat;
        n.travel=m.travel;n.previousTravel=m.previousTravel;n.grounded=m.grounded;n.air=m.air;n.previousAir=m.previousAir;
        MOVEMENT.put(id,n);
    }
    /** A tick of a double's, its fists up; (2.240.0) whether its guard is, and the world's tick its last dash began with its way (EngineNet.DASH's). */
    public static void doubled(AbstractClientPlayerEntity p,boolean guard,long dash,int forward,int side){
        var s=STATES.getOrDefault(p.getUuid(),EMPTY);long now=p.getWorld().getTime();float l=(float)Math.hypot(forward,side);
        STATES.put(p.getUuid(),new Snapshot(0,s.attack,s.attackStart,guard,0,0,dash,0,l<.1f?1:forward/l,l<.1f?0:side/l,now+40));
        stride(p,now);
    }
    /** The bare punch a double throws: which, and the world's tick it began (0: none). */
    public static void doubled(UUID id,int attack,long start){
        var s=STATES.getOrDefault(id,EMPTY);STATES.put(id,new Snapshot(0,attack,start,s.guard,0,0,s.dashStart,0,s.forward,s.side,s.combatUntil));
    }
    public static void undoubled(UUID id){DOUBLES.remove(id);MOVEMENT.remove(id);STATES.remove(id);PoseBlend.forget(id);}
    private static float approach(float a,float b,float step){return MathHelper.lerp(step,a,b);}
    /** How much a player is walking (0 still, 1 at walking pace or faster), eased over a few ticks like the walk cycle's stride. */
    public static float moving(UUID id,float delta){Movement m=MOVEMENT.get(id);return m==null?0:MathHelper.lerp(delta,m.previousAmount,m.amount);}
    /**
     * How fast a player goes over the ground now (0 still, 1 at walking pace or faster), eased as {@link #moving} is but
     * not dropping to nothing in the air (2.105.0): Lee So-sang's stance at rest stays through a jump on the spot and
     * does not come back in the middle of a running jump.
     */
    public static float travel(UUID id,float delta){Movement m=MOVEMENT.get(id);return m==null?0:MathHelper.lerp(delta,m.previousTravel,m.travel);}
    private static void sendLook(){var mc=MinecraftClient.getInstance();mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));}
    /** Which part of the articulated motion plays now (a new value for every hit, dash and punch), so the model can crossfade between them. */
    public static Object state(AbstractClientPlayerEntity p,float delta) {
        Snapshot s=snapshot(p.getUuid());double now=p.getWorld().getTime()+delta;
        var reaction=HitStunClient.reaction(p);
        // (2.170.1) in Crazy Diamond's rush one flinch through it all (its fists jolt it as each lands), not a new one at each of its blows
        if(reaction!=null&&dev.sangwoo.celestialfall.client.stand.DiamondRushHits.pummeled(p))return "rushed";
        if(reaction!=null)return "hit"+reaction.hitAt();
        if(s.broken(now))return "broken";
        // (2.124.0: one held by X Chara's jab stands as they are under its X, not dazed)
        // (2.180.0) nor one held in Crazy Diamond's rock: the rock is their state, their limbs its own (DiamondBeatdown.encasedPose)
        if(s.disabled(now)&&!dev.sangwoo.celestialfall.client.xchara.CorruptionJab.marked(p.getId())&&!dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.encased(p))return "dazed"+s.disabledAt();
        // (2.157.0) the evasive's dash
        if(s.evading(now))return "evade"+s.evadeStart();
        if(s.dashAge(now)>=0&&s.dashAge(now)<CombatState.DASH_TICKS)return "dash"+s.dashStart();
        float punch=attackAge(p.getUuid(),s,now);
        if(s.attack>0&&s.attack<=4&&punch>=0&&punch<CombatState.DURATION[s.attack])return "attack"+s.attackStart();
        return "base";
    }
    /** Ticks to fade into a state: a flinch lands at once, a punch or dash quickly, anything else gently. */
    public static float fade(Object state) {
        String s=String.valueOf(state);
        return s.startsWith("hit")?1.2f:s.startsWith("dash")||s.startsWith("evade")||s.startsWith("attack")?1.6f:3;
    }
    /**
     * (2.170.1) The body's pose, jolted by Crazy Diamond's rush's fists as each lands on them (DiamondRushHits.limbs);
     * (2.171.1) and tugged, dragged home and set down by the piece of the floor its R left in them (DiamondPunch.limbs).
     */
    public static MotionPose pose(AbstractClientPlayerEntity p,float delta) {
        // (2.182.0) and lifted by the ground Crazy Diamond's H breaks (2.183.0: held up there), slammed down as it is mended (DiamondBreak.limbs)
        // (2.205.0) and bound by Stone Free's T: its limbs drawn in by the coils
        // (2.235.0) and with King Crimson's arm through their belly (its R, tapped and held)
        // (2.241.0) and jolted by its heavy blows (its E)
        return dev.sangwoo.celestialfall.client.stand.CrimsonCounter.limbs(p,dev.sangwoo.celestialfall.client.stand.CrimsonErase.limbs(p,dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.limbs(p,dev.sangwoo.celestialfall.client.stand.CrimsonPunch.limbs(p,dev.sangwoo.celestialfall.client.stand.StoneLasso.limbs(p,dev.sangwoo.celestialfall.client.stand.StoneSever.limbs(p,dev.sangwoo.celestialfall.client.stand.DiamondBreak.limbs(p,dev.sangwoo.celestialfall.client.stand.DiamondPunch.limbs(p,dev.sangwoo.celestialfall.client.stand.DiamondRushHits.limbs(p,posed(p,delta),delta),delta),delta),delta),delta),delta),delta),delta),delta);
    }
    private static MotionPose posed(AbstractClientPlayerEntity p,float delta) {
        Movement m=MOVEMENT.get(p.getUuid());Snapshot s=snapshot(p.getUuid());double now=p.getWorld().getTime()+delta;
        if(m==null)m=new Movement();
        var reaction=HitStunClient.reaction(p);
        // (2.157.0) turned back by a perfect guard: recoiling
        if(reaction!=null&&reaction.strike()==HitStun.PARRIED)return MotionClips.parried((float)(now-reaction.hitAt()),(float)(reaction.until()-now));
        // (2.170.1) in Crazy Diamond's rush: one flinch from when it came to have them, settling, its fists' jolts on top
        if(reaction!=null&&dev.sangwoo.celestialfall.client.stand.DiamondRushHits.pummeled(p))return MotionClips.hitReaction(dev.sangwoo.celestialfall.client.stand.DiamondRushHits.since(p,delta)*20,1);
        if(reaction!=null)return MotionClips.hitReaction((float)(now-reaction.hitAt()),reaction.strike());
        // (2.105.0) Lee So-sang stands at rest in her own stance in a fight too (IsosangIdle), not in the fists-up one;
        // (2.116.0) and X Chara in theirs, at attention (XCharaIdle)
        float combat=StandClient.isosang(p)||StandClient.xChara(p)?0:m.combat;
        MotionPose base=MotionClips.locomotion(MathHelper.lerp(delta,m.previousPhase,m.phase),MathHelper.lerp(delta,m.previousAmount,m.amount),m.forward,m.side,m.sprint,combat,p.age+delta);
        // (2.105.0) and with her legs straight as she stands (user: "다리는 왜 구부리고 있어 펴")
        if(StandClient.isosang(p))dev.sangwoo.celestialfall.client.isosang.IsosangIdle.straighten(base,MathHelper.lerp(delta,m.previousAmount,m.amount));
        // (2.116.0) X Chara at attention: the legs straight, a little apart (user: "다리와 팔과 손을 쭉 펴서 정자세로 있고 다리를 살짝 벌리고")
        if(StandClient.xChara(p))dev.sangwoo.celestialfall.client.xchara.XCharaIdle.stand(base,MathHelper.lerp(delta,m.previousAmount,m.amount));
        // In the air the knees draw up while rising and the legs reach down while falling; a landing dips the hips.
        float air=MathHelper.lerp(delta,m.previousAir,m.air);
        if(air>.001f)base=MotionPose.blend(base,MotionClips.air(MathHelper.lerp(delta,m.previousVy,m.vy)/.42f,p.age+delta),air);
        MotionClips.land(base,m.landPower*MotionClips.dip((float)(now-m.landAt)));
        // Any blow makes the body flinch away from it for a moment.
        if(p.hurtTime>0&&p.maxHurtTime>0)MotionClips.flinch(base,MotionClips.recoil(p.maxHurtTime-p.hurtTime+delta),(float)Math.sin(Math.toRadians(p.getDamageTiltYaw()))*.7f);
        if(s.broken(now)) {
            // (timed from when it broke, 2.60.0: the heavy punch's break is twice as long as one worn down)
            MotionPose broken=MotionClips.broken((float)(now-s.brokenAt()));
            // The staggered upper body remains visible while the slowed feet still take steps.
            for(int i=4;i<6;i++)for(int j=0;j<3;j++)broken.joint[i][j]=MathHelper.lerp(m.amount,broken.joint[i][j],base.joint[i][j]);
            for(int i=0;i<2;i++)broken.knee[i]=MathHelper.lerp(m.amount,broken.knee[i],base.knee[i]);
            return broken;
        }
        if(s.disabled(now)&&!dev.sangwoo.celestialfall.client.xchara.CorruptionJab.marked(p.getId())&&!dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.encased(p)) {
            // incapacitated (2.60.0): dazed, the head and arms hanging, swaying, while the feet still walk
            MotionPose dazed=MotionClips.dazed((float)(now-s.disabledAt()),(float)(s.disabledUntil()-now));
            for(int i=4;i<6;i++)for(int j=0;j<3;j++)dazed.joint[i][j]=MathHelper.lerp(m.amount,dazed.joint[i][j],base.joint[i][j]);
            for(int i=0;i<2;i++)dazed.knee[i]=MathHelper.lerp(m.amount,dazed.knee[i],base.knee[i]);
            return dazed;
        }
        // (2.157.0) the evasive: the dash's flight, quicker (its six ticks over the dash's seven)
        if(s.evading(now))return MotionClips.dash(s.evadeAge(now)*CombatState.DASH_TICKS/dev.sangwoo.celestialfall.engine.Defense.EVADE_TICKS,s.evadeForward(),s.evadeSide());
        if(s.dashAge(now)>=0&&s.dashAge(now)<CombatState.DASH_TICKS)return MotionClips.dash(s.dashAge(now),s.forward,s.side);
        float punch=attackAge(p.getUuid(),s,now);
        if(s.attack>0&&s.attack<=4&&punch>=0&&punch<CombatState.DURATION[s.attack]) {
            MotionPose attack=MotionClips.attack(s.attack,punch);
            // Keep the moving feet underneath an upper-body punch rather than skating in a fixed stance.
            for(int i=4;i<6;i++)for(int j=0;j<3;j++)attack.joint[i][j]=MathHelper.lerp(m.amount*.7f,attack.joint[i][j],base.joint[i][j]);
            for(int i=0;i<2;i++)attack.knee[i]=MathHelper.lerp(m.amount*.7f,attack.knee[i],base.knee[i]);
            return MotionPose.blend(base,attack,MotionClips.smooth(punch/2));
        }
        // The guard eases in and out between ticks too, so it does not step 20 times a second.
        float guard=MathHelper.lerp(delta,m.previousGuard,m.guard);
        if(guard>.01f)return MotionPose.blend(base,MotionClips.guard(p.age+delta,s.pressure),guard);
        return base;
    }
    public static void hud(DrawContext c,float delta) {
        var mc=MinecraftClient.getInstance();if(!MapClient.enabled()||mc.player==null||mc.world==null||mc.options.hudHidden||CinematicDirector.isActive()||mc.player.isSpectator())return;
        Snapshot s=snapshot(mc.player.getUuid());double now=mc.world.getTime()+delta;
        // The dash's cooldown is in CooldownHud's list (2.43.0); its bar by the hotbar is gone.
        if(!s.guard&&s.pressure<=0&&now>=s.combatUntil&&!s.disabled(now))return;
        int x=c.getScaledWindowWidth()/2,y=c.getScaledWindowHeight()-72;boolean broken=s.broken(now),disabled=!broken&&s.disabled(now);
        if(disabled&&!BotandHud.enabled()){c.drawCenteredTextWithShadow(mc.textRenderer,Text.translatable("hud.botand.disabled"),x,y-13,0xffc9b8ff);return;}
        int color=broken?0xffff566b:s.pressure>70?0xffffb454:0xff7cdce8;
        var m=MOVEMENT.get(mc.player.getUuid());float value=m==null?s.pressure:m.smoothPressure;
        if(!BotandHud.enabled()) {
        c.fill(x-62,y-2,x+62,y+10,0xb0111722);c.fill(x-60,y,x+60,y+6,0xff303a48);
        c.fill(x-60,y,x-60+(int)(120*MathHelper.clamp(value/100,0,1)),y+6,color);
        for(int i=1;i<4;i++)c.fill(x-60+i*30,y,x-59+i*30,y+6,0xaa111722);
        c.drawCenteredTextWithShadow(mc.textRenderer,Text.translatable(broken?"hud.botand.break":"hud.botand.guard"),x,y-13,color);
        }
        if(s.attack>0&&s.attack<=4) {
            for(int i=1;i<=4;i++)c.fill(x-22+(i-1)*13,y+15,x-14+(i-1)*13,y+18,i<=s.attack?0xffffd890:0xff3e4654);
        }
    }
}
