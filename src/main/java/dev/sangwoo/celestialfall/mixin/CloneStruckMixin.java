package dev.sangwoo.celestialfall.mixin;

import dev.sangwoo.celestialfall.stand.KingCrimsonClone;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Harm coming to one whose clone King Crimson's Y left standing there (2.236.0): it is the clone that is struck, and no
 * harm comes of it (KingCrimsonClone.takes). Before the game asks anything of the player, so that a creative player's
 * clone is struck all the same.
 */
@Mixin(ServerPlayerEntity.class)
public abstract class CloneStruckMixin {
    @Inject(method="damage",at=@At("HEAD"),cancellable=true)
    private void botand$clone(DamageSource source,float amount,CallbackInfoReturnable<Boolean> cir){
        if(KingCrimsonClone.takes((ServerPlayerEntity)(Object)this,source))cir.setReturnValue(false);
    }
}
