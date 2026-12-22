package dev.sangwoo.auralab.mixin;

import dev.sangwoo.auralab.AuraLab;
import dev.sangwoo.celestialfall.client.CinematicDirector;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CinematicDirector.class)
public abstract class AuraLabCameraMixin {
    @Inject(method="pose",at=@At("HEAD"),cancellable=true)
    private static void lab$pose(Vec3d vanilla,float yaw,float pitch,float delta,CallbackInfoReturnable<CinematicDirector.Pose> ci){var p=AuraLab.pose();if(p!=null)ci.setReturnValue(p);}
    @Inject(method="fov",at=@At("HEAD"),cancellable=true)
    private static void lab$fov(double vanilla,float delta,CallbackInfoReturnable<Double> ci){double f=AuraLab.fov();if(f>0)ci.setReturnValue(f);}
    @Inject(method="roll",at=@At("HEAD"),cancellable=true)
    private static void lab$roll(float delta,CallbackInfoReturnable<Float> ci){if(AuraLab.pose()!=null)ci.setReturnValue(0f);}
}
