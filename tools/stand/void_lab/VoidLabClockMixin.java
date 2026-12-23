package dev.sangwoo.voidlab.mixin;

import dev.sangwoo.voidlab.VoidLab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="dev.sangwoo.celestialfall.client.stand.CrimsonClone$Erased",remap=false)
public abstract class VoidLabClockMixin {
    @Inject(method="age",at=@At("HEAD"),cancellable=true)
    private void lab$clock(float delta,CallbackInfoReturnable<Float> ci){if(!Float.isNaN(VoidLab.clock))ci.setReturnValue(VoidLab.clock);}
}
