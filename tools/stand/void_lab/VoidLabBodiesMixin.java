package dev.sangwoo.voidlab.mixin;

import dev.sangwoo.voidlab.VoidLab;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Those they left behind stand still, each as old as the lab made it. */
@Mixin(targets="dev.sangwoo.celestialfall.client.stand.CrimsonBodies",remap=false)
public abstract class VoidLabBodiesMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private static void lab$stays(MinecraftClient mc,CallbackInfo ci){if(VoidLab.trail!=null)ci.cancel();}
    @Inject(method="age",at=@At("HEAD"),cancellable=true)
    private static void lab$age(@Coerce Object t,float delta,CallbackInfoReturnable<Float> ci){if(VoidLab.trail!=null)ci.setReturnValue(VoidLab.age(t));}
}
