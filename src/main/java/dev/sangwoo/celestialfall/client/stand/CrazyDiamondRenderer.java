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
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws Crazy Diamond's figure (2.168.0): the body built from the skin the user sent (stands/crazy_diamond_mesh.bin,
 * {@link GoldExperienceMesh}: as Gold Experience's and Star Platinum's own looks are drawn), skinned with dual quaternions
 * by the bones' places as GeckoLib goes down its skeleton. (2.170.0) A stand beside its user is drawn at the size,
 * solidity and colour of its look (see-through while it fades in or out, and for its afterimages), leaning about its
 * waist as it follows them, its shadow as dark as it is solid; an afterimage of its rush's flying arms draws only its arms'
 * triangles, each as strongly as its look shows it.
 */
public final class CrazyDiamondRenderer extends GeoEntityRenderer<CrazyDiamondEntity> {
    /** Its size: the top of its head (32 units) two blocks up, as Star Platinum's and Gold Experience's own looks'. */
    public static final float SCALE=1.0f;
    static final float SHADOW=.45f;
    /** (2.170.0) The height it leans about as it follows its user (blocks above its feet at its size): its hips, as Gold Experience's own look's. */
    static final float WAIST=13/16f*SCALE;
    static final String MESH="stands/crazy_diamond_mesh.bin";
    private static GoldExperienceMesh mesh;
    private Matrix4f[] poses;private Matrix3f[] normals;private boolean[] seen;
    /** For the capture tools: how many bodies have been drawn. */
    public static long drawn;

    public CrazyDiamondRenderer(EntityRendererFactory.Context context){
        super(context,new CrazyDiamondModel());withScale(SCALE);shadowRadius=SHADOW;
    }
    public static void initialize(){EntityRendererRegistry.register(CrazyDiamond.TYPE,CrazyDiamondRenderer::new);}
    static GoldExperienceMesh mesh(){if(mesh==null)mesh=GoldExperienceMesh.load(MESH,true);return mesh;}
    @Override public void render(CrazyDiamondEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light){
        drawn++;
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
        var m=mesh();if(poses==null)places(m);
        int i=m.bone(bone.getName());if(i<0)return;
        poses[i].set(matrices.peek().getPositionMatrix());normals[i].set(matrices.peek().getNormalMatrix());seen[i]=true;
    }
    /** Goes down the skeleton (placing every bone), then draws the body skinned by those places (only its arms for an afterimage of them). */
    @Override public void actuallyRender(MatrixStack matrices,CrazyDiamondEntity e,BakedGeoModel model,RenderLayer layer,VertexConsumerProvider buffers,VertexConsumer buffer,boolean reRender,float delta,int light,int overlay,float red,float green,float blue,float alpha){
        var m=mesh();if(poses==null)places(m);
        java.util.Arrays.fill(seen,false);
        super.actuallyRender(matrices,e,model,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);
        var look=e.look(delta);boolean armsOnly=look!=null&&look.armsOnly;
        m.skin(poses,normals,seen,armsOnly);
        // (2.181.0) its beatdown's rush from its own eyes: its arms alone, solid
        if(armsOnly&&look.solid)m.draw(buffer,light,overlay,red,green,blue,alpha,true,look.forearms,look.showL,look.showR,null);
        else if(armsOnly)m.drawAdded(buffer,light,overlay,red,green,blue,true,look.forearms,look.showL,look.showR);
        else m.draw(buffer,light,overlay,red,green,blue,alpha,false,1,1);
    }
    private void places(GoldExperienceMesh m){
        int n=m.bones.length;poses=new Matrix4f[n];normals=new Matrix3f[n];seen=new boolean[n];
        for(int i=0;i<n;i++){poses[i]=new Matrix4f();normals[i]=new Matrix3f();}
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
        if(look!=null&&look.afterimage)return StandAfterimage.of(texture);
        if(look!=null&&look.alpha<.999f)return RenderLayer.getEntityTranslucent(texture);
        return super.getRenderType(e,texture,buffers,delta);
    }
    @Override public Color getRenderColor(CrazyDiamondEntity e,float delta,int light){
        var look=e.look(delta);
        if(look==null)return super.getRenderColor(e,delta,light);
        // added light: how strongly it shows is in its colour
        if(look.armsOnly&&!look.solid)return Color.ofRGBA(look.red*look.alpha,look.green*look.alpha,look.blue*look.alpha,1f);
        return Color.ofRGBA(look.red,look.green,look.blue,look.alpha);
    }
}
