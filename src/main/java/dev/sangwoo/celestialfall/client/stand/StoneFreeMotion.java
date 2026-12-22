package dev.sangwoo.celestialfall.client.stand;

/**
 * A bone of Stone Free's model moving on top of its stance: its idle (2.197.0, user request: "스톤프리도 다른 스탠드들
 * 처럼 생기를 넣어주자"), as the other stands have theirs ({@link StarPlatinumMotion}, {@link GoldExperienceMotion}, {@link
 * CrazyDiamondMotion}). What it does is mine to choose (the user asked only that it be given life as the others are):
 * Jolyne's stand, a body wound of thread, floats at ease with its hand on its hip (its stance:
 * tools/stand/make_stone_free.py's idle). It breathes, lighter than Crazy Diamond does, its chest lifting and the whole
 * body rising and sinking a little after each breath; its hips sway from one side to the other, its legs hanging under
 * them, the bent one swinging the more; its head keeps a slow watch; its loose left arm sways; and once every two breaths,
 * at the top of the breath in, it lifts its loose hand a little, glances at it, and its fingers ripple one after another
 * from the first to the little one as if it felt for a thread, and once more, lighter, before the hand sinks again. Curled
 * up ({@code calm} low) it hardly moves; in the pose it strikes ({@code idle} 0) it breathes and floats but its fingers
 * are still. Every movement is a smooth function of the clock in seconds, so each frame between ticks has its own pose.
 */
