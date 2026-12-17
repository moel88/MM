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
 * the model's doing (StoneFreeModel turns the bones each frame); nothing of them is drawn here. (2.199.0) An afterimage of
 * its rush's flying arms is the same model with only its arms' cubes drawn, as added light lit by itself (the game's own
 * layer for glowing eyes: over the world's light a see-through arm reads as dark smoke), each arm as strong as its look
 * says.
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
    /** (2.199.0) The look of the body being drawn (null: the figure, or none is). */
    private dev.sangwoo.celestialfall.stand.StoneFreeLook drawing;
    @Override public void render(StoneFreeEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light){
        drawn++;
        var look=e.look(delta);
        drawing=look;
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
        drawing=null;
    }
    /** (2.199.0) Which arm this bone is of (0 left, 1 right; -1: none of either). */
    static int arm(software.bernie.geckolib.cache.object.GeoBone bone){
        for(var b=bone;b!=null;b=b.getParent()){
            if(b.getName().equals("left_arm"))return 0;
            if(b.getName().equals("right_arm"))return 1;
        }
        return -1;
    }
    /** (2.199.0) A body drawn as its arms alone: no cube of any other bone, each arm's as strong as it shows. */
    @Override public void renderCubesOfBone(MatrixStack matrices,software.bernie.geckolib.cache.object.GeoBone bone,net.minecraft.client.render.VertexConsumer buffer,int light,int overlay,float red,float green,float blue,float alpha){
        var look=drawing;
        if(look!=null&&look.armsOnly){
            int arm=arm(bone);if(arm<0)return;
            float show=arm==0?look.showL:look.showR;if(show<=.003f)return;
            red*=show;green*=show;blue*=show;
        }
        super.renderCubesOfBone(matrices,bone,buffer,light,overlay,red,green,blue,alpha);
    }
    /** (2.190.0) A stand fading in or out, or an afterimage coming out or going back, is drawn see-through; otherwise as the figure is. */
    @Override public RenderLayer getRenderType(StoneFreeEntity e,Identifier texture,VertexConsumerProvider buffers,float delta){
        var look=e.look(delta);
        // (2.199.0) its rush's flying arms: added light, lit by themselves
        if(look!=null&&look.armsOnly)return RenderLayer.getEyes(texture);
        if(look!=null&&look.alpha<.999f)return RenderLayer.getEntityTranslucent(texture);
        return super.getRenderType(e,texture,buffers,delta);
    }
    @Override public Color getRenderColor(StoneFreeEntity e,float delta,int light){
        var look=e.look(delta);
        if(look==null)return super.getRenderColor(e,delta,light);
        // (2.199.0) added light is as strong as its colour: its strength is in the colour, not in how solid it is
        if(look.armsOnly)return Color.ofRGBA(look.red*look.alpha,look.green*look.alpha,look.blue*look.alpha,1f);
        return Color.ofRGBA(look.red,look.green,look.blue,look.alpha);
    }
}
