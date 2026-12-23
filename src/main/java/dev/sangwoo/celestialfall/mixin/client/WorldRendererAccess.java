package dev.sangwoo.celestialfall.mixin.client;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** (2.236.0) One layer of the world's blocks drawn when it is asked for (CrimsonVoid: the water, into the picture of the world that breaks up). */
@Mixin(WorldRenderer.class)
public interface WorldRendererAccess {
    @Invoker("renderLayer")
    void botand$renderLayer(RenderLayer layer,MatrixStack matrices,double x,double y,double z,Matrix4f projection);
}
