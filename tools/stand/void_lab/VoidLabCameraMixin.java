package dev.sangwoo.voidlab.mixin;

import dev.sangwoo.celestialfall.client.CinematicDirector;
import dev.sangwoo.voidlab.VoidLab;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CinematicDirector.class)
public abstract class VoidLabCameraMixin {
    @Inject(method="pose",at=@At("HEAD"),cancellable=true)
    private static void lab$pose(Vec3d vanilla,float yaw,float pitch,float delta,CallbackInfoReturnable<CinematicDirector.Pose> ci){var p=VoidLab.pose();if(p!=null)ci.setReturnValue(p);}
    @Inject(method="fov",at=@At("HEAD"),cancellable=true)
    private static void lab$fov(double vanilla,float delta,CallbackInfoReturnable<Double> ci){double f=VoidLab.fov();if(f>0)ci.setReturnValue(f);}
}
