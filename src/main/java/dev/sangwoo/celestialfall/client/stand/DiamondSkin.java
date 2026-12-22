package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandSkins;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/**
 * How Crazy Diamond is drawn in each of its skins (2.229.0, StandSkins). Its own look, the original, is a body sculpted out
 * of blocks from nothing after the anime's design (user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘", after King
 * Crimson's; tools/stand/sculpt_crazy_diamond.py and make_crazy_diamond.py): blocks a quarter of a unit across, the light
 * on them painted. "픽셀" (pixel) is the body built from the skin the user sent (its own look from 2.168.0 to 2.228.0;
 * tools/stand/import_crazy_diamond_pixel.py). Each has its model, texture and stances, its body, which its bones move with
 * dual quaternions (GoldExperienceMesh), and where its fists and shoulders are in its stances (its generator writes them).
 * Both have the same joints at the same heights and are drawn at the same size (CrazyDiamondRenderer). The stand and its
 * skills go by the skin of whoever's stand it is: its rules, reach and timing are the stand's.
 */
public enum DiamondSkin {
    /** The body sculpted out of blocks: 31.5 units to the top of its helmet, 1.97 blocks. */
    ORIGINAL(StandSkins.ORIGINAL,"crazy_diamond",true),
    /** The body from the skin the user sent: 32 units, two blocks. */
    PIXEL(StandSkins.DIAMOND_PIXEL,"crazy_diamond_pixel",false);

    /** Its name among Crazy Diamond's skins (StandSkins: "original" for its own look). */
    public final String id;
    /** Its model and texture, and what its texture in the clip's khaki is registered as (CrazyDiamondModel.khaki). */
    public final Identifier model,texture,khaki;
    /** Its stances, where its fists are in them, and its body (GoldExperienceMesh). */
    final String poses,fists,mesh;
    /** Whether its body is sculpted out of blocks (tools/stand/sculpt.py): closed all round, only the outsides of its faces drawn. The other's plates are seen from both their sides. */
    final boolean sculpted;
    private float[][][] fistsAt,shouldersAt;

    DiamondSkin(String id,String name,boolean sculpted){
        // (the mod's id as a constant: the mod's own class, with all it registers, is not loaded to name a file)
        this.id=id;model=new Identifier(CelestialFall.ID,"geo/entity/"+name+".geo.json");texture=new Identifier(CelestialFall.ID,"textures/entity/"+name+".png");khaki=new Identifier(CelestialFall.ID,"dynamic/"+name+"_khaki");
        poses="/assets/celestialfall/stands/"+name+"_poses.json";fists="/assets/celestialfall/stands/"+name+"_fists.json";mesh="stands/"+name+"_mesh.bin";this.sculpted=sculpted;
    }
    /** Where its fists' knuckles are in each stance (blocks ahead, to its right and up from its feet, at its size 1; [stance][side]). */
    public float[][][] fists(){if(fistsAt==null)fistsAt=points("");return fistsAt;}
    /** Where its shoulders' joints are in each stance (the same way). */
    public float[][][] shoulders(){if(shouldersAt==null)shouldersAt=points("_shoulder");return shouldersAt;}
    /** Its number among Crazy Diamond's skins (StandSkins): what the server tells every client in sight. */
    public int number(){return Math.max(0,StandSkins.number("crazy_diamond",id));}

    /** The skin numbered {@code number} among Crazy Diamond's (StandSkins): its own look for 0 or any number it has not. */
    public static DiamondSkin of(int number){
        String id=StandSkins.skin("crazy_diamond",number);
        for(var skin:values())if(skin.id.equals(id))return skin;
        return ORIGINAL;
    }
    /** The skin a player's Crazy Diamond is drawn in, as the server says (their stand's tracked skin); its own look for anyone else. */
    public static DiamondSkin of(Entity user){return theirs(user)?of(((StandHolder)user).botand$standSkin()):ORIGINAL;}
    /** Whether a player's stand is Crazy Diamond as the server tracks it (their profile's, kept as they die). */
    public static boolean theirs(Entity user){return user instanceof StandHolder holder&&"crazy_diamond".equals(holder.botand$getStand());}
    /** The same, for a player known by id (its own look if they are not in this client's world). */
    public static DiamondSkin of(UUID user){
        var mc=MinecraftClient.getInstance();
        return mc==null||mc.world==null||user==null?ORIGINAL:of(mc.world.getPlayerByUuid(user));
    }

    /** The knuckles in each stance, or (with {@code "_shoulder"}) the shoulders' joints, from the file its generator writes with its stances. */
    private float[][][] points(String what){
        var names=CrazyDiamondStance.NAMES;float[][][] out=new float[names.size()][2][3];float unit=CrazyDiamondRenderer.SCALE/16f;
        try(var in=DiamondSkin.class.getResourceAsStream(fists)){
            var root=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"fists"),StandardCharsets.UTF_8)).getAsJsonObject();
            for(int s=0;s<names.size();s++){
                var stance=root.getAsJsonObject(names.get(s));if(stance==null)continue;
                for(int side=0;side<2;side++){
                    var p=stance.getAsJsonArray((side==0?"left":"right")+what);if(p==null)continue;
                    // model units (front -z, its right -x, up +y) to blocks ahead, to its right and up
                    out[s][side][0]=-p.get(2).getAsFloat()*unit;out[s][side][1]=-p.get(0).getAsFloat()*unit;out[s][side][2]=p.get(1).getAsFloat()*unit;
                }
            }
        }catch(Exception e){
            CelestialFall.LOGGER.error("Crazy Diamond's fists ("+name()+") could not be read",e);
        }
        return out;
    }
}
