package dev.sangwoo.auralab.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.MinecraftClient.class)
public abstract class AuraLabFrameMixin {
    @Inject(method="render",at=@At("TAIL"))
    private void lab$frame(boolean tick,CallbackInfo ci){dev.sangwoo.auralab.AuraLab.afterFrame();}
}
