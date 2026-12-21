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
    /** (2.218.0) Its body drawn without its arms (its beatdown's rush on its cutscene's camera draws them after, a blur). */
    public boolean armless;
    /**
     * (2.213.0) Its arms alone drawn solid, as the rest of it is (not added light), and only its forearms and hands (from
     * its own eyes its upper arms are round the lens): its beatdown's rush seen from its own eyes (client StoneFlurry),
     * as Crazy Diamond's ({@link CrazyDiamondLook#solid}).
     */
    public boolean solid,forearms;
    /**
     * (2.222.0, its basic attack; 2.223.0, also those that follow it as it comes out and goes back) An afterimage of its
     * whole body (client StonePresence): drawn see-through without leaving its depth on the screen (the layer every
     * stand's afterimages are drawn in, client/stand/StandAfterimage). The aura's masks are drawn against the screen's
     * depth, so a see-through body that left its own there cut its shape out of the mask of whatever stood behind it (its
     * user, or the stand itself), and the aura's nearly white heart filled the hole: its user went white where an
     * afterimage lay across them.
     */
    public boolean afterimage;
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
    /**
     * (2.215.0, user: "아직 너무 모션이 부자연스러워 그리고 전체적으로 너무너무 이상해", what was off picked as "사용자·스탠드가
     * 굳어 있음", the way "순서는 두고 동작·구도 다시") Its beatdown's acting, laid on top of its stances and its own movement
     * while {@code acted}: for each part ({@link #ACTS} of them, {@link #part}) a turn x, y, z (degrees, as Blockbench writes
     * them) and an offset x, y, z (units), set every frame from the beatdown's clock (client StoneBeatdown.act). Its
     * stances hold a pose; this is how it breathes, floats, leans in and is shaken through it.
     */
    public final float[] act=new float[ACTS*6];
    public boolean acted;
    /** The parts its acting moves: its root and its spine, then each limb's parts, the right before the left. */
    public static final int ROOT=0,BODY=1,WAIST=2,CHEST=3,NECK=4,HEAD=5,ARM=6,FOREARM=8,HAND=10,LEG=12,SHIN=14,FOOT=16,ACTS=18;
    /** The part a bone of the model is for its acting (-1: none; a finger, a pad or its shades go with the bone they are on). */
    public static int part(String bone){
        switch(bone){
            case "root":return ROOT;
            case "body":return BODY;
            case "waist":return WAIST;
            case "chest":return CHEST;
            case "neck":return NECK;
            case "head":return HEAD;
            default:break;
        }
        int side=bone.startsWith("right_")?0:bone.startsWith("left_")?1:-1;
        if(side<0)return -1;
        String rest=bone.substring(side==0?6:5);
        switch(rest){
            case "arm":return ARM+side;
            case "forearm":return FOREARM+side;
            case "hand":return HAND+side;
            case "leg":return LEG+side;
            case "shin":return SHIN+side;
            case "foot":return FOOT+side;
            default:return -1;
        }
    }
    public StoneFreeLook(){weights[StoneFreeStance.IDLE]=1;}

    /** (2.199.0) How much of it is fighting (the guard and its rush's stances): its own movement at rest is stilled by that much. */
    public float fighting(){float s=0;for(int i=StoneFreeStance.GUARD;i<weights.length;i++)s+=weights[i];return Math.min(1,s);}
    public StoneFreeLook only(int stance){java.util.Arrays.fill(weights,0);weights[stance]=1;acted=false;return this;}
    public StoneFreeLook set(StoneFreeLook o){
        System.arraycopy(o.weights,0,weights,0,weights.length);
        out=o.out;alpha=o.alpha;scale=o.scale;glow=o.glow;red=o.red;green=o.green;blue=o.blue;shadow=o.shadow;lean=o.lean;roll=o.roll;
        trailF=o.trailF;trailS=o.trailS;lagF=o.lagF;lagS=o.lagS;swingF=o.swingF;swingS=o.swingS;lead=o.lead;
        armL=o.armL;armR=o.armR;showL=o.showL;showR=o.showR;armsOnly=o.armsOnly;armless=o.armless;solid=o.solid;forearms=o.forearms;frame=o.frame;afterimage=o.afterimage;
        aim=o.aim;reach=o.reach;toX=o.toX;toY=o.toY;toZ=o.toZ;slack=o.slack;spin=o.spin;quiver=o.quiver;ripple=o.ripple;
        acted=o.acted;System.arraycopy(o.act,0,act,0,act.length);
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
        armL=a.armL*j+b.armL*k;armR=a.armR*j+b.armR*k;showL=1;showR=1;armsOnly=false;armless=false;solid=false;forearms=false;frame=null;afterimage=false;
        // (2.200.0) the punch's arm is one body's alone: a look mixed of two throws none
        aim=0;reach=0;toX=0;toY=0;toZ=0;slack=0;spin=0;quiver=0;ripple=0;
        // (2.215.0) its beatdown's acting likewise
        acted=false;java.util.Arrays.fill(act,0);
        return this;
    }
}
