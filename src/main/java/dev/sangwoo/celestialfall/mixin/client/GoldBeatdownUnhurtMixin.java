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
 * training dummy is drawn by GeckoLib and does the same in its renderer. (2.161.2) And flashes white on its heavy fists,
 * as the game's white overlay does (GoldBeatdown.flash).
 */
@Mixin(LivingEntityRenderer.class)
public abstract class GoldBeatdownUnhurtMixin {
    @Inject(method="getOverlay",at=@At("HEAD"),cancellable=true)
    private static void botand$unhurt(LivingEntity entity,float whiteOverlayProgress,CallbackInfoReturnable<Integer> ci){
        // (2.161.2) white on every heavy fist, the opening punch and the last blow (the game's own white overlay, as a
        // creeper's before it bursts)
        float white=dev.sangwoo.celestialfall.client.stand.GoldBeatdown.flash(entity,net.minecraft.client.MinecraftClient.getInstance().getTickDelta());
        // (2.212.0) and Stone Free's: its opening punch, its heavy fists, its last blow and the slam into the wall
        white=Math.max(white,dev.sangwoo.celestialfall.client.stand.StoneBeatdown.flash(entity,net.minecraft.client.MinecraftClient.getInstance().getTickDelta()));
        if(white>0||dev.sangwoo.celestialfall.client.stand.GoldBeatdown.unhurt(entity)||dev.sangwoo.celestialfall.client.stand.StoneBeatdown.unhurt(entity)){ci.setReturnValue(OverlayTexture.packUv(OverlayTexture.getU(Math.max(whiteOverlayProgress,white)),OverlayTexture.getV(false)));return;}
        // (2.170.1) Crazy Diamond's rush: white an instant at each heavy fist that lands on them (the red of being hurt gives
        // way to it for that instant: the game's overlay draws its red over any white, as GoldBeatdown's does)
        float rushed=dev.sangwoo.celestialfall.client.stand.DiamondRushHits.flash(entity,net.minecraft.client.MinecraftClient.getInstance().getTickDelta());
        if(rushed>dev.sangwoo.celestialfall.client.stand.DiamondRushHits.FLASH_SHOWS){ci.setReturnValue(OverlayTexture.packUv(OverlayTexture.getU(Math.max(whiteOverlayProgress,rushed)),OverlayTexture.getV(false)));return;}
        // (2.175.0) Crazy Diamond's T: the red waits for its blade (a shard) to be drawn landing on them (DiamondBloodHits.held)
        if(dev.sangwoo.celestialfall.client.stand.DiamondBloodHits.held(entity,net.minecraft.client.MinecraftClient.getInstance().getTickDelta()))ci.setReturnValue(OverlayTexture.packUv(OverlayTexture.getU(whiteOverlayProgress),OverlayTexture.getV(false)));
    }
}
