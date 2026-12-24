package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimson;
import dev.sangwoo.celestialfall.stand.KingCrimsonEntity;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The body a client draws for a player's King Crimson while it is out (2.235.0), as {@link StonePuppet} is Stone Free's:
 * never added to the world, so nothing collides with it, aims at it or saves it; CrimsonPresence places it beside its user
 * each frame and gives it its look and its phantoms.
 */
final class CrimsonPuppet extends KingCrimsonEntity {
    /** Ids no server entity has (GeckoLib keeps each body's animation by its id), apart from the other stands' puppets'. */
    private static int next=-9_000_000;
    final KingCrimsonLook look=new KingCrimsonLook();
    /** The phantoms of it to draw this frame, each its look and how strong it is ({@code alpha}). */
    final List<KingCrimsonLook> phantoms=new ArrayList<>();
    /** Only its phantoms are drawn, no body (what it left where it stood as time jumped: CrimsonErase.left). */
    boolean bodiless;
    /** How far what it does has its body glided from where it stands (blocks; KingCrimsonRenderer): its aura goes with it. */
    Vec3d off=Vec3d.ZERO;
    /** (2.243.1) How flushed it is this frame (0 to 1): its user's T foresees ({@link CrimsonCounter#flush}). */
    float flush;
    CrimsonPuppet(World world){super(KingCrimson.TYPE,world);setId(next--);}
    @Override public KingCrimsonLook look(float delta){return look;}
    @Override public boolean canHit(){return false;}
    /** Puts it where it is drawn this frame, facing {@code yaw} (no motion between ticks: it is placed every frame). */
    void place(Vec3d where,float yaw){
        setPosition(where.x,where.y,where.z);prevX=lastRenderX=where.x;prevY=lastRenderY=where.y;prevZ=lastRenderZ=where.z;
        setYaw(yaw);prevYaw=yaw;setBodyYaw(yaw);prevBodyYaw=yaw;setHeadYaw(yaw);prevHeadYaw=yaw;setPitch(0);prevPitch=0;
    }
}
