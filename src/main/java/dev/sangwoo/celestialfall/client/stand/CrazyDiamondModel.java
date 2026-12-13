package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.CrazyDiamondEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * Crazy Diamond's GeckoLib model (2.168.0): the skeleton under the body built from the user's skin
 * (tools/stand/import_crazy_diamond.py; {@link CrazyDiamondRenderer} draws the body). Each frame every bone takes the pose
 * the figure's stance asks for (crossfaded when it changes) and its own movement on top ({@link CrazyDiamondPoses}); a
 * stand beside its user (2.170.0) takes the pose its look's stances weigh to, with what trails on it as it follows.
 */
public final class CrazyDiamondModel extends GeoModel<CrazyDiamondEntity> {
    static final Identifier MODEL=CelestialFall.id("geo/entity/crazy_diamond.geo.json");
    static final Identifier TEXTURE=CelestialFall.id("textures/entity/crazy_diamond.png");
    static final Identifier ANIMATION=CelestialFall.id("animations/entity/crazy_diamond.animation.json");
    private final CrazyDiamondPoses poses=new CrazyDiamondPoses();
    private final float[] pose=new float[6];

    @Override public Identifier getModelResource(CrazyDiamondEntity e){return MODEL;}
    @Override public Identifier getTextureResource(CrazyDiamondEntity e){
        var look=e.look(0);
        return look!=null&&look.khaki?khaki():TEXTURE;
    }
    /**
     * (2.181.0) Its texture in the clip's yellow light (its beatdown's rush from its own eyes, the clip's: its arms come at
     * them khaki): each texel's own light and dark (its luminance, stretched from LOW to HIGH) along the clip's khaki
     * (KHAKI: dark olive in its shadows, pale khaki where its steel is), made once from its texture when first drawn (its
     * own texture while that cannot be done).
     */
    static Identifier khaki(){
        if(!khakiTried){
            khakiTried=true;
            var mc=MinecraftClient.getInstance();
            try(var in=mc.getResourceManager().getResource(TEXTURE).orElseThrow().getInputStream()){
                NativeImage image=NativeImage.read(in);
                for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)image.setColor(x,y,khaki(image.getColor(x,y)));
                mc.getTextureManager().registerTexture(KHAKI_TEXTURE,new NativeImageBackedTexture(image));
                khakiMade=true;
            }catch(Exception ex){
                CelestialFall.LOGGER.error("Crazy Diamond's khaki texture could not be made; its own is drawn instead",ex);
            }
        }
        return khakiMade?KHAKI_TEXTURE:TEXTURE;
    }
    static final Identifier KHAKI_TEXTURE=CelestialFall.id("dynamic/crazy_diamond_khaki");
    private static boolean khakiTried,khakiMade;
    /** The clip's khaki: from its shadows (dark olive) to its light (pale khaki), at the luminance stops {@code KHAKI_AT}. */
    static final int[] KHAKI={0x4a4422,0x767040,0xa09c5c,0xccc892,0xecead0};
    static final float[] KHAKI_AT={0,.3f,.55f,.8f,1};
    /** The luminance taken as the khaki's darkest and lightest. */
    static final float LOW=.15f,HIGH=.8f;
    /** A texel (ABGR) in the clip's khaki: its alpha kept. */
    static int khaki(int abgr){
        int r=abgr&255,g=abgr>>8&255,b=abgr>>16&255;
        float l=(.2126f*r+.7152f*g+.0722f*b)/255f,x=Math.max(0,Math.min(1,(l-LOW)/(HIGH-LOW)));
        int i=0;while(i<KHAKI_AT.length-2&&x>KHAKI_AT[i+1])i++;
        float k=(x-KHAKI_AT[i])/(KHAKI_AT[i+1]-KHAKI_AT[i]);
        int c0=KHAKI[i],c1=KHAKI[i+1];
        int nr=Math.round((c0>>16&255)+((c1>>16&255)-(c0>>16&255))*k),ng=Math.round((c0>>8&255)+((c1>>8&255)-(c0>>8&255))*k),nb=Math.round((c0&255)+((c1&255)-(c0&255))*k);
        return abgr&0xff000000|nb<<16|ng<<8|nr;
    }
    @Override public Identifier getAnimationResource(CrazyDiamondEntity e){return ANIMATION;}

    @Override public void setCustomAnimations(CrazyDiamondEntity e,long id,AnimationState<CrazyDiamondEntity> state){
        float delta=state.getPartialTick(),k=e.blend(delta);
        double t=(e.age+delta)/20.0;
        var look=e.look(delta);
        for(CoreGeoBone bone:getAnimationProcessor().getRegisteredBones()){
            var rest=bone.getInitialSnapshot();if(rest==null)continue;
            String name=bone.getName();
            // (2.170.0) a stand beside its user goes by its look, the figure by its stance
            if(look!=null)poses.blend(name,look,t,pose);else poses.pose(name,e.previousStance(),e.stance(),k,t,pose);
            // and what trails and swings on it as it follows its user
            if(look!=null)GoldFollow.add(name,look,pose);
            // the poses are written the way Blockbench writes a turn; GeckoLib keeps x and y turned the other way
            bone.setRotX(rest.getRotX()-(float)Math.toRadians(pose[0]));
            bone.setRotY(rest.getRotY()-(float)Math.toRadians(pose[1]));
            bone.setRotZ(rest.getRotZ()+(float)Math.toRadians(pose[2]));
            bone.setPosX(pose[3]);bone.setPosY(pose[4]);bone.setPosZ(pose[5]);
            // (2.170.0) the rush's arms, bigger from the shoulder (set every frame: the bones are the model's, shared by every body it draws)
            if(name.equals("left_arm")||name.equals("right_arm")){float a=look==null?1:name.equals("left_arm")?look.armL:look.armR;bone.setScaleX(a);bone.setScaleY(a);bone.setScaleZ(a);}
        }
    }
}
