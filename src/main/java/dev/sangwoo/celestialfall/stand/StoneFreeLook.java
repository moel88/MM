package dev.sangwoo.celestialfall.stand;

/**
 * How Stone Free looks in a frame as a stand beside its user (2.190.0; the figure "/botand stonefree" stands has none), as
 * the other stands' looks are ({@link CrazyDiamondLook}): (2.197.0) how much of each stance it holds ({@link
 * StoneFreeStance}: at rest unless its timeline says otherwise), how far it is out of its user (0 inside them, 1 at its
 * place), how solid and how large it is, how strongly its blue aura wraps it and its user, its colour (its afterimages
 * are tinted), how dark its shadow is, and how its whole body leans as it follows its user (degrees: forward, and to the
 * side it goes).
 */
public final class StoneFreeLook {
    public final float[] weights=new float[StoneFreeStance.NAMES.size()];
    public float out=1,alpha=1,scale=1,glow,red=1,green=1,blue=1,shadow=1,lean,roll;
    /**
     * (2.197.0) What trails on it as it follows its user (client/stand/GoldFollow, as the other stands'): how fast it goes
     * forward and to its right in its own frame (blocks a second), the same followed slowly (its legs' follow-through),
     * the swing of what hangs (degrees) and how far round its head looks ahead of its body (degrees). All 0 on an
     * afterimage's first frame and as it comes out or goes back.
     */
    public float trailF,trailS,lagF,lagS,swingF,swingS,lead;
    public StoneFreeLook(){weights[StoneFreeStance.IDLE]=1;}

    public StoneFreeLook only(int stance){java.util.Arrays.fill(weights,0);weights[stance]=1;return this;}
    public StoneFreeLook set(StoneFreeLook o){
        System.arraycopy(o.weights,0,weights,0,weights.length);
        out=o.out;alpha=o.alpha;scale=o.scale;glow=o.glow;red=o.red;green=o.green;blue=o.blue;shadow=o.shadow;lean=o.lean;roll=o.roll;
        trailF=o.trailF;trailS=o.trailS;lagF=o.lagF;lagS=o.lagS;swingF=o.swingF;swingS=o.swingS;lead=o.lead;
        return this;
    }
    /** This look made {@code a} gone {@code k} of the way to {@code b} (either may be this one). */
    public StoneFreeLook mix(StoneFreeLook a,StoneFreeLook b,float k){
        float j=1-k;
        for(int i=0;i<weights.length;i++)weights[i]=a.weights[i]*j+b.weights[i]*k;
        out=a.out*j+b.out*k;alpha=a.alpha*j+b.alpha*k;scale=a.scale*j+b.scale*k;glow=a.glow*j+b.glow*k;
        red=a.red*j+b.red*k;green=a.green*j+b.green*k;blue=a.blue*j+b.blue*k;shadow=a.shadow*j+b.shadow*k;
        lean=a.lean*j+b.lean*k;roll=a.roll*j+b.roll*k;
        trailF=a.trailF*j+b.trailF*k;trailS=a.trailS*j+b.trailS*k;lagF=a.lagF*j+b.lagF*k;lagS=a.lagS*j+b.lagS*k;
        swingF=a.swingF*j+b.swingF*k;swingS=a.swingS*j+b.swingS*k;lead=a.lead*j+b.lead*k;
        return this;
    }
}
