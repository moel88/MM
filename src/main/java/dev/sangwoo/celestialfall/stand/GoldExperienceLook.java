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
     * (2.223.0) An afterimage that follows it as it comes out or goes back (client GoldPresence): drawn in the layer that
     * leaves no depth on the screen (client/stand/StandAfterimage), so it cuts no hole in the aura of whoever stands
     * behind it.
     */
    public boolean afterimage;
    /**
     * (2.162.0) What trails and swings on it as it follows its user (client/stand/GoldFollow): how fast it goes forward
     * and to its right in its own frame (blocks a second), the same followed slowly (its legs' follow-through), how far the
     * things hanging from it swing back and to its right (degrees), and how far round its head looks ahead of its body
     * (degrees). All 0 on a body that stands to be looked at or strikes.
     */
    public float trailF,trailS,lagF,lagS,swingF,swingS,lead;
    /**
     * (2.166.0) What it does floating at rest beside a still user (client/stand/GoldIdle): how far its head, its neck and
     * its chest turn on top of its stances (degrees: the head's yaw to its right, its pitch down and its roll; the neck's
     * yaw; the chest's yaw and pitch forward), and the act's own stances ({@code actWeights}, adding up to 1), which turn
     * its stance at rest {@code act} of the way (0 to 1) to theirs (client/stand/GoldExperiencePoses: the stance at rest
     * itself, which a skill coming on takes the place of, as Star Platinum's). All 0 but at rest, and on its own look's
     * body alone. It never shuts its eyes (user request: "골익은 눈 감지말고").
     */
    public float headYaw,headPitch,headRoll,neckYaw,chestYaw,chestPitch;
    public final float[] actWeights=new float[GoldExperienceStance.NAMES.size()];public float act;
    /** (2.166.0) What it does at rest on top of its stances (its head's, neck's and chest's turns) taken {@code k} of the way (0 to 1) down to none. */
    public GoldExperienceLook calm(float k){headYaw*=k;headPitch*=k;headRoll*=k;neckYaw*=k;chestYaw*=k;chestPitch*=k;return this;}
    public GoldExperienceLook only(int stance){java.util.Arrays.fill(weights,0);weights[stance]=1;headYaw=headPitch=headRoll=neckYaw=chestYaw=chestPitch=act=0;java.util.Arrays.fill(actWeights,0);return this;}
    public GoldExperienceLook set(GoldExperienceLook o){
        System.arraycopy(o.weights,0,weights,0,weights.length);
        out=o.out;alpha=o.alpha;scale=o.scale;glow=o.glow;red=o.red;green=o.green;blue=o.blue;shadow=o.shadow;lean=o.lean;roll=o.roll;
        armL=o.armL;armR=o.armR;showL=o.showL;showR=o.showR;armsOnly=o.armsOnly;ghost=o.ghost;afterimage=o.afterimage;
        trailF=o.trailF;trailS=o.trailS;lagF=o.lagF;lagS=o.lagS;swingF=o.swingF;swingS=o.swingS;lead=o.lead;
        headYaw=o.headYaw;headPitch=o.headPitch;headRoll=o.headRoll;neckYaw=o.neckYaw;chestYaw=o.chestYaw;chestPitch=o.chestPitch;
        System.arraycopy(o.actWeights,0,actWeights,0,actWeights.length);act=o.act;
        return this;
    }
    /** This look made {@code k} of the way from {@code a} to {@code b} (either may be this one). */
    public GoldExperienceLook mix(GoldExperienceLook a,GoldExperienceLook b,float k){
        for(int i=0;i<weights.length;i++)weights[i]=a.weights[i]+(b.weights[i]-a.weights[i])*k;
        out=a.out+(b.out-a.out)*k;alpha=a.alpha+(b.alpha-a.alpha)*k;scale=a.scale+(b.scale-a.scale)*k;glow=a.glow+(b.glow-a.glow)*k;
        red=a.red+(b.red-a.red)*k;green=a.green+(b.green-a.green)*k;blue=a.blue+(b.blue-a.blue)*k;shadow=a.shadow+(b.shadow-a.shadow)*k;
        lean=a.lean+(b.lean-a.lean)*k;roll=a.roll+(b.roll-a.roll)*k;
        armL=a.armL+(b.armL-a.armL)*k;armR=a.armR+(b.armR-a.armR)*k;showL=1;showR=1;armsOnly=false;ghost=false;afterimage=false;
        trailF=a.trailF+(b.trailF-a.trailF)*k;trailS=a.trailS+(b.trailS-a.trailS)*k;lagF=a.lagF+(b.lagF-a.lagF)*k;lagS=a.lagS+(b.lagS-a.lagS)*k;
        swingF=a.swingF+(b.swingF-a.swingF)*k;swingS=a.swingS+(b.swingS-a.swingS)*k;lead=a.lead+(b.lead-a.lead)*k;
        headYaw=a.headYaw+(b.headYaw-a.headYaw)*k;headPitch=a.headPitch+(b.headPitch-a.headPitch)*k;headRoll=a.headRoll+(b.headRoll-a.headRoll)*k;
        neckYaw=a.neckYaw+(b.neckYaw-a.neckYaw)*k;chestYaw=a.chestYaw+(b.chestYaw-a.chestYaw)*k;chestPitch=a.chestPitch+(b.chestPitch-a.chestPitch)*k;
        // the act (it turns the stance at rest): as strong as it is in each, each as much as its stance at rest is in
        // the stance at rest between them (as Star Platinum's)
        float restA=a.weights[GoldExperienceStance.IDLE]*(1-k),restB=b.weights[GoldExperienceStance.IDLE]*k,restAll=restA+restB;
        float actA=a.act*restA,actB=b.act*restB,actAll=actA+actB;
        for(int i=0;i<actWeights.length;i++)actWeights[i]=actAll>1e-6f?(a.actWeights[i]*actA+b.actWeights[i]*actB)/actAll:0;
        act=restAll>1e-6f?actAll/restAll:0;
        return this;
    }
}
