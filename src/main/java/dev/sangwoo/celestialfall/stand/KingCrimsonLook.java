package dev.sangwoo.celestialfall.stand;

import java.util.Arrays;

/**
 * How King Crimson is drawn in a frame (2.232.0), as the other stands' looks are ({@link StoneFreeLook}): how solid and how
 * large it is and in what colours, how much of each of its stances it holds, and what it does at rest (its act, how far
 * into it and how far it is let be: client/stand/CrimsonIdle), which turns the stance at rest itself. (2.235.0) A stand of a
 * user's own: how far out of them it is, how strongly its aura burns, how its body leans and what trails on it as it
 * follows them (client/stand/CrimsonPresence).
 */
public final class KingCrimsonLook {
    /** (2.235.0) How far out of its user it is (0 inside them, 1 at its place beside them). */
    public float out=1;
    /** How solid it is (0 to 1), its size, and the share of its colours' red, green and blue. */
    public float alpha=1,scale=1,red=1,green=1,blue=1;
    /** (2.235.0) How strongly its aura burns (0 not at all, 1 at rest, above it a flare) and how dark its shadow is beside how solid it is. */
    public float glow,shadow=1;
    /** (2.235.0) How far its whole body leans forward and tips to its right as it follows its user (degrees). */
    public float lean,roll;
    /** How much of each stance it holds (KingCrimsonStance's order; together 1). */
    public final float[] weights=new float[KingCrimsonStance.NAMES.size()];
    /** Its act at rest (-1 none), how far into it (seconds) and how far it is let be (0 to 1). */
    public int act=-1;public float into,go;
    /**
     * (2.235.0) The skill it goes through (-1 none; client/stand/CrimsonMoves), how far into it (seconds) and how much of it
     * (0 to 1): as an act does, it turns the stance at rest itself, along one curve through the skill's stances.
     */
    public int skill=-1;public float skillInto,skillGo;
    /**
     * (2.244.0) What it was at as that one came, the newest first (-1 none; how far into each, how much of it): each still
     * under the one after it until that has it wholly. So a blow of its basic attack goes on out of the one before it, and
     * another skill out of a blow it breaks off, from wherever its body is.
     */
    public final int[] under={-1,-1};public final float[] underInto=new float[2],underGo=new float[2];
    /**
     * (2.244.0) How far into each, and how much of it, as the one over it came: by that is told which way round from there
     * the short one is (client/stand/KingCrimsonPoses), so that it stays the same way while both of them move.
     */
    public final float[] underFrom=new float[2],underHad=new float[2];
    /** (2.244.0) Those two of the skill the next one is laid over ({@link #came}; NaN: as that is now). */
    private float from=Float.NaN,had=Float.NaN;
    /**
     * (2.235.0) What trails and swings on it as it follows its user (client/stand/GoldFollow): how fast it goes forward and
     * to its right (blocks a second), the same followed slowly, the swing of what hangs (degrees), how far round its head
     * looks ahead of its body (degrees).
     */
    public float trailF,trailS,lagF,lagS,swingF,swingS,lead;
    /** (2.235.0) The seconds since it erased time itself (client/stand/StandAuraLayer.Bearer: it breaks the clock in its aura; so long before it: not at all). */
    public float cut=NEVER;
    /** (2.235.0) An afterimage of it (coming out, going back): see-through, leaving no depth on the screen (client/stand/StandAfterimage). */
    public boolean afterimage;
    public static final float NEVER=-99;

