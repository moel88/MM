package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * (2.181.0) Where the one struck's hand out of Crazy Diamond's rock (DiamondHand) is drawn this frame, kept for the last
 * shot's eye to look at the middle of its claw (DiamondBeatdown.at: the clip's last shot is that hand in the middle of
 * the frame). It draws nothing.
 */
public final class DiamondHandFeature extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    public DiamondHandFeature(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}

    @Override public void render(MatrixStack matrices,VertexConsumerProvider buffers,int light,AbstractClientPlayerEntity player,float limbAngle,float limbDistance,float tickDelta,float animationProgress,float headYaw,float headPitch){
        var model=getContextModel();var arm=model.rightArm;
        if(!arm.hasChild("elbow"))return;
        var elbow=arm.getChild("elbow");if(!elbow.hasChild(DiamondHand.NAME))return;
        var hand=elbow.getChild(DiamondHand.NAME);if(!hand.visible)return;
        matrices.push();
        arm.rotate(matrices);elbow.rotate(matrices);hand.rotate(matrices);
        // the middle of the claw as it is drawn: where its fingers spring and where they end (each finger's root and tip, as
        // it is posed), and its thumb's end; the shot looks at the middle of all of them
        Vector3f o=new Vector3f();int n=0;
        for(int i=0;i<4;i++){
            var finger=hand.getChild("finger"+i);var tip=finger.getChild("tip");
            matrices.push();finger.rotate(matrices);
            o.add(matrices.peek().getPositionMatrix().transformPosition(new Vector3f()));n++;
            tip.rotate(matrices);
            o.add(matrices.peek().getPositionMatrix().transformPosition(new Vector3f(0,DiamondHand.TIP/16f,0)));n++;
            matrices.pop();
        }
        var thumb=hand.getChild("thumb");
        matrices.push();thumb.rotate(matrices);thumb.getChild("tip").rotate(matrices);
        o.add(matrices.peek().getPositionMatrix().transformPosition(new Vector3f(0,DiamondHand.THUMB_TIP/16f,0)));n++;
        matrices.pop();
        o.div(n);
        // (the shooting tool's handcam AIM: that far down the claw from its middle, toward its fingers' ends)
        if(DiamondBeatdown.tunedHand!=null&&DiamondBeatdown.tunedHand.length>4){
            float aim=(float)DiamondBeatdown.tunedHand[4];
            o.add(matrices.peek().getPositionMatrix().transformDirection(new Vector3f(0,aim/16f,0)));
        }
        matrices.pop();
        // back from the view's frame to the world's (the stack's base turns the world to the view)
        RenderSystem.getInverseViewRotationMatrix().transform(o);
        var mc=MinecraftClient.getInstance();
        Vec3d at=mc.gameRenderer.getCamera().getPos().add(o.x,o.y,o.z);
        // (a shader pack's shadow pass draws from somewhere else: only where they are)
        if(at.squaredDistanceTo(player.getLerpedPos(tickDelta).add(0,1,0))>9)return;
        DiamondHand.seen(player.getId(),at,DiamondBeatdown.clientSeconds(tickDelta));
    }
}
