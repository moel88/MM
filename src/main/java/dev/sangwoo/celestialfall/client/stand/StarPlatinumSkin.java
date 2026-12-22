package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandSkins;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/**
 * How Star Platinum is drawn in each of its skins (2.164.0, StandSkins). Its own look, the original, is since 2.227.0 a
 * body sculpted out of blocks from nothing after the anime's design (user request: "이제 모든 스탠드들을 저렇게 리메이크
 * 해줘", after King Crimson's; tools/stand/sculpt_star_platinum.py): blocks a quarter of a unit across, the light on them
 * painted. "픽셀" (pixel) is the body built from the Minecraft skin the user sent (its own look from 2.166.0 to 2.226.2:
 * user request "스타플래티나 너 잘못 만들었어 지금 만들고 있는게 스킨이야", asked and answered: "픽셀을 원본으로 교체"; a skin
 * from 2.164.0 to 2.165.0, "이번에는 스타플래티넘"; tools/stand/import_star_platinum_pixel.py): the skin's pixels as they
 * are, its outer layer raised as armour. Both have the mane, the scarf's flying end and the loincloth as the user asked ("셋
 * 다 원작처럼 더하고 흩날리게"), joints that bend without a gap (dual quaternions) and the box-built figure's stances carried
 * over (tools/stand/make_star_platinum.py). "클래식"
 * (classic) is the box-built figure (tools/stand/make_star_platinum_classic.py), its own look from 2.50.0 to 2.165.0.
 * Each has its model, texture and stances, its size, where it leans as it follows, its shadow, and how big a unit of
 * its model is against the box-built figure's (the movement on top of its stances, StarPlatinumMotion, is written in the
 * figure's units). The stand and its skills go by the skin of whoever's stand it is: its rules, reach and timing are
 * the stand's. Only its own look acts at rest and changes its face (StandPresence, StarIdle: user request "스킨들은
 * 애니메이션 넣지마").
 */
public enum StarPlatinumSkin {
    /**
     * (2.227.0) The body sculpted out of blocks: its head's top at 31.75 units under the mane, 1.95 blocks (39.25 to the
     * mane's tips), drawn at .98462 as the one built from the skin was; its waist at its hips, 13 units. Skinned with dual
     * quaternions; its eyelids over its eyes.
     */
    ORIGINAL(StandSkins.ORIGINAL,"star_platinum","stands/star_platinum_mesh.bin",true,true,.98462f,13f,.45f),
    /** (2.166.0) The box-built figure, its own look until 2.165.0: 44.35 units to the top of its hair, drawn at .72; its waist at 24 units. */
    CLASSIC(StandSkins.STAR_CLASSIC,"star_platinum_classic",null,false,false,.72f,24f,.45f),
    /**
     * The body from the skin the user sent (its own look until 2.226.2): its head's top at 32.5 units drawn at .98462, 2.0
     * blocks (the box-built figure's head under its hair), the mane rising over it; its waist at its hips, 13 units. Skinned
     * with dual quaternions; it has eyelids, but acts at rest no more than any skin.
     */
    PIXEL(StandSkins.STAR_PIXEL,"star_platinum_pixel","stands/star_platinum_pixel_mesh.bin",true,false,.98462f,13f,.45f);

    /** Its name among Star Platinum's skins (StandSkins: "original" for its own look). */
    public final String id;
    /**
     * Its model and texture, its stances, where its fists, shoulders and mouth are in them (its generator writes them),
     * and (a body made of triangles) its body, which GoldExperienceMesh skins.
     */
    public final Identifier model,texture;final String poses,fists,geo,mesh;
    /** Whether its body is skinned with dual quaternions (its joints bend round) rather than blended linearly. */
    final boolean dual;
    /**
     * (2.227.0) Whether its body is sculpted out of blocks (tools/stand/sculpt.py): closed all round, only the outsides of
     * its faces drawn (its layers cull: StarPlatinumRenderer). The others' plates are seen from both their sides.
     */
    final boolean sculpted;
    /** Its size (the model's units to blocks, sixteen units to a block at 1). */
    public final float scale;
    /** The height it leans about as it follows, and its shells glow from (blocks above its feet, at its size). */
    public final float waist;
    /** Its shadow's radius (blocks). */
    final float shadow;
    /** A unit of the box-built figure's model in this one's units: the movement on top of the stances is the same in blocks. */
    final float unit;

    StarPlatinumSkin(String id,String name,String mesh,boolean dual,boolean sculpted,float scale,float waist,float shadow){
        // (the mod's id as a constant: the mod's own class, with all it registers, is not loaded to name a file)
        this.id=id;model=new Identifier(CelestialFall.ID,"geo/entity/"+name+".geo.json");texture=new Identifier(CelestialFall.ID,"textures/entity/"+name+".png");
        poses="/assets/celestialfall/stands/"+name+"_poses.json";fists="/assets/celestialfall/stands/"+name+"_fists.json";geo="/assets/"+model.getNamespace()+"/"+model.getPath();this.mesh=mesh;this.dual=dual;this.sculpted=sculpted;
        this.scale=scale;this.waist=waist/16*scale;this.shadow=shadow;unit=.72f/scale;
    }
    /** Its number among Star Platinum's skins (StandSkins): what the server tells every client in sight. */
    public int number(){return Math.max(0,StandSkins.number("star_platinum",id));}

    /** The skin numbered {@code number} among Star Platinum's (StandSkins): its own look for 0 or any number it has not. */
    public static StarPlatinumSkin of(int number){
        String id=StandSkins.skin("star_platinum",number);
        for(var skin:values())if(skin.id.equals(id))return skin;
        return ORIGINAL;
    }
    /**
     * The skin a player's Star Platinum is drawn in, as the server says (their stand's tracked skin, which is their
     * stand's: someone else's number means another stand's skin); its own look for anyone else.
     */
    public static StarPlatinumSkin of(Entity user){return theirs(user)?of(((StandHolder)user).botand$standSkin()):ORIGINAL;}
    /**
     * Whether a player's stand is Star Platinum as the server tracks it (their profile's, kept as they die): what makes
     * their tracked skin number one of its skins.
     */
    public static boolean theirs(Entity user){return user instanceof StandHolder holder&&"star_platinum".equals(holder.botand$getStand());}
    /** The same, for a player known by id (its own look if they are not in this client's world). */
    public static StarPlatinumSkin of(UUID user){
        var mc=MinecraftClient.getInstance();
        return mc==null||mc.world==null||user==null?ORIGINAL:of(mc.world.getPlayerByUuid(user));
    }
}
