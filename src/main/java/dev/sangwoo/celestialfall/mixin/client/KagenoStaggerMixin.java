package dev.sangwoo.celestialfall.mixin.client;

import dev.sangwoo.celestialfall.client.StandClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** H targets of any kind: out of every cutscene shot, then the stagger after the cut (leaning back about the feet). */
@Mixin(LivingEntityRenderer.class)
public abstract class KagenoStaggerMixin {
    @Inject(method="render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",at=@At("HEAD"),cancellable=true)
    private void botand$cutsceneHidden(LivingEntity entity,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider vertices,int light,CallbackInfo ci){
        if(StandClient.cutsceneHidden(entity)&&!dev.sangwoo.celestialfall.client.xchara.CloneClient.doubling(entity))ci.cancel();
    }
    @Inject(method="render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/client/render/entity/LivingEntityRenderer;setupTransforms(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/util/math/MatrixStack;FFF)V",shift=At.Shift.AFTER))
    private void botand$stagger(LivingEntity entity,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider vertices,int light,CallbackInfo ci){
        // (2.148.0) their own soul drawn where it walks: none of the body's turns
        if(dev.sangwoo.celestialfall.client.stand.SoulClient.drawing(entity))return;
        // The stand arrow (2.70.0): one it rejected already lies on their face as they die; the game's roll onto the side is undone
        if(dev.sangwoo.celestialfall.client.stand.StandArrowClient.lying(entity)){
            float f=net.minecraft.util.math.MathHelper.sqrt(((float)entity.deathTime+delta-1)/20*1.6f);
            matrices.multiply(RotationAxis.NEGATIVE_Z.rotationDegrees(Math.min(1,f)*90));
        }
        // After setupTransforms local +Z points behind the body, so a positive X turn tips the head backwards.
        float lean=StandClient.stagger(entity,delta);if(lean>0)matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(lean));
        // Star Platinum's beatdown (2.64.0): the one struck turned as its cutscene shows them
        dev.sangwoo.celestialfall.client.stand.StandBeatdown.turn(entity,delta,net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        // Stone Free's beatdown (2.212.0): the one struck facing its user, thrown back, wound up in its threads and sewn to the wall
        dev.sangwoo.celestialfall.client.stand.StoneBeatdown.turn(entity,delta,net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        // X Chara's G (2.112.0): its two face each other in its strange space, upside down
        dev.sangwoo.celestialfall.client.xchara.XCharaClient.turn(entity,delta,net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        // the samurai's G (2.143.0): the one marked bent over and thrown about by its cuts
        dev.sangwoo.celestialfall.client.samurai.SamuraiClient.turn(entity,delta,net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        // X Chara's double (2.125.0): the double's own turn and lean, and the one seized turning over in the air
        dev.sangwoo.celestialfall.client.xchara.CloneClient.turn(entity,delta,net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        // Gold Experience's T (2.151.0): one whose own fly was swatted falls on their back
        dev.sangwoo.celestialfall.client.stand.GoldLife.turn(entity,delta,matrices);
        // Crazy Diamond's rush (2.170.1): whom its fists land on twisted and tipped back by each as it lands
        dev.sangwoo.celestialfall.client.stand.DiamondRushHits.turn(entity,delta,net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        // Crazy Diamond's R (2.171.0): thrown back with its blow, dragged home chest first, set down with a jolt
        dev.sangwoo.celestialfall.client.stand.DiamondPunch.turn(entity,delta,net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
        // Crazy Diamond's H (2.182.0): tipped back as the ground throws them up, yanked straight and crumpled as it slams them down
        dev.sangwoo.celestialfall.client.stand.DiamondBreak.turn(entity,delta,net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,entity.prevBodyYaw,entity.bodyYaw),matrices);
    }
}
