package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.StoneFree;
import dev.sangwoo.celestialfall.stand.StoneFreeEntity;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import net.minecraft.world.World;

/**
 * The body a client draws for a player's Stone Free while it is out (2.190.0), as {@link DiamondPuppet} is Crazy
 * Diamond's: never added to the world, so nothing collides with it, aims at it or saves it; StonePresence places it beside
 * its user each frame and gives it its look.
 */
final class StonePuppet extends StoneFreeEntity {
    /** Ids no server entity has (GeckoLib keeps each body's animation by its id), apart from the other stands' puppets'. */
    private static int next=-8_000_000;
    final StoneFreeLook look=new StoneFreeLook();
    /** (2.230.0) The skin it is drawn in: its user's (StonePresence sets it every frame). */
    StoneSkin skin=StoneSkin.ORIGINAL;
    StonePuppet(World world){super(StoneFree.TYPE,world);setId(next--);}
    @Override public StoneFreeLook look(float delta){return look;}
    @Override public int skin(){return skin.number();}
    @Override public boolean canHit(){return false;}
    /** Puts it where it is drawn this frame, facing {@code yaw} (no motion between ticks: it is placed every frame). */
    void place(net.minecraft.util.math.Vec3d where,float yaw){
        setPosition(where.x,where.y,where.z);prevX=lastRenderX=where.x;prevY=lastRenderY=where.y;prevZ=lastRenderZ=where.z;
        setYaw(yaw);prevYaw=yaw;setBodyYaw(yaw);prevBodyYaw=yaw;setHeadYaw(yaw);prevHeadYaw=yaw;setPitch(0);prevPitch=0;
    }
}
