package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimson;
import dev.sangwoo.celestialfall.stand.KingCrimsonEntity;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws King Crimson's figure (2.225.0): the body sculpted out of blocks (2.226.0: stands/king_crimson_mesh.bin, {@link
 * GoldExperienceMesh}: as Crazy Diamond's is drawn), skinned with dual quaternions by the bones' places as GeckoLib goes
 * down its skeleton. Its eyes shine in the dark (GoldExperienceMesh.quadShines). (2.232.0) It is drawn as its look says
 * ({@link CrimsonFigure}), and after it the phantoms of it there are this frame ({@link StandPhantoms}): the same body
 * posed as each of them stands. (2.234.0) It is wrapped in King Crimson's aura ({@link #bearers}, {@link StandAuraLayer}).
 * (2.235.0) A user's stand beside them ({@link CrimsonPuppet}) is drawn the same way, as the look and the phantoms given
 * it say ({@link CrimsonPresence}, whose its aura is), its whole body leaning as it follows them.
 */
public final class KingCrimsonRenderer extends GeoEntityRenderer<KingCrimsonEntity> {
    /** Its size: the top of its head (32 units) two blocks up, as the other stands'. */
    public static final float SCALE=1.0f;
    static final float SHADOW=.45f;
    /** (2.235.0) Where its whole body leans about as it follows its user (blocks up from its feet: its hips'). */
    static final float WAIST=13/16f*SCALE;
    static final String MESH="stands/king_crimson_mesh.bin";
    private static GoldExperienceMesh mesh;
    private Matrix4f[] poses;private Matrix3f[] normals;private boolean[] seen;
    /** (2.229.0) The world's up as the body being drawn has it (GoldExperienceMesh.up). */
    private final org.joml.Vector3f up=new org.joml.Vector3f(0,1,0);
    /** For the capture tools: how many bodies have been drawn. */
    public static long drawn;

    /** (2.232.0) The colour of its phantoms: its crimson. */
    static final float RED=.8f,GREEN=.03f,BLUE=.157f;
    /** The look of the body being drawn, and its phantoms' this frame. */
    private final KingCrimsonLook look=new KingCrimsonLook();private final List<KingCrimsonLook> phantoms=new ArrayList<>();
    private final KingCrimsonModel body;
    /** (2.234.0) A figure drawn this frame, whose aura goes round it: how strong, how much brighter it burns, the seconds since it erased time itself, how far its body has glided from where it stands. */
    private record Shown(KingCrimsonEntity body,float strength,float flare,float cut,Vec3d off){}
    private static final List<Shown> SHOWN=new ArrayList<>();

