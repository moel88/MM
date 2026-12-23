package dev.sangwoo.celestialfall.mixin.client;

import dev.sangwoo.celestialfall.client.CinematicDirector;
import dev.sangwoo.celestialfall.client.title.TitleMapCamera;
import dev.sangwoo.celestialfall.client.title.TitleCameraTour;
import dev.sangwoo.celestialfall.client.AnimePostProcessor;
import dev.sangwoo.celestialfall.client.CelestialFallClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    // (2.142.0) Minecraft finds what the crosshair is on from the player's eye along their look: the player is turned onto
    // the point under the crosshair for that reckoning alone, and back (2.141.0 and before left them turned: in the shift
    // lock the body faced the ground or the foe under the crosshair each frame, not the way the camera looks)
    @org.spongepowered.asm.mixin.Unique private boolean botand$aimed;
    @org.spongepowered.asm.mixin.Unique private float botand$yaw,botand$pitch,botand$head;
    @Inject(method="updateTargetedEntity",at=@At("HEAD"))
    private void botand$aim(float delta,CallbackInfo ci) {
        var mc=net.minecraft.client.MinecraftClient.getInstance();
        if(dev.sangwoo.celestialfall.client.BotandCamera.controls()&&(dev.sangwoo.celestialfall.client.BotandCamera.bodyLocked()||mc.options.attackKey.isPressed()||mc.options.useKey.isPressed())){
            botand$aimed=true;botand$yaw=mc.player.getYaw();botand$pitch=mc.player.getPitch();botand$head=mc.player.headYaw;
            dev.sangwoo.celestialfall.client.BotandCamera.target();
        }
    }
    @Inject(method="updateTargetedEntity",at=@At("RETURN"))
    private void botand$aimed(float delta,CallbackInfo ci) {
        if(!botand$aimed)return;botand$aimed=false;
        var p=net.minecraft.client.MinecraftClient.getInstance().player;
        if(p!=null){p.setYaw(botand$yaw);p.setPitch(botand$pitch);p.setHeadYaw(botand$head);}
    }
    // Vanilla builds the view matrix from yaw/pitch, not Camera.rotation. Apply the
    // same roll here before its X/Y rotations; CameraMixin also rotates billboard axes.
    @Inject(method="renderWorld",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/render/Camera;update(Lnet/minecraft/world/BlockView;Lnet/minecraft/entity/Entity;ZZF)V",
        shift=At.Shift.AFTER))
    private void celestialfall$roll(float delta,long limitTime,MatrixStack matrices,CallbackInfo ci) {
        if(TitleMapCamera.active()||dev.sangwoo.celestialfall.client.integration.CinematicsBridge.ownsCamera())return;
        float roll=CinematicDirector.roll(delta);
        if(!CinematicDirector.isActive())roll+=dev.sangwoo.celestialfall.client.AtomicImmersion.at(net.minecraft.client.MinecraftClient.getInstance().gameRenderer.getCamera().getPos(),delta).roll();
        if(roll!=0)matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(roll));
    }
    @Inject(method="renderWorld",at=@At("TAIL"))
    private void celestialfall$worldDone(float delta,long limitTime,MatrixStack matrices,CallbackInfo ci) { AnimePostProcessor.captureWorldProjection(); }
    // The letterbox and the anime post chain (G's violet hit-view grade, impact frames, bloom) run after Veil's
    // post-processing, right where the main framebuffer is bound again before the HUD. Veil copies the frame when
    // the world finishes and writes that copy back after the entity outlines, so anything drawn on the main
    // framebuffer in between (the end of renderWorld) would be erased.
    @Inject(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/gl/Framebuffer;beginWrite(Z)V",ordinal=0,shift=At.Shift.AFTER))
    private void celestialfall$post(float delta,long limitTime,boolean tick,CallbackInfo ci) {
        if(TitleMapCamera.active())return;
        dev.sangwoo.celestialfall.client.StandClient.redrawOutlines();
        dev.sangwoo.celestialfall.client.atomic.AtomicAmbience.letterbox(delta);
        AnimePostProcessor.render(delta);
        // (2.237.0) King Crimson's Y: over the screen of its user as they go through the time they erased
        if(!CinematicDirector.isActive())dev.sangwoo.celestialfall.client.stand.CrimsonRush.render(delta);
        // Star Platinum's time stop (2.67.0): for whom it stopped, the frame of the moment it stopped, held
        dev.sangwoo.celestialfall.client.stand.TimeStopView.post(delta);
    }
    @Inject(method="close",at=@At("HEAD"))
    private void celestialfall$release(CallbackInfo ci) { AnimePostProcessor.release();dev.sangwoo.celestialfall.client.vfx.FxLayer.release();dev.sangwoo.celestialfall.client.stand.TimeStopView.release();dev.sangwoo.celestialfall.client.stand.CrimsonVoid.release();dev.sangwoo.celestialfall.client.stand.CrimsonBodies.release();dev.sangwoo.celestialfall.client.stand.CrimsonRush.release(); }
    @Inject(method="getViewDistance",at=@At("RETURN"),cancellable=true)
    private void celestialfall$wideFog(CallbackInfoReturnable<Float> cir) {
        if(dev.sangwoo.celestialfall.client.HeavenClient.wideCinematic())
            cir.setReturnValue(Math.max(cir.getReturnValue(),1024f));
    }
    @Inject(method="getFarPlaneDistance",at=@At("RETURN"),cancellable=true)
    private void celestialfall$farPlane(CallbackInfoReturnable<Float> cir) {
        if(!dev.sangwoo.celestialfall.client.HeavenClient.CASTS.isEmpty()) { cir.setReturnValue(Math.max(2048f,cir.getReturnValue()));return; }
        if(!CelestialFallClient.SPELLS.isEmpty() || !dev.sangwoo.celestialfall.client.AtomicClient.CASTS.isEmpty())cir.setReturnValue(Math.max(dev.sangwoo.celestialfall.client.AtomicClient.CASTS.isEmpty()?1536f:4096f,cir.getReturnValue()));
    }
    @Inject(method="getFov",at=@At("RETURN"),cancellable=true)
    private void celestialfall$fov(Camera camera,float delta,boolean changing,CallbackInfoReturnable<Double> cir) {
        if(dev.sangwoo.celestialfall.client.integration.CinematicsBridge.ownsCamera())return;
        if(TitleMapCamera.active()){cir.setReturnValue(TitleCameraTour.FOV);return;}
        // (2.107.2, user request: no zoom while dead) Minecraft narrows the view while its body lies dead; waiting to come
        // back (DeathView) it is taken back out, as the roll is (tiltViewWhenHurt)
        double fov=cir.getReturnValue()*dev.sangwoo.celestialfall.client.DeathView.unzoom(camera.getFocusedEntity(),delta);
        cir.setReturnValue(changing?CinematicDirector.fov(fov,delta):fov);
    }
    @Inject(method="renderHand",at=@At("HEAD"),cancellable=true)
    private void celestialfall$hand(MatrixStack matrices,Camera camera,float delta,CallbackInfo ci) {
        if(TitleMapCamera.active()||CinematicDirector.isActive())ci.cancel();
    }
    @Inject(method="render",at=@At("HEAD"))
    private void celestialfall$closeInventory(float delta,long limitTime,boolean tick,CallbackInfo ci) {
        dev.sangwoo.celestialfall.client.BotandCamera.frame();
        CinematicDirector.closeInventory();
    }
    @Inject(method="bobView",at=@At("HEAD"),cancellable=true)
    private void botand$steadyCamera(MatrixStack matrices,float delta,CallbackInfo ci) {
        if(TitleMapCamera.active()||CinematicDirector.isActive()||(dev.sangwoo.celestialfall.client.BotandCamera.enabled()&&!dev.sangwoo.celestialfall.client.BotandCamera.STATE.firstPerson()))ci.cancel();
    }
    // (2.107.1, user request: "화면이 기울어 지는 건 고치고") nor while dead, waiting to come back (DeathView): Minecraft
    // rolls the view as the killing blow lands and keeps it rolled while the player is dead. (2.110.1, user request:
    // "맞을때 화면 흔들리는 거 없애줘", the answer: Minecraft's tilt alone) nor on the map at all: no blow tilts the view of
    // one alive either. The skills' own shakes (KagenoCamera.shake, CameraMixin) are left as they are; off the map, and
    // for one in their vanilla mode (VanillaMode: the map off for them), Minecraft's tilt is as ever.
    @Inject(method="tiltViewWhenHurt",at=@At("HEAD"),cancellable=true)
    private void botand$steadyMenu(MatrixStack matrices,float delta,CallbackInfo ci){
        if(TitleMapCamera.active()||CinematicDirector.isActive()||dev.sangwoo.celestialfall.client.DeathView.active()||dev.sangwoo.celestialfall.client.MapClient.enabled())ci.cancel();
    }
    // GUI projection is already installed here; this also runs when F1 skips InGameHud.
    // World effects are finished; pause/chat/resource-reload screens remain usable.
    @Inject(method="render",at=@At(value="INVOKE",ordinal=0,
        target="Lnet/minecraft/client/MinecraftClient;getOverlay()Lnet/minecraft/client/gui/screen/Overlay;"))
    private void celestialfall$cinematic(float delta,long limitTime,boolean tick,CallbackInfo ci) {
        if(!TitleMapCamera.active()){
            AnimePostProcessor.renderMonochromeFallback(delta);
            dev.sangwoo.celestialfall.client.CinematicHud.render(delta);
        }
    }
    @Inject(method="renderFloatingItem",at=@At("HEAD"),cancellable=true)
    private void celestialfall$hideFloatingItem(int width,int height,float delta,CallbackInfo ci) {
        if(TitleMapCamera.active()||CinematicDirector.isActive())ci.cancel();
    }
}
