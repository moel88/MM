package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.CrazyDiamond;
import dev.sangwoo.celestialfall.stand.CrazyDiamondEntity;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import net.minecraft.world.World;

/**
 * The body a client draws for a player's Crazy Diamond while it is out (2.170.0), as {@link GoldPuppet} is Gold
 * Experience's: never added to the world, so nothing collides with it, aims at it or saves it; DiamondPresence places it
 * beside its user each frame and gives it its look.
 */
final class DiamondPuppet extends CrazyDiamondEntity {
    /** Ids no server entity has (GeckoLib keeps each body's animation by its id), apart from the other stands' puppets'. */
    private static int next=-7_000_000;
    final CrazyDiamondLook look=new CrazyDiamondLook();
    /** (2.229.0) The skin it is drawn in: its user's (DiamondPresence sets it every frame). */
    DiamondSkin skin=DiamondSkin.ORIGINAL;
    DiamondPuppet(World world){super(CrazyDiamond.TYPE,world);setId(next--);}
    @Override public CrazyDiamondLook look(float delta){return look;}
    @Override public int skin(){return skin.number();}
    @Override public boolean canHit(){return false;}
    /** Puts it where it is drawn this frame, facing {@code yaw} (no motion between ticks: it is placed every frame). */
    void place(net.minecraft.util.math.Vec3d where,float yaw){
        setPosition(where.x,where.y,where.z);prevX=lastRenderX=where.x;prevY=lastRenderY=where.y;prevZ=lastRenderZ=where.z;
        setYaw(yaw);prevYaw=yaw;setBodyYaw(yaw);prevBodyYaw=yaw;setHeadYaw(yaw);prevHeadYaw=yaw;setPitch(0);prevPitch=0;
    }
}
