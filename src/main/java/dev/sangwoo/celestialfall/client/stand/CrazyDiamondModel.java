package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.CrazyDiamondEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * Crazy Diamond's GeckoLib model (2.168.0): the skeleton under the body built from the user's skin
 * (tools/stand/import_crazy_diamond.py; {@link CrazyDiamondRenderer} draws the body). Each frame every bone takes the pose
 * the figure's stance asks for (crossfaded when it changes) and its own movement on top ({@link CrazyDiamondPoses}).
 */
public final class CrazyDiamondModel extends GeoModel<CrazyDiamondEntity> {
    static final Identifier MODEL=CelestialFall.id("geo/entity/crazy_diamond.geo.json");
    static final Identifier TEXTURE=CelestialFall.id("textures/entity/crazy_diamond.png");
    static final Identifier ANIMATION=CelestialFall.id("animations/entity/crazy_diamond.animation.json");
    private final CrazyDiamondPoses poses=new CrazyDiamondPoses();
    private final float[] pose=new float[6];

    @Override public Identifier getModelResource(CrazyDiamondEntity e){return MODEL;}
    @Override public Identifier getTextureResource(CrazyDiamondEntity e){return TEXTURE;}
    @Override public Identifier getAnimationResource(CrazyDiamondEntity e){return ANIMATION;}

    @Override public void setCustomAnimations(CrazyDiamondEntity e,long id,AnimationState<CrazyDiamondEntity> state){
        float delta=state.getPartialTick(),k=e.blend(delta);
        double t=(e.age+delta)/20.0;
        for(CoreGeoBone bone:getAnimationProcessor().getRegisteredBones()){
            var rest=bone.getInitialSnapshot();if(rest==null)continue;
            poses.pose(bone.getName(),e.previousStance(),e.stance(),k,t,pose);
            // the poses are written the way Blockbench writes a turn; GeckoLib keeps x and y turned the other way
            bone.setRotX(rest.getRotX()-(float)Math.toRadians(pose[0]));
            bone.setRotY(rest.getRotY()-(float)Math.toRadians(pose[1]));
            bone.setRotZ(rest.getRotZ()+(float)Math.toRadians(pose[2]));
            bone.setPosX(pose[3]);bone.setPosY(pose[4]);bone.setPosZ(pose[5]);
        }
    }
}
