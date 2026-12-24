package dev.sangwoo.celestialfall.client;

import dev.sangwoo.celestialfall.combat.OrbitCameraState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.option.*;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;

/** Botand's classic third-person controller. Cutscenes retain final camera ownership. */
public final class BotandCamera {
    public static final OrbitCameraState STATE=new OrbitCameraState();
    private static KeyBinding LOCK,RUN,DISMOUNT;
    private static Object player,world;
    private static boolean rightDrag,wasCinematic;
    private static long lastFrame;
    private static long frameId,lastClipFrame=-1;
    private static double dt=1.0/60;
    private static Perspective previousPerspective;
    private static Vec3d lastPlayerPos;
    private BotandCamera() {}
    public static void initialize() {
        LOCK=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.botand.shift_lock",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_LEFT_SHIFT,"category.botand"));
        RUN=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.botand.run",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_LEFT_CONTROL,"category.botand"));
        DISMOUNT=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.botand.dismount",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_X,"category.botand"));
        ClientTickEvents.START_CLIENT_TICK.register(BotandCamera::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->reset(mc));
        HudRenderCallback.EVENT.register(BotandCamera::hud);
    }
    public static boolean enabled() {
        var mc=MinecraftClient.getInstance();return mc.player!=null&&mc.world!=null&&CombatClient.connected()
            &&mc.getCameraEntity()==mc.player&&!mc.player.isSpectator();
    }
    public static boolean gameplay(){return viewing()&&MinecraftClient.getInstance().player.isAlive();}
    public static boolean controls(){return gameplay()&&!CinematicDirector.isActive();}
    /**
     * Whether the camera is the player's to move: in play, or (2.107.0) dead waiting to be brought back (DeathView: the
     * view turns, zooms and switches between the shift lock and the first person; the body neither turns nor walks).
     */
    public static boolean viewing(){var mc=MinecraftClient.getInstance();return !dev.sangwoo.celestialfall.client.integration.CinematicsBridge.active()&&enabled()&&mc.currentScreen==null&&mc.getOverlay()==null&&mc.isWindowFocused()&&(mc.player.isAlive()||DeathView.active());}
    /** The camera's own controls (turning, zoom, the shift lock, the first person): {@link #controls} and, dead, the view's alone. */
    public static boolean viewControls(){return viewing()&&!CinematicDirector.isActive();}
    /**
     * Whether the movement keys walk the player as their own camera has them (relative to where it looks, the body turning
     * the way they go, the run kept): in play, and (2.92.0) while another's G's cutscene holds their screen (GArenaClient
     * .shared: its 3.2 s would otherwise turn a key held to run from it round, the keys going by the body as in any other
     * cutscene: one running from it toward their camera would walk back at it).
     */
    public static boolean walking(){return gameplay()&&(!CinematicDirector.isActive()||dev.sangwoo.celestialfall.client.isosang.GArenaClient.shared());}
    public static boolean locked(){return STATE.shiftLock||STATE.firstPerson();}
    /**
     * (2.240.0) The camera the player's body goes by: which way it walks, faces and aims. It is the one their screen has,
     * but for one King Crimson's Epitaph has caught: their body goes by what their eyes were on a second and a half ago
     * (CrimsonDelay.view), while the view stays theirs.
     */
    private static OrbitCameraState own(){return dev.sangwoo.celestialfall.client.stand.CrimsonDelay.view(STATE);}
    /** Whether the player's body faces the way their camera looks ({@link #own}: the shift lock, the first person). */
    public static boolean bodyLocked(){var s=own();return s.shiftLock||s.firstPerson();}
    /** (2.240.0) Whether a key is the shift lock's, and the key of the run (CrimsonDelay). */
    public static boolean locks(int key,int scan){return LOCK!=null&&LOCK.matchesKey(key,scan);}
    public static KeyBinding runKey(){return RUN;}
    public static boolean sprinting() {
        var mc=MinecraftClient.getInstance();if(!walking()||CombatClient.actionLocked()||!STATE.run)return false;
        var p=mc.player;var s=CombatClient.snapshot(p.getUuid());
        return !s.guard()&&s.attack()==0&&s.dashAge(mc.world.getTime())>=7&&!p.hasVehicle()&&!p.isUsingItem()
            &&!p.isFallFlying()&&!p.getAbilities().flying&&(p.getHungerManager().getFoodLevel()>6||p.getAbilities().allowFlying)
            &&Math.hypot(p.input.movementForward,p.input.movementSideways)>.1&&!p.horizontalCollision;
    }
    public static void reset(MinecraftClient mc) {
        if(previousPerspective!=null)mc.options.setPerspective(previousPerspective);
        boolean hadControl=previousPerspective!=null;
        previousPerspective=null;player=world=null;rightDrag=false;lastFrame=0;frameId=0;lastClipFrame=-1;lastPlayerPos=null;wasCinematic=false;STATE.reset(0);
        if(hadControl&&mc.world!=null&&mc.currentScreen==null)((MouseCapture)mc.mouse).botand$capture(true);
    }
    private static void tick(MinecraftClient mc) {
        if(!enabled()){if(player!=null)reset(mc);return;}
        if(player!=mc.player||world!=mc.world) {
            if(previousPerspective==null)previousPerspective=mc.options.getPerspective();
            player=mc.player;world=mc.world;STATE.reset(mc.player.getYaw());lastFrame=0;lastPlayerPos=mc.player.getPos();rightDrag=false;
        }
        while(LOCK.wasPressed())if(viewControls())STATE.shiftLock=!STATE.shiftLock;
        while(RUN.wasPressed())if(controls()&&!CombatClient.actionLocked())STATE.run=!STATE.run;
        // F5 uses the same zoom state, so it cannot leave the camera in front-view mode.
        while(mc.options.togglePerspectiveKey.wasPressed())if(viewControls())STATE.targetDistance=STATE.targetDistance==0?OrbitCameraState.DEFAULT_DISTANCE:0;
        if(!viewing())rightDrag=false;
        if(CombatClient.actionLocked()) {
            mc.player.clearActiveItem();mc.player.setSprinting(false);
            if(mc.currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?>)mc.player.closeHandledScreen();
        }
        refreshCapture();
    }
    public static void frame() {
        if(!enabled()||player!=MinecraftClient.getInstance().player||dev.sangwoo.celestialfall.client.integration.CinematicsBridge.active())return;
        long now=System.nanoTime();dt=lastFrame==0?1.0/60:Math.min(.1,(now-lastFrame)*1e-9);lastFrame=now;frameId++;
        var mc=MinecraftClient.getInstance();boolean cinematic=CinematicDirector.isActive();
        if(!cinematic&&!mc.isPaused())STATE.step(dt);
        // (2.96.5) Lee So-sang's T holds the camera where it stood as it began (IsosangClient.cameraHold, its way the
        // mouse's); as it comes back to her it turns round onto where her last T came down (IsosangClient.cameraTurn, on
        // T's clock: 2.96.0 to 2.96.4 turned it onto the foe through every T, half a turn a T)
        float face=dev.sangwoo.celestialfall.client.isosang.IsosangClient.cameraTurn(STATE.yaw,mc.getTickDelta());
        if(!cinematic&&!mc.isPaused()&&!Float.isNaN(face)){
            STATE.yaw=face;
            if(locked())faceCamera();
        }
        // (2.97.0) her Y's shot holds the screen: the game's camera turns round behind it onto the foe, so as it lets go
        // the camera is behind her looking at the cage (IsosangClient.cageTurn; not in the first person, where there is no shot)
        float cage=STATE.firstPerson()?Float.NaN:dev.sangwoo.celestialfall.client.isosang.IsosangClient.cageTurn(STATE.yaw,mc.getTickDelta());
        if(!cinematic&&!mc.isPaused()&&!Float.isNaN(cage)){
            STATE.yaw=cage;
            if(locked())faceCamera();
        }
        // (2.235.0) King Crimson's arm out of whom it held, the camera that stood to one side for it turns onto them
        float onto=STATE.firstPerson()||cinematic||mc.isPaused()?Float.NaN:dev.sangwoo.celestialfall.client.stand.CrimsonErase.cameraTurn(STATE.yaw,mc.getTickDelta());
        if(!Float.isNaN(onto))STATE.yaw=onto;
        // (2.240.0) caught by King Crimson's Epitaph: what their eyes are on now is kept, and what their hands did a while ago is done
        dev.sangwoo.celestialfall.client.stand.CrimsonDelay.frame(mc);
        // (2.142.0) the shift lock as Roblox's: the body faces where the camera looks at once, each frame drawn
        if(!cinematic&&!mc.isPaused())lockBody();
        if(wasCinematic&&!cinematic){rightDrag=false;lastFrame=now;}
        wasCinematic=cinematic;
        // a teleport (more than 8 blocks a frame) puts the camera behind the player; (2.96.0) not a step Lee So-sang's
        // formation carries them (Z's flight, T's dash and its flight on: their first tick can go further); (2.235.0) nor time
        // jumping for King Crimson's user, whose camera has its own place then
        var p=mc.player.getPos();if(lastPlayerPos!=null&&lastPlayerPos.squaredDistanceTo(p)>64&&!dev.sangwoo.celestialfall.client.isosang.IsosangClient.carried(mc.player.getUuid(),mc.getTickDelta())&&!dev.sangwoo.celestialfall.client.stand.CrimsonErase.localRooted()){STATE.yaw=mc.player.getYaw();STATE.collisionDistance=STATE.distance;}
        lastPlayerPos=p;
        Perspective wanted=STATE.firstPerson()?Perspective.FIRST_PERSON:Perspective.THIRD_PERSON_BACK;
        if(mc.options.getPerspective()!=wanted){mc.options.setPerspective(wanted);mc.worldRenderer.scheduleTerrainUpdate();}
        refreshCapture();
    }
    public static void refreshCapture() {
        if(!enabled()||dev.sangwoo.celestialfall.client.integration.CinematicsBridge.active())return;
        boolean capture=viewing()&&(CinematicDirector.isActive()||STATE.captured(rightDrag));
        ((MouseCapture)MinecraftClient.getInstance().mouse).botand$capture(capture);
    }
    public static void rightButton(boolean down){rightDrag=down&&viewControls();refreshCapture();}
    public static void look(double x,double y) {
        if(!viewControls()||!STATE.captured(rightDrag))return;
        STATE.rotate(x*.15,y*.15);
        // the body faces the camera (faceCamera: in play only; the dead lie as they fell)
        if(bodyLocked())faceCamera();
    }
    public static void scroll(double vertical) {if(viewControls())STATE.scroll(vertical);}
    public static void faceCamera() {
        if(!controls()||dev.sangwoo.celestialfall.client.stand.SoulClient.out())return;var p=MinecraftClient.getInstance().player;var s=own();
        p.setYaw(s.yaw);p.setPitch(s.pitch);p.setHeadYaw(s.yaw);
    }
    /**
     * Whether the player is doing something aimed (a guard, a blow, the attack or use key down, an aimed skill): the body
     * then faces what the crosshair is on ({@link #aim}), locked or not.
     */
    private static boolean acting() {
        var mc=MinecraftClient.getInstance();var s=CombatClient.snapshot(mc.player.getUuid());
        return s.guard()||s.attack()>0||mc.options.attackKey.isPressed()||mc.options.useKey.isPressed()||StandClient.aimingThrust()||CutsceneFlash.localGlowing()
            ||dev.sangwoo.celestialfall.client.stand.StandRush.localRushing()||dev.sangwoo.celestialfall.client.stand.StandInhale.localInhaling()||dev.sangwoo.celestialfall.client.stand.GoldHeal.localSelfing();
    }
    /**
     * (2.142.0, user request: "쉬프트락도 로블록스처럼 바꿔봐 지금 쉬프트락 이상해") The shift lock's body, as Roblox's: it
     * faces the way the camera looks, rigidly, every frame drawn (the tick before is set to the same, so nothing is eased
     * between ticks and the body never trails the camera), whichever way it walks: the legs step sideways and back
     * (MotionClips.locomotion). 2.141.0 and before turned it each frame onto whatever was under the crosshair (the ground by
     * its feet with the camera looking down: half a turn to the right; a foe walked past) and let Minecraft turn the body
     * toward the way it walked. Doing something aimed it still faces the foe under the crosshair ({@link #aim}).
     */
    private static void lockBody() {
        if(!bodyLocked()||!controls())return;var p=MinecraftClient.getInstance().player;
        // (2.148.0) their soul out of their body: the body does not turn with the camera
        if(dev.sangwoo.celestialfall.client.stand.SoulClient.out())return;
        if(acting())aim();else face(sight(false));
        // (2.235.0) King Crimson's user, held behind whom it holds, looks at them wherever the camera is
        dev.sangwoo.celestialfall.client.stand.CrimsonErase.face(p,MinecraftClient.getInstance().getTickDelta());
        p.prevYaw=p.getYaw();p.prevPitch=p.getPitch();p.prevHeadYaw=p.headYaw;
        if(CombatClient.animate(p))p.prevBodyYaw=p.bodyYaw=p.getYaw();
    }
    /**
     * The player faces the foe the crosshair is on (the shift lock's camera stands to their right, so that is not quite
     * the way the camera looks), or with none there what the crosshair is on ({@link #sight}). (2.142.0: 2.141.0 and
     * before faced the very point of the ground or wall under the crosshair, which with the lock's camera looking down
     * turned the body far round to the right. 2.142.1: 2.142.0 faced the camera's own way with no foe there, and the skills
     * the server aims by the player's sight went .65 of a block to the left of the crosshair.)
     */
    public static void aim() {
        if(!controls()||dev.sangwoo.celestialfall.client.stand.SoulClient.out())return;
        if(HitStunClient.aimCapturedTarget())return;
        face(sight(true));
    }
    /**
     * Where the player looks for their sight to meet what the crosshair is on (OrbitCameraState.sight): the block or body
     * on the camera's centre line, no nearer than SIGHT_NEAR blocks out along it (the ground at their feet does not turn
     * them round: at most 4.6 degrees from the camera's way); {@code foe}: a body there is looked at where the line meets
     * it, however near (doing something aimed, {@link #acting}).
     */
    private static Vec3d sight(boolean foe) {
        var mc=MinecraftClient.getInstance();var p=mc.player;var s=own();
        Vec3d start=stands(s),look=Vec3d.fromPolar(s.pitch,s.yaw),end=start.add(look.multiply(64));
        var block=mc.world.raycast(new RaycastContext(start,end,RaycastContext.ShapeType.OUTLINE,RaycastContext.FluidHandling.NONE,p));
        if(block.getType()!=HitResult.Type.MISS)end=block.getPos();
        var entity=net.minecraft.entity.projectile.ProjectileUtil.raycast(p,start,end,new Box(start,end).expand(1),e->e!=p&&e.canHit()&&!e.isSpectator(),start.squaredDistanceTo(end));
        if(entity!=null){if(foe)return entity.getPos();end=entity.getPos();}
        Vec3d eye=p.getEyePos();
        double[] at=OrbitCameraState.sight(new double[]{start.x,start.y,start.z},new double[]{look.x,look.y,look.z},new double[]{eye.x,eye.y,eye.z},new double[]{end.x,end.y,end.z},OrbitCameraState.SIGHT_NEAR);
        return new Vec3d(at[0],at[1],at[2]);
    }
    /**
     * Resolve shoulder-camera parallax back to an eye-origin aim ray, for Minecraft's own targeting (the block or entity
     * under the crosshair: GameRendererMixin turns the player so for that reckoning alone and back); never grants extra reach.
     */
    public static void target() {
        if(!controls())return;var mc=MinecraftClient.getInstance();var p=mc.player;
        if(HitStunClient.aimCapturedTarget())return;
        var s=own();Vec3d start=stands(s),end=start.add(Vec3d.fromPolar(s.pitch,s.yaw).multiply(64));
        var block=mc.world.raycast(new RaycastContext(start,end,RaycastContext.ShapeType.OUTLINE,RaycastContext.FluidHandling.NONE,p));
        if(block.getType()!=HitResult.Type.MISS)end=block.getPos();
        var entity=net.minecraft.entity.projectile.ProjectileUtil.raycast(p,start,end,new Box(start,end).expand(1),e->e!=p&&e.canHit()&&!e.isSpectator(),start.squaredDistanceTo(end));
        if(entity!=null)end=entity.getPos();
        face(end);
    }
    /** Where the camera the player's body goes by stands ({@link #own}): the one on their screen, or where one that looked so a while ago would. */
    private static Vec3d stands(OrbitCameraState s) {
        if(s==STATE)return pose(1).position();
        Vec3d eye=MinecraftClient.getInstance().player.getLerpedPos(1).add(0,MinecraftClient.getInstance().player.getStandingEyeHeight(),0);
        if(s.firstPerson())return eye;
        var o=s.offset(s.distance,s.shoulder);Vec3d want=eye.add(o.x(),o.y(),o.z());
        return eye.add(want.subtract(eye).multiply(clearFraction(eye,want)));
    }
    private static void face(Vec3d end) {
        var p=MinecraftClient.getInstance().player;
        Vec3d direction=end.subtract(p.getEyePos());
        // A camera pressed against a wall must not aim back through the player.
        var s=own();if(direction.dotProduct(Vec3d.fromPolar(s.pitch,s.yaw))<=.05){faceCamera();return;}
        float yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalLength()));
        p.setYaw(yaw);p.setPitch(pitch);p.setHeadYaw(yaw);
    }
    public static void prepareInteraction() {
        if(!controls())return;
        aim();var mc=MinecraftClient.getInstance();mc.gameRenderer.updateTargetedEntity(1);
        mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround(mc.player.getYaw(),mc.player.getPitch(),mc.player.isOnGround()));
    }
    public static void input(Input input) {
        if(!enabled())return;
        var mc=MinecraftClient.getInstance();var p=mc.player;
        // (2.148.0) their soul out of their body (Gold Experience's overdrive): the keys walk the soul, the body has none
        if(dev.sangwoo.celestialfall.client.stand.SoulClient.steer(input.movementForward,input.movementSideways,input.jumping,STATE.yaw,locked(),STATE.run,walking())){
            input.movementForward=input.movementSideways=0;input.jumping=input.sneaking=false;
            input.pressingForward=input.pressingBack=input.pressingLeft=input.pressingRight=false;
            return;
        }
        // (held by Star Platinum's inhale, 2.62.0: their keys still work, at a twentieth of their speed, "그냥 95% 슬로우";
        // the suction keeps them where it draws them, client/stand/StandInhale.drive)
        // (2.107.0) and dead, waiting to be brought back (DeathView): no key moves them
        if(StandClient.movementLocked()||dev.sangwoo.celestialfall.client.stand.GoldTree.movementLocked()||dev.sangwoo.celestialfall.client.stand.DiamondPunch.localHeld()||dev.sangwoo.celestialfall.client.stand.DiamondBreak.localHolding()||dev.sangwoo.celestialfall.client.stand.DiamondBreak.localLifted()||dev.sangwoo.celestialfall.client.stand.StoneLasso.localHolding()||dev.sangwoo.celestialfall.client.stand.StoneLasso.localHeld()||dev.sangwoo.celestialfall.client.stand.CrimsonErase.movementLocked()||dev.sangwoo.celestialfall.client.isosang.IsosangClient.movementLocked()||dev.sangwoo.celestialfall.client.xchara.KnifeClient.movementLocked()||dev.sangwoo.celestialfall.client.xchara.HealClient.movementLocked()||HitStunClient.localStunned()||DeathView.active()) {
            input.movementForward=input.movementSideways=0;input.jumping=input.sneaking=false;
            input.pressingForward=input.pressingBack=input.pressingLeft=input.pressingRight=false;
            // T held is aimed while its slashes are thrown (user request): the caster turns to where the camera looks.
            if(controls()&&!HitStunClient.localStunned()&&StandClient.aimingRush())aim();
            return;
        }
        // On-foot crouch is removed. X is only dismount / creative-flight descent.
        input.sneaking=!CombatClient.actionLocked()&&(p.hasVehicle()||p.getAbilities().flying)&&DISMOUNT.isPressed();
        if(CombatClient.actionLocked())input.jumping=false;
        if(!walking()||p.hasVehicle())return;
        float forward=input.movementForward,side=input.movementSideways;
        var s=own();
        // E's thrusts are aimed (user request): the caster faces where the camera looks and walks relative to it; so
        // does Star Platinum's user while it rushes (2.57.0, user request: "방향전환 걷기는 다 되지만") and inhales (2.61.0).
        // (2.109.0) and so does one glowing before a skill with a cutscene (CutsceneFlash): it goes the way they look as it is cast
        // (2.142.0) in the shift lock the body faces the way the camera looks (Roblox's), not what is under the crosshair
        // (2.142.1: its sight on what the crosshair is on, no nearer than SIGHT_NEAR blocks out: within 4.6 degrees of the camera's way)
        if(acting())aim();
        else if(bodyLocked())face(sight(false));
        else if(Math.hypot(forward,side)>.01) {
            p.setYaw(OrbitCameraState.turn(p.getYaw(),OrbitCameraState.movementYaw(s.yaw,forward,side),36));
            p.setHeadYaw(p.getYaw());p.setPitch(0);
        }
        float[] movement=OrbitCameraState.movement(forward,side,s.yaw,p.getYaw());
        input.movementForward=movement[0];input.movementSideways=movement[1];
    }
    public static CinematicDirector.Pose pose(float delta) {
        if(!enabled()||dev.sangwoo.celestialfall.client.integration.CinematicsBridge.ownsCamera())return null;var mc=MinecraftClient.getInstance();
        Vec3d eye=mc.player.getLerpedPos(delta).add(0,mc.player.getStandingEyeHeight(),0);
        // (2.128.0) X Chara's slam draws their body up in the air and down its dive while they stand where they began: their
        // camera goes with the body they see (in the first person too: they look from up there)
        // (2.148.0) their soul out of their body (Gold Experience's overdrive): the camera goes with the soul
        var soul=dev.sangwoo.celestialfall.client.stand.SoulClient.offset(delta);
        if(soul!=null)eye=eye.add(soul);
        var slammed=dev.sangwoo.celestialfall.client.xchara.OverwriteSlam.offset(mc.player.getUuid(),delta);
        if(slammed!=null)eye=eye.add(slammed);
        // (2.129.0) and their three cuts' going forward
        var cutting=dev.sangwoo.celestialfall.client.xchara.EdgeCutter.offset(mc.player.getUuid(),delta);
        if(cutting!=null)eye=eye.add(cutting);
        if(STATE.firstPerson())return new CinematicDirector.Pose(eye,STATE.yaw,STATE.pitch,0);
        // (2.82.0) Lee So-sang's H draws her body up over where she is (the leap, the hop's arc): the camera rises with most of it
        double lift=dev.sangwoo.celestialfall.client.isosang.IsosangClient.lift(mc.player.getUuid(),delta);
        if(lift>1e-3)eye=eye.add(0,.8*lift,0);
        // (2.125.0) seized by X Chara's double, their body is drawn up in the air, flung and in the wall while they are
        // held where they stood: their camera goes with the body they see
        var thrown=dev.sangwoo.celestialfall.client.xchara.CloneClient.offset(mc.player,delta);
        if(thrown!=null)eye=eye.add(thrown);
        // (2.240.0) lower, while its arm is through someone on their knees
        double low=dev.sangwoo.celestialfall.client.stand.CrimsonErase.cameraLow(delta);
        if(low>1e-3)eye=eye.add(0,-low,0);
        // (2.235.0) nearer while King Crimson holds someone for them
        double length=dev.sangwoo.celestialfall.client.stand.CrimsonErase.cameraDistance(STATE.distance,delta),right=shoulder(delta);var look=STATE;
        // (2.242.0) from beside them, whoever struck into King Crimson's T and has its hand coming down on their neck behind them
        var aside=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.aside(STATE,length,right,delta);
        if(aside!=null){look=aside.look();length=aside.length();right=aside.right();eye=eye.add(0,-aside.low(),0);}
        var offset=look.offset(length,right);
        Vec3d desired=eye.add(offset.x(),offset.y(),offset.z());
        double fraction=clearFraction(eye,desired);
        double distance=STATE.clip(length*fraction,lastClipFrame==frameId?0:dt),ratio=length<.001?0:distance/length;
        lastClipFrame=frameId;
        Vec3d camera=eye.add(desired.subtract(eye).multiply(ratio));
        // Lee So-sang's finisher draws its user's camera back for the giant cut (2.77.1), as far as nothing is in the way
        double pull=dev.sangwoo.celestialfall.client.isosang.IsosangClient.cameraPull(delta);
        if(pull>1e-3&&STATE.distance>.001){
            Vec3d back=desired.subtract(eye).normalize(),far=camera.add(back.multiply(pull));
            camera=camera.add(back.multiply(pull*clearFraction(camera,far)));
        }
        // (2.96.5) through her T it stays where it stood as the first began, then comes back to her (user request: "T쓸때
        // 카메라 무빙을 영상 처럼 바꿔줘")
        camera=dev.sangwoo.celestialfall.client.isosang.IsosangClient.cameraHold(camera,delta);
        // (2.97.0) her Y: round to her side, low behind her, back to her (the user's videos of it)
        return dev.sangwoo.celestialfall.client.isosang.IsosangClient.cageCamera(new CinematicDirector.Pose(camera,look.yaw,look.pitch,0),delta);
    }
    /** How far right of the player the camera stands (blocks): the shift lock's, or (2.93.0) through Lee So-sang's formation its own (IsosangClient.cameraShoulder), or (2.235.0) beside whom King Crimson holds (CrimsonErase.cameraShoulder: to the left too). */
    public static double shoulder(float delta){return dev.sangwoo.celestialfall.client.stand.CrimsonErase.cameraShoulder(Math.max(STATE.shoulder,dev.sangwoo.celestialfall.client.isosang.IsosangClient.cameraShoulder(delta)),delta);}
    /** (2.235.0) How much of its way back from {@code eye} the camera would have, looking {@code yaw} and {@code pitch} from {@code shoulder} blocks to the right and {@code length} blocks back (0 to 1: nothing in the way). */
    public static double clear(Vec3d eye,float yaw,float pitch,double shoulder,double length){
        var s=new OrbitCameraState();s.yaw=yaw;s.pitch=pitch;var o=s.offset(length,shoulder);
        return clearFraction(eye,eye.add(o.x(),o.y(),o.z()));
    }
    /** Swept camera volume rather than one centre ray: corners stay clear of walls. */
    private static double clearFraction(Vec3d eye,Vec3d end) {
        var mc=MinecraftClient.getInstance();double fraction=1,length=eye.distanceTo(end);
        if(length<.001)return 1;
        for(int i=0;i<8;i++) {
            Vec3d pad=new Vec3d((i&1)==0?-.16:.16,(i&2)==0?-.16:.16,(i&4)==0?-.16:.16);
            var hit=mc.world.raycast(new RaycastContext(eye.add(pad),end.add(pad),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,mc.player));
            if(hit.getType()!=HitResult.Type.MISS)fraction=Math.min(fraction,Math.max(0,(eye.add(pad).distanceTo(hit.getPos())-.12)/length));
        }
        return fraction;
    }
    /**
     * The shift lock's crosshair. The key hints that stood at the bottom left ("SHIFT 자유 시점", "CTRL 걷기") are gone
     * (2.73.0, user request: "왼쪽 ui아래 뜨는 쉬프트 자유 시점 컨트롤 걷기 이거 UI를 아예 삭제해주셈").
     */
    private static void hud(DrawContext draw,float delta) {
        var mc=MinecraftClient.getInstance();if(!enabled()||mc.options.hudHidden||CinematicDirector.isActive()||mc.currentScreen!=null)return;
        if(STATE.shiftLock&&!STATE.firstPerson()) {
            int x=draw.getScaledWindowWidth()/2,cy=draw.getScaledWindowHeight()/2;
            draw.fill(x-2,cy-6,x+2,cy+6,0xaa111827);draw.fill(x-6,cy-2,x+6,cy+2,0xaa111827);
            draw.fill(x-1,cy-5,x+1,cy+5,0xffeee9ff);draw.fill(x-5,cy-1,x+5,cy+1,0xffeee9ff);
        }
    }
}
