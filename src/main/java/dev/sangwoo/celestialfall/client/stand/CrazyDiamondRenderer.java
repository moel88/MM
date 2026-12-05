package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.CrazyDiamond;
import dev.sangwoo.celestialfall.stand.CrazyDiamondEntity;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws Crazy Diamond's figure (2.168.0): the body built from the skin the user sent (stands/crazy_diamond_mesh.bin,
 * {@link GoldExperienceMesh}: as Gold Experience's and Star Platinum's own looks are drawn), skinned with dual quaternions
 * by the bones' places as GeckoLib goes down its skeleton.
 */
public final class CrazyDiamondRenderer extends GeoEntityRenderer<CrazyDiamondEntity> {
    /** Its size: the top of its head (32 units) two blocks up, as Star Platinum's and Gold Experience's own looks'. */
    public static final float SCALE=1.0f;
    static final float SHADOW=.45f;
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
        drawn++;super.render(e,yaw,delta,matrices,buffers,light);
    }
    /** Where GeckoLib would draw a bone's cubes (it has none), the matrix that takes the body's rest pose to the screen for that bone is kept. */
    @Override public void renderCubesOfBone(MatrixStack matrices,GeoBone bone,VertexConsumer buffer,int light,int overlay,float red,float green,float blue,float alpha){
        var m=mesh();if(poses==null)places(m);
        int i=m.bone(bone.getName());if(i<0)return;
        poses[i].set(matrices.peek().getPositionMatrix());normals[i].set(matrices.peek().getNormalMatrix());seen[i]=true;
    }
    /** Goes down the skeleton (placing every bone), then draws the body skinned by those places. */
    @Override public void actuallyRender(MatrixStack matrices,CrazyDiamondEntity e,BakedGeoModel model,RenderLayer layer,VertexConsumerProvider buffers,VertexConsumer buffer,boolean reRender,float delta,int light,int overlay,float red,float green,float blue,float alpha){
        var m=mesh();if(poses==null)places(m);
        java.util.Arrays.fill(seen,false);
        super.actuallyRender(matrices,e,model,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);
        m.skin(poses,normals,seen);
        m.draw(buffer,light,overlay,red,green,blue,alpha,false,1,1);
    }
    private void places(GoldExperienceMesh m){
        int n=m.bones.length;poses=new Matrix4f[n];normals=new Matrix3f[n];seen=new boolean[n];
        for(int i=0;i<n;i++){poses[i]=new Matrix4f();normals[i]=new Matrix3f();}
    }
}
