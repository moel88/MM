package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimson;
import dev.sangwoo.celestialfall.stand.KingCrimsonEntity;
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
 * Draws King Crimson's figure (2.225.0): the body sculpted out of blocks (2.226.0: stands/king_crimson_mesh.bin, {@link
 * GoldExperienceMesh}: as Crazy Diamond's is drawn), skinned with dual quaternions by the bones' places as GeckoLib goes
 * down its skeleton. Its eyes shine in the dark (GoldExperienceMesh.quadShines).
 */
public final class KingCrimsonRenderer extends GeoEntityRenderer<KingCrimsonEntity> {
    /** Its size: the top of its head (32 units) two blocks up, as the other stands'. */
    public static final float SCALE=1.0f;
    static final float SHADOW=.45f;
    static final String MESH="stands/king_crimson_mesh.bin";
    private static GoldExperienceMesh mesh;
    private Matrix4f[] poses;private Matrix3f[] normals;private boolean[] seen;
    /** (2.229.0) The world's up as the body being drawn has it (GoldExperienceMesh.up). */
    private final org.joml.Vector3f up=new org.joml.Vector3f(0,1,0);
    /** For the capture tools: how many bodies have been drawn. */
    public static long drawn;

    public KingCrimsonRenderer(EntityRendererFactory.Context context){
        super(context,new KingCrimsonModel());withScale(SCALE);shadowRadius=SHADOW;
    }
    public static void initialize(){EntityRendererRegistry.register(KingCrimson.TYPE,KingCrimsonRenderer::new);}
    static GoldExperienceMesh mesh(){if(mesh==null){mesh=GoldExperienceMesh.load(MESH,true);mesh.painted=true;}return mesh;}
    @Override public void render(KingCrimsonEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light){
        drawn++;GoldExperienceMesh.up(matrices,up);super.render(e,yaw,delta,matrices,buffers,light);
    }
    /** Where GeckoLib would draw a bone's cubes (it has none), the matrix that takes the body's rest pose to the screen for that bone is kept. */
    @Override public void renderCubesOfBone(MatrixStack matrices,GeoBone bone,VertexConsumer buffer,int light,int overlay,float red,float green,float blue,float alpha){
        var m=mesh();if(poses==null)places(m);
        int i=m.bone(bone.getName());if(i<0)return;
        poses[i].set(matrices.peek().getPositionMatrix());normals[i].set(matrices.peek().getNormalMatrix());seen[i]=true;
    }
    /** Goes down the skeleton (placing every bone), then draws the body skinned by those places. */
    @Override public void actuallyRender(MatrixStack matrices,KingCrimsonEntity e,BakedGeoModel model,RenderLayer layer,VertexConsumerProvider buffers,VertexConsumer buffer,boolean reRender,float delta,int light,int overlay,float red,float green,float blue,float alpha){
        var m=mesh();if(poses==null)places(m);
        java.util.Arrays.fill(seen,false);
        super.actuallyRender(matrices,e,model,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);
        m.skin(poses,normals,seen,false,up);
        m.draw(buffer,light,overlay,red,green,blue,alpha,false,1,1);
    }
    private void places(GoldExperienceMesh m){
        int n=m.bones.length;poses=new Matrix4f[n];normals=new Matrix3f[n];seen=new boolean[n];
        for(int i=0;i<n;i++){poses[i]=new Matrix4f();normals[i]=new Matrix3f();}
    }
}