    public KingCrimsonLook(){weights[KingCrimsonStance.IDLE]=1;}
    /** Wholly one stance, solid, at its own size and in its own colours, doing nothing. */
    public KingCrimsonLook only(int stance){
        out=alpha=scale=red=green=blue=shadow=1;glow=0;lean=roll=0;Arrays.fill(weights,0);weights[stance]=1;act=skill=-1;into=go=skillInto=skillGo=0;alone();
        still();cut=NEVER;afterimage=false;return this;
    }
    /** Nothing trailing or swinging on it. */
    public KingCrimsonLook still(){trailF=trailS=lagF=lagS=swingF=swingS=lead=0;return this;}
    /** (2.244.0) Nothing under its skill. */
    private void alone(){for(var a:new float[][]{underInto,underGo,underFrom,underHad})Arrays.fill(a,0);Arrays.fill(under,-1);from=had=Float.NaN;}
    /** (2.244.0) The skill it is at was {@code into} seconds in, and had {@code go} of it, as the one now to be laid over it came. */
    public KingCrimsonLook came(float into,float go){from=into;had=go;return this;}
    /** (2.244.0) {@code next}, {@code has} of it (0 to 1) and {@code nextInto} seconds in, over whatever skill it is at (let go of once {@code next} has it wholly). */
    public void lay(int next,float nextInto,float has){
        if(has>=1-1e-4f)alone();
        else if(skill>=0&&skillGo>1e-4f){
            for(var a:new float[][]{underInto,underGo,underFrom,underHad})for(int i=a.length-1;i>0;i--)a[i]=a[i-1];
            for(int i=under.length-1;i>0;i--)under[i]=under[i-1];
            under[0]=skill;underInto[0]=skillInto;underGo[0]=skillGo;underFrom[0]=Float.isNaN(from)?skillInto:from;underHad[0]=Float.isNaN(had)?skillGo:had;
        }
        skill=next;skillInto=nextInto;skillGo=has;from=had=Float.NaN;
    }
    /** (2.235.0) How much of it is fighting (its skill's; (2.244.0) and theirs under it): its own movement at rest is stilled by that much. */
    public float fighting(){
        float still=skill<0?1:1-Math.min(1,skillGo);
        for(int i=0;i<under.length;i++)if(under[i]>=0)still*=1-Math.min(1,underGo[i]);
        return 1-still;
    }
    public KingCrimsonLook set(KingCrimsonLook o){
        out=o.out;alpha=o.alpha;scale=o.scale;red=o.red;green=o.green;blue=o.blue;glow=o.glow;shadow=o.shadow;lean=o.lean;roll=o.roll;
        System.arraycopy(o.weights,0,weights,0,weights.length);act=o.act;into=o.into;go=o.go;skilled(o);
        trailF=o.trailF;trailS=o.trailS;lagF=o.lagF;lagS=o.lagS;swingF=o.swingF;swingS=o.swingS;lead=o.lead;cut=o.cut;afterimage=o.afterimage;return this;
    }
    /** (2.235.0) This look made {@code a} gone {@code k} of the way to {@code b} (either may be this one). What it does at rest and its skill are {@code b}'s. */
    public KingCrimsonLook mix(KingCrimsonLook a,KingCrimsonLook b,float k){
        float j=1-k;
        for(int i=0;i<weights.length;i++)weights[i]=a.weights[i]*j+b.weights[i]*k;
        out=a.out*j+b.out*k;alpha=a.alpha*j+b.alpha*k;scale=a.scale*j+b.scale*k;glow=a.glow*j+b.glow*k;
        red=a.red*j+b.red*k;green=a.green*j+b.green*k;blue=a.blue*j+b.blue*k;shadow=a.shadow*j+b.shadow*k;
        lean=a.lean*j+b.lean*k;roll=a.roll*j+b.roll*k;
        trailF=a.trailF*j+b.trailF*k;trailS=a.trailS*j+b.trailS*k;lagF=a.lagF*j+b.lagF*k;lagS=a.lagS*j+b.lagS*k;
        swingF=a.swingF*j+b.swingF*k;swingS=a.swingS*j+b.swingS*k;lead=a.lead*j+b.lead*k;
        act=b.act;into=b.into;go=b.go;skilled(b);cut=b.cut;afterimage=false;
        return this;
    }
    private void skilled(KingCrimsonLook o){
        skill=o.skill;skillInto=o.skillInto;skillGo=o.skillGo;
        for(int i=0;i<under.length;i++){under[i]=o.under[i];underInto[i]=o.underInto[i];underGo[i]=o.underGo[i];underFrom[i]=o.underFrom[i];underHad[i]=o.underHad[i];}
        from=o.from;had=o.had;
    }
}
