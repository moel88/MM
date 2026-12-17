package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.StoneFree;
import dev.sangwoo.celestialfall.stand.StoneFreeEntity;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws Stone Free's figure (2.189.0): the cubes of the model the user made, as GeckoLib draws a Bedrock model (the
 * game's own entity light on each face, the texture's texels as they are, nothing of ours added). (2.190.0) A stand beside
 * its user is the same model, drawn at the size, solidity and colour of its look (see-through while it fades in or out,
 * and for its afterimages), its whole body leaning about its hips as it follows them, its shadow as dark as it is solid;
 * once it is out and at rest that is its own size, fully solid, in its own colours. (2.197.0) Its stance and its idle are
 * the model's doing (StoneFreeModel turns the bones each frame); nothing of them is drawn here.
 */
public final class StoneFreeRenderer extends GeoEntityRenderer<StoneFreeEntity> {
    /** Its size: a unit of the model a sixteenth of a block, as it is built (the top of its head 31.68 units: 1.98 blocks; 2.198.0, the user's file V8). */
    public static final float SCALE=1.0f;
    static final float SHADOW=.45f;
    /** (2.190.0) The height it leans about as it follows its user (blocks above its feet at its size): its hips (the model's "body" bone: 12 units up in the user's file V8, 2.198.0; 12.44 in V4). */
    static final float WAIST=12f/16f*SCALE;
    /** For the capture tools: how many bodies have been drawn. */
    public static long drawn;

    public StoneFreeRenderer(EntityRendererFactory.Context context){
        super(context,new StoneFreeModel());withScale(SCALE);shadowRadius=SHADOW;
    }
    public static void initialize(){EntityRendererRegistry.register(StoneFree.TYPE,StoneFreeRenderer::new);}
    @Override public void render(StoneFreeEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light){
        drawn++;
        var look=e.look(delta);
        if(look==null){shadowOpacity=1;super.render(e,yaw,delta,matrices,buffers,light);return;}
        shadowOpacity=look.alpha*look.shadow;
        matrices.push();
        if(look.lean!=0||look.roll!=0){
            // forward is (-sin yaw, cos yaw): a turn about (up x forward) tips its head forward, one about forward tips it to its right
            double r=Math.toRadians(yaw);float fx=(float)-Math.sin(r),fz=(float)Math.cos(r);
            matrices.translate(0,WAIST*look.scale,0);
            matrices.multiply(new org.joml.Quaternionf().rotateAxis((float)Math.toRadians(look.lean),fz,0,-fx).rotateAxis((float)Math.toRadians(-look.roll),fx,0,fz));
            matrices.translate(0,-WAIST*look.scale,0);
        }
        matrices.scale(look.scale,look.scale,look.scale);
        super.render(e,yaw,delta,matrices,buffers,light);
        matrices.pop();
    }
    /** (2.190.0) A stand fading in or out, or an afterimage coming out or going back, is drawn see-through; otherwise as the figure is. */
    @Override public RenderLayer getRenderType(StoneFreeEntity e,Identifier texture,VertexConsumerProvider buffers,float delta){
        var look=e.look(delta);
        if(look!=null&&look.alpha<.999f)return RenderLayer.getEntityTranslucent(texture);
        return super.getRenderType(e,texture,buffers,delta);
    }
    @Override public Color getRenderColor(StoneFreeEntity e,float delta,int light){
        var look=e.look(delta);
        if(look==null)return super.getRenderColor(e,delta,light);
        return Color.ofRGBA(look.red,look.green,look.blue,look.alpha);
    }
}
