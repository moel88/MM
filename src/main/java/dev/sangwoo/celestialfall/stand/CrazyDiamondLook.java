package dev.sangwoo.celestialfall.stand;

/**
 * How Crazy Diamond looks in a frame as a stand beside its user (2.170.0; the figure "/botand diamond" stands has none
 * and goes by its stance), as Gold Experience's look is ({@link GoldExperienceLook}): how much of each stance it holds,
 * how far it is out of its user (0 inside them, 1 at its place), how solid and how large it is, how strongly its pink aura
 * wraps it and its user, its colour (its afterimages are tinted), how dark its shadow is, how it leans as it follows its
 * user (degrees: forward, and to the side it goes), how big its arms are (its rush's grow) and what of it an afterimage of
 * its flying arms shows.
 */
public final class CrazyDiamondLook {
    public final float[] weights=new float[CrazyDiamondStance.NAMES.size()];
    public float out=1,alpha=1,scale=1,glow,red=1,green=1,blue=1,shadow=1,lean,roll;
    /** How big each arm is drawn from its shoulder (1 its size); and an afterimage of its flying arms: only its arms drawn, each as strongly as it shows. */
    public float armL=1,armR=1,showL=1,showR=1;
    public boolean armsOnly;
    /**
     * (2.181.0) Its arms alone drawn solid, as the rest of it is (not added light): its beatdown's rush seen from its own
     * eyes, its body round the lens left out.
     */
    public boolean solid;
    /** (2.181.0) With its arms alone: its forearms and hands alone (from its own eyes its upper arms and their pads are round the lens). */
    public boolean forearms;
    /**
     * (2.181.0) One of the fists its beatdown's rush shoots out of the screen from its own eyes (client/stand/DiamondFlurry):
     * the whole body taken about its feet by {@code frame} (null: not; turned and made smaller, so that its arm runs along
     * the fist's flight), its arm alone drawn.
     */
    public org.joml.Matrix3f frame;
    /**
     * (2.181.0) Drawn in the clip's yellow light: its own shading (its texture's light and dark) in the khaki the clip's
     * arms are in, not its pink (client/stand/CrazyDiamondModel.khaki).
     */
    public boolean khaki;
    /**
     * (2.223.0) An afterimage: of its basic attack's strikes, or following it as it comes out or goes back (client
     * DiamondPresence). Drawn in the layer that leaves no depth on the screen (client/stand/StandAfterimage), so it cuts
     * no hole in the aura of whoever stands behind it.
     */
    public boolean afterimage;
    /**
     * What trails and swings on it as it follows its user (client/stand/GoldFollow): how fast it goes forward and to its
     * right in its own frame (blocks a second), the same followed slowly (its legs' follow-through), the swing of what
     * hangs from it (degrees) and how far round its head looks ahead of its body (degrees). All 0 on a body that stands
     * to be looked at or strikes.
     */
    public float trailF,trailS,lagF,lagS,swingF,swingS,lead;
    public CrazyDiamondLook only(int stance){java.util.Arrays.fill(weights,0);weights[stance]=1;return this;}
    /** How much of the stances it fights in it holds (0 to 1): its own movement at rest stills by that much. */
    public float fighting(){float s=0;for(int i=CrazyDiamondStance.GUARD;i<weights.length;i++)s+=weights[i];return Math.min(1,s);}
    public CrazyDiamondLook set(CrazyDiamondLook o){
        System.arraycopy(o.weights,0,weights,0,weights.length);
        out=o.out;alpha=o.alpha;scale=o.scale;glow=o.glow;red=o.red;green=o.green;blue=o.blue;shadow=o.shadow;lean=o.lean;roll=o.roll;
        armL=o.armL;armR=o.armR;showL=o.showL;showR=o.showR;armsOnly=o.armsOnly;solid=o.solid;forearms=o.forearms;frame=o.frame;khaki=o.khaki;afterimage=o.afterimage;
        trailF=o.trailF;trailS=o.trailS;lagF=o.lagF;lagS=o.lagS;swingF=o.swingF;swingS=o.swingS;lead=o.lead;
        return this;
    }
    /** This look made {@code k} of the way from {@code a} to {@code b} (either may be this one). */
    public CrazyDiamondLook mix(CrazyDiamondLook a,CrazyDiamondLook b,float k){
        for(int i=0;i<weights.length;i++)weights[i]=a.weights[i]+(b.weights[i]-a.weights[i])*k;
        out=a.out+(b.out-a.out)*k;alpha=a.alpha+(b.alpha-a.alpha)*k;scale=a.scale+(b.scale-a.scale)*k;glow=a.glow+(b.glow-a.glow)*k;
        red=a.red+(b.red-a.red)*k;green=a.green+(b.green-a.green)*k;blue=a.blue+(b.blue-a.blue)*k;shadow=a.shadow+(b.shadow-a.shadow)*k;
        lean=a.lean+(b.lean-a.lean)*k;roll=a.roll+(b.roll-a.roll)*k;
        armL=a.armL+(b.armL-a.armL)*k;armR=a.armR+(b.armR-a.armR)*k;showL=1;showR=1;armsOnly=false;solid=false;forearms=false;frame=null;khaki=false;afterimage=false;
        trailF=a.trailF+(b.trailF-a.trailF)*k;trailS=a.trailS+(b.trailS-a.trailS)*k;lagF=a.lagF+(b.lagF-a.lagF)*k;lagS=a.lagS+(b.lagS-a.lagS)*k;
        swingF=a.swingF+(b.swingF-a.swingF)*k;swingS=a.swingS+(b.swingS-a.swingS)*k;lead=a.lead+(b.lead-a.lead)*k;
        return this;
    }
}
