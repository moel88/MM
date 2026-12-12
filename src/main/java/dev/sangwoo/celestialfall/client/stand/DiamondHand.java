package dev.sangwoo.celestialfall.client.stand;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;

/**
 * (2.178.0, user request: "그리고 내가 말한거 빼도 전부 다 이상하니까 멋있게 바꿔") The one struck's right hand out of Crazy
 * Diamond's rock, its fingers spread and clawing (the clip's last shot: a hand clawing up out of the rock, seen from over
 * it): four fingers out of the end of the forearm in a fan, each of two joints curled toward the palm, and a thumb out of
 * its side, of the skin's own hand (the last rows of the arm's sides), a quarter bigger than the arm's end. Built onto every player
 * body (MotionRig), shown only while a rock holds them (DiamondBeatdown.handOut): bursting open as it closes, straining
 * (clenching and trembling) now and then, closing as it crumbles.
 * <p>
 * The forearm's frame: down it +y (its end 6 out of its elbow), across it x (the body's left +x), its front -z: the palm
 * faces its front, the thumb on its -x edge. Held out of the rock (DiamondBeatdown.ENCASED: thrust up out of its top
 * beside their head, twisted palm to its user) the palm faces its user and the fingers claw up toward it; the last shot
 * looks down onto it from over it and a little in front, its fingertips in an arc.
 */
public final class DiamondHand {
    private DiamondHand(){}
    static final String NAME="cd_hand";
    /** The fingers' roll out of a fan (degrees, from the -x edge to the +x one), how far they curl at rest (a claw), the thumb's. */
    static final float[] FAN={-38,-13,13,36};
    static final float CURL=28,TIP_CURL=30,THUMB_ROLL=-58,THUMB_PITCH=-24;
    /** How far it clenches as it strains (degrees more at each joint). */
    static final float CLENCH=34;
    /** How big it is drawn (of its own size). */
    static final float SIZE=1.25f;

    public static void build(ModelPartData root,boolean slim){
        var elbow=root.getChild("right_arm").getChild("elbow");
        float x0=slim?-2:-3,w=slim?3:4;
        var hand=elbow.addChild(NAME,ModelPartBuilder.create(),ModelTransform.pivot(x0+w/2f,5.6f,0));
        // (their faces all from the arm's own hand: the last four rows of its front and inner sides, as every skin paints its
        // hand, not its end's face, which some leave dark)
        for(int i=0;i<4;i++){
            float x=(i-1.5f)*w/4.2f,len=i==1||i==2?2.5f:2.2f;
            var base=hand.addChild("finger"+i,ModelPartBuilder.create().uv(44,27).cuboid(-.48f,0,-.55f,.96f,len,1.1f),ModelTransform.pivot(x,0,0));
            base.addChild("tip",ModelPartBuilder.create().uv(44,28).cuboid(-.42f,0,-.48f,.84f,1.8f,.96f),ModelTransform.pivot(0,len,0));
        }
        var thumb=hand.addChild("thumb",ModelPartBuilder.create().uv(44,27).cuboid(-.5f,0,-.55f,1f,1.9f,1.1f),ModelTransform.pivot(-w/2f+.2f,-1.4f,-.2f));
        thumb.addChild("tip",ModelPartBuilder.create().uv(44,28).cuboid(-.44f,0,-.48f,.88f,1.5f,.96f),ModelTransform.pivot(0,1.9f,0));
    }
    /**
     * Whether the cuboid at {@code path} (a path under the forearm, ModelPart.forEachCuboid's) is this hand's: MotionRig
     * moves the forearm's end faces onto the skin's cut line, which would give its fingers' ends the shoulder's colour.
     */
    public static boolean owns(String path){return path.contains(NAME);}
    /** Hidden again (MotionRig.reset, before every frame's pose). */
    public static void reset(BipedEntityModel<?> m){
        var elbow=m.rightArm.getChild("elbow");if(!elbow.hasChild(NAME))return;
        var hand=elbow.getChild(NAME);hand.visible=false;
    }
    /** The hand on {@code player} this frame, if a rock holds them. */
    public static void apply(PlayerEntityModel<AbstractClientPlayerEntity> model,AbstractClientPlayerEntity player,float delta){
        var elbow=model.rightArm.getChild("elbow");if(!elbow.hasChild(NAME))return;
        var hand=elbow.getChild(NAME);
        float[] out=DiamondBeatdown.handOut(player,delta);
        if(out==null){hand.visible=false;return;}
        hand.visible=true;
        pose(hand,out[0],out[1],out[2]);
    }
    /**
     * Its fingers {@code open} (0 a fist, 1 spread), clenching by {@code strain} (0 to 1), {@code since} seconds into the
     * rock (their tremble).
     */
    static void pose(ModelPart hand,float open,float strain,float since){
        float fist=1-open;
        // a little bigger than the arm's own end, so its fingers read in the clip's close shot
        hand.xScale=hand.yScale=hand.zScale=SIZE;
        for(int i=0;i<4;i++){
            var f=hand.getChild("finger"+i);var tip=f.getChild("tip");
            double tremble=Math.sin(since*(29+i*3.1)+i*1.7)*(1.5+5*strain);
            f.roll=rad(FAN[i]*open);
            f.pitch=rad(-(CURL+CLENCH*strain)-70*fist+(float)tremble);
            tip.pitch=rad(-(TIP_CURL+CLENCH*.8f*strain)-80*fist);
        }
        var th=hand.getChild("thumb");
        th.roll=rad(THUMB_ROLL*open-10*fist);th.pitch=rad(THUMB_PITCH*open-30*fist);
        th.getChild("tip").pitch=rad(-12-25*strain-40*fist);
    }
    static float rad(float d){return d*(float)Math.PI/180;}
}
