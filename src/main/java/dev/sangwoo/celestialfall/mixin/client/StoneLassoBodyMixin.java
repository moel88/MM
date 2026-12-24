package dev.sangwoo.celestialfall.mixin.client;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stone Free's H (2.210.0): whom its lasso swings turned as the swing flings them out, over its user's head and flat
 * onto the ground (client StoneLasso.turn). Its own mixin, after the game's turn of the body to where it faces.
 * (2.235.0) And King Crimson's R held: whom its arm is through, their back to it, hanging over its arm (CrimsonErase.turn).
 * (2.241.0) And its E: whom its heavy blows land on, tipped, spun and rolled by each the way it goes (CrimsonHeavy.turn).
 */
@Mixin(LivingEntityRenderer.class)
public abstract class StoneLassoBodyMixin {
    @Inject(method="render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/client/render/entity/LivingEntityRenderer;setupTransforms(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/util/math/MatrixStack;FFF)V",shift=At.Shift.AFTER))
    private void botand$lassoTurn(LivingEntity entity,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider vertices,int light,CallbackInfo ci){
        if(dev.sangwoo.celestialfall.client.stand.SoulClient.drawing(entity))return;
        dev.sangwoo.celestialfall.client.stand.StoneLasso.turn(entity,delta,MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        dev.sangwoo.celestialfall.client.stand.CrimsonErase.turn(entity,delta,MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.turn(entity,delta,MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        dev.sangwoo.celestialfall.client.stand.CrimsonCounter.turn(entity,delta,MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
    }
}
