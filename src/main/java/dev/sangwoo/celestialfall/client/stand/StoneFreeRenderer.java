package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.StoneFree;
import dev.sangwoo.celestialfall.stand.StoneFreeEntity;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws Stone Free's figure (2.189.0): the cubes of the model the user made, as GeckoLib draws a Bedrock model (the
 * game's own entity light on each face, the texture's texels as they are, nothing of ours added).
 */
public final class StoneFreeRenderer extends GeoEntityRenderer<StoneFreeEntity> {
    /** Its size: a unit of the model a sixteenth of a block, as it is built (the top of its head 32.49 units: 2.03 blocks). */
    public static final float SCALE=1.0f;
    static final float SHADOW=.45f;
    /** For the capture tools: how many bodies have been drawn. */
    public static long drawn;

    public StoneFreeRenderer(EntityRendererFactory.Context context){
        super(context,new StoneFreeModel());withScale(SCALE);shadowRadius=SHADOW;
    }
    public static void initialize(){EntityRendererRegistry.register(StoneFree.TYPE,StoneFreeRenderer::new);}
    @Override public void render(StoneFreeEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light){
        drawn++;super.render(e,yaw,delta,matrices,buffers,light);
    }
}
