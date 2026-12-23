package dev.sangwoo.celestialfall.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * (2.236.0) Away in the time King Crimson erased (CrimsonClone), this client's player walks through everyone (user: "본체는
 * 투명인 상태에서 적을 관통하거나"): nobody they pass pushes them aside, as bodies in one place do.
 */
@Mixin(LivingEntity.class)
public abstract class ClonePushMixin {
    @Inject(method="isPushable",at=@At("HEAD"),cancellable=true)
    private void botand$awayUnpushed(CallbackInfoReturnable<Boolean> ci){
        if((Object)this==MinecraftClient.getInstance().player&&dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway())ci.setReturnValue(false);
    }
}
