package dev.sangwoo.celestialfall.stand;

import java.util.Arrays;

/**
 * How King Crimson is drawn in a frame (2.232.0), as the other stands' looks are ({@link StoneFreeLook}): how solid and how
 * large it is and in what colours, how much of each of its stances it holds, and what it does at rest (its act, how far
 * into it and how far it is let be: client/stand/CrimsonIdle), which turns the stance at rest itself.
 */
public final class KingCrimsonLook {
    /** How solid it is (0 to 1), its size, and the share of its colours' red, green and blue. */
    public float alpha=1,scale=1,red=1,green=1,blue=1;
    /** How much of each stance it holds (KingCrimsonStance's order; together 1). */
    public final float[] weights=new float[KingCrimsonStance.NAMES.size()];
    /** Its act at rest (-1 none), how far into it (seconds) and how far it is let be (0 to 1). */
    public int act=-1;public float into,go;

    public KingCrimsonLook(){weights[KingCrimsonStance.IDLE]=1;}
    /** Wholly one stance, solid, at its own size and in its own colours, doing nothing. */
    public KingCrimsonLook only(int stance){
        alpha=scale=red=green=blue=1;Arrays.fill(weights,0);weights[stance]=1;act=-1;into=go=0;return this;
    }
    public KingCrimsonLook set(KingCrimsonLook o){
        alpha=o.alpha;scale=o.scale;red=o.red;green=o.green;blue=o.blue;System.arraycopy(o.weights,0,weights,0,weights.length);act=o.act;into=o.into;go=o.go;return this;
    }
}
