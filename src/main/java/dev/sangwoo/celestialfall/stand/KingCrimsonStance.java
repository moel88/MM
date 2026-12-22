package dev.sangwoo.celestialfall.stand;

import java.util.List;

/** King Crimson's stances (2.225.0): their names in the poses file and how the figure goes over from one to another. */
public final class KingCrimsonStance {
    /**
     * Floating at rest, hunched forward and glaring from under its brow, its right hand half clenched before it and its left
     * hanging open; standing straight as the model is built, for looking at it; curled up with its fists together as a stand
     * comes out of its user (tools/stand/make_king_crimson.py writes them).
     */
    public static final List<String> NAMES=List.of("idle","stand","summon");
    public static final int IDLE=0,STAND=1,SUMMON=2;
    /** The stances the figure ("/botand crimson") can be summoned in. */
    public static final int FIGURES=3;
    /** How long the figure takes to go over from one stance to another (ticks). */
    public static final float CROSSFADE=12;
    private KingCrimsonStance(){}
    /** How far (0 to 1) a change made {@code ticks} ago has gone: eased in and out, so no joint starts or stops with a jolt. */
    public static float crossfade(float ticks){float k=Math.max(0,Math.min(1,ticks/CROSSFADE));return k*k*(3-2*k);}
}
