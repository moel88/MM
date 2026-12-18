package dev.sangwoo.celestialfall.client.integration;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.TrainingDummyModel;
import dev.sangwoo.celestialfall.training.TrainingDummyEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.util.RenderUtils;

/** GeckoLib geometry with the original combat pose sampler; no duplicate player renderer. */
public final class GeckoDummyModel extends GeoModel<TrainingDummyEntity> {
    private final TrainingDummyModel reference=new TrainingDummyModel();
    private static long frames;
    public static long renderedFrames(){return frames;}
    @Override public Identifier getModelResource(TrainingDummyEntity d){return CelestialFall.id("geo/training_dummy.geo.json");}
    @Override public Identifier getTextureResource(TrainingDummyEntity d){return CelestialFall.id("textures/entity/training_dummy.png");}
    @Override public Identifier getAnimationResource(TrainingDummyEntity d){return CelestialFall.id("animations/training_dummy.animation.json");}
    @Override public void setCustomAnimations(TrainingDummyEntity d,long id,AnimationState<TrainingDummyEntity> state){pose(d,state.getPartialTick());}
    /**
     * Its bones from the combat pose sampler now. (2.125.0) Called by its renderer too when the dummy is drawn a second
     * time in one frame, as X Chara's double of it: GeckoLib does not pose an animatable again in the frame it was just
     * posed in.
     */
    public void pose(TrainingDummyEntity d,float delta){
        float body=MathHelper.lerpAngleDegrees(delta,d.prevBodyYaw,d.bodyYaw);
        float head=MathHelper.lerpAngleDegrees(delta,d.prevHeadYaw,d.headYaw);
        reference.setAngles(d,d.limbAnimator.getPos(delta),d.limbAnimator.getSpeed(delta),d.age+delta,MathHelper.wrapDegrees(head-body),d.getPitch(delta));
        copy("head",reference.head,0,0,0);copy("body",reference.body,0,0,0);
        copy("right_arm",reference.rightArm,-5,2,0);copy("left_arm",reference.leftArm,5,2,0);
        copy("right_leg",reference.rightLeg,-1.9f,12,0);copy("left_leg",reference.leftLeg,1.9f,12,0);
        copy("right_elbow",reference.rightArm.getChild("elbow"),0,4,0);
        copy("left_elbow",reference.leftArm.getChild("elbow"),0,4,0);
        copy("right_knee",reference.rightLeg.getChild("knee"),0,6,0);
        copy("left_knee",reference.leftLeg.getChild("knee"),0,6,0);
        // (2.151.0) Gold Experience's T: the parts that are flies now are not there (a bone hidden hides what hangs from it)
        int gone=dev.sangwoo.celestialfall.client.MapClient.enabled()?dev.sangwoo.celestialfall.client.stand.GoldLife.missing(d):0;
        String[] parts={"head","right_arm","left_arm","right_leg","left_leg"};
        for(int i=0;i<parts.length;i++){boolean hide=(gone&1<<i)!=0;getBone(parts[i]).ifPresent(b->{if(b.isHidden()!=hide)b.setHidden(hide);});}
        // (2.205.0) Stone Free's T: a forearm or a shin cut off is not there (the piece lies where it fell: StoneSeverRender)
        boolean map=dev.sangwoo.celestialfall.client.MapClient.enabled();
        boolean noArm=map&&dev.sangwoo.celestialfall.client.stand.StoneSever.off(d,dev.sangwoo.celestialfall.stand.StoneFreeRules.ARM),noLeg=map&&dev.sangwoo.celestialfall.client.stand.StoneSever.off(d,dev.sangwoo.celestialfall.stand.StoneFreeRules.LEG);
        // (2.206.0) and one just back pops out of its stump (StoneSever.pop: bigger for a moment, then its own size)
        float armPop=map?dev.sangwoo.celestialfall.client.stand.StoneSever.popped(d,dev.sangwoo.celestialfall.stand.StoneFreeRules.ARM):1,legPop=map?dev.sangwoo.celestialfall.client.stand.StoneSever.popped(d,dev.sangwoo.celestialfall.stand.StoneFreeRules.LEG):1;
        getBone("right_elbow").ifPresent(b->{if(b.isHidden()!=noArm)b.setHidden(noArm);b.setScaleX(armPop);b.setScaleY(armPop);b.setScaleZ(armPop);});
        getBone("right_knee").ifPresent(b->{if(b.isHidden()!=noLeg)b.setHidden(noLeg);b.setScaleX(legPop);b.setScaleY(legPop);b.setScaleZ(legPop);});
        frames++;
    }
    private void copy(String name,ModelPart part,float x,float y,float z){
        getBone(name).ifPresent(b->{RenderUtils.matchModelPartRot(part,b);
            b.setPosX(part.pivotX-x);b.setPosY(y-part.pivotY);b.setPosZ(part.pivotZ-z);});
    }
}
