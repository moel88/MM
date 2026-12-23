package dev.sangwoo.celestialfall.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * (2.210.0) Stone Free's H: while this client's player wears the Möbius strip, nothing of a blow moves them. The server
 * throws no one who wears it (StoneFreeMobius: the game's knockback and the engine's throws let them be), but a skill
 * may set a body's motion itself; a player's own client moves them, so the server's word of their motion is let go by
 * here while the strip is on (StoneMobius.localWearing).
 */
@Mixin(ClientPlayNetworkHandler.class)
abstract class StoneMobiusVelocityMixin {
    @Inject(method="onEntityVelocityUpdate",at=@At(value="INVOKE",target="Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/util/thread/ThreadExecutor;)V",shift=At.Shift.AFTER),cancellable=true)
    private void botand$mobiusStill(EntityVelocityUpdateS2CPacket packet,CallbackInfo ci){
        var mc=MinecraftClient.getInstance();
        if(mc.player!=null&&packet.getId()==mc.player.getId()
            // (2.236.0) nor, away in the time they erased, does what moves the clone that stands for them (CrimsonClone)
            &&(dev.sangwoo.celestialfall.client.stand.StoneMobius.localWearing()||dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway()))ci.cancel();
        // (2.239.0) one played by a mind (King Crimson's Epitaph) is thrown as anyone is: its plan lets go of the body here at once
        else if(mc.player!=null&&packet.getId()==mc.player.getId())dev.sangwoo.celestialfall.client.stand.CrimsonEpitaph.thrown(packet.getVelocityX()/8000.0,packet.getVelocityY()/8000.0,packet.getVelocityZ()/8000.0);
    }
    /** (2.236.0) Nor does an explosion by King Crimson's user's clone. */
    @org.spongepowered.asm.mixin.injection.Redirect(method="onExplosion",at=@At(value="INVOKE",target="Lnet/minecraft/client/network/ClientPlayerEntity;setVelocity(Lnet/minecraft/util/math/Vec3d;)V"),require=0)
    private void botand$awayFromBlast(net.minecraft.client.network.ClientPlayerEntity player,net.minecraft.util.math.Vec3d velocity){
        if(!dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway())player.setVelocity(velocity);
    }
}
