package dev.sangwoo.celestialfall.mixin.client;

import dev.sangwoo.celestialfall.client.StandClient;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Only substitutes the rendered stack, never the inventory or equipment packet. */
@Mixin(HeldItemFeatureRenderer.class)
public abstract class StandHeldItemFeatureMixin {
    /** One driving the stand arrow into themselves (2.70.0) holds nothing else: the arrow is drawn on its own (StandArrowFeature). */
    @Inject(method="renderItem",at=@At("HEAD"),cancellable=true)
    private void botand$stabbing(LivingEntity entity,ItemStack stack,net.minecraft.client.render.model.json.ModelTransformationMode mode,net.minecraft.util.Arm arm,net.minecraft.client.util.math.MatrixStack matrices,net.minecraft.client.render.VertexConsumerProvider vertices,int light,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        if(entity instanceof PlayerEntity player&&dev.sangwoo.celestialfall.client.stand.StandArrowClient.frame(player,net.minecraft.client.MinecraftClient.getInstance().getTickDelta())!=null)ci.cancel();
        // (2.83.0) Lee So-sang's G's cutscene: only her free arm in the shots of her hand (GStage.handOnly), nothing in her hands
        else if(dev.sangwoo.celestialfall.client.isosang.GStage.emptyHanded(entity))ci.cancel();
        // (2.101.0) her H again: her sword gone into the light with the rest from her leap until her camera comes back to her
        else if(dev.sangwoo.celestialfall.client.isosang.IsosangCinema.emptyHanded(entity))ci.cancel();
        // (2.137.0) nor in X Chara the boss's silhouettes behind it: its three-block knife would be drawn thrice
        else if(dev.sangwoo.celestialfall.client.xchara.BossAura.silhouette())ci.cancel();
        // (2.138.0) nor as itself the frames X Chara's teleport has them a flat purple silhouette: the silhouette draws it purple
        else if(dev.sangwoo.celestialfall.client.xchara.BlinkClient.flat(entity))ci.cancel();
        // (2.151.0) Gold Experience's T: a hand that is a fly holds nothing; the hand holding up the item that becomes the
        // frog (and takes it back) holds just that one (GoldFrog draws it)
        else if(dev.sangwoo.celestialfall.client.stand.GoldLife.handHides(entity,arm))ci.cancel();
    }
    @Inject(method="renderItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"))
    private void botand$thrustGrip(LivingEntity entity,ItemStack stack,net.minecraft.client.render.model.json.ModelTransformationMode mode,net.minecraft.util.Arm arm,net.minecraft.client.util.math.MatrixStack matrices,net.minecraft.client.render.VertexConsumerProvider vertices,int light,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        if(entity instanceof net.minecraft.client.network.AbstractClientPlayerEntity holder&&arm==holder.getMainArm()&&dev.sangwoo.celestialfall.client.meteor.MiningPose.holding(holder)){
            // the meteor pickaxe (any player): onto the handle both hands hold, or as the game holds it in one
            float delta=net.minecraft.client.MinecraftClient.getInstance().getTickDelta();
            if(dev.sangwoo.celestialfall.client.meteor.MiningPose.active(holder,delta))dev.sangwoo.celestialfall.client.meteor.MiningPose.applyGrip(matrices,holder,delta);
            return;
        }
        if(entity instanceof PlayerEntity holder&&arm==holder.getMainArm()&&!StandClient.visible(holder)&&StandClient.isosang(holder)){
            // Lee So-sang's sword (2.77.0): turned in the hand as a swing drives it (as the game holds it between swings);
            // its display already turns it IsosangSlash.DISPLAY_TILT further round the wrist
            var swing=dev.sangwoo.celestialfall.client.isosang.IsosangClient.animated(holder.getUuid());
            float delta=net.minecraft.client.MinecraftClient.getInstance().getTickDelta();
            if(swing!=null){
                var frame=dev.sangwoo.celestialfall.client.kageno.KagenoClips.action(swing,delta);
                matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(frame.grip()-dev.sangwoo.celestialfall.client.isosang.IsosangSlash.DISPLAY_TILT));
            }
            // (2.80.0) glowing while their next combo is empowered (E): for this draw only (botand$drawn puts it back)
            dev.sangwoo.celestialfall.client.isosang.IsosangSwordRenderer.charge=dev.sangwoo.celestialfall.client.isosang.IsosangClient.glow(holder.getUuid(),delta);
            dev.sangwoo.celestialfall.client.isosang.IsosangSwordRenderer.clock=holder.age+delta;
            // (2.105.0) where it is drawn in the world: the light it comes and goes in is on it (IsosangSheath)
            dev.sangwoo.celestialfall.client.isosang.IsosangSheath.recording(holder.getUuid());
            return;
        }
        if(entity instanceof PlayerEntity holder&&dev.sangwoo.celestialfall.client.xchara.HackMode.isPanel(stack)){
            // (2.115.0) X Chara's hack's panel in their other hand: its look for this draw, its place in the world kept (HackFx)
            dev.sangwoo.celestialfall.client.xchara.HackPanel.frame=dev.sangwoo.celestialfall.client.xchara.HackMode.panelLook(holder.getUuid(),net.minecraft.client.MinecraftClient.getInstance().getTickDelta());
            // (2.116.0) it floats level by the hand whatever the arm does: the arm's own turn (its shoulder's, its elbow's) for it to undo
            if(((net.minecraft.client.render.entity.feature.FeatureRenderer<?,?>)(Object)this).getContextModel() instanceof net.minecraft.client.render.entity.model.BipedEntityModel<?> biped){
                var part=arm==net.minecraft.util.Arm.RIGHT?biped.rightArm:biped.leftArm;
                var turn=new org.joml.Quaternionf().rotationZYX(part.roll,part.yaw,part.pitch);
                if(part.hasChild("elbow"))turn.rotateX(part.getChild("elbow").pitch);
                dev.sangwoo.celestialfall.client.xchara.HackPanel.arm=turn;
            }
            // (2.119.0) a press of it (their E): the hand down on it, lit lime
            dev.sangwoo.celestialfall.client.xchara.HackPanel.press=dev.sangwoo.celestialfall.client.xchara.HackMode.press(holder.getUuid(),net.minecraft.client.MinecraftClient.getInstance().getTickDelta());
            dev.sangwoo.celestialfall.client.xchara.HackMode.recording(holder.getUuid());
            return;
        }
        if(entity instanceof PlayerEntity holder&&arm==holder.getMainArm()&&!StandClient.visible(holder)&&StandClient.xChara(holder)){
            // (2.115.0) lit white within its purple rim while their hack is on (Q): for this draw only (botand$drawn puts it back)
            dev.sangwoo.celestialfall.client.xchara.XCharaKnifeRenderer.hack=dev.sangwoo.celestialfall.client.xchara.HackMode.knifeLook(holder.getUuid(),net.minecraft.client.MinecraftClient.getInstance().getTickDelta());
            dev.sangwoo.celestialfall.client.xchara.HackMode.recording(holder.getUuid());
            // X Chara's knife (2.114.0): turned in the hand as a hit drives it, about the middle of its rod (where the fist
            // holds it: its display puts the model's middle there); its display already turns it KnifeCombo.DISPLAY_TILT
            var swing=dev.sangwoo.celestialfall.client.xchara.KnifeClient.animated(holder.getUuid());
            if(swing!=null){
                matrices.translate(0,-2/16f,2/16f);
                var frame=dev.sangwoo.celestialfall.client.kageno.KagenoClips.action(swing,net.minecraft.client.MinecraftClient.getInstance().getTickDelta());
                // (2.124.0) their jab turns the knife once round in the hand, about the forearm (CorruptionJab.spin)
                float spin=dev.sangwoo.celestialfall.client.xchara.CorruptionJab.spin(holder.getUuid(),net.minecraft.client.MinecraftClient.getInstance().getTickDelta());
                if(spin!=0)matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(spin));
                matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(frame.grip()-dev.sangwoo.celestialfall.client.xchara.KnifeCombo.DISPLAY_TILT));
                matrices.translate(0,2/16f,-2/16f);
            }
            return;
        }
        // (2.143.0) the samurai's sword through their G: turned in the hand as its clip has the blade
        if(entity instanceof PlayerEntity holder&&arm==holder.getMainArm()&&!StandClient.visible(holder)&&dev.sangwoo.celestialfall.client.samurai.SamuraiClient.armed(holder)){
            var flash=dev.sangwoo.celestialfall.client.samurai.SamuraiClient.animated(holder.getUuid());
            if(flash!=null)matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(dev.sangwoo.celestialfall.client.kageno.KagenoClips.action(flash,net.minecraft.client.MinecraftClient.getInstance().getTickDelta()).grip()));
            return;
        }
        if(!(entity instanceof PlayerEntity player)||!StandClient.visible(player)||arm!=player.getMainArm())return;
        var cast=dev.sangwoo.celestialfall.client.kageno.KagenoClips.animated(player.getUuid());
        var atomic=dev.sangwoo.celestialfall.client.AtomicClient.poseCast(player.getUuid());
        if(atomic!=null){
            dev.sangwoo.celestialfall.client.kageno.AtomicPose.applyGrip(matrices,atomic.age(net.minecraft.client.MinecraftClient.getInstance().getTickDelta())/20f,arm);return;
        }
        float delta=net.minecraft.client.MinecraftClient.getInstance().getTickDelta();
        var frame=cast!=null?dev.sangwoo.celestialfall.client.kageno.KagenoClips.action(cast,delta)
            :dev.sangwoo.celestialfall.client.kageno.KagenoClips.guardFrame(player.getUuid(),delta)!=null?dev.sangwoo.celestialfall.client.kageno.KagenoClips.guardFrame(player.getUuid(),delta)
            :dev.sangwoo.celestialfall.client.kageno.KagenoClips.idle();
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(frame.grip()));
    }
    /** (2.80.0) The sword's glow is for the one draw it was set for. */
    @Inject(method="renderItem",at=@At("RETURN"))
    private void botand$drawn(LivingEntity entity,ItemStack stack,net.minecraft.client.render.model.json.ModelTransformationMode mode,net.minecraft.util.Arm arm,net.minecraft.client.util.math.MatrixStack matrices,net.minecraft.client.render.VertexConsumerProvider vertices,int light,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        dev.sangwoo.celestialfall.client.isosang.IsosangSwordRenderer.charge=0;
        dev.sangwoo.celestialfall.client.isosang.IsosangSheath.recording(null);
        dev.sangwoo.celestialfall.client.xchara.XCharaKnifeRenderer.hack=null;dev.sangwoo.celestialfall.client.xchara.XCharaKnifeRenderer.blade=1;dev.sangwoo.celestialfall.client.xchara.HackPanel.frame=null;dev.sangwoo.celestialfall.client.xchara.HackPanel.press=null;dev.sangwoo.celestialfall.client.xchara.HackPanel.arm=null;
        dev.sangwoo.celestialfall.client.xchara.HackMode.recording(null);
    }
    @Redirect(method="render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/entity/LivingEntity;getMainHandStack()Lnet/minecraft/item/ItemStack;"))
    private ItemStack botand$standSword(LivingEntity entity){
        // a stand user holding the meteor pickaxe holds the pickaxe, not the sword (Kageno's, or Lee So-sang's: 2.76.0);
        // (2.105.0) Lee So-sang's hand is empty while her sword is away (StandClient.sword gives EMPTY)
        var sword=entity instanceof PlayerEntity player?StandClient.sword(player):null;
        return sword!=null&&!(entity instanceof net.minecraft.client.network.AbstractClientPlayerEntity holder&&dev.sangwoo.celestialfall.client.meteor.MiningPose.holding(holder))?sword:entity.getMainHandStack();
    }
    /** (2.115.0) X Chara's hack's panel in their other hand, whatever that hand holds: only what is drawn. */
    @Redirect(method="render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/entity/LivingEntity;getOffHandStack()Lnet/minecraft/item/ItemStack;"))
    private ItemStack botand$hackPanel(LivingEntity entity){
        var panel=entity instanceof PlayerEntity player?dev.sangwoo.celestialfall.client.xchara.HackMode.panel(player):null;
        // (2.173.0) Crazy Diamond's user's glass bottle out of their coat, until they toss it up
        if(panel==null&&entity instanceof PlayerEntity player)panel=dev.sangwoo.celestialfall.client.stand.DiamondBlood.offHand(player);
        return panel!=null?panel:entity.getOffHandStack();
    }
}
