package dev.sangwoo.celestialfall.mixin.client;

import dev.sangwoo.celestialfall.client.stand.StoneBodyHoles;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * (2.202.0) The holes a basic attack goes through in the body of Stone Free's user (its Y tapped: StoneBodyHoles). While
 * one is open their body is drawn with a layer of its own, whose shader cuts the holes out of the torso; right after the
 * body is given to be drawn the shader is told where this body's holes are, and the body is drawn at once (the next
 * body's holes are its own). Only where bodies are drawn straight away as they come (not gathered for a glowing outline
 * or for the aura's mask); elsewhere the body is drawn whole, as it always is.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class StoneBodyHoleMixin<T extends LivingEntity,M extends EntityModel<T>> {
    @Shadow protected M model;
    @Unique private boolean botand$straight;
    @Unique private float botand$delta;
    @Unique private RenderLayer botand$cut;

    @Inject(method="render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",at=@At("HEAD"))
    private void botand$holesBegin(T entity,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider vertices,int light,CallbackInfo ci){
        botand$straight=vertices instanceof VertexConsumerProvider.Immediate&&!StoneBodyHoles.masked();
        botand$delta=delta;botand$cut=null;
        StoneBodyHoles.cutting(false);
    }
    @SuppressWarnings("unchecked")
    @Inject(method="getRenderLayer",at=@At("RETURN"),cancellable=true)
    private void botand$holedLayer(T entity,boolean showBody,boolean translucent,boolean showOutline,CallbackInfoReturnable<RenderLayer> cir){
        if(!botand$straight||!showBody||translucent||cir.getReturnValue()==null||!(entity instanceof AbstractClientPlayerEntity player))return;
        if(!(model instanceof BipedEntityModel<?>))return;
        var layer=StoneBodyHoles.layer(player,botand$delta,((EntityRenderer<T>)(Object)this).getTexture(entity));
        if(layer==null)return;
        botand$cut=layer;
        cir.setReturnValue(layer);
    }
    @Inject(method="render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/client/render/entity/model/EntityModel;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;IIFFFF)V",shift=At.Shift.AFTER))
    private void botand$holesTold(T entity,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider vertices,int light,CallbackInfo ci){
        var layer=botand$cut;botand$cut=null;
        if(layer==null||!(entity instanceof AbstractClientPlayerEntity player)||!(model instanceof BipedEntityModel<?> body)||!(vertices instanceof VertexConsumerProvider.Immediate now))return;
        StoneBodyHoles.tell(matrices,body,player,delta);
        now.draw(layer);
        StoneBodyHoles.cutting(true);
    }
}
