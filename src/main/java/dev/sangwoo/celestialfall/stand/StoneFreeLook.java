package dev.sangwoo.celestialfall.stand;

/**
 * How Stone Free looks in a frame as a stand beside its user (2.190.0; the figure "/botand stonefree" stands has none), as
 * the other stands' looks are ({@link CrazyDiamondLook}): (2.197.0) how much of each stance it holds ({@link
 * StoneFreeStance}: at rest unless its timeline says otherwise), how far it is out of its user (0 inside them, 1 at its
 * place), how solid and how large it is, how strongly its blue aura wraps it and its user, its colour (its afterimages
 * are tinted), how dark its shadow is, and how its whole body leans as it follows its user (degrees: forward, and to the
 * side it goes). (2.199.0, its rush) How big each arm is drawn, out from its shoulder (they grow as its fists fly), and,
 * for the afterimages of its flying arms, that only its arms are drawn (as added light) and how strongly each shows.
 * (2.200.0, its strong punch) Where its right fist is thrown to and how far its right arm has run out on string to get
 * there. (2.213.0, its beatdown's rush from its own eyes) Its forearms alone, solid, the whole body turned onto a fist's
 * flight and made smaller.
 */
public final class StoneFreeLook {
    public final float[] weights=new float[StoneFreeStance.NAMES.size()];
    public float out=1,alpha=1,scale=1,glow,red=1,green=1,blue=1,shadow=1,lean,roll;
    /** (2.199.0) Each arm's size out from its shoulder, how strongly each shows on a body drawn as its arms alone, and whether it is one. */
    public float armL=1,armR=1,showL=1,showR=1;
    public boolean armsOnly;
    /**
     * (2.213.0) Its arms alone drawn solid, as the rest of it is (not added light), and only its forearms and hands (from
     * its own eyes its upper arms are round the lens): its beatdown's rush seen from its own eyes (client StoneFlurry),
     * as Crazy Diamond's ({@link CrazyDiamondLook#solid}).
     */
    public boolean solid,forearms;
    /**
     * (2.213.0) The whole body taken about its feet by {@code frame} (null: not): turned and made smaller, so that its arm
     * runs along a fist's flight from its own eyes, at that fist's size.
     */
    public org.joml.Matrix3f frame;
    /**
     * (2.200.0) Its strong punch's arm (client StoneFreeRenderer turns and runs out the model's own right arm by these;
     * nothing of the model is changed). {@code aim}: how much its right arm points at the place its fist is thrown to
     * rather than where its stance holds it (0 to 1). {@code reach}: how far of the way there its fist has gone (0: its
     * arm whole, as long as it is; 1: its fist at the place), the middle of its arm run out as string between. {@code
     * toX, toY, toZ}: that place, in blocks from where the body is drawn (the world's own axes). {@code slack}: how loose
     * the string hangs (0 taut, 1 at its loosest, as it is wound back in), and {@code spin} the clock it sways and
     * quivers by (seconds into the punch). (2.201.0, one thread) {@code quiver}: how hard it quivers, taut, as the blow
     * lands (1 the moment it does, dying away), and {@code ripple}: how much ripples run down it as it flies out.
     */
    public float aim,reach,toX,toY,toZ,slack,spin,quiver,ripple;
    /**
     * (2.197.0) What trails on it as it follows its user (client/stand/GoldFollow, as the other stands'): how fast it goes
     * forward and to its right in its own frame (blocks a second), the same followed slowly (its legs' follow-through),
     * the swing of what hangs (degrees) and how far round its head looks ahead of its body (degrees). All 0 on an
     * afterimage's first frame and as it comes out or goes back.
     */
    public float trailF,trailS,lagF,lagS,swingF,swingS,lead;
    public StoneFreeLook(){weights[StoneFreeStance.IDLE]=1;}

    /** (2.199.0) How much of it is fighting (the guard and its rush's stances): its own movement at rest is stilled by that much. */
    public float fighting(){float s=0;for(int i=StoneFreeStance.GUARD;i<weights.length;i++)s+=weights[i];return Math.min(1,s);}
    public StoneFreeLook only(int stance){java.util.Arrays.fill(weights,0);weights[stance]=1;return this;}
    public StoneFreeLook set(StoneFreeLook o){
        System.arraycopy(o.weights,0,weights,0,weights.length);
        out=o.out;alpha=o.alpha;scale=o.scale;glow=o.glow;red=o.red;green=o.green;blue=o.blue;shadow=o.shadow;lean=o.lean;roll=o.roll;
        trailF=o.trailF;trailS=o.trailS;lagF=o.lagF;lagS=o.lagS;swingF=o.swingF;swingS=o.swingS;lead=o.lead;
        armL=o.armL;armR=o.armR;showL=o.showL;showR=o.showR;armsOnly=o.armsOnly;solid=o.solid;forearms=o.forearms;frame=o.frame;
        aim=o.aim;reach=o.reach;toX=o.toX;toY=o.toY;toZ=o.toZ;slack=o.slack;spin=o.spin;quiver=o.quiver;ripple=o.ripple;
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
        armL=a.armL*j+b.armL*k;armR=a.armR*j+b.armR*k;showL=1;showR=1;armsOnly=false;solid=false;forearms=false;frame=null;
        // (2.200.0) the punch's arm is one body's alone: a look mixed of two throws none
        aim=0;reach=0;toX=0;toY=0;toZ=0;slack=0;spin=0;quiver=0;ripple=0;
        return this;
    }
}
