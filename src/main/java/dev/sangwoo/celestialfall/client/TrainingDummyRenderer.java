package dev.sangwoo.celestialfall.client;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.training.*;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class TrainingDummyRenderer extends software.bernie.geckolib.renderer.GeoEntityRenderer<TrainingDummyEntity> {
    private static final Identifier SKIN=CelestialFall.id("textures/entity/training_dummy.png");
    public TrainingDummyRenderer(EntityRendererFactory.Context context){
        super(context,new dev.sangwoo.celestialfall.client.integration.GeckoDummyModel());shadowRadius=.4f;
        // (2.235.0) the round hole King Crimson's arm left through it, before any other: the body is drawn cut with it
        addRenderLayer(new dev.sangwoo.celestialfall.client.stand.CrimsonWoundFeature.Dummy<>(this));
        // (2.240.0) the brand King Crimson's Epitaph burnt into it
        addRenderLayer(new dev.sangwoo.celestialfall.client.stand.CrimsonBrand.Dummy<>(this));
        // (2.173.0) Crazy Diamond's blood on it, its splash struck it
        addRenderLayer(new dev.sangwoo.celestialfall.client.stand.DiamondBloodFeature.Dummy<>(this));
    }
    public static void initialize(){for(var type:TrainingDummies.TYPES.values())EntityRendererRegistry.register(type,TrainingDummyRenderer::new);}
    @Override public Identifier getTexture(TrainingDummyEntity d){return SKIN;}
    /** (2.235.0) With King Crimson's hole through it, the layer that cuts it out of the body (CrimsonWoundFeature). */
    @Override public RenderLayer getRenderType(TrainingDummyEntity d,Identifier texture,VertexConsumerProvider buffers,float delta){
        var cut=dev.sangwoo.celestialfall.client.stand.CrimsonWoundFeature.cutting(d,texture,buffers,delta);
        return cut!=null?cut:super.getRenderType(d,texture,buffers,delta);
    }
    /** (2.161.0) None of the red of being hurt through Gold Experience's beatdown's rush (GoldBeatdown.unhurt, GoldBeatdownUnhurtMixin's for the rest). */
    @Override public int getPackedOverlay(TrainingDummyEntity d,float u,float delta){
        // (2.161.2) white on its heavy fists (GoldBeatdown.flash)
        float white=Math.max(dev.sangwoo.celestialfall.client.stand.GoldBeatdown.flash(d,delta),dev.sangwoo.celestialfall.client.stand.StoneBeatdown.flash(d,delta));
        if(white>0||dev.sangwoo.celestialfall.client.stand.GoldBeatdown.unhurt(d)||dev.sangwoo.celestialfall.client.stand.StoneBeatdown.unhurt(d))return OverlayTexture.packUv(OverlayTexture.getU(Math.max(u,white)),OverlayTexture.getV(false));
        // (2.170.1) white an instant at each heavy fist of Crazy Diamond's rush (the red of being hurt gives way to it then:
        // the game's overlay draws its red over any white)
        float rushed=dev.sangwoo.celestialfall.client.stand.DiamondRushHits.flash(d,delta);
        if(rushed>dev.sangwoo.celestialfall.client.stand.DiamondRushHits.FLASH_SHOWS)return OverlayTexture.packUv(OverlayTexture.getU(Math.max(u,rushed)),OverlayTexture.getV(false));
        // (2.175.0) the red waits for Crazy Diamond's blade (a shard) to be drawn landing on it (DiamondBloodHits.held)
        if(dev.sangwoo.celestialfall.client.stand.DiamondBloodHits.held(d,delta))return OverlayTexture.packUv(OverlayTexture.getU(u),OverlayTexture.getV(false));
        return super.getPackedOverlay(d,u,delta);
    }
    @SuppressWarnings("deprecation")
    @Override public int getPackedOverlay(TrainingDummyEntity d,float u){
        float white=Math.max(dev.sangwoo.celestialfall.client.stand.GoldBeatdown.flash(d,net.minecraft.client.MinecraftClient.getInstance().getTickDelta()),dev.sangwoo.celestialfall.client.stand.StoneBeatdown.flash(d,net.minecraft.client.MinecraftClient.getInstance().getTickDelta()));
        if(white>0||dev.sangwoo.celestialfall.client.stand.GoldBeatdown.unhurt(d)||dev.sangwoo.celestialfall.client.stand.StoneBeatdown.unhurt(d))return OverlayTexture.packUv(OverlayTexture.getU(Math.max(u,white)),OverlayTexture.getV(false));
        float rushed=dev.sangwoo.celestialfall.client.stand.DiamondRushHits.flash(d,net.minecraft.client.MinecraftClient.getInstance().getTickDelta());
        if(rushed>dev.sangwoo.celestialfall.client.stand.DiamondRushHits.FLASH_SHOWS)return OverlayTexture.packUv(OverlayTexture.getU(Math.max(u,rushed)),OverlayTexture.getV(false));
        if(dev.sangwoo.celestialfall.client.stand.DiamondBloodHits.held(d,net.minecraft.client.MinecraftClient.getInstance().getTickDelta()))return OverlayTexture.packUv(OverlayTexture.getU(u),OverlayTexture.getV(false));
        return super.getPackedOverlay(d,u);
    }
    /** The Atomic dummy holds the stand's sword through its Atomic, as the caster's held-item layer would draw it. */
    @Override public void render(TrainingDummyEntity d,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider vertices,int light) {
        // (2.125.0) drawn again as X Chara's double of it: its bones posed for that (GeckoLib would leave them as its own drawing this frame had them)
        if(dev.sangwoo.celestialfall.client.xchara.CloneClient.doubling(d)&&model instanceof dev.sangwoo.celestialfall.client.integration.GeckoDummyModel posed)posed.pose(d,delta);
        super.render(d,yaw,delta,matrices,vertices,light);
        var atomic=AtomicClient.poseCast(d.getUuid());if(atomic==null)return;
        matrices.push();
        // The body's model frame, as the living renderer sets it up for a player (the dummy is drawn at full size).
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(180-net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,d.prevBodyYaw,d.bodyYaw)));
        matrices.scale(-1,-1,1);matrices.translate(0,-1.501f,0);
        dev.sangwoo.celestialfall.client.kageno.AtomicPose.applyHeld(matrices,atomic.age(delta)/20f);
        net.minecraft.client.MinecraftClient.getInstance().getEntityRenderDispatcher().getHeldItemRenderer().renderItem(d,StandClient.sword(),
            net.minecraft.client.render.model.json.ModelTransformationMode.THIRD_PERSON_RIGHT_HAND,false,matrices,vertices,light);
        matrices.pop();
    }
    /** Struck by Star Platinum's beatdown (2.64.0): its body turned as the cutscene shows it, as a player's (KagenoStaggerMixin). */
    @Override protected void applyRotations(TrainingDummyEntity d,MatrixStack matrices,float age,float yaw,float delta){
        super.applyRotations(d,matrices,age,yaw,delta);
        dev.sangwoo.celestialfall.client.stand.StandBeatdown.turn(d,delta,yaw,matrices);
        dev.sangwoo.celestialfall.client.stand.StoneBeatdown.turn(d,delta,yaw,matrices);
        // (2.112.0) X Chara's G's strange space: facing its user, upside down
        dev.sangwoo.celestialfall.client.xchara.XCharaClient.turn(d,delta,yaw,matrices);
        // (2.143.0) the samurai's G: bent over and thrown about by its cuts
        dev.sangwoo.celestialfall.client.samurai.SamuraiClient.turn(d,delta,yaw,matrices);
        // (2.125.0) X Chara's double: the double's turn and lean, and the one seized turning over in the air
        dev.sangwoo.celestialfall.client.xchara.CloneClient.turn(d,delta,yaw,matrices);
        // (2.151.0) Gold Experience's T: its own fly swatted, it falls on its back
        dev.sangwoo.celestialfall.client.stand.GoldLife.turn(d,delta,matrices);
        // (2.170.1) Crazy Diamond's rush: twisted and tipped back by each fist as it lands
        dev.sangwoo.celestialfall.client.stand.DiamondRushHits.turn(d,delta,yaw,matrices);
        // (2.171.0) Crazy Diamond's R: thrown back with its blow, dragged home chest first
        dev.sangwoo.celestialfall.client.stand.DiamondPunch.turn(d,delta,yaw,matrices);
        // (2.182.0) Crazy Diamond's H: tipped back as the ground throws it up, crumpled as it is slammed down
        dev.sangwoo.celestialfall.client.stand.DiamondBreak.turn(d,delta,yaw,matrices);
        // (2.210.0) Stone Free's H: flung out flat as its lasso swings it round, slammed down onto its back (StoneLassoBodyMixin for players)
        dev.sangwoo.celestialfall.client.stand.StoneLasso.turn(d,delta,yaw,matrices);
        // (2.235.0) King Crimson's R held: its back to it, hanging over its arm
        dev.sangwoo.celestialfall.client.stand.CrimsonErase.turn(d,delta,yaw,matrices);
        // (2.241.0) and its E: knocked about by each heavy blow
        dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.turn(d,delta,yaw,matrices);
        // (2.242.0) and its T: thrown on its face
        dev.sangwoo.celestialfall.client.stand.CrimsonCounter.turn(d,delta,yaw,matrices);
    }
    @Override public boolean hasLabel(TrainingDummyEntity d){return dispatcher.getSquaredDistanceToCamera(d)<32*32;}
    @Override protected void renderLabelIfPresent(TrainingDummyEntity d,Text text,MatrixStack matrices,VertexConsumerProvider vertices,int light) {
        var label=d.getDisplayName().copy().append(String.format(java.util.Locale.ROOT,"  %.0f / %.0f",d.getHealth(),d.getMaxHealth()));
        if(d.kind()==DummyKind.GUARD)label.append("  ").append(d.brokenUntil()>d.getWorld().getTime()
            ?Text.translatable("hud.botand.dummy_broken"):Text.translatable("hud.botand.dummy_guard",Math.round(d.guardPressure())));
        // incapacitated (2.60.0: struck by the Star Finger)
        if(d.disabledUntil()>d.getWorld().getTime())label.append("  ").append(Text.translatable("hud.botand.dummy_disabled"));
        super.renderLabelIfPresent(d,label,matrices,vertices,light);
    }
}
