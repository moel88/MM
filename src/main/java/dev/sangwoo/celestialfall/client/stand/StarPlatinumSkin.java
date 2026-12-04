package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandSkins;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/**
 * How Star Platinum is drawn in each of its skins (2.164.0, StandSkins). Its own look, the original, is since 2.166.0 the
 * body built from the Minecraft skin the user sent (user request: "스타플래티나 너 잘못 만들었어 지금 만들고 있는게
 * 스킨이야"; asked and answered: "픽셀을 원본으로 교체", as Gold Experience's own look since 2.162.0; its skin "픽셀" from
 * 2.164.0 to 2.165.0: user request "이번에는 스타플래티넘", asked and answered then "골익 원본과 같게", the mane, the
 * scarf's flying end and the loincloth "셋 다 원작처럼 더하고 흩날리게"; tools/stand/import_star_platinum.py and
 * make_star_platinum.py): the skin's pixels as they are, its outer layer raised as armour, its joints bending without a
 * gap (dual quaternions, as Gold Experience's own look), its stances the box-built figure's carried over. "클래식"
 * (classic) is the box-built figure (tools/stand/make_star_platinum_classic.py), its own look from 2.50.0 to 2.165.0.
 * Each has its model, texture and stances, its size, where it leans as it follows, its shadow, and how big a unit of
 * its model is against the box-built figure's (the movement on top of its stances, StarPlatinumMotion, is written in the
 * figure's units). The stand and its skills go by the skin of whoever's stand it is: its rules, reach and timing are
 * the stand's. Only its own look acts at rest and changes its face (StandPresence, StarIdle: user request "스킨들은
 * 애니메이션 넣지마").
 */
public enum StarPlatinumSkin {
    /**
     * The body from the skin the user sent: its head's top at 32.5 units drawn at .98462, 2.0 blocks (the box-built
     * figure's head under its hair), the mane rising over it; its waist at its hips, 13 units. Skinned with dual
     * quaternions; its eyelids (2.166.0) over its two-pixel eyes.
     */
    ORIGINAL(StandSkins.ORIGINAL,"star_platinum","stands/star_platinum_mesh.bin",true,.98462f,13f,.45f),
    /** (2.166.0) The box-built figure, its own look until 2.165.0: 44.35 units to the top of its hair, drawn at .72; its waist at 24 units. */
    CLASSIC(StandSkins.STAR_CLASSIC,"star_platinum_classic",null,false,.72f,24f,.45f);

    /** Its name among Star Platinum's skins (StandSkins: "original" for its own look). */
    public final String id;
    /**
     * Its model and texture, its stances, where its fists, shoulders and mouth are in them (its generator writes them),
     * and (a body made of triangles) its body, which GoldExperienceMesh skins.
     */
    public final Identifier model,texture;final String poses,fists,geo,mesh;
    /** Whether its body is skinned with dual quaternions (its joints bend round) rather than blended linearly. */
    final boolean dual;
    /** Its size (the model's units to blocks, sixteen units to a block at 1). */
    public final float scale;
    /** The height it leans about as it follows, and its shells glow from (blocks above its feet, at its size). */
    public final float waist;
    /** Its shadow's radius (blocks). */
    final float shadow;
    /** A unit of the box-built figure's model in this one's units: the movement on top of the stances is the same in blocks. */
    final float unit;

    StarPlatinumSkin(String id,String name,String mesh,boolean dual,float scale,float waist,float shadow){
        // (the mod's id as a constant: the mod's own class, with all it registers, is not loaded to name a file)
        this.id=id;model=new Identifier(CelestialFall.ID,"geo/entity/"+name+".geo.json");texture=new Identifier(CelestialFall.ID,"textures/entity/"+name+".png");
        poses="/assets/celestialfall/stands/"+name+"_poses.json";fists="/assets/celestialfall/stands/"+name+"_fists.json";geo="/assets/"+model.getNamespace()+"/"+model.getPath();this.mesh=mesh;this.dual=dual;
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
