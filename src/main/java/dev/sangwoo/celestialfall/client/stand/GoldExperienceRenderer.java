package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.GoldExperience;
import dev.sangwoo.celestialfall.stand.GoldExperienceEntity;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws Gold Experience's figure (2.145.0) in its skin (2.156.0, {@link GoldSkin}): a body made of triangles ({@link
 * GoldExperienceMesh}: its own look, since 2.228.0 sculpted out of blocks, the skin "픽셀", the body from the skin the user
 * sent, and the skin "고퀄리티", the model the user sent) skinned by the bones' places as GeckoLib goes down its skeleton; the skin "클래식", the box-built
 * figure, as GeckoLib draws its cubes. Each body is drawn with its skin's model, size and shadow (a stand by its user's
 * skin, the figure by its own).
 */
public final class GoldExperienceRenderer extends GeoEntityRenderer<GoldExperienceEntity> {
    private final java.util.EnumMap<GoldSkin,GoldExperienceModel> models=new java.util.EnumMap<>(GoldSkin.class);
    /** The model of the body being drawn (GeckoLib asks for it as it draws). */
    private GoldExperienceModel current;
    /** Per skin made of triangles: its body, and each bone's place this frame (null until it is first drawn). */
    private final java.util.EnumMap<GoldSkin,Skinning> skinnings=new java.util.EnumMap<>(GoldSkin.class);
    private record Skinning(GoldExperienceMesh mesh,Matrix4f[] poses,Matrix3f[] normals,boolean[] seen){}
    /** (2.229.0) The world's up as the body being drawn has it (GoldExperienceMesh.up). */
    private final org.joml.Vector3f up=new org.joml.Vector3f(0,1,0);
    /**
     * (2.166.0) The user whose stand's body itself is being drawn, its right hand's place told as it is (GoldPresence,
     * for the flower in its palm: GoldIdleFx); null for any other body (an afterimage, the figure).
     */
    static java.util.UUID recording;
    /** For the capture tools: how many bodies have been drawn in each skin (2.156.0, by its ordinal). */
    public static final long[] DRAWN=new long[GoldSkin.values().length];
    public GoldExperienceRenderer(EntityRendererFactory.Context context){
        super(context,new GoldExperienceModel(GoldSkin.ORIGINAL));
        models.put(GoldSkin.ORIGINAL,(GoldExperienceModel)super.getGeoModel());
        for(var skin:GoldSkin.values())if(skin!=GoldSkin.ORIGINAL)models.put(skin,new GoldExperienceModel(skin));
        current=models.get(GoldSkin.ORIGINAL);withScale(GoldSkin.ORIGINAL.scale);shadowRadius=GoldSkin.ORIGINAL.shadow;
    }
    public static void initialize(){EntityRendererRegistry.register(GoldExperience.TYPE,GoldExperienceRenderer::new);}
    @Override public GeoModel<GoldExperienceEntity> getGeoModel(){return current!=null?current:super.getGeoModel();}
    /** The skin a body is drawn in: a stand's its user's (GoldPuppet), the figure's its own. */
    static GoldSkin skin(GoldExperienceEntity e){return GoldSkin.of(e.skin());}
    /**
     * (2.146.0) A stand beside its user is drawn at the size, solidity and colour of its look (see-through while it
     * fades in or out, and for its afterimages), leaning about its waist as it follows them; its shadow as dark as it
     * is solid. The figure ("/botand gold") has no look and is drawn as it is.
     */
    @Override public void render(GoldExperienceEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light){
        var skin=skin(e);current=models.get(skin);withScale(skin.scale);shadowRadius=skin.shadow;DRAWN[skin.ordinal()]++;GoldExperienceMesh.up(matrices,up);
        var look=e.look(delta);
        if(look==null){shadowOpacity=1;super.render(e,yaw,delta,matrices,buffers,light);return;}
        shadowOpacity=look.alpha*look.shadow;
        matrices.push();
        if(look.lean!=0||look.roll!=0){
            // forward is (-sin yaw, cos yaw): a turn about (up x forward) tips its head forward, one about forward tips it to its right
            double r=Math.toRadians(yaw);float fx=(float)-Math.sin(r),fz=(float)Math.cos(r);
            matrices.translate(0,skin.waist*look.scale,0);
            matrices.multiply(new org.joml.Quaternionf().rotateAxis((float)Math.toRadians(look.lean),fz,0,-fx).rotateAxis((float)Math.toRadians(-look.roll),fx,0,fz));
            matrices.translate(0,-skin.waist*look.scale,0);
        }
        matrices.scale(look.scale,look.scale,look.scale);
        super.render(e,yaw,delta,matrices,buffers,light);
        matrices.pop();
    }
    /**
     * The box-built figure: an afterimage of the rush's arms (2.147.0) draws each arm, from its shoulder down, as strongly
     * as its look shows it: the arm striking out, not the one drawn back (as Star Platinum's do).
     */
    @Override public void renderRecursively(MatrixStack matrices,GoldExperienceEntity e,GeoBone bone,RenderLayer layer,VertexConsumerProvider buffers,VertexConsumer buffer,boolean reRender,float delta,int light,int overlay,float red,float green,float blue,float alpha){
        String name=bone.getName();
        if(current.skin.mesh==null&&(name.equals("left_arm")||name.equals("right_arm"))){var look=e.look(delta);if(look!=null&&look.armsOnly)alpha*=name.equals("left_arm")?look.showL:look.showR;}
        super.renderRecursively(matrices,e,bone,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);
    }
    /**
     * The box-built figure's cubes are drawn as GeckoLib draws them. (2.155.0) A body made of triangles: where GeckoLib
     * would draw a bone's cubes it is placed as the body needs it, the matrix that takes the model's rest pose to the screen
     * for that bone kept for {@link #actuallyRender}.
     */
    @Override public void renderCubesOfBone(MatrixStack matrices,GeoBone bone,VertexConsumer buffer,int light,int overlay,float red,float green,float blue,float alpha){
        if(current.skin.mesh==null){super.renderCubesOfBone(matrices,bone,buffer,light,overlay,red,green,blue,alpha);return;}
        var k=skinning(current.skin);int i=k.mesh.bone(bone.getName());
        if(i<0)return;
        k.poses[i].set(matrices.peek().getPositionMatrix());k.normals[i].set(matrices.peek().getNormalMatrix());k.seen[i]=true;
    }
    /**
     * A body made of triangles: goes down the skeleton (placing every bone), then draws the body skinned by those places.
     * An afterimage of the rush's arms (2.147.0) draws each arm, from its shoulder down, as strongly as its look shows it.
     */
    @Override public void actuallyRender(MatrixStack matrices,GoldExperienceEntity e,BakedGeoModel model,RenderLayer layer,VertexConsumerProvider buffers,VertexConsumer buffer,boolean reRender,float delta,int light,int overlay,float red,float green,float blue,float alpha){
        if(current.skin.mesh==null){super.actuallyRender(matrices,e,model,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);return;}
        var k=skinning(current.skin);java.util.Arrays.fill(k.seen,false);
        super.actuallyRender(matrices,e,model,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);
        var look=e.look(delta);boolean armsOnly=look!=null&&look.armsOnly;
        k.mesh.skin(k.poses,k.normals,k.seen,false,up);
        k.mesh.draw(buffer,light,overlay,red,green,blue,alpha,armsOnly,armsOnly?look.showL:1,armsOnly?look.showR:1);
        if(recording!=null&&!armsOnly)tellHand(k,recording);
    }
    /**
     * (2.166.0) Where the right hand is drawn (the middle of what it alone carries, its bone's place as GeckoLib went down
     * the skeleton: the view's frame), told in the world (the view's turn undone, from the camera): the flower in its
     * palm (GoldIdleFx) is in the hand it holds out to its right.
     */
    private static void tellHand(Skinning k,java.util.UUID owner){
        int h=k.mesh.bone("right_hand");if(h<0||!k.seen[h])return;
        float[] c=k.mesh.centre(h);if(c==null)return;
        var v=k.poses[h].transformPosition(new org.joml.Vector3f(c[0],c[1],c[2]));
        var r=new org.joml.Matrix3f(com.mojang.blaze3d.systems.RenderSystem.getInverseViewRotationMatrix()).transform(v);
        var cam=net.minecraft.client.MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        GoldPresence.handDrawn(owner,new net.minecraft.util.math.Vec3d(cam.x+r.x,cam.y+r.y,cam.z+r.z));
    }
    private Skinning skinning(GoldSkin skin){
        var k=skinnings.get(skin);if(k!=null)return k;
        var mesh=GoldExperienceMesh.get(skin);int n=mesh.bones.length;
        var poses=new Matrix4f[n];var normals=new Matrix3f[n];
        for(int i=0;i<n;i++){poses[i]=new Matrix4f();normals[i]=new Matrix3f();}
        k=new Skinning(mesh,poses,normals,new boolean[n]);skinnings.put(skin,k);return k;
    }
    @Override public RenderLayer getRenderType(GoldExperienceEntity e,Identifier texture,VertexConsumerProvider buffers,float delta){
        var look=e.look(delta);
        // (2.223.0) an afterimage as it comes out or goes back: see-through, leaving no depth (StandAfterimage)
        // (2.228.0) a body sculpted out of blocks: only the outsides of its faces
        boolean sculpted=current.skin.sculpted;
        if(look!=null&&look.afterimage)return StandAfterimage.of(texture,sculpted);
        if(look!=null&&look.alpha<.999f)return look.ghost||sculpted?RenderLayer.getEntityTranslucentCull(texture):RenderLayer.getEntityTranslucent(texture);
        return sculpted?RenderLayer.getEntityCutout(texture):super.getRenderType(e,texture,buffers,delta);
    }
    @Override public Color getRenderColor(GoldExperienceEntity e,float delta,int light){
        var look=e.look(delta);
        return look==null?super.getRenderColor(e,delta,light):Color.ofRGBA(look.red,look.green,look.blue,look.alpha);
    }
}
