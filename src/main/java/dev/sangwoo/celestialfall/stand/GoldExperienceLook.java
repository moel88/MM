package dev.sangwoo.celestialfall.stand;

/**
 * How Gold Experience looks in a frame as a stand beside its user (2.146.0; the figure "/botand gold" stands has none
 * and goes by its stance): how much of each stance it holds, how far it is out of its user (0 inside them, 1 at its
 * place), how solid and how large it is, how strongly its golden aura wraps it and its user, its colour (its
 * afterimages are tinted), how dark its shadow is, and how it leans as it follows its user (degrees: forward, and to
 * the side it goes).
 */
public final class GoldExperienceLook {
    public final float[] weights=new float[GoldExperienceStance.NAMES.size()];
    public float out=1,alpha=1,scale=1,glow,red=1,green=1,blue=1,shadow=1,lean,roll;
    /**
     * (2.147.0, the muda rush) How big each arm is drawn from its shoulder (1 its size); and an afterimage of its flying
     * arms: only its arms drawn, each as strongly as it shows (the arm striking out, not the one drawn back).
     */
    public float armL=1,armR=1,showL=1,showR=1;
    public boolean armsOnly;
    /**
     * (2.161.3) Drawn as a ghost: see-through with its back faces culled, so an afterimage reads as a shape you see
     * through, not as a box of its insides (the seven pages' rush has eighteen of them close to the lens).
     */
    public boolean ghost;
    /**
     * (2.162.0) What trails and swings on it as it follows its user (client/stand/GoldFollow): how fast it goes forward
     * and to its right in its own frame (blocks a second), the same followed slowly (its legs' follow-through), how far the
     * things hanging from it swing back and to its right (degrees), and how far round its head looks ahead of its body
     * (degrees). All 0 on a body that stands to be looked at or strikes.
     */
    public float trailF,trailS,lagF,lagS,swingF,swingS,lead;
    public GoldExperienceLook only(int stance){java.util.Arrays.fill(weights,0);weights[stance]=1;return this;}
    public GoldExperienceLook set(GoldExperienceLook o){
        System.arraycopy(o.weights,0,weights,0,weights.length);
        out=o.out;alpha=o.alpha;scale=o.scale;glow=o.glow;red=o.red;green=o.green;blue=o.blue;shadow=o.shadow;lean=o.lean;roll=o.roll;
        armL=o.armL;armR=o.armR;showL=o.showL;showR=o.showR;armsOnly=o.armsOnly;ghost=o.ghost;
        trailF=o.trailF;trailS=o.trailS;lagF=o.lagF;lagS=o.lagS;swingF=o.swingF;swingS=o.swingS;lead=o.lead;
        return this;
    }
    /** This look made {@code k} of the way from {@code a} to {@code b} (either may be this one). */
    public GoldExperienceLook mix(GoldExperienceLook a,GoldExperienceLook b,float k){
        for(int i=0;i<weights.length;i++)weights[i]=a.weights[i]+(b.weights[i]-a.weights[i])*k;
        out=a.out+(b.out-a.out)*k;alpha=a.alpha+(b.alpha-a.alpha)*k;scale=a.scale+(b.scale-a.scale)*k;glow=a.glow+(b.glow-a.glow)*k;
        red=a.red+(b.red-a.red)*k;green=a.green+(b.green-a.green)*k;blue=a.blue+(b.blue-a.blue)*k;shadow=a.shadow+(b.shadow-a.shadow)*k;
        lean=a.lean+(b.lean-a.lean)*k;roll=a.roll+(b.roll-a.roll)*k;
        armL=a.armL+(b.armL-a.armL)*k;armR=a.armR+(b.armR-a.armR)*k;showL=1;showR=1;armsOnly=false;ghost=false;
        trailF=a.trailF+(b.trailF-a.trailF)*k;trailS=a.trailS+(b.trailS-a.trailS)*k;lagF=a.lagF+(b.lagF-a.lagF)*k;lagS=a.lagS+(b.lagS-a.lagS)*k;
        swingF=a.swingF+(b.swingF-a.swingF)*k;swingS=a.swingS+(b.swingS-a.swingS)*k;lead=a.lead+(b.lead-a.lead)*k;
        return this;
    }
}
