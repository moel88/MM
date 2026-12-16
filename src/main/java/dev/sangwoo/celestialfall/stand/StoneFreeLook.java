package dev.sangwoo.celestialfall.stand;

/**
 * How Stone Free looks in a frame as a stand beside its user (2.190.0; the figure "/botand stonefree" stands has none), as
 * the other stands' looks are ({@link CrazyDiamondLook}) less what it has none of: its model came with no animation, so it
 * has no stances and nothing of it turns. How far it is out of its user (0 inside them, 1 at its place), how solid and how
 * large it is, how strongly its blue aura wraps it and its user, its colour (its afterimages are tinted), how dark its
 * shadow is, and how its whole body leans as it follows its user (degrees: forward, and to the side it goes).
 */
public final class StoneFreeLook {
    public float out=1,alpha=1,scale=1,glow,red=1,green=1,blue=1,shadow=1,lean,roll;

    public StoneFreeLook set(StoneFreeLook o){
        out=o.out;alpha=o.alpha;scale=o.scale;glow=o.glow;red=o.red;green=o.green;blue=o.blue;shadow=o.shadow;lean=o.lean;roll=o.roll;
        return this;
    }
    /** This look made {@code a} gone {@code k} of the way to {@code b} (either may be this one). */
    public StoneFreeLook mix(StoneFreeLook a,StoneFreeLook b,float k){
        float j=1-k;
        out=a.out*j+b.out*k;alpha=a.alpha*j+b.alpha*k;scale=a.scale*j+b.scale*k;glow=a.glow*j+b.glow*k;
        red=a.red*j+b.red*k;green=a.green*j+b.green*k;blue=a.blue*j+b.blue*k;shadow=a.shadow*j+b.shadow*k;
        lean=a.lean*j+b.lean*k;roll=a.roll*j+b.roll*k;
        return this;
    }
}
