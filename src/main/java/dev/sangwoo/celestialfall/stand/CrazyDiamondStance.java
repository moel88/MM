package dev.sangwoo.celestialfall.stand;

import java.util.List;

/** Crazy Diamond's stances (2.168.0): their names in the poses file and how the figure goes over from one to another. */
public final class CrazyDiamondStance {
    /**
     * Floating at rest; the pose it strikes ("도라!": its left side turned forward, its left fist held out, its right
     * cocked by its head); standing straight as the model is built, for looking at it; curled up as a stand comes out of
     * its user (tools/stand/make_crazy_diamond.py writes them).
     */
    public static final List<String> NAMES=List.of("idle","hero","stand","summon");
    public static final int IDLE=0,HERO=1,STAND=2,SUMMON=3;
    /** How long the figure takes to go over from one stance to another (ticks). */
    public static final float CROSSFADE=12;
    private CrazyDiamondStance(){}
    /** How far (0 to 1) a change made {@code ticks} ago has gone: eased in and out, so no joint starts or stops with a jolt. */
    public static float crossfade(float ticks){float k=Math.max(0,Math.min(1,ticks/CROSSFADE));return k*k*(3-2*k);}
}
