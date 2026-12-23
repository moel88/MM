package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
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

/**
 * Crazy Diamond's blood on whom its splash struck (2.173.0): drawn over their body for the twenty seconds it is on them
 * (DiamondBlood.Mark), on the side it came from (front, back, left or right: the server's word, so everyone sees it on the
 * same side), as the body is posed this frame. The textures (tools/stand/make_blood.py) are the player skin's layout at
 * four times its size, so the same ones fit the players and the training dummies (a skin's layout too). As it lands it is
 * fresh and bright; its drips run further over its first seconds (a second texture coming in over the first), it dries
 * darker, and fades out over its last second and a half.
 * <p>
 * On players it is drawn on the outer layer's boxes (the hat, the jacket, the sleeves, the trousers: just over the skin,
 * so nothing of the skin's own outer layer covers it); on the dummies, over their body.
 */
public final class DiamondBloodFeature extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    /** The sides, as the textures are named: front, right (the body's own), back, left. */
    static final String[] SIDES={"front","right","back","left"};
    private static final Identifier[][] TEX=new Identifier[4][2];
    static{for(int s=0;s<4;s++)for(int k=0;k<2;k++)TEX[s][k]=CelestialFall.id("textures/entity/crazy_diamond_blood/"+SIDES[s]+"_"+k+".png");}
    /** How long it takes to come in, how long its drips run (seconds), how long it fades out at its end and when it is gone off them early. */
    static final float IN=.06f,RUN0=.5f,RUN1=4,OUT=1.5f,GONE=.3f;

    /**
     * (2.175.0, user request: "원작은 머리에서 흘러내리는 피를 손에 묻히고 스탠드가 피를 참격처럼 날리는거야") Its user's own
     * blood as their splash goes: running from the head on the side of their slashing hand (stage 0 as it begins, run down
     * the brow and the cheek by stage 1), wiped across the brow onto that hand's palm (stage 2, as the fingers draw across
     * it: DiamondFling's WIPED); drying darker, and gone after WOUND_STAYS.
     */
    private static final Identifier[][] WOUND=new Identifier[2][3];
    static{for(int h=0;h<2;h++)for(int k=0;k<3;k++)WOUND[h][k]=CelestialFall.id("textures/entity/crazy_diamond_blood/wound_"+(h==0?"right":"left")+"_"+k+".png");}
    public DiamondBloodFeature(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}

    /** Which side a mark is on (0 front, 1 right, 2 back, 3 left) from where it came (degrees from where they face). */
    static int side(float a){
        a=net.minecraft.util.math.MathHelper.wrapDegrees(a);
        if(Math.abs(a)<=45)return 0;
        if(Math.abs(a)>=135)return 2;
        return a>0?1:3;
    }
    /** How strongly a mark shows {@code t} seconds after it landed (0 to 1): in at once, out over its last second and a half (or at once, gone early). */
    static float shown(DiamondBlood.Mark m,float t){
        float len=CrazyDiamondRules.BLOOD_TICKS/20f;
        float a=Ease.smooth(t,0,IN)*(1-Ease.smooth(t,len-OUT,len));
        if(!Float.isNaN(m.goneAt))a*=1-Ease.smooth(t,m.goneAt,m.goneAt+GONE);
        return Math.max(0,a);
    }
    /** How far its drips have run (0 to 1: the second texture's share). */
    static float run(float t){return Ease.smooth(t,RUN0,RUN1);}
    /** How dry it is (0 to 1): its colour going toward a dark brown red. */
    static float dry(float t){return Ease.smooth(t,2,16);}
    /** Its colour multiplier as it dries {r, g, b}. */
    static float[] tint(float t){float d=dry(t);return new float[]{1-.38f*d,1-.5f*d,1-.5f*d};}

    @Override public void render(MatrixStack matrices,VertexConsumerProvider buffers,int light,AbstractClientPlayerEntity player,float limbAngle,float limbDistance,float tickDelta,float animationProgress,float headYaw,float headPitch){
        if(player.isInvisible())return;
        var marks=DiamondBlood.marksOn(player);
        var splash=DiamondBlood.splashOf(player.getUuid());
        float st=splash==null?-1:splash.age(tickDelta);
        boolean wounded=st>=0&&st<DiamondBlood.WOUND_STAYS+DiamondBlood.WOUND_FADES;
        if(marks.isEmpty()&&!wounded)return;
        var model=getContextModel();
        // only the outer layer's boxes (their own visibility as it was put back after)
        boolean[] was={model.head.visible,model.body.visible,model.rightArm.visible,model.leftArm.visible,model.rightLeg.visible,model.leftLeg.visible,
            model.hat.visible,model.jacket.visible,model.rightSleeve.visible,model.leftSleeve.visible,model.rightPants.visible,model.leftPants.visible};
        model.head.visible=model.body.visible=model.rightArm.visible=model.leftArm.visible=model.rightLeg.visible=model.leftLeg.visible=false;
        // a part that is gone (Gold Experience's T made it a fly) stays gone
        model.hat.visible=was[0];model.jacket.visible=was[1];model.rightSleeve.visible=was[2];model.leftSleeve.visible=was[3];model.rightPants.visible=was[4];model.leftPants.visible=was[5];
        int overlay=LivingEntityRenderer.getOverlay(player,0);
        // (2.235.0) with King Crimson's hole through the body, this blood is cut with it (CrimsonWoundFeature.other)
        boolean cut=StoneBodyHoles.cut();
        for(var heard:marks){
            // (2.175.0) on them as the blade drawn bringing it lands (until then the one it took over from)
            var m=DiamondBlood.showing(heard,tickDelta);if(m==null)continue;
            float t=m.age(tickDelta),a=shown(m,t);if(a<=.003f)continue;
            int s=side(m.side());float run=run(t);float[] c=tint(t);
            model.render(matrices,buffers.getBuffer(CrimsonWoundFeature.other(player,TEX[s][0],cut,tickDelta)),light,overlay,c[0],c[1],c[2],a*(1-.55f*run));
            if(run>.003f)model.render(matrices,buffers.getBuffer(CrimsonWoundFeature.other(player,TEX[s][1],cut,tickDelta)),light,overlay,c[0],c[1],c[2],a*run);
        }
        if(wounded){
            float[] w=DiamondBlood.wound(st,splash.stopped),c=DiamondBlood.woundTint(st);int hand=player.getMainArm()==net.minecraft.util.Arm.LEFT?1:0;
            for(int k=0;k<3;k++)if(w[k]>.003f)model.render(matrices,buffers.getBuffer(RenderLayer.getEntityTranslucentCull(WOUND[hand][k])),light,overlay,c[0],c[1],c[2],w[k]);
        }
        model.head.visible=was[0];model.body.visible=was[1];model.rightArm.visible=was[2];model.leftArm.visible=was[3];model.rightLeg.visible=was[4];model.leftLeg.visible=was[5];
        model.hat.visible=was[6];model.jacket.visible=was[7];model.rightSleeve.visible=was[8];model.leftSleeve.visible=was[9];model.rightPants.visible=was[10];model.leftPants.visible=was[11];
    }

    /** The training dummies' layer: the same blood over their body (GeckoLib's model, re-drawn with it). */
    public static final class Dummy<T extends Entity&software.bernie.geckolib.core.animatable.GeoAnimatable> extends software.bernie.geckolib.renderer.layer.GeoRenderLayer<T> {
        public Dummy(software.bernie.geckolib.renderer.GeoRenderer<T> renderer){super(renderer);}
        @Override public void render(MatrixStack matrices,T entity,software.bernie.geckolib.cache.object.BakedGeoModel baked,RenderLayer type,VertexConsumerProvider buffers,VertexConsumer buffer,float delta,int light,int overlay){
            if(entity.isInvisible())return;
            var marks=DiamondBlood.marksOn(entity);if(marks.isEmpty())return;
            for(var heard:marks){
                var m=DiamondBlood.showing(heard,delta);if(m==null)continue;
                float t=m.age(delta),a=shown(m,t);if(a<=.003f)continue;
                int s=side(m.side());float run=run(t);float[] c=tint(t);
                boolean cut=CrimsonWoundFeature.Dummy.cutNow();
                var t0=CrimsonWoundFeature.other(entity,TEX[s][0],cut,delta);
                getRenderer().reRender(baked,matrices,buffers,entity,t0,buffers.getBuffer(t0),delta,light,overlay,c[0],c[1],c[2],a*(1-.55f*run));
                if(run>.003f){var t1=CrimsonWoundFeature.other(entity,TEX[s][1],cut,delta);getRenderer().reRender(baked,matrices,buffers,entity,t1,buffers.getBuffer(t1),delta,light,OverlayTexture.DEFAULT_UV,c[0],c[1],c[2],a*run);}
            }
        }
    }
}
