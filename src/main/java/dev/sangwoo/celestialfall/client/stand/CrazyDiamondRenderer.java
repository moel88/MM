package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.CrazyDiamond;
import dev.sangwoo.celestialfall.stand.CrazyDiamondEntity;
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
 * Draws Crazy Diamond's figure (2.168.0) in its skin (2.229.0, {@link DiamondSkin}: its own look, sculpted out of blocks, or
 * the body built from the skin the user sent): its body ({@link GoldExperienceMesh}, as Gold Experience's and Star
 * Platinum's are) skinned with dual quaternions by the bones' places as GeckoLib goes down its skeleton. (2.170.0) A stand
 * beside its user is drawn at the size, solidity and colour of its look (see-through while it fades in or out, and for its
 * afterimages), leaning about its waist as it follows them, its shadow as dark as it is solid; an afterimage of its rush's
 * flying arms draws only its arms' triangles, each as strongly as its look shows it.
 */
public final class CrazyDiamondRenderer extends GeoEntityRenderer<CrazyDiamondEntity> {
    /** Its size in either skin: the top of its head 1.97 blocks up (31.5 units), its skin "픽셀"'s two (32). */
    public static final float SCALE=1.0f;
    static final float SHADOW=.45f;
    /** (2.170.0) The height it leans about as it follows its user (blocks above its feet at its size): its hips (13 units up in either skin), as Gold Experience's own look's. */
    static final float WAIST=13/16f*SCALE;
    private final java.util.EnumMap<DiamondSkin,CrazyDiamondModel> models=new java.util.EnumMap<>(DiamondSkin.class);
    /** The model of the body being drawn (GeckoLib asks for it as it draws). */
    private CrazyDiamondModel current;
    /** Per skin: its body, and each bone's place this frame (null until it is first drawn). */
    private final java.util.EnumMap<DiamondSkin,Skinning> skinnings=new java.util.EnumMap<>(DiamondSkin.class);
    private record Skinning(GoldExperienceMesh mesh,Matrix4f[] poses,Matrix3f[] normals,boolean[] seen){}
    /** (2.229.0) The world's up as the body being drawn has it (GoldExperienceMesh.up). */
    private final org.joml.Vector3f up=new org.joml.Vector3f(0,1,0);
    /** For the capture tools: how many bodies have been drawn in each skin (by its ordinal). */
    public static final long[] DRAWN=new long[DiamondSkin.values().length];

    public CrazyDiamondRenderer(EntityRendererFactory.Context context){
        super(context,new CrazyDiamondModel(DiamondSkin.ORIGINAL));
        models.put(DiamondSkin.ORIGINAL,(CrazyDiamondModel)super.getGeoModel());
        for(var skin:DiamondSkin.values())if(skin!=DiamondSkin.ORIGINAL)models.put(skin,new CrazyDiamondModel(skin));
        current=models.get(DiamondSkin.ORIGINAL);withScale(SCALE);shadowRadius=SHADOW;
    }
    public static void initialize(){EntityRendererRegistry.register(CrazyDiamond.TYPE,CrazyDiamondRenderer::new);}
    @Override public GeoModel<CrazyDiamondEntity> getGeoModel(){return current!=null?current:super.getGeoModel();}
    /** The skin a body is drawn in: a stand's its user's (DiamondPuppet), the figure's its own. */
    static DiamondSkin skin(CrazyDiamondEntity e){return DiamondSkin.of(e.skin());}
    @Override public void render(CrazyDiamondEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light){
        var skin=skin(e);current=models.get(skin);DRAWN[skin.ordinal()]++;GoldExperienceMesh.up(matrices,up);
        var look=e.look(delta);
        if(look==null){shadowOpacity=1;super.render(e,yaw,delta,matrices,buffers,light);return;}
        shadowOpacity=look.alpha*look.shadow;
        matrices.push();
        // (2.181.0) one of the fists its beatdown's rush shoots from its own eyes: the whole body taken about its feet
        // (turned onto the fist's flight and made smaller: its normals by the inverse's transpose, of the determinant
        // MatrixStack.scale keeps)
        if(look.frame!=null){
            var top=matrices.peek();top.getPositionMatrix().mul(new org.joml.Matrix4f(look.frame));
            var n=new org.joml.Matrix3f(look.frame).invert().transpose();
            n.scale((float)Math.cbrt(Math.abs(look.frame.determinant())));top.getNormalMatrix().mul(n);
        }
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
    /** Where GeckoLib would draw a bone's cubes (it has none), the matrix that takes the body's rest pose to the screen for that bone is kept. */
    @Override public void renderCubesOfBone(MatrixStack matrices,GeoBone bone,VertexConsumer buffer,int light,int overlay,float red,float green,float blue,float alpha){
        var k=skinning(current.skin);int i=k.mesh.bone(bone.getName());if(i<0)return;
        k.poses[i].set(matrices.peek().getPositionMatrix());k.normals[i].set(matrices.peek().getNormalMatrix());k.seen[i]=true;
    }
    /** Goes down the skeleton (placing every bone), then draws the body skinned by those places (only its arms for an afterimage of them). */
    @Override public void actuallyRender(MatrixStack matrices,CrazyDiamondEntity e,BakedGeoModel model,RenderLayer layer,VertexConsumerProvider buffers,VertexConsumer buffer,boolean reRender,float delta,int light,int overlay,float red,float green,float blue,float alpha){
        var k=skinning(current.skin);var m=k.mesh;java.util.Arrays.fill(k.seen,false);
        super.actuallyRender(matrices,e,model,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);
        var look=e.look(delta);boolean armsOnly=look!=null&&look.armsOnly;
        m.skin(k.poses,k.normals,k.seen,armsOnly,up);
        // (2.181.0) its beatdown's rush from its own eyes: its arms alone, solid
        if(armsOnly&&look.solid)m.draw(buffer,light,overlay,red,green,blue,alpha,true,look.forearms,look.showL,look.showR,null);
        else if(armsOnly)m.drawAdded(buffer,light,overlay,red,green,blue,true,look.forearms,look.showL,look.showR);
        else m.draw(buffer,light,overlay,red,green,blue,alpha,false,1,1);
    }
    private Skinning skinning(DiamondSkin skin){
        var k=skinnings.get(skin);if(k!=null)return k;
        var mesh=GoldExperienceMesh.get(skin);int n=mesh.bones.length;
        var poses=new Matrix4f[n];var normals=new Matrix3f[n];
        for(int i=0;i<n;i++){poses[i]=new Matrix4f();normals[i]=new Matrix3f();}
        k=new Skinning(mesh,poses,normals,new boolean[n]);skinnings.put(skin,k);return k;
    }
    /**
     * (2.170.0) A stand fading in or out, or an afterimage coming out or going back, is drawn see-through; an afterimage
     * of its rush's flying arms is drawn as added light, lit by itself (its armour is dark steel: see-through over the
     * world it read as dark smoke in the first test shots, added it reads as pale pink light).
     */
    @Override public RenderLayer getRenderType(CrazyDiamondEntity e,Identifier texture,VertexConsumerProvider buffers,float delta){
        var look=e.look(delta);
        if(look!=null&&look.armsOnly&&!look.solid)return RenderLayer.getEyes(texture);
        // (2.223.0) an afterimage of its basic attack's strikes, or as it comes out or goes back: see-through, leaving no
        // depth (StandAfterimage)
        // (2.229.0) a body sculpted out of blocks: only the outsides of its faces
        boolean sculpted=current.skin.sculpted;
        if(look!=null&&look.afterimage)return StandAfterimage.of(texture,sculpted);
        if(look!=null&&look.alpha<.999f)return sculpted?RenderLayer.getEntityTranslucentCull(texture):RenderLayer.getEntityTranslucent(texture);
        return sculpted?RenderLayer.getEntityCutout(texture):super.getRenderType(e,texture,buffers,delta);
    }
    @Override public Color getRenderColor(CrazyDiamondEntity e,float delta,int light){
        var look=e.look(delta);
        if(look==null)return super.getRenderColor(e,delta,light);
        // added light: how strongly it shows is in its colour
        if(look.armsOnly&&!look.solid)return Color.ofRGBA(look.red*look.alpha,look.green*look.alpha,look.blue*look.alpha,1f);
        return Color.ofRGBA(look.red,look.green,look.blue,look.alpha);
    }
}
