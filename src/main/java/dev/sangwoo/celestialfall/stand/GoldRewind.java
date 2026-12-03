package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.engine.Rewind;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

/**
 * (2.160.0) Gold Experience's skills on the combat engine judged where their presser saw the others (engine.Rewind):
 * a skill pressed through the engine's input keeps the delta its press was taken with (Rewind.delta), and whom its
 * blow, hand or burst reaches is judged at {@code then=Rewind.back(now,delta)}. A skill with no presser's time (the old
 * packet's, a boss's) has {@code then==now} and is judged exactly as before 2.160.0: by where the others stand now.
 */
final class GoldRewind {
    private GoldRewind(){}
    /** The tick a blow of a skill pressed with {@code delta} (negative: untimed) is judged at, landing at {@code now}. */
    static long then(long now,long delta){return Rewind.back(now,delta);}
    /** Where {@code e}'s feet were at {@code then}: as they stand now when {@code then} is now (untimed: as before 2.160.0). */
    static Vec3d feet(LivingEntity e,long then,long now){return then>=now?e.getPos():Rewind.feet(e,then);}
    /** How much a search box round its caster grows to find those who were in it at {@code then} (the engine's .6 a tick). */
    static double grow(long then,long now){return .6*Math.max(0,now-then);}
}
