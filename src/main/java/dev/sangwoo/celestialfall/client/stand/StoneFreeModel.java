package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.StoneFreeEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * Stone Free's GeckoLib model in one of its skins (2.189.0; 2.230.0, {@link StoneSkin}): the skeleton under its own look's
 * body ({@link StoneFreeRenderer} draws the body), or, its skin "픽셀", the model the user made, as it is: its bones carry
 * its cubes, each face on its own place of the model's own texture. Both have the same joints in the same places, so one
 * set of stances turns either.
 * (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자") A stand beside its user takes, each frame, the
 * pose its look's stances weigh to and its own movement on top ({@link StoneFreePoses}, {@link StoneFreeMotion}), with what
 * trails on it as it follows ({@link GoldFollow}), as the other stands' models do ({@link CrazyDiamondModel}): every bone
 * is turned whole about its own pivot, so the user's model itself (its bones, cubes and texture) is not changed. The figure
 * "/botand stonefree" stands has no look and is put back as the model is built. (2.199.0, its rush) Its arms are drawn
 * as big as its look says, out from their shoulders (a bone's size about its own pivot, set every frame; 1 at rest).
 */
public final class StoneFreeModel extends GeoModel<StoneFreeEntity> {
    static final Identifier ANIMATION=CelestialFall.id("animations/entity/stone_free.animation.json");
    final StoneSkin skin;
    private final StoneFreePoses poses=new StoneFreePoses();
    private final float[] pose=new float[6];

    public StoneFreeModel(StoneSkin skin){this.skin=skin;}
    @Override public Identifier getModelResource(StoneFreeEntity e){return skin.model;}
    @Override public Identifier getTextureResource(StoneFreeEntity e){return skin.texture;}
    @Override public Identifier getAnimationResource(StoneFreeEntity e){return ANIMATION;}

    @Override public void setCustomAnimations(StoneFreeEntity e,long id,AnimationState<StoneFreeEntity> state){
        float delta=state.getPartialTick();
        double t=(e.age+delta)/20.0;
        var look=e.look(delta);
        for(CoreGeoBone bone:getAnimationProcessor().getRegisteredBones()){
            var rest=bone.getInitialSnapshot();if(rest==null)continue;
            // the figure: as the model is built (set every frame: the bones are the model's, shared by every body it draws)
            String name=bone.getName();
            // (2.199.0) its arms' size, out from their shoulders (set every frame, as the turns are)
            if(name.equals("left_arm")||name.equals("right_arm")){float a=look==null?1:name.equals("left_arm")?look.armL:look.armR;bone.setScaleX(a);bone.setScaleY(a);bone.setScaleZ(a);}
            if(look==null){
                bone.setRotX(rest.getRotX());bone.setRotY(rest.getRotY());bone.setRotZ(rest.getRotZ());
                bone.setPosX(0);bone.setPosY(0);bone.setPosZ(0);
                continue;
            }
            poses.blend(name,look,t,pose);
            // and what trails on it as it follows its user
            GoldFollow.add(name,look,pose);
            // the poses are written the way Blockbench writes a turn; GeckoLib keeps x and y turned the other way
            bone.setRotX(rest.getRotX()-(float)Math.toRadians(pose[0]));
            bone.setRotY(rest.getRotY()-(float)Math.toRadians(pose[1]));
            bone.setRotZ(rest.getRotZ()+(float)Math.toRadians(pose[2]));
            bone.setPosX(pose[3]);bone.setPosY(pose[4]);bone.setPosZ(pose[5]);
        }
    }
}
