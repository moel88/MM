package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.KingCrimsonEntity;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * King Crimson's GeckoLib model (2.225.0): the skeleton under the body sculpted out of blocks (2.226.0,
 * tools/stand/sculpt_king_crimson.py; {@link KingCrimsonRenderer} draws the body). Each frame every bone takes the pose
 * its look asks for (2.232.0: its stances, what it does at rest and its own movement: {@link KingCrimsonPoses}).
 */
public final class KingCrimsonModel extends GeoModel<KingCrimsonEntity> {
    static final Identifier MODEL=CelestialFall.id("geo/entity/king_crimson.geo.json");
    static final Identifier TEXTURE=CelestialFall.id("textures/entity/king_crimson.png");
    static final Identifier ANIMATION=CelestialFall.id("animations/entity/king_crimson.animation.json");
    private final KingCrimsonPoses poses=new KingCrimsonPoses();
    private final float[] pose=new float[6];
    /** (2.232.0) The look of the body being drawn, and its clock (seconds): KingCrimsonRenderer sets them. */
    KingCrimsonLook look=new KingCrimsonLook();double seconds;

    @Override public Identifier getModelResource(KingCrimsonEntity e){return MODEL;}
    @Override public Identifier getTextureResource(KingCrimsonEntity e){return TEXTURE;}
    @Override public Identifier getAnimationResource(KingCrimsonEntity e){return ANIMATION;}
    /**
     * (2.226.0) Only its faces' outer sides are drawn, as a block's are: its body is closed all round, and a face reaches a
     * hair past the edge where it meets the next (tools/stand/sculpt.py: PULL), which would show from its back as dots.
     */
    @Override public RenderLayer getRenderType(KingCrimsonEntity e,Identifier texture){return RenderLayer.getEntityCutout(texture);}

    @Override public void setCustomAnimations(KingCrimsonEntity e,long id,AnimationState<KingCrimsonEntity> state){show(look);}
    /** How far {@code look} has the whole body from where it is built (blocks, the model's own frame: x and z). */
    org.joml.Vector3f glided(KingCrimsonLook look){poses.pose("root",look,seconds,pose);return new org.joml.Vector3f(-pose[3]/16,0,pose[5]/16);}
    /** Turns every bone to its place in {@code look} at the clock set. */
    void show(KingCrimsonLook look){
        for(CoreGeoBone bone:getAnimationProcessor().getRegisteredBones()){
            var rest=bone.getInitialSnapshot();if(rest==null)continue;
            poses.pose(bone.getName(),look,seconds,pose);
            // the poses are written the way Blockbench writes a turn; GeckoLib keeps x and y turned the other way
            bone.setRotX(rest.getRotX()-(float)Math.toRadians(pose[0]));
            bone.setRotY(rest.getRotY()-(float)Math.toRadians(pose[1]));
            bone.setRotZ(rest.getRotZ()+(float)Math.toRadians(pose[2]));
            bone.setPosX(pose[3]);bone.setPosY(pose[4]);bone.setPosZ(pose[5]);
        }
    }
}
