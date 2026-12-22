package dev.sangwoo.auralab.mixin;

import dev.sangwoo.auralab.AuraLab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets="dev.sangwoo.celestialfall.client.stand.StandPresence",remap=false)
public abstract class AuraLabClockMixin {
    @ModifyArg(method="glow",at=@At(value="INVOKE",target="Ldev/sangwoo/celestialfall/client/stand/StandAuraLayer;draw(Lnet/fabricmc/fabric/api/client/rendering/v1/WorldRenderContext;Ljava/util/List;D)V"),index=2,require=0)
    private static double lab$clock(double seconds){return Double.isNaN(AuraLab.clock)?seconds:AuraLab.clock;}
}
