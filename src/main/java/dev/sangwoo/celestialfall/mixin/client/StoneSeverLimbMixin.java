package dev.sangwoo.celestialfall.mixin.client;

import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stone Free's T (2.205.0, user request: "팔이나 다리를 절단후 ... 절단당한 부위는 10초뒤에 돌아와"): a two-legged body the
 * game poses itself (a zombie, a skeleton, a piglin) is drawn without the arm or the leg that is cut off, and where its
 * stump is is taken from the pose (StoneSever.hide). A player's body and the dummy's are posed by the mod's own models,
 * which do the same once their own pose is on (MotionPlayerModel, TrainingDummyModel); what a body wears is
 * GoldPartArmorMixin's.
 */
@Mixin(BipedEntityModel.class)
abstract class StoneSeverLimbMixin<T extends LivingEntity> {
    @Inject(method="setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V",at=@At("RETURN"))
    private void botand$noLimbCutOff(T entity,float limbAngle,float limbDistance,float animationProgress,float headYaw,float headPitch,CallbackInfo ci){
        if(dev.sangwoo.celestialfall.client.MapClient.enabled())dev.sangwoo.celestialfall.client.stand.StoneSever.hide((BipedEntityModel<?>)(Object)this,entity);
    }
}
