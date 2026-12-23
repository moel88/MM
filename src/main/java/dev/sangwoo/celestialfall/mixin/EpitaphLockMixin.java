package dev.sangwoo.celestialfall.mixin;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph;
import net.minecraft.network.packet.c2s.play.CustomPayloadC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * One whom King Crimson's H has taken out of their own hands (2.239.0, KingCrimsonEpitaph): whatever the mod's keys and
 * screens of their client ask for in the meantime is not heard, in one place for them all (a stand called, a skill of a
 * way of its own, a shop), whichever is added next. The combat engine's own input still comes in: it is answered as not
 * gone through (CombatManager.inputLocked), so that their client takes back what it drew ahead.
 * <p>
 * Before the game's networking library hands it on (its mixin's priority is the default, 1000; the lower goes first), on
 * the network's own thread.
 */
@Mixin(value=ServerPlayNetworkHandler.class,priority=900)
public abstract class EpitaphLockMixin {
    @Shadow public ServerPlayerEntity player;
    @Inject(method="onCustomPayload",at=@At("HEAD"),cancellable=true)
    private void botand$notTheirs(CustomPayloadC2SPacket packet,CallbackInfo ci){
        var id=packet.getChannel();
        if(id.getNamespace().equals(CelestialFall.ID)&&!id.equals(CombatManager.INPUT)&&KingCrimsonEpitaph.locked(player.getUuid()))ci.cancel();
    }
}
