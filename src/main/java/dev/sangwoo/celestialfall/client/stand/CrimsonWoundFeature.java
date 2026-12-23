package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The round hole King Crimson's arm leaves through a belly, on the body it is in (2.235.0, CrimsonWound): the body itself is
 * cut by StoneBodyHoles' shader; here is the flesh of it, the wall of the hole from the belly to the back (raw at both
 * faces, dark within), and the blood on the body round it, thrown out as it was opened and running down over the hips and
 * the legs (tools/stand/make_crimson_wound.py; a skin's layout, so the same pictures fit players and training dummies). The
 * blood is cut by the same shader with the same circle, so its raw edge is the hole's own.
 * <p>
 * Where a body cannot be cut (a shader pack draws bodies its own way), the hole is laid dark on the belly and on the back.
 */
public final class CrimsonWoundFeature extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    /** The blood as it was thrown out and run down: round a hole through the belly, and (2.240.0) round one through the back. */
    private static final Identifier[][] BLOOD={{CelestialFall.id("textures/entity/king_crimson_wound/blood_0.png"),CelestialFall.id("textures/entity/king_crimson_wound/blood_1.png")},
        {CelestialFall.id("textures/entity/king_crimson_wound/blood_back_0.png"),CelestialFall.id("textures/entity/king_crimson_wound/blood_back_1.png")}};
    private static final Identifier INSIDE=CelestialFall.id("textures/entity/king_crimson_wound/inside.png");
    /** Sides of the hole's round; how far from the body's middle its two faces are (blocks): the outer layer's of a player, a dummy's own. */
    static final int ROUND=28;static final float FACE=2.25f/16,DUMMY_FACE=2f/16;
    /** How many holes were drawn in the game's own drawing of bodies since it started, and in how many of them the body was cut (for the checks). */
    public static int drawn,cut;
    public CrimsonWoundFeature(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}

    @Override public void render(MatrixStack matrices,VertexConsumerProvider buffers,int light,AbstractClientPlayerEntity player,float limbAngle,float limbDistance,float tickDelta,float animationProgress,float headYaw,float headPitch){
        if(player.isInvisible())return;
        var w=CrimsonWound.of(player.getId());if(w==null)return;
        float open=CrimsonWound.opened(w,tickDelta),stained=CrimsonWound.stained(w,tickDelta);
        if(open<=.01f&&stained<=.004f)return;
        var model=getContextModel();boolean cuts=StoneBodyHoles.cut();
        if(stained>.004f){
            // only the jacket's box and the trousers' (a part that is gone stays gone), their own visibility put back after
            boolean[] was={model.head.visible,model.body.visible,model.rightArm.visible,model.leftArm.visible,model.rightLeg.visible,model.leftLeg.visible,
                model.hat.visible,model.jacket.visible,model.rightSleeve.visible,model.leftSleeve.visible,model.rightPants.visible,model.leftPants.visible};
            model.head.visible=model.body.visible=model.rightArm.visible=model.leftArm.visible=model.rightLeg.visible=model.leftLeg.visible=false;
            model.hat.visible=model.rightSleeve.visible=model.leftSleeve.visible=false;
            model.jacket.visible=was[1];model.rightPants.visible=was[4];model.leftPants.visible=was[5];
            int overlay=LivingEntityRenderer.getOverlay(player,0);float run=CrimsonWound.ran(w,tickDelta);
            for(int k=0;k<2;k++){
                float a=k==0?stained*(1-.6f*run):stained*run;if(a<=.004f)continue;
                var layer=layer(BLOOD[w.back?1:0][k],cuts);
                model.render(matrices,buffers.getBuffer(layer),light,overlay,1,1,1,a);
                if(cuts&&buffers instanceof VertexConsumerProvider.Immediate now)now.draw(layer);
            }
            model.head.visible=was[0];model.body.visible=was[1];model.rightArm.visible=was[2];model.leftArm.visible=was[3];model.rightLeg.visible=was[4];model.leftLeg.visible=was[5];
            model.hat.visible=was[6];model.jacket.visible=was[7];model.rightSleeve.visible=was[8];model.leftSleeve.visible=was[9];model.rightPants.visible=was[10];model.leftPants.visible=was[11];
        }
        if(open<=.01f)return;
        matrices.push();
        model.body.rotate(matrices);matrices.translate(0,CrimsonWound.down(w),0);
        var place=matrices.peek().getPositionMatrix();
        if(!StandAuraLayer.masking){CrimsonWound.note(w,player,place);drawn++;if(cuts)cut++;}
        if(model.body.visible)flesh(place,buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(INSIDE)),light,CrimsonWound.RADIUS*open,FACE,cuts);
        matrices.pop();
    }
    /** The layer a picture on a skin's layout is drawn with over a body: cut with it, or as it is. */
    private static RenderLayer layer(Identifier picture,boolean cuts){return cuts?StoneBodyHoles.over(picture):RenderLayer.getEntityTranslucentCull(picture);}
    /**
     * The layer other blood on {@code e} is drawn with (Crazy Diamond's, on whom its splash struck): the usual one, but over a
     * body just drawn cut, one cut with it: none of it hangs in the hole.
     */
    static RenderLayer other(Entity e,Identifier picture,boolean cuts,float delta){return layer(picture,cuts&&CrimsonWound.open(e,delta)>.01f);}

    /** The wall of the hole, {@code r} round, from one face of the body to the other; and where the body is not cut, the hole laid dark on both. */
    private static void flesh(Matrix4f place,VertexConsumer to,int light,float r,float face,boolean cuts){
        var n=new Vector3f();var p=new Vector3f();
        for(int i=0;i<ROUND;i++){
            float a0=6.2831853f*i/ROUND,a1=6.2831853f*(i+1)/ROUND,c0=(float)Math.cos(a0),s0=(float)Math.sin(a0),c1=(float)Math.cos(a1),s1=(float)Math.sin(a1);
            float u0=i/(float)ROUND,u1=(i+1)/(float)ROUND;
            put(place,to,p,n,c0*r,s0*r,-face,u0,.002f,-c0,-s0,0,light);put(place,to,p,n,c1*r,s1*r,-face,u1,.002f,-c1,-s1,0,light);
            put(place,to,p,n,c1*r,s1*r,face,u1,.998f,-c1,-s1,0,light);put(place,to,p,n,c0*r,s0*r,face,u0,.998f,-c0,-s0,0,light);
            if(cuts)continue;
            for(int side=-1;side<=1;side+=2){
                float z=side*(face+.05f/16);
                put(place,to,p,n,0,0,z,u0,.5f,0,0,side,light);put(place,to,p,n,c0*r,s0*r,z,u0,.12f,0,0,side,light);
                put(place,to,p,n,c1*r,s1*r,z,u1,.12f,0,0,side,light);put(place,to,p,n,0,0,z,u1,.5f,0,0,side,light);
            }
        }
    }
    private static void put(Matrix4f place,VertexConsumer to,Vector3f p,Vector3f n,float x,float y,float z,float u,float v,float nx,float ny,float nz,int light){
        place.transformPosition(p.set(x,y,z));place.transformDirection(n.set(nx,ny,nz));if(n.lengthSquared()>1e-9f)n.normalize();
        to.vertex(p.x,p.y,p.z,1,1,1,1,u,v,OverlayTexture.DEFAULT_UV,light,n.x,n.y,n.z);
    }

    // ───────────────────────────── the training dummies ─────────────────────────────

    /** The layer the dummy being drawn now is cut with (null: it is not). */
    private static RenderLayer cutting;
    /** The layer a dummy's own body is drawn with while there is a hole in it (null: as it always is); asked as it begins to be drawn. */
    public static RenderLayer cutting(Entity e,Identifier skin,VertexConsumerProvider buffers,float delta){
        boolean cuts=buffers instanceof VertexConsumerProvider.Immediate&&!e.isInvisible()&&StoneBodyHoles.available()&&CrimsonWound.open(e,delta)>.01f;
        return cutting=cuts?StoneBodyHoles.over(skin):null;
    }
    /** The training dummies' layer (added before any other: it tells the shader where the hole is, and has the body drawn): the same hole and the same blood on their body (GeckoLib's model). */
    public static final class Dummy<T extends Entity&software.bernie.geckolib.core.animatable.GeoAnimatable> extends software.bernie.geckolib.renderer.layer.GeoRenderLayer<T> {
        private final Matrix4f torso=new Matrix4f();private boolean found;
        /** Whether the dummy drawn just now was drawn cut (the word to the blood drawn after it). */
        private static boolean cutNow;
        static boolean cutNow(){return cutNow;}
        public Dummy(software.bernie.geckolib.renderer.GeoRenderer<T> renderer){super(renderer);}
        @Override public void renderForBone(MatrixStack matrices,T entity,software.bernie.geckolib.cache.object.GeoBone bone,RenderLayer type,VertexConsumerProvider buffers,VertexConsumer buffer,float delta,int light,int overlay){
            if("body".equals(bone.getName())){torso.set(matrices.peek().getPositionMatrix());found=true;}
        }
        @Override public void render(MatrixStack matrices,T entity,software.bernie.geckolib.cache.object.BakedGeoModel baked,RenderLayer type,VertexConsumerProvider buffers,VertexConsumer buffer,float delta,int light,int overlay){
            boolean was=found;found=false;cutNow=false;
            var w=CrimsonWound.of(entity.getId());if(w==null||!was)return;
            float open=CrimsonWound.opened(w,delta),stained=CrimsonWound.stained(w,delta);
            boolean cuts=type==cutting&&buffers instanceof VertexConsumerProvider.Immediate;
            if(cuts){StoneBodyHoles.tellDummy(torso,open,CrimsonWound.down(w));((VertexConsumerProvider.Immediate)buffers).draw(type);cutNow=true;}
            if(entity.isInvisible())return;
            float run=CrimsonWound.ran(w,delta);
            for(int k=0;k<2;k++){
                float a=k==0?stained*(1-.6f*run):stained*run;if(a<=.004f)continue;
                var layer=layer(BLOOD[w.back?1:0][k],cuts);
                getRenderer().reRender(baked,matrices,buffers,entity,layer,buffers.getBuffer(layer),delta,light,overlay,1,1,1,a);
                if(cuts)((VertexConsumerProvider.Immediate)buffers).draw(layer);
            }
            if(open<=.01f)return;
            var place=new Matrix4f(torso).translate(0,CrimsonWound.NECK-CrimsonWound.down(w),0).scale(1,-1,1);
            CrimsonWound.note(w,entity,place);drawn++;if(cuts)cut++;
            flesh(place,buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(INSIDE)),light,CrimsonWound.RADIUS*open,DUMMY_FACE,cuts);
        }
    }
}
