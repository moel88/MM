package dev.sangwoo.celestialfall.mixin.client;

import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.stand.StoneSever;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stone Free's T (2.205.0): where the arm or the leg of one of the game's own two-legged bodies is, taken once its whole
 * pose is on. Such a body's model adds to its pose after the two-legged model's own posing is done (a zombie holds its
 * arms out, a skeleton aims): the limb mixin (StoneSeverLimbMixin) sees only the first half of it, and the stump (where
 * the blood falls from, and where the part pops back with its light, 2.206.0) would be taken hanging down from the
 * shoulder, not where the arm is held (seen in the game on a husk, when a thread still drew the piece back, 2.205.0).
 * A body with joints (a player's, a boss's, the dummy's) is posed by the mod's own models, which tell where its limbs
 * are themselves.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class StoneSeverPoseMixin<T extends LivingEntity,M extends EntityModel<T>> {
    @Shadow protected M model;
    @Inject(method="render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/client/render/entity/model/EntityModel;setAngles(Lnet/minecraft/entity/Entity;FFFFF)V",shift=At.Shift.AFTER))
    private void botand$wholeLimbsPose(T entity,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider vertices,int light,CallbackInfo ci){
        if(MapClient.enabled()&&model instanceof BipedEntityModel<?> biped&&!(biped.rightArm.hasChild("elbow")&&biped.rightLeg.hasChild("knee")))StoneSever.capture(biped,entity);
    }
}
