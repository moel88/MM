package dev.sangwoo.celestialfall.stand;

import java.util.List;

/** King Crimson's stances (2.225.0): their names in the poses file and how the figure goes over from one to another. */
public final class KingCrimsonStance {
    /**
     * Floating at rest, bent forward over its hanging arms and glaring from under its brow; standing straight as the model
     * is built, for looking at it; curled up with its fists together as a stand comes out of its user; (2.232.0) the
     * emperor's pose, which it opens into as it comes out and strikes now and then at rest; and the stances its acts at
     * rest go through (client/stand/CrimsonIdle): its fist to its brow, on its way down before its shoulder, drawn back at
     * its ribs, half the way ahead and driven all of it (what Epitaph shows it, and then what it does); its arm raised at
     * one side and swung down at the other (the time between erased); its fist held up before its face; leaning in close
     * (tools/stand/make_king_crimson.py writes them). (2.235.0) And those its R goes through (client/stand/CrimsonMoves):
     * wound up behind its right fist, half the way of the blow, its arm all the way through whom it met in a deep lunge,
     * torn out again; and from behind them, its arm through them holding them up, and driven a little further in. (2.240.0)
     * And those of its blow into the Epitaph's brand on a back: its arm all the way through whom it struck from behind, its
     * face past their shoulder; borne down on them until they kneel; and its arm driven further in. (2.241.0) And those of its
     * E, the heavy blows, each wound up and landing: a right into the belly, a left hook, a right brought down from over its
     * head, a left uppercut (with one on its way up), and the last, drawn all the way back and gone all the way through; and
     * the two its phantoms strike in, knocking away what flies at its user. (2.243.0) And the end of its T's hand: gone
     * through whoever struck and all the way down before them. (2.244.0) And those of its basic attack, each blow wound up,
     * landing and gone on through: the back of its left fist, its right fist (with
     * one on its way), its left hand edge on, level across (with one on its way), and its
     * right hand edge on, down across from over its shoulder.
     */
    public static final List<String> NAMES=List.of("idle","stand","summon","hero","idle_brow","idle_lower","idle_draw","idle_drive","idle_pierce","idle_raise","idle_cut","idle_grip","idle_loom",
        "r_coil","r_thrust","r_through","r_rip","r_held","r_deep","b_through","b_held","b_deep",
        "h1_hit","h2_wind","h2_hit","h3_wind","h3_hit","h4_wind","h4_half","h4_hit","h5_wind","h5_thru","h_swat_r","h_swat_l","t_cleave",
        "m1_wind","m1_hit","m1_thru","m2_wind","m2_half","m2_hit","m3_wind","m3_half","m3_hit","m3_thru","m4_wind","m4_hit","m4_thru","m4_rise");
    public static final int IDLE=0,STAND=1,SUMMON=2,HERO=3,BROW=4,LOWER=5,DRAW=6,DRIVE=7,PIERCE=8,RAISE=9,CUT=10,GRIP=11,LOOM=12,
        COIL=13,THRUST=14,THROUGH=15,RIP=16,HELD=17,DEEP=18,DIVE=19,BORNE=20,BORNE_DEEP=21,
        STRAIGHT=22,HOOK_BACK=23,HOOK=24,CHOP_UP=25,CHOP=26,UPPER_LOW=27,UPPER_HALF=28,UPPER=29,LAST_BACK=30,LAST_THROUGH=31,SWAT_RIGHT=32,SWAT_LEFT=33,CLEAVE=34,
        BACKHAND_IN=35,BACKHAND=36,BACKHAND_OUT=37,FIST_BACK=38,FIST_HALF=39,FIST=40,EDGE_BACK=41,EDGE_HALF=42,EDGE=43,EDGE_ACROSS=44,HEW_UP=45,HEW=46,HEW_DOWN=47,HEW_RISE=48;
    /** The stances the figure ("/botand crimson") can be summoned in (the first of them: the rest are its acts'). */
    public static final int FIGURES=4;
    /** How long the figure takes to go over from one stance to another (ticks). */
    public static final float CROSSFADE=12;
    private KingCrimsonStance(){}
    /** How far (0 to 1) a change made {@code ticks} ago has gone: eased in and out, so no joint starts or stops with a jolt. */
    public static float crossfade(float ticks){float k=Math.max(0,Math.min(1,ticks/CROSSFADE));return k*k*(3-2*k);}
}
