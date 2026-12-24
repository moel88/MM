package dev.sangwoo.celestialfall.mixin.client;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * X Chara's G's strange space (2.112.0, XCharaClient): its two are drawn there in full light (it has no sun nor shade;
 * where they really stand is no matter, nor where the one marked is shown hanging, which may be in a hill).
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class XCharaSpaceMixin {
    @Inject(method="getLight",at=@At("RETURN"),cancellable=true)
    private <E extends Entity> void botand$spaceLight(E entity,float tickDelta,CallbackInfoReturnable<Integer> ci){
        int light=dev.sangwoo.celestialfall.client.xchara.XCharaClient.light(entity);
        // (2.177.0; 2.181.0) and Crazy Diamond's beatdown's painted shots
        if(light<0)light=dev.sangwoo.celestialfall.client.stand.DiamondStage.light(entity);
        // (2.212.0) and Stone Free's
        if(light<0)light=dev.sangwoo.celestialfall.client.stand.StoneStage.light(entity);
        // (2.236.0) and everyone in the time King Crimson erased, as its user sees them
        if(light<0){int own=ci.getReturnValueI(),there=dev.sangwoo.celestialfall.client.stand.CrimsonVoid.light(entity,own);if(there!=own)light=there;}
        if(light>=0)ci.setReturnValue(light);
        // (2.243.0) whoever is by King Crimson's hand as it lands on the one it counters: black in its impact frame
        else{int own=ci.getReturnValueI(),there=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.light(entity,tickDelta,own);if(there!=own)ci.setReturnValue(there);}
    }
    /** (2.243.0) And drawn black in it whatever the light is (CrimsonCounter.body). */
    @ModifyVariable(method="render",at=@At("HEAD"),argsOnly=true)
    private <E extends Entity> VertexConsumerProvider botand$black(VertexConsumerProvider own,E entity,double x,double y,double z,float yaw,float tickDelta,MatrixStack matrices,VertexConsumerProvider vertices,int light){
        return dev.sangwoo.celestialfall.client.stand.CrimsonCounter.body(entity,tickDelta,own);
    }
}
