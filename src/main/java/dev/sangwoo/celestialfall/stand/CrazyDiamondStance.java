package dev.sangwoo.celestialfall.stand;

import java.util.List;

/** Crazy Diamond's stances (2.168.0): their names in the poses file and how the figure goes over from one to another. */
public final class CrazyDiamondStance {
    /**
     * Floating at rest; the pose it strikes ("도라!": its left side turned forward, its left fist held out, its right
     * cocked by its head); standing straight as the model is built, for looking at it; curled up as a stand comes out of
     * its user (tools/stand/make_crazy_diamond.py writes them). (2.170.0) Its rush's: the guard, and a fist thrown out
     * straight, left or right, at the middle, high or low. (2.171.0) Its R's: wound up, and its one heavy punch thrown.
     * (2.175.0) Its T's slash of its user's blood, swung with them: wound up by the left shoulder, and thrown out to the
     * right front. (2.179.0) Its G's: seizing whom it struck by the collar, and still holding them up with its right fist
     * drawn back.
     * (2.182.0) Its H's: both fists raised high over its head, floating up; crouched on its knee with both fists hammered
     * down on the ground. (2.183.0, the Fallingstar Beast's Reverse Gravity) Reared up high over the broken ground with its
     * arms flung up and out as it lifts everyone off it; and straining, its arms higher and wider, its back arched further
     * (it heaves between the two as they hang). Its right fist's mending of 2.182.0 is gone: it mends with both, as it broke.
     * (2.184.0) Its basic attack's four punches (Gold Experience's): a left jab, a right cross, a left hook and a right with
     * the whole body behind it, each loaded and thrown.
     */
    public static final List<String> NAMES=List.of("idle","hero","stand","summon","guard","rush_l","rush_l_hi","rush_l_lo","rush_r","rush_r_hi","rush_r_lo","dora_wind","dora","cut_wind","cut","grab","grab_cock","smash_wind","smash","lift","lift_strain",
        "jab_wind","jab","cross_wind","cross","hook_wind","hook","finish_wind","finish");
    public static final int IDLE=0,HERO=1,STAND=2,SUMMON=3,GUARD=4,RUSH_L=5,RUSH_L_HI=6,RUSH_L_LO=7,RUSH_R=8,RUSH_R_HI=9,RUSH_R_LO=10,DORA_WIND=11,DORA=12,CUT_WIND=13,CUT=14,GRAB=15,GRAB_COCK=16,
        SMASH_WIND=17,SMASH=18,LIFT=19,LIFT_STRAIN=20,
        JAB_WIND=21,JAB=22,CROSS_WIND=23,CROSS=24,HOOK_WIND=25,HOOK=26,FINISH_WIND=27,FINISH=28;
    /** The stances the figure ("/botand diamond") can be summoned in: the first four (the rush's are a stand's). */
    public static final int FIGURES=4;
    /** Whether a stance is one it fights in (the guard, the rush's): its own movement at rest stills as it takes one. */
    public static boolean fighting(int stance){return stance>=GUARD;}
    /** How long the figure takes to go over from one stance to another (ticks). */
    public static final float CROSSFADE=12;
    private CrazyDiamondStance(){}
    /** How far (0 to 1) a change made {@code ticks} ago has gone: eased in and out, so no joint starts or stops with a jolt. */
    public static float crossfade(float ticks){float k=Math.max(0,Math.min(1,ticks/CROSSFADE));return k*k*(3-2*k);}
}
