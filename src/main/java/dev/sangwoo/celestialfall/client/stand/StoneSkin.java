package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandSkins;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/**
 * How Stone Free is drawn in each of its skins (2.230.0, StandSkins). Its own look, the original, is a body sculpted out of
 * blocks from nothing after the anime's design (user requests: "스톤프리도 리메이크 해줘", "본떠서 만들어줘", after King
 * Crimson's; tools/stand/sculpt_stone_free.py): blocks a quarter of a unit across, the light on them painted, moved by its
 * bones with dual quaternions (GoldExperienceMesh). "픽셀" (pixel) is the model the user made (its own look from 2.189.0 to
 * 2.229.0; tools/stand/import_stone_free.py), drawn as it is, cube by cube as GeckoLib draws a Bedrock model. Both have the
 * same joints in the same places and their fists end as far from their shoulders, so the same stances turn both
 * (StoneFreePoses) and its skills reach from the same places (StoneRush.fists); only what the thread of its strong punch is
 * wound round is each one's own (StoneThreads). The stand and its skills go by the skin of whoever's stand it is: its rules,
 * reach and timing are the stand's.
 */
public enum StoneSkin {
    /** The body sculpted out of blocks: 31.25 units to the top of its head, 1.95 blocks. */
    ORIGINAL(StandSkins.ORIGINAL,"stone_free",true),
    /** The model the user made (its file V8): 31.68 units, 1.98 blocks. */
    PIXEL(StandSkins.STONE_PIXEL,"stone_free_pixel",false);

    /** Its name among Stone Free's skins (StandSkins: "original" for its own look). */
    public final String id;
    /** Its model and texture. */
    public final Identifier model,texture;
    /** What the thread its right arm runs out on is laid out by (StoneThreads), and its body (GoldExperienceMesh; null: the cubes of its model). */
    final String threads,mesh;
    /** Whether its body is sculpted out of blocks (tools/stand/sculpt.py): closed all round, only the outsides of its faces drawn. */
    final boolean sculpted;

    StoneSkin(String id,String name,boolean sculpted){
        // (the mod's id as a constant: the mod's own class, with all it registers, is not loaded to name a file)
        this.id=id;model=new Identifier(CelestialFall.ID,"geo/entity/"+name+".geo.json");texture=new Identifier(CelestialFall.ID,"textures/entity/"+name+".png");
        threads="/assets/celestialfall/stands/"+name+"_threads.json";mesh=sculpted?"stands/"+name+"_mesh.bin":null;this.sculpted=sculpted;
    }
    /** Its number among Stone Free's skins (StandSkins): what the server tells every client in sight. */
    public int number(){return Math.max(0,StandSkins.number("stone_free",id));}

    /** The skin numbered {@code number} among Stone Free's (StandSkins): its own look for 0 or any number it has not. */
    public static StoneSkin of(int number){
        String id=StandSkins.skin("stone_free",number);
        for(var skin:values())if(skin.id.equals(id))return skin;
        return ORIGINAL;
    }
    /** The skin a player's Stone Free is drawn in, as the server says (their stand's tracked skin); its own look for anyone else. */
    public static StoneSkin of(Entity user){return theirs(user)?of(((StandHolder)user).botand$standSkin()):ORIGINAL;}
    /** Whether a player's stand is Stone Free as the server tracks it (their profile's, kept as they die). */
    public static boolean theirs(Entity user){return user instanceof StandHolder holder&&"stone_free".equals(holder.botand$getStand());}
}