record StoneFreeMotion(int kind,float side,int finger) {
    static final int STILL=0,ROOT=1,BODY=2,WAIST=3,CHEST=4,NECK=5,HEAD=6,ARM=7,FOREARM=8,HAND=9,FINGER=10,THUMB=11,LEG=12,SHIN=13,FOOT=14;
    /** One breath (seconds), and how far the float rises and sinks with it (units; 0.09 of a block at its size). */
    static final double BREATH=4.0;
    static final float BOB=1.5f;
    /** Its fingers ripple once every two breaths; one finger starts this long after the one before it (seconds). */
    static final double PLUCK=2*BREATH,STAGGER=.13;
    /** How far a finger curls in the ripple (degrees) and how far the lifted hand's fingers open before it. */
    static final float CURL=24,OPEN=9;
    private static final String[] FINGERS={"_index","_middle","_ring","_little"};
    /** What part a bone is, by its name in the model the user made (the sculpted body's are named as those; it has no fingers and no feet). */
    static StoneFreeMotion of(String name){
        float side=name.startsWith("right")?1:-1;
        switch(name){
            case "root":return new StoneFreeMotion(ROOT,0,0);
            case "body":return new StoneFreeMotion(BODY,0,0);
            case "waist":return new StoneFreeMotion(WAIST,0,0);
            case "chest":return new StoneFreeMotion(CHEST,0,0);
            case "neck":return new StoneFreeMotion(NECK,0,0);
            case "head":return new StoneFreeMotion(HEAD,0,0);
            default:break;
        }
        if(name.endsWith("_arm"))return new StoneFreeMotion(ARM,side,0);
        if(name.endsWith("_forearm"))return new StoneFreeMotion(FOREARM,side,0);
        if(name.endsWith("_hand"))return new StoneFreeMotion(HAND,side,0);
        for(int i=0;i<FINGERS.length;i++)if(name.endsWith(FINGERS[i]))return new StoneFreeMotion(FINGER,side,i);
        if(name.endsWith("_thumb"))return new StoneFreeMotion(THUMB,side,0);
        if(name.endsWith("_leg"))return new StoneFreeMotion(LEG,side,0);
        if(name.endsWith("_shin"))return new StoneFreeMotion(SHIN,side,0);
        if(name.endsWith("_foot"))return new StoneFreeMotion(FOOT,side,0);
        // its pelvis, its shoulder pads, its crown and its shades go with the bones they are on
        return new StoneFreeMotion(STILL,0,0);
    }
    static float wave(double t,double period,double phase){return (float)Math.sin(2*Math.PI*t/period+phase);}
    /** How far into a breath in it is: 0 breathed out, 1 at the top of the breath (the first top half a breath on). */
    static float inhale(double t){return (float)(.5-.5*Math.cos(2*Math.PI*t/BREATH));}
    /** The breath as a swing from -1 (breathed out) to 1 (the top of the breath in), a little later by {@code lag} seconds. */
    static float breath(double t,double lag){return (float)-Math.cos(2*Math.PI*(t-lag)/BREATH);}
    private static float rise(double a,double b,double x){double k=Math.max(0,Math.min(1,(x-a)/(b-a)));return (float)(k*k*(3-2*k));}
    private static double turn(double t){return t-PLUCK*Math.floor(t/PLUCK);}
    /**
     * How far its loose hand is lifted for the ripple (0 to 1): coming up over 0.8 s to the top of the first breath of
     * two, held through the ripples and sinking again over 1.2 s. Nothing at either end of the two breaths.
     */
    static float lift(double t){
        double u=turn(t),top=BREATH/2;
        return rise(top-.9,top-.1,u)*(1-rise(top+2.15,top+3.35,u));
    }
    /**
     * How far finger {@code i} (0 the first, 3 the little one) is curled by the ripple (0 to 1): each a little after the
     * one before it, curling in over 0.3 s and opening again over 0.45 s, from the top of the first breath of two; and
     * once more 0.95 s later, six tenths as far. Smooth (eased in and out), so no finger starts or stops with a jolt.
     */
    static float pluck(double t,int i){
        double u=turn(t),a=BREATH/2+i*STAGGER,b=a+.95;
        return rise(a,a+.3,u)*(1-rise(a+.34,a+.79,u))+.6f*rise(b,b+.3,u)*(1-rise(b+.34,b+.79,u));
    }
    /** The weight going over from one hip to the other and back once every two breaths (-1 to 1). */
    static float shift(double t){return wave(t,PLUCK,.4);}
    /**
     * Adds this bone's movement at t seconds to its pose (turn x, y, z in degrees as Blockbench writes them, offset x, y,
     * z in units); {@code calm} is how far it floats at ease (1) rather than curls up (0), {@code idle} how much of its
     * stance at rest it holds (its fingers ripple only there). A positive x turn tips a bone's top forward and swings a
     * hanging one back (and curls a finger); a positive y turn turns it to its own right; a positive z turn takes the
     * right arm out (the left in) and tips the spine to its right.
     */
    void add(float[] p,double t,float calm,float idle){
        float g=calm*idle,up=g*lift(t);
        switch(kind){
            case ROOT->{
                p[4]+=calm*BOB*breath(t,.3);
                p[3]+=calm*.3f*wave(t,9.1,1);p[5]+=calm*.3f*wave(t,7.3,2);
                p[1]+=calm*1.6f*wave(t,11.7,0);p[2]+=calm*.5f*wave(t,10.3,.4);
            }
            case BODY->{p[0]+=.4f*calm*breath(t,-.3);p[2]+=calm*1.4f*shift(t);p[1]+=calm*1.1f*wave(t,10.3,1.7);}
            case WAIST->{p[0]+=.5f*breath(t,0);p[2]-=calm*.6f*shift(t);}
            case CHEST->{p[0]-=1.3f*breath(t,.1);p[2]-=calm*.5f*shift(t);}
            case NECK->p[0]+=.4f*breath(t,.25);
            case HEAD->{
                // its slow watch; and a glance down at its loose hand as it lifts it
                p[0]+=.7f*breath(t,.4)+4f*up;
                p[1]+=calm*(5f*wave(t,12.7,0)+1.4f*wave(t,5.1,.8))*(1-.6f*up)-7f*up;
                p[2]+=calm*(1.2f*wave(t,8.9,.7)-.5f*shift(t));
            }
            case ARM->{
                // the one on its hip: its elbow going out a little as it breathes in; the loose one swaying
                if(side>0){p[2]+=(.3f+.8f*calm)*inhale(t);p[0]+=calm*.8f*wave(t,BREATH,.6);}
                else{p[0]+=calm*1.8f*wave(t,5.9,.3)-7f*up;p[2]-=(.3f+.5f*calm)*inhale(t)+calm*.6f*wave(t,7.7,1.1)+3f*up;}
            }
            case FOREARM->{
                if(side>0)p[2]-=calm*.6f*inhale(t);
                else p[0]-=calm*(1.2f+1.2f*wave(t,BREATH,.9))+32f*up;
            }
            case HAND->{
                if(side<0){p[0]+=calm*1.6f*breath(t,.55)-8f*up;p[1]+=16f*up;}
                else p[2]+=calm*.5f*inhale(t);
            }
            case FINGER->{
                if(side<0)p[0]+=calm*2.2f*wave(t,BREATH,1.2+finger*.35)+g*(CURL*pluck(t,finger)-OPEN*lift(t));
                else p[0]+=calm*1.2f*wave(t,BREATH,.8+finger*.3);
            }
            case THUMB->{if(side<0)p[0]+=g*(8f*pluck(t,1)-4f*lift(t));}
            // its legs hang under its swaying hips, each part a little after the one above, the bent one swinging the more
            case LEG->{p[0]+=calm*(side<0?2.2f:1.2f)*wave(t,BREATH,-.9+side*.5);p[2]+=calm*(side*.6f*wave(t,BREATH,-.6)-1.1f*shift(t));}
            case SHIN->p[0]+=calm*(side<0?3f:1.6f)*wave(t,BREATH,-1.5+side*.5);
            case FOOT->p[0]+=calm*(side<0?3.6f:2.4f)*wave(t,BREATH,-2.1+side*.5);
            default->{}
        }
    }
}
