package dev.sangwoo.voidlab.mixin;

import dev.sangwoo.voidlab.VoidLab;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="dev.sangwoo.celestialfall.client.stand.CrimsonRush",remap=false)
public abstract class VoidLabRushMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private static void lab$moves(MinecraftClient mc,CallbackInfo ci){if(VoidLab.move!=null)ci.cancel();}
}
