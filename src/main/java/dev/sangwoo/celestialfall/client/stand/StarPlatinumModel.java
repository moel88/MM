package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.StarPlatinumEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * Star Platinum's GeckoLib model (2.50.0) in one of its skins (2.164.0, StarPlatinumSkin: its own look, since 2.227.0 the
 * body sculpted out of blocks, and the skin "픽셀" the skeleton under the body, which the renderer skins; the skin "클래식"
 * the box-built figure). Each frame every bone takes the
 * pose its body's look asks for (the figure's
 * stance, crossfaded when it changes; a stand's coming out, floating and going back, StandTimeline) from the poses file
 * that its generator writes with the model (tools/stand/make_star_platinum.py, make_star_platinum_classic.py), and its
 * own movement on top (StarPlatinumMotion). For an
 * afterimage of the rush's flying arms (2.57.0) every bone but the arms' is hidden (their children still follow them).
 * Each upper arm is drawn at its arm's size in the look (2.58.0: bigger through the rush), the forearm and the fist
 * growing with it from the shoulder. The right hand's first two fingers (2.60.0, the Star Finger) show only while the
 * look holds them out. Its upper eyelids (2.166.0, its own look's body alone: StarIdle; the skin has none) show only
 * while they are down, each drawn as far down over its eye as the look's {@code lid} says (from its top edge, where its
 * bone's pivot is; the body made of triangles draws their plates only while their bones show, StarPlatinumRenderer).
 */
public final class StarPlatinumModel extends GeoModel<StarPlatinumEntity> {
    static final Identifier ANIMATION=CelestialFall.id("animations/entity/star_platinum.animation.json");
    /** (2.164.0) The skin this model draws: its model, texture and stances (StarPlatinumSkin). */
    final StarPlatinumSkin skin;
    private final StarPlatinumPoses poses;
    private final float[] pose=new float[6];
    /** The arms' bones, all that an afterimage of the rush's flying arms shows. */
    static final java.util.Set<String> ARMS=java.util.Set.of("left_arm","left_forearm","left_hand","right_arm","right_forearm","right_hand");

    /** Its own look's model. */
    public StarPlatinumModel(){this(StarPlatinumSkin.ORIGINAL);}
    public StarPlatinumModel(StarPlatinumSkin skin){this.skin=skin;poses=new StarPlatinumPoses(skin);}
    private static void size(CoreGeoBone bone,float size){bone.setScaleX(size);bone.setScaleY(size);bone.setScaleZ(size);}
    @Override public Identifier getModelResource(StarPlatinumEntity e){return skin.model;}
    /**
     * For trying a texture before it goes into the generator (the filming tool's "sptex=NAME", 2.164.0): a body made of
     * triangles drawn with that texture instead (it lies on the texture as the skin's does). Null but while a trial is filmed.
     */
    static Identifier tried;
    @Override public Identifier getTextureResource(StarPlatinumEntity e){return skin.mesh!=null&&tried!=null?tried:skin.texture;}
    @Override public Identifier getAnimationResource(StarPlatinumEntity e){return ANIMATION;}

    @Override public void setCustomAnimations(StarPlatinumEntity e,long id,AnimationState<StarPlatinumEntity> state){
        float delta=state.getPartialTick();
        var look=e.look(delta);
        double t=(e.age+delta)/20.0;
        for(CoreGeoBone bone:getAnimationProcessor().getRegisteredBones()){
            var rest=bone.getInitialSnapshot();if(rest==null)continue;
            // set every frame: the bones are the model's, shared by every body it draws; a hidden bone hides only its own
            // cubes (GeckoLib's setHidden hides the children too: the arms hang from the chest)
            // the Star Finger's fingers (2.60.0) only while they are held out (the left hand's never): StarPlatinumRenderer
            // turns and stretches them as it draws them
            // (2.164.0) a body made of triangles has no cubes to hide: it draws what its bones show (StarPlatinumRenderer),
            // its fingers by their bone's flag
            String name=bone.getName();
            bone.setHidden(name.endsWith("_finger")?!(name.equals("right_finger")&&look.fingerOpen>.001f&&!look.armsOnly):skin.mesh==null&&look.armsOnly&&!ARMS.contains(name));bone.setChildrenHidden(false);
            poses.pose(bone.getName(),look,t,pose);
            // the poses are written the way Blockbench writes a turn; GeckoLib keeps x and y turned the other way
            bone.setRotX(rest.getRotX()-(float)Math.toRadians(pose[0]));
            bone.setRotY(rest.getRotY()-(float)Math.toRadians(pose[1]));
            bone.setRotZ(rest.getRotZ()+(float)Math.toRadians(pose[2]));
            bone.setPosX(pose[3]);bone.setPosY(pose[4]);bone.setPosZ(pose[5]);
            // (set every frame too: another body drawn after this one may have its arms at another size)
            if(bone.getName().equals("left_arm"))size(bone,look.armL);
            else if(bone.getName().equals("right_arm"))size(bone,look.armR);
            else if(name.endsWith("_lid")){
                // (2.166.0) its eyelids: down as far as it blinks, glares or shuts its eyes
                float lid=Math.min(1,look.lid);
                bone.setHidden(lid<.01f||look.armsOnly);
                bone.setScaleX(1);bone.setScaleY(Math.max(.02f,lid));bone.setScaleZ(1);
            }
        }
    }
}