    public KingCrimsonRenderer(EntityRendererFactory.Context context){
        super(context,new KingCrimsonModel());body=(KingCrimsonModel)getGeoModel();withScale(SCALE);shadowRadius=SHADOW;
    }
    public static void initialize(){
        EntityRendererRegistry.register(KingCrimson.TYPE,KingCrimsonRenderer::new);
        WorldRenderEvents.START.register(c->SHOWN.clear());
    }
    /**
     * (2.234.0, user request: "나 자러갈거니까 킹크림슨 아우라 까지 만들어놔 질문은 하지 말고") The auras round the figures drawn this
     * frame: so far King Crimson is only its figure, and this is where its aura is seen. None round one stopped in a time stop.
     */
    static void bearers(List<StandAuraLayer.Bearer> into){
        for(var s:SHOWN)if(s.strength()>=.01f&&!s.body().isInvisible()&&!StandTimeStop.stopped(s.body()))
            into.add(StandAuraLayer.Bearer.figure(s.body(),s.strength(),StandAuraLayer.Look.CRIMSON,s.flare(),s.off(),s.cut()));
    }
    static GoldExperienceMesh mesh(){if(mesh==null){mesh=GoldExperienceMesh.load(MESH,true);mesh.painted=true;}return mesh;}
    @Override public void render(KingCrimsonEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light){
        drawn++;GoldExperienceMesh.up(matrices,up);
        // (2.235.0) a user's stand: as it was given to be drawn; a figure: as its stance and its age have it
        var stand=e instanceof CrimsonPuppet p?p:null;
        if(stand!=null){look.set(stand.look);phantoms.clear();phantoms.addAll(stand.phantoms);}
        else{CrimsonFigure.look(e,delta,look);CrimsonFigure.phantoms(e,delta,look,phantoms);}
        body.look=look;body.seconds=CrimsonFigure.seconds(e,delta);shadowOpacity=look.alpha*look.shadow;
        if(look.alpha<.003f)return;
        // (how far an act has its body glided from where the entity is: its shadow and its aura go with it)
        var off=Vec3d.ZERO;
        if(look.act>=0||look.skill>=0){var at=body.glided(look).rotateY((float)Math.toRadians(180-MathHelper.lerpAngleDegrees(delta,e.prevBodyYaw,e.bodyYaw)));off=new Vec3d(at.x,0,at.z);}
        if(stand!=null)stand.off=off;
        else if(!StandAuraLayer.masking)SHOWN.add(new Shown(e,look.alpha,CrimsonFigure.flare(e,delta,look),CrimsonFigure.cut(look),off));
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
        // (the game draws its shadow next, where the entity is)
        if(!dispatcher.shouldRenderHitboxes())matrices.translate(off.x,0,off.z);
    }
    /** Solid it is drawn as a block is; fading in, see-through, the outsides of its faces alone. */
    @Override public RenderLayer getRenderType(KingCrimsonEntity e,Identifier texture,VertexConsumerProvider buffers,float delta){
        if(look.afterimage)return StandAfterimage.of(texture,true);
        return look.alpha<.999f?RenderLayer.getEntityTranslucentCull(texture):RenderLayer.getEntityCutout(texture);
    }
    @Override public Color getRenderColor(KingCrimsonEntity e,float delta,int light){return Color.ofRGBA(look.red,look.green,look.blue,look.alpha);}
    /** Where GeckoLib would draw a bone's cubes (it has none), the matrix that takes the body's rest pose to the screen for that bone is kept. */
    @Override public void renderCubesOfBone(MatrixStack matrices,GeoBone bone,VertexConsumer buffer,int light,int overlay,float red,float green,float blue,float alpha){
        var m=mesh();if(poses==null)places(m);
        int i=m.bone(bone.getName());if(i<0)return;
        poses[i].set(matrices.peek().getPositionMatrix());normals[i].set(matrices.peek().getNormalMatrix());seen[i]=true;
    }
    /**
     * Goes down the skeleton (placing every bone), then draws the body skinned by those places; (2.232.0) and so for each
     * phantom of it, its bones turned to the phantom's look, and back to its own.
     */
    @Override public void actuallyRender(MatrixStack matrices,KingCrimsonEntity e,BakedGeoModel model,RenderLayer layer,VertexConsumerProvider buffers,VertexConsumer buffer,boolean reRender,float delta,int light,int overlay,float red,float green,float blue,float alpha){
        var m=mesh();if(poses==null)places(m);
        java.util.Arrays.fill(seen,false);
        super.actuallyRender(matrices,e,model,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);
        if(!(e instanceof CrimsonPuppet puppet&&puppet.bodiless)){m.skin(poses,normals,seen,false,up);m.draw(buffer,light,overlay,red,green,blue,alpha,false,1,1);}
        if(reRender||phantoms.isEmpty()||StandAuraLayer.masking)return;
        for(var p:phantoms){
            body.show(p);java.util.Arrays.fill(seen,false);
            super.actuallyRender(matrices,e,model,layer,buffers,buffer,true,delta,light,overlay,red,green,blue,alpha);
            m.skin(poses,normals,seen,false,up);
            StandPhantoms.add(buffers,m,KingCrimsonModel.TEXTURE,overlay,RED,GREEN,BLUE,p.alpha);
        }
        body.show(look);
    }
    private void places(GoldExperienceMesh m){
        int n=m.bones.length;poses=new Matrix4f[n];normals=new Matrix3f[n];seen=new boolean[n];
        for(int i=0;i<n;i++){poses[i]=new Matrix4f();normals[i]=new Matrix3f();}
    }
}
