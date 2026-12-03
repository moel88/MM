package dev.sangwoo.celestialfall.mixin.client;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * (2.161.0) Gold Experience's beatdown: the one struck shows none of the red of being hurt through its rush (its fists
 * every tenth of a second kept them red the whole cutscene; the user's video's are not), GoldBeatdown.unhurt. The
 * training dummy is drawn by GeckoLib and does the same in its renderer.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class GoldBeatdownUnhurtMixin {
    @Inject(method="getOverlay",at=@At("HEAD"),cancellable=true)
    private static void botand$unhurt(LivingEntity entity,float whiteOverlayProgress,CallbackInfoReturnable<Integer> ci){
        if(dev.sangwoo.celestialfall.client.stand.GoldBeatdown.unhurt(entity))ci.setReturnValue(OverlayTexture.packUv(OverlayTexture.getU(whiteOverlayProgress),OverlayTexture.getV(false)));
    }
}
